package com.rxplay.app.feature.settings

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.rxplay.app.core.designsystem.RxMotion
import com.rxplay.app.core.designsystem.RxTonalIconButton
import com.rxplay.app.core.designsystem.rxAnimatedGradient
import com.rxplay.app.core.designsystem.rxGlow
import com.rxplay.app.core.designsystem.rxPopIn
import com.rxplay.app.core.designsystem.rxStaggerIn
import com.rxplay.app.core.util.ThemeMode

/** Hands out entrance-order numbers so settings cards cascade in one after another. */
class SectionCounter { private var n = 0; fun next(): Int = n++ }
val LocalSectionCounter = compositionLocalOf { SectionCounter() }

@Composable
fun rememberSectionIndex(): Int {
    val counter = LocalSectionCounter.current
    return remember { counter.next() }
}

/** Page frame shared by every settings sub-page: large title, optional back button, scrolling body that cascades in. */
@Composable
fun SettingsPage(title: String, padding: PaddingValues, onBack: (() -> Unit)? = null, content: @Composable ColumnScope.() -> Unit) {
    val counter = remember { SectionCounter() }
    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        Row(
            Modifier.rxStaggerIn(0).fillMaxWidth().padding(start = if (onBack == null) 20.dp else 12.dp, end = 20.dp, top = 20.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (onBack != null) {
                RxTonalIconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back") }
                Spacer(Modifier.width(12.dp))
            }
            Text(title, style = MaterialTheme.typography.headlineLarge, color = MaterialTheme.colorScheme.onBackground)
        }
        CompositionLocalProvider(LocalSectionCounter provides counter) {
            Column(
                Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(22.dp),
            ) {
                content()
                Spacer(Modifier.height(padding.calculateBottomPadding() + 8.dp))
            }
        }
    }
}

@Composable
fun SectionCard(title: String, content: @Composable ColumnScope.() -> Unit) {
    val index = rememberSectionIndex()
    Column(Modifier.rxStaggerIn(index + 1)) {
        Row(Modifier.padding(start = 8.dp, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(width = 4.dp, height = 14.dp).clip(CircleShape).background(MaterialTheme.colorScheme.secondary))
            Text(title, Modifier.padding(start = 8.dp), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, fontWeight = FontWeight.SemiBold)
        }
        Surface(shape = RoundedCornerShape(28.dp), color = MaterialTheme.colorScheme.surface, shadowElevation = 1.dp) {
            Column(Modifier.padding(vertical = 4.dp), content = content)
        }
    }
}

/** Round icon holder. With [accent] it warms up (amber tint) — used to show a switched-on setting. */
@Composable
fun IconBadge(
    icon: ImageVector, tint: Color = MaterialTheme.colorScheme.onSurface, bg: Color = MaterialTheme.colorScheme.surfaceContainerHigh,
    accent: Boolean = false,
) {
    val bgColor by animateColorAsState(if (accent) MaterialTheme.colorScheme.secondaryContainer else bg, tween(220), label = "badge-bg")
    val tintColor by animateColorAsState(if (accent) MaterialTheme.colorScheme.onSecondaryContainer else tint, tween(220), label = "badge-tint")
    Box(Modifier.size(40.dp).clip(CircleShape).background(bgColor), contentAlignment = Alignment.Center) {
        Icon(icon, null, Modifier.size(22.dp), tint = tintColor)
    }
}

@Composable
fun SettingRow(
    icon: ImageVector, title: String, subtitle: String? = null,
    onClick: (() -> Unit)? = null, showChevron: Boolean = onClick != null,
    iconAccent: Boolean = false,
    trailing: (@Composable () -> Unit)? = null,
) {
    Row(
        Modifier.fillMaxWidth().then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconBadge(icon, accent = iconAccent)
        Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            if (subtitle != null) {
                // Status text (counts, permissions) cross-fades instead of jumping.
                AnimatedContent(subtitle, transitionSpec = { fadeIn(tween(RxMotion.Medium)) togetherWith fadeOut(tween(RxMotion.Short)) }, label = "subtitle") {
                    Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        trailing?.invoke()
        if (showChevron) Icon(Icons.Rounded.ChevronRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
fun SwitchRow(icon: ImageVector, title: String, subtitle: String?, checked: Boolean, onChange: (Boolean) -> Unit) {
    val haptic = LocalHapticFeedback.current
    SettingRow(
        icon, title, subtitle, onClick = { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); onChange(!checked) },
        showChevron = false, iconAccent = checked,
    ) {
        Switch(checked = checked, onCheckedChange = null) // the whole row toggles; one clear target for TalkBack
    }
}

@Composable
fun RowDivider() = HorizontalDivider(Modifier.padding(start = 70.dp, end = 16.dp), color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f))

enum class PillTone { Good, Warn, Bad, Neutral }

/** Small rounded status label with a coloured dot; the colour animates when the state changes. */
@Composable
fun StatusPill(text: String, tone: PillTone) {
    val target = when (tone) {
        PillTone.Good -> Color(0xFF5E9B72)
        PillTone.Warn -> MaterialTheme.colorScheme.secondary
        PillTone.Bad -> MaterialTheme.colorScheme.tertiary
        PillTone.Neutral -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    val color by animateColorAsState(target, tween(250), label = "pill")
    Row(
        Modifier.clip(CircleShape).background(color.copy(alpha = 0.16f)).padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(7.dp).clip(CircleShape).background(color))
        Text(text, Modifier.padding(start = 6.dp), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurface)
    }
}

@Composable
fun StatusPill(text: String, good: Boolean) = StatusPill(text, if (good) PillTone.Good else PillTone.Warn)

// ───────────────────────── Hero ─────────────────────────

data class HeroStat(val label: String, val value: String, val good: Boolean)

/** Brand header for Settings: living gradient, soft glow (never a hard shape over text) and live status chips. */
@Composable
fun SettingsHero(title: String, subtitle: String, stats: List<HeroStat>, modifier: Modifier = Modifier) {
    Box(
        modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp)).rxAnimatedGradient()
            .rxGlow(alpha = 0.16f, anchorX = 1f, anchorY = 0f, radius = 220.dp),
    ) {
        Column(Modifier.padding(start = 24.dp, top = 24.dp, end = 24.dp, bottom = 22.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(52.dp).clip(RoundedCornerShape(16.dp)).background(Color.White.copy(alpha = 0.18f)), contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.GraphicEq, null, Modifier.size(28.dp), tint = Color.White)
                }
                Column(Modifier.padding(start = 16.dp)) {
                    Text(title, style = MaterialTheme.typography.titleLarge, color = Color.White)
                    Text(subtitle, style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.8f))
                }
            }
            Spacer(Modifier.height(20.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                stats.forEachIndexed { i, s -> HeroStatChip(s, Modifier.weight(1f).rxPopIn(i)) }
            }
        }
    }
}

