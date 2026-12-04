package com.dertefter.wearable.data.repository

import com.dertefter.wearable.data.model.MusicTrack
import com.dertefter.wearable.data.model.PlaybackState
import com.dertefter.wearable.data.model.RepeatMode
import kotlinx.coroutines.flow.StateFlow

interface MusicPlayer {
    val playbackState: StateFlow<PlaybackState>

    fun play(track: MusicTrack, playlist: List<MusicTrack> = listOf(track))
    fun pause()
    fun resume()
    fun togglePlayPause()
    fun seekTo(positionMs: Long)
    fun skipToNext()
    fun skipToPrevious()
    fun setRepeatMode(repeatMode: RepeatMode)
    fun toggleShuffleMode()
    fun stop()
}
