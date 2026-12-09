package com.chhavi.core.gl

/**
 * Immutable 3D LUT texture data in z-major RGB order.
 */
data class LutData(
    val title: String,
    val size: Int,
    val domainMin: FloatArray = FloatArray(3) { 0f },
    val domainMax: FloatArray = FloatArray(3) { 1f },
    val values: FloatArray,
) {
    fun validate(): String? {
        if (size < 2) return "LUT size must be at least 2."
        if (values.size != size * size * size * 3) {
            return "LUT contains ${values.size / 3} entries; $size^3 entries are required."
        }
        if (domainMin.size != 3 || domainMax.size != 3) return "Invalid LUT domain."
        if (domainMin.indices.any { domainMin[it] >= domainMax[it] }) {
            return "LUT domain minimum must be lower than domain maximum."
        }
        if (values.any { !it.isFinite() || it < -0.001f || it > 1.001f }) {
            return "LUT contains an invalid RGB value."
        }
        return null
    }
}
