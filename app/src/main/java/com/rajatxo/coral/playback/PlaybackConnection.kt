package com.rajatxo.coral.playback

import android.content.ComponentName
import android.content.Context
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
import com.rajatxo.coral.domain.model.Song
import com.rajatxo.coral.service.CoralPlaybackService
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Loop / repeat mode for the queue. Cycles OFF -> ALL -> ONE. */
enum class LoopMode { OFF, ALL, ONE }

/**
 * ★ PlaybackConnection — manages the MediaController lifecycle and exposes
 * playback state as Compose-observable StateFlows.
 *
 * Singleton so all composables (MiniPlayer, FullPlayer, QuickPicksScreen)
 * share the same controller + state without passing it through params.
 *
 * Lifecycle:
 *   - connect(context) → builds MediaController via SessionToken
 *   - Controller listener updates StateFlows on every playback event
 *   - disconnect() → releases the controller (called from MainActivity.onDispose)
 *
 * Usage from composables:
 *   val playback = PlaybackConnection
 *   val isPlaying by playback.isPlaying.collectAsState()
 *   val currentSong by playback.currentSong.collectAsState()
 *   playback.playSong(song, allSongs)  // set queue + play
 */
object PlaybackConnection {

    private var controller: MediaController? = null
    private var controllerFuture: ListenableFuture<MediaController>? = null

    // ★ Compose-observable playback state
    private val _isPlaying = MutableStateFlow(false)
    val isPlaying: StateFlow<Boolean> = _isPlaying.asStateFlow()

    private val _currentSong = MutableStateFlow<Song?>(null)
    val currentSong: StateFlow<Song?> = _currentSong.asStateFlow()

    private val _positionMs = MutableStateFlow(0L)
    val positionMs: StateFlow<Long> = _positionMs.asStateFlow()

    private val _durationMs = MutableStateFlow(0L)
    val durationMs: StateFlow<Long> = _durationMs.asStateFlow()

    /** The full song list currently in the queue (for next/prev navigation). */
    private var queue: List<Song> = emptyList()

    /** Read-only snapshot of the current play queue (for the queue page). */
    val currentQueue: List<Song> get() = queue

    /** Bumped when the queue contents change so Compose can observe it. */
    private val _queueVersion = MutableStateFlow(0L)
    val queueVersion: StateFlow<Long> = _queueVersion.asStateFlow()

    /** Index of the currently-playing song in [currentQueue], or -1. */
    val currentIndex: Int get() = _currentSong.value?.let { song ->
        queue.indexOfFirst { it.id == song.id }
    } ?: -1

    // ── Loop / repeat ──
    private val _loopMode = MutableStateFlow(LoopMode.ALL)
    val loopMode: StateFlow<LoopMode> = _loopMode.asStateFlow()

    // ── Shuffle ──
    private val _shuffleEnabled = MutableStateFlow(false)
    val shuffleEnabled: StateFlow<Boolean> = _shuffleEnabled.asStateFlow()

