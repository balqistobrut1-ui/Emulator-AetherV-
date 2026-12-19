package com.example.ui.components

import com.example.hardware.Ps2Button
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.min

/**
 * Maps a touch position inside the D-pad box to the set of directions it presses.
 * Supports 8-way input (diagonals press two directions) with a small centre dead zone.
 */
internal fun dpadDirections(x: Float, y: Float, width: Float, height: Float): Set<Ps2Button> {
    val dx = x - width / 2f
    val dy = y - height / 2f
    val half = min(width, height) / 2f
    if (hypot(dx, dy) < half * 0.16f) return emptySet()
    val ax = abs(dx)
    val ay = abs(dy)
    val tan225 = 0.414f
    val result = mutableSetOf<Ps2Button>()
    if (dx < 0 && ax > ay * tan225) result += Ps2Button.LEFT
    if (dx > 0 && ax > ay * tan225) result += Ps2Button.RIGHT
    if (dy < 0 && ay > ax * tan225) result += Ps2Button.UP
    if (dy > 0 && ay > ax * tan225) result += Ps2Button.DOWN
    return result
}
