package com.example.hardware

import android.content.Context
import android.net.Uri
import java.io.File

/** Pure checks for PS2 memory card images, so they can be unit-tested without Android. */
object MemoryCardFormat {
    private val MAGIC = "Sony PS2 Memory Card Format ".toByteArray(Charsets.US_ASCII)

    /** 8 MB raw, 8 MB + ECC (.ps2), and PCSX2's 16/32/64 MB cards. */
    val VALID_SIZES = setOf(8_388_608L, 8_650_752L, 16_777_216L, 33_554_432L, 67_108_864L)

    /** Returns null when the image looks like a PS2 memory card, otherwise a human readable reason. */
    fun validate(size: Long, header: ByteArray): String? {
        if (header.size < MAGIC.size || !header.copyOfRange(0, MAGIC.size).contentEquals(MAGIC)) {
            return "Bukan file memory card PS2 (header \"Sony PS2 Memory Card Format\" tidak ditemukan). " +
                "Gunakan file .ps2 / .mcd / .bin hasil export memory card, bukan save game .psu/.max/.cbs."
        }
        if (size !in VALID_SIZES) {
            return "Ukuran file ${size / 1024} KB tidak dikenali (harus 8 MB, 8 MB+ECC, 16, 32, atau 64 MB)."
        }
        return null
    }
}

/**
 * Imports a real PS2 memory card image into the folder the ARMSX2 core reads
 * (<data root>/memcards). The game then sees the 100% save data the next time it boots.
 */
object SaveDataImporter {
    fun cardFileName(slot: Int): String = "mcd00$slot.ps2"

    /** Must match the data root passed to NativeApp.initialize() (see Ps2NativeBridge.prepare). */
    fun memcardDir(context: Context): File =
        File(context.getExternalFilesDir(null) ?: context.filesDir, "memcards").apply { mkdirs() }

    fun importCard(context: Context, uri: Uri, slot: Int): Result<String> = runCatching {
        require(slot in 1..2) { "Slot harus 1 atau 2" }
        val dir = memcardDir(context)
        val tmp = File(dir, "import.tmp")
        try {
            context.contentResolver.openInputStream(uri).use { input ->
                requireNotNull(input) { "File tidak bisa dibuka" }
                tmp.outputStream().use { out -> input.copyTo(out) }
            }
            // InputStream.readNBytes needs API 33; read the header by hand so API 26+ works.
            val header = tmp.inputStream().use { stream ->
                val buffer = ByteArray(64)
                val read = stream.read(buffer)
                if (read <= 0) ByteArray(0) else buffer.copyOf(read)
            }
            MemoryCardFormat.validate(tmp.length(), header)?.let { throw IllegalArgumentException(it) }

            val target = File(dir, cardFileName(slot))
            if (target.exists()) {
                // Keep the previous card so an import can never destroy existing progress.
                val backup = File(dir, cardFileName(slot) + ".bak")
                backup.delete()
                target.renameTo(backup)
            }
            if (!tmp.renameTo(target)) {
                tmp.copyTo(target, overwrite = true)
            }
            "Save data diimpor ke Slot $slot (${target.length() / 1024} KB). Game akan membacanya otomatis saat dijalankan; " +
                "kartu lama dicadangkan sebagai ${cardFileName(slot)}.bak."
        } finally {
            tmp.delete()
        }
    }
}
