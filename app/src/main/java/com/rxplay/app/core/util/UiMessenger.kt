package com.rxplay.app.core.util

import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.receiveAsFlow
import javax.inject.Inject
import javax.inject.Singleton

data class UiMessage(val text: String, val actionLabel: String? = null, val onAction: (() -> Unit)? = null)

/**
 * App-wide feedback ("Added to queue", "Created playlist"…) shown by one snackbar host in the app shell.
 * ViewModels send messages; they never touch UI classes, and messages survive rotation until shown.
 */
@Singleton
class UiMessenger @Inject constructor() {
    private val channel = Channel<UiMessage>(Channel.BUFFERED)
    val messages: Flow<UiMessage> = channel.receiveAsFlow()
    fun show(text: String, actionLabel: String? = null, onAction: (() -> Unit)? = null) {
        channel.trySend(UiMessage(text, actionLabel, onAction))
    }
}
