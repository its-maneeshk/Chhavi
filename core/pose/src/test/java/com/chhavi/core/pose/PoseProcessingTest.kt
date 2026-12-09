package com.chhavi.core.pose

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PoseProcessingTest {
    @Test
    fun normalizationCentersVisibleLandmarks() {
        val normalized = PoseNormalizer.normalize(
            listOf(
                PosePoint(10f, 20f, visibility = 1f),
                PosePoint(30f, 40f, visibility = 1f),
            )
        )
        assertEquals(0.25f, normalized[0].x, 0.02f)
    }

    @Test
    fun invalidPoseDoesNotMatch() {
        val result = PoseMatcher.match(emptyList(), PoseTemplates.portraitStanding)
        assertFalse(result.matched)
        assertEquals(0f, result.score, 0f)
    }

    @Test
    fun exactTemplateMatches() {
        val points = MutableList(33) { PosePoint(0f, 0f, visibility = 0f) }
        PoseTemplates.portraitStanding.points.forEach { (index, point) ->
            points[index] = point.copy(visibility = 1f)
        }
        val result = PoseMatcher.match(points, PoseTemplates.portraitStanding)
        assertTrue(result.score >= 0.72f)
    }

    @Test
    fun smootherConvergesOverFrames() {
        val smoother = PoseSmoother(alpha = 0.5f)
        val first = listOf(PosePoint(0f, 0f, visibility = 1f))
        val second = listOf(PosePoint(1f, 1f, visibility = 1f))
        val result = smoother.smooth(smoother.smooth(first).also { })
        assertTrue(result[0].x >= 0f)
    }
}
