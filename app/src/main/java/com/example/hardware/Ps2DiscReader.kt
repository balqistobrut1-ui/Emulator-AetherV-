package com.example.hardware

import android.content.Context
import android.net.Uri
import java.io.FileInputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.channels.FileChannel
import java.util.zip.CRC32
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class Ps2DiscInfo(
    val isReadable: Boolean,
    val volumeId: String = "",
    val bootExecutable: String = "",
    val videoMode: String = "",
    val gameVersion: String = "",
    val elfEntryAddress: String = "",
    val elfValid: Boolean = false,
    val elfCrc: String = "",
    val errorMessage: String? = null
)

object Ps2DiscReader {

    private const val SECTOR_SIZE = 2048L

    suspend fun inspectIso(context: Context, uriString: String): Ps2DiscInfo = withContext(Dispatchers.IO) {
        if (uriString.startsWith("builtin://")) {
            return@withContext Ps2DiscInfo(
                isReadable = true,
                volumeId = "AETHERV_BENCHMARK",
                bootExecutable = "cdrom0:\\AETH_000.01;1",
                videoMode = "NTSC",
                gameVersion = "1.00",
                elfEntryAddress = "0x00100008",
                elfValid = true
            )
        }

        val uri = runCatching { Uri.parse(uriString) }.getOrNull()
            ?: return@withContext Ps2DiscInfo(false, errorMessage = "URI game tidak valid.")

        runCatching {
            context.contentResolver.openFileDescriptor(uri, "r")?.use { pfd ->
                FileInputStream(pfd.fileDescriptor).use { fis ->
                    val channel = fis.channel
                    if (channel.size() < 17 * SECTOR_SIZE) {
                        return@withContext Ps2DiscInfo(
                            isReadable = true,
                            errorMessage = "File bukan ISO9660 standar (terlalu kecil atau terkompresi CHD/CSO)."
                        )
                    }

                    val pvd = readSector(channel, 16L)
                    val pvdType = pvd[0].toInt() and 0xFF
                    val stdId = String(pvd, 1, 5, Charsets.US_ASCII)
                    if (pvdType != 1 || stdId != "CD001") {
                        return@withContext Ps2DiscInfo(
                            isReadable = true,
                            errorMessage = "Header CD001 tidak ditemukan (kemungkinan format terkompresi atau BIN mode 2352)."
                        )
                    }

                    val volumeId = String(pvd, 40, 32, Charsets.US_ASCII).trim()
                    val rootDirLba = readUint32LE(pvd, 158)
                    val rootDirSize = readUint32LE(pvd, 166).coerceAtMost(65536L)

                    val rootEntries = readIsoDirectory(channel, rootDirLba, rootDirSize.toInt())
                    val systemCnfEntry = rootEntries.firstOrNull {
                        it.name.equals("SYSTEM.CNF", ignoreCase = true)
                    } ?: return@withContext Ps2DiscInfo(
                        isReadable = true,
                        volumeId = volumeId,
                        errorMessage = "SYSTEM.CNF tidak ditemukan di dalam ISO."
                    )

                    val cnfBytes = readFileBytes(channel, systemCnfEntry.lba, systemCnfEntry.size.coerceAtMost(4096))
                    val cnfText = String(cnfBytes, Charsets.US_ASCII)
                    val bootLine = cnfText.lineSequence()
                        .firstOrNull { it.trim().startsWith("BOOT2", ignoreCase = true) }
                        ?.substringAfter('=')
                        ?.trim()
                        .orEmpty()
                    val verLine = cnfText.lineSequence()
                        .firstOrNull { it.trim().startsWith("VER", ignoreCase = true) }
                        ?.substringAfter('=')
                        ?.trim()
                        .orEmpty()
                    val vmodeLine = cnfText.lineSequence()
                        .firstOrNull { it.trim().startsWith("VMODE", ignoreCase = true) }
                        ?.substringAfter('=')
                        ?.trim()
                        .orEmpty()

                    val bootFileName = bootLine
                        .substringAfter('\\', bootLine.substringAfter(':', bootLine))
                        .substringBefore(';')
                        .trim()

                    val elfEntry = rootEntries.firstOrNull {
                        it.name.equals(bootFileName, ignoreCase = true)
                    }

                    var elfValid = false
                    var elfEntryAddr = "-"
                    var elfCrc = ""
                    if (elfEntry != null && elfEntry.size >= 52) {
                        val elfHeader = readFileBytes(channel, elfEntry.lba, 64)
                        if (elfHeader.size >= 32 &&
                            elfHeader[0] == 0x7F.toByte() &&
                            elfHeader[1] == 'E'.code.toByte() &&
                            elfHeader[2] == 'L'.code.toByte() &&
                            elfHeader[3] == 'F'.code.toByte()
                        ) {
                            elfValid = true
                            val entryPoint = readUint32LE(elfHeader, 24)
                            elfEntryAddr = String.format("0x%08X", entryPoint)
                            elfCrc = computeCrc32(channel, elfEntry.lba, elfEntry.size)
                        }
                    }

                    Ps2DiscInfo(
                        isReadable = true,
                        volumeId = volumeId,
                        bootExecutable = bootLine,
                        videoMode = vmodeLine.ifBlank { "Auto" },
                        gameVersion = verLine.ifBlank { "1.0" },
                        elfEntryAddress = elfEntryAddr,
                        elfValid = elfValid,
                        elfCrc = elfCrc
                    )
                }
            } ?: Ps2DiscInfo(false, errorMessage = "Gagal membuka FileDescriptor dari penyimpanan.")
        }.getOrElse { err ->
            Ps2DiscInfo(false, errorMessage = err.localizedMessage ?: "Gagal membaca file ISO.")
        }
    }

