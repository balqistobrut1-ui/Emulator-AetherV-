package com.example.hardware

import android.view.Surface

/**
 * JNI boundary for the native PS2 engine.
 * The native library currently contains only a placeholder, not the ARMSX2 core.
 */
object Ps2NativeBridge {

    val isNativeCoreLoaded: Boolean
    val loadedCoreName: String

    init {
        var loaded = false
        var name = "Engine ARMSX2 belum terintegrasi"
        try {
            System.loadLibrary("aetherv_ps2")
            loaded = true
            name = "libaetherv_ps2.so (JNI placeholder, bukan core PS2)"
        } catch (_: UnsatisfiedLinkError) {
            // Native bridge is not packaged for this ABI.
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

    /** Returns measured core FPS; 0 means no native frame was executed. */
    external fun nativeStepFrame(fastForwardMultiplier: Int): Float

    external fun nativeStop()
}
