package com.example.data

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.chaquo.python.Python
import com.chaquo.python.android.AndroidPlatform
import com.example.model.MemoryCardEntity
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Imports a PS2 save package into a real memory-card image using the public-domain mymc
 * filesystem implementation. The original card is replaced only after the staged image
 * has passed the filesystem check; a timestamped backup is kept beside it.
 */
object MemoryCardSaveImporter {
    private val supportedFormats = setOf("psu", "max", "cbs", "sps", "xps", "psv")
    private const val MAX_SAVE_BYTES = 128L * 1024L * 1024L

    data class ImportResult(
        val format: String,
        val saveDirectory: String,
        val fileCount: Int,
        val backupName: String
    )

    suspend fun importSave(
        context: Context,
        card: MemoryCardEntity,
        source: Uri
    ): ImportResult = withContext(Dispatchers.IO) {
        val cardPath = card.imagePath ?: error("Impor image memory card PS2 terlebih dahulu.")
        val original = File(cardPath)
        require(original.isFile && original.length() > 0L) { "Image memory card tidak ditemukan." }

        val sourceName = context.contentResolver.query(
            source, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null
        )?.use { cursor ->
            if (cursor.moveToFirst()) {
                val index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (index >= 0) cursor.getString(index) else null
            } else null
        } ?: source.lastPathSegment?.substringAfterLast('/') ?: "save-package"
        val extension = sourceName.substringAfterLast('.', "").lowercase()
        require(extension in supportedFormats) {
            "Format .$extension belum didukung untuk impor langsung. Gunakan PSU, MAX, CBS, SPS/XPS, atau PSV."
        }

        val workDir = File(context.cacheDir, "ps2_save_import").apply { mkdirs() }
        val saveFile = File(workDir, "${UUID.randomUUID()}.$extension")
        val stagedCard = File(original.parentFile, original.name + ".importing")
        val backup = File(original.parentFile, original.name + ".bak-" + System.currentTimeMillis())

        try {
            var copied = 0L
            context.contentResolver.openInputStream(source)?.use { input ->
                FileOutputStream(saveFile).use { output ->
                    val buffer = ByteArray(64 * 1024)
                    while (true) {
                        val count = input.read(buffer)
                        if (count < 0) break
                        copied += count
                        require(copied <= MAX_SAVE_BYTES) { "File save melebihi batas 128 MB." }
                        output.write(buffer, 0, count)
                    }
                    output.fd.sync()
                }
            } ?: error("File save tidak dapat dibuka.")
            require(copied > 0L) { "File save kosong." }

            original.copyTo(stagedCard, overwrite = true)
            if (!Python.isStarted()) Python.start(AndroidPlatform(context.applicationContext))
            val response = Python.getInstance()
                .getModule("ps2_save_import")
                .callAttr("import_save", stagedCard.absolutePath, saveFile.absolutePath)
                .toString()
            val fields = response.split('\t')
            require(fields.size == 3) { "Respons importer save tidak valid." }

            require(original.renameTo(backup)) { "Backup memory card gagal dibuat." }
            if (!stagedCard.renameTo(original)) {
                backup.renameTo(original)
                error("Image memory card baru gagal dipasang; kartu asli dipulihkan.")
            }

            ImportResult(
                format = fields[0],
                saveDirectory = fields[1],
                fileCount = fields[2].toIntOrNull() ?: 0,
                backupName = backup.name
            )
        } catch (error: Throwable) {
            stagedCard.delete()
            throw error
        } finally {
            saveFile.delete()
        }
    }

    suspend fun formatCard(
        context: Context,
        card: MemoryCardEntity
    ): MemoryCardEntity = withContext(Dispatchers.IO) {
        val directory = File(context.filesDir, "memory_cards/slot_${card.slotNumber}")
            .apply { if (!exists() && !mkdirs()) error("Folder memory card gagal dibuat") }
        val target = File(directory, "Mcd00${card.slotNumber}.ps2")
        val staged = File(directory, "format.tmp")
        val backup = File(directory, target.name + ".bak-" + System.currentTimeMillis())
        try {
            if (!Python.isStarted()) Python.start(AndroidPlatform(context.applicationContext))
            Python.getInstance().getModule("ps2_save_import")
                .callAttr("format_memory_card", staged.absolutePath)
            if (target.exists() && !target.renameTo(backup)) {
                error("Backup memory card lama gagal dibuat.")
            }
            if (!staged.renameTo(target)) {
                if (backup.exists()) backup.renameTo(target)
                error("Image memory card baru gagal dipasang.")
            }
            card.copy(
                name = target.name,
                capacityMb = 8,
                usedKb = 64,
                totalKb = 8192,
                formattedMillis = System.currentTimeMillis(),
                imagePath = target.absolutePath,
                imageSizeBytes = target.length(),
                imageFormat = "PS2 formatted 8 MB"
            )
        } catch (error: Throwable) {
            staged.delete()
            if (!target.exists() && backup.exists()) backup.renameTo(target)
            throw error
        }
    }
}
