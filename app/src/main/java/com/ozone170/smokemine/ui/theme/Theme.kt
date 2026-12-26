package com.ozone170.smokemine.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

object MineColors {
    val BgCanvas = Color(0xFF0B0F14)
    val SurfaceCard = Color(0xFF131A23)
    val SurfaceElevated = Color(0xFF1B2430)
    val BorderSubtle = Color(0xFF263242)
    val TextPrimary = Color(0xFFF1F5F9)
    val TextSecondary = Color(0xFF94A3B8)
    val AccentCyan = Color(0xFF06B6D4)
    val AccentIndigo = Color(0xFF818CF8)
    val SafeGreen = Color(0xFF22C55E)
    val WarnAmber = Color(0xFFF59E0B)
    val HazardRed = Color(0xFFEF4444)
    val SentryViolet = Color(0xFFA855F7)
}

val TabularMono = TextStyle(
    fontFamily = FontFamily.Monospace,
    fontFeatureSettings = "tnum"
)

private val MineDarkColorScheme = darkColorScheme(
    primary = MineColors.AccentCyan,
    onPrimary = MineColors.BgCanvas,
    secondary = MineColors.AccentIndigo,
    onSecondary = MineColors.BgCanvas,
    tertiary = MineColors.SentryViolet,
    onTertiary = MineColors.TextPrimary,
    background = MineColors.BgCanvas,
    onBackground = MineColors.TextPrimary,
    surface = MineColors.SurfaceCard,
    onSurface = MineColors.TextPrimary,
    surfaceVariant = MineColors.SurfaceElevated,
    onSurfaceVariant = MineColors.TextSecondary,
    outline = MineColors.BorderSubtle,
    error = MineColors.HazardRed,
    onError = MineColors.TextPrimary
)

private val MineTypography = Typography(
    titleLarge = TextStyle(
        fontWeight = FontWeight.Bold,
        fontSize = 20.sp,
        color = MineColors.TextPrimary
    ),
    titleMedium = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        color = MineColors.TextPrimary
    ),
    labelMedium = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 12.sp,
        color = MineColors.TextSecondary
    ),
    bodyMedium = TextStyle(
        fontSize = 14.sp,
        color = MineColors.TextPrimary
    ),
    bodySmall = TextStyle(
        fontSize = 12.sp,
        color = MineColors.TextSecondary
    )
)

@Composable
fun SmokeMineTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = MineDarkColorScheme,
        typography = MineTypography,
        content = content
    )
}
