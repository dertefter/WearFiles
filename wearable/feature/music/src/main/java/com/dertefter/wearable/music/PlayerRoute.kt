package com.dertefter.wearable.music

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dertefter.wearable.music.presentation.Event
import com.dertefter.wearable.music.presentation.MusicViewModel
import com.dertefter.wearable.music.presentation.PlayerScreen

@Composable
fun PlayerRoute(
    uriString: String? = null,
    viewModel: MusicViewModel = hiltViewModel(),
) {
    val playbackState by viewModel.playbackState.collectAsStateWithLifecycle()

    LaunchedEffect(uriString) {
        if (!uriString.isNullOrBlank()) {
            viewModel.playSingleTrack(uriString)
        }
    }

    PlayerScreen(
        playbackState = playbackState,
        onTogglePlayPause = { viewModel.onEvent(Event.OnTogglePlayPause) },
        onSkipToNext = { viewModel.onEvent(Event.OnSkipToNext) },
        onSkipToPrevious = { viewModel.onEvent(Event.OnSkipToPrevious) },
        onSeekTo = { pos -> viewModel.onEvent(Event.OnSeekTo(pos)) },
        onToggleShuffle = { viewModel.onEvent(Event.OnToggleShuffle) },
        onToggleRepeat = { viewModel.onEvent(Event.OnToggleRepeat) },
        onTrackClick = { track -> viewModel.onEvent(Event.OnSelectTrack(track)) }
    )
}
