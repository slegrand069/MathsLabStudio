package com.studiostefan.mathslabstudio.ui

import androidx.compose.ui.graphics.Color
import kotlinx.serialization.Serializable

@Serializable
data class LifePreferences(
    val livingColorArgb: Long = 0xFF72E6B1L,
    val randomWidth: Int = 2_048,
    val randomHeight: Int = 2_048,
    val randomDensityPercent: Double = 10.0,
    val pencilRadius: Int = 3,
    val eraserRadius: Int = 3,
)

/** Preferences store portable 32-bit ARGB, never Compose's packed ULong Color representation. */
internal fun LifePreferences.livingColor(): Color =
    if (livingColorArgb in 0L..0xFFFF_FFFFL) Color(livingColorArgb.toInt()) else Color(0xFF72E6B1)

internal fun Color.toStoredArgbLong(): Long {
    val argb = ((alpha * 255f + 0.5f).toInt() shl 24) or
        ((red * 255f + 0.5f).toInt() shl 16) or
        ((green * 255f + 0.5f).toInt() shl 8) or
        (blue * 255f + 0.5f).toInt()
    return argb.toLong() and 0xFFFF_FFFFL
}
