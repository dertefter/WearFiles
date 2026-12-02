package com.dertefter.wearfiles.presentation

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.plus
import androidx.compose.foundation.layout.width
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FabPosition
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.dertefter.wearfiles.R
import com.dertefter.wearfiles.WearableFileSender
import com.dertefter.wearfiles.data.ConnectionStatus
import com.dertefter.wearfiles.data.WearNode
import com.dertefter.wearfiles.ui.theme.WearFilesTheme

@Composable
fun MainScreen(
    availableNodes: List<WearNode>,
    selectedNodeId: String?,
    sharedUris: List<Uri>,
    showGooglePlayServicesDialog: Boolean = false,
    onDismissGooglePlayServicesDialog: () -> Unit = {},
    onNodeSelected: (String) -> Unit,
    onMenuClick: () -> Unit = {},
    onLogsClick: () -> Unit = {},
    widthSizeClass: WindowWidthSizeClass = WindowWidthSizeClass.Compact
) {
    if (showGooglePlayServicesDialog) {
        GooglePlayServicesDialog(
            onDismiss = onDismissGooglePlayServicesDialog
        )
    }

    val context = LocalContext.current
    val fileSender = remember { WearableFileSender(context) }

    val launcher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetMultipleContents()
    ) { uris: List<Uri> ->
        uris.forEach { uri ->
            fileSender.sendFileToWear(uri)
        }
    }

    val selectedNode = availableNodes.find { it.id == selectedNodeId }
    val isFabVisible = selectedNode?.status == ConnectionStatus.READY

    if (widthSizeClass == WindowWidthSizeClass.Compact) {
        CompactMainScreen(
            availableNodes = availableNodes,
            selectedNodeId = selectedNodeId,
            sharedUris = sharedUris,
            onNodeSelected = onNodeSelected,
            onMenuClick = onMenuClick,
            isFabVisible = isFabVisible,
            onLogsClick = onLogsClick,
            onSelectFiles = { launcher.launch("*/*") }
        )
    } else {
        ExpandedMainScreen(
            availableNodes = availableNodes,
            selectedNodeId = selectedNodeId,
            sharedUris = sharedUris,
            onNodeSelected = onNodeSelected,
            onMenuClick = onMenuClick,
            isFabVisible = isFabVisible,
            onLogsClick = onLogsClick,
            onSelectFiles = { launcher.launch("*/*") }
        )
    }
}

@Composable
private fun CompactMainScreen(
    availableNodes: List<WearNode>,
    selectedNodeId: String?,
    sharedUris: List<Uri>,
    onNodeSelected: (String) -> Unit,
    onMenuClick: () -> Unit,
    isFabVisible: Boolean,
    onSelectFiles: () -> Unit,
    onLogsClick: () -> Unit
) {
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()

    Scaffold(
        modifier = Modifier.fillMaxSize().nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            Column {
                TopAppBar(
                    scrollBehavior = scrollBehavior,
                    modifier = Modifier.fillMaxWidth(),
                    title = {
                        Text(
                            text = stringResource(R.string.mobile_app_name),
                            color = MaterialTheme.colorScheme.primary,
                            style = MaterialTheme.typography.headlineSmallEmphasized,
                            fontWeight = FontWeight(600)
                        )
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = Color.Transparent
                    ),
                    actions = {
                        IconButton(onClick = onLogsClick) {
                            Icon(
                                painter = painterResource(R.drawable.ic_terminal),
                                contentDescription = stringResource(R.string.logs)
                            )
                        }
                        IconButton(onClick = onMenuClick) {
                            Icon(
                                painter = painterResource(R.drawable.ic_menu),
                                contentDescription = stringResource(R.string.menu_content_description)
                            )
                        }
                    }
                )

                NodeSelectionPager(
                    modifier = Modifier.padding(bottom = 8.dp),
                    nodes = availableNodes,
                    selectedNodeId = selectedNodeId,
                    onNodeSelected = onNodeSelected
                )
            }
        },
        floatingActionButtonPosition = FabPosition.Center,
        bottomBar = {
            AnimatedVisibility(
                visible = isFabVisible,
                enter = fadeIn() + scaleIn(),
                exit = fadeOut() + scaleOut()
            ) {
                Box(modifier = Modifier.fillMaxWidth()) {
                    ExtendedFloatingActionButton(
                        onClick = onSelectFiles,
                        modifier = Modifier
                            .align(Alignment.Center)
                            .navigationBarsPadding()
                            .padding(vertical = 12.dp),
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_upload),
                            contentDescription = null,
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(stringResource(R.string.select_files))
                    }
                }
            }
        },
    ) { contentPadding ->
        NotificationPermissionRequest()
        Queue(
            contentPadding = contentPadding,
            initialUris = sharedUris
        )
    }
}

