package com.dertefter.wearable.pdf_viewer

import android.graphics.pdf.PdfRenderer
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.wear.compose.foundation.AnchorType
import androidx.wear.compose.foundation.CurvedLayout
import androidx.wear.compose.foundation.CurvedModifier
import androidx.wear.compose.foundation.background
import androidx.wear.compose.foundation.curvedRow
import androidx.wear.compose.foundation.lazy.TransformingLazyColumn
import androidx.wear.compose.foundation.lazy.rememberTransformingLazyColumnState
import androidx.wear.compose.material3.FilledIconButton
import androidx.wear.compose.material3.Icon
import androidx.wear.compose.material3.IconButtonDefaults
import androidx.wear.compose.material3.ListHeader
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.ScreenScaffold
import androidx.wear.compose.material3.ScrollIndicator
import androidx.wear.compose.material3.SurfaceTransformation
import androidx.wear.compose.material3.Text
import androidx.wear.compose.material3.curvedText
import androidx.wear.compose.material3.lazy.rememberTransformationSpec
import androidx.wear.compose.material3.lazy.transformedHeight
import androidx.wear.compose.ui.tooling.preview.WearPreviewDevices
import com.dertefter.wearable.design.R
import com.dertefter.wearable.design.components.common.rememberSafeRotaryScrollableBehavior
import com.dertefter.wearable.design.icons.Icons
import com.dertefter.wearable.design.theme.WearFilesTheme
import com.google.android.horologist.compose.layout.ColumnItemType
import com.google.android.horologist.compose.layout.rememberResponsiveColumnPadding
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import net.engawapg.lib.zoomable.rememberZoomState
import net.engawapg.lib.zoomable.zoomable

