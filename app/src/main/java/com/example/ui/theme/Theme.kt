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
    onPrimary = Color(0xFF041724),
    primaryContainer = Color(0xFF0D2E42),
    onPrimaryContainer = Color(0xFFBAE6FD),
    secondary = SelfEcoGreen,
    onSecondary = Color(0xFF022015),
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
    primary = Color(0xFF0284C7),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE0F2FE),
    onPrimaryContainer = Color(0xFF082F49),
    secondary = Color(0xFF059669),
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
        cardBorder = Color(0xFF283A54),
        glassCard = Color(0xF0111A2A),
        auroraTop = Color(0x3822D3EE),
        auroraBottom = Color(0x286366F1),
        navBarBg = Color(0xFA0C1423),
        navBarBorder = Color(0x40FFFFFF)
    )
}

private val MyHomeShapes = Shapes(
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(26.dp)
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
            cardBorder = Color(0xFF283952),
            glassCard = Color(0xF0111B2C),
            auroraTop = Color(0x3622D3EE),
            auroraBottom = Color(0x286366F1),
            navBarBg = Color(0xFA0C1423),
            navBarBorder = Color(0x38FFFFFF)
        )
    } else {
        MyHomeExtendedColors(
            isDark = false,
            cardBorder = Color(0xFFD5E1EE),
            glassCard = Color(0xFAFFFFFF),
            auroraTop = Color(0x220284C7),
            auroraBottom = Color(0x186366F1),
            navBarBg = Color(0xFCFFFFFF),
            navBarBorder = Color(0xFFC5D5E8)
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
