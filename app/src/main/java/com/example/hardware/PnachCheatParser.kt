package com.example.hardware

/**
 * Strict parser for PCSX2 .pnach text files.
 *
 * Parsing is deliberately separate from execution: the frontend can validate and preview
 * patches without pretending that a native PS2 core has applied them.
 */
object PnachCheatParser {
    data class Patch(
        val enabled: Boolean,
        val cpu: String,
        val address: Long,
        val format: String,
        val value: ULong,
        val sourceLine: Int
    )

    data class CheatFile(
        val gameTitle: String?,
        val patches: List<Patch>
    )

    private val patchPattern = Regex(
        """^patch\s*=\s*([01])\s*,\s*(EE|IOP)\s*,\s*([0-9A-Fa-f]{1,8})\s*,\s*(word|short|byte|extended|double|ledouble|leshort|leword)\s*,\s*([0-9A-Fa-f]{1,16})\s*$""",
        RegexOption.IGNORE_CASE
    )


    fun setPatchEnabled(text: String, patchIndex: Int, enabled: Boolean): String {
        val parsed = parse(text)
        require(patchIndex in parsed.patches.indices) { "Indeks patch tidak valid." }
        val sourceLine = parsed.patches[patchIndex].sourceLine - 1
        val lines = text.split("\\n").toMutableList()
        val originalLine = lines[sourceLine]
        val updatedLine = Regex(
            """^(\\s*patch\\s*=\\s*)[01](\\s*,.*)$""",
            RegexOption.IGNORE_CASE
        ).replace(originalLine) { match ->
            match.groupValues[1] + (if (enabled) "1" else "0") + match.groupValues[2]
        }
        require(updatedLine != originalLine || parsed.patches[patchIndex].enabled == enabled) {
            "Baris patch tidak dapat diperbarui."
        }
        lines[sourceLine] = updatedLine
        val updatedText = lines.joinToString("\\n")
        parse(updatedText)
        return updatedText
    }

    fun parse(text: String): CheatFile {
        require(text.isNotBlank()) { "File cheat kosong." }
        var title: String? = null
        val patches = mutableListOf<Patch>()

        text.lineSequence().forEachIndexed { index, raw ->
            val line = raw.substringBefore("//").substringBefore("#").trim()
            if (line.isEmpty()) return@forEachIndexed

            if (line.startsWith("gametitle", ignoreCase = true)) {
                val separator = line.indexOf('=')
                require(separator >= 0) { "Format gametitle salah pada baris ${index + 1}." }
                title = line.substring(separator + 1).trim().takeIf { it.isNotEmpty() }
                return@forEachIndexed
            }

            if (line.startsWith("comment", ignoreCase = true) ||
                line.startsWith("author", ignoreCase = true)
            ) return@forEachIndexed
            require(line.startsWith("patch", ignoreCase = true)) {
                "Perintah tidak dikenal pada baris ${index + 1}."
            }
            val match = patchPattern.matchEntire(line)
                ?: throw IllegalArgumentException("Format patch tidak valid pada baris ${index + 1}.")
            val enabled = match.groupValues[1] == "1"
            val cpu = match.groupValues[2].uppercase()
            val address = match.groupValues[3].toLong(16)
            val format = match.groupValues[4].lowercase()
            val value = match.groupValues[5].toULong(16)

            val maxValue = when (format) {
                "byte" -> 0xFFuL
                "short", "leshort" -> 0xFFFFuL
                "word", "leword", "extended" -> 0xFFFFFFFFuL
                else -> ULong.MAX_VALUE
            }
            require(value <= maxValue) {
                "Nilai patch melebihi kapasitas format pada baris ${index + 1}."
            }
            patches += Patch(enabled, cpu, address, format, value, index + 1)
        }

        require(patches.isNotEmpty()) { "Tidak ada baris patch yang valid." }
        return CheatFile(title, patches)
    }
}
