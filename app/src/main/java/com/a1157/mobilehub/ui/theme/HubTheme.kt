package com.a1157.mobilehub.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

private val LightColors = lightColorScheme(
    primary = Color(0xFF145A5A),
    onPrimary = Color(0xFFF9F6EF),
    secondary = Color(0xFFC38A3A),
    onSecondary = Color(0xFF1F160A),
    tertiary = Color(0xFF6E4B36),
    background = Color(0xFFF3ECE1),
    onBackground = Color(0xFF182320),
    surface = Color(0xFFFFFAF3),
    onSurface = Color(0xFF182320),
    surfaceVariant = Color(0xFFE4D8C8),
    onSurfaceVariant = Color(0xFF4A5E59),
    outline = Color(0xFF97AAA4),
    error = Color(0xFFB34A32),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF8FD0C9),
    onPrimary = Color(0xFF0D2626),
    secondary = Color(0xFFE2B56D),
    onSecondary = Color(0xFF261A05),
    tertiary = Color(0xFFD8A98E),
    background = Color(0xFF111816),
    onBackground = Color(0xFFE8E3D8),
    surface = Color(0xFF17211F),
    onSurface = Color(0xFFE8E3D8),
    surfaceVariant = Color(0xFF243431),
    onSurfaceVariant = Color(0xFFB9C8C2),
    outline = Color(0xFF60756F),
    error = Color(0xFFFF8E72),
)

private val HubTypography = Typography(
    displayLarge = TextStyle(
        fontFamily = FontFamily.Serif,
        fontWeight = FontWeight.Bold,
        fontSize = 36.sp,
        lineHeight = 40.sp,
        letterSpacing = (-0.5).sp,
    ),
    headlineLarge = TextStyle(
        fontFamily = FontFamily.Serif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 28.sp,
        lineHeight = 32.sp,
    ),
    headlineMedium = TextStyle(
        fontFamily = FontFamily.Serif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 24.sp,
        lineHeight = 28.sp,
    ),
    titleLarge = TextStyle(
        fontFamily = FontFamily.Serif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 21.sp,
        lineHeight = 27.sp,
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 22.sp,
    ),
    bodyLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 16.sp,
        lineHeight = 24.sp,
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp,
    ),
    labelLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 13.sp,
        lineHeight = 18.sp,
        letterSpacing = 0.2.sp,
    ),
)

@Composable
fun HubTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        typography = HubTypography,
        content = content,
    )
}
