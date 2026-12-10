package com.example.ui.components

import com.example.hardware.Ps2Button
import org.junit.Assert.assertEquals
import org.junit.Test

class DpadDirectionsTest {
    private val s = 100f

    @Test fun centerIsDeadZone() = assertEquals(emptySet<Ps2Button>(), dpadDirections(50f, 50f, s, s))
    @Test fun upDownLeftRight() {
        assertEquals(setOf(Ps2Button.UP), dpadDirections(50f, 5f, s, s))
        assertEquals(setOf(Ps2Button.DOWN), dpadDirections(50f, 95f, s, s))
        assertEquals(setOf(Ps2Button.LEFT), dpadDirections(5f, 50f, s, s))
        assertEquals(setOf(Ps2Button.RIGHT), dpadDirections(95f, 50f, s, s))
    }
    @Test fun diagonalsPressTwoDirections() {
        assertEquals(setOf(Ps2Button.UP, Ps2Button.LEFT), dpadDirections(15f, 15f, s, s))
        assertEquals(setOf(Ps2Button.DOWN, Ps2Button.RIGHT), dpadDirections(85f, 85f, s, s))
    }
}
