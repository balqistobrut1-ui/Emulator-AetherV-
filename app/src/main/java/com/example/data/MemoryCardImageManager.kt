package com.example.data

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.example.model.MemoryCardEntity
import java.io.File
import java.io.FileOutputStream

/**
 * Imports complete PS2 memory-card images into AetherV's private storage.
 * Save-package formats (PSU/MAX/CBS/etc.) are intentionally not accepted here.
 */
object MemoryCardImageManager {
    private const val MAX_CARD_BYTES = 70L * 1024L * 1024L
    private const val MAGIC = "Sony PS2 Memory Card Format "

    data class ImportResult(
        val card: MemoryCardEntity,
        val sourceName: String,
        val format: String,
        val sizeBytes: Long
    )

    fun importImage(context: Context, source: Uri, card: MemoryCardEntity): ImportResult {
        val resolver = context.contentResolver
        val sourceName = resolver.query(
            source,
            arrayOf(OpenableColumns.DISPLAY_NAME),
            null,
            null,
            null
        )?.use { cursor ->
            if (cursor.moveToFirst()) {
                val index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (index >= 0) cursor.getString(index) else null
            } else null
        } ?: source.lastPathSegment?.substringAfterLast('/') ?: "memory-card"

        val directory = File(context.filesDir, "memory_cards/slot_${card.slotNumber}")
            .apply { if (!exists() && !mkdirs()) error("Folder memory card gagal dibuat") }
        val target = File(directory, "Mcd00${card.slotNumber}.ps2")
        val temp = File(directory, "import.tmp")
        var copied = 0L
        try {
            resolver.openInputStream(source)?.use { input ->
                FileOutputStream(temp).use { output ->
                    val buffer = ByteArray(64 * 1024)
                    while (true) {
                        val count = input.read(buffer)
                        if (count < 0) break
                        copied += count
                        require(copied <= MAX_CARD_BYTES) { "File terlalu besar untuk memory card PS2" }
                        output.write(buffer, 0, count)
                    }
                    output.fd.sync()
                }
            } ?: error("File sumber tidak dapat dibuka")

            val detected = validate(temp, copied)
            if (target.exists() && !target.delete()) error("Memory card lama tidak dapat diganti")
            if (!temp.renameTo(target)) {
                temp.copyTo(target, overwrite = true)
                temp.delete()
            }

            val capacityMb = detected.first
            val updated = card.copy(
                name = target.name,
                capacityMb = capacityMb,
                totalKb = capacityMb * 1024,
                imagePath = target.absolutePath,
                imageSizeBytes = copied,
                imageFormat = detected.second
            )
            return ImportResult(updated, sourceName, detected.second, copied)
        } catch (error: Throwable) {
            temp.delete()
            throw error
        }
    }

    private fun validate(file: File, size: Long): Pair<Int, String> {
        require(size in 8L * 1024L * 1024L..MAX_CARD_BYTES) {
            "Ukuran bukan memory card PS2 8–64 MB"
        }
        val header = ByteArray(MAGIC.length)
        file.inputStream().use { input ->
            require(input.read(header) == header.size) { "Header memory card tidak lengkap" }
        }
        require(String(header, Charsets.US_ASCII) == MAGIC) {
            "Header tidak dikenali sebagai memory card PS2. File save .PSU/.MAX/.CBS bukan image kartu."
        }

        val eccPage = size % 528L == 0L
        val rawPage = size % 512L == 0L
        require(eccPage || rawPage) { "Struktur ukuran memory card tidak valid" }
        val pageSize = if (eccPage) 528L else 512L
        val pages = size / pageSize
        val capacityMb = when (pages) {
            16_384L -> 8
            32_768L -> 16
            65_536L -> 32
            131_072L -> 64
            else -> error("Kapasitas memory card tidak didukung")
        }
        return capacityMb to if (eccPage) "PS2 ECC image (528-byte page)" else "PS2 RAW image (512-byte page)"
    }
}
