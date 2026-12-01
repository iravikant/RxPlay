package com.rxplay.app.playback

import android.content.ComponentName
import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.rxplay.app.domain.Track
import dagger.hilt.android.qualifiers.ApplicationContext
import com.rxplay.app.core.util.fadeVolume
import com.rxplay.app.data.local.ScheduleEntity
import com.rxplay.app.scheduler.ScheduleRuntime
import com.rxplay.app.data.UserDataRepository
import com.rxplay.app.data.LibraryRepository
import com.rxplay.app.core.util.QueueSnapshot
import com.rxplay.app.core.util.SettingsStore
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Thin, process-wide wrapper around ONE MediaController. All screens observe [state];
 * the service-owned ExoPlayer remains the single source of truth.
 * Commands issued before the controller connects are queued and replayed in order.
 */
@Singleton
class PlayerController @Inject constructor(
    @ApplicationContext private val context: Context,
    private val userData: UserDataRepository,
    private val settings: SettingsStore,
    private val library: LibraryRepository,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val _queue = MutableStateFlow(QueueState())
    val queue: StateFlow<QueueState> = _queue.asStateFlow()
    private val _sleepRemaining = MutableStateFlow<Long?>(null)
    val sleepRemaining: StateFlow<Long?> = _sleepRemaining.asStateFlow()
    private var sleepJob: Job? = null
    private var fadeJob: Job? = null
    private val snapshotTick = MutableStateFlow(0)
    /** Bumped on seeks / track changes so the position flow re-reads even while paused. */
    private val positionTick = MutableStateFlow(0)
    private var restoreStarted = false
    @Volatile private var restoreDone = false


    private val _state = MutableStateFlow(PlaybackUiState())
    val state: StateFlow<PlaybackUiState> = _state.asStateFlow()

    private var controller: MediaController? = null
    private val pending = ArrayDeque<(MediaController) -> Unit>()
    private var connecting = false
    private var connectAttempts = 0

    /** If the service dies or is killed, drop the dead handle and reconnect with backoff instead of going silent. */
    private val controllerListener = object : MediaController.Listener {
        override fun onDisconnected(controller: MediaController) {
            Log.w(TAG, "MediaController disconnected; reconnecting")
            this@PlayerController.controller = null
            _state.value = _state.value.copy(connected = false)
            scheduleReconnect()
        }
    }

    private val listener = object : Player.Listener {
        override fun onEvents(player: Player, events: Player.Events) {
            publish(player)
            if (events.containsAny(Player.EVENT_TIMELINE_CHANGED, Player.EVENT_MEDIA_ITEM_TRANSITION)) { publishQueue(player); snapshotTick.value++ }
            if (events.contains(Player.EVENT_IS_PLAYING_CHANGED) && !player.isPlaying) snapshotTick.value++ // remember where we paused
            if (events.containsAny(Player.EVENT_POSITION_DISCONTINUITY, Player.EVENT_MEDIA_ITEM_TRANSITION, Player.EVENT_TIMELINE_CHANGED)) positionTick.value++
        }
        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            mediaItem?.mediaId?.toLongOrNull()?.let { id -> scope.launch { runCatching { userData.recordPlay(id) } } }
        }
        override fun onPlayerError(error: PlaybackException) {
            _state.value = _state.value.copy(error = when (error.errorCode) {
                PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED, PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT ->
                    "Network problem — check your connection and try again."
                PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS -> "The server refused this stream."
                PlaybackException.ERROR_CODE_IO_FILE_NOT_FOUND, PlaybackException.ERROR_CODE_IO_NO_PERMISSION -> "This file is no longer available."
                PlaybackException.ERROR_CODE_DECODER_INIT_FAILED, PlaybackException.ERROR_CODE_DECODING_FAILED,
                PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED, PlaybackException.ERROR_CODE_PARSING_MANIFEST_MALFORMED ->
                    "This audio format isn't supported on this device."
                else -> "This file can't be played (${error.errorCodeName})."
            })
            controller?.let { c -> if (c.hasNextMediaItem()) { c.seekToNextMediaItem(); c.prepare() } }
        }
    }

    init {
        connect()
        scope.launch { snapshotTick.collectLatest { delay(1_000); saveSnapshot() } }
    }

    private suspend fun saveSnapshot() {
        val c = controller ?: return
        if (c.mediaItemCount == 0) { if (restoreDone) settings.saveQueue(QueueSnapshot.EMPTY); return }
        val ids = List(c.mediaItemCount) { c.getMediaItemAt(it).mediaId.toLongOrNull() }
        if (ids.any { it == null }) return // contains a stream/non-local item: keep the last local snapshot
        settings.saveQueue(QueueSnapshot(ids.filterNotNull(), c.currentMediaItemIndex, c.currentPosition).normalized())
    }

    /**
     * Puts the last local queue back (paused, at the saved position) once the library is loaded.
     * Files deleted since are dropped; never auto-plays. Honors the "resume last queue" setting.
     */
    fun restoreQueueIfNeeded() {
        if (restoreStarted || library.tracks.value == null) return
        restoreStarted = true
        scope.launch {
            try {
                if (!settings.resumeQueue.first()) return@launch
                val snap = settings.loadQueue()
                if (snap.ids.isEmpty()) return@launch
                val byId = library.tracks.value.orEmpty().associateBy { it.id }
                val mapped = snap.ids.map { byId[it] }
                val present = mapped.filterNotNull()
                if (present.isEmpty()) return@launch
                val index = mapped.take(snap.index).count { it != null }.coerceAtMost(present.lastIndex)
                val position = if (mapped.getOrNull(snap.index) != null) snap.positionMs else 0L
                withController { c ->
                    if (c.mediaItemCount == 0) { c.setMediaItems(present.map { it.toMediaItem() }, index, position); c.prepare() }
                }
            } finally { restoreDone = true }
        }
    }

    private fun connect() {
        if (connecting || controller != null) return
        connecting = true
        val token = SessionToken(context, ComponentName(context, RxPlaybackService::class.java))
        val future = MediaController.Builder(context, token).setListener(controllerListener).buildAsync()
        future.addListener({
            connecting = false
            val c = try { future.get() } catch (e: Exception) {
                Log.e(TAG, "MediaController connect failed", e)
                if (connectAttempts >= MAX_CONNECT_ATTEMPTS) pending.clear() else scheduleReconnect()
                return@addListener
            }
            connectAttempts = 0
            controller = c
            c.addListener(listener)
            publish(c); publishQueue(c)
            while (pending.isNotEmpty()) pending.removeFirst()(c)
        }, ContextCompat.getMainExecutor(context))
    }

    private fun scheduleReconnect() {
        val wait = (500L shl connectAttempts.coerceAtMost(5)).coerceAtMost(15_000L) // 0.5 s … 15 s
        connectAttempts++
        scope.launch { delay(wait); connect() }
    }

    private fun withController(block: (MediaController) -> Unit) {
        val c = controller
        if (c != null) { block(c); return }
        if (pending.size >= MAX_PENDING) pending.removeFirst() // never let commands pile up forever while disconnected
        pending.addLast(block)
    }

    private fun publishQueue(p: Player) {
        _queue.value = QueueState(
            items = List(p.mediaItemCount) { i ->
                val m = p.getMediaItemAt(i)
                QueueItem(m.mediaId, m.mediaMetadata.title?.toString().orEmpty(), m.mediaMetadata.artist?.toString().orEmpty(), m.mediaMetadata.artworkUri)
            },
            currentIndex = p.currentMediaItemIndex,
        )
    }

    private fun publish(p: Player) {
        val md = p.mediaMetadata
        _state.value = _state.value.copy(
            connected = true,
            hasMedia = p.mediaItemCount > 0,
            mediaId = p.currentMediaItem?.mediaId,
            title = md.title?.toString().orEmpty(),
            artist = md.artist?.toString().orEmpty(),
            artworkUri = md.artworkUri,
            isPlaying = p.isPlaying,
            isBuffering = p.playbackState == Player.STATE_BUFFERING,
            durationMs = p.duration.coerceAtLeast(0L),
            shuffle = p.shuffleModeEnabled,
            repeatMode = p.repeatMode,
            speed = p.playbackParameters.speed,
            error = if (p.playerError == null) null else _state.value.error,
        )
    }

    /** Position ticks only while playing, in its own flow so the rest of the UI doesn't recompose. */
    @OptIn(ExperimentalCoroutinesApi::class)
    val position: Flow<Long> = combine(state.map { it.isPlaying }.distinctUntilChanged(), positionTick) { playing, _ -> playing }.flatMapLatest { playing ->
        flow {
            emit(controller?.currentPosition ?: 0L)
            while (playing) { delay(500); emit(controller?.currentPosition ?: 0L) }
        }
    }

    // ---- commands ----
    fun playTracks(tracks: List<Track>, startIndex: Int) = withController { c ->
        if (ScheduleRuntime.active.getAndSet(-1L) != -1L) { c.repeatMode = Player.REPEAT_MODE_OFF; c.shuffleModeEnabled = false }
        fadeJob?.cancel(); if (_sleepRemaining.value == null) c.volume = 1f
        c.setMediaItems(tracks.map { it.toMediaItem() }, startIndex.coerceIn(0, tracks.lastIndex), 0L)
        c.prepare(); c.play()
    }

    fun togglePlayPause() = withController { if (it.isPlaying) it.pause() else { if (it.playbackState == Player.STATE_ENDED) it.seekTo(0); it.play() } }
    fun next() = withController { if (it.hasNextMediaItem()) it.seekToNextMediaItem() }
    fun previous() = withController { it.seekToPrevious() }
    fun seekTo(ms: Long) = withController { it.seekTo(ms) }
    fun toggleShuffle() = withController { it.shuffleModeEnabled = !it.shuffleModeEnabled }
    fun cycleRepeat() = withController {
        it.repeatMode = when (it.repeatMode) {
            Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
            Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
            else -> Player.REPEAT_MODE_OFF
        }
    }
    fun setSpeed(speed: Float) = withController { it.setPlaybackSpeed(speed) }
    // ---- scheduled playback ----
    /** Replaces the current session with the scheduled track; fades in from startVolume if requested. */
    fun playScheduled(tracks: List<Track>, s: ScheduleEntity) {
        cancelSleepTimer(); fadeJob?.cancel()
        ScheduleRuntime.active.set(s.id)
        val startVol = if (s.fadeInSec > 0) s.startVolume.coerceIn(0f, 1f) else 1f
        withController { c ->
            c.volume = startVol
            c.repeatMode = if (!s.repeatTrack) Player.REPEAT_MODE_OFF else if (tracks.size == 1) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_ALL
            c.shuffleModeEnabled = s.shufflePlaylist // set before items so the first track follows shuffle order
            c.setMediaItems(tracks.map { it.toMediaItem() }); c.prepare(); c.play()
        }
        if (s.fadeInSec > 0) fadeJob = scope.launch {
            val total = s.fadeInSec * 1000L
            var t = 0L
            while (t < total) { delay(250); t += 250; controller?.volume = startVol + (1f - startVol) * (t.toFloat() / total).coerceAtMost(1f) }
            controller?.volume = 1f
        }
    }

    fun stopScheduled(id: Long) {
        if (!ScheduleRuntime.active.compareAndSet(id, -1L)) return
        fadeJob?.cancel()
        withController { it.pause(); it.volume = 1f; it.repeatMode = Player.REPEAT_MODE_OFF; it.shuffleModeEnabled = false }
    }

    /** Plays a single arbitrary URI (picked document or direct HTTPS stream). mediaId must not be a numeric library id. */
    fun playUri(uri: Uri, mediaId: String, title: String, artist: String) = withController { c ->
        if (ScheduleRuntime.active.getAndSet(-1L) != -1L) { c.repeatMode = Player.REPEAT_MODE_OFF; c.shuffleModeEnabled = false }
        fadeJob?.cancel(); if (_sleepRemaining.value == null) c.volume = 1f
        c.setMediaItem(
            MediaItem.Builder().setMediaId(mediaId).setUri(uri)
                .setMediaMetadata(MediaMetadata.Builder().setTitle(title).setArtist(artist).setIsPlayable(true).build()).build()
        )
        c.prepare(); c.play()
    }

    /**
     * Release media-session ownership before opening a visible embedded video.
     * A simple pause would leave the last local track in the session and let the
     * notification, Bluetooth buttons or Quick Settings resume the wrong source.
     */
    fun relinquishForExternalVideo() {
        cancelSleepTimer()
        fadeJob?.cancel()
        ScheduleRuntime.active.set(-1L)
        withController { c ->
            c.stop()
            c.clearMediaItems()
            c.volume = 1f
        }
    }

    fun retry() = withController { it.prepare(); it.play() }
    fun pause() = withController { it.pause() }

    fun addToQueue(track: Track) = withController { c ->
        c.addMediaItem(track.toMediaItem())
        if (c.playbackState == Player.STATE_IDLE) c.prepare()
    }

    /** Appends many tracks (multi-select); starts preparing if nothing was loaded. */
    fun addAllToQueue(tracks: List<Track>) = withController { c ->
        if (tracks.isEmpty()) return@withController
        c.addMediaItems(tracks.map { it.toMediaItem() })
        if (c.playbackState == Player.STATE_IDLE) c.prepare()
    }

    /** Inserts right after the current item so it plays next; behaves like "add" when the queue is empty. */
    fun playNext(tracks: List<Track>) = withController { c ->
        if (tracks.isEmpty()) return@withController
        val items = tracks.map { it.toMediaItem() }
        if (c.mediaItemCount == 0) { c.setMediaItems(items); c.prepare() }
        else c.addMediaItems((c.currentMediaItemIndex + 1).coerceAtMost(c.mediaItemCount), items)
    }

    // ---- queue ----
    fun playQueueIndex(i: Int) = withController { if (i in 0 until it.mediaItemCount) { it.seekTo(i, 0L); it.play() } }
    fun removeQueueItem(i: Int) = withController { if (i in 0 until it.mediaItemCount) it.removeMediaItem(i) }
    fun moveQueueItem(from: Int, to: Int) = withController {
        if (from in 0 until it.mediaItemCount && to in 0 until it.mediaItemCount) it.moveMediaItem(from, to)
    }
    fun clearQueue() = withController { it.stop(); it.clearMediaItems() }

    /** Ends the playback session: stops audio, clears the queue, cancels the sleep timer and any fade. */
    fun stopPlayback() {
        cancelSleepTimer(); fadeJob?.cancel()
        withController { c ->
            if (ScheduleRuntime.active.getAndSet(-1L) != -1L) { c.repeatMode = Player.REPEAT_MODE_OFF; c.shuffleModeEnabled = false }
            c.stop(); c.clearMediaItems(); c.volume = 1f
        }
    }

    // ---- sleep timer (pause + optional 10s fade-out) ----
    fun startSleepTimer(minutes: Int, fade: Boolean) {
        if (minutes <= 0) return
        cancelSleepTimer()
        sleepJob = scope.launch {
            var left = minutes * 60_000L
            while (left > 0) {
                _sleepRemaining.value = left
                if (fade) controller?.volume = fadeVolume(left)
                delay(1_000); left -= 1_000
            }
            controller?.pause(); controller?.volume = 1f
            _sleepRemaining.value = null
        }
    }
    fun cancelSleepTimer() {
        sleepJob?.cancel(); sleepJob = null
        controller?.volume = 1f
        _sleepRemaining.value = null
    }

    fun clearError() { _state.value = _state.value.copy(error = null) }

    private fun Track.toMediaItem(): MediaItem = MediaItem.Builder()
        .setMediaId(id.toString())
        .setUri(uri)
        .setMediaMetadata(
            MediaMetadata.Builder().setTitle(title).setArtist(artist).setAlbumTitle(album)
                .setArtworkUri(artworkUri).setIsPlayable(true).build()
        ).build()

    private companion object { const val TAG = "PlayerController"; const val MAX_CONNECT_ATTEMPTS = 8; const val MAX_PENDING = 64 }
}
