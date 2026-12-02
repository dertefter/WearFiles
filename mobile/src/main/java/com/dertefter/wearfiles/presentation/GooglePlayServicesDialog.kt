package com.dertefter.wearfiles.presentation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import com.dertefter.wearfiles.R
import com.dertefter.wearfiles.ui.theme.WearFilesTheme

@Composable
fun GooglePlayServicesDialog(
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(text = stringResource(R.string.google_play_services_error_title))
        },
        text = {
            Text(text = stringResource(R.string.google_play_services_error_message))
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(text = stringResource(R.string.google_play_services_error_dismiss))
            }
        }
    )
}

@Preview
@Composable
private fun GooglePlayServicesDialogPreview() {
    WearFilesTheme {
        Box(modifier = Modifier.fillMaxSize()) {
            GooglePlayServicesDialog(
                onDismiss = {}
            )
        }
    }
}
