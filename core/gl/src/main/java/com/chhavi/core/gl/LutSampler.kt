package com.chhavi.core.gl

import kotlin.math.floor

object LutSampler {
    fun sample(lut: LutData, r: Float, g: Float, b: Float): FloatArray {
        lut.validate()?.let { throw LutParseException(it) }
        val size = lut.size
        val dr = (r - lut.domainMin[0]) / (lut.domainMax[0] - lut.domainMin[0])
        val dg = (g - lut.domainMin[1]) / (lut.domainMax[1] - lut.domainMin[1])
        val db = (b - lut.domainMin[2]) / (lut.domainMax[2] - lut.domainMin[2])

        val sr = dr.coerceIn(0f, 1f) * (size - 1)
        val sg = dg.coerceIn(0f, 1f) * (size - 1)
        val sb = db.coerceIn(0f, 1f) * (size - 1)
        val r0 = floor(sr).toInt()
        val g0 = floor(sg).toInt()
        val b0 = floor(sb).toInt()
        val r1 = (r0 + 1).coerceAtMost(size - 1)
        val g1 = (g0 + 1).coerceAtMost(size - 1)
        val b1 = (b0 + 1).coerceAtMost(size - 1)
        val fr = sr - r0
        val fg = sg - g0
        val fb = sb - b0

        val c000 = lutRgb(lut, r0, g0, b0)
        val c100 = lutRgb(lut, r1, g0, b0)
        val c010 = lutRgb(lut, r0, g1, b0)
        val c110 = lutRgb(lut, r1, g1, b0)
        val c001 = lutRgb(lut, r0, g0, b1)
        val c101 = lutRgb(lut, r1, g0, b1)
        val c011 = lutRgb(lut, r0, g1, b1)
        val c111 = lutRgb(lut, r1, g1, b1)

        return FloatArray(3) { channel ->
            lerp(
                lerp(
                    lerp(c000[channel], c100[channel], fr),
                    lerp(c010[channel], c110[channel], fr),
                    fg,
                ),
                lerp(
                    lerp(c001[channel], c101[channel], fr),
                    lerp(c011[channel], c111[channel], fr),
                    fg,
                ),
                fb,
            )
        }
    }

    fun blend(original: FloatArray, graded: FloatArray, intensity: Float): FloatArray =
        FloatArray(3) { index ->
            val t = intensity.coerceIn(0f, 1f)
            original[index] * (1f - t) + graded[index] * t
        }

    fun adjustContrast(value: Float, contrast: Float): Float =
        ((value - 0.5f) * (1f + contrast.coerceIn(-1f, 1f)) + 0.5f).coerceIn(0f, 1f)

    fun adjustSaturation(r: Float, g: Float, b: Float, saturation: Float): FloatArray {
        val luminance = 0.2126f * r + 0.7152f * g + 0.0722f * b
        val factor = 1f + saturation.coerceIn(-1f, 1f)
        return FloatArray(3) { index ->
            val value = when (index) {
                0 -> r
                1 -> g
                2 -> b
                else -> 0f
            }
            (luminance + (value - luminance) * factor).coerceIn(0f, 1f)
        }
    }

    private fun lutRgb(lut: LutData, r: Int, g: Int, b: Int): FloatArray {
        // .cube order is fastest in B, then G, then R.
        val index = ((r * lut.size + g) * lut.size + b) * 3
        return floatArrayOf(lut.values[index], lut.values[index + 1], lut.values[index + 2])
    }

    private fun lerp(a: Float, b: Float, t: Float): Float = a + (b - a) * t
}
