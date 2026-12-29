package com.fitstore.app.core.designsystem

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/** The five parts of the app. Each owns one hue, which tints its glass and its background glow. */
enum class Pillar { Home, Train, Run, Food, Store }

@Immutable
data class FitColors(
    val isDark: Boolean,
    val ink: Color,
    val inkRaised: Color,
    val text: Color,
    val textMuted: Color,
    val glass: Color,
    val glassStrong: Color,
    val edgeLight: Color,
    val edgeShade: Color,
    val hairline: Color,
    val scrim: Color,
    val onAccent: Color,
    val sun: Color,
    val ember: Color,
    val tide: Color,
    val leaf: Color,
    val iris: Color,
    val positive: Color,
    val warning: Color,
    val danger: Color,
) {
    fun of(pillar: Pillar): Color = when (pillar) {
        Pillar.Home -> sun
        Pillar.Train -> ember
        Pillar.Run -> tide
        Pillar.Food -> leaf
        Pillar.Store -> iris
    }

    /** The second glow behind a screen, so the glass has two hues to pick up. */
    fun companion(pillar: Pillar): Color = when (pillar) {
        Pillar.Home -> ember
        Pillar.Train -> sun
        Pillar.Run -> iris
        Pillar.Food, Pillar.Store -> tide
    }
}

val DarkFitColors = FitColors(
    isDark = true,
    ink = Color(0xFF0A0C13),
    inkRaised = Color(0xFF161925),
    text = Color(0xFFF5F6FA),
    textMuted = Color(0xFFB0B6C8),
    glass = Color(0x0EFFFFFF),
    glassStrong = Color(0x21FFFFFF),
    edgeLight = Color(0x80FFFFFF),
    edgeShade = Color(0x12FFFFFF),
    hairline = Color(0x1FFFFFFF),
    scrim = Color(0x99050609),
    onAccent = Color(0xFF15110E),
    sun = Color(0xFFFFC46B),
    ember = Color(0xFFFF7A4D),
    tide = Color(0xFF5CC8F5),
    leaf = Color(0xFFA9D65C),
    iris = Color(0xFFB39BFF),
    positive = Color(0xFF6FDC9A),
    warning = Color(0xFFFFC46B),
    danger = Color(0xFFFF8A8A),
)

val LightFitColors = FitColors(
    isDark = false,
    ink = Color(0xFFEEF0F5),
    inkRaised = Color(0xFFFFFFFF),
    text = Color(0xFF12141C),
    textMuted = Color(0xFF4D5364),
    glass = Color(0x85FFFFFF),
    glassStrong = Color(0xD1FFFFFF),
    edgeLight = Color(0xFFFFFFFF),
    edgeShade = Color(0x1412141C),
    hairline = Color(0x2112141C),
    scrim = Color(0x6612141C),
    onAccent = Color(0xFFFFFFFF),
    sun = Color(0xFF8F5A00),
    ember = Color(0xFFB93C12),
    tide = Color(0xFF07658F),
    leaf = Color(0xFF47700E),
    iris = Color(0xFF6243C9),
    positive = Color(0xFF17703F),
    warning = Color(0xFF8F5A00),
    danger = Color(0xFFB3261E),
)

val LocalFitColors = staticCompositionLocalOf { DarkFitColors }
val LocalPillar = staticCompositionLocalOf { Pillar.Home }
