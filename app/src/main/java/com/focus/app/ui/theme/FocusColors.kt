package com.focus.app.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/**
 * Nocturnal Slate & Verdigris Studio (Top-1% Edition) color palette.
 * Pairs layered midnight-slate neutrals with 5 domain-coded accents.
 */
object FocusPalette {
    // Layered Midnight Slate Neutrals
    val Canvas = Color(0xFF0B0E12)
    val CardSurface = Color(0xFF131820)
    val CardSurfaceElevated = Color(0xFF171D27)
    val ElevatedSurface = Color(0xFF1B222D)
    val BorderHairline = Color(0xFF232B38)
    val BorderSpecular = Color(0xFF323E52)
    val BorderSubtle = Color(0xFF1A212C)

    // Ink & High-Contrast Silk Alabaster
    val TextPrimary = Color(0xFFF4F6F9)
    val TextSecondary = Color(0xFFA8B3C5)
    val TextMuted = Color(0xFF6D788A)
    val SilkAlabaster = Color(0xFFF4F6F9)
    val SilkAlabasterInk = Color(0xFF0B0E12)

    // 1. Verdigris Mint — Focus progress, productive apps, active shields
    val Mint = Color(0xFF34D399)
    val MintBright = Color(0xFF6EE7B7)
    val MintContainer = Color(0xFF0D2B22)
    val MintBorder = Color(0xFF1A4D3E)

    // 2. Twilight Indigo — Focus Sanctuary aurora, Pomodoro flow, C68 Planner, strict toggles
    val Indigo = Color(0xFF818CF8)
    val IndigoDeep = Color(0xFF1E1B4B)
    val IndigoContainer = Color(0xFF1C2038)
    val IndigoBorder = Color(0xFF313966)

    // 3. Warm Champagne Gold — Streak flames, milestone celebrations, Rega halo, CERTIFIED seals
    val Gold = Color(0xFFF5B74F)
    val GoldContainer = Color(0xFF3A270B)
    val GoldBorder = Color(0xFF5C3E14)

    // 4. Soft Terracotta Coral — Distracting screen time, exceeded limits, friction warnings
    val Coral = Color(0xFFFB7185)
    val CoralBright = Color(0xFFF87171)
    val CoralContainer = Color(0xFF2F151D)
    val CoralBorder = Color(0xFF572432)

    // 5. Glacier Cyan — Streak freezes, recovery sessions, notification batching digests
    val Cyan = Color(0xFF38BDF8)
    val CyanContainer = Color(0xFF0F2736)
    val CyanBorder = Color(0xFF1C4661)
}

@Immutable
data class FocusExtendedColors(
    val canvas: Color = FocusPalette.Canvas,
    val card: Color = FocusPalette.CardSurface,
    val elevated: Color = FocusPalette.ElevatedSurface,
    val border: Color = FocusPalette.BorderHairline,
    val textPrimary: Color = FocusPalette.TextPrimary,
    val textSecondary: Color = FocusPalette.TextSecondary,
    val textMuted: Color = FocusPalette.TextMuted,
    val silkAlabaster: Color = FocusPalette.SilkAlabaster,
    val silkAlabasterInk: Color = FocusPalette.SilkAlabasterInk,
    val mint: Color = FocusPalette.Mint,
    val mintContainer: Color = FocusPalette.MintContainer,
    val indigo: Color = FocusPalette.Indigo,
    val indigoContainer: Color = FocusPalette.IndigoContainer,
    val gold: Color = FocusPalette.Gold,
    val goldContainer: Color = FocusPalette.GoldContainer,
    val coral: Color = FocusPalette.Coral,
    val coralContainer: Color = FocusPalette.CoralContainer,
    val cyan: Color = FocusPalette.Cyan,
    val cyanContainer: Color = FocusPalette.CyanContainer,
)

val LocalFocusColors = staticCompositionLocalOf { FocusExtendedColors() }
