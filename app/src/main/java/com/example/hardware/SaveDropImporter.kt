package com.example.hardware

import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder

/** One save extracted from an EMS .psu file: the save directory name and its files. */
class PsuSave(val dirName: String, val files: List<Pair<String, ByteArray>>)

/**
 * Reader for .psu (EMS Adapter) single saves. Layout: a sequence of 512-byte entries (mode u16 @0,
 * size u32 @4, name @0x40); the first entry is the save directory (size = number of entries that
 * follow, including "." and ".."), each file entry is followed by its data padded to 1024 bytes.
 */
object PsuReader {
    private const val ENTRY = 512
    private const val NAME_OFFSET = 0x40
    private const val MODE_DIR = 0x0020
    private const val MODE_FILE = 0x0010
    private const val MAX_FILE = 16 * 1024 * 1024
    private const val MAX_ENTRIES = 512

    fun sanitize(name: String): String {
        val clean = name.filter { it.code >= 32 && it != '/' && it != '\\' }.trim()
        require(clean.isNotEmpty() && clean != "." && clean != "..") { "Nama save tidak valid" }
        return clean
    }

    fun parse(bytes: ByteArray): PsuSave {
        require(bytes.size >= ENTRY * 3) { "File PSU terlalu kecil" }
        val bb = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        fun mode(off: Int) = bb.getShort(off).toInt() and 0xFFFF
        fun size(off: Int) = bb.getInt(off + 4)
        fun name(off: Int): String {
            val start = off + NAME_OFFSET
            val limit = off + ENTRY
            var end = start
            while (end < limit && bytes[end] != 0.toByte()) end++
            return String(bytes, start, end - start, Charsets.ISO_8859_1)
        }

        require((mode(0) and MODE_DIR) != 0) { "Header PSU tidak valid (entri pertama bukan direktori)" }
        val dirName = sanitize(name(0))
        val count = size(0)
        require(count in 2..MAX_ENTRIES) { "Jumlah entri PSU tidak masuk akal ($count)" }

        var pos = ENTRY
        val files = ArrayList<Pair<String, ByteArray>>()
        repeat(count) {
            require(pos + ENTRY <= bytes.size) { "File PSU terpotong" }
            val m = mode(pos)
            val sz = size(pos)
            val n = name(pos)
            pos += ENTRY
            if ((m and MODE_FILE) != 0) {
                require(sz in 0..MAX_FILE) { "Ukuran file di dalam PSU tidak valid" }
                require(pos + sz <= bytes.size) { "File PSU terpotong" }
                files += sanitize(n) to bytes.copyOfRange(pos, pos + sz)
                pos += sz + ((1024 - sz % 1024) % 1024)
            }
        }
        require(files.isNotEmpty()) { "PSU tidak berisi file" }
        return PsuSave(dirName, files)
    }
}

/**
 * "Drop folder" for save data. Anything put into <data root>/saves is merged into the folder-type
 * memory card (<data root>/memcards/Mcd001): raw save folders such as BESLES-54322... / BASLUS-... /
 * BISLPS-..., and .psu files. The core treats a memory card path that is a directory as a folder card.
 * Pure java.io so it can be unit-tested on the JVM.
 */
object SaveDropImporter {
    const val FOLDER_CARD_NAME = "Mcd001"

    class Report(val imported: List<String>, val skipped: List<String>) {
        fun summary(): String {
            if (imported.isEmpty() && skipped.isEmpty()) return "Folder saves kosong: tidak ada yang diimpor."
            val parts = ArrayList<String>()
            if (imported.isNotEmpty()) parts += "Diimpor (${imported.size}): ${imported.joinToString(", ")}"
            if (skipped.isNotEmpty()) parts += "Dilewati (${skipped.size}): ${skipped.joinToString("; ")}"
            return parts.joinToString(". ")
        }
    }

    fun folderCard(memcardDir: File) = File(memcardDir, FOLDER_CARD_NAME)

    fun isFolderModeEnabled(memcardDir: File): Boolean = folderCard(memcardDir).isDirectory

    fun enableFolderMode(memcardDir: File) {
        val card = folderCard(memcardDir)
        if (card.isDirectory) return
        val off = File(memcardDir, "$FOLDER_CARD_NAME.off")
        if (off.isDirectory) off.renameTo(card) else card.mkdirs()
    }

