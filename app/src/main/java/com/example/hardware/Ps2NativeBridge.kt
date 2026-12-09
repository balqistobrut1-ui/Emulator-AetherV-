package com.example.hardware

import android.content.Context
import android.util.Log
import android.view.Surface
import com.virtualapplications.play.InputManager
import com.virtualapplications.play.NativeInterop

/**
 * Thin adapter over the upstream Play! Android JNI API.
 * The emulator owns its VM/render/audio threads; AetherV only forwards lifecycle,
 * Surface, disc URI and controller state.
 */
object Ps2NativeBridge {
    val isNativeCoreLoaded: Boolean = runCatching {
        Class.forName("com.virtualapplications.play.NativeInterop")
        true
    }.getOrDefault(false)

    val loadedCoreName: String
        get() = if (isNativeCoreLoaded) "libPlay.so" else "Belum terpasang"

    @Volatile
    private var initialized = false

    @Volatile
    var lastError: String? = null
        private set

    @Volatile
    var lastStage: String = "Belum dimulai"
        private set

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
            if (!NativeInterop.isVirtualMachineCreated()) {
                NativeInterop.setFilesDirPath(context.filesDir.absolutePath)
                NativeInterop.setCacheDirPath(context.cacheDir.absolutePath)
                NativeInterop.setContentResolver(context.contentResolver)
                NativeInterop.setAssetManager(context.assets)
                NativeInterop.createVirtualMachine()
            }
            initialized = NativeInterop.isVirtualMachineCreated()
            if (!initialized) lastError = "Play! VM was not created (isVirtualMachineCreated=false)."
            Log.i("AetherVNative", "initialize completed: vmCreated=$initialized")
            initialized
        } catch (error: Throwable) {
            lastStage = "initialize-exception"
            lastError = error.message ?: error.javaClass.name
            Log.e("AetherVNative", "Play! VM initialization failed", error)
            false
        }
    }

    fun nativeInit(
        backendCode: Int,
        resolutionScale: Float,
        eeCycleRate: Int,
        cycleSkipMode: Int,
        mtvuEnabled: Boolean,
        asyncShader: Boolean
    ): Boolean {
        // Play! currently selects its renderer/audio preferences through its own AppConfig.
        return try {
            val created = initialized && NativeInterop.isVirtualMachineCreated()
            if (!created) {
                lastStage = "native-init"
                val vmCreated = runCatching { NativeInterop.isVirtualMachineCreated() }.getOrDefault(false)
                lastError = "VM belum siap: initialized=$initialized, vmCreated=$vmCreated"
                Log.e("AetherVNative", lastError!!)
            } else {
                lastStage = "vm-ready"
                Log.i("AetherVNative", "VM ready")
            }
            created
        } catch (error: Throwable) {
            lastStage = "native-init-exception"
            lastError = error.message ?: error.javaClass.name
            Log.e("AetherVNative", "nativeInit failed", error)
            false
        }
    }

    fun nativeSetSurface(surface: Surface?) {
        if (!initialized) return
        try {
            if (surface == null || !surface.isValid) {
                NativeInterop.pauseVirtualMachine()
                return
            }
            NativeInterop.setupGsHandler(surface)
            NativeInterop.resumeVirtualMachine()
            lastStage = "surface-ready"
            Log.i("AetherVNative", "Play! GS surface attached and VM resumed")
        } catch (error: Throwable) {
            lastStage = "surface-exception"
            lastError = error.message ?: error.javaClass.name
            Log.e("AetherVNative", "Failed to attach Play! GS surface", error)
            runCatching { NativeInterop.pauseVirtualMachine() }
        }
    }

    fun nativeLoadBiosFd(biosFd: Int): Boolean {
        // Play! supplies its own HLE BIOS and does not require a user BIOS image.
        return initialized && biosFd >= 0
    }

    fun nativeBootDiscUri(uri: String): Boolean {
        if (!initialized || uri.isBlank()) {
            lastStage = "boot-precondition"
            lastError = "Boot dibatalkan: initialized=$initialized, uriBlank=${uri.isBlank()}"
            Log.e("AetherVNative", lastError!!)
            return false
        }
        return try {
            lastStage = "boot-disk-image"
            lastError = null
            // Match upstream Play! lifecycle: boot the disc while paused.
            // The VM must only resume after setupGsHandler() has attached a valid Surface.
            Log.i("AetherVNative", "Calling Play! bootDiskImage; uriScheme=${runCatching { android.net.Uri.parse(uri).scheme }.getOrNull()}")
            NativeInterop.bootDiskImage(uri)
            lastStage = "boot-call-returned"
            Log.i("AetherVNative", "Play! bootDiskImage returned without Java exception")
            true
        } catch (error: Throwable) {
            lastStage = "boot-exception"
            lastError = error.message ?: error.javaClass.name
            Log.e("AetherVNative", "Play! failed to boot disc URI: $uri", error)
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
        if (!initialized) return
        // AetherV Ps2Button ordinal -> Play! InputManagerConstants button IDs.
        val buttonMap = intArrayOf(4, 5, 6, 7, 11, 12, 13, 10, 14, 15, 16, 17, 18, 19, 9, 8)
        buttonMap.forEachIndexed { ordinal, playButton ->
            InputManager.setButtonState(playButton, (buttonMask and (1 shl ordinal)) != 0)
        }
        InputManager.setAxisState(0, leftX.coerceIn(-1f, 1f))
        InputManager.setAxisState(1, leftY.coerceIn(-1f, 1f))
        InputManager.setAxisState(2, rightX.coerceIn(-1f, 1f))
        InputManager.setAxisState(3, rightY.coerceIn(-1f, 1f))
    }

    fun nativeStepFrame(fastForwardMultiplier: Int): Float = 0f

    fun nativeStop() {
        if (initialized && NativeInterop.isVirtualMachineCreated()) {
            runCatching { NativeInterop.pauseVirtualMachine() }
        }
    }
}
