package com.example.hardware

import com.example.model.AspectRatioMode
import com.example.model.GraphicsBackend
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Verifies the AetherV -> ARMSX2 value mappings against constants taken from the ARMSX2 sources. */
class EngineMappingTest {
    @Test fun renderersMatchGsRendererType() {
        assertEquals(14, EngineMapping.rendererFor(GraphicsBackend.VULKAN))
        assertEquals(12, EngineMapping.rendererFor(GraphicsBackend.OPENGL_ES))
        assertEquals(13, EngineMapping.rendererFor(GraphicsBackend.SOFTWARE))
        assertEquals(12, EngineMapping.rendererFor(GraphicsBackend.AUTO))
    }

    @Test fun aspectRatiosMatchAspectRatioType() {
        assertEquals(0, EngineMapping.aspectFor(AspectRatioMode.STRETCH))
        assertEquals(2, EngineMapping.aspectFor(AspectRatioMode.RATIO_4_3))
        assertEquals(3, EngineMapping.aspectFor(AspectRatioMode.RATIO_16_9))
    }

    @Test fun everyButtonHasADistinctNativeCode() {
        val codes = Ps2Button.entries.map { EngineMapping.padCode(it) }
        assertEquals(codes.size, codes.toSet().size)
        assertEquals(96, EngineMapping.padCode(Ps2Button.CROSS))
        assertEquals(97, EngineMapping.padCode(Ps2Button.CIRCLE))
        assertEquals(99, EngineMapping.padCode(Ps2Button.SQUARE))
        assertEquals(100, EngineMapping.padCode(Ps2Button.TRIANGLE))
        assertEquals(19, EngineMapping.padCode(Ps2Button.UP))
        assertEquals(108, EngineMapping.padCode(Ps2Button.START))
        assertEquals(109, EngineMapping.padCode(Ps2Button.SELECT))
    }

    @Test fun axisRangeIsDirectionalAndClamped() {
        assertEquals(0, EngineMapping.axisRange(0f, true))
        assertEquals(0, EngineMapping.axisRange(-0.5f, true))
        assertEquals(32767, EngineMapping.axisRange(1f, true))
        assertEquals(32767, EngineMapping.axisRange(5f, true))
        assertEquals(32767, EngineMapping.axisRange(-1f, false))
        assertTrue(EngineMapping.axisRange(0.001f, true) >= 1)
    }

    @Test fun eeCycleRateMapsToPcsx2Steps() {
        assertEquals(-3, EngineMapping.eeCycleRate(50))
        assertEquals(-1, EngineMapping.eeCycleRate(75))
        assertEquals(0, EngineMapping.eeCycleRate(100))
        assertEquals(1, EngineMapping.eeCycleRate(130))
    }
}
