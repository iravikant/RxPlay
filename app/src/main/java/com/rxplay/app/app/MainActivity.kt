package com.rxplay.app.app

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rxplay.app.core.util.SettingsStore
import com.rxplay.app.core.util.ThemeMode
import androidx.activity.viewModels
import com.rxplay.app.core.designsystem.RxPlayTheme
import com.rxplay.app.core.util.SharedLinkBus
import com.rxplay.app.feature.library.FilesViewModel
import dagger.hilt.android.AndroidEntryPoint
import com.rxplay.app.core.util.AppNavigator
import com.rxplay.app.core.util.NavIntents
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    private val filesVm: FilesViewModel by viewModels()
    @Inject lateinit var sharedLinks: SharedLinkBus
    @Inject lateinit var settings: SettingsStore
    @Inject lateinit var navigator: AppNavigator

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val mode by settings.themeMode.collectAsStateWithLifecycle(initialValue = ThemeMode.System)
            val dark = mode.isDark(isSystemInDarkTheme())
            // Keep status/navigation bar icon colors in step with the in-app theme override.
            DisposableEffect(dark) {
                enableEdgeToEdge(
                    statusBarStyle = SystemBarStyle.auto(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT) { dark },
                    navigationBarStyle = SystemBarStyle.auto(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT) { dark },
                )
                onDispose {}
            }
            RxPlayTheme(darkTheme = dark) { RxPlayApp() }
        }
        if (savedInstanceState == null) handleViewIntent(intent) // don't replay after rotation
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleViewIntent(intent)
    }

    /** "Open with RxPlay" from a file manager or another app. */
    private fun handleViewIntent(intent: Intent?) {
        when (intent?.action) {
            Intent.ACTION_VIEW -> intent.data?.let(filesVm::open)
            // Link shared from YouTube / a browser: the Online screen validates it before use.
            Intent.ACTION_SEND -> { if (intent.type == "text/plain") intent.getStringExtra(Intent.EXTRA_TEXT)?.let(sharedLinks::offer) }
            // Notification tap (open player) and launcher shortcuts (shuffle all, schedules, online).
            else -> NavIntents.eventFor(intent?.action)?.let(navigator::navigate)
        }
    }
}
