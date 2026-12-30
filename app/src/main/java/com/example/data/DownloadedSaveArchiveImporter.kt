package com.example.data

import android.content.Context
import android.net.Uri
import java.io.File
import java.util.zip.ZipInputStream

/**
 * Extracts only known PS2 save-file extensions from ZIP packages.
 * Limits entry count and expanded bytes to reduce archive-bomb risk.
 */
object DownloadedSaveArchiveImporter {
    private val saveExtensions = setOf("bin", "ps2", "mc2", "raw", "psu", "max", "cbs", "sps", "xps", "psv")
    private const val MAX_ENTRIES = 200
    private const val MAX_ENTRY_BYTES = 128L * 1024L * 1024L
    private const val MAX_TOTAL_BYTES = 512L * 1024L * 1024L

    fun extractZip(context: Context, source: Uri): List<Uri> {
        val outputDir = File(context.filesDir, "downloaded_game_saves").apply { mkdirs() }
        val extracted = mutableListOf<Uri>()
        var totalBytes = 0L
        var entries = 0

        context.contentResolver.openInputStream(source)?.use { raw ->
            ZipInputStream(raw).use { zip ->
                while (true) {
                    val entry = zip.nextEntry ?: break
                    entries++
                    if (entries > MAX_ENTRIES) throw IllegalArgumentException("Terlalu banyak file dalam ZIP")
                    if (!entry.isDirectory) {
                        val extension = entry.name.substringAfterLast('.', "").lowercase()
                        if (extension in saveExtensions) {
                            val safeName = entry.name.substringAfterLast('/')
                                .replace(Regex("[^A-Za-z0-9._-]"), "_")
                                .take(100)
                                .ifBlank { "save.$extension" }
                            val target = File(outputDir, "${System.currentTimeMillis()}_${extracted.size}_$safeName")
                            var entryBytes = 0L
                            target.outputStream().buffered().use { output ->
                                val buffer = ByteArray(32 * 1024)
                                while (true) {
                                    val count = zip.read(buffer)
                                    if (count < 0) break
                                    entryBytes += count
                                    totalBytes += count
                                    if (entryBytes > MAX_ENTRY_BYTES || totalBytes > MAX_TOTAL_BYTES) {
                                        target.delete()
                                        throw IllegalArgumentException("Ukuran hasil ekstrak ZIP melewati batas")
                                    }
                                    output.write(buffer, 0, count)
                                }
                            }
                            if (entryBytes > 0L) extracted += Uri.fromFile(target)
                            else target.delete()
                        }
                    }
                    zip.closeEntry()
                }
            }
        } ?: throw IllegalArgumentException("Arsip tidak dapat dibuka")

        return extracted
    }
}