@Composable
private fun ExpandedMainScreen(
    availableNodes: List<WearNode>,
    selectedNodeId: String?,
    sharedUris: List<Uri>,
    onNodeSelected: (String) -> Unit,
    onMenuClick: () -> Unit,
    onLogsClick: () -> Unit,
    isFabVisible: Boolean,
    onSelectFiles: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxSize()
    ) {
        // Left pane for Watch selection and status
        Surface(
            modifier = Modifier
                .width(360.dp)
                .fillMaxHeight(),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
        ) {
            Column(
                modifier = Modifier.fillMaxSize()
            ) {
                TopAppBar(
                    modifier = Modifier.fillMaxWidth(),
                    title = {
                        Text(
                            text = stringResource(R.string.mobile_app_name),
                            color = MaterialTheme.colorScheme.primary,
                            style = MaterialTheme.typography.headlineSmallEmphasized,
                            fontWeight = FontWeight(600)
                        )
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = Color.Transparent
                    ),
                    actions = {
                        IconButton(onClick = onLogsClick) {
                            Icon(
                                painter = painterResource(R.drawable.ic_terminal),
                                contentDescription = stringResource(R.string.logs)
                            )
                        }
                        IconButton(onClick = onMenuClick) {
                            Icon(
                                painter = painterResource(R.drawable.ic_menu),
                                contentDescription = stringResource(R.string.menu_content_description)
                            )
                        }
                    }
                )



                NodeSelectionPager(
                    modifier = Modifier.padding(bottom = 8.dp),
                    nodes = availableNodes,
                    selectedNodeId = selectedNodeId,
                    onNodeSelected = onNodeSelected
                )
            }
        }

        VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))

        // Right pane for Transfer Queue & Floating Action Button
        Scaffold(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight(),
            containerColor = MaterialTheme.colorScheme.background,
            floatingActionButtonPosition = FabPosition.End,
            floatingActionButton = {
                AnimatedVisibility(
                    visible = isFabVisible,
                    enter = fadeIn() + scaleIn(),
                    exit = fadeOut() + scaleOut()
                ) {
                    ExtendedFloatingActionButton(
                        onClick = onSelectFiles,
                        modifier = Modifier
                            .navigationBarsPadding()
                            .padding(bottom = 12.dp, end = 12.dp),
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_upload),
                            contentDescription = null,
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(stringResource(R.string.select_files))
                    }
                }
            }
        ) { contentPadding ->
            NotificationPermissionRequest()
            Queue(
                contentPadding = contentPadding + PaddingValues(vertical = 12.dp),
                initialUris = sharedUris
            )
        }
    }
}

@Preview(name = "Compact (Phone / Folded)", showBackground = true, widthDp = 360, heightDp = 800)
@Composable
fun MainScreenCompactPreview() {
    WearFilesTheme {
        MainScreen(
            availableNodes = emptyList(),
            selectedNodeId = "1",
            sharedUris = emptyList(),
            onNodeSelected = {},
            widthSizeClass = WindowWidthSizeClass.Compact
        )
    }
}

@Preview(name = "Medium (Foldable Unfolded / Landscape)", showBackground = true, widthDp = 700, heightDp = 600)
@Composable
fun MainScreenMediumPreview() {
    WearFilesTheme {
        MainScreen(
            availableNodes = emptyList(),
            selectedNodeId = "1",
            sharedUris = emptyList(),
            onNodeSelected = {},
            widthSizeClass = WindowWidthSizeClass.Medium
        )
    }
}

@Preview(name = "Expanded (Tablet)", showBackground = true, widthDp = 1000, heightDp = 800)
@Composable
fun MainScreenExpandedPreview() {
    WearFilesTheme {
        MainScreen(
            availableNodes = emptyList(),
            selectedNodeId = "1",
            sharedUris = emptyList(),
            onNodeSelected = {},
            widthSizeClass = WindowWidthSizeClass.Expanded
        )
    }
}