    /** Switches back to the .ps2 file card without deleting any dropped save. */
    fun disableFolderMode(memcardDir: File) {
        val card = folderCard(memcardDir)
        if (card.isDirectory) card.renameTo(File(memcardDir, "$FOLDER_CARD_NAME.off"))
    }

    private fun visible(f: File) = !f.name.startsWith("_") && !f.name.startsWith(".")

    fun pendingCount(dropDir: File): Int = dropDir.listFiles()?.count { visible(it) } ?: 0

    fun importAll(dropDir: File, cardDir: File): Report {
        dropDir.mkdirs()
        cardDir.mkdirs()
        val imported = ArrayList<String>()
        val skipped = ArrayList<String>()
        val doneDir = File(dropDir, "_imported")
        val backupDir = File(dropDir, "_backup")
        val entries = dropDir.listFiles()?.filter { visible(it) }?.sortedBy { it.name } ?: emptyList()
        for (entry in entries) {
            try {
                imported += if (entry.isDirectory) importDirectory(entry, cardDir, backupDir)
                else importFile(entry, cardDir, backupDir)
                moveAside(entry, doneDir)
            } catch (e: Exception) {
                skipped += "${entry.name}: ${e.message ?: e.javaClass.simpleName}"
            }
        }
        return Report(imported, skipped)
    }

    private fun isSaveDir(dir: File): Boolean =
        dir.listFiles()?.any { it.isFile && it.name.equals("icon.sys", ignoreCase = true) } == true

    private fun importDirectory(dir: File, cardDir: File, backupDir: File): List<String> {
        if (isSaveDir(dir)) {
            copySave(dir, cardDir, backupDir)
            return listOf(dir.name)
        }
        // A container folder holding several saves (e.g. a whole card exported as folders).
        val children = dir.listFiles()?.filter { it.isDirectory && isSaveDir(it) }.orEmpty()
        require(children.isNotEmpty()) { "bukan folder save PS2 (tidak ada icon.sys)" }
        children.forEach { copySave(it, cardDir, backupDir) }
        return children.map { it.name }
    }

    private fun copySave(src: File, cardDir: File, backupDir: File) {
        val target = File(cardDir, PsuReader.sanitize(src.name))
        backupIfExists(target, backupDir)
        src.copyRecursively(target, overwrite = true)
    }

    private fun importFile(file: File, cardDir: File, backupDir: File): List<String> {
        val head = file.inputStream().use { stream ->
            val buffer = ByteArray(64)
            val read = stream.read(buffer)
            if (read <= 0) ByteArray(0) else buffer.copyOf(read)
        }
        val format = SaveFormatDetector.detect(head, file.length())
        when (format) {
            SaveFormat.PSU -> {
                require(file.length() <= 64L * 1024 * 1024) { "File PSU terlalu besar" }
                val save = PsuReader.parse(file.readBytes())
                val target = File(cardDir, save.dirName)
                backupIfExists(target, backupDir)
                target.mkdirs()
                save.files.forEach { (name, data) -> File(target, name).writeBytes(data) }
                return listOf(save.dirName)
            }
            SaveFormat.PS2_MEMORY_CARD ->
                throw IllegalArgumentException("ini memory card utuh; pakai tombol Import Memory Card")
            else -> throw IllegalArgumentException(SaveFormatDetector.explain(format))
        }
    }

    private fun backupIfExists(target: File, backupDir: File) {
        if (!target.exists()) return
        // Backups live outside the card folder, otherwise they would show up as extra saves on the card.
        backupDir.mkdirs()
        val backup = File(backupDir, "${target.name}-${System.currentTimeMillis()}")
        if (!target.renameTo(backup)) {
            target.copyRecursively(backup, overwrite = true)
            target.deleteRecursively()
        }
    }

    private fun moveAside(entry: File, doneDir: File) {
        doneDir.mkdirs()
        var target = File(doneDir, entry.name)
        if (target.exists()) target = File(doneDir, "${System.currentTimeMillis()}-${entry.name}")
        if (!entry.renameTo(target)) {
            entry.copyRecursively(target, overwrite = true)
            entry.deleteRecursively()
        }
    }
}
