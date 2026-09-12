package com.duomotion.demo

import androidx.compose.ui.graphics.Color

/**
 * High-key light palette: near-white ground, deep navy type, denim accent.
 *
 * Not pure white anywhere. The fold shades the far side of the glass, and against a clinical
 * white that shading reads as dirt, where against a faintly warm ground it reads as shadow.
 */
object MusicPalette {
    val Paper = Color(0xFFF7F6F3)
    val Surface = Color(0xFFFFFFFF)
    val Ink = Color(0xFF13213C)
    val Subtle = Color(0xFF6B7789)
    val Hairline = Color(0xFFE4E2DD)

    val Denim = Color(0xFF3C5E80)
    val DenimDeep = Color(0xFF23405C)
    val Steel = Color(0xFF8FA3B8)
    val Signal = Color(0xFFC8452E)

    /** Packed 0xRRGGBB handed to the fold shader for the space beyond the folded edge. */
    const val VoidRgb: Int = 0xE6E4DF
}
