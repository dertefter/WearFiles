package com.dertefter.wearable.delete.presentation

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import com.dertefter.wearable.delete.presentation.content.ContentFailed
import com.dertefter.wearable.delete.presentation.content.ContentSuccess
import com.dertefter.wearable.design.components.basic_screens.ContentLoadingDefaultScreen
import com.dertefter.wearable.design.theme.WearFilesTheme

@Composable
fun DeleteScreen(
    uiState: UiState,
    onEvent: (Event) -> Unit,
) {
    when(uiState){
        is UiState.Failed -> {
            ContentFailed(onEvent)
        }
        is UiState.Loading -> ContentLoadingDefaultScreen()
        is UiState.Success -> {
            ContentSuccess(
                paths = uiState.paths,
                onEvent = onEvent,
            )
        }
    }
}

@Preview(name = "Delete Screen Success - Small Round", device = "id:wearos_small_round", showBackground = true)
@Preview(name = "Delete Screen Success - Large Round", device = "id:wearos_large_round", showBackground = true)
@Composable
fun DeleteScreenSuccessPreview() {
    WearFilesTheme {
        DeleteScreen(
            uiState = UiState.Success(paths = listOf("/storage/emulated/0/Download/file.txt")),
            onEvent = {}
        )
    }
}

@Preview(name = "Delete Screen Failed - Small Round", device = "id:wearos_small_round", showBackground = true)
@Composable
fun DeleteScreenFailedPreview() {
    WearFilesTheme {
        DeleteScreen(
            uiState = UiState.Failed(Exception("Failed to delete file")),
            onEvent = {}
        )
    }
}

@Preview(name = "Delete Screen Loading - Small Round", device = "id:wearos_small_round", showBackground = true)
@Composable
fun DeleteScreenLoadingPreview() {
    WearFilesTheme {
        DeleteScreen(
            uiState = UiState.Loading,
            onEvent = {}
        )
    }
}

