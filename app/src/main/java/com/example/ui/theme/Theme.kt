package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val DarkColorScheme = darkColorScheme(
    primary = ApexPrimary,
    onPrimary = Color.White,
    primaryContainer = Color(0xFF312E81),
    onPrimaryContainer = Color(0xFFE0E7FF),
    secondary = ApexSecondary,
    onSecondary = Color(0xFF082F49),
    secondaryContainer = Color(0xFF0C4A6E),
    onSecondaryContainer = Color(0xFFE0F2FE),
    tertiary = ApexEmerald,
    onTertiary = Color(0xFF052E16),
    background = ApexDarkBg,
    onBackground = Color(0xFFF1F5F9),
    surface = ApexDarkSurface,
    onSurface = Color(0xFFF1F5F9),
    surfaceVariant = ApexDarkSurfaceElevated,
    onSurfaceVariant = Color(0xFF94A3B8),
    outline = ApexDarkBorder,
    error = ApexRose,
    onError = Color.White
)

private val LightColorScheme = lightColorScheme(
    primary = Color(0xFF4F46E5),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE0E7FF),
    onPrimaryContainer = Color(0xFF1E1B4B),
    secondary = Color(0xFF0284C7),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE0F2FE),
    onSecondaryContainer = Color(0xFF0C4A6E),
    tertiary = Color(0xFF059669),
    onTertiary = Color.White,
    background = ApexLightBg,
    onBackground = Color(0xFF0F172A),
    surface = ApexLightSurface,
    onSurface = Color(0xFF0F172A),
    surfaceVariant = ApexLightSurfaceElevated,
    onSurfaceVariant = Color(0xFF475569),
    outline = ApexLightBorder,
    error = Color(0xFFE11D48),
    onError = Color.White
)

@Composable
fun ApexTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}
