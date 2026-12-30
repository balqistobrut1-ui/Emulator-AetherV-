package com.example.hardware

import android.view.Surface

object Ps2NativeBridge {

    val isNativeCoreLoaded: Boolean
    val loadedCoreName: String

    init {
        var loaded = false
        var name = "Belum terpasang"
        for (candidate in listOf("aetherv_ps2", "PlayCore")) {
            try {
                System.loadLibrary(candidate)
                loaded = true
                name = "lib$candidate.so"
                break
            } catch (_: UnsatisfiedLinkError) {
                // Core .so belum tersedia di jniLibs/arm64-v8a
            }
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
