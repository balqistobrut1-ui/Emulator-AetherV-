package com.example.hardware

import android.view.Surface

object Ps2NativeBridge {

    val isNativeCoreLoaded: Boolean
    val loadedCoreName: String

    init {
        var loaded = false
        var name = "Belum terpasang"
        for (candidate in listOf("aetherv_ps2")) {
            try {
                System.loadLibrary(candidate)
                loaded = true
                name = "lib$candidate.so"
                break
            } catch (_: UnsatisfiedLinkError) {
                // AetherV ARM64 core belum tersedia di APK.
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
