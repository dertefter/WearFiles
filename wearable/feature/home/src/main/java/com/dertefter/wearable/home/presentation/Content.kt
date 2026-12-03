package com.dertefter.wearable.home.presentation

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.core.content.ContextCompat
import androidx.wear.compose.foundation.lazy.TransformingLazyColumn
import androidx.wear.compose.foundation.lazy.rememberTransformingLazyColumnState
import androidx.wear.compose.material3.Card
import androidx.wear.compose.material3.EdgeButton
import androidx.wear.compose.material3.Icon
import androidx.wear.compose.material3.ListHeader
import androidx.wear.compose.material3.ListSubHeader
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.ScreenScaffold
import androidx.wear.compose.material3.SurfaceTransformation
import androidx.wear.compose.material3.Text
import androidx.wear.compose.material3.lazy.rememberTransformationSpec
import androidx.wear.compose.material3.lazy.transformedHeight
import com.dertefter.wearable.data.model.PinnedItem
import com.dertefter.wearable.design.R
import com.dertefter.wearable.design.components.common.rememberSafeRotaryScrollableBehavior
import com.dertefter.wearable.design.components.items.FileItem
import com.dertefter.wearable.design.components.items.FileItemType
import com.dertefter.wearable.design.icons.Icons
import com.dertefter.wearable.design.theme.WearFilesTheme
import com.dertefter.wearable.home.model.HomeItem
import com.dertefter.wearable.home.model.HomeItemType
import com.dertefter.wearable.navigation.Routes
import com.google.android.gms.common.GoogleApiAvailability
import com.google.android.gms.common.api.AvailabilityException
import com.google.android.gms.wearable.Wearable
import com.google.android.horologist.compose.layout.ColumnItemType
import com.google.android.horologist.compose.layout.rememberResponsiveColumnPadding
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.tasks.await
import java.io.File

@Composable
private fun NotificationPermissionRequest() {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        val context = LocalContext.current
        val launcher = rememberLauncherForActivityResult(
            contract = ActivityResultContracts.RequestPermission()
        ) { _ -> }

        LaunchedEffect(Unit) {
            if (ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS
                ) != PackageManager.PERMISSION_GRANTED
            ) {
                launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }
}

@Composable
fun Content(
    homeItems: List<HomeItem>,
    pinnedItems: List<PinnedItem>,
    onEvent: (Event) -> Unit,
) {
    NotificationPermissionRequest()

    val context = LocalContext.current
    val isGooglePlayServicesAvailable by produceState(initialValue = true, context) {
        value = try {
            GoogleApiAvailability.getInstance()
                .checkApiAvailability(Wearable.getDataClient(context)).await()
            GoogleApiAvailability.getInstance()
                .checkApiAvailability(Wearable.getCapabilityClient(context)).await()
            true
        } catch (_: AvailabilityException) {
            false
        } catch (_: Exception) {
            ensureActive()
            false
        }
    }

    val columnState = rememberTransformingLazyColumnState()

    val transformationSpec = rememberTransformationSpec()

    val contentPadding = rememberResponsiveColumnPadding(
        first = ColumnItemType.ListHeader
    )

    ScreenScaffold(
        scrollState = columnState,
        contentPadding = contentPadding,
        edgeButton = {
            EdgeButton(
                onClick = { onEvent(Event.OnNavigateTo(Routes.Settings)) }
            ) {
                Icon(
                    imageVector = Icons.Settings,
                    contentDescription = "Settings"
                )
            }
        }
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
                        text = stringResource(R.string.home_title),
                        color = MaterialTheme.colorScheme.primary,
                        style = MaterialTheme.typography.titleLarge
                    )
                }
            }

            for ((type1, routes) in homeItems) {

                item {

                    val title = when (type1) {
                        HomeItemType.AUDIO -> stringResource(R.string.music)
                        HomeItemType.IMAGES -> stringResource(R.string.photo)
                        HomeItemType.VIDEOS -> stringResource(R.string.video)
                        HomeItemType.STORAGE -> stringResource(R.string.storage)
                        HomeItemType.SETTINGS -> stringResource(R.string.settings)
                        HomeItemType.RECEIVED -> stringResource(R.string.received)

                    }

                    val icon = when (type1) {
                        HomeItemType.IMAGES -> Icons.Wallpaper
                        HomeItemType.VIDEOS -> Icons.Video
                        HomeItemType.AUDIO -> Icons.Music
                        HomeItemType.STORAGE -> Icons.Watch
                        HomeItemType.SETTINGS -> Icons.Settings
                        HomeItemType.RECEIVED -> Icons.DevicesWearables
                    }

                    val type = if (type1 == HomeItemType.STORAGE) {
                        FileItemType.PRIMARY
                    } else {
                        FileItemType.DEFAULT
                    }

                    FileItem(
                        transformationSpec,
                        text = title,
                        icon = icon,
                        onClick = {
                            onEvent(Event.OnNavigateTo(routes))
                        },
                        onLongClick = {},
                        type = type
                    )
                }
            }

            val validPinnedItems = pinnedItems.filter { (it.path as String?).isNullOrEmpty().not() }
            if (validPinnedItems.isNotEmpty()) {
                item {
                    ListSubHeader(
                        modifier = Modifier
                            .fillMaxWidth()
                            .transformedHeight(this, transformationSpec),
                        transformation = SurfaceTransformation(transformationSpec)
                    ) {
                        Text(
                            text = stringResource(R.string.pinned),
                            color = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.fillMaxWidth(),
                            textAlign = TextAlign.Center
                        )
                    }
                }

                for ((name, path, isFile) in validPinnedItems) {

                    item {

                        FileItem(
                            transformationSpec,
                            text = name,
                            thumbnailUrl = path,
                            file = File(path),
                            onClick = {
                                if (isFile) {
                                    onEvent(Event.OnFileClick(path))
                                } else {
                                    onEvent(Event.OnDirectoryClick(path))
                                }
                            },
                            onLongClick = {
                                onEvent(Event.OnShowMenuFor(listOf(path)))
                            },
                            type = FileItemType.DEFAULT

                        )
                    }
                }

            }

            if (!isGooglePlayServicesAvailable) {
                item {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .transformedHeight(this, transformationSpec),
                        transformation = SurfaceTransformation(transformationSpec),
                        onClick = {}
                    ) {
                        Text(
                            text = stringResource(R.string.google_play_services_error_message),
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
            }

        }

    }

}

@Composable
@Preview(device = "id:wearos_small_round", showBackground = true)
@Preview(device = "id:wearos_large_round", showBackground = true)
private fun ContentPreview() {
    WearFilesTheme {
        Content(
            homeItems = listOf(
                HomeItem(HomeItemType.IMAGES, Routes.Gallery),
                HomeItem(HomeItemType.AUDIO, Routes.Music),
                HomeItem(HomeItemType.VIDEOS, Routes.Video),
                HomeItem(HomeItemType.STORAGE, Routes.FilesList(null)),
                HomeItem(HomeItemType.SETTINGS, Routes.Settings)
            ),
            pinnedItems = listOf(
                PinnedItem(
                    name = "Documents",
                    path = "/storage/emulated/0/Documents",
                    isFile = false
                ),
                PinnedItem(
                    name = "photo.jpg",
                    path = "/storage/emulated/0/photo.jpg",
                    isFile = true
                )
            ),
            onEvent = {}
        )
    }
}