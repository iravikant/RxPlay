package com.rxplay.app.core.util

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private val Context.settingsDataStore by preferencesDataStore("settings")

/** DataStore-backed preferences. The Settings screen (next phase) will extend this. */
@Singleton
class SettingsStore @Inject constructor(@ApplicationContext private val ctx: Context) {
    private val tilePromptDismissed = booleanPreferencesKey("tile_prompt_dismissed")
    val tilePromptDismissedFlow: Flow<Boolean> = ctx.settingsDataStore.data.map { it[tilePromptDismissed] ?: false }
    suspend fun dismissTilePrompt() { ctx.settingsDataStore.edit { it[tilePromptDismissed] = true } }
}
