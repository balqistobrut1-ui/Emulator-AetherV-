package com.example.data

import android.content.Context
import android.net.Uri
import com.example.hardware.PnachCheatParser
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Stores one validated PCSX2 PNACH file per game serial. */
object PnachCheatFileManager {
    private const val MAX_FILE_BYTES = 1024L * 1024L

    data class StoredCheatFile(
        val fileName: String,
        val absolutePath: String,
        val parsed: PnachCheatParser.CheatFile
    )

    suspend fun importFile(
        context: Context,
        gameSerial: String,
        source: Uri
    ): StoredCheatFile = withContext(Dispatchers.IO) {
        val bytes = context.contentResolver.openInputStream(source)?.use { input ->
            val output = java.io.ByteArrayOutputStream()
            val buffer = ByteArray(8192)
            var total = 0L
            while (true) {
                val count = input.read(buffer)
                if (count < 0) break
                total += count
                require(total <= MAX_FILE_BYTES) { "File cheat melebihi batas 1 MB." }
                output.write(buffer, 0, count)
            }
            output.toByteArray()
        } ?: error("File cheat tidak dapat dibuka.")

        require(bytes.isNotEmpty()) { "File cheat kosong." }
        val text = bytes.toString(Charsets.UTF_8).removePrefix("\uFEFF")
        val parsed = PnachCheatParser.parse(text)
        val safeSerial = gameSerial.filter { it.isLetterOrDigit() || it == '-' || it == '_' }
            .ifBlank { "unknown-game" }
        val directory = File(context.filesDir, "cheats").apply {
            if (!exists() && !mkdirs()) error("Folder cheat gagal dibuat.")
        }
        val target = File(directory, "$safeSerial.pnach")
        val staged = File(directory, "$safeSerial.pnach.tmp")
        val backup = File(directory, "$safeSerial.pnach.bak")
        staged.writeText(text, Charsets.UTF_8)
        if (backup.exists()) backup.delete()
        if (target.exists() && !target.renameTo(backup)) {
            staged.delete()
            error("Backup file cheat lama gagal dibuat.")
        }
        if (!staged.renameTo(target)) {
            staged.delete()
            if (backup.exists()) backup.renameTo(target)
            error("File cheat baru gagal disimpan; file lama dipulihkan.")
        }
        backup.delete()
        StoredCheatFile(target.name, target.absolutePath, parsed)
    }


    suspend fun setPatchEnabled(
        context: Context,
        gameSerial: String,
        elfCrc: String,
        patchIndex: Int,
        enabled: Boolean
    ): StoredCheatFile = withContext(Dispatchers.IO) {
        val safeSerial = gameSerial.filter { it.isLetterOrDigit() || it == '-' || it == '_' }
            .ifBlank { "unknown-game" }
        val directory = File(context.filesDir, "cheats")
        val source = File(directory, "$safeSerial.pnach")
        require(source.isFile) { "File cheat game ini belum diimpor." }
        require(source.length() in 1L..MAX_FILE_BYTES) { "Ukuran file cheat tidak valid." }

        val original = source.readText(Charsets.UTF_8)
        val updatedText = PnachCheatParser.setPatchEnabled(original, patchIndex, enabled)
        val newParsed = PnachCheatParser.parse(updatedText)
        val crc = elfCrc.uppercase().takeIf { it.matches(Regex("[0-9A-F]{8}")) }
        val targets = buildList {
            add(source)
            if (crc != null) {
                add(File(directory, "$crc.pnach"))
                add(File(directory, "${safeSerial}_$crc.pnach"))
            }
        }.distinctBy { it.name }.filter { it == source || it.isFile }

        targets.forEach { target ->
            val staged = File(directory, target.name + ".tmp")
            val backup = File(directory, target.name + ".bak")
            staged.writeText(updatedText, Charsets.UTF_8)
            if (backup.exists()) backup.delete()
            if (!target.renameTo(backup)) {
                staged.delete()
                error("Backup file cheat ${target.name} gagal dibuat.")
            }
            if (!staged.renameTo(target)) {
                staged.delete()
                backup.renameTo(target)
                error("Penyimpanan ${target.name} gagal; file lama dipulihkan.")
            }
            backup.delete()
        }

        val activeFile = crc?.let { File(directory, "${safeSerial}_$it.pnach") }
            ?.takeIf { it.isFile } ?: source
        StoredCheatFile(activeFile.name, activeFile.absolutePath, newParsed)
    }

    suspend fun load(context: Context, gameSerial: String): StoredCheatFile? =
        withContext(Dispatchers.IO) {
            val safeSerial = gameSerial.filter { it.isLetterOrDigit() || it == '-' || it == '_' }
                .ifBlank { "unknown-game" }
            val file = File(File(context.filesDir, "cheats"), "$safeSerial.pnach")
            if (!file.isFile || file.length() !in 1L..MAX_FILE_BYTES) return@withContext null
            val text = file.readText(Charsets.UTF_8)
            StoredCheatFile(file.name, file.absolutePath, PnachCheatParser.parse(text))
        }
    suspend fun loadForCrc(
        context: Context,
        gameSerial: String,
        elfCrc: String
    ): StoredCheatFile? = withContext(Dispatchers.IO) {
        if (!elfCrc.matches(Regex("[0-9A-Fa-f]{8}"))) return@withContext null
        val safeSerial = gameSerial.filter { it.isLetterOrDigit() || it == '-' || it == '_' }
            .ifBlank { "unknown-game" }
        val directory = File(context.filesDir, "cheats")
        val source = File(directory, "$safeSerial.pnach")
        if (!source.isFile || source.length() !in 1L..MAX_FILE_BYTES) return@withContext null
        val text = source.readText(Charsets.UTF_8)
        val parsed = PnachCheatParser.parse(text)
        val crcName = elfCrc.uppercase()

        // Older PCSX2 builds use CRC.pnach; newer builds use SERIAL_CRC.pnach.
        val targets = listOf(
            File(directory, "$crcName.pnach"),
            File(directory, "${safeSerial}_$crcName.pnach")
        ).distinctBy { it.name }

        targets.forEach { target ->
            val staged = File(directory, target.name + ".tmp")
            val backup = File(directory, target.name + ".bak")
            staged.writeText(text, Charsets.UTF_8)
            if (backup.exists()) backup.delete()
            if (target.exists() && !target.renameTo(backup)) {
                staged.delete()
                error("Backup cheat ${target.name} gagal dibuat.")
            }
            if (!staged.renameTo(target)) {
                staged.delete()
                if (backup.exists()) backup.renameTo(target)
                error("File cheat ${target.name} gagal disiapkan.")
            }
            backup.delete()
        }
        val primary = targets.last()
        StoredCheatFile(primary.name, primary.absolutePath, parsed)
    }
}