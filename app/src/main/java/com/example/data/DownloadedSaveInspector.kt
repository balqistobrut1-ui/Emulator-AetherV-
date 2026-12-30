package com.example.data

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.example.model.DownloadedGameSaveEntity
import java.security.MessageDigest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Inspects downloaded PS2 save packages without trusting the filename extension.
 * The original URI is retained; this class never rewrites the user's source file.
 */
object DownloadedSaveInspector {
    private val serialPattern = Regex("""(SLUS|SCUS|SLES|SCES|SLPS|SLPM|SCPS|SCAJ)[-_]?(\d{3})\.?(\d{2})""", RegexOption.IGNORE_CASE)

    suspend fun inspect(context: Context, uri: Uri): DownloadedGameSaveEntity? =
        withContext(Dispatchers.IO) {
            runCatching {
                val metadata = runCatching {
                    context.contentResolver.query(
                        uri,
                        arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE),
                        null,
                        null,
                        null
                    )?.use { cursor ->
                        if (!cursor.moveToFirst()) null
                        else {
                            val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                            val sizeIndex = cursor.getColumnIndex(OpenableColumns.SIZE)
                            val name = if (nameIndex >= 0) cursor.getString(nameIndex) ?: "unknown_save" else "unknown_save"
                            val size = if (sizeIndex >= 0 && !cursor.isNull(sizeIndex)) cursor.getLong(sizeIndex) else -1L
                            name to size
                        }
                    }
                }.getOrNull() ?: ((uri.lastPathSegment ?: "unknown_save") to -1L)

                val digest = MessageDigest.getInstance("SHA-256")
                val header = ByteArray(64 * 1024)
                var headerCount = 0
                var total = 0L
                context.contentResolver.openInputStream(uri)?.use { input ->
                    val first = input.read(header)
                    if (first <= 0) return@runCatching null
                    headerCount = first
                    digest.update(header, 0, first)
                    val buffer = ByteArray(32 * 1024)
                    while (true) {
                        val count = input.read(buffer)
                        if (count < 0) break
                        digest.update(buffer, 0, count)
                        total += count
                    }
                } ?: return@runCatching null

                val name = metadata.first
                val extension = name.substringAfterLast('.', "").lowercase()
                val bytes = header.copyOf(headerCount)
                val signature = String(bytes, Charsets.ISO_8859_1)
                val serial = serialPattern.find(name.uppercase())?.let {
                    "${it.groupValues[1].uppercase()}-${it.groupValues[2]}${it.groupValues[3]}"
                } ?: serialPattern.find(signature.uppercase())?.let {
                    "${it.groupValues[1].uppercase()}-${it.groupValues[2]}${it.groupValues[3]}"
                } ?: ""

                val isZip = bytes.size >= 4 && bytes[0] == 0x50.toByte() && bytes[1] == 0x4b.toByte() &&
                    bytes[2] in setOf(0x03.toByte(), 0x05.toByte(), 0x07.toByte())
                val isSevenZip = bytes.size >= 6 && bytes.copyOfRange(0, 6).contentEquals(
                    byteArrayOf(0x37, 0x7a, 0xbc.toByte(), 0xaf.toByte(), 0x27, 0x1c)
                )
                val isRar = signature.startsWith("Rar!", ignoreCase = true)
                val format = when {
                    isZip -> "ZIP archive (needs extraction)"
                    isSevenZip -> "7Z archive (needs extraction)"
                    isRar -> "RAR archive (needs extraction)"
                    bytes.size >= 4 && bytes[0] == 0x50.toByte() && bytes[1] == 0x53.toByte() &&
                        bytes[2] == 0x55.toByte() && bytes[3] == 0x00.toByte() -> "PSU"
                    signature.contains("SharkPort", ignoreCase = true) -> "SharkPort"
                    signature.contains("CodeBreaker", ignoreCase = true) -> "CodeBreaker"
                    extension in setOf("max", "cbs", "sps", "xps", "psu", "psv") -> extension.uppercase() + " (signature not verified)"
                    extension in setOf("zip", "7z", "rar") -> "Archive (signature not verified)"
                    extension in setOf("bin", "ps2", "mc2", "raw") -> "Raw/unknown binary"
                    else -> "Unknown"
                }

                val title = name.substringBeforeLast('.').replace('_', ' ').trim().ifBlank { name }
                val completionLabel = when {
                    Regex("""100\s*%|100percent|complete|completed|tamat|full\s*clear""", RegexOption.IGNORE_CASE).containsMatchIn(name) ->
                        "Ditandai tamat dari nama file (belum diverifikasi)"
                    Regex("""clear|finished|endgame""", RegexOption.IGNORE_CASE).containsMatchIn(name) ->
                        "Ditandai clear dari nama file (belum diverifikasi)"
                    else -> "Progress tidak diketahui"
                }
                DownloadedGameSaveEntity(
                    gameSerial = serial,
                    displayName = title,
                    originalFileName = name,
                    uriString = uri.toString(),
                    extension = extension,
                    detectedFormat = format,
                    sizeBytes = if (metadata.second >= 0L) metadata.second else total + headerCount,
                    sha256 = digest.digest().joinToString("") { "%02x".format(it) },
                    completionLabel = completionLabel,
                    isCompatible = false,
                    compatibilityNote = if (serial.isBlank()) {
                        "Serial game tidak ditemukan. Perlu pilih game secara manual."
                    } else {
                        "Serial terdeteksi: $serial. Kecocokan format belum diverifikasi."
                    }
                )
            }.getOrNull()
        }
}
