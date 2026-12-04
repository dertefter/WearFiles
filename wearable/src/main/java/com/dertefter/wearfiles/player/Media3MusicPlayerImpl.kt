package com.dertefter.wearfiles.player

import android.content.ComponentName
import android.content.Context
import androidx.core.net.toUri
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.Timeline
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.dertefter.wearable.data.model.MusicTrack
import com.dertefter.wearable.data.model.PlaybackState
import com.dertefter.wearable.data.model.RepeatMode
import com.dertefter.wearable.data.repository.MusicPlayer
import com.google.common.util.concurrent.MoreExecutors
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.time.Duration.Companion.milliseconds

@Singleton
class Media3MusicPlayerImpl @Inject constructor(
    @ApplicationContext context: Context
) : MusicPlayer {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val _playbackState = MutableStateFlow(PlaybackState())
    override val playbackState: StateFlow<PlaybackState> = _playbackState.asStateFlow()

    private var mediaController: MediaController? = null
    private var playlistTracks: List<MusicTrack> = emptyList()
    private var pendingPlayData: Pair<MusicTrack, List<MusicTrack>>? = null

    init {
        val sessionToken = SessionToken(context, ComponentName(context, com.dertefter.wearfiles.service.PlaybackService::class.java))
        val controllerFuture = MediaController.Builder(context, sessionToken).buildAsync()
        controllerFuture.addListener({
            try {
                mediaController = controllerFuture.get().also { controller ->
                    controller.addListener(object : Player.Listener {
                        override fun onPlaybackStateChanged(playbackState: Int) {
                            updateStateFromController(controller)
                        }

                        override fun onIsPlayingChanged(isPlaying: Boolean) {
                            updateStateFromController(controller)
                        }

                        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                            updateStateFromController(controller)
                        }

                        override fun onTimelineChanged(timeline: Timeline, reason: Int) {
                            updateStateFromController(controller)
                        }

                        override fun onRepeatModeChanged(repeatMode: Int) {
                            updateStateFromController(controller)
                        }

                        override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) {
                            updateStateFromController(controller)
                        }
                    })
                    updateStateFromController(controller)
                    pendingPlayData?.let { (track, list) ->
                        playInternal(controller, track, list)
                        pendingPlayData = null
                    }
                }
            } catch (_: Exception) {
            }
        }, MoreExecutors.directExecutor())

        // Periodically update position and duration whenever player is active
        scope.launch {
            while (isActive) {
                mediaController?.let { controller ->
                    if (controller.playbackState != Player.STATE_IDLE) {
                        val controllerDuration = controller.duration.let { if (it == C.TIME_UNSET || it < 0) 0L else it }
                        val position = controller.currentPosition.let { if (it == C.TIME_UNSET || it < 0) 0L else it }

                        val currentMediaItem = controller.currentMediaItem
                        val foundTrack = currentMediaItem?.let { item ->
                            playlistTracks.find { it.uri.toString() == item.mediaId }
                        }
                        val duration = if (controllerDuration > 0L) {
                            controllerDuration
                        } else {
                            foundTrack?.durationMs ?: 0L
                        }

                        val repeatMode = when (controller.repeatMode) {
                            Player.REPEAT_MODE_ONE -> RepeatMode.ONE
                            Player.REPEAT_MODE_ALL -> RepeatMode.ALL
                            else -> RepeatMode.OFF
                        }
                        val shuffleMode = controller.shuffleModeEnabled

                        _playbackState.update {
                            it.copy(
                                isPlaying = controller.isPlaying,
                                currentPositionMs = position,
                                durationMs = duration,
                                repeatMode = repeatMode,
                                shuffleMode = shuffleMode
                            )
                        }
                    }
                }
                delay(500.milliseconds)
            }
        }
    }

    private fun updateStateFromController(controller: MediaController) {
        val currentMediaItem = controller.currentMediaItem
        val controllerDuration = controller.duration.let { if (it == C.TIME_UNSET || it < 0) 0L else it }
        val position = controller.currentPosition.let { if (it == C.TIME_UNSET || it < 0) 0L else it }

        val foundTrack = currentMediaItem?.let { item ->
            playlistTracks.find { it.uri.toString() == item.mediaId }
        }

        val duration = if (controllerDuration > 0L) {
            controllerDuration
        } else {
            foundTrack?.durationMs ?: 0L
        }

        val currentTrack = foundTrack?.copy(durationMs = duration)
            ?: if (currentMediaItem != null) {
                MusicTrack(
                    id = currentMediaItem.mediaId.toLongOrNull() ?: 0L,
                    uri = currentMediaItem.mediaId.toUri(),
                    title = currentMediaItem.mediaMetadata.title?.toString() ?: "Unknown",
                    artist = currentMediaItem.mediaMetadata.artist?.toString(),
                    durationMs = duration
                )
            } else {
                null
            }

        val repeatMode = when (controller.repeatMode) {
            Player.REPEAT_MODE_ONE -> RepeatMode.ONE
            Player.REPEAT_MODE_ALL -> RepeatMode.ALL
            else -> RepeatMode.OFF
        }
        val shuffleMode = controller.shuffleModeEnabled

        _playbackState.update {
            it.copy(
                currentTrack = currentTrack,
                isPlaying = controller.isPlaying,
                isBuffering = controller.playbackState == Player.STATE_BUFFERING,
                currentPositionMs = position,
                durationMs = duration,
                repeatMode = repeatMode,
                shuffleMode = shuffleMode,
                playlist = playlistTracks
            )
        }
    }

    override fun play(track: MusicTrack, playlist: List<MusicTrack>) {
        playlistTracks = playlist.ifEmpty { listOf(track) }
        val controller = mediaController
        if (controller != null) {
            playInternal(controller, track, playlistTracks)
        } else {
            pendingPlayData = Pair(track, playlistTracks)
        }
    }

    private fun playInternal(controller: MediaController, track: MusicTrack, playlist: List<MusicTrack>) {
        controller.clearMediaItems()
        val mediaItems = playlist.map { t ->
            MediaItem.Builder()
                .setMediaId(t.uri.toString())
                .setUri(t.uri)
                .setMediaMetadata(
                    androidx.media3.common.MediaMetadata.Builder()
                        .setTitle(t.title)
                        .setArtist(t.artist)
                        .build()
                )
                .build()
        }
        val startIndex = playlist.indexOfFirst { it.id == track.id }.coerceAtLeast(0)
        controller.setMediaItems(mediaItems, startIndex, 0L)
        controller.prepare()
        controller.play()
        updateStateFromController(controller)
    }

    override fun pause() {
        mediaController?.pause()
        mediaController?.let { updateStateFromController(it) }
    }

    override fun resume() {
        mediaController?.play()
        mediaController?.let { updateStateFromController(it) }
    }

    override fun togglePlayPause() {
        mediaController?.let { controller ->
            if (controller.isPlaying) {
                controller.pause()
            } else {
                if (controller.playbackState == Player.STATE_IDLE) {
                    controller.prepare()
                }
                controller.play()
            }
            updateStateFromController(controller)
        }
    }

    override fun seekTo(positionMs: Long) {
        mediaController?.seekTo(positionMs)
    }

    override fun skipToNext() {
        mediaController?.seekToNext()
        mediaController?.let { updateStateFromController(it) }
    }

    override fun skipToPrevious() {
        mediaController?.seekToPrevious()
        mediaController?.let { updateStateFromController(it) }
    }

    override fun setRepeatMode(repeatMode: RepeatMode) {
        mediaController?.let { controller ->
            controller.repeatMode = when (repeatMode) {
                RepeatMode.OFF -> Player.REPEAT_MODE_OFF
                RepeatMode.ONE -> Player.REPEAT_MODE_ONE
                RepeatMode.ALL -> Player.REPEAT_MODE_ALL
            }
            updateStateFromController(controller)
        }
    }

    override fun toggleShuffleMode() {
        mediaController?.let { controller ->
            controller.shuffleModeEnabled = !controller.shuffleModeEnabled
            updateStateFromController(controller)
        }
    }

    override fun stop() {
        mediaController?.stop()
        _playbackState.update { PlaybackState() }
    }
}
