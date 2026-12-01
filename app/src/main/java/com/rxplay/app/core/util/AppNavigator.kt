package com.rxplay.app.core.util

import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.receiveAsFlow
import javax.inject.Inject
import javax.inject.Singleton

/** Bottom-bar destinations. [index] is the position in the bar and what the UI state stores. */
enum class AppTab(val index: Int) { Home(0), Library(1), Schedule(2), Online(3), Settings(4) }

/** One-shot navigation requests coming from outside the UI (notification, app shortcuts, tile, share). */
sealed interface NavEvent {
    data object OpenPlayer : NavEvent
    data class OpenTab(val tab: AppTab) : NavEvent
    data object ShuffleAll : NavEvent
}

/** Intent actions understood by MainActivity. Mapping is pure so it can be unit-tested. */
object NavIntents {
    const val ACTION_OPEN_PLAYER = "com.rxplay.app.action.OPEN_PLAYER"
    const val ACTION_SHUFFLE_ALL = "com.rxplay.app.action.SHUFFLE_ALL"
    const val ACTION_OPEN_SCHEDULES = "com.rxplay.app.action.OPEN_SCHEDULES"
    const val ACTION_OPEN_ONLINE = "com.rxplay.app.action.OPEN_ONLINE"

    fun eventFor(action: String?): NavEvent? = when (action) {
        ACTION_OPEN_PLAYER -> NavEvent.OpenPlayer
        ACTION_SHUFFLE_ALL -> NavEvent.ShuffleAll
        ACTION_OPEN_SCHEDULES -> NavEvent.OpenTab(AppTab.Schedule)
        ACTION_OPEN_ONLINE -> NavEvent.OpenTab(AppTab.Online)
        else -> null
    }
}

/**
 * Single entry point for navigation that starts outside Compose. A buffered channel (not a replaying
 * flow) means an event sent before the UI is collecting (cold start from a notification or shortcut)
 * is kept, and is delivered exactly once, never again after rotation.
 */
@Singleton
class AppNavigator @Inject constructor() {
    private val channel = Channel<NavEvent>(Channel.BUFFERED)
    val events: Flow<NavEvent> = channel.receiveAsFlow()
    fun navigate(event: NavEvent) { channel.trySend(event) }
}
