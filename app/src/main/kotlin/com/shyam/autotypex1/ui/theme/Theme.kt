package com.shyam.autotypex1.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import com.shyam.autotypex1.data.ThemeMode

@Immutable
data class AppStatusColors(
    val warningContainer: Color,
    val onWarningContainer: Color
)

val LocalAppStatusColors = staticCompositionLocalOf {
    AppStatusColors(
        warningContainer = Color(0xFFFFF4D8),
        onWarningContainer = Color(0xFFB77900)
    )
}

private val LightColorScheme = lightColorScheme(
    primary = Color(0xFF2A62FE),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE6EDFF),
    onPrimaryContainer = Color(0xFF0A2472),
    tertiary = Color(0xFF1B7F3A),
    background = Color(0xFFF4F6FA),
    onBackground = Color(0xFF191B23),
    surface = Color(0xFFF4F6FA),
    onSurface = Color(0xFF191B23),
    surfaceVariant = Color.White,
    onSurfaceVariant = Color(0xFF686B74),
    outlineVariant = Color(0xFFE8EAF0),
    error = Color(0xFFBA1A1A),
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002)
)

private val DarkColorScheme = darkColorScheme(
    primary = Color(0xFF66D1F5),
    onPrimary = Color(0xFF003548),
    primaryContainer = Color(0xFF004D67),
    onPrimaryContainer = Color(0xFFCDEAF8),
    tertiary = Color(0xFF6DD58C),
    background = Color.Black,
    onBackground = Color(0xFFE2E2E6),
    surface = Color.Black,
    onSurface = Color(0xFFE2E2E6),
    surfaceVariant = Color(0xFF1A1F24),
    onSurfaceVariant = Color(0xFFC4C6D0),
    outlineVariant = Color(0xFF2A3038),
    error = Color(0xFFFFB4AB),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6)
)

private val LightStatusColors = AppStatusColors(
    warningContainer = Color(0xFFFFF4D8),
    onWarningContainer = Color(0xFFB77900)
)

private val DarkStatusColors = AppStatusColors(
    warningContainer = Color(0xFF3A2E14),
    onWarningContainer = Color(0xFFFFCF66)
)

@Composable
fun AutoTypeX1Theme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    content: @Composable () -> Unit
) {
    val isDark = when (themeMode) {
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }
    val statusColors = if (isDark) DarkStatusColors else LightStatusColors
    CompositionLocalProvider(LocalAppStatusColors provides statusColors) {
        MaterialTheme(
            colorScheme = if (isDark) DarkColorScheme else LightColorScheme,
            content = content
        )
    }
}
