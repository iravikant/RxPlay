package com.rxplay.app.app

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.Crossfade
import androidx.compose.animation.AnimatedVisibility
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
import com.rxplay.app.core.designsystem.LocalRxDark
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
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import com.rxplay.app.core.designsystem.RxMotion
import com.rxplay.app.core.designsystem.rememberRxReduceMotion
import com.rxplay.app.core.designsystem.rxTabTransition
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rxplay.app.core.designsystem.RxGradients
import com.rxplay.app.feature.home.HomeScreen
import com.rxplay.app.feature.library.LibraryRequest
import com.rxplay.app.feature.library.LibraryScreen
import com.rxplay.app.feature.online.OnlineScreen
import com.rxplay.app.feature.scheduler.ScheduleScreen
import com.rxplay.app.feature.settings.SettingsScreen
import com.rxplay.app.feature.player.FullPlayerScreen
import com.rxplay.app.feature.player.MiniPlayer
import com.rxplay.app.feature.player.PlayerViewModel

private data class Tab(val label: String, val icon: androidx.compose.ui.graphics.vector.ImageVector)
private val tabs = listOf(Tab("Home", Icons.Rounded.Home), Tab("Library", Icons.Rounded.LibraryMusic), Tab("Schedule", Icons.Rounded.Alarm), Tab("Online", Icons.Rounded.Public), Tab("Settings", Icons.Rounded.Settings))

@Composable
fun RxPlayApp(playerVm: PlayerViewModel = hiltViewModel(), linkVm: ShareLinkViewModel = hiltViewModel()) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var expanded by rememberSaveable { mutableStateOf(false) }
    var libraryRequest by remember { mutableStateOf<LibraryRequest?>(null) }
    val ps by playerVm.state.collectAsStateWithLifecycle()
    val sharedLink by linkVm.pending.collectAsStateWithLifecycle()
    val reduceMotion = rememberRxReduceMotion()
    LaunchedEffect(sharedLink) { if (sharedLink != null) tab = 3 }

    // Back: close the full player (back to the mini player) and return to Home.
    // On Home with the player closed, this handler is disabled and back exits the app as usual.
    BackHandler(enabled = expanded || tab != 0) {
        expanded = false
        tab = 0
    }

    Box(Modifier.fillMaxSize()) {
        Crossfade(LocalRxDark.current, animationSpec = tween(380), label = "backdrop") { dark ->
            Box(Modifier.fillMaxSize().background(RxGradients.backdrop(dark)))
        }
        Scaffold(
            containerColor = Color.Transparent,
            // A transparent container gives no content colour, so text without an explicit colour fell back to black.
            contentColor = MaterialTheme.colorScheme.onBackground,
            bottomBar = {
                Column {
                    AnimatedVisibility(
                        ps.hasMedia,
                        enter = fadeIn(tween(RxMotion.Medium)) + expandVertically(tween(RxMotion.Long, easing = RxMotion.Emphasized)),
                        exit = fadeOut(tween(RxMotion.Short)) + shrinkVertically(tween(RxMotion.Medium, easing = RxMotion.EmphasizedAccelerate)),
                    ) {
                        MiniPlayer(playerVm, onExpand = { expanded = true })
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                    NavigationBar(containerColor = MaterialTheme.colorScheme.surface, tonalElevation = 0.dp) {
                        tabs.forEachIndexed { i, t ->
                            NavigationBarItem(
                                selected = tab == i, onClick = { tab = i },
                                icon = {
                                    // Selected destination pops slightly (spring), so the bar feels alive.
                                    val pop by animateFloatAsState(if (tab == i) 1.14f else 1f, spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMedium), label = "nav-pop")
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
                targetState = tab, label = "tabs",
                transitionSpec = { rxTabTransition(forward = targetState > initialState, reduce = reduceMotion) },
            ) { page ->
                when (page) {
                    0 -> HomeScreen(padding, onOpenLibrary = { libraryRequest = it; tab = 1 }, onOpenSchedule = { tab = 2 })
                    1 -> LibraryScreen(padding, request = libraryRequest, onRequestHandled = { libraryRequest = null })
                    2 -> ScheduleScreen(padding)
                    3 -> OnlineScreen(padding)
                    else -> SettingsScreen(padding)
                }
            }
        }

        AnimatedVisibility(
            visible = expanded && ps.hasMedia,
            enter = slideInVertically(tween(RxMotion.Long, easing = RxMotion.Emphasized)) { it } + fadeIn(tween(RxMotion.Medium)),
            exit = slideOutVertically(tween(RxMotion.Medium, easing = RxMotion.EmphasizedAccelerate)) { it } + fadeOut(tween(RxMotion.Medium)),
        ) {
            FullPlayerScreen(playerVm, onCollapse = { expanded = false })
        }
    }
}

@dagger.hilt.android.lifecycle.HiltViewModel
class ShareLinkViewModel @javax.inject.Inject constructor(bus: com.rxplay.app.core.util.SharedLinkBus) : androidx.lifecycle.ViewModel() {
    val pending = bus.pending
}