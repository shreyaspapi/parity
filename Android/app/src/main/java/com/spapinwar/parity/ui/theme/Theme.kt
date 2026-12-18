package com.spapinwar.parity.ui.theme

import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/** Grouped-list surfaces and the system tints the iOS design uses, in light and dark variants. */
@Immutable
data class ParityColors(
    val isDark: Boolean,
    val screen: Color,
    val card: Color,
    val secondaryText: Color,
    val tertiaryText: Color,
    val divider: Color,
    /** Menus and popups drawn over cards. */
    val elevated: Color,
    val track: Color,
    val green: Color,
    val orange: Color,
    val red: Color,
    val blue: Color,
    val purple: Color,
    val cyan: Color,
    val indigo: Color,
    val teal: Color,
    val pink: Color,
    val mint: Color,
    val brown: Color,
    val yellow: Color,
    val gray: Color,
) {
    /** Tile palette for monograms, in the same order as the iOS app so a name keeps its color. */
    val tiles: List<Color>
        get() = listOf(orange, indigo, blue, teal, purple, pink, green, cyan, mint, brown, red, yellow)
}

val DarkParityColors = ParityColors(
    isDark = true,
    screen = Color(0xFF000000),
    card = Color(0xFF1C1C1E),
    secondaryText = Color(0xFF8D8D93),
    tertiaryText = Color(0xFF5A5A5F),
    divider = Color(0xFF38383A),
    elevated = Color(0xFF2C2C2E),
    track = Color(0x1FFFFFFF),
    green = Color(0xFF30D158),
    orange = Color(0xFFFF9F0A),
    red = Color(0xFFFF453A),
    blue = Color(0xFF0A84FF),
    purple = Color(0xFFBF5AF2),
    cyan = Color(0xFF64D2FF),
    indigo = Color(0xFF5E5CE6),
    teal = Color(0xFF40CBE0),
    pink = Color(0xFFFF375F),
    mint = Color(0xFF63E6E2),
    brown = Color(0xFFAC8E68),
    yellow = Color(0xFFFFD60A),
    gray = Color(0xFF8E8E93),
)

val LightParityColors = ParityColors(
    isDark = false,
    screen = Color(0xFFF2F2F7),
    card = Color(0xFFFFFFFF),
    secondaryText = Color(0xFF8A8A8E),
    tertiaryText = Color(0xFFC4C4C7),
    divider = Color(0xFFDCDCE0),
    elevated = Color(0xFFFFFFFF),
    track = Color(0x1A000000),
    green = Color(0xFF34C759),
    orange = Color(0xFFFF9500),
    red = Color(0xFFFF3B30),
    blue = Color(0xFF007AFF),
    purple = Color(0xFFAF52DE),
    cyan = Color(0xFF32ADE6),
    indigo = Color(0xFF5856D6),
    teal = Color(0xFF30B0C7),
    pink = Color(0xFFFF2D55),
    mint = Color(0xFF00C7BE),
    brown = Color(0xFFA2845E),
    yellow = Color(0xFFFFCC00),
    gray = Color(0xFF8E8E93),
)

/** Brand orange from the app icon's glowing bar, used for brand moments (welcome, logo, active server). */
val BrandOrange = Color(0xFFFF7A1F)
val BrandOrangeLight = Color(0xFFFFB769)
val Graphite = Color(0xFF1B1B20)

object HeroGradients {
    val blue = listOf(Color(0xFF3B63FF), Color(0xFF1A298F))
    val green = listOf(Color(0xFF21804F), Color(0xFF0D3824))
    val orange = listOf(Color(0xFFDB731A), Color(0xFF6B2B0A))
    val purple = listOf(Color(0xFF5C40D9), Color(0xFF241466))
    val graphite = listOf(Color(0xFF525461), Color(0xFF212129))
}

val LocalParityColors = staticCompositionLocalOf { DarkParityColors }

private val DarkScheme = darkColorScheme(
    primary = Color(0xFF0A84FF),
    onPrimary = Color.White,
    primaryContainer = Color(0xFF0B3A6E),
    onPrimaryContainer = Color(0xFFD6E6FF),
    secondary = Color(0xFF8D8D93),
    secondaryContainer = Color(0xFF2C2C2E),
    onSecondaryContainer = Color.White,
    tertiary = BrandOrange,
    onTertiary = Color.White,
    background = Color.Black,
    onBackground = Color.White,
    surface = Color.Black,
    onSurface = Color.White,
    onSurfaceVariant = Color(0xFF8D8D93),
    surfaceVariant = Color(0xFF2C2C2E),
    surfaceContainerLowest = Color(0xFF0A0A0B),
    surfaceContainerLow = Color(0xFF141416),
    surfaceContainer = Color(0xFF1C1C1E),
    surfaceContainerHigh = Color(0xFF2C2C2E),
    surfaceContainerHighest = Color(0xFF3A3A3C),
    outline = Color(0xFF5A5A5F),
    outlineVariant = Color(0xFF38383A),
    error = Color(0xFFFF453A),
    onError = Color.White,
    errorContainer = Color(0xFF3B1210),
    onErrorContainer = Color(0xFFFFB4AB),
)

private val LightScheme = lightColorScheme(
    primary = Color(0xFF007AFF),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD6E6FF),
    onPrimaryContainer = Color(0xFF002F66),
    secondary = Color(0xFF6C6C70),
    secondaryContainer = Color(0xFFE5E5EA),
    onSecondaryContainer = Color.Black,
    tertiary = Color(0xFFE8650A),
    onTertiary = Color.White,
    background = Color(0xFFF2F2F7),
    onBackground = Color.Black,
    surface = Color(0xFFF2F2F7),
    onSurface = Color.Black,
    onSurfaceVariant = Color(0xFF6C6C70),
    surfaceVariant = Color(0xFFE5E5EA),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFF9F9FB),
    surfaceContainer = Color.White,
    surfaceContainerHigh = Color(0xFFF2F2F7),
    surfaceContainerHighest = Color(0xFFE5E5EA),
    outline = Color(0xFFAEAEB2),
    outlineVariant = Color(0xFFDCDCE0),
    error = Color(0xFFFF3B30),
    onError = Color.White,
    errorContainer = Color(0xFFFFE5E3),
    onErrorContainer = Color(0xFF8C1D18),
)

@Composable
fun ParityTheme(dark: Boolean, content: @Composable () -> Unit) {
    val scheme = if (dark) DarkScheme else LightScheme
    CompositionLocalProvider(LocalParityColors provides if (dark) DarkParityColors else LightParityColors) {
        MaterialTheme(colorScheme = scheme) {
            CompositionLocalProvider(LocalContentColor provides scheme.onBackground, content = content)
        }
    }
}

object Parity {
    val colors: ParityColors
        @Composable get() = LocalParityColors.current
}
