package com.rxplay.app.app

import androidx.activity.compose.BackHandler
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rxplay.app.core.designsystem.LocalRxDark
import com.rxplay.app.core.designsystem.RxGradients
import com.rxplay.app.core.designsystem.RxMotion
import com.rxplay.app.core.designsystem.rememberRxReduceMotion
import com.rxplay.app.core.designsystem.rxTabTransition
import com.rxplay.app.core.util.AppNavigator
import com.rxplay.app.core.util.AppTab
import com.rxplay.app.core.util.NavEvent
import com.rxplay.app.core.util.TabNav
import com.rxplay.app.core.util.UiMessenger
import com.rxplay.app.feature.home.HomeScreen
import com.rxplay.app.feature.library.LibraryRequest
import com.rxplay.app.feature.library.LibraryScreen
import com.rxplay.app.feature.library.LibraryViewModel
import com.rxplay.app.feature.online.OnlineScreen
import com.rxplay.app.feature.player.FullPlayerScreen
import com.rxplay.app.feature.player.MiniPlayer
import com.rxplay.app.feature.player.PlayerViewModel
import com.rxplay.app.feature.scheduler.ScheduleScreen
import com.rxplay.app.feature.settings.SettingsScreen
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.coroutines.cancellation.CancellationException

private data class TabSpec(val tab: AppTab, val label: String, val icon: ImageVector)
private val tabs = listOf(
    TabSpec(AppTab.Home, "Home", Icons.Rounded.Home),
    TabSpec(AppTab.Library, "Library", Icons.Rounded.LibraryMusic),
    TabSpec(AppTab.Schedule, "Schedule", Icons.Rounded.Alarm),
    TabSpec(AppTab.Online, "Online", Icons.Rounded.Public),
    TabSpec(AppTab.Settings, "Settings", Icons.Rounded.Settings),
)

/** Saves the tab and its history across rotation and process death. */
private val TabNavSaver = listSaver<TabNav, Int>(save = { listOf(it.current) + it.history }, restore = { TabNav(it.first(), it.drop(1)) })

