package com.example

import com.example.hardware.PnachCheatParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PnachCheatParserTest {
    @Test
    fun parsesEnabledAndDisabledEePatches() {
        val parsed = PnachCheatParser.parse(
            """
            gametitle=Example PS2 Game
            author=AetherV
            comment=Test patch file
            patch=1,EE,00345678,word,00000001
            patch=0,EE,0034567C,short,0000ABCD
            """.trimIndent()
        )

        assertEquals("Example PS2 Game", parsed.gameTitle)
        assertEquals(2, parsed.patches.size)
        assertTrue(parsed.patches[0].enabled)
        assertEquals(0x00345678L, parsed.patches[0].address)
        assertEquals(1uL, parsed.patches[0].value)
        assertFalse(parsed.patches[1].enabled)
        assertEquals("short", parsed.patches[1].format)
    }

    @Test
    fun rejectsUnknownCommandsAndOverflow() {
        val unknown = runCatching {
            PnachCheatParser.parse("enable_all=true")
        }
        val overflow = runCatching {
            PnachCheatParser.parse("patch=1,EE,00100000,byte,00000100")
        }
        assertTrue(unknown.isFailure)
        assertTrue(overflow.isFailure)
    }

    @Test
    fun ignoresBlankAndCommentLines() {
        val parsed = PnachCheatParser.parse(
            """
            // header comment
            # another comment
            gametitle=Minimal
            patch=1,IOP,00001000,byte,0000007F // inline comment
            """.trimIndent()
        )
        assertEquals(1, parsed.patches.size)
        assertEquals("IOP", parsed.patches.single().cpu)
    }


    @Test
    fun togglesOnlySelectedPatchAndPreservesOtherLines() {
        val source = """
            gametitle=Toggle Test
            patch=1,EE,00100000,word,00000001 // first
            patch=0,IOP,00100004,byte,0000007F
        """.trimIndent()

        val updated = PnachCheatParser.setPatchEnabled(source, 0, false)
        val parsed = PnachCheatParser.parse(updated)

        assertFalse(parsed.patches[0].enabled)
        assertFalse(parsed.patches[1].enabled)
        assertTrue(updated.contains("patch=0,EE,00100000,word,00000001 // first"))
        assertTrue(updated.contains("gametitle=Toggle Test"))
    }

    @Test
    fun rejectsPatchToggleOutsideList() {
        val source = "patch=1,EE,00100000,word,00000001"
        assertTrue(runCatching {
            PnachCheatParser.setPatchEnabled(source, 1, false)
        }.isFailure)
    }

    @Test
    fun acceptsUnsignedDoubleWordValues() {
        val parsed = PnachCheatParser.parse(
            "patch=1,EE,00100000,double,FFFFFFFFFFFFFFFF"
        )
        assertEquals(ULong.MAX_VALUE, parsed.patches.single().value)
    }
}
