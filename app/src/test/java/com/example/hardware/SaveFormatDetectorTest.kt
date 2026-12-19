package com.example.hardware

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SaveFormatDetectorTest {
    private fun ascii(s: String) = s.toByteArray(Charsets.ISO_8859_1)

    @Test fun recognisesPs2MemoryCardRegardlessOfExtension() {
        val h = ascii("Sony PS2 Memory Card Format 1.2.0.0")
        assertEquals(SaveFormat.PS2_MEMORY_CARD, SaveFormatDetector.detect(h, 8_388_608L))
        assertTrue(SaveFormat.PS2_MEMORY_CARD.supported)
    }

    @Test fun recognisesSingleSaveContainers() {
        assertEquals(SaveFormat.MAX, SaveFormatDetector.detect(ascii("Ps2PowerSave\u0000\u0000"), 20_000L))
        assertEquals(SaveFormat.CBS, SaveFormatDetector.detect(byteArrayOf(67, 70, 85, 0, 1, 2), 20_000L))
        assertEquals(SaveFormat.SHARKPORT, SaveFormatDetector.detect(ascii("\u000d\u0000\u0000\u0000SharkPortSave"), 9_000L))
        assertEquals(SaveFormat.PSV, SaveFormatDetector.detect(byteArrayOf(0, 'V'.code.toByte(), 'S'.code.toByte(), 'P'.code.toByte()), 9_000L))
        assertEquals(SaveFormat.PSU, SaveFormatDetector.detect(byteArrayOf(0x27, 0x84.toByte(), 0, 0), 10_240L))
        assertFalse(SaveFormat.PSU.supported)
    }

    @Test fun recognisesPs1CardAndUnknown() {
        assertEquals(SaveFormat.PS1_CARD, SaveFormatDetector.detect(byteArrayOf('M'.code.toByte(), 'C'.code.toByte(), 0, 0), 131_072L))
        assertEquals(SaveFormat.UNKNOWN, SaveFormatDetector.detect(ByteArray(64), 1234L))
        assertTrue(SaveFormatDetector.explain(SaveFormat.PSU).contains("save TUNGGAL"))
    }
}
