package com.dertefter.wearable.design.components.items

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.Text
import com.dertefter.wearable.design.theme.WearFilesTheme
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * Custom Circular Progress Indicator for Wear OS that supports drag and tap scrubbing.
 *
 * @param progress Current progress fraction from 0.0 to 1.0.
 * @param onProgressChange Callback invoked continuously while dragging/scrubbing with updated fraction.
 * @param modifier Modifier for layout.
 * @param onProgressChangeFinished Callback invoked when the user finishes scrubbing (touch released).
 * @param enabled Whether scrubbing gestures are enabled.
 * @param strokeWidth Width of the progress arc stroke.
 * @param thumbRadius Radius of the thumb handle dot at the end of the progress arc.
 * @param trackColor Color of the background circular track.
 * @param progressColor Color of the active progress arc.
 * @param thumbColor Color of the thumb handle dot.
 * @param thumbGlowColor Color of the thumb glow effect when dragging.
 */
@Composable
fun ScrubbableCircularProgressIndicator(
    progress: Float,
    onProgressChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    onProgressChangeFinished: ((Float) -> Unit)? = null,
    enabled: Boolean = true,
    strokeWidth: Dp = 6.dp,
    thumbRadius: Dp = 5.dp,
    trackColor: Color = MaterialTheme.colorScheme.surfaceContainerHigh,
    progressColor: Color = MaterialTheme.colorScheme.primary,
    thumbColor: Color = MaterialTheme.colorScheme.primary,
    thumbGlowColor: Color = MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
) {
    var isDragging by remember { mutableStateOf(false) }
    var dragProgress by remember { mutableFloatStateOf(0f) }
    val currentProgress = if (isDragging) dragProgress else progress.coerceIn(0f, 1f)

    val density = LocalDensity.current
    val strokeWidthPx = with(density) { strokeWidth.toPx() }
    val thumbRadiusPx = with(density) { thumbRadius.toPx() }
    val touchThresholdPx = with(density) { 24.dp.toPx() }

    val animatedThumbRadius by animateFloatAsState(
        targetValue = if (isDragging) thumbRadiusPx * 1.5f else thumbRadiusPx,
        animationSpec = tween(durationMillis = 150),
        label = "animatedThumbRadius"
    )

    val animatedStrokeWidth by animateFloatAsState(
        targetValue = if (isDragging) strokeWidthPx * 1.25f else strokeWidthPx,
        animationSpec = tween(durationMillis = 150),
        label = "animatedStrokeWidth"
    )

    Canvas(
        modifier = modifier
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val center = Offset(size.width / 2f, size.height / 2f)
                    val touchDist = (down.position - center).getDistance()
                    val minDim = min(size.width, size.height)
                    val ringRadius = (minDim - strokeWidthPx) / 2f

                    val innerThreshold = ringRadius - touchThresholdPx
                    val outerThreshold = ringRadius + touchThresholdPx

                    if (touchDist in innerThreshold..outerThreshold) {
                        down.consume()
                        isDragging = true

                        val calcProgress = { pos: Offset ->
                            val angleRad = atan2(pos.y - center.y, pos.x - center.x)
                            val angleDeg = Math.toDegrees(angleRad.toDouble()).toFloat()
                            val normalizedDeg = (angleDeg + 90f).let { if (it < 0f) it + 360f else it }
                            (normalizedDeg / 360f).coerceIn(0f, 1f)
                        }

                        val initialProg = calcProgress(down.position)
                        dragProgress = initialProg
                        onProgressChange(initialProg)

                        val pointerId = down.id
                        while (true) {
                            val event = awaitPointerEvent()
                            val dragChange = event.changes.firstOrNull { it.id == pointerId }
                            if (dragChange == null || !dragChange.pressed) {
                                onProgressChangeFinished?.invoke(dragProgress)
                                isDragging = false
                                break
                            } else {
                                dragChange.consume()
                                val updatedProg = calcProgress(dragChange.position)
                                dragProgress = updatedProg
                                onProgressChange(updatedProg)
                            }
                        }
                    }
                }
            }
    ) {
        val diameter = min(size.width, size.height)
        val radius = (diameter - animatedStrokeWidth) / 2f
        val center = Offset(size.width / 2f, size.height / 2f)

        // Draw track arc (360 degrees starting from 12 o'clock -90°)
        drawArc(
            color = trackColor,
            startAngle = -90f,
            sweepAngle = 360f,
            useCenter = false,
            topLeft = Offset(center.x - radius, center.y - radius),
            size = Size(radius * 2, radius * 2),
            style = Stroke(width = animatedStrokeWidth, cap = StrokeCap.Round)
        )

        // Draw active progress arc
        val sweepAngle = (currentProgress.coerceIn(0f, 1f) * 360f)
        if (sweepAngle > 0f) {
            drawArc(
                color = progressColor,
                startAngle = -90f,
                sweepAngle = sweepAngle,
                useCenter = false,
                topLeft = Offset(center.x - radius, center.y - radius),
                size = Size(radius * 2, radius * 2),
                style = Stroke(width = animatedStrokeWidth, cap = StrokeCap.Round)
            )
        }

        // Draw thumb knob at tip of progress arc
        if (animatedThumbRadius > 0f) {
            val thumbAngleRad = Math.toRadians((-90f + sweepAngle).toDouble())
            val thumbX = center.x + radius * cos(thumbAngleRad).toFloat()
            val thumbY = center.y + radius * sin(thumbAngleRad).toFloat()
            val thumbCenter = Offset(thumbX, thumbY)

            if (isDragging) {
                drawCircle(
                    color = thumbGlowColor,
                    radius = animatedThumbRadius * 1.8f,
                    center = thumbCenter
                )
            }

            drawCircle(
                color = thumbColor,
                radius = animatedThumbRadius,
                center = thumbCenter
            )
        }
    }
}

@Preview(device = "id:wearos_small_round", showBackground = true)
@Composable
private fun ScrubbableCircularProgressIndicatorPreview() {
    var prog by remember { mutableFloatStateOf(0.4f) }
    WearFilesTheme {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            ScrubbableCircularProgressIndicator(
                progress = prog,
                onProgressChange = { prog = it },
                modifier = Modifier.fillMaxSize(),
                strokeWidth = 6.dp,
                thumbRadius = 5.dp
            )
            Text(
                text = "${(prog * 100).toInt()}%",
                style = MaterialTheme.typography.titleMedium
            )
        }
    }
}
