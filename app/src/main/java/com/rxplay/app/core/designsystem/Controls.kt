package com.rxplay.app.core.designsystem

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp

/**
 * Segmented control with a sliding, springy indicator (replaces rows of chips for single-choice options).
 * [selectedIndex] may be -1 (value not among the options): the indicator is then hidden.
 */
@Composable
fun RxSegmented(options: List<String>, selectedIndex: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    val shape = RoundedCornerShape(50)
    val haptic = LocalHapticFeedback.current
    BoxWithConstraints(modifier.fillMaxWidth().alpha(if (enabled) 1f else 0.5f).clip(shape).background(MaterialTheme.colorScheme.surfaceContainerHigh).padding(4.dp)) {
        val segment = maxWidth / options.size
        val offset by animateDpAsState(segment * selectedIndex.coerceAtLeast(0), spring(Spring.DampingRatioLowBouncy, Spring.StiffnessMediumLow), label = "segmented-offset")
        if (selectedIndex >= 0) Box(Modifier.offset(x = offset).width(segment).height(40.dp).clip(shape).background(MaterialTheme.colorScheme.primary))
        Row {
            options.forEachIndexed { i, label ->
                val selected = i == selectedIndex
                val fg by animateColorAsState(
                    if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant, tween(180), label = "segmented-fg",
                )
                Box(
                    Modifier.weight(1f).height(40.dp).selectable(
                        selected = selected, enabled = enabled, role = Role.Tab,
                        interactionSource = remember { MutableInteractionSource() }, indication = null,
                        onClick = { if (!selected) { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); onSelect(i) } },
                    ),
                    contentAlignment = Alignment.Center,
                ) { Text(label, style = MaterialTheme.typography.labelLarge, color = fg, maxLines = 1) }
            }
        }
    }
}
