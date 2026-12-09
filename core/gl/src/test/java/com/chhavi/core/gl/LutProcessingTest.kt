package com.chhavi.core.gl

import java.io.StringReader
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LutProcessingTest {
    private fun lut(): LutData = LutParser.parse(
        StringReader(
            """
            TITLE "Test"
            LUT_3D_SIZE 2
            0 0 0
            0 0 1
            0 1 0
            0 1 1
            1 0 0
            1 0 1
            1 1 0
            1 1 1
            """.trimIndent()
        )
    )

    @Test
    fun parserAcceptsValidLut() {
        val lut = lut()
        assertEquals(2, lut.size)
        assertEquals(24, lut.values.size)
        assertEquals(null, lut.validate())
    }

    @Test
    fun parserRejectsMalformedRgb() {
        val exception = runCatching {
            LutParser.parse(StringReader("LUT_3D_SIZE 2\n0 nope 0"))
        }.exceptionOrNull()
        assertTrue(exception is LutParseException)
    }

    @Test
    fun trilinearSampleReturnsEndpoint() {
        val lut = lut()
        val sampled = LutSampler.sample(lut, 1f, 1f, 1f)
        assertEquals(1f, sampled[0], 0.001f)
        assertEquals(1f, sampled[1], 0.001f)
        assertEquals(1f, sampled[2], 0.001f)
    }

    @Test
    fun blendUsesIntensity() {
        val blended = LutSampler.blend(floatArrayOf(0f, 0f, 0f), floatArrayOf(1f, 1f, 1f), 0.25f)
        assertEquals(0.25f, blended[0], 0.001f)
    }
}
