package com.focus.app.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/**
 * Focus — Calm Obsidian Sanctuary (V2 Neuro-UX · Stitch HTML exact tokens).
 * Matched 1:1 to Stitch design system `assets/9340734254318554811`.
 */
object FocusPalette {
    // True OLED Obsidian Neutrals (exact Stitch Tailwind tokens)
    val Canvas = Color(0xFF0C0E11)               // surface-container-lowest
    val NavBarSurface = Color(0xFF0C0E11)        // surface-container-lowest
    val SurfaceBase = Color(0xFF111317)          // surface / background
    val CardSurface = Color(0xFF1A1C1F)          // surface-container-low
    val CardSurfaceElevated = Color(0xFF1E2023)  // surface-container
    val ElevatedSurface = Color(0xFF1E2023)      // surface-container
    val SurfaceControl = Color(0xFF282A2D)       // surface-container-high
    val SurfaceHighest = Color(0xFF333538)       // surface-container-highest
    val OutlineVariant = Color(0xFF3C4A42)       // outline-variant (sage-charcoal hairline)
    val BorderHairline = Color(0x403C4A42)       // outline-variant/25
    val BorderSpecular = Color(0x663C4A42)       // outline-variant/40
    val BorderSubtle = Color(0x333C4A42)         // outline-variant/20

    // Ink & Warm Alabaster Primary CTA
    val TextPrimary = Color(0xFFE2E2E6)          // on-surface
    val TextSecondary = Color(0xFFBBCAC0)        // on-surface-variant
    val TextMuted = Color(0xFF85948B)            // outline
    val SilkAlabaster = Color(0xFFE2E2E6)        // on-surface / inverse-surface
    val SilkAlabasterInk = Color(0xFF0C0E11)     // surface-container-lowest

    // 1. Sage Verdigris — Deep flow, reclaimed time, active calm shields
    val Mint = Color(0xFF34D399)                 // primary-container
    val MintBright = Color(0xFF5AF0B3)           // primary
    val MintContainer = Color(0x1F34D399)        // primary-container/12
    val MintBorder = Color(0x5934D399)           // primary-container/35

    // 2. Soft Periwinkle — Automated rhythms, strict protections, willpower insights
    val Indigo = Color(0xFFBDC2FF)               // secondary
    val IndigoFixed = Color(0xFFDFE0FF)          // secondary-fixed
    val IndigoDeep = Color(0xFF161830)           // aurora top tint
    val IndigoContainer = Color(0x26353F9B)      // secondary-container/15..35
    val IndigoSoftContainer = Color(0x1ABDC2FF)  // secondary/10
    val IndigoBorder = Color(0x4DBDC2FF)         // secondary/30

    // 3. Warm Amber — Streaks, effort milestones, certified study stamps
    val Gold = Color(0xFFE9B253)                 // tertiary-container
    val GoldBright = Color(0xFFFFD084)           // tertiary
    val GoldDim = Color(0xFFF5BD5D)              // tertiary-fixed-dim
    val GoldContainer = Color(0x26E9B253)        // tertiary-container/15
    val GoldBorder = Color(0x40FFD084)           // tertiary/25

    // 4. Soft Clay Rose — Non-alarming distracting usage & gentle friction cues
    val Coral = Color(0xFFFFB4AB)                // error
    val CoralBright = Color(0xFFFFDAD6)          // on-error-container
    val CoralContainer = Color(0x1AFFB4AB)       // error/10
    val CoralBorder = Color(0x33FFB4AB)          // error/20

    // 5. Mist Ice — Physiological breathing pause, grace freezes, notification digests
    val Cyan = Color(0xFF67C6F0)                 // mist-ice
    val CyanContainer = Color(0x1A67C6F0)        // mist-ice/10
    val CyanBorder = Color(0x3867C6F0)           // mist-ice/22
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
