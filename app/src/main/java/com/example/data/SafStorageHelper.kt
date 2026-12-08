package com.example.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.OpenableColumns
import com.example.model.BiosEntity
import com.example.model.GameEntity
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object SafStorageHelper {

    private val supportedGameExtensions = setOf("iso", "chd", "cso", "bin", "elf", "gz")
    private val serialRegex = Regex("(SLUS|SCUS|SLES|SCES|SLPS|SLPM|SCPS|SCAJ|PAPX)[-_]?(\\d{3})\\.?(\\d{2})")

    suspend fun copyPickedImageToInternal(context: Context, sourceUri: Uri, targetName: String): String? =
        withContext(Dispatchers.IO) {
            runCatching {
                val dir = File(context.filesDir, "user_themes").apply { mkdirs() }
                val outFile = File(dir, "$targetName.jpg")
                context.contentResolver.openInputStream(sourceUri)?.use { input ->
                    FileOutputStream(outFile).use { output ->
                        input.copyTo(output)
                    }
                }
                Uri.fromFile(outFile).toString()
            }.getOrNull()
        }

    fun takePersistableReadPermission(context: Context, uri: Uri) {
        runCatching {
            context.contentResolver.takePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION
            )
        }
    }

    suspend fun inspectSingleGameUri(context: Context, uri: Uri): GameEntity? =
        withContext(Dispatchers.IO) {
            takePersistableReadPermission(context, uri)
            val meta = queryFileMetadata(context, uri) ?: return@withContext null
            val ext = meta.first.substringAfterLast('.', "").lowercase()
            if (ext !in supportedGameExtensions) return@withContext null
            val detectedSerial = probePs2SerialFromIso(context, uri, meta.first)
            val region = inferRegionFromSerial(detectedSerial)
            val cleanTitle = cleanGameTitle(meta.first)
            GameEntity(
                title = cleanTitle,
                serial = detectedSerial,
                format = ext.uppercase(),
                uriString = uri.toString(),
                sizeBytes = meta.second,
                region = region,
                isBuiltInTest = false
            )
        }

    suspend fun scanFolderForGames(context: Context, treeUri: Uri): List<GameEntity> =
        withContext(Dispatchers.IO) {
            takePersistableReadPermission(context, treeUri)
            val found = mutableListOf<GameEntity>()
            val rootDocId = DocumentsContract.getTreeDocumentId(treeUri)
            scanDocumentChildren(context, treeUri, rootDocId, depth = 0, out = found)
            found
        }

    private fun scanDocumentChildren(
        context: Context,
        treeUri: Uri,
        parentDocId: String,
        depth: Int,
        out: MutableList<GameEntity>
    ) {
        if (depth > 2) return
        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentDocId)
        val projection = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_MIME_TYPE,
            DocumentsContract.Document.COLUMN_SIZE
        )
        runCatching {
            context.contentResolver.query(childrenUri, projection, null, null, null)?.use { cursor ->
                val idIdx = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
                val nameIdx = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                val mimeIdx = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_MIME_TYPE)
                val sizeIdx = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_SIZE)

                while (cursor.moveToNext()) {
                    val docId = cursor.getString(idIdx)
                    val displayName = cursor.getString(nameIdx) ?: continue
                    val mime = cursor.getString(mimeIdx) ?: ""
                    val size = if (cursor.isNull(sizeIdx)) 0L else cursor.getLong(sizeIdx)

                    if (mime == DocumentsContract.Document.MIME_TYPE_DIR) {
                        scanDocumentChildren(context, treeUri, docId, depth + 1, out)
                    } else {
                        val ext = displayName.substringAfterLast('.', "").lowercase()
                        if (ext in supportedGameExtensions) {
                            val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
                            val serial = probePs2SerialFromIso(context, docUri, displayName)
                            out += GameEntity(
                                title = cleanGameTitle(displayName),
                                serial = serial,
                                format = ext.uppercase(),
                                uriString = docUri.toString(),
                                sizeBytes = size,
                                region = inferRegionFromSerial(serial),
                                isBuiltInTest = false
                            )
                        }
                    }
                }
            }
        }
    }

    suspend fun inspectBiosUri(context: Context, uri: Uri): BiosEntity? =
        withContext(Dispatchers.IO) {
            takePersistableReadPermission(context, uri)
            val meta = queryFileMetadata(context, uri) ?: return@withContext null
            val name = meta.first
            val size = meta.second
            var fingerprint = "UNVERIFIED"
            var region = when {
                name.contains("usa", ignoreCase = true) || name.contains("39001") -> "USA (NTSC-U)"
                name.contains("eur", ignoreCase = true) || name.contains("pal", ignoreCase = true) || name.contains("50004") -> "Europe (PAL)"
                name.contains("jap", ignoreCase = true) || name.contains("10000") || name.contains("30000") -> "Japan (NTSC-J)"
                else -> "Region Unknown"
            }

            runCatching {
                context.contentResolver.openInputStream(uri)?.use { input ->
                    val buffer = ByteArray(16384)
                    val read = input.read(buffer)
                    if (read > 0) {
                        val digest = MessageDigest.getInstance("SHA-256")
                        digest.update(buffer, 0, read)
                        fingerprint = digest.digest().take(6).joinToString("") { "%02X".format(it) }
                        val headerAscii = String(buffer, 0, read, Charsets.ISO_8859_1)
                        if (region == "Region Unknown") {
                            region = when {
                                headerAscii.contains("USA") -> "USA (NTSC-U)"
                                headerAscii.contains("Europe") -> "Europe (PAL)"
                                headerAscii.contains("Japan") -> "Japan (NTSC-J)"
                                else -> "PS2 BIOS"
                            }
                        }
                    }
                }
            }

            BiosEntity(
                fileName = name,
                uriString = uri.toString(),
                sizeBytes = size,
                region = region,
                fingerprint = fingerprint,
                isActive = true
            )
        }

    private fun queryFileMetadata(context: Context, uri: Uri): Pair<String, Long>? {
        return runCatching {
            context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                    val name = if (nameIdx >= 0) cursor.getString(nameIdx) else "PS2_Disc.iso"
                    val size = if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) cursor.getLong(sizeIdx) else 0L
                    name to size
                } else null
            }
        }.getOrNull()
    }

    private fun probePs2SerialFromIso(context: Context, uri: Uri, fileName: String): String {
        val fromName = serialRegex.find(fileName.uppercase())?.let {
            "${it.groupValues[1]}-${it.groupValues[2]}${it.groupValues[3]}"
        }
        if (fromName != null) return fromName

        if (!fileName.endsWith(".iso", ignoreCase = true)) {
            return "PS2-${fileName.hashCode().ushr(16).toString(16).uppercase().padStart(4, '0')}"
        }

        return runCatching {
            context.contentResolver.openInputStream(uri)?.use { input ->
                val chunk = ByteArray(131072)
                var totalRead = 0
                while (totalRead < chunk.size) {
                    val n = input.read(chunk, totalRead, chunk.size - totalRead)
                    if (n <= 0) break
                    totalRead += n
                }
                val text = String(chunk, 0, totalRead, Charsets.ISO_8859_1).uppercase()
                serialRegex.find(text)?.let {
                    "${it.groupValues[1]}-${it.groupValues[2]}${it.groupValues[3]}"
                }
            }
        }.getOrNull() ?: "PS2-HOMEBREW"
    }

    private fun inferRegionFromSerial(serial: String): String = when {
        serial.startsWith("SLUS") || serial.startsWith("SCUS") -> "NTSC-U"
        serial.startsWith("SLES") || serial.startsWith("SCES") -> "PAL"
        serial.startsWith("SLPS") || serial.startsWith("SLPM") || serial.startsWith("SCPS") -> "NTSC-J"
        else -> "Multi-Region"
    }

    private fun cleanGameTitle(rawName: String): String {
        return rawName
            .substringBeforeLast('.')
            .replace('_', ' ')
            .replace(Regex("\\s*\\([^)]*\\)"), "")
            .trim()
            .ifBlank { rawName }
    }
}
