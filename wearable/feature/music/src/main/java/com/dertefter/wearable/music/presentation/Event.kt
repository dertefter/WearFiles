package com.dertefter.wearable.music.presentation

import com.dertefter.wearable.data.model.MusicTrack
import com.dertefter.wearable.music.data.MusicItem

sealed class Event {
    object OnLoad : Event()
    object OnNavigateBack : Event()
    data class OnMediaClick(val item: MusicItem) : Event()
    object OnOpenPlayer : Event()
    object OnTogglePlayPause : Event()
    object OnSkipToNext : Event()
    object OnSkipToPrevious : Event()
    data class OnSeekTo(val positionMs: Long) : Event()
    object OnToggleShuffle : Event()
    object OnToggleRepeat : Event()
    data class OnSelectTrack(val track: MusicTrack) : Event()
}
