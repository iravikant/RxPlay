package com.rxplay.app.core.designsystem

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// ---- Brand palette (Grey · White · Warm) ----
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

/**
 * Every surface role is defined explicitly. Leaving the M3 "surfaceContainer*" roles unset makes Material fall back
 * to its purple-tinted defaults, which is what made list/search/chip surfaces look off-brand.
 */
private val LightScheme = lightColorScheme(
    primary = Charcoal, onPrimary = WarmWhite,
    primaryContainer = Color(0xFFF1E3D0), onPrimaryContainer = Charcoal,
    secondary = WarmAmber, onSecondary = Charcoal,
    secondaryContainer = Color(0xFFF7E6D0), onSecondaryContainer = Charcoal,
    tertiary = Terracotta, onTertiary = PureWhite,
    tertiaryContainer = Color(0xFFF5DED7), onTertiaryContainer = Charcoal,
    background = WarmWhite, onBackground = Charcoal,
    surface = PureWhite, onSurface = Charcoal,
    surfaceVariant = LightGrey, onSurfaceVariant = Color(0xFF6E7073),
    surfaceTint = Color.Transparent,
    surfaceContainerLowest = PureWhite,
    surfaceContainerLow = Color(0xFFFBF9F6),
    surfaceContainer = Color(0xFFF5F2EC),
    surfaceContainerHigh = Color(0xFFEFEBE4),
    surfaceContainerHighest = Color(0xFFE8E3DB),
    outline = MediumGrey, outlineVariant = Color(0xFFE4DFD7),
)

private val DarkScheme = darkColorScheme(
    primary = WarmBeige, onPrimary = Charcoal,
    primaryContainer = Color(0xFF4A4338), onPrimaryContainer = WarmBeige,
    secondary = WarmAmber, onSecondary = InkDark,
    secondaryContainer = Color(0xFF4D3B26), onSecondaryContainer = Color(0xFFF7E6D0),
    tertiary = Terracotta, onTertiary = InkDark,
    tertiaryContainer = Color(0xFF55352D), onTertiaryContainer = Color(0xFFF5DED7),
    background = InkDark, onBackground = WarmWhite,
    surface = SurfaceDark, onSurface = WarmWhite,
    surfaceVariant = Color(0xFF38393C), onSurfaceVariant = Color(0xFFB4B5B7),
    surfaceTint = Color.Transparent,
    surfaceContainerLowest = Color(0xFF17181A),
    surfaceContainerLow = Color(0xFF222326),
    surfaceContainer = Color(0xFF2C2D30),
    surfaceContainerHigh = Color(0xFF353639),
    surfaceContainerHighest = Color(0xFF3E3F43),
    outline = MediumGrey, outlineVariant = Color(0xFF45464A),
)

private val Base = Typography()

/** Tighter, heavier headings and calmer body text: clear hierarchy without a custom font download. */
val RxTypography = Typography(
    displaySmall = Base.displaySmall.copy(fontWeight = FontWeight.Bold, letterSpacing = (-0.5).sp),
    headlineLarge = Base.headlineLarge.copy(fontSize = 30.sp, lineHeight = 36.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.5).sp),
    headlineMedium = Base.headlineMedium.copy(fontSize = 26.sp, lineHeight = 32.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.3).sp),
    headlineSmall = Base.headlineSmall.copy(fontSize = 22.sp, lineHeight = 28.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.2).sp),
    titleLarge = Base.titleLarge.copy(fontSize = 20.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.1).sp),
    titleMedium = Base.titleMedium.copy(fontWeight = FontWeight.SemiBold),
    titleSmall = Base.titleSmall.copy(fontWeight = FontWeight.SemiBold),
    bodyLarge = Base.bodyLarge.copy(fontSize = 16.sp, lineHeight = 22.sp),
    bodyMedium = Base.bodyMedium.copy(fontSize = 14.sp, lineHeight = 20.sp),
    labelLarge = Base.labelLarge.copy(fontWeight = FontWeight.SemiBold),
    labelMedium = Base.labelMedium.copy(fontWeight = FontWeight.Medium),
    labelSmall = Base.labelSmall.copy(fontWeight = FontWeight.Medium, letterSpacing = 0.4.sp),
)

val RxShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp), small = RoundedCornerShape(12.dp), medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp), extraLarge = RoundedCornerShape(32.dp),
)

/** The app's effective dark mode (respects the in-app theme override, unlike isSystemInDarkTheme()). */
val LocalRxDark = staticCompositionLocalOf { false }

@Composable
fun RxPlayTheme(darkTheme: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    // Colours animate to the new scheme, so switching theme fades instead of flashing.
    val scheme = (if (darkTheme) DarkScheme else LightScheme).animated()
    CompositionLocalProvider(LocalRxDark provides darkTheme) {
        MaterialTheme(colorScheme = scheme, typography = RxTypography, shapes = RxShapes, content = content)
    }
}

@Composable
private fun ColorScheme.animated(): ColorScheme {
    val spec = tween<Color>(durationMillis = 380)
    @Composable fun a(c: Color): Color = animateColorAsState(c, spec, label = "scheme").value
    return copy(
        primary = a(primary), onPrimary = a(onPrimary), primaryContainer = a(primaryContainer), onPrimaryContainer = a(onPrimaryContainer),
        secondary = a(secondary), onSecondary = a(onSecondary), secondaryContainer = a(secondaryContainer), onSecondaryContainer = a(onSecondaryContainer),
        tertiary = a(tertiary), onTertiary = a(onTertiary), tertiaryContainer = a(tertiaryContainer), onTertiaryContainer = a(onTertiaryContainer),
        background = a(background), onBackground = a(onBackground), surface = a(surface), onSurface = a(onSurface),
        surfaceVariant = a(surfaceVariant), onSurfaceVariant = a(onSurfaceVariant),
        surfaceContainerLowest = a(surfaceContainerLowest), surfaceContainerLow = a(surfaceContainerLow), surfaceContainer = a(surfaceContainer),
        surfaceContainerHigh = a(surfaceContainerHigh), surfaceContainerHighest = a(surfaceContainerHighest),
        outline = a(outline), outlineVariant = a(outlineVariant),
    )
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
