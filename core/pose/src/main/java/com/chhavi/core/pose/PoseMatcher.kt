package com.chhavi.core.pose

object PoseMatcher {
    fun match(
        detected: List<PosePoint>,
        template: PoseTemplate,
        threshold: Float = 0.16f,
    ): PoseAlignment {
        if (detected.size < 33) return PoseAlignment(0f, false, emptySet())
        val normalizedDetected = PoseNormalizer.normalize(detected)
        val templatePoints = MutableList(33) { PosePoint(0f, 0f, visibility = 0f) }
        template.points.forEach { (index, point) ->
            templatePoints[index] = point.copy(visibility = 1f)
        }
        val normalizedTemplate = PoseNormalizer.normalize(templatePoints)
        var alignedCount = 0
        var totalDistance = 0f
        val aligned = mutableSetOf<Int>()

        template.points.forEach { (index, target) ->
            val point = normalizedDetected.getOrNull(index) ?: return@forEach
            if (point.visibility < 0.5f) return@forEach
            val normalizedTarget = normalizedTemplate.getOrNull(index)
                ?: target.copy(visibility = 0f)
            val distance = PoseNormalizer.distance(point, normalizedTarget)
            totalDistance += distance
            if (distance <= threshold) {
                alignedCount++
                aligned += index
            }
        }

        val compared = template.points.values.size
        val score = if (compared == 0) 0f else {
            (alignedCount.toFloat() / compared).coerceIn(0f, 1f)
        }
        return PoseAlignment(
            score = score,
            matched = score >= 0.72f,
            alignedIndices = aligned,
        )
    }
}
