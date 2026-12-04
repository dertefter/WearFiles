package com.dertefter.wearable.music.presentation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.wear.compose.foundation.lazy.TransformingLazyColumn
import androidx.wear.compose.foundation.lazy.rememberTransformingLazyColumnState
import androidx.wear.compose.material3.FilledTonalIconButton
import androidx.wear.compose.material3.Icon
import androidx.wear.compose.material3.IconButtonDefaults
import androidx.wear.compose.material3.ListHeader
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.ScreenScaffold
import androidx.wear.compose.material3.SurfaceTransformation
import androidx.wear.compose.material3.Text
import androidx.wear.compose.material3.lazy.rememberTransformationSpec
import androidx.wear.compose.material3.lazy.transformedHeight
import androidx.compose.ui.res.stringResource
import com.dertefter.wearable.data.model.MusicTrack
import com.dertefter.wearable.data.model.PlaybackState
import com.dertefter.wearable.data.model.RepeatMode
import com.dertefter.wearable.design.R
import com.dertefter.wearable.design.components.common.rememberSafeRotaryScrollableBehavior
import com.dertefter.wearable.design.components.items.FileItem
import com.dertefter.wearable.design.components.items.FileItemType
import com.dertefter.wearable.design.icons.Icons
import com.dertefter.wearable.design.theme.WearFilesTheme
import com.google.android.horologist.compose.layout.ColumnItemType
import com.google.android.horologist.compose.layout.rememberResponsiveColumnPadding

@Composable
fun PlayerMenuContent(
    playbackState: PlaybackState,
    onToggleShuffle: () -> Unit,
    onToggleRepeat: () -> Unit,
    onTrackClick: (MusicTrack) -> Unit,
) {
    val columnState = rememberTransformingLazyColumnState()

    val contentPadding = rememberResponsiveColumnPadding(
        first = ColumnItemType.ListHeader,
        last = ColumnItemType.Button,
    )

    val transformationSpec = rememberTransformationSpec()

    ScreenScaffold(
        scrollState = columnState,
        contentPadding = contentPadding,
    ) { contentPadding ->

        TransformingLazyColumn(
            state = columnState,
            contentPadding = contentPadding,
            rotaryScrollableBehavior = rememberSafeRotaryScrollableBehavior(columnState)
        ) {

            item {
                ListHeader(
                    modifier = Modifier
                        .fillMaxWidth()
                        .transformedHeight(this, transformationSpec),
                    transformation = SurfaceTransformation(transformationSpec)
                ) {
                    Text(
                        text = stringResource(R.string.playback_options),
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FilledTonalIconButton(
                        onClick = onToggleShuffle,
                        colors = IconButtonDefaults.filledIconButtonColors(
                            containerColor = if (playbackState.shuffleMode) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHigh,
                            contentColor = if (playbackState.shuffleMode) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                        ),
                        modifier = Modifier.padding(horizontal = 4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Shuffle,
                            contentDescription = stringResource(R.string.shuffle)
                        )
                    }

                    val repeatIcon = when (playbackState.repeatMode) {
                        RepeatMode.ONE -> Icons.RepeatOnw
                        else -> Icons.Repeat
                    }
                    val isRepeatActive = playbackState.repeatMode != RepeatMode.OFF

                    FilledTonalIconButton(
                        onClick = onToggleRepeat,
                        colors = IconButtonDefaults.filledIconButtonColors(
                            containerColor = if (isRepeatActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHigh,
                            contentColor = if (isRepeatActive) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                        ),
                        modifier = Modifier.padding(horizontal = 4.dp)
                    ) {
                        Icon(
                            imageVector = repeatIcon,
                            contentDescription = stringResource(R.string.repeat)
                        )
                    }
                }
            }

            item {
                ListHeader(
                    modifier = Modifier
                        .fillMaxWidth()
                        .transformedHeight(this, transformationSpec),
                    transformation = SurfaceTransformation(transformationSpec)
                ) {
                    Text(
                        text = stringResource(R.string.queue_count, playbackState.playlist.size),
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            items(playbackState.playlist.size) { index ->
                val track = playbackState.playlist[index]
                val isCurrent = playbackState.currentTrack?.id == track.id
                FileItem(
                    transformationSpec = transformationSpec,
                    text = track.title,
                    thumbnailUrl = track.uri.toString(),
                    onClick = { onTrackClick(track) },
                    icon = Icons.Music,
                    type = if (isCurrent) FileItemType.PRIMARY else FileItemType.DEFAULT
                )
            }
        }
    }
}

@Preview(device = "id:wearos_small_round", showBackground = true)
@Composable
fun PlayerMenuContentPlayerMenuContentPreview() {
    WearFilesTheme {
        PlayerMenuContent(
            playbackState = PlaybackState(
                currentTrack = MusicTrack(1L, android.net.Uri.EMPTY, "Track 1", "Artist 1", 180000L),
                playlist = listOf(
                    MusicTrack(1L, android.net.Uri.EMPTY, "Track 1", "Artist 1", 180000L),
                    MusicTrack(2L, android.net.Uri.EMPTY, "Track 2", "Artist 2", 200000L)
                )
            ),
            onToggleShuffle = {},
            onToggleRepeat = {},
            onTrackClick = {}
        )
    }
}