@Composable
private fun HeroStatChip(s: HeroStat, modifier: Modifier) {
    val dot by animateColorAsState(if (s.good) Color(0xFF9BE3B1) else Color(0xFFFFC98B), tween(250), label = "hero-dot")
    Column(modifier.clip(RoundedCornerShape(16.dp)).background(Color.White.copy(alpha = 0.14f)).padding(horizontal = 12.dp, vertical = 10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(7.dp).clip(CircleShape).background(dot))
            Text(s.label, Modifier.padding(start = 6.dp), style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.75f))
        }
        AnimatedContent(
            s.value, label = "hero-stat",
            transitionSpec = { (slideInVertically(tween(RxMotion.Medium)) { it / 2 } + fadeIn(tween(RxMotion.Medium))) togetherWith (slideOutVertically(tween(RxMotion.Short)) { -it / 2 } + fadeOut(tween(RxMotion.Short))) },
        ) { Text(it, style = MaterialTheme.typography.titleSmall, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis) }
    }
}

// ───────────────────────── Theme picker ─────────────────────────

/** Three preview tiles (System / Light / Dark) that show what each mode looks like. */
@Composable
fun ThemeSelector(selected: ThemeMode, onSelect: (ThemeMode) -> Unit, modifier: Modifier = Modifier) {
    val haptic = LocalHapticFeedback.current
    Row(modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        ThemeMode.entries.forEach { mode ->
            ThemeTile(mode, mode == selected, { if (mode != selected) { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); onSelect(mode) } }, Modifier.weight(1f))
        }
    }
}

@Composable
private fun ThemeTile(mode: ThemeMode, selected: Boolean, onClick: () -> Unit, modifier: Modifier) {
    val ring by animateColorAsState(if (selected) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.outlineVariant, tween(220), label = "tile-ring")
    val scale by animateFloatAsState(if (selected) 1f else 0.95f, spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMediumLow), label = "tile-scale")
    val labelColor by animateColorAsState(if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant, tween(220), label = "tile-label")
    val shape = RoundedCornerShape(20.dp)
    Column(modifier.graphicsLayer { scaleX = scale; scaleY = scale }, horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier.fillMaxWidth().aspectRatio(0.82f).clip(shape).border(if (selected) 2.5.dp else 1.dp, ring, shape)
                .selectable(selected = selected, role = Role.RadioButton, onClick = onClick),
        ) {
            when (mode) {
                ThemeMode.Light -> MiniUi(LightBg, LightInk, Color.White, Modifier.fillMaxSize())
                ThemeMode.Dark -> MiniUi(DarkBg, DarkInk, DarkCard, Modifier.fillMaxSize())
                ThemeMode.System -> Row(Modifier.fillMaxSize()) {
                    MiniUi(LightBg, LightInk, Color.White, Modifier.weight(1f).fillMaxHeight())
                    MiniUi(DarkBg, DarkInk, DarkCard, Modifier.weight(1f).fillMaxHeight())
                }
            }
            androidx.compose.animation.AnimatedVisibility(
                selected, Modifier.align(Alignment.TopEnd).padding(8.dp),
                enter = scaleIn(spring(Spring.DampingRatioMediumBouncy)) + fadeIn(), exit = scaleOut() + fadeOut(),
            ) {
                Box(Modifier.size(22.dp).clip(CircleShape).background(MaterialTheme.colorScheme.secondary), contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.Check, null, Modifier.size(14.dp), tint = MaterialTheme.colorScheme.onSecondary)
                }
            }
        }
        Text(mode.label, Modifier.padding(top = 8.dp), style = MaterialTheme.typography.labelLarge, color = labelColor)
    }
}

private val LightBg = Color(0xFFFAF8F4)
private val LightInk = Color(0xFF343638)
private val DarkBg = Color(0xFF1C1D1F)
private val DarkInk = Color(0xFFFAF8F4)
private val DarkCard = Color(0xFF2C2D30)
private val PreviewAccent = Color(0xFFD99A58)

/** Tiny stand-in for the app UI: title bar, a card, a row with a play button. */
@Composable
private fun MiniUi(bg: Color, ink: Color, card: Color, modifier: Modifier) {
    Column(modifier.background(bg).padding(10.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
        Box(Modifier.fillMaxWidth(0.55f).height(6.dp).clip(CircleShape).background(ink.copy(alpha = 0.85f)))
        Box(Modifier.fillMaxWidth().height(24.dp).clip(RoundedCornerShape(8.dp)).background(card))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f).height(16.dp).clip(RoundedCornerShape(6.dp)).background(card))
            Box(Modifier.size(16.dp).clip(CircleShape).background(PreviewAccent))
        }
    }
}
