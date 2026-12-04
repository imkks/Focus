package com.focus.app.ui.theme

import android.app.Activity
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat

private val NocturnalDarkScheme = darkColorScheme(
    primary = FocusPalette.Mint,
    onPrimary = FocusPalette.SilkAlabasterInk,
    primaryContainer = FocusPalette.MintContainer,
    onPrimaryContainer = FocusPalette.MintBright,
    secondary = FocusPalette.Gold,
    onSecondary = FocusPalette.SilkAlabasterInk,
    secondaryContainer = FocusPalette.GoldContainer,
    onSecondaryContainer = FocusPalette.Gold,
    tertiary = FocusPalette.Indigo,
    onTertiary = FocusPalette.TextPrimary,
    tertiaryContainer = FocusPalette.IndigoContainer,
    onTertiaryContainer = FocusPalette.Indigo,
    background = FocusPalette.Canvas,
    onBackground = FocusPalette.TextPrimary,
    surface = FocusPalette.CardSurface,
    onSurface = FocusPalette.TextPrimary,
    surfaceVariant = FocusPalette.ElevatedSurface,
    onSurfaceVariant = FocusPalette.TextSecondary,
    outline = FocusPalette.BorderHairline,
    outlineVariant = FocusPalette.BorderHairline,
    error = FocusPalette.Coral,
    onError = FocusPalette.SilkAlabasterInk,
    errorContainer = FocusPalette.CoralContainer,
    onErrorContainer = FocusPalette.Coral,
)

private val FocusTypography = Typography(
    displayLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 48.sp,
        lineHeight = 54.sp,
        letterSpacing = (-1.0).sp,
        fontFeatureSettings = "tnum",
    ),
    headlineLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 28.sp,
        lineHeight = 34.sp,
        letterSpacing = (-0.5).sp,
    ),
    headlineMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 22.sp,
        lineHeight = 28.sp,
        letterSpacing = (-0.25).sp,
    ),
    titleLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 18.sp,
        lineHeight = 24.sp,
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 15.sp,
        lineHeight = 20.sp,
    ),
    bodyLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 22.sp,
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        lineHeight = 19.sp,
    ),
    labelLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 18.sp,
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp,
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 14.sp,
        letterSpacing = 0.4.sp,
    ),
)

@Composable
fun FocusTheme(
    content: @Composable () -> Unit,
) {
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                window.statusBarColor = FocusPalette.Canvas.toArgb()
                window.navigationBarColor = FocusPalette.Canvas.toArgb()
                WindowCompat.getInsetsController(window, view).apply {
                    isAppearanceLightStatusBars = false
                    isAppearanceLightNavigationBars = false
                }
            }
        }
    }

    CompositionLocalProvider(LocalFocusColors provides FocusExtendedColors()) {
        MaterialTheme(
            colorScheme = NocturnalDarkScheme,
            typography = FocusTypography,
            content = content,
        )
    }
}

object FocusThemeTokens {
    val colors: FocusExtendedColors
        @Composable get() = LocalFocusColors.current
}
