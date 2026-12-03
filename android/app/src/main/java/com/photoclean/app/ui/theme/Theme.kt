package com.photoclean.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/**
 * Prototype A · OLED Darkroom Design Tokens (Distilled, Zero AI Slop)
 * Disciplined monochrome surfaces + crisp white ink + semantic red/amber/blue roles only.
 */
object DarkroomTokens {
    val PureBlack = Color(0xFF000000)
    val DeepDarkroom = Color(0xFF050507)
    val SurfaceLevel1 = Color(0xFF111114)
    val SurfaceLevel2 = Color(0xFF1A1A1F)
    val SurfaceLevel3 = Color(0xFF24242A)

    val GlassFill = Color(0xCC222227)
    val GlassBorder = Color(0x26FFFFFF)
    val HairlineBorder = Color(0x1AFFFFFF)

    val TextPrimary = Color(0xFFFFFFFF)
    val TextSecondary = Color(0xB3FFFFFF)   // >= 7:1 contrast on pure black
    val TextMuted = Color(0x80FFFFFF)       // >= 4.5:1 contrast on pure black

    val DangerRed = Color(0xFFFF453A)
    val BestStarYellow = Color(0xFFFFD60A)
    val SelectBlue = Color(0xFF0A84FF)

    // Crimson edge feedback on right-swipe discard
    val CrimsonGlowColors = listOf(
        Color.Transparent,
        Color(0x7ABE1818),
        Color(0xD6DC2626)
    )

    val SerifFamily = FontFamily.Serif
    val SansFamily = FontFamily.SansSerif
}

private val PhotoCleanDarkColorScheme = darkColorScheme(
    primary = Color.White,
    onPrimary = Color.Black,
    secondary = Color(0xFFD4D4D8),
    onSecondary = Color.Black,
    background = DarkroomTokens.PureBlack,
    onBackground = Color.White,
    surface = DarkroomTokens.SurfaceLevel1,
    onSurface = Color.White,
    surfaceVariant = DarkroomTokens.SurfaceLevel2,
    onSurfaceVariant = DarkroomTokens.TextSecondary,
    outline = DarkroomTokens.HairlineBorder,
    error = DarkroomTokens.DangerRed,
    onError = Color.White
)

private val PhotoCleanTypography = Typography(
    displayLarge = TextStyle(
        fontFamily = DarkroomTokens.SerifFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 44.sp,
        lineHeight = 48.sp,
        letterSpacing = (-0.5).sp,
        color = Color.White
    ),
    headlineMedium = TextStyle(
        fontFamily = DarkroomTokens.SansFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 22.sp,
        lineHeight = 28.sp,
        color = Color.White
    ),
    titleMedium = TextStyle(
        fontFamily = DarkroomTokens.SansFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 22.sp,
        color = Color.White
    ),
    bodyMedium = TextStyle(
        fontFamily = DarkroomTokens.SansFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        color = Color.White
    ),
    labelMedium = TextStyle(
        fontFamily = DarkroomTokens.SansFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        color = DarkroomTokens.TextSecondary
    )
)

@Composable
fun PhotoCleanTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = PhotoCleanDarkColorScheme,
        typography = PhotoCleanTypography,
        content = content
    )
}