    /**
     * Connect to the CoralPlaybackService and start observing playback state.
     * Call from MainActivity's LaunchedEffect.
     */
    fun connect(context: Context) {
        if (controller != null) return
        val token = SessionToken(context, ComponentName(context, CoralPlaybackService::class.java))
        controllerFuture = MediaController.Builder(context, token).buildAsync().also { future ->
            future.addListener({
                controller = future.get()
                controller?.repeatMode = _loopMode.value.toPlayerRepeatMode()
                controller?.shuffleModeEnabled = _shuffleEnabled.value
                controller?.addListener(object : Player.Listener {
                    override fun onIsPlayingChanged(playing: Boolean) {
                        _isPlaying.value = playing
                        lastDurationUpdateMs = 0L
                    }

                    override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) {
                        _shuffleEnabled.value = shuffleModeEnabled
                    }

                    override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                        val songId = mediaItem?.mediaId?.toLongOrNull()
                        _currentSong.value = queue.firstOrNull { it.id == songId }
                        _positionMs.value = 0L
                        _durationMs.value = 0L
                        lastDurationUpdateMs = 0L
                    }
                })
            }, Runnable::run)
        }
    }

    /**
     * Poll the controller for current position + duration.
     * Also accumulates play duration for Today's Top ranking.
     * Call from a LaunchedEffect every 200ms while playing.
     */
    fun pollPosition() {
        controller?.let { c ->
            val pos = c.currentPosition.coerceAtLeast(0L)
            val dur = c.duration.coerceAtLeast(0L)
            _positionMs.value = pos
            _durationMs.value = dur

            // ★ Accumulate play duration every second (for Today's Top ranking)
            //   Only count when actually playing (not paused/buffering)
            val song = _currentSong.value
            if (c.isPlaying && song != null) {
                val now = System.currentTimeMillis()
                if (lastDurationUpdateMs == 0L) {
                    lastDurationUpdateMs = now
                } else {
                    val delta = now - lastDurationUpdateMs
                    if (delta >= 1000L) {
                        val elapsed = (delta / 1000L).toInt().coerceIn(1, 600)
                        com.rajatxo.coral.data.prefs.PlaybackHistory.addPlayDuration(
                            song.id, song.artist, elapsed
                        )
                        com.rajatxo.coral.data.store.PlaybackStatsStore.addPlayedMs(
                            song.id, delta.coerceAtMost(600_000L)
                        )
                        lastDurationUpdateMs = now
                    }
                }
            } else {
                lastDurationUpdateMs = 0L
            }
        }
    }

    private var lastDurationUpdateMs = 0L

    /**
     * Play a song from a list. Sets the entire list as the queue, seeks to
     * the clicked song, and starts playback.
     *
     * Also records the song in PlaybackHistory (for Speed Dial "Last Played"
     * mode) and in dailyPlays (for Today's Top section).
     */
    fun playSong(song: Song, allSongs: List<Song>) {
        queue = allSongs
        _queueVersion.value = _queueVersion.value + 1L
        val controller = controller ?: return
        val mediaItems = allSongs.map { buildMediaItem(it) }
        val index = allSongs.indexOf(song).coerceAtLeast(0)
        controller.setMediaItems(mediaItems, index, 0)
        controller.prepare()
        controller.play()
        _currentSong.value = song

        // ★ Record in PlaybackHistory (for Speed Dial "Last Played" mode + Today's Top)
        com.rajatxo.coral.data.prefs.PlaybackHistory.recordPlayback(song.id, song.artist)
        com.rajatxo.coral.data.prefs.PlaybackHistory.recordDailyPlay(song.id, song.artist)
    }

    /**
     * Append a single song to the bottom of the current queue without
     * interrupting playback. If nothing is playing, it starts the song.
     */
    fun addToQueue(song: Song) {
        val controller = controller ?: return
        if (queue.isEmpty() && controller.mediaItemCount == 0) {
            playSong(song, listOf(song))
            return
        }
        queue = queue + song
        _queueVersion.value = _queueVersion.value + 1L
        controller.addMediaItem(buildMediaItem(song))
    }

    /**
     * Jump to a specific song in the CURRENT queue by index (used by the queue
     * page: tapping a row plays that song without rebuilding the queue).
     */
    fun playQueueItem(index: Int) {
        val controller = controller ?: return
        val q = queue
        if (index !in q.indices) return
        controller.seekToDefaultPosition(index)
        controller.prepare()
        controller.play()
        _currentSong.value = q[index]
        _positionMs.value = 0L
    }

    fun playPause() {
        val controller = controller ?: return
        if (controller.isPlaying) controller.pause() else controller.play()
    }

    /** Stop playback and clear the song so the mini player goes away. */
    fun stop() {
        controller?.stop()
        controller?.clearMediaItems()
        queue = emptyList()
        _queueVersion.value = _queueVersion.value + 1L
        _isPlaying.value = false
        _currentSong.value = null
        _positionMs.value = 0L
        _durationMs.value = 0L
        lastDurationUpdateMs = 0L
    }

    fun next() {
        controller?.seekToNextMediaItem()
    }

    fun prev() {
        controller?.seekToPreviousMediaItem()
    }

    fun seekTo(positionMs: Long) {
        controller?.seekTo(positionMs)
    }

    /** Loop button: OFF -> ALL -> ONE -> OFF. */
    fun cycleLoopMode() {
        val next = when (_loopMode.value) {
            LoopMode.OFF -> LoopMode.ALL
            LoopMode.ALL -> LoopMode.ONE
            LoopMode.ONE -> LoopMode.OFF
        }
        setLoopMode(next)
    }

    fun setLoopMode(mode: LoopMode) {
        _loopMode.value = mode
        controller?.repeatMode = mode.toPlayerRepeatMode()
    }

    fun toggleShuffle() {
        val next = !_shuffleEnabled.value
        _shuffleEnabled.value = next
        controller?.shuffleModeEnabled = next
    }

    private fun LoopMode.toPlayerRepeatMode(): Int = when (this) {
        LoopMode.OFF -> Player.REPEAT_MODE_OFF
        LoopMode.ALL -> Player.REPEAT_MODE_ALL
        LoopMode.ONE -> Player.REPEAT_MODE_ONE
    }

    private fun buildMediaItem(s: Song): MediaItem = MediaItem.Builder()
        .setUri(s.uri)
        .setMediaId(s.id.toString())
        .setMediaMetadata(
            MediaMetadata.Builder()
                .setTitle(s.title)
                .setArtist(s.artist)
                .setAlbumTitle(s.album)
                .setArtworkUri(s.albumArtUri)
                .build()
        )
        .build()

    /**
     * Release the controller. Call from MainActivity's DisposableEffect.
     */
    fun disconnect() {
        controllerFuture?.let { future ->
            if (!future.isDone) {
                future.cancel(true)
            }
        }
        controller?.release()
        controller = null
        controllerFuture = null
        _isPlaying.value = false
        _currentSong.value = null
    }
}
