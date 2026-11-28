package com.rxplay.app.feature.online

import android.app.PictureInPictureParams
import android.app.PendingIntent
import android.app.RemoteAction
import android.content.BroadcastReceiver
import android.content.IntentFilter
import android.graphics.drawable.Icon
import android.os.PowerManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.Rational
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.lifecycleScope
import androidx.core.content.ContextCompat
import com.rxplay.app.core.designsystem.RxPlayTheme
import com.rxplay.app.data.local.MediaSourcesDao
import com.rxplay.app.data.local.StreamHistoryEntity
import com.rxplay.app.domain.YouTubeUrlParser
import com.rxplay.app.playback.PlayerController
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.collect
import javax.inject.Inject

/**
 * A dedicated *visible* YouTube iframe Activity. The caller's Play action opens
 * this screen and requests PiP once the iframe is ready (or as soon as it plays).
 *
 * An embedded YouTube video is NOT Media3 audio. Screen-off pauses the iframe,
 * while Media3 remains free for authorized direct streams and local files.
 */
@AndroidEntryPoint
class YouTubeVideoActivity : ComponentActivity() {
    companion object {
        private const val EXTRA_URL = "com.rxplay.app.youtube.URL"
        private const val EXTRA_AUTO_PIP = "com.rxplay.app.youtube.AUTO_PIP"
        private const val ACTION_PIP_PLAY = "com.rxplay.app.youtube.PIP_PLAY"
        private const val ACTION_PIP_PAUSE = "com.rxplay.app.youtube.PIP_PAUSE"

        fun open(context: Context, url: String, autoPip: Boolean = true) {
            require(YouTubeUrlParser.parse(url) != null) { "Invalid YouTube URL" }
            context.startActivity(Intent(context, YouTubeVideoActivity::class.java).apply {
                putExtra(EXTRA_URL, url)
                putExtra(EXTRA_AUTO_PIP, autoPip)
                if (context !is android.app.Activity) addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            })
        }
    }

    @Inject lateinit var historyDao: MediaSourcesDao
    @Inject lateinit var playerController: PlayerController

    private val handler = Handler(Looper.getMainLooper())
    private var currentUrl by mutableStateOf("")
    private var isVideoPlaying by mutableStateOf(false)
    private var inPip by mutableStateOf(false)
    private var iframeReady = false
    private var pendingAutoPip = false
    private var lastSavedTitle: String? = null
    private var observedClearLocalQueue = false
    private var controlSequence = 0L
    private var pipCommand by mutableStateOf<YouTubePipCommand?>(null)
    private var pipReceiverRegistered = false

