package com.chhavi.core.gl

data class LutPreset(
    val id: String,
    val name: String,
    val assetPath: String,
)

object LutPresets {
    val naturalWarm = LutPreset("natural_warm", "Natural Warm", "luts/natural_warm.cube")
    val cinematic = LutPreset(
        "cinematic_teal_orange",
        "Cinematic Teal & Orange",
        "luts/cinematic_teal_orange.cube",
    )
    val vintage = LutPreset("vintage_film", "Vintage Film", "luts/vintage_film.cube")
    val crispBw = LutPreset("crisp_bw", "Crisp Black & White", "luts/crisp_bw.cube")
    val bundled = listOf(naturalWarm, cinematic, vintage, crispBw)
}
