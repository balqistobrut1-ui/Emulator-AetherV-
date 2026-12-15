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

/** The save-data container formats seen in the wild, recognised by their header (not the file name). */
enum class SaveFormat(val label: String, val supported: Boolean) {
    PS2_MEMORY_CARD("Memory card PS2", true),
    PSU("PSU (EMS)", false),
    MAX("MAX (ActionReplay Max)", false),
    CBS("CBS (CodeBreaker)", false),
    SHARKPORT("XPS/SPS (SharkPort)", false),
    PSV("PSV (PS3 virtual save)", false),
    PS1_CARD("Memory card PS1 (DuckStation/PSX)", false),
    UNKNOWN("Tidak dikenali", false)
}

object SaveFormatDetector {
    private fun startsWith(header: ByteArray, text: String): Boolean {
        val bytes = text.toByteArray(Charsets.ISO_8859_1)
        return header.size >= bytes.size && header.copyOfRange(0, bytes.size).contentEquals(bytes)
    }

    fun detect(header: ByteArray, size: Long): SaveFormat = when {
        startsWith(header, "Sony PS2 Memory Card Format ") -> SaveFormat.PS2_MEMORY_CARD
        startsWith(header, "Ps2PowerSave") -> SaveFormat.MAX
        header.size >= 4 && header[0] == 'C'.code.toByte() && header[1] == 'F'.code.toByte() &&
            header[2] == 'U'.code.toByte() && header[3] == 0.toByte() -> SaveFormat.CBS
        String(header, Charsets.ISO_8859_1).contains("SharkPortSave") -> SaveFormat.SHARKPORT
        header.size >= 4 && header[0] == 0.toByte() && header[1] == 'V'.code.toByte() &&
            header[2] == 'S'.code.toByte() && header[3] == 'P'.code.toByte() -> SaveFormat.PSV
        size == 131_072L && header.size >= 2 && header[0] == 'M'.code.toByte() && header[1] == 'C'.code.toByte() ->
            SaveFormat.PS1_CARD
        // EMS .psu: first 512-byte entry is a directory (mode 0x8427, little endian).
        header.size >= 2 && header[0] == 0x27.toByte() && header[1] == 0x84.toByte() && size % 512L == 0L ->
            SaveFormat.PSU
        else -> SaveFormat.UNKNOWN
    }

    /** Explains, in plain language, why a recognised-but-unsupported file cannot be loaded yet. */
    fun explain(format: SaveFormat): String = when (format) {
        SaveFormat.PS2_MEMORY_CARD -> "Memory card PS2 valid."
        SaveFormat.PSU, SaveFormat.MAX, SaveFormat.CBS, SaveFormat.SHARKPORT, SaveFormat.PSV ->
            "File ini adalah save TUNGGAL berformat ${format.label}, bukan memory card utuh, sehingga belum bisa " +
                "dimuat langsung. Konversi dulu ke memory card .ps2 (mis. lewat menu Import Save di PCSX2 PC), " +
                "lalu pilih file memory card-nya di sini."
        SaveFormat.PS1_CARD ->
            "Ini memory card PS1 (128 KB, mis. dari DuckStation) dan hanya cocok untuk game PS1. " +
                "Game PS2 membutuhkan memory card PS2 (.ps2/.mc2/.mcd/.bin 8 MB)."
        SaveFormat.UNKNOWN ->
            "Format file tidak dikenali. Yang didukung: memory card PS2 (.ps2 / .mc2 / .mcd / .bin / .vm2, " +
                "8 MB, 8 MB+ECC, 16/32/64 MB), apa pun nama ekstensinya."
    }
}

/**
 * Imports a real PS2 memory card image into the folder the ARMSX2 core reads
 * (<data root>/memcards). The game then sees the 100% save data the next time it boots.
 */
object SaveDataImporter {
    fun cardFileName(slot: Int): String = "mcd00$slot.ps2"

    /** Card used only by one game (Tuning > Save Data); overrides Slot 1 when that game runs. */
    fun perGameCardName(gameId: Long): String = "mcd_g$gameId.ps2"

    /** Must match the data root passed to NativeApp.initialize() (see Ps2NativeBridge.prepare). */
    fun memcardDir(context: Context): File =
        File(AppStorage.currentRoot(context), "memcards").apply { mkdirs() }

    fun importCard(context: Context, uri: Uri, slot: Int): Result<String> = runCatching {
        require(slot in 1..2) { "Slot harus 1 atau 2" }
        importInto(context, uri, cardFileName(slot), "Slot $slot")
    }

    fun importForGame(context: Context, uri: Uri, gameId: Long): Result<String> = runCatching {
        importInto(context, uri, perGameCardName(gameId), "game ini")
    }

    fun deleteGameCard(context: Context, gameId: Long): Boolean =
        File(memcardDir(context), perGameCardName(gameId)).delete()

    fun hasGameCard(context: Context, gameId: Long): Boolean =
        File(memcardDir(context), perGameCardName(gameId)).exists()

    private fun importInto(context: Context, uri: Uri, targetName: String, label: String): String {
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
            val format = SaveFormatDetector.detect(header, tmp.length())
            if (!format.supported) throw IllegalArgumentException(SaveFormatDetector.explain(format))
            MemoryCardFormat.validate(tmp.length(), header)?.let { throw IllegalArgumentException(it) }

            val target = File(dir, targetName)
            if (target.exists()) {
                // Keep the previous card so an import can never destroy existing progress.
                val backup = File(dir, "$targetName.bak")
                backup.delete()
                target.renameTo(backup)
            }
            if (!tmp.renameTo(target)) {
                tmp.copyTo(target, overwrite = true)
            }
            return "Save data diimpor untuk $label (${target.length() / 1024} KB, ${format.label}). Game akan " +
                "membacanya otomatis saat dijalankan; kartu lama dicadangkan sebagai $targetName.bak."
        } finally {
            tmp.delete()
        }
    }
}
