package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val DevShieldLightColorScheme = lightColorScheme(
    primary = OneUiBlueLight,
    onPrimary = Color.White,
    primaryContainer = OneUiBlueContainerLight,
    onPrimaryContainer = Color(0xFF0A2E6E),
    secondary = ShieldSafeLight,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFDCFCE7),
    onSecondaryContainer = Color(0xFF14532D),
    tertiary = ShieldWarnLight,
    onTertiary = Color.White,
    error = ShieldBlockLight,
    onError = Color.White,
    errorContainer = Color(0xFFFEE2E2),
    onErrorContainer = Color(0xFF7F1D1D),
    background = BrowserBgLight,
    onBackground = BrowserTextLight,
    surface = BrowserSurfaceLight,
    onSurface = BrowserTextLight,
    surfaceVariant = BrowserSurfaceHighLight,
    onSurfaceVariant = BrowserSubtextLight,
    outline = BrowserOutlineLight,
    outlineVariant = Color(0xFFE5EAF3),
)

private val DevShieldDarkColorScheme = darkColorScheme(
    primary = OneUiBlueDark,
    onPrimary = Color(0xFF082047),
    primaryContainer = OneUiBlueContainerDark,
    onPrimaryContainer = Color(0xFFD6E4FF),
    secondary = ShieldSafeDark,
    onSecondary = Color(0xFF052E16),
    secondaryContainer = Color(0xFF134E2E),
    onSecondaryContainer = Color(0xFFBBF7D0),
    tertiary = ShieldWarnDark,
    onTertiary = Color(0xFF451A03),
    error = ShieldBlockDark,
    onError = Color(0xFF450A0A),
    errorContainer = Color(0xFF5C1818),
    onErrorContainer = Color(0xFFFECACA),
    background = BrowserBgDark,
    onBackground = BrowserTextDark,
    surface = BrowserSurfaceDark,
    onSurface = BrowserTextDark,
    surfaceVariant = BrowserSurfaceHighDark,
    onSurfaceVariant = BrowserSubtextDark,
    outline = BrowserOutlineDark,
    outlineVariant = Color(0xFF232C3E),
)

private val DevShieldShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun DevShieldTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) DevShieldDarkColorScheme else DevShieldLightColorScheme
    val devToolsColors = if (darkTheme) DarkDevToolsColors else LightDevToolsColors

    CompositionLocalProvider(LocalDevToolsColors provides devToolsColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            shapes = DevShieldShapes,
            content = content,
        )
    }
}
