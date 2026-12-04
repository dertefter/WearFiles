package com.dertefter.wearable.music.presentation

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.net.toUri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dertefter.wearable.data.model.MusicTrack
import com.dertefter.wearable.data.model.PlaybackState
import com.dertefter.wearable.data.model.RepeatMode
import com.dertefter.wearable.data.repository.MusicPlayer
import com.dertefter.wearable.navigation.Navigator
import com.dertefter.wearable.navigation.Routes
import com.dertefter.wearable.music.presentation.content.PermissionDialogState
import com.dertefter.wearable.music.presentation.content.UiState
import com.dertefter.wearable.music.usecase.CheckPermissionsUseCase
import com.dertefter.wearable.music.usecase.GetMusicUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class MusicViewModel @Inject constructor(
    private val getMusicUseCase: GetMusicUseCase,
    private val checkPermissionsUseCase: CheckPermissionsUseCase,
    private val musicPlayer: MusicPlayer,
    private val navigator: Navigator
) : ViewModel() {

    var state by mutableStateOf<UiState>(UiState.Loading)
        private set

    var permissionDialogState by mutableStateOf(PermissionDialogState.HIDE)
        private set

    val playbackState: StateFlow<PlaybackState> = musicPlayer.playbackState

    fun playSingleTrack(uriString: String) {
        val uri = uriString.toUri()
        val track = MusicTrack(
            id = uri.hashCode().toLong(),
            uri = uri,
            title = uri.lastPathSegment ?: "Audio File"
        )
        musicPlayer.play(track, listOf(track))
    }

    fun onEvent(event: Event) {
        when (event) {
            is Event.OnNavigateBack -> {
                navigator.navigateUp()
            }
            is Event.OnMediaClick -> {
                val successState = state as? UiState.Success ?: return
                val allTracks = successState.musicItems.map { item ->
                    MusicTrack(
                        id = item.id,
                        uri = item.uri,
                        title = item.displayName,
                        artist = item.artist,
                        durationMs = item.durationMs
                    )
                }
                val clickedTrack = allTracks.find { it.id == event.item.id } ?: return
                musicPlayer.play(clickedTrack, allTracks)
                navigator.navigate(Routes.Player)
            }
            is Event.OnOpenPlayer -> {
                navigator.navigate(Routes.Player)
            }
            is Event.OnTogglePlayPause -> {
                musicPlayer.togglePlayPause()
            }
            is Event.OnSkipToNext -> {
                musicPlayer.skipToNext()
            }
            is Event.OnSkipToPrevious -> {
                musicPlayer.skipToPrevious()
            }
            is Event.OnSeekTo -> {
                musicPlayer.seekTo(event.positionMs)
            }
            is Event.OnToggleShuffle -> {
                musicPlayer.toggleShuffleMode()
            }
            is Event.OnToggleRepeat -> {
                val current = playbackState.value.repeatMode
                val next = when (current) {
                    RepeatMode.OFF -> RepeatMode.ALL
                    RepeatMode.ALL -> RepeatMode.ONE
                    RepeatMode.ONE -> RepeatMode.OFF
                }
                musicPlayer.setRepeatMode(next)
            }
            is Event.OnSelectTrack -> {
                musicPlayer.play(event.track, playbackState.value.playlist)
            }
            is Event.OnLoad -> {
                val hasPermissions = checkPermissionsUseCase()
                if (hasPermissions) {
                    permissionDialogState = PermissionDialogState.HIDE
                    loadMedia()
                } else {
                    permissionDialogState = PermissionDialogState.SHOW
                }
            }
        }
    }

    private fun loadMedia() {
        viewModelScope.launch {
            state = UiState.Loading
            getMusicUseCase()
                .onSuccess { list ->
                    state = UiState.Success(musicItems = list)
                }
                .onFailure { e ->
                    state = UiState.Failed(e)
                }
        }
    }
}
