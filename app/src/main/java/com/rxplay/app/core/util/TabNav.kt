package com.rxplay.app.core.util

/**
 * Bottom-bar navigation with a real history: Back returns to the tab you came from (not always Home),
 * revisiting a tab never builds a loop, and the stack is bounded. Pure and saveable.
 */
data class TabNav(val current: Int = HOME, val history: List<Int> = emptyList()) {
    fun navigate(to: Int, limit: Int = 8): TabNav =
        if (to == current) this else TabNav(to, (history.filter { it != to } + current).takeLast(limit))

    /** True when Back should be handled here (otherwise the system exits the app from Home). */
    val canGoBack: Boolean get() = history.isNotEmpty() || current != HOME

    fun back(): TabNav = if (history.isNotEmpty()) TabNav(history.last(), history.dropLast(1)) else TabNav(HOME, emptyList())

    companion object { const val HOME = 0 }
}
