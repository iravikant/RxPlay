package com.rxplay.app

import com.rxplay.app.core.util.AppTab
import com.rxplay.app.core.util.NavEvent
import com.rxplay.app.core.util.NavIntents
import com.rxplay.app.core.util.TabNav
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NavigationLogicTest {
    @Test fun backReturnsToThePreviousTabNotAlwaysHome() {
        var nav = TabNav().navigate(1).navigate(3)           // Home → Library → Online
        assertEquals(3, nav.current)
        nav = nav.back(); assertEquals(1, nav.current)       // back to Library
        nav = nav.back(); assertEquals(0, nav.current)       // then Home
        assertFalse(nav.canGoBack)                           // Home with no history: let the system exit
    }

    @Test fun revisitingATabDoesNotBuildALoop() {
        var nav = TabNav().navigate(1).navigate(2).navigate(1)   // Home → Library → Schedule → Library
        assertEquals(listOf(0, 2), nav.history)
        nav = nav.back(); assertEquals(2, nav.current)
        nav = nav.back(); assertEquals(0, nav.current)
    }

    @Test fun navigatingToTheCurrentTabIsANoOp() {
        val nav = TabNav().navigate(2)
        assertEquals(nav, nav.navigate(2))
    }

    @Test fun backFromANonHomeTabWithoutHistoryGoesHome() {
        val nav = TabNav(current = 3, history = emptyList())
        assertTrue(nav.canGoBack)
        assertEquals(TabNav(0, emptyList()), nav.back())
    }

    @Test fun historyIsBounded() {
        var nav = TabNav()
        repeat(40) { nav = nav.navigate(1 + it % 4) }
        assertTrue(nav.history.size <= 8)
    }

    @Test fun intentActionsMapToEvents() {
        assertEquals(NavEvent.OpenPlayer, NavIntents.eventFor(NavIntents.ACTION_OPEN_PLAYER))
        assertEquals(NavEvent.ShuffleAll, NavIntents.eventFor(NavIntents.ACTION_SHUFFLE_ALL))
        assertEquals(NavEvent.OpenTab(AppTab.Schedule), NavIntents.eventFor(NavIntents.ACTION_OPEN_SCHEDULES))
        assertEquals(NavEvent.OpenTab(AppTab.Online), NavIntents.eventFor(NavIntents.ACTION_OPEN_ONLINE))
    }

    @Test fun unknownOrSystemActionsAreIgnored() {
        assertNull(NavIntents.eventFor(null)); assertNull(NavIntents.eventFor("android.intent.action.MAIN")); assertNull(NavIntents.eventFor("com.evil.OPEN"))
    }

    @Test fun tabIndicesMatchTheBarOrder() {
        assertEquals(listOf(0, 1, 2, 3, 4), AppTab.entries.map { it.index })
    }
}
