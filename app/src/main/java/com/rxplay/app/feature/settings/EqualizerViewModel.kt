package com.rxplay.app.feature.settings

import androidx.lifecycle.ViewModel
import com.rxplay.app.playback.EqualizerManager
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject

@HiltViewModel
class EqualizerViewModel @Inject constructor(private val eq: EqualizerManager) : ViewModel() {
    val capabilities = eq.capabilities
    val settings = eq.settings
    fun setEnabled(on: Boolean) = eq.setEnabled(on)
    fun setBand(i: Int, mb: Int) = eq.setBand(i, mb)
    fun preset(i: Int) = eq.applyPreset(i)
    fun reset() = eq.resetFlat()
    fun setBass(v: Int) = eq.setBass(v)
    fun setVirtualizer(v: Int) = eq.setVirtualizer(v)
}