@Composable
fun PdfViewerRoute(
    uriString: String
) {
    val context = LocalContext.current
    var isPdfValid by remember(uriString) { mutableStateOf<Boolean?>(null) }
    var errorMessage by remember(uriString) { mutableStateOf<String?>(null) }

    val colorScheme = MaterialTheme.colorScheme

    val couldNotOpenFdError = stringResource(R.string.pdf_viewer_could_not_open_file_descriptor)
    LaunchedEffect(uriString) {
        withContext(Dispatchers.IO) {
            try {
                val uri = uriString.toUri()
                context.contentResolver.openFileDescriptor(uri, "r")?.use { pfd ->
                    PdfRenderer(pfd).use {
                        isPdfValid = it.pageCount > 0
                    }
                } ?: run {
                    isPdfValid = false
                    errorMessage = couldNotOpenFdError
                }
            } catch (e: Exception) {
                isPdfValid = false
                errorMessage = e.message
            }
        }
    }

    if (isPdfValid == null) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(stringResource(R.string.pdf_viewer_loading))
        }
        return
    }

    if (isPdfValid == false) {
        val errorString = stringResource(R.string.pdf_viewer_invalid_pdf)
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(stringResource(R.string.pdf_viewer_error_with_message, errorMessage ?: errorString))
        }
        return
    }

    val columnState = rememberTransformingLazyColumnState()
    val contentPadding = rememberResponsiveColumnPadding(
        first = ColumnItemType.BodyText,
        last = ColumnItemType.Button,
    )

    val pdfState = rememberWearPdfState(uri = uriString.toUri())

    if (pdfState == null) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(stringResource(R.string.pdf_viewer_loading))
        }
        return
    }

    var zoomedPageIndex by remember { mutableStateOf<Int?>(null) }
    var isGridView by remember { mutableStateOf(false) }

    val coroutineScope = rememberCoroutineScope()
    val transformationSpec = rememberTransformationSpec()

    val pagesChunked = remember(pdfState.pageCount) {
        (0 until pdfState.pageCount).toList().chunked(3)
    }

    val currentDisplayPage by remember(pdfState.pageCount, isGridView) {
        derivedStateOf {
            if (pdfState.pageCount == 0) 0
            else if (isGridView) {
                ((columnState.anchorItemIndex * 3) + 1).coerceAtMost(pdfState.pageCount)
            } else {
                (columnState.anchorItemIndex + 1).coerceAtMost(pdfState.pageCount)
            }
        }
    }

    ScreenScaffold(
        scrollState = columnState,
        scrollIndicator = {
            if (zoomedPageIndex == null) {
                ScrollIndicator(state = columnState)
            }
        },
        timeText = {},
        contentPadding = contentPadding,
    ) { contentPadding ->
        TransformingLazyColumn(
            state = columnState,
            contentPadding = contentPadding,
            modifier = Modifier.padding(12.dp),
            userScrollEnabled = zoomedPageIndex == null,
            rotaryScrollableBehavior = rememberSafeRotaryScrollableBehavior(columnState)
        ) {
            if (isGridView) {
                pagesChunked.forEachIndexed { rowIndex, rowItems ->
                    item(key = "grid_row_$rowIndex") {
                        ListHeader(
                            modifier = Modifier
                                .fillMaxWidth()
                                .transformedHeight(this, transformationSpec),
                            transformation = SurfaceTransformation(transformationSpec),
                            contentPadding = PaddingValues(0.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(bottom = 8.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                rowItems.forEach { pageIndex ->
                                    PdfPageCircleThumb(
                                        pdfState = pdfState,
                                        pageIndex = pageIndex,
                                        onClick = {
                                            isGridView = false
                                            coroutineScope.launch {
                                                columnState.scrollToItem(pageIndex)
                                            }
                                        },
                                        modifier = Modifier
                                            .weight(1f)
                                            .aspectRatio(1f)
                                    )
                                }
                                repeat(3 - rowItems.size) {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }
            } else {
                items(pdfState.pageCount, key = { it }) { i ->
                    val zoomState = rememberZoomState()
                    LaunchedEffect(zoomState.scale) {
                        if (zoomState.scale > 1f) {
                            zoomedPageIndex = i
                        } else if (zoomedPageIndex == i) {
                            zoomedPageIndex = null
                        }
                    }

                    AnimatedVisibility(
                        visible = zoomedPageIndex == null || zoomedPageIndex == i,
                        enter = fadeIn(),
                        exit = fadeOut()
                    ) {
                        PdfPage(
                            pdfState,
                            index = i,
                            zoom = zoomState.scale,
                            modifier = Modifier
                                .zoomable(zoomState)
                                .background(MaterialTheme.colorScheme.surfaceContainerLow)
                        )
                    }
                }
            }
        }

        CurvedLayout(
            anchorType = AnchorType.Center,
            modifier = Modifier
                .padding(4.dp)
                .fillMaxSize()
        ) {
            curvedRow {
                curvedText(
                    modifier = CurvedModifier
                        .background(
                            color = colorScheme.surfaceContainerHigh,
                            cap = StrokeCap.Round
                        ),
                    text = "$currentDisplayPage / ${pdfState.pageCount}",
                    color = colorScheme.onSurface
                )
            }
        }

        val isIconButtonVisible by remember {
            derivedStateOf {
                !isGridView && zoomedPageIndex == null && !columnState.isScrollInProgress
            }
        }

        AnimatedVisibility(
            visible = isIconButtonVisible,
            modifier = Modifier
                .padding(26.dp)
                .size(28.dp)
                .align(Alignment.TopCenter)
        ) {
            FilledIconButton(
                colors = IconButtonDefaults.filledIconButtonColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainer,
                    contentColor = MaterialTheme.colorScheme.onSurface
                ),
                onClick = {
                    val targetIndex = if (!isGridView) {
                        columnState.anchorItemIndex / 3
                    } else {
                        (columnState.anchorItemIndex * 3).coerceAtMost(pdfState.pageCount - 1)
                    }
                    isGridView = !isGridView
                    coroutineScope.launch {
                        columnState.scrollToItem(targetIndex.coerceAtLeast(0))
                    }
                }
            ) {
                Icon(
                    Icons.ZoomOutMap,
                    contentDescription = null
                )
            }
        }
        

    }
}

@Composable
fun PdfPageCircleThumb(
    pdfState: WearPdfState,
    pageIndex: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    var bitmap by remember(pdfState, pageIndex) { mutableStateOf<ImageBitmap?>(null) }

    LaunchedEffect(pdfState, pageIndex) {
        bitmap = pdfState.renderPage(pageIndex, 0.4f)
    }

    Box(
        modifier = modifier
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        if (bitmap != null) {
            Image (
                bitmap = bitmap!!,
                contentDescription = "Page ${pageIndex + 1}",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }
        Text(
            text = "${pageIndex + 1}",
            style = MaterialTheme.typography.labelSmall,
            color = if (bitmap != null) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = if (bitmap != null) {
                Modifier
                    .background(
                        color = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.75f),
                        shape = CircleShape
                    )
                    .padding(horizontal = 6.dp, vertical = 2.dp)
            } else {
                Modifier
            }
        )
    }
}

@WearPreviewDevices
@Composable
private fun PdfViewerRoutePreview() {
    WearFilesTheme {
        PdfViewerRoute(uriString = "content://media/external/file/1000")
    }
}
