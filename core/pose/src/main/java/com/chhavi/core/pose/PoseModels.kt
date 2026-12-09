package com.chhavi.core.pose

data class PosePoint(
    val x: Float,
    val y: Float,
    val z: Float = 0f,
    val visibility: Float = 1f,
)

data class PoseTemplate(
    val id: String,
    val name: String,
    val description: String,
    val points: Map<Int, PosePoint>,
)

data class PoseFrame(
    val points: List<PosePoint>,
    val timestampNanos: Long,
)

data class PoseAlignment(
    val score: Float,
    val matched: Boolean,
    val alignedIndices: Set<Int>,
)
