package com.example.hardware

import android.content.Context
import android.net.Uri
import android.util.Log
import android.view.Surface
import com.virtualapplications.play.InputManager
import com.virtualapplications.play.NativeInterop
import com.virtualapplications.play.SettingsManager
import kotlin.math.roundToInt

/**
 * Thin adapter over the upstream Play! Android JNI API.
 * The emulator owns its VM/render/audio threads; AetherV only forwards lifecycle,
 * Surface, disc URI and controller state.
 *
 * Lifecycle (mirrors upstream VirtualMachineManager + EmulatorActivity):
 *   initialize() -> nativeInit() -> nativeBootDiscUri() [VM paused]
 *   -> nativeSetSurface(surface) [setupGsHandler + resume] -> nativeStop() [pause]
 */
object Ps2NativeBridge {
    private const val TAG = "AetherVNative"

    // Preference keys/values registered by Play!'s NativeInterop.cpp / GSH_OpenGL.h
    private const val PREF_VIDEO_GS_HANDLER = "video.gshandler"
    private const val GS_HANDLER_OPENGL = 0
    private const val GS_HANDLER_VULKAN = 1
    private const val PREF_OPENGL_RESOLUTION_FACTOR = "renderer.opengl.resfactor"

    val isNativeCoreLoaded: Boolean = runCatching {
        Class.forName("com.virtualapplications.play.NativeInterop")
        true
    }.getOrDefault(false)

    val loadedCoreName: String
        get() = if (isNativeCoreLoaded) "libPlay.so" else "Belum terpasang"

    @Volatile
    private var initialized = false

    @Volatile
    private var bootCompleted = false

    @Volatile
    private var surfaceAttached = false

    @Volatile
    private var userPaused = false

    private var appContext: Context? = null

    @Volatile
    private var currentSurface: Surface? = null

    @Volatile
    var lastError: String? = null
        private set

    @Volatile
    var lastStage: String = "Belum dimulai"
        private set

    // Input change detection: avoid ~20 JNI calls per frame when nothing changed.
    private var lastMask = -1
    private val lastAxes = floatArrayOf(Float.NaN, Float.NaN, Float.NaN, Float.NaN)

    // AetherV Ps2Button ordinal -> Play! InputManagerConstants button IDs.
    private val buttonMap = intArrayOf(4, 5, 6, 7, 11, 12, 13, 10, 14, 15, 16, 17, 18, 19, 9, 8)

    @Synchronized
    fun initialize(context: Context): Boolean {
        if (!isNativeCoreLoaded) {
            lastStage = "load-library"
            lastError = "Library libPlay.so tidak berhasil dimuat."
            return false
        }
        return try {
            lastStage = "initialize"
            lastError = null
            appContext = context.applicationContext
            if (!NativeInterop.isVirtualMachineCreated()) {
                NativeInterop.setFilesDirPath(context.filesDir.absolutePath)
                NativeInterop.setCacheDirPath(context.cacheDir.absolutePath)
                NativeInterop.setContentResolver(context.contentResolver)
                NativeInterop.setAssetManager(context.assets)
                NativeInterop.createVirtualMachine()
            }
            initialized = NativeInterop.isVirtualMachineCreated()
            if (!initialized) lastError = "Play! VM was not created (isVirtualMachineCreated=false)."
            Log.i(TAG, "initialize completed: vmCreated=$initialized")
            initialized
        } catch (error: Throwable) {
            lastStage = "initialize-exception"
            lastError = error.message ?: error.javaClass.name
            Log.e(TAG, "Play! VM initialization failed", error)
            false
        }
    }

