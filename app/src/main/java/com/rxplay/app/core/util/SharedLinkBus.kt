package com.rxplay.app.core.util

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

/** Holds a link received through Android's share sheet until the Online screen consumes it. */
@Singleton
class SharedLinkBus @Inject constructor() {
    private val _pending = MutableStateFlow<String?>(null)
    val pending: StateFlow<String?> = _pending.asStateFlow()
    fun offer(text: String) { _pending.value = text.trim().take(2048).ifBlank { null } }
    fun consume() { _pending.value = null }
}
