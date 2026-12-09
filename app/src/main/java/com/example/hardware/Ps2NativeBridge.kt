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

    @Synchronized
    fun initialize(context: Context): Boolean {
        if (!isNativeCoreLoaded) return false
        return try {
            lastError = null
            if (!NativeInterop.isVirtualMachineCreated()) {
                NativeInterop.setFilesDirPath(context.filesDir.absolutePath)
                NativeInterop.setCacheDirPath(context.cacheDir.absolutePath)
                NativeInterop.setContentResolver(context.contentResolver)
                NativeInterop.setAssetManager(context.assets)
                NativeInterop.createVirtualMachine()
            }
            initialized = NativeInterop.isVirtualMachineCreated()
            if (!initialized) lastError = "Play! VM was not created."
            initialized
        } catch (error: Throwable) {
            lastError = error.message ?: error.javaClass.simpleName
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
        return initialized && NativeInterop.isVirtualMachineCreated()
    }

    fun nativeSetSurface(surface: Surface?) {
        if (!initialized) return
        if (surface == null || !surface.isValid) {
            runCatching { NativeInterop.pauseVirtualMachine() }
            return
        }
        NativeInterop.setupGsHandler(surface)
        NativeInterop.resumeVirtualMachine()
    }

    fun nativeLoadBiosFd(biosFd: Int): Boolean {
        // Play! supplies its own HLE BIOS and does not require a user BIOS image.
        return initialized && biosFd >= 0
    }

    fun nativeBootDiscUri(uri: String): Boolean {
        if (!initialized || uri.isBlank()) return false
        return try {
            lastError = null
            // Match upstream Play! lifecycle: boot the disc while paused.
            // The VM must only resume after setupGsHandler() has attached a valid Surface.
            NativeInterop.bootDiskImage(uri)
            true
        } catch (error: Throwable) {
            lastError = error.message ?: error.javaClass.simpleName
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
