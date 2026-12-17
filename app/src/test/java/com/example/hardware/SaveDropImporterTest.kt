package com.example.hardware

import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class SaveDropImporterTest {
    @get:Rule val tmp = TemporaryFolder()

    /** Builds a .psu the way EMS tools do: dir entry, "." / "..", then files padded to 1024 bytes. */
    private fun buildPsu(dir: String, files: Map<String, ByteArray>): ByteArray {
        fun entry(mode: Int, size: Int, name: String): ByteArray {
            val b = ByteBuffer.allocate(512).order(ByteOrder.LITTLE_ENDIAN)
            b.putShort(0, mode.toShort()); b.putInt(4, size)
            name.toByteArray(Charsets.ISO_8859_1).forEachIndexed { i, v -> b.put(0x40 + i, v) }
            return b.array()
        }
        val out = java.io.ByteArrayOutputStream()
        out.write(entry(0x8427, files.size + 2, dir))
        out.write(entry(0x8427, 0, "."))
        out.write(entry(0x8427, 0, ".."))
        for ((n, d) in files) {
            out.write(entry(0x8497, d.size, n))
            out.write(d)
            out.write(ByteArray((1024 - d.size % 1024) % 1024))
        }
        return out.toByteArray()
    }

    @Test fun readsPsuRoundTrip() {
        val data = mapOf("icon.sys" to ByteArray(964) { 1 }, "BESLES-54322" to ByteArray(3000) { (it % 251).toByte() })
        val save = PsuReader.parse(buildPsu("BESLES-54322LEGOBAT", data))
        assertEquals("BESLES-54322LEGOBAT", save.dirName)
        assertEquals(2, save.files.size)
        assertTrue(save.files.first { it.first == "BESLES-54322" }.second.contentEquals(data["BESLES-54322"]))
    }

    @Test fun importsRawSaveFolderAndPsuAndSkipsJunk() {
        val drop = tmp.newFolder("saves")
        val card = File(tmp.root, "memcards/Mcd001")
        File(drop, "BASLUS-20000SAVE").also { it.mkdirs(); File(it, "icon.sys").writeBytes(ByteArray(10)); File(it, "data").writeBytes(ByteArray(5)) }
        File(drop, "game.psu").writeBytes(buildPsu("BISLPS-25000X", mapOf("icon.sys" to ByteArray(20))))
        File(drop, "notes.txt").writeText("hello")
        File(drop, "Junk").mkdirs()

        val report = SaveDropImporter.importAll(drop, card)
        assertTrue(File(card, "BASLUS-20000SAVE/icon.sys").isFile)
        assertTrue(File(card, "BISLPS-25000X/icon.sys").isFile)
        assertEquals(2, report.imported.size)
        assertEquals(2, report.skipped.size)
        assertFalse(File(drop, "game.psu").exists())
        assertTrue(File(drop, "_imported/game.psu").isFile)
    }

    @Test fun existingSaveIsBackedUpOutsideTheCard() {
        val drop = tmp.newFolder("saves2")
        val card = tmp.newFolder("card2")
        File(card, "BESLES-1").also { it.mkdirs(); File(it, "icon.sys").writeText("old") }
        File(drop, "BESLES-1").also { it.mkdirs(); File(it, "icon.sys").writeText("new") }
        SaveDropImporter.importAll(drop, card)
        assertEquals("new", File(card, "BESLES-1/icon.sys").readText())
        assertTrue(File(drop, "_backup").listFiles()!!.isNotEmpty())
        assertEquals(listOf("BESLES-1"), card.list()!!.toList())
    }

    @Test fun folderModeToggleKeepsSaves() {
        val mem = tmp.newFolder("mem")
        assertFalse(SaveDropImporter.isFolderModeEnabled(mem))
        SaveDropImporter.enableFolderMode(mem)
        File(SaveDropImporter.folderCard(mem), "BESLES-9").mkdirs()
        SaveDropImporter.disableFolderMode(mem)
        assertFalse(SaveDropImporter.isFolderModeEnabled(mem))
        SaveDropImporter.enableFolderMode(mem)
        assertTrue(File(SaveDropImporter.folderCard(mem), "BESLES-9").isDirectory)
    }
}
