package com.dertefter.wearable.delete.presentation.content

import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.wear.compose.material3.FilledIconButton
import androidx.wear.compose.material3.FilledTonalIconButton
import androidx.wear.compose.material3.Icon
import androidx.wear.compose.material3.IconButtonDefaults
import androidx.wear.compose.material3.MaterialTheme
import com.dertefter.wearable.delete.presentation.Event
import com.dertefter.wearable.design.R
import com.dertefter.wearable.design.components.basic_screens.DialogDefaultScreen
import com.dertefter.wearable.design.icons.Icons
import com.dertefter.wearable.design.theme.WearFilesTheme

@Composable
fun ContentSuccess(
    paths: List<String>,
    onEvent: (Event) -> Unit,
) {

    DialogDefaultScreen(
        title = stringResource(R.string.delete_title),
        firstButton = {
            FilledTonalIconButton(
                onClick = {
                    onEvent(Event.OnNavigateBack)
                },
                modifier = Modifier.padding(4.dp)
            ) {
                Icon(
                    imageVector = Icons.ArrowBack,
                    contentDescription = null,
                )
            }
        },
        secondButton = {
            FilledIconButton(
                onClick = {
                    onEvent(Event.OnDelete(paths))
                },
                colors =  IconButtonDefaults.filledIconButtonColors(
                    contentColor = MaterialTheme.colorScheme.onError,
                    containerColor = MaterialTheme.colorScheme.error
                ),
                modifier = Modifier.padding(4.dp)
            ) {
                Icon(
                    imageVector = Icons.Delete,
                    contentDescription = null,
                )
            }
        }
    )


}

@Composable
@Preview(device = "id:wearos_small_round", showSystemUi = false, showBackground = true)
fun ContentFailedPreview(){
    WearFilesTheme {
        ContentSuccess(
            emptyList()
        ) {}
    }
}
