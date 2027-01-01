package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.data.model.ThemeMode

private val MyHomeDarkColorScheme = darkColorScheme(
    primary = EmeraldGlow,
    onPrimary = Color(0xFF021A0E),
    primaryContainer = Color(0xFF0A3D24),
    onPrimaryContainer = Color(0xFF8CFFBE),
    secondary = GridBlue,
    onSecondary = Color(0xFF021424),
    tertiary = SolarGold,
    background = DarkCanvas,
    onBackground = DarkTextPrimary,
    surface = DarkSurface,
    onSurface = DarkTextPrimary,
    surfaceVariant = DarkSurfaceElevated,
    onSurfaceVariant = DarkTextSecondary,
    outline = DarkCardBorder,
    error = CriticalRed,
    onError = Color.White
)

private val MyHomeLightColorScheme = lightColorScheme(
    primary = Color(0xFF009B4D),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFC8F5DB),
    onPrimaryContainer = Color(0xFF043219),
    secondary = Color(0xFF0284C7),
    onSecondary = Color.White,
    tertiary = Color(0xFFD97706),
    background = LightCanvas,
    onBackground = LightTextPrimary,
    surface = LightSurface,
    onSurface = LightTextPrimary,
    surfaceVariant = LightSurfaceElevated,
    onSurfaceVariant = LightTextSecondary,
    outline = LightCardBorder,
    error = Color(0xFFDC2626),
    onError = Color.White
)

@Immutable
data class MyHomeExtendedColors(
    val isDark: Boolean,
    val cardBorder: Color,
    val glassCard: Color,
    val auroraTop: Color,
    val auroraBottom: Color,
    val navBarBg: Color,
    val navBarBorder: Color
)

val LocalMyHomeColors = staticCompositionLocalOf {
    MyHomeExtendedColors(
        isDark = true,
        cardBorder = DarkCardBorder,
        glassCard = Color(0xCC0D1B17),
        auroraTop = Color(0x6600C853),
        auroraBottom = Color(0x4400B85A),
        navBarBg = Color(0xF0050E0B),
        navBarBorder = Color(0x4400E676)
    )
}

private val MyHomeShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp)
)

@Composable
fun MyHomeTheme(
    themeMode: ThemeMode = ThemeMode.DARK,
    content: @Composable () -> Unit
) {
    val useDark = when (themeMode) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }

    val colorScheme = if (useDark) MyHomeDarkColorScheme else MyHomeLightColorScheme
    val extendedColors = if (useDark) {
        MyHomeExtendedColors(
            isDark = true,
            cardBorder = Color(0xFF1F3D33),
            glassCard = Color(0xD90D1916),
            auroraTop = Color(0x4800C853),
            auroraBottom = Color(0x3800E676),
            navBarBg = Color(0xF206110D),
            navBarBorder = Color(0x3800E676)
        )
    } else {
        MyHomeExtendedColors(
            isDark = false,
            cardBorder = Color(0xFFCADFD3),
            glassCard = Color(0xF5FFFFFF),
            auroraTop = Color(0x2800B85A),
            auroraBottom = Color(0x1C00A852),
            navBarBg = Color(0xFAFFFFFF),
            navBarBorder = Color(0x33009B4D)
        )
    }

    CompositionLocalProvider(LocalMyHomeColors provides extendedColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = MyHomeTypography,
            shapes = MyHomeShapes,
            content = content
        )
    }
}
