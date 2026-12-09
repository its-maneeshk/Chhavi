package com.chhavi.core.pose

object PoseTemplates {
    val portraitStanding = PoseTemplate(
        id = "portrait-standing",
        name = "Portrait Standing",
        description = "Stand tall with relaxed shoulders and a softly angled pose.",
        points = mapOf(
            11 to PosePoint(0.35f, 0.32f),
            12 to PosePoint(0.65f, 0.32f),
            13 to PosePoint(0.27f, 0.48f),
            14 to PosePoint(0.72f, 0.43f),
            23 to PosePoint(0.40f, 0.68f),
            24 to PosePoint(0.60f, 0.68f),
            25 to PosePoint(0.38f, 0.84f),
            26 to PosePoint(0.62f, 0.82f),
        ),
    )

    val sittingCasual = PoseTemplate(
        id = "sitting-casual",
        name = "Sitting Casual",
        description = "Sit relaxed with one leg forward and shoulders open.",
        points = mapOf(
            11 to PosePoint(0.34f, 0.26f),
            12 to PosePoint(0.66f, 0.28f),
            13 to PosePoint(0.25f, 0.43f),
            14 to PosePoint(0.62f, 0.44f),
            23 to PosePoint(0.42f, 0.52f),
            24 to PosePoint(0.58f, 0.52f),
            25 to PosePoint(0.31f, 0.73f),
            26 to PosePoint(0.69f, 0.63f),
            27 to PosePoint(0.38f, 0.89f),
            28 to PosePoint(0.72f, 0.78f),
        ),
    )

    val dynamicAngle = PoseTemplate(
        id = "dynamic-angle",
        name = "Dynamic Angle",
        description = "Turn the shoulders, extend one arm, and create a diagonal line.",
        points = mapOf(
            11 to PosePoint(0.34f, 0.34f),
            12 to PosePoint(0.58f, 0.28f),
            13 to PosePoint(0.20f, 0.25f),
            14 to PosePoint(0.72f, 0.38f),
            15 to PosePoint(0.12f, 0.40f),
            16 to PosePoint(0.83f, 0.24f),
            23 to PosePoint(0.40f, 0.67f),
            24 to PosePoint(0.62f, 0.62f),
            25 to PosePoint(0.34f, 0.86f),
            26 to PosePoint(0.67f, 0.82f),
        ),
    )

    val all: List<PoseTemplate> = listOf(portraitStanding, sittingCasual, dynamicAngle)
}
