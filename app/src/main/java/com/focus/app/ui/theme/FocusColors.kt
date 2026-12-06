package com.focus.app.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/**
 * Focus — Calm Obsidian Sanctuary (V2 Neuro-UX Top 1% Edition) color palette.
 * 90%+ low-arousal OLED obsidian neutrals paired with 5 restrained semantic accents.
 */
object FocusPalette {
    // True OLED Obsidian Neutrals
    val Canvas = Color(0xFF090B0E)
    val NavBarSurface = Color(0xFF0D1016)
    val CardSurface = Color(0xFF11151B)
    val CardSurfaceElevated = Color(0xFF171C24)
    val ElevatedSurface = Color(0xFF171C24)
    val SurfaceControl = Color(0xFF1F2631)
    val BorderHairline = Color(0xFF1E2430)
    val BorderSpecular = Color(0xFF2B3444)
    val BorderSubtle = Color(0xFF161B24)

    // Ink & Warm Alabaster Primary CTA
    val TextPrimary = Color(0xFFF3F5F8)
    val TextSecondary = Color(0xFF9AA5B4)
    val TextMuted = Color(0xFF5E6978)
    val SilkAlabaster = Color(0xFFF3F5F8)
    val SilkAlabasterInk = Color(0xFF090B0E)

    // 1. Sage Verdigris — Deep flow, reclaimed time, active calm shields
    val Mint = Color(0xFF34D399)
    val MintBright = Color(0xFF5AF0B3)
    val MintContainer = Color(0xFF0F261F)
    val MintBorder = Color(0xFF1E4B3C)

    // 2. Dusk Periwinkle — Automated rhythms, strict protections, willpower insights
    val Indigo = Color(0xFF8B95F6)
    val IndigoDeep = Color(0xFF161830)
    val IndigoContainer = Color(0xFF191D33)
    val IndigoBorder = Color(0xFF333B66)

    // 3. Warm Amber — Streaks, effort milestones, certified study stamps
    val Gold = Color(0xFFEAB354)
    val GoldContainer = Color(0xFF2B2110)
    val GoldBorder = Color(0xFF4F3B19)

    // 4. Muted Clay Rose — Non-alarming distracting usage & gentle friction cues
    val Coral = Color(0xFFE87584)
    val CoralBright = Color(0xFFF08A98)
    val CoralContainer = Color(0xFF28171C)
    val CoralBorder = Color(0xFF4C2831)

    // 5. Mist Ice — Physiological breathing pause, grace freezes, notification digests
    val Cyan = Color(0xFF67C6F0)
    val CyanContainer = Color(0xFF12232F)
    val CyanBorder = Color(0xFF224258)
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
