package com.dertefter.wearable.music.presentation

import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.wear.compose.material.dialog.Dialog
import androidx.wear.compose.material3.FilledIconButton
import androidx.wear.compose.material3.FilledTonalIconButton
import androidx.wear.compose.material3.Icon
import androidx.wear.compose.material3.IconButton
import androidx.wear.compose.material3.IconButtonDefaults
import androidx.wear.compose.material3.IconButtonShapes
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.ScreenScaffold
import androidx.wear.compose.material3.Text
import com.dertefter.wearable.data.model.MusicTrack
import com.dertefter.wearable.data.model.PlaybackState
import com.dertefter.wearable.design.R
import com.dertefter.wearable.design.components.items.ScrubbableCircularProgressIndicator
import com.dertefter.wearable.design.icons.Icons
import com.dertefter.wearable.design.theme.WearFilesTheme
import java.util.Locale

@Composable
fun PlayerScreen(
    modifier: Modifier = Modifier,
    playbackState: PlaybackState,
    onTogglePlayPause: () -> Unit,
    onSkipToNext: () -> Unit,
    onSkipToPrevious: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onToggleShuffle: () -> Unit = {},
    onToggleRepeat: () -> Unit = {},
    onTrackClick: (MusicTrack) -> Unit = {},

) {
    val isLargeScreen = LocalConfiguration.current.screenWidthDp >= 225
    val track = playbackState.currentTrack

    var showMenu by remember { mutableStateOf(false) }
    var isScrubbing by remember { mutableStateOf(false) }
    var scrubbingProgress by remember { mutableFloatStateOf(0f) }

    val totalDurationMs = playbackState.durationMs
    val currentPosMs = if (isScrubbing) {
        (scrubbingProgress * totalDurationMs).toLong()
    } else {
        playbackState.currentPositionMs
    }

    val t = if (totalDurationMs > 0) {
        if (isScrubbing) scrubbingProgress else (playbackState.currentPositionMs.toFloat() / totalDurationMs.toFloat())
    } else 0f

    Dialog(
        showDialog = showMenu,
        onDismissRequest = { showMenu = false }
    ) {
        PlayerMenuContent(
            playbackState = playbackState,
            onToggleShuffle = onToggleShuffle,
            onToggleRepeat = onToggleRepeat,
            onTrackClick = { clickedTrack ->
                showMenu = false
                onTrackClick(clickedTrack)
            }
        )
    }

    ScreenScaffold(
        modifier = modifier.fillMaxSize()
    ) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            ScrubbableCircularProgressIndicator(
                progress = t.coerceIn(0f, 1f),
                onProgressChange = { newProgress ->
                    isScrubbing = true
                    scrubbingProgress = newProgress
                },
                onProgressChangeFinished = { finalProgress ->
                    isScrubbing = false
                    if (totalDurationMs > 0) {
                        onSeekTo((finalProgress * totalDurationMs).toLong())
                    }
                },
                enabled = totalDurationMs > 0,
                modifier = Modifier.fillMaxSize(),
                strokeWidth = 6.dp,
                thumbRadius = 5.dp
            )

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = if (isLargeScreen) 20.dp else 14.dp, vertical = 12.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    IconButton(
                        onClick = { showMenu = true },
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            imageVector = Icons.MoreHorizontal,
                            contentDescription = stringResource(R.string.menu),
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }

                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                    ) {
                        Text(
                            text = track?.title ?: stringResource(R.string.nothing_here),
                            style = if (isLargeScreen) MaterialTheme.typography.titleMedium else MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            modifier = Modifier.basicMarquee()
                        )

                        val artistText = track?.artist?.takeIf { it.isNotBlank() && it != "<unknown>" }
                        if (artistText != null) {
                            Text(
                                text = artistText,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                                maxLines = 1
                            )
                        }
                        val currentStr = formatTimeMs(currentPosMs)
                        val durationStr = formatTimeMs(totalDurationMs)
                        Text(
                            text = "$currentStr / $durationStr",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isScrubbing) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary,
                            textAlign = TextAlign.Center
                        )
                    }

                    Row(
                        modifier = Modifier
                            .padding(bottom = 12.dp)
                            .padding(horizontal = 12.dp)
                            .fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        FilledTonalIconButton(
                            modifier = Modifier.weight(1f),
                            onClick = onSkipToPrevious,
                            enabled = playbackState.hasPreviousTrack,
                            shapes = IconButtonShapes(
                                shape = RoundedCornerShape(
                                    topStartPercent = 10,
                                    topEndPercent = 10,
                                    bottomEndPercent = 10,
                                    bottomStartPercent = 100
                                ),
                                pressedShape = RoundedCornerShape(
                                    topStartPercent = 30,
                                    topEndPercent = 30,
                                    bottomEndPercent = 30,
                                    bottomStartPercent = 100
                                )
                            )
                        ) {
                            Icon(
                                imageVector = Icons.SkipPrevious,
                                contentDescription = stringResource(R.string.previous),
                                modifier = Modifier.padding(start = 6.dp, bottom = 4.dp)
                            )
                        }

                        FilledIconButton(
                            onClick = onTogglePlayPause,
                            modifier = Modifier.weight(1f),
                            colors = IconButtonDefaults.filledIconButtonColors(
                                containerColor = MaterialTheme.colorScheme.primary
                            )
                        ) {
                            Icon(
                                imageVector = if (playbackState.isPlaying) Icons.Pause else Icons.Play,
                                contentDescription = stringResource(if (playbackState.isPlaying) R.string.pause else R.string.play),
                            )
                        }

                        FilledTonalIconButton(
                            modifier = Modifier.weight(1f),
                            onClick = onSkipToNext,
                            enabled = playbackState.hasNextTrack,
                            shapes = IconButtonShapes(
                                shape = RoundedCornerShape(
                                    topStartPercent = 10,
                                    topEndPercent = 10,
                                    bottomEndPercent = 100,
                                    bottomStartPercent = 10
                                ),
                                pressedShape = RoundedCornerShape(
                                    topStartPercent = 30,
                                    topEndPercent = 30,
                                    bottomEndPercent = 100,
                                    bottomStartPercent = 30
                                )
                            )
                        ) {
                            Icon(
                                imageVector = Icons.SkipNext,
                                contentDescription = stringResource(R.string.next),
                                modifier = Modifier.padding(end = 6.dp, bottom = 4.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun formatTimeMs(timeMs: Long): String {
    val totalSeconds = (timeMs / 1000).coerceAtLeast(0)
    val minutes = totalSeconds / 60
    val seconds = totalSeconds % 60
    return String.format(Locale.US, "%02d:%02d", minutes, seconds)
}

@Preview(device = "id:wearos_small_round", showBackground = true)
@Preview(device = "id:wearos_large_round", showBackground = true)
@Composable
fun PlayerScreenPreview() {
    WearFilesTheme {
        PlayerScreen(
            playbackState = PlaybackState(
                currentTrack = MusicTrack(
                    id = 1L,
                    uri = android.net.Uri.EMPTY,
                    title = "Sample Song Title That Is Quite Long",
                    artist = "Awesome Artist",
                    durationMs = 180000L
                ),
                isPlaying = true,
                currentPositionMs = 65000L,
                durationMs = 180000L
            ),
            onTogglePlayPause = {},
            onSkipToNext = {},
            onSkipToPrevious = {},
            onSeekTo = {},
        )
    }
}