private const val PLAYER_ART_KEY = "player-art"

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun RxPlayApp(
    playerVm: PlayerViewModel = hiltViewModel(),
    linkVm: ShareLinkViewModel = hiltViewModel(),
    shellVm: AppShellViewModel = hiltViewModel(),
    libraryVm: LibraryViewModel = hiltViewModel(),
) {
    var nav by rememberSaveable(stateSaver = TabNavSaver) { mutableStateOf(TabNav()) }
    var expanded by rememberSaveable { mutableStateOf(false) }
    var openPlayerWhenReady by remember { mutableStateOf(false) }
    var libraryRequest by remember { mutableStateOf<LibraryRequest?>(null) }
    var backProgress by remember { mutableFloatStateOf(0f) } // predictive-back progress, read only in graphicsLayer
    val ps by playerVm.state.collectAsStateWithLifecycle()
    val sharedLink by linkVm.pending.collectAsStateWithLifecycle()
    val reduceMotion = rememberRxReduceMotion()
    val snackbar = remember { SnackbarHostState() }
    // Keeps each tab's scroll position, selected section, etc. while another tab is showing.
    val pageState = rememberSaveableStateHolder()

    LaunchedEffect(sharedLink) { if (sharedLink != null) nav = nav.navigate(AppTab.Online.index) }

    // A player that stopped can't stay "expanded" (it would leave an invisible Back handler behind).
    LaunchedEffect(ps.hasMedia) { if (!ps.hasMedia) expanded = false }

    // Notification tap on a cold start: the controller may not be connected yet, so wait briefly for media.
    LaunchedEffect(openPlayerWhenReady, ps.hasMedia) {
        if (openPlayerWhenReady) {
            if (ps.hasMedia) { expanded = true; openPlayerWhenReady = false }
            else { delay(3_000); openPlayerWhenReady = false }
        }
    }

    // Navigation that starts outside Compose (notification, launcher shortcuts, share…): delivered once.
    LaunchedEffect(Unit) {
        shellVm.navigator.events.collect { e ->
            when (e) {
                NavEvent.OpenPlayer -> openPlayerWhenReady = true
                is NavEvent.OpenTab -> { expanded = false; nav = nav.navigate(e.tab.index) }
                NavEvent.ShuffleAll -> { expanded = false; libraryVm.shuffleAll() }
            }
        }
    }

    // App-wide feedback ("Added to queue"…) from any ViewModel, one at a time, newest replaces older.
    LaunchedEffect(Unit) {
        shellVm.messenger.messages.collect { m ->
            launch {
                snackbar.currentSnackbarData?.dismiss()
                if (snackbar.showSnackbar(m.text, m.actionLabel, duration = SnackbarDuration.Short) == SnackbarResult.ActionPerformed) m.onAction?.invoke()
            }
        }
    }

    // Back order. Handlers registered LATER win, and a handler stays where it was registered when it is merely
    // enabled/disabled. So the player's handler exists only while the player is open: it is then always the newest,
    // i.e. above sub-page handlers such as the Equalizer or an album detail that were registered earlier.
    //   1) collapse the full player (predictive-back animation)  2) the screen's own sub-page/selection
    //   3) previous tab  4) from Home the system exits the app.
    BackHandler(enabled = nav.canGoBack) { nav = nav.back() }
    if (expanded) {
        PredictiveBackHandler { progress ->
            try {
                progress.collect { backProgress = it.progress }
                expanded = false
            } catch (e: CancellationException) {
                backProgress = 0f
            }
        }
    }
    // Reset the gesture transform once the exit animation has finished (the handler above is gone by then).
    LaunchedEffect(expanded) {
        if (!expanded) delay(RxMotion.Medium + 60L)
        backProgress = 0f
    }

    SharedTransitionLayout {
        Box(Modifier.fillMaxSize()) {
            Crossfade(LocalRxDark.current, animationSpec = tween(380), label = "backdrop") { dark ->
                Box(Modifier.fillMaxSize().background(RxGradients.backdrop(dark)))
            }
            Scaffold(
                containerColor = Color.Transparent,
                // A transparent container gives no content colour, so text without an explicit colour fell back to black.
                contentColor = MaterialTheme.colorScheme.onBackground,
                snackbarHost = { SnackbarHost(snackbar) },
                bottomBar = {
                    Column {
                        // Hidden while the full player is open so the artwork can fly between the two (shared element).
                        AnimatedVisibility(
                            ps.hasMedia && !expanded,
                            enter = fadeIn(tween(RxMotion.Medium)) + expandVertically(tween(RxMotion.Long, easing = RxMotion.Emphasized)),
                            exit = fadeOut(tween(RxMotion.Short)) + shrinkVertically(tween(RxMotion.Medium, easing = RxMotion.EmphasizedAccelerate)),
                        ) {
                            MiniPlayer(
                                playerVm, onExpand = { expanded = true },
                                sharedArt = Modifier.sharedElement(rememberSharedContentState(PLAYER_ART_KEY), this@AnimatedVisibility),
                            )
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                        NavigationBar(containerColor = MaterialTheme.colorScheme.surface, tonalElevation = 0.dp) {
                            tabs.forEach { t ->
                                val selected = nav.current == t.tab.index
                                NavigationBarItem(
                                    selected = selected, onClick = { nav = nav.navigate(t.tab.index) },
                                    icon = {
                                        // Selected destination pops slightly (spring), so the bar feels alive.
                                        val pop by animateFloatAsState(if (selected) 1.14f else 1f, spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMedium), label = "nav-pop")
                                        Icon(t.icon, t.label, Modifier.graphicsLayer { scaleX = pop; scaleY = pop })
                                    },
                                    label = { Text(t.label, style = MaterialTheme.typography.labelSmall, maxLines = 1) },
                                    alwaysShowLabel = true,
                                    colors = NavigationBarItemDefaults.colors(
                                        indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                        selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                        selectedTextColor = MaterialTheme.colorScheme.onSurface,
                                        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    ),
                                )
                            }
                        }
                    }
                },
            ) { padding ->
                // Shared-axis transition: the page slides/fades in the direction of travel.
                AnimatedContent(
                    targetState = nav.current, label = "tabs",
                    transitionSpec = { rxTabTransition(forward = targetState > initialState, reduce = reduceMotion) },
                ) { page ->
                    pageState.SaveableStateProvider(page) {
                        when (page) {
                            AppTab.Home.index -> HomeScreen(padding, onOpenLibrary = { libraryRequest = it; nav = nav.navigate(AppTab.Library.index) }, onOpenSchedule = { nav = nav.navigate(AppTab.Schedule.index) }, onOpenSettings = { nav = nav.navigate(AppTab.Settings.index) })
                            AppTab.Library.index -> LibraryScreen(padding, request = libraryRequest, onRequestHandled = { libraryRequest = null })
                            AppTab.Schedule.index -> ScheduleScreen(padding)
                            AppTab.Online.index -> OnlineScreen(padding)
                            else -> SettingsScreen(padding)
                        }
                    }
                }
            }

            AnimatedVisibility(
                visible = expanded && ps.hasMedia,
                enter = slideInVertically(tween(RxMotion.Long, easing = RxMotion.Emphasized)) { it } + fadeIn(tween(RxMotion.Medium)),
                exit = slideOutVertically(tween(RxMotion.Medium, easing = RxMotion.EmphasizedAccelerate)) { it } + fadeOut(tween(RxMotion.Medium)),
            ) {
                // System back gesture: the player shrinks and rounds off as you drag, then collapses (Android 14+ preview).
                Box(
                    Modifier.graphicsLayer {
                        val p = backProgress
                        scaleX = 1f - 0.10f * p; scaleY = scaleX
                        translationY = 56.dp.toPx() * p
                        alpha = 1f - 0.25f * p
                        shape = RoundedCornerShape((32f * p).dp); clip = p > 0f
                    },
                ) {
                    FullPlayerScreen(
                        playerVm, onCollapse = { expanded = false },
                        sharedArt = Modifier.sharedElement(rememberSharedContentState(PLAYER_ART_KEY), this@AnimatedVisibility),
                    )
                }
            }
        }
    }
}

@dagger.hilt.android.lifecycle.HiltViewModel
class ShareLinkViewModel @javax.inject.Inject constructor(bus: com.rxplay.app.core.util.SharedLinkBus) : androidx.lifecycle.ViewModel() {
    val pending = bus.pending
}

/** Gives the app shell the two app-wide channels without making them UI concerns. */
@dagger.hilt.android.lifecycle.HiltViewModel
class AppShellViewModel @javax.inject.Inject constructor(
    val navigator: AppNavigator,
    val messenger: UiMessenger,
) : androidx.lifecycle.ViewModel()
