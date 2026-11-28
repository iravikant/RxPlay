package com.rxplay.app.core.util

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.rxplay.app.playback.EqSettings
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private val Context.settingsDataStore by preferencesDataStore("settings")

/** DataStore-backed preferences (private to the app). */
@Singleton
class SettingsStore @Inject constructor(@ApplicationContext private val ctx: Context) {
    private val data get() = ctx.settingsDataStore.data

    // ---- Quick Settings tile prompt ----
    private val tilePromptDismissed = booleanPreferencesKey("tile_prompt_dismissed")
    val tilePromptDismissedFlow: Flow<Boolean> = data.map { it[tilePromptDismissed] ?: false }
    suspend fun dismissTilePrompt() { ctx.settingsDataStore.edit { it[tilePromptDismissed] = true } }

    // ---- appearance ----
    private val themeKey = stringPreferencesKey("theme_mode")
    val themeMode: Flow<ThemeMode> = data.map { ThemeMode.fromKey(it[themeKey]) }
    suspend fun setThemeMode(mode: ThemeMode) { ctx.settingsDataStore.edit { it[themeKey] = mode.key } }

    // ---- playback ----
    private val resumeKey = booleanPreferencesKey("resume_queue")
    val resumeQueue: Flow<Boolean> = data.map { it[resumeKey] ?: true }
    suspend fun setResumeQueue(v: Boolean) { ctx.settingsDataStore.edit { it[resumeKey] = v } }

    private val sleepMinutesKey = intPreferencesKey("sleep_default_minutes")
    private val sleepFadeKey = booleanPreferencesKey("sleep_default_fade")
    val sleepDefaults: Flow<SleepDefaults> = data.map {
        SleepDefaults((it[sleepMinutesKey] ?: 30).coerceIn(1, 720), it[sleepFadeKey] ?: true)
    }
    suspend fun setSleepMinutes(m: Int) { ctx.settingsDataStore.edit { it[sleepMinutesKey] = m.coerceIn(1, 720) } }
    suspend fun setSleepFade(v: Boolean) { ctx.settingsDataStore.edit { it[sleepFadeKey] = v } }

    // ---- saved queue (local tracks only) ----
    private val qIds = stringPreferencesKey("queue_ids")
    private val qIndex = intPreferencesKey("queue_index")
    private val qPos = longPreferencesKey("queue_position")
    suspend fun loadQueue(): QueueSnapshot = data.first().let { QueueSnapshot.of(it[qIds], it[qIndex] ?: 0, it[qPos] ?: 0L) }
    suspend fun saveQueue(s: QueueSnapshot) {
        ctx.settingsDataStore.edit { it[qIds] = s.encodeIds(); it[qIndex] = s.index; it[qPos] = s.positionMs }
    }

    // ---- equalizer ----
    private val eqEnabled = booleanPreferencesKey("eq_enabled")
    private val eqBands = stringPreferencesKey("eq_bands")
    private val eqPreset = intPreferencesKey("eq_preset")
    private val eqBass = intPreferencesKey("eq_bass")
    private val eqVirt = intPreferencesKey("eq_virtualizer")
    val eqSettings: Flow<EqSettings> = data.map {
        EqSettings(
            enabled = it[eqEnabled] ?: false,
            bandLevelsMb = EqSettings.decodeBands(it[eqBands]),
            presetIndex = it[eqPreset] ?: EqSettings.CUSTOM,
            bassStrength = it[eqBass] ?: 0,
            virtualizerStrength = it[eqVirt] ?: 0,
        )
    }
    suspend fun saveEq(s: EqSettings) {
        ctx.settingsDataStore.edit {
            it[eqEnabled] = s.enabled; it[eqBands] = s.encodeBands(); it[eqPreset] = s.presetIndex
            it[eqBass] = s.bassStrength; it[eqVirt] = s.virtualizerStrength
        }
    }
}
