package com.dertefter.wearable.data.model

data class PlaybackState(
    val currentTrack: MusicTrack? = null,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val currentPositionMs: Long = 0L,
    val durationMs: Long = 0L,
    val repeatMode: RepeatMode = RepeatMode.OFF,
    val shuffleMode: Boolean = false,
    val playlist: List<MusicTrack> = emptyList(),
    val errorMessage: String? = null
) {
    val hasNextTrack: Boolean
        get() {
            if (playlist.isEmpty() || currentTrack == null) return false
            val index = playlist.indexOfFirst { it.id == currentTrack.id }
            return index != -1 && index < playlist.size - 1
        }

    val hasPreviousTrack: Boolean
        get() {
            if (playlist.isEmpty() || currentTrack == null) return false
            val index = playlist.indexOfFirst { it.id == currentTrack.id }
            return index > 0 || currentPositionMs > 3000L
        }
}
