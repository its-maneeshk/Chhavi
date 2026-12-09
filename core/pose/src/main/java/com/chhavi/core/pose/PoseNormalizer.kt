package com.chhavi.core.pose

import kotlin.math.pow
import kotlin.math.sqrt

object PoseNormalizer {
    fun normalize(points: List<PosePoint>): List<PosePoint> {
        val visible = points.filter { it.visibility >= 0.5f }
        if (visible.isEmpty()) return emptyList()
        val minX = visible.minOf { it.x }
        val maxX = visible.maxOf { it.x }
        val minY = visible.minOf { it.y }
        val maxY = visible.maxOf { it.y }
        val centerX = (minX + maxX) / 2f
        val centerY = (minY + maxY) / 2f
        val scale = maxOf(maxX - minX, maxY - minY).coerceAtLeast(0.001f)
        return points.map {
            if (it.visibility < 0.5f) it.copy(x = 0f, y = 0f)
            else it.copy(
                x = (it.x - centerX) / scale + 0.5f,
                y = (it.y - centerY) / scale + 0.5f,
            )
        }
    }

    fun distance(a: PosePoint, b: PosePoint): Float =
        sqrt((a.x - b.x).pow(2) + (a.y - b.y).pow(2))
}
