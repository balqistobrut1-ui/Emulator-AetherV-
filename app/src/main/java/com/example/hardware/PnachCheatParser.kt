package com.example.hardware

/**
 * Parser for the PCSX2 PNACH patch format.
 *
 * A PNACH place value of 0 is an active one-time patch, not a disabled flag.
 * AetherV's per-patch toggle uses a reversible comment marker instead.
 */
object PnachCheatParser {
    data class Patch(
        val enabled: Boolean,
        val place: Int,
        val cpu: String,
        val address: Long,
        val format: String,
        val value: String,
        val sourceLine: Int,
        val group: String?
    )

    data class CheatFile(
        val gameTitle: String?,
        val patches: List<Patch>
    )

    private val patchPattern = Regex(
        """^patch\\s*=\\s*([0-3])\\s*,\\s*(EE|IOP)\\s*,\\s*([0-9A-Fa-f]{1,8})\\s*,\\s*(byte|short|word|double|extended|beshort|beword|bedouble|bytes|ledouble|leshort|leword)\\s*,\\s*([0-9A-Fa-f]+)\\s*$""",
        RegexOption.IGNORE_CASE
    )
    private val disabledPatchPattern = Regex(
        """^//\\s*AETHERV_DISABLED:\\s*(d?patch\\s*=.*)$""",
        RegexOption.IGNORE_CASE
    )

    fun setPatchEnabled(text: String, patchIndex: Int, enabled: Boolean): String {
        val parsed = parse(text)
        require(patchIndex in parsed.patches.indices) { "Indeks patch tidak valid." }
        val patch = parsed.patches[patchIndex]
        if (patch.enabled == enabled) return text

        val lines = text.split("\\n").toMutableList()
        val lineIndex = patch.sourceLine - 1
        val originalLine = lines[lineIndex]
        lines[lineIndex] = if (enabled) {
            disabledPatchPattern.replace(originalLine.trimStart()) { it.groupValues[1] }
        } else {
            "// AETHERV_DISABLED: " + originalLine.trimStart()
        }
        val updatedText = lines.joinToString("\\n")
        parse(updatedText)
        return updatedText
    }

    fun parse(text: String): CheatFile {
        require(text.isNotBlank()) { "File cheat kosong." }
        var title: String? = null
        var currentGroup: String? = null
        val patches = mutableListOf<Patch>()

        text.lineSequence().forEachIndexed { index, raw ->
            val trimmed = raw.trim()
            if (trimmed.isEmpty()) return@forEachIndexed

            val disabledMatch = disabledPatchPattern.matchEntire(trimmed)
            val enabled = disabledMatch == null
            val line = if (disabledMatch != null) {
                disabledMatch.groupValues[1].substringBefore("//").substringBefore("#").trim()
            } else {
                trimmed.substringBefore("//").substringBefore("#").trim()
            }
            if (line.isEmpty()) return@forEachIndexed

            if (line.startsWith("gametitle", ignoreCase = true)) {
                val separator = line.indexOf('=')
                require(separator >= 0) { "Format gametitle salah pada baris ${index + 1}." }
                title = line.substring(separator + 1).trim().takeIf { it.isNotEmpty() }
                return@forEachIndexed
            }

            if (line.startsWith('[') && line.endsWith(']')) {
                currentGroup = line.substring(1, line.length - 1).trim()
                    .takeIf { it.isNotEmpty() }
                return@forEachIndexed
            }

            if (line.startsWith("description", ignoreCase = true) ||
                line.startsWith("author", ignoreCase = true) ||
                line.startsWith("comment", ignoreCase = true)
            ) return@forEachIndexed

            if (line.startsWith("dpatch", ignoreCase = true)) {
                val separator = line.indexOf('=')
                require(separator >= 0 && line.substring(separator + 1).isNotBlank()) {
                    "Format dpatch salah pada baris ${index + 1}."
                }
                patches += Patch(
                    enabled = enabled,
                    place = 0,
                    cpu = "RAW",
                    address = 0L,
                    format = "dpatch",
                    value = line.substring(separator + 1).trim(),
                    sourceLine = index + 1,
                    group = currentGroup
                )
                return@forEachIndexed
            }

            require(line.startsWith("patch", ignoreCase = true)) {
                "Perintah tidak dikenal pada baris ${index + 1}."
            }
            val match = patchPattern.matchEntire(line)
                ?: throw IllegalArgumentException("Format patch tidak valid pada baris ${index + 1}.")

            val place = match.groupValues[1].toInt()
            val cpu = match.groupValues[2].uppercase()
            val address = match.groupValues[3].toLong(16)
            val format = match.groupValues[4].lowercase()
            val value = match.groupValues[5].uppercase()
            val maxDigits = when (format) {
                "byte" -> 2
                "short", "beshort", "leshort" -> 4
                "word", "beword", "leword", "extended" -> 8
                "double", "bedouble", "ledouble" -> 16
                "bytes" -> 1_048_576
                else -> 8
            }
            require(value.length <= maxDigits) {
                "Nilai patch melebihi kapasitas format pada baris ${index + 1}."
            }
            if (format == "bytes") {
                require(value.length % 2 == 0) {
                    "Tipe bytes harus memiliki jumlah digit heksadesimal genap pada baris ${index + 1}."
                }
            }

            patches += Patch(
                enabled = enabled,
                place = place,
                cpu = cpu,
                address = address,
                format = format,
                value = value,
                sourceLine = index + 1,
                group = currentGroup
            )
        }

        require(patches.isNotEmpty()) { "Tidak ada baris patch yang valid." }
        return CheatFile(title, patches)
    }
}
