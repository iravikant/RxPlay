package com.rxplay.app.feature.settings

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rxplay.app.playback.EqMath
import com.rxplay.app.playback.EqSettings
import kotlin.math.roundToInt

@Composable
fun EqualizerScreen(padding: PaddingValues, onBack: () -> Unit, vm: EqualizerViewModel = hiltViewModel()) {
    val caps by vm.capabilities.collectAsStateWithLifecycle()
    val s by vm.settings.collectAsStateWithLifecycle()
    val c = caps

    SettingsPage("Equalizer", padding, onBack) {
        if (c == null) {
            SectionCard("Unavailable") {
                SettingRow(
                    Icons.Rounded.GraphicEq, "Equalizer isn't ready",
                    "It attaches to RxPlay's audio output. Play any song once, then come back. Some devices and outputs (certain Bluetooth or USB audio) don't support audio effects.",
                )
            }
            return@SettingsPage
        }

        SectionCard("Equalizer") {
            SwitchRow(Icons.Rounded.Equalizer, "Enable equalizer", if (s.enabled) "Applied to all RxPlay playback." else "Off — audio is untouched.", s.enabled, vm::setEnabled)
        }

        SectionCard("Presets") {
            Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = s.presetIndex == EqSettings.CUSTOM, onClick = {}, enabled = false,
                        label = { Text(if (EqMath.isFlat(s.bandLevelsMb) && s.presetIndex == EqSettings.CUSTOM) "Flat" else "Custom") },
                    )
                    c.presets.forEachIndexed { i, name ->
                        FilterChip(selected = s.presetIndex == i, onClick = { vm.preset(i) }, label = { Text(name) })
                    }
                }
                TextButton(onClick = vm::reset) { Icon(Icons.Rounded.RestartAlt, null, Modifier.size(18.dp)); Text("  Reset to flat") }
            }
        }

        SectionCard("Bands") {
            val levels = EqMath.normalizeLevels(s.bandLevelsMb, c.bandCount, c.minLevelMb, c.maxLevelMb)
            Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                c.centerFreqsHz.forEachIndexed { i, hz ->
                    val level = levels.getOrElse(i) { 0 }
                    val label = EqMath.formatFrequency(hz)
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(label, Modifier.width(64.dp), style = MaterialTheme.typography.labelLarge)
                        Slider(
                            value = level.toFloat(),
                            onValueChange = { vm.setBand(i, it.roundToInt()) },
                            valueRange = c.minLevelMb.toFloat()..c.maxLevelMb.toFloat(),
                            enabled = s.enabled,
                            modifier = Modifier.weight(1f).semantics { contentDescription = "$label band, ${EqMath.formatGain(level)}" },
                        )
                        Text(EqMath.formatGain(level), Modifier.width(64.dp), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }

        if (c.bassBoostSupported || c.virtualizerSupported) {
            SectionCard("Effects") {
                Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                    if (c.bassBoostSupported) StrengthRow("Bass boost", s.bassStrength, s.enabled, vm::setBass)
                    if (c.virtualizerSupported) StrengthRow("Surround", s.virtualizerStrength, s.enabled, vm::setVirtualizer)
                }
            }
        }
    }
}

@Composable
private fun StrengthRow(label: String, value: Int, enabled: Boolean, onChange: (Int) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.width(88.dp), style = MaterialTheme.typography.labelLarge)
        Slider(
            value = value.toFloat(), onValueChange = { onChange(it.roundToInt()) }, valueRange = 0f..EqSettings.STRENGTH_MAX.toFloat(), enabled = enabled,
            modifier = Modifier.weight(1f).semantics { contentDescription = "$label ${value / 10} percent" },
        )
        Text("${value / 10}%", Modifier.width(48.dp), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
