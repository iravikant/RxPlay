package com.rxplay.app.playback

import android.app.PendingIntent
import android.content.Intent
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.rxplay.app.app.MainActivity
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Mirrors the single shared PlayerController; never owns a player of its own. */
@AndroidEntryPoint
class RxQuickSettingsTile : TileService() {
    @Inject lateinit var controller: PlayerController
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var job: Job? = null

    override fun onStartListening() {
        super.onStartListening()
        job = scope.launch { controller.state.collect(::render) }
    }

    override fun onStopListening() {
        job?.cancel(); job = null
        super.onStopListening()
    }

    private fun render(s: PlaybackUiState) {
        val tile = qsTile ?: return
        tile.label = "RxPlay"
        tile.state = if (s.isPlaying) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        if (Build.VERSION.SDK_INT >= 29) tile.subtitle = if (s.hasMedia) s.title.ifBlank { "Paused" } else "Tap to open"
        tile.updateTile()
    }

    override fun onClick() {
        super.onClick()
        if (controller.state.value.hasMedia) controller.togglePlayPause() else openApp()
    }

    private fun openApp() {
        val intent = Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (Build.VERSION.SDK_INT >= 34) {
            startActivityAndCollapse(PendingIntent.getActivity(this, 0, intent, PendingIntent.FLAG_IMMUTABLE))
        } else {
            @Suppress("DEPRECATION") startActivityAndCollapse(intent)
        }
    }

    override fun onDestroy() { scope.coroutineContext[Job]?.cancel(); super.onDestroy() }
}