    /**
     * Applies AetherV's renderer choice to Play!'s own preferences and verifies that the VM exists.
     * Play! has no software renderer on Android, so SOFTWARE falls back to OpenGL ES.
     */
    fun nativeInit(
        backendCode: Int,
        resolutionScale: Float,
        eeCycleRate: Int,
        cycleSkipMode: Int,
        mtvuEnabled: Boolean,
        asyncShader: Boolean
    ): Boolean {
        return try {
            val created = initialized && NativeInterop.isVirtualMachineCreated()
            if (!created) {
                lastStage = "native-init"
                val vmCreated = runCatching { NativeInterop.isVirtualMachineCreated() }.getOrDefault(false)
                lastError = "VM belum siap: initialized=$initialized, vmCreated=$vmCreated"
                Log.e(TAG, lastError!!)
                return false
            }
            val handler = if (backendCode == com.example.model.GraphicsBackend.VULKAN.ordinal) {
                GS_HANDLER_VULKAN
            } else {
                GS_HANDLER_OPENGL
            }
            runCatching {
                SettingsManager.setPreferenceInteger(PREF_VIDEO_GS_HANDLER, handler)
                SettingsManager.setPreferenceInteger(
                    PREF_OPENGL_RESOLUTION_FACTOR,
                    resolutionScale.roundToInt().coerceIn(1, 8)
                )
                NativeInterop.notifyPreferencesChanged()
            }.onFailure { Log.w(TAG, "Applying Play! preferences failed (non-fatal)", it) }
            lastStage = "vm-ready"
            Log.i(TAG, "VM ready; gsHandler=$handler scale=$resolutionScale")
            true
        } catch (error: Throwable) {
            lastStage = "native-init-exception"
            lastError = error.message ?: error.javaClass.name
            Log.e(TAG, "nativeInit failed", error)
            false
        }
    }

    /**
     * Attach/detach the render surface. Call from SurfaceHolder.surfaceChanged() (like upstream
     * EmulatorActivity), not from surfaceCreated(): the surface has no size/format yet there.
     */
    fun nativeSetSurface(surface: Surface?) {
        if (!initialized) return
        try {
            if (surface == null || !surface.isValid) {
                surfaceAttached = false
                currentSurface = null
                NativeInterop.pauseVirtualMachine()
                lastStage = "surface-detached"
                return
            }
            currentSurface = surface
            NativeInterop.setupGsHandler(surface)
            surfaceAttached = true
            lastStage = "surface-ready"
            if (bootCompleted && !userPaused) {
                NativeInterop.resumeVirtualMachine()
                lastStage = "running"
                Log.i(TAG, "Play! GS surface attached and VM resumed")
            } else {
                NativeInterop.pauseVirtualMachine()
                Log.i(TAG, "Play! GS surface attached; VM remains paused")
            }
        } catch (error: Throwable) {
            lastStage = "surface-exception"
            lastError = error.message ?: error.javaClass.name
            Log.e(TAG, "Failed to attach Play! GS surface", error)
            runCatching { NativeInterop.pauseVirtualMachine() }
        }
    }

    fun nativeLoadBiosFd(biosFd: Int): Boolean {
        // Play! supplies its own HLE BIOS and does not require a user BIOS image.
        return initialized && biosFd >= 0
    }

    /** Checks the SAF grant is still valid before native code tries (and silently fails) to open it. */
    private fun preflightReadable(uriString: String): String? {
        if (!uriString.startsWith("content://")) return null
        val context = appContext ?: return "Context belum tersedia."
        return try {
            val pfd = context.contentResolver.openFileDescriptor(Uri.parse(uriString), "r")
            if (pfd == null) {
                "File game tidak bisa dibuka (provider mengembalikan null)."
            } else {
                pfd.close()
                null
            }
        } catch (error: SecurityException) {
            "Izin akses file hilang. Pilih ulang file/folder game dari Library."
        } catch (error: Exception) {
            "File game tidak bisa dibaca: ${error.message ?: error.javaClass.simpleName}"
        }
    }

    fun nativeBootDiscUri(uri: String): Boolean {
        bootCompleted = false
        // A previous session's nativeStop() leaves the VM paused. A new boot must
        // clear that session state so the next attached Surface can start execution.
        userPaused = false
        if (!initialized || uri.isBlank()) {
            lastStage = "boot-precondition"
            lastError = "Boot dibatalkan: initialized=$initialized, uriBlank=${uri.isBlank()}"
            Log.e(TAG, lastError!!)
            return false
        }
        preflightReadable(uri)?.let { reason ->
            lastStage = "boot-preflight"
            lastError = reason
            Log.e(TAG, "Preflight failed: $reason")
            return false
        }
        return try {
            lastStage = "boot-disk-image"
            lastError = null
            val playPath = PlayBootPath.fromUriString(uri)
            // Match upstream Play! lifecycle: the VM is reset and left paused here. It is resumed
            // only after setupGsHandler() has attached a valid Surface.
            Log.i(TAG, "Calling Play! bootDiskImage; scheme=${Uri.parse(uri).scheme}")
            NativeInterop.bootDiskImage(playPath)
            lastStage = "boot-call-returned"
            bootCompleted = true
            lastMask = -1
            lastAxes.fill(Float.NaN)
            Log.i(TAG, "Play! bootDiskImage returned without Java exception")
            true
        } catch (error: Throwable) {
            lastStage = "boot-exception"
            lastError = error.message ?: error.javaClass.name
            Log.e(TAG, "Play! failed to boot disc URI: $uri", error)
            false
        }
    }