    // Android PiP buttons are independent of the local Media3 session. They
    // target this Activity's live iframe exclusively.
    private val pipControlReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (!inPip || !isInPictureInPictureMode) return
            if (!(getSystemService(Context.POWER_SERVICE) as PowerManager).isInteractive) return
            when (intent?.action) {
                ACTION_PIP_PLAY -> sendPipCommand(play = true)
                ACTION_PIP_PAUSE -> sendPipCommand(play = false)
            }
        }
    }

    private fun sendPipCommand(play: Boolean) {
        if (!iframeReady || isFinishing || isDestroyed) return
        pipCommand = YouTubePipCommand(++controlSequence, play)
    }

    private fun registerPipControls() {
        val filter = IntentFilter().apply {
            addAction(ACTION_PIP_PLAY)
            addAction(ACTION_PIP_PAUSE)
        }
        ContextCompat.registerReceiver(
            this,
            pipControlReceiver,
            filter,
            ContextCompat.RECEIVER_NOT_EXPORTED,
        )
        pipReceiverRegistered = true
    }

    private fun pipAction(): RemoteAction {
        val play = !isVideoPlaying
        val intent = Intent(if (play) ACTION_PIP_PLAY else ACTION_PIP_PAUSE)
            .setPackage(packageName)
        val pi = PendingIntent.getBroadcast(
            this,
            if (play) 4101 else 4102,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        return RemoteAction(
            Icon.createWithResource(this, if (play) android.R.drawable.ic_media_play else android.R.drawable.ic_media_pause),
            if (play) "Play YouTube" else "Pause YouTube",
            if (play) "Resume the floating YouTube video" else "Pause the floating YouTube video",
            pi,
        )
    }

    private val pipFallback = Runnable {
        // Autoplay may be disallowed by WebView/YouTube. Still honor the user's
        // explicit request for a floating window after the visible player loads.
        if (pendingAutoPip && iframeReady && !inPip) {
            pendingAutoPip = false
            enterPip()
        }
    }

    private val hasPip: Boolean
        get() = packageManager.hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (!acceptIntent(intent)) { finish(); return }
        registerPipControls()
        enableEdgeToEdge()
        updatePipOptions()

        // The previous Media3 queue is relinquished when opening YouTube.
        // After observing that clear, any NEW local/stream/scheduled playback
        // takes precedence and closes the video to avoid simultaneous audio.
        lifecycleScope.launch {
            playerController.state.collect { media ->
                if (media.connected && !media.hasMedia) observedClearLocalQueue = true
                if (observedClearLocalQueue && media.hasMedia && media.isPlaying) {
                    preventAutoPip()
                    finish()
                }
            }
        }

        setContent {
            val url = currentUrl
            val ref = remember(url) { YouTubeUrlParser.parse(url) }
            var title by remember(url) { mutableStateOf("YouTube video") }
            var error by remember(url) { mutableStateOf<String?>(null) }

            if (ref != null) RxPlayTheme {
                Column(
                    modifier = Modifier.fillMaxSize().background(Color.Black),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    if (!inPip) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(top = 24.dp, start = 8.dp, end = 16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            IconButton(onClick = { preventAutoPip(); finish() }) {
                                Icon(Icons.Rounded.ArrowBack, "Back", tint = Color.White)
                            }
                            Text(
                                title,
                                modifier = Modifier.weight(1f),
                                color = Color.White,
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }

                    // The same WebView instance survives the PiP composition change.
                    YouTubePlayer(
                        ref = ref,
                        onTitle = { reported ->
                            if (currentUrl == ref.canonicalUrl) {
                                title = reported
                                if (lastSavedTitle != reported) {
                                    lastSavedTitle = reported
                                    lifecycleScope.launch {
                                        historyDao.upsertStream(StreamHistoryEntity(
                                            ref.canonicalUrl,
                                            "YouTube · ${reported.take(180)}",
                                            System.currentTimeMillis(),
                                        ))
                                    }
                                }
                            }
                        },
                        onFailure = { reason ->
                            if (currentUrl == ref.canonicalUrl) {
                                error = reason
                                preventAutoPip()
                                onVideoPlaybackChanged(false)
                            }
                        },
                        onReady = { if (currentUrl == ref.canonicalUrl) onPlayerReady() },
                        onPlaybackState = { playing ->
                            if (currentUrl == ref.canonicalUrl) onVideoPlaybackChanged(playing)
                        },
                        pipCommand = pipCommand,
                    )

                    if (!inPip) {
                        error?.let {
                            Text(it, color = MaterialTheme.colorScheme.error,
                                modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp))
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Button(onClick = ::enterPip, enabled = hasPip && iframeReady) {
                                Icon(Icons.Rounded.PictureInPictureAlt, contentDescription = null)
                                Text("  Floating player")
                            }
                            OutlinedButton(onClick = {
                                preventAutoPip()
                                runCatching {
                                    startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(ref.canonicalUrl)))
                                }
                                finish()
                            }) {
                                Icon(Icons.Rounded.OpenInNew, contentDescription = null)
                                Text("  YouTube")
                            }
                        }
                        Text(
                            if (!hasPip) "This device does not support Picture-in-Picture."
                            else "Play opens the floating video automatically where supported. " +
                                "In PiP, tap the video to show its Play/Pause button. " +
                                "If YouTube blocks resuming, expand PiP and tap Play in the embed. " +
                                "Video stops on screen-off; background YouTube audio is unsupported.",
                            modifier = Modifier.padding(horizontal = 20.dp),
                            color = Color.LightGray,
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
            }
        }
    }

    private fun acceptIntent(next: Intent?): Boolean {
        val url = next?.getStringExtra(EXTRA_URL) ?: return false
        val ref = YouTubeUrlParser.parse(url) ?: return false
        handler.removeCallbacks(pipFallback)
        currentUrl = ref.canonicalUrl
        lastSavedTitle = null
        observedClearLocalQueue = false
        isVideoPlaying = false
        iframeReady = false
        pipCommand = null
        pendingAutoPip = next.getBooleanExtra(EXTRA_AUTO_PIP, false) && hasPip
        return true
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (!acceptIntent(intent)) finish()
        else updatePipOptions()
    }

    private fun onPlayerReady() {
        iframeReady = true
        if (pendingAutoPip && !inPip) {
            // First try on genuine playback; after this bounded fallback, show PiP
            // even when autoplay requires a second gesture inside YouTube.
            handler.removeCallbacks(pipFallback)
            handler.postDelayed(pipFallback, 1800L)
        }
    }

    private fun onVideoPlaybackChanged(playing: Boolean) {
        if (isVideoPlaying != playing) {
            isVideoPlaying = playing
            updatePipOptions()
        }
        if (playing && pendingAutoPip && iframeReady && !inPip) {
            preventAutoPip()
            enterPip()
        }
    }

    private fun preventAutoPip() {
        pendingAutoPip = false
        handler.removeCallbacks(pipFallback)
    }

    private fun buildPipParams(): PictureInPictureParams {
        val params = PictureInPictureParams.Builder()
            .setAspectRatio(Rational(16, 9))
            // Updating the action when the iframe changes state swaps Pause <-> Play.
            .setActions(listOf(pipAction()))
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            params.setAutoEnterEnabled(isVideoPlaying)
            params.setSeamlessResizeEnabled(true)
        }
        return params.build()
    }

    private fun updatePipOptions() {
        if (!hasPip || isFinishing || isDestroyed) return
        setPictureInPictureParams(buildPipParams())
    }

    private fun enterPip() {
        if (!hasPip || !iframeReady || isFinishing || isDestroyed || inPip) return
        runCatching {
            enterPictureInPictureMode(buildPipParams())
        }
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S && !inPip && isVideoPlaying) enterPip()
    }

    override fun onPictureInPictureModeChanged(isInPictureInPictureMode: Boolean, newConfig: Configuration) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        inPip = isInPictureInPictureMode
        if (inPip) preventAutoPip()
    }

    override fun onDestroy() {
        handler.removeCallbacks(pipFallback)
        if (pipReceiverRegistered) {
            unregisterReceiver(pipControlReceiver)
            pipReceiverRegistered = false
        }
        super.onDestroy()
    }
}
