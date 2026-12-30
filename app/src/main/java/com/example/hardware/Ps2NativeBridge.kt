package com.example.hardware

import android.view.Surface

object Ps2NativeBridge {

    val isNativeCoreLoaded: Boolean
    val loadedCoreName: String

    init {
        var loaded = false
        var name = "PCSX2 core belum lengkap"
        try {
            // Load dependencies before the AetherV JNI adapter.
            System.loadLibrary("SDL2")
            System.loadLibrary("emucore")
            System.loadLibrary("aetherv_ps2")
            loaded = true
            name = "PCSX2 ARM64 + AetherV JNI"
        } catch (_: UnsatisfiedLinkError) {
            // AetherV must not mistake its old JNI stub for a working PS2 emulator.
        }
        isNativeCoreLoaded = loaded
        loadedCoreName = name
    }

    external fun nativeInit(
        backendCode: Int,
        resolutionScale: Float,
        eeCycleRate: Int,
        cycleSkipMode: Int,
        mtvuEnabled: Boolean,
        asyncShader: Boolean
    ): Boolean

    external fun nativeSetSurface(surface: Surface?)

    external fun nativeLoadBiosFd(biosFd: Int): Boolean

    /** Attach a validated PS2 memory-card image to slot 1 or 2 before VM boot. */
    external fun nativeSetMemoryCardImage(slotNumber: Int, imagePath: String): Boolean

    /** Load a validated PCSX2 PNACH file before starting the VM. */
    external fun nativeLoadCheatFile(pnachPath: String): Boolean

    external fun nativeBootDiscFd(discFd: Int, isChd: Boolean): Boolean

    external fun nativeSendInput(
        buttonMask: Int,
        leftX: Float,
        leftY: Float,
        rightX: Float,
        rightY: Float
    )

    external fun nativeStepFrame(fastForwardMultiplier: Int): Float

    external fun nativeStop()
}
