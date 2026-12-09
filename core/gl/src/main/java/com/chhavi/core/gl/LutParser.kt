package com.chhavi.core.gl

import java.io.BufferedReader
import java.io.InputStream
import java.io.Reader

object LutParser {
    fun parse(reader: Reader, titleFallback: String = "Custom LUT"): LutData {
        val lines = BufferedReader(reader).useLines { it.toList() }
        var title = titleFallback
        var size: Int? = null
        val domainMin = FloatArray(3) { 0f }
        val domainMax = FloatArray(3) { 1f }
        val rgb = ArrayList<Float>(3 * 32 * 32 * 32)

        for ((lineIndex, rawLine) in lines.withIndex()) {
            val line = rawLine.trim()
            if (line.isEmpty() || line.startsWith('#')) continue
            val commentFree = line.substringBefore('#').trim()
            val parts = commentFree.split(Regex("\\s+"))
            when {
                parts[0].equals("TITLE", ignoreCase = true) -> {
                    title = commentFree.substringAfter("TITLE", missingDelimiterValue = "")
                        .trim().trim('"')
                }
                parts[0].equals("LUT_3D_SIZE", ignoreCase = true) -> {
                    size = parts.getOrNull(1)?.toIntOrNull()
                        ?: throw LutParseException("Invalid LUT_3D_SIZE on line ${lineIndex + 1}.")
                    if (size!! !in 2..128) {
                        throw LutParseException("Unsupported LUT size: $size.")
                    }
                }
                parts[0].equals("DOMAIN_MIN", ignoreCase = true) ->
                    parseDomain(parts, lineIndex, domainMin)
                parts[0].equals("DOMAIN_MAX", ignoreCase = true) ->
                    parseDomain(parts, lineIndex, domainMax)
                else -> {
                    if (parts.size < 3) {
                        throw LutParseException("Malformed RGB entry on line ${lineIndex + 1}.")
                    }
                    val r = parts[0].toFloatOrNull()
                    val g = parts[1].toFloatOrNull()
                    val b = parts[2].toFloatOrNull()
                    if (r == null || g == null || b == null) {
                        throw LutParseException("Malformed RGB entry on line ${lineIndex + 1}.")
                    }
                    rgb += r
                    rgb += g
                    rgb += b
                }
            }
        }

        val lutSize = size ?: throw LutParseException("Missing LUT_3D_SIZE.")
        val lut = LutData(title, lutSize, domainMin, domainMax, rgb.toFloatArray())
        return lut.validate()?.let { throw LutParseException(it) } ?: lut
    }

    fun parse(input: InputStream, titleFallback: String = "Custom LUT"): LutData =
        input.bufferedReader(Charsets.UTF_8).use { parse(it, titleFallback) }

    private fun parseDomain(parts: List<String>, lineIndex: Int, target: FloatArray) {
        if (parts.size != 4) {
            throw LutParseException("Malformed LUT domain on line ${lineIndex + 1}.")
        }
        repeat(3) { index ->
            target[index] = parts[index + 1].toFloatOrNull()
                ?: throw LutParseException("Malformed LUT domain on line ${lineIndex + 1}.")
        }
    }
}

class LutParseException(message: String) : IllegalArgumentException(message)
