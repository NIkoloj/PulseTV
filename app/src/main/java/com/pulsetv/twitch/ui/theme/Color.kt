package com.pulsetv.twitch.ui.theme

import androidx.compose.ui.graphics.Color

/**
 * Pure Apple TV+ / tvOS monochrome cinema palette:
 * deep OLED obsidian canvas, smoked liquid glass surfaces, crisp pure white focus states,
 * cool titanium silver typography, and surgical Apple System Red solely for LIVE indicators.
 */
object PulseColors {
    val Background = Color(0xFF000000)
    val BackgroundSoft = Color(0xFF0A0B0E)
    val Surface = Color(0xFF141519)
    val SurfaceElevated = Color(0xFF1E2026)
    val SurfaceFocused = Color(0xFF2A2C34)

    val GlassFill = Color(0xB818191E)
    val GlassNav = Color(0x8C2C2C32)
    val GlassFillSelected = Color(0x28FFFFFF)
    val GlassPillDark = Color(0x9E0A0B0E)
    val GlassBorder = Color(0x24FFFFFF)
    val FocusBorder = Color(0xFFFFFFFF)
    val FocusGlow = Color(0x33FFFFFF)

    // Monochrome Apple TV accents (zero Twitch purple)
    val Accent = Color(0xFFFFFFFF)
    val AccentSoft = Color(0xFFD1D5DB)
    val AccentContainer = Color(0x24FFFFFF)

    // Apple System Red — reserved strictly for LIVE dot & destructive errors
    val LiveCrimson = Color(0xFFFF3B30)
    val LiveCrimsonDark = Color(0xE6FF3B30)

    val TextPrimary = Color(0xFFF5F5F7)
    val TextSecondary = Color(0xFFA1A6B3)
    val TextMuted = Color(0xFF6E7380)
    val Success = Color(0xFF30D158)
    val Warning = Color(0xFFFFD60A)
}
