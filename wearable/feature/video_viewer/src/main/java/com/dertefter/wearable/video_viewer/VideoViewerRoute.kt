package com.dertefter.wearable.video_viewer

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import com.dertefter.wearable.video_viewer.presentation.VideoViewerScreen
import com.dertefter.wearable.video_viewer.presentation.VideoViewerViewModel

@Composable
fun VideoViewerRoute(
    uriString: String,
) {

    val viewModel: VideoViewerViewModel = hiltViewModel()

    val uiState = viewModel.state


    LaunchedEffect(uriString) {
        viewModel.setUriString(uriString)
    }

    VideoViewerScreen(
        uiState = uiState
    )

}