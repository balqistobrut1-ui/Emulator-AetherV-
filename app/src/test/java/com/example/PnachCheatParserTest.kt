package com.example

import com.example.hardware.PnachCheatParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PnachCheatParserTest {
    @Test
    fun parsesLegacyPatchLinesAndPlaceSemantics() {
        val parsed = PnachCheatParser.parse(
            """
            gametitle=Example PS2 Game
            comment=Legacy patch file
            patch=0,EE,00345678,word,00000001
            patch=1,EE,0034567C,short,ABCD
            """.trimIndent()
        )

        assertEquals("Example PS2 Game", parsed.gameTitle)
        assertEquals(2, parsed.patches.size)
        assertTrue(parsed.patches[0].enabled)
        assertEquals(0, parsed.patches[0].place)
        assertEquals(0x00345678L, parsed.patches[0].address)
        assertEquals("00000001", parsed.patches[0].value)
        assertEquals(1, parsed.patches[1].place)
        assertEquals("short", parsed.patches[1].format)
    }

    @Test
    fun parsesGroupsDescriptionsAndModernDataTypes() {
        val parsed = PnachCheatParser.parse(
            """
            gametitle=Modern PNACH
            [Cheats\\Infinite Health]
            description=Never lose health
            author=AetherV
            patch=1,EE,00100000,bytes,48656C6C6F20576F726C642100
            [Cheats\\Large Value]
            patch=2,IOP,00100008,bedouble,FFFFFFFFFFFFFFFF
            """.trimIndent()
        )

        assertEquals(2, parsed.patches.size)
        assertEquals("Cheats\\Infinite Health", parsed.patches[0].group)
        assertEquals("bytes", parsed.patches[0].format)
        assertEquals("48656C6C6F20576F726C642100", parsed.patches[0].value)
        assertEquals(2, parsed.patches[1].place)
        assertEquals("bedouble", parsed.patches[1].format)
        assertEquals("Cheats\\Large Value", parsed.patches[1].group)
    }

    @Test
    fun parsesDynamicPatchEntries() {
        val parsed = PnachCheatParser.parse(
            """
            gametitle=Dynamic
            dpatch=0,2,1,0,0040F809,4,0200202D,0,00000000
            """.trimIndent()
        )
        assertEquals("dpatch", parsed.patches.single().format)
        assertEquals("RAW", parsed.patches.single().cpu)
    }

    @Test
    fun togglesPatchWithoutChangingItsPlaceValue() {
        val source = """
            gametitle=Toggle Test
            patch=0,EE,00100000,word,00000001 // first
            patch=1,IOP,00100004,byte,7F
        """.trimIndent()

        val disabled = PnachCheatParser.setPatchEnabled(source, 0, false)
        val disabledParsed = PnachCheatParser.parse(disabled)
        assertFalse(disabledParsed.patches[0].enabled)
        assertTrue(disabledParsed.patches[1].enabled)
        assertTrue(disabled.contains("// AETHERV_DISABLED: patch=0,EE,00100000,word,00000001 // first"))

        val enabled = PnachCheatParser.setPatchEnabled(disabled, 0, true)
        val enabledParsed = PnachCheatParser.parse(enabled)
        assertTrue(enabledParsed.patches[0].enabled)
        assertEquals(0, enabledParsed.patches[0].place)
        assertTrue(enabled.contains("patch=0,EE,00100000,word,00000001 // first"))
    }

    @Test
    fun rejectsUnknownCommandsAndInvalidValues() {
        val unknown = runCatching { PnachCheatParser.parse("enable_all=true") }
        val overflow = runCatching {
            PnachCheatParser.parse("patch=1,EE,00100000,byte,00000100")
        }
        val oddByteArray = runCatching {
            PnachCheatParser.parse("patch=1,EE,00100000,bytes,ABC")
        }
        val invalidPlace = runCatching {
            PnachCheatParser.parse("patch=4,EE,00100000,word,00000001")
        }
        assertTrue(unknown.isFailure)
        assertTrue(overflow.isFailure)
        assertTrue(oddByteArray.isFailure)
        assertTrue(invalidPlace.isFailure)
    }

    @Test
    fun rejectsPatchToggleOutsideList() {
        val source = "patch=1,EE,00100000,word,00000001"
        assertTrue(runCatching {
            PnachCheatParser.setPatchEnabled(source, 1, false)
        }.isFailure)
    }
}
