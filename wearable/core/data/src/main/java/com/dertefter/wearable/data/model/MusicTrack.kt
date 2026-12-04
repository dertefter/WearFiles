package com.dertefter.wearable.data.model

import android.net.Uri

data class MusicTrack(
    val id: Long,
    val uri: Uri,
    val title: String,
    val artist: String? = null,
    val durationMs: Long = 0L,
    val albumArtUri: Uri? = null
)
