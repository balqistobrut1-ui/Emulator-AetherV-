package com.example.hardware

import org.junit.Assert.assertEquals
import org.junit.Test

class PlayBootPathTest {
    private val raw = "content://com.android.externalstorage.documents/document/primary%3AGames%2Fgame.iso"

    @Test
    fun doubleSlashUriBecomesSingleSlashPath() {
        assertEquals(
            "content:/com.android.externalstorage.documents/document/primary%3AGames%2Fgame.iso",
            PlayBootPath.fromUriString(raw)
        )
    }

    @Test
    fun playReconstructionRoundTripsToOriginalUri() {
        assertEquals(raw, PlayBootPath.rebuildLikePlay(PlayBootPath.fromUriString(raw)))
    }

    @Test
    fun alreadySingleSlashAndPlainPathsAreUntouched() {
        assertEquals("content:/a/b", PlayBootPath.fromUriString("content:/a/b"))
        assertEquals("/storage/emulated/0/game.iso", PlayBootPath.fromUriString("/storage/emulated/0/game.iso"))
    }
}