    fun nativeSendInput(
        buttonMask: Int,
        leftX: Float,
        leftY: Float,
        rightX: Float,
        rightY: Float
    ) {
        if (!initialized || !bootCompleted) return
        try {
            if (buttonMask != lastMask) {
                val changed = if (lastMask == -1) -1 else (buttonMask xor lastMask)
                buttonMap.forEachIndexed { ordinal, playButton ->
                    if ((changed and (1 shl ordinal)) != 0) {
                        InputManager.setButtonState(playButton, (buttonMask and (1 shl ordinal)) != 0)
                    }
                }
                lastMask = buttonMask
            }
            val axes = floatArrayOf(leftX, leftY, rightX, rightY)
            for (i in axes.indices) {
                val v = axes[i].coerceIn(-1f, 1f)
                if (lastAxes[i] != v) {
                    InputManager.setAxisState(i, v)
                    lastAxes[i] = v
                }
            }
        } catch (error: Throwable) {
            Log.e(TAG, "nativeSendInput failed", error)
        }
    }

    fun nativeStepFrame(fastForwardMultiplier: Int): Float = 0f

    /**
     * Apply renderer changes from the in-game graphics tab.
     * Play!'s Android JNI recreates the GS handler when setupGsHandler receives a
     * surface and the stored video.gshandler preference has changed.
     */
    @Synchronized
    fun applyGraphicsSettings(backendCode: Int, resolutionScale: Float): Boolean {
        if (!initialized || !NativeInterop.isVirtualMachineCreated()) return false
        return try {
            val handler = if (backendCode == com.example.model.GraphicsBackend.VULKAN.ordinal) {
                GS_HANDLER_VULKAN
            } else {
                GS_HANDLER_OPENGL
            }
            SettingsManager.setPreferenceInteger(PREF_VIDEO_GS_HANDLER, handler)
            SettingsManager.setPreferenceInteger(
                PREF_OPENGL_RESOLUTION_FACTOR,
                resolutionScale.roundToInt().coerceIn(1, 8)
            )
            SettingsManager.save()
            NativeInterop.notifyPreferencesChanged()

            val surface = currentSurface
            if (surface != null && surface.isValid) {
                val wasPaused = userPaused
                NativeInterop.pauseVirtualMachine()
                NativeInterop.setupGsHandler(surface)
                surfaceAttached = true
                if (bootCompleted && !wasPaused) NativeInterop.resumeVirtualMachine()
            }
            lastStage = "graphics-applied"
            lastError = null
            Log.i(TAG, "Applied graphics settings: handler=$handler scale=$resolutionScale")
            true
        } catch (error: Throwable) {
            lastStage = "graphics-apply-exception"
            lastError = error.message ?: error.javaClass.name
            Log.e(TAG, "Failed to apply in-game graphics settings", error)
            false
        }
    }

    /** Pause/resume only after a valid GS surface is attached. */
    fun setPaused(paused: Boolean) {
        userPaused = paused
        if (!initialized || !bootCompleted || !surfaceAttached) return
        runCatching {
            if (paused) {
                NativeInterop.pauseVirtualMachine()
                lastStage = "paused"
            } else {
                NativeInterop.resumeVirtualMachine()
                lastStage = "running"
            }
        }.onFailure {
            lastError = it.message ?: it.javaClass.name
            Log.e(TAG, "Failed to change Play! pause state", it)
        }
    }

    fun nativeStop() {
        bootCompleted = false
        surfaceAttached = false
        currentSurface = null
        userPaused = true
        if (initialized && NativeInterop.isVirtualMachineCreated()) {
            runCatching { NativeInterop.pauseVirtualMachine() }
        }
    }
}
