package com.example.feature.imageeditor

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.core.rendering.CurvePoint
import com.example.core.rendering.RgbCurvesEngine
import com.example.domain.model.ImageAdjustments
import kotlin.math.abs
import kotlin.math.hypot

private enum class CurveChannel(val label: String, val color: Color) {
    MASTER("RGB", Color(0xFFF3F4F6)),
    RED("R", Color(0xFFFF5A5F)),
    GREEN("G", Color(0xFF34D399)),
    BLUE("B", Color(0xFF60A5FA))
}

/**
 * Interactive non-destructive RGB Curves editor (Master / Red / Green / Blue).
 * Tap anywhere on the grid to add a control point, drag points to shape tonal response,
 * or double-tap an inner point to remove it.
 */
@Composable
internal fun CurvesEditorCard(
    adjustments: ImageAdjustments,
    onBeginUndo: () -> Unit,
    onUpdateCurves: ((ImageAdjustments) -> ImageAdjustments) -> Unit
) {
    var activeChannel by remember { mutableStateOf(CurveChannel.MASTER) }
    var activeDragIndex by remember { mutableIntStateOf(-1) }

    val encoded = when (activeChannel) {
        CurveChannel.MASTER -> adjustments.curvesMaster
        CurveChannel.RED -> adjustments.curvesRed
        CurveChannel.GREEN -> adjustments.curvesGreen
        CurveChannel.BLUE -> adjustments.curvesBlue
    }
    val points = remember(encoded) { RgbCurvesEngine.decodePoints(encoded) }
    val lut = remember(points) { RgbCurvesEngine.buildLut(points) }
    val hasAnyCurve = RgbCurvesEngine.hasAnyActiveCurve(
        adjustments.curvesMaster,
        adjustments.curvesRed,
        adjustments.curvesGreen,
        adjustments.curvesBlue
    )

    fun commitPoints(newPts: List<CurvePoint>) {
        val enc = RgbCurvesEngine.encodePoints(newPts)
        onUpdateCurves { adj ->
            when (activeChannel) {
                CurveChannel.MASTER -> adj.copy(curvesMaster = enc)
                CurveChannel.RED -> adj.copy(curvesRed = enc)
                CurveChannel.GREEN -> adj.copy(curvesGreen = enc)
                CurveChannel.BLUE -> adj.copy(curvesBlue = enc)
            }
        }
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("curves_editor_card")
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "RGB Curves",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.secondary
                )
                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    TextButton(
                        enabled = encoded.isNotBlank(),
                        onClick = {
                            onBeginUndo()
                            commitPoints(RgbCurvesEngine.DEFAULT_POINTS)
                        },
                        modifier = Modifier.testTag("curves_reset_channel_btn")
                    ) {
                        Text("Reset ${activeChannel.label}", maxLines = 1, softWrap = false)
                    }
                    if (hasAnyCurve) {
                        TextButton(
                            onClick = {
                                onBeginUndo()
                                onUpdateCurves {
                                    it.copy(
                                        curvesMaster = "",
                                        curvesRed = "",
                                        curvesGreen = "",
                                        curvesBlue = ""
                                    )
                                }
                            },
                            modifier = Modifier.testTag("curves_reset_all_btn")
                        ) {
                            Text("Reset All", maxLines = 1, softWrap = false)
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                CurveChannel.entries.forEach { ch ->
                    val isActive = activeChannel == ch
                    val chHasEdit = when (ch) {
                        CurveChannel.MASTER -> adjustments.curvesMaster.isNotBlank()
                        CurveChannel.RED -> adjustments.curvesRed.isNotBlank()
                        CurveChannel.GREEN -> adjustments.curvesGreen.isNotBlank()
                        CurveChannel.BLUE -> adjustments.curvesBlue.isNotBlank()
                    }
                    FilterChip(
                        selected = isActive,
                        onClick = { activeChannel = ch },
                        label = {
                            Text(
                                if (chHasEdit) "${ch.label} •" else ch.label,
                                color = if (isActive) ch.color else MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                softWrap = false
                            )
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("curves_channel_${ch.name.lowercase()}")
                    )
                }
            }

            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(150.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(0xFF0E1118))
                    .pointerInput(activeChannel, points) {
                        detectTapGestures(
                            onTap = { pos ->
                                val nx = (pos.x / size.width).coerceIn(0f, 1f)
                                val ny = (1f - pos.y / size.height).coerceIn(0f, 1f)
                                if (points.size >= 9) return@detectTapGestures
                                val nearestIdx = points.indices.minByOrNull { abs(points[it].x - nx) } ?: -1
                                onBeginUndo()
                                if (nearestIdx >= 0 && abs(points[nearestIdx].x - nx) < 0.06f) {
                                    val updated = points.toMutableList()
                                    updated[nearestIdx] = CurvePoint(points[nearestIdx].x, ny)
                                    commitPoints(updated)
                                } else {
                                    commitPoints(points + CurvePoint(nx, ny))
                                }
                            },
                            onDoubleTap = { pos ->
                                val nx = (pos.x / size.width).coerceIn(0f, 1f)
                                val ny = (1f - pos.y / size.height).coerceIn(0f, 1f)
                                val hitIdx = points.indexOfFirst {
                                    it.x > 0.02f && it.x < 0.98f && hypot(it.x - nx, it.y - ny) < 0.12f
                                }
                                if (hitIdx >= 0) {
                                    onBeginUndo()
                                    commitPoints(points.toMutableList().apply { removeAt(hitIdx) })
                                }
                            }
                        )
                    }
                    .pointerInput(activeChannel, points) {
                        var workingPts = points
                        detectDragGestures(
                            onDragStart = { start ->
                                val nx = (start.x / size.width).coerceIn(0f, 1f)
                                val ny = (1f - start.y / size.height).coerceIn(0f, 1f)
                                onBeginUndo()
                                val closest = points.indices.minByOrNull { idx ->
                                    hypot(points[idx].x - nx, points[idx].y - ny)
                                } ?: -1
                                val dist = if (closest >= 0) hypot(points[closest].x - nx, points[closest].y - ny) else 99f
                                if (closest >= 0 && dist < 0.14f) {
                                    workingPts = points
                                    activeDragIndex = closest
                                } else if (points.size < 9) {
                                    val added = RgbCurvesEngine.normalizePoints(points + CurvePoint(nx, ny))
                                    workingPts = added
                                    activeDragIndex = added.indices.minByOrNull { abs(added[it].x - nx) } ?: -1
                                    commitPoints(added)
                                } else {
                                    activeDragIndex = -1
                                }
                            },
                            onDragEnd = { activeDragIndex = -1 },
                            onDragCancel = { activeDragIndex = -1 },
                            onDrag = { change, _ ->
                                if (activeDragIndex !in workingPts.indices) return@detectDragGestures
                                change.consume()
                                val nx = (change.position.x / size.width).coerceIn(0f, 1f)
                                val ny = (1f - change.position.y / size.height).coerceIn(0f, 1f)
                                val updated = workingPts.toMutableList()
                                val isStart = activeDragIndex == 0
                                val isEnd = activeDragIndex == updated.lastIndex
                                val clampedX = when {
                                    isStart -> 0f
                                    isEnd -> 1f
                                    else -> nx.coerceIn(
                                        (updated[activeDragIndex - 1].x + 0.03f),
                                        (updated[activeDragIndex + 1].x - 0.03f)
                                    )
                                }
                                updated[activeDragIndex] = CurvePoint(clampedX, ny)
                                workingPts = updated
                                commitPoints(updated)
                            }
                        )
                    }
                    .testTag("curves_canvas")
            ) {
                val w = size.width
                val h = size.height
                // 4x4 grid
                for (i in 1..3) {
                    val gx = w * i / 4f
                    val gy = h * i / 4f
                    drawLine(Color(0x22FFFFFF), Offset(gx, 0f), Offset(gx, h), strokeWidth = 1f)
                    drawLine(Color(0x22FFFFFF), Offset(0f, gy), Offset(w, gy), strokeWidth = 1f)
                }
                // Baseline diagonal
                drawLine(Color(0x40FFFFFF), Offset(0f, h), Offset(w, 0f), strokeWidth = 1.5f)
                // Active monotone cubic curve
                val path = Path()
                for (i in 0..255 step 2) {
                    val px = (i / 255f) * w
                    val py = (1f - lut[i] / 255f) * h
                    if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
                }
                drawPath(
                    path = path,
                    color = activeChannel.color,
                    style = Stroke(width = 3.2f, cap = StrokeCap.Round)
                )
                // Control handles
                points.forEach { pt ->
                    val cx = pt.x * w
                    val cy = (1f - pt.y) * h
                    drawCircle(Color(0xFF0E1118), radius = 9f, center = Offset(cx, cy))
                    drawCircle(activeChannel.color, radius = 6.5f, center = Offset(cx, cy))
                }
            }

            Text(
                "Tap to add • Drag to shape • Double-tap point to remove",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
