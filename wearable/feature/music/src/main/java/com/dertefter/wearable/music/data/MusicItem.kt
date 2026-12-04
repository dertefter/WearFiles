package com.dertefter.wearable.music.data

import android.net.Uri

data class MusicItem(
    val id: Long,
    val uri: Uri,
    val displayName: String,
    val durationMs: Long = 0L,
    val artist: String? = null,
    val isCurrentInPlayer: Boolean = false,
    val isPaused: Boolean = false
)
