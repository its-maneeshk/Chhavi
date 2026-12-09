package com.chhavi.core.pose

class PoseSmoother(private val alpha: Float = 0.32f) {
    private var previous: MutableList<PosePoint>? = null

    fun smooth(points: List<PosePoint>): List<PosePoint> {
        val before = previous
        if (before == null || before.size != points.size) {
            previous = points.toMutableList()
            return points
        }
        val smoothed = points.mapIndexed { index, point ->
            val old = before[index]
            if (point.visibility < 0.5f || old.visibility < 0.5f) {
                point
            } else {
                val t = alpha.coerceIn(0.05f, 0.9f)
                PosePoint(
                    x = old.x + (point.x - old.x) * t,
                    y = old.y + (point.y - old.y) * t,
                    z = old.z + (point.z - old.z) * t,
                    visibility = maxOf(old.visibility, point.visibility),
                )
            }
        }
        previous = smoothed.toMutableList()
        return smoothed
    }

    fun reset() {
        previous = null
    }
}
