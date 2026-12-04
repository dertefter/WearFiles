package com.dertefter.wearable.music

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import com.dertefter.wearable.music.presentation.Event
import com.dertefter.wearable.music.presentation.MusicViewModel
import com.dertefter.wearable.music.presentation.MusicScreen

@Composable
fun MusicRoute(
    viewModel: MusicViewModel = hiltViewModel(),
) {
    val uiState = viewModel.state
    val dialogState = viewModel.permissionDialogState
    val playbackState by viewModel.playbackState.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) {
        viewModel.onEvent(Event.OnLoad)
    }

    MusicScreen(
        uiState = uiState,
        dialogState = dialogState,
        playbackState = playbackState,
        onEvent = { event ->
            viewModel.onEvent(event)
        },
    )
}
