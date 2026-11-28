package com.rxplay.app.core.designsystem

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

val WarmWhite = Color(0xFFFAF8F4)
val PureWhite = Color(0xFFFFFFFF)
val LightGrey = Color(0xFFE8E7E5)
val MediumGrey = Color(0xFF929395)
val Charcoal = Color(0xFF343638)
val WarmBeige = Color(0xFFE9D1B6)
val WarmAmber = Color(0xFFD99A58)
val Terracotta = Color(0xFFCB806B)
private val InkDark = Color(0xFF1C1D1F)
private val SurfaceDark = Color(0xFF28292C)

private val LightScheme = lightColorScheme(
    primary = Charcoal, onPrimary = WarmWhite,
    primaryContainer = WarmBeige, onPrimaryContainer = Charcoal,
    secondary = WarmAmber, onSecondary = Charcoal,
    tertiary = Terracotta, onTertiary = PureWhite,
    background = WarmWhite, onBackground = Charcoal,
    surface = PureWhite, onSurface = Charcoal,
    surfaceVariant = LightGrey, onSurfaceVariant = MediumGrey,
    outline = MediumGrey,
)

private val DarkScheme = darkColorScheme(
    primary = WarmBeige, onPrimary = Charcoal,
    primaryContainer = Color(0xFF4A4338), onPrimaryContainer = WarmBeige,
    secondary = WarmAmber, onSecondary = InkDark,
    tertiary = Terracotta, onTertiary = InkDark,
    background = InkDark, onBackground = WarmWhite,
    surface = SurfaceDark, onSurface = WarmWhite,
    surfaceVariant = Color(0xFF38393C), onSurfaceVariant = Color(0xFFB4B5B7),
    outline = MediumGrey,
)

/** The app's effective dark mode (respects the in-app theme override, unlike isSystemInDarkTheme()). */
val LocalRxDark = staticCompositionLocalOf { false }

@Composable
fun RxPlayTheme(darkTheme: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalRxDark provides darkTheme) {
        MaterialTheme(colorScheme = if (darkTheme) DarkScheme else LightScheme, content = content)
    }
}

object RxGradients {
    /** Warm White → Soft Grey → Warm Beige (light) / Ink → Charcoal (dark). */
    fun backdrop(dark: Boolean): Brush = if (dark)
        Brush.verticalGradient(listOf(InkDark, Color(0xFF232426), Color(0xFF2B2824)))
    else
        Brush.verticalGradient(listOf(WarmWhite, Color(0xFFF1EFEC), Color(0xFFF3E6D5)))

    /** Charcoal Grey → Warm Amber, used for the full-screen player. */
    fun player(dark: Boolean): Brush = Brush.verticalGradient(
        if (dark) listOf(Color(0xFF1C1D1F), Color(0xFF3A3129), Color(0xFF5A4126))
        else listOf(WarmWhite, WarmBeige, Color(0xFFE2B98A))
    )

    val accent: Brush = Brush.linearGradient(listOf(Charcoal, WarmAmber))
}
