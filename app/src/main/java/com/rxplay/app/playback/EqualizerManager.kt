package com.rxplay.app.playback

import android.media.audiofx.BassBoost
import android.media.audiofx.Equalizer
import android.media.audiofx.Virtualizer
import android.util.Log
import com.rxplay.app.core.util.SettingsStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Owns the platform audio effects for the ONE player's audio session. The playback service attaches/detaches it;
 * the Settings UI (same process) reads [capabilities]/[settings] and calls the setters.
 * Effects can be unsupported or fail to attach on some devices/outputs — every platform call is guarded and the UI
 * shows "unavailable" instead of crashing.
 */
@Singleton
class EqualizerManager @Inject constructor(private val store: SettingsStore) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val lock = Any()

    private var eq: Equalizer? = null
    private var bass: BassBoost? = null
    private var virtualizer: Virtualizer? = null
    private var loaded = false
    private var saveJob: Job? = null

    private val _capabilities = MutableStateFlow<EqCapabilities?>(null)
    private val _settings = MutableStateFlow(EqSettings())
    /** Null until effects are attached to a live audio session (e.g. before anything has ever played). */
    val capabilities: StateFlow<EqCapabilities?> = _capabilities.asStateFlow()
    val settings: StateFlow<EqSettings> = _settings.asStateFlow()

    init {
        scope.launch {
            _settings.value = store.eqSettings.first()
            synchronized(lock) { loaded = true; applyAll() }
        }
    }

    fun attach(audioSessionId: Int): Unit = synchronized(lock) {
        releaseEffects()
        if (audioSessionId <= 0) return
        try {
            val e = Equalizer(0, audioSessionId)
            eq = e
            val range = e.bandLevelRange
            _capabilities.value = EqCapabilities(
                bandCount = e.numberOfBands.toInt(),
                minLevelMb = range[0].toInt(), maxLevelMb = range[1].toInt(),
                centerFreqsHz = List(e.numberOfBands.toInt()) { e.getCenterFreq(it.toShort()) / 1000 },
                presets = List(e.numberOfPresets.toInt()) { e.getPresetName(it.toShort()) },
                bassBoostSupported = false, virtualizerSupported = false,
            )
        } catch (t: Throwable) {
            Log.w(TAG, "Equalizer unavailable for session $audioSessionId", t); eq = null; _capabilities.value = null; return
        }
        bass = runCatching { BassBoost(0, audioSessionId).takeIf { it.strengthSupported } }.getOrNull()
        virtualizer = runCatching { Virtualizer(0, audioSessionId).takeIf { it.strengthSupported } }.getOrNull()
        _capabilities.value = _capabilities.value?.copy(bassBoostSupported = bass != null, virtualizerSupported = virtualizer != null)
        if (loaded) applyAll()
    }

    fun release() = synchronized(lock) { releaseEffects() }

    private fun releaseEffects() {
        runCatching { eq?.release() }; runCatching { bass?.release() }; runCatching { virtualizer?.release() }
        eq = null; bass = null; virtualizer = null; _capabilities.value = null
    }

    // ---- user actions ----
    fun setEnabled(on: Boolean) = update { it.copy(enabled = on) }

    fun setBand(index: Int, levelMb: Int) = update { s ->
        val caps = _capabilities.value ?: return@update s
        if (index !in 0 until caps.bandCount) return@update s
        val levels = EqMath.normalizeLevels(s.bandLevelsMb, caps.bandCount, caps.minLevelMb, caps.maxLevelMb).toMutableList()
        levels[index] = levelMb.coerceIn(caps.minLevelMb, caps.maxLevelMb)
        s.copy(bandLevelsMb = levels, presetIndex = EqSettings.CUSTOM, enabled = true)
    }

    fun applyPreset(index: Int): Unit = synchronized(lock) {
        val e = eq ?: return
        val caps = _capabilities.value ?: return
        if (index !in caps.presets.indices) return
        runCatching {
            e.usePreset(index.toShort())
            val levels = List(caps.bandCount) { e.getBandLevel(it.toShort()).toInt() }
            commit(_settings.value.copy(bandLevelsMb = levels, presetIndex = index, enabled = true))
        }.onFailure { Log.w(TAG, "usePreset failed", it) }
    }

    fun resetFlat() = update { s ->
        val caps = _capabilities.value
        s.copy(bandLevelsMb = List(caps?.bandCount ?: 0) { 0 }, presetIndex = EqSettings.CUSTOM, bassStrength = 0, virtualizerStrength = 0)
    }

    fun setBass(v: Int) = update { it.copy(bassStrength = EqMath.clampStrength(v), enabled = true) }
    fun setVirtualizer(v: Int) = update { it.copy(virtualizerStrength = EqMath.clampStrength(v), enabled = true) }

    private fun update(f: (EqSettings) -> EqSettings) = synchronized(lock) { commit(f(_settings.value)) }

    private fun commit(s: EqSettings) {
        _settings.value = s
        applyAll()
        saveJob?.cancel()
        saveJob = scope.launch { delay(400); store.saveEq(_settings.value) } // debounce slider drags
    }

    private fun applyAll() {
        val e = eq ?: return
        val caps = _capabilities.value ?: return
        val s = _settings.value
        val levels = EqMath.normalizeLevels(s.bandLevelsMb, caps.bandCount, caps.minLevelMb, caps.maxLevelMb)
        runCatching {
            levels.forEachIndexed { i, l -> e.setBandLevel(i.toShort(), l.toShort()) }
            e.enabled = s.enabled
        }.onFailure { Log.w(TAG, "Equalizer apply failed", it) }
        runCatching { bass?.let { it.setStrength(s.bassStrength.toShort()); it.enabled = s.enabled && s.bassStrength > 0 } }
        runCatching { virtualizer?.let { it.setStrength(s.virtualizerStrength.toShort()); it.enabled = s.enabled && s.virtualizerStrength > 0 } }
        if (levels != s.bandLevelsMb) _settings.value = s.copy(bandLevelsMb = levels)
    }

    private companion object { const val TAG = "EqualizerManager" }
}