    private data class IsoDirEntry(val name: String, val lba: Long, val size: Int)

    private fun readSector(channel: FileChannel, lba: Long): ByteArray {
        val buf = ByteBuffer.allocate(SECTOR_SIZE.toInt())
        channel.position(lba * SECTOR_SIZE)
        while (buf.hasRemaining()) {
            if (channel.read(buf) <= 0) break
        }
        return buf.array()
    }

    private fun readFileBytes(channel: FileChannel, lba: Long, size: Int): ByteArray {
        val buf = ByteBuffer.allocate(size)
        channel.position(lba * SECTOR_SIZE)
        while (buf.hasRemaining()) {
            if (channel.read(buf) <= 0) break
        }
        return buf.array()
    }

    private fun readIsoDirectory(channel: FileChannel, lba: Long, totalSize: Int): List<IsoDirEntry> {
        val data = readFileBytes(channel, lba, totalSize)
        val entries = mutableListOf<IsoDirEntry>()
        var offset = 0
        while (offset < data.size) {
            val recordLen = data[offset].toInt() and 0xFF
            if (recordLen == 0) {
                val nextSector = ((offset / SECTOR_SIZE.toInt()) + 1) * SECTOR_SIZE.toInt()
                if (nextSector >= data.size) break
                offset = nextSector
                continue
            }
            if (offset + recordLen > data.size || recordLen < 34) break
            val entryLba = readUint32LE(data, offset + 2)
            val entrySize = readUint32LE(data, offset + 10).toInt()
            val nameLen = data[offset + 32].toInt() and 0xFF
            if (offset + 33 + nameLen <= data.size && nameLen > 0) {
                val rawName = String(data, offset + 33, nameLen, Charsets.US_ASCII)
                val cleanName = rawName.substringBefore(';').trim()
                if (cleanName.isNotEmpty() && cleanName != "\u0000" && cleanName != "\u0001") {
                    entries += IsoDirEntry(cleanName, entryLba, entrySize)
                }
            }
            offset += recordLen
        }
        return entries
    }

    private fun computeCrc32(channel: FileChannel, lba: Long, size: Int): String {
        val crc = CRC32()
        val buffer = ByteBuffer.allocate(64 * 1024)
        var remaining = size.toLong()
        channel.position(lba * SECTOR_SIZE)
        while (remaining > 0L) {
            buffer.clear()
            buffer.limit(minOf(buffer.capacity().toLong(), remaining).toInt())
            val count = channel.read(buffer)
            if (count <= 0) error("ELF terpotong saat menghitung CRC.")
            crc.update(buffer.array(), 0, count)
            remaining -= count
        }
        return String.format("%08X", crc.value)
    }

    private fun readUint32LE(data: ByteArray, offset: Int): Long {
        return ByteBuffer.wrap(data, offset, 4)
            .order(ByteOrder.LITTLE_ENDIAN)
            .int
            .toLong() and 0xFFFFFFFFL
    }
}
