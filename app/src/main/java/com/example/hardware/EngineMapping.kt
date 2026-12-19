package com.example.hardware

import com.example.model.AspectRatioMode
import com.example.model.GraphicsBackend

/**
 * Pure mappings between AetherV settings/controls and the values ARMSX2's native layer expects.
 * Sources: ARMSX2 native-lib.cpp applyPadButton() (pad codes), pcsx2/Config.h (GSRendererType,
 * AspectRatioType). Kept free of Android/JNI types so JVM unit tests can verify them.
 */
object EngineMapping {
    /** GSRendererType values from pcsx2/Config.h. */
    const val RENDERER_OPENGL = 12
    const val RENDERER_SOFTWARE = 13
    const val RENDERER_VULKAN = 14

    /** AspectRatioType values from pcsx2/Config.h. */
    const val ASPECT_STRETCH = 0
    const val ASPECT_4_3 = 2
    const val ASPECT_16_9 = 3

    // Native pad codes accepted by NativeApp.setPadButton().
    const val STICK_L_UP = 110
    const val STICK_L_RIGHT = 111
    const val STICK_L_DOWN = 112
    const val STICK_L_LEFT = 113
    const val STICK_R_UP = 120
    const val STICK_R_RIGHT = 121
    const val STICK_R_DOWN = 122
    const val STICK_R_LEFT = 123
    const val MAX_RANGE = 32767

    fun rendererFor(backend: GraphicsBackend): Int = when (backend) {
        GraphicsBackend.VULKAN -> RENDERER_VULKAN
        GraphicsBackend.SOFTWARE -> RENDERER_SOFTWARE
        else -> RENDERER_OPENGL
    }

    fun aspectFor(mode: AspectRatioMode): Int = when (mode) {
        AspectRatioMode.RATIO_4_3 -> ASPECT_4_3
        AspectRatioMode.RATIO_16_9 -> ASPECT_16_9
        AspectRatioMode.STRETCH -> ASPECT_STRETCH
    }

    /** AetherV button -> native pad code (Android KeyEvent codes, per ARMSX2 applyPadButton). */
    fun padCode(button: Ps2Button): Int = when (button) {
        Ps2Button.UP -> 19
        Ps2Button.DOWN -> 20
        Ps2Button.LEFT -> 21
        Ps2Button.RIGHT -> 22
        Ps2Button.TRIANGLE -> 100
        Ps2Button.CIRCLE -> 97
        Ps2Button.CROSS -> 96
        Ps2Button.SQUARE -> 99
        Ps2Button.L1 -> 102
        Ps2Button.L2 -> 104
        Ps2Button.L3 -> 106
        Ps2Button.R1 -> 103
        Ps2Button.R2 -> 105
        Ps2Button.R3 -> 107
        Ps2Button.START -> 108
        Ps2Button.SELECT -> 109
    }

    /** Stick axis (-1..1) -> range 0..32767 for one direction; 0 means released. */
    fun axisRange(value: Float, positive: Boolean): Int {
        val v = if (positive) value else -value
        if (v <= 0f) return 0
        return (v.coerceAtMost(1f) * MAX_RANGE).toInt().coerceAtLeast(1)
    }

    /** AetherV EE cycle rate percent -> PCSX2 EECycleRate (-3..3: 50,60,75,100,130,180,300 %). */
    fun eeCycleRate(percent: Int): Int = when {
        percent <= 55 -> -3
        percent <= 65 -> -2
        percent <= 87 -> -1
        percent <= 115 -> 0
        percent <= 155 -> 1
        percent <= 240 -> 2
        else -> 3
    }
}
