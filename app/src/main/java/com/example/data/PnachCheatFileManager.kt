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
        patchIndex: Int,
        enabled: Boolean
    ): StoredCheatFile = withContext(Dispatchers.IO) {
        val safeSerial = gameSerial.filter { it.isLetterOrDigit() || it == '-' || it == '_' }
            .ifBlank { "unknown-game" }
        val directory = File(context.filesDir, "cheats")
        val target = File(directory, "$safeSerial.pnach")
        require(target.isFile) { "File cheat game ini belum diimpor." }
        require(target.length() in 1L..MAX_FILE_BYTES) { "Ukuran file cheat tidak valid." }

        val original = target.readText(Charsets.UTF_8)
        val parsed = PnachCheatParser.parse(original)
        require(patchIndex in parsed.patches.indices) { "Indeks patch tidak valid." }
        val sourceLine = parsed.patches[patchIndex].sourceLine - 1
        val lines = original.split("\\n").toMutableList()
        val line = lines[sourceLine]
        val updated = Regex(
            """^(\\s*patch\\s*=\\s*)[01](\\s*,.*)$""",
            RegexOption.IGNORE_CASE
        ).replace(line) { match ->
            match.groupValues[1] + (if (enabled) "1" else "0") + match.groupValues[2]
        }
        require(updated != line || parsed.patches[patchIndex].enabled == enabled) {
            "Baris patch tidak dapat diperbarui."
        }
        lines[sourceLine] = updated
        val newText = lines.joinToString("\\n")
        val newParsed = PnachCheatParser.parse(newText)
        val staged = File(directory, "$safeSerial.pnach.tmp")
        val backup = File(directory, "$safeSerial.pnach.bak")
        staged.writeText(newText, Charsets.UTF_8)
        if (backup.exists()) backup.delete()
        if (!target.renameTo(backup)) {
            staged.delete()
            error("Backup file cheat gagal dibuat.")
        }
        if (!staged.renameTo(target)) {
            staged.delete()
            backup.renameTo(target)
            error("Penyimpanan perubahan cheat gagal; file lama dipulihkan.")
        }
        backup.delete()
        StoredCheatFile(target.name, target.absolutePath, newParsed)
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
        val target = File(directory, "$crcName.pnach")
        val staged = File(directory, "$crcName.pnach.tmp")
        val backup = File(directory, "$crcName.pnach.bak")
        staged.writeText(text, Charsets.UTF_8)
        if (backup.exists()) backup.delete()
        if (target.exists() && !target.renameTo(backup)) {
            staged.delete()
            error("Backup cheat CRC lama gagal dibuat.")
        }
        if (!staged.renameTo(target)) {
            staged.delete()
            if (backup.exists()) backup.renameTo(target)
            error("File cheat CRC gagal disiapkan.")
        }
        backup.delete()
        StoredCheatFile(target.name, target.absolutePath, parsed)
    }
}
