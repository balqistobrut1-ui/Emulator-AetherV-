package com.example.hardware

import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class MemoryCardFormatTest {
    private val magic = "Sony PS2 Memory Card Format 1.2.0.0".toByteArray(Charsets.US_ASCII)

    @Test fun acceptsRealCardSizes() {
        assertNull(MemoryCardFormat.validate(8_388_608L, magic))
        assertNull(MemoryCardFormat.validate(8_650_752L, magic))
        assertNull(MemoryCardFormat.validate(33_554_432L, magic))
    }

    @Test fun rejectsWrongHeaderOrSize() {
        assertNotNull(MemoryCardFormat.validate(8_388_608L, ByteArray(64)))
        assertNotNull(MemoryCardFormat.validate(8_388_608L, "PK\u0003\u0004".toByteArray()))
        assertNotNull(MemoryCardFormat.validate(1_000_000L, magic))
    }
}
