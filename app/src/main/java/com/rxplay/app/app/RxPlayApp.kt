package com.rxplay.app.app

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rxplay.app.core.designsystem.RxGradients
import com.rxplay.app.feature.home.HomeScreen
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
    val ps by playerVm.state.collectAsStateWithLifecycle()
    val sharedLink by linkVm.pending.collectAsStateWithLifecycle()
    LaunchedEffect(sharedLink) { if (sharedLink != null) tab = 3 }

    // Back: close the full player (back to the mini player) and return to Home.
    // On Home with the player closed, this handler is disabled and back exits the app as usual.
    BackHandler(enabled = expanded || tab != 0) {
        expanded = false
        tab = 0
    }

    Box(Modifier.fillMaxSize().background(RxGradients.backdrop(LocalRxDark.current))) {
        Scaffold(
            containerColor = Color.Transparent,
            bottomBar = {
                Column {
                    AnimatedVisibility(ps.hasMedia, enter = fadeIn() + expandVertically(), exit = fadeOut() + shrinkVertically()) {
                        MiniPlayer(playerVm, onExpand = { expanded = true })
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                    NavigationBar(containerColor = MaterialTheme.colorScheme.surface, tonalElevation = 0.dp) {
                        tabs.forEachIndexed { i, t ->
                            NavigationBarItem(
                                selected = tab == i, onClick = { tab = i },
                                icon = { Icon(t.icon, t.label) },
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
            when (tab) {
                0 -> HomeScreen(padding)
                1 -> LibraryScreen(padding)
                2 -> ScheduleScreen(padding)
                3 -> OnlineScreen(padding)
                else -> SettingsScreen(padding)
            }
        }

        AnimatedVisibility(
            visible = expanded && ps.hasMedia,
            enter = slideInVertically { it } + fadeIn(),
            exit = slideOutVertically { it } + fadeOut(),
        ) {
            FullPlayerScreen(playerVm, onCollapse = { expanded = false })
        }
    }
}

@dagger.hilt.android.lifecycle.HiltViewModel
class ShareLinkViewModel @javax.inject.Inject constructor(bus: com.rxplay.app.core.util.SharedLinkBus) : androidx.lifecycle.ViewModel() {
    val pending = bus.pending
}