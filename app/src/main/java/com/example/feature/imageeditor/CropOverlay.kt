package com.example.feature.imageeditor

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CropFree
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import com.example.ui.components.StudioHaptics
import com.example.ui.components.horizontalScrollFade
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.rendering.CropAspectLock
import com.example.core.rendering.CropDragHandle
import com.example.core.rendering.CropGeometry
import com.example.core.rendering.NormalizedCropRect
import com.example.domain.model.CropMaskShape
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.ElectricViolet
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Full-fidelity interactive crop stage inspired by Google Photos / PicsArt / PixelLab.
 * Shows the FULL uncropped base photo stationary behind the frame and supports smooth,
 * zero-restart dragging on all 4 edges, all 4 corners, and inside the box to pan.
 */
@Composable
fun InteractiveCropStage(
    bitmap: ImageBitmap?,
    photoAspectRatio: Float,
    cropRect: NormalizedCropRect,
    cropMaskShape: CropMaskShape,
    hasBasePhoto: Boolean,
    titleLabel: String? = null,
    sourceWidthPx: Int = 0,
    sourceHeightPx: Int = 0,
    onDragStart: () -> Unit,
    onCropRectChange: (NormalizedCropRect) -> Unit,
    onDragEnd: (NormalizedCropRect) -> Unit,
    onApply: () -> Unit,
    onReset: () -> Unit,
    onCancel: () -> Unit,
    onSelectMaskShape: ((CropMaskShape) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    val hapticView = LocalView.current
    val currentCropRect by rememberUpdatedState(cropRect)
    val currentPhotoAspect by rememberUpdatedState(photoAspectRatio)
    val currentOnDragStart by rememberUpdatedState(onDragStart)
    val currentOnCropRectChange by rememberUpdatedState(onCropRectChange)
    val currentOnDragEnd by rememberUpdatedState(onDragEnd)
    val currentOnReset by rememberUpdatedState(onReset)

    var activeHandle by remember { mutableStateOf(CropDragHandle.NONE) }
    var aspectLock by remember { mutableStateOf(CropAspectLock.FREE) }
    var flipOrientation by remember { mutableStateOf(false) }
    var lastTapMs by remember { mutableLongStateOf(0L) }
    val currentAspectLock by rememberUpdatedState(aspectLock)
    val currentFlipOrientation by rememberUpdatedState(flipOrientation)

    val gridAlphaAnimated by animateFloatAsState(
        targetValue = if (activeHandle != CropDragHandle.NONE) 0.78f else 0.18f,
        animationSpec = tween(durationMillis = if (activeHandle != CropDragHandle.NONE) 90 else 220),
        label = "cropGridAlpha"
    )

    Column(
        modifier = modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Subtle guidance pill + live crop percentage readout
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 2.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                color = Color(0xCC121726),
                shape = RoundedCornerShape(50),
                border = BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.45f))
            ) {
                val currentRatio = (cropRect.width * photoAspectRatio) / cropRect.height.coerceAtLeast(0.01f)
                val ratioLabel = CropGeometry.formatAspectLabel(currentRatio)
                val sizeLabel = if (sourceWidthPx > 0 && sourceHeightPx > 0) {
                    val outW = (cropRect.width * sourceWidthPx).roundToInt().coerceAtLeast(1)
                    val outH = (cropRect.height * sourceHeightPx).roundToInt().coerceAtLeast(1)
                    "$outW × $outH • $ratioLabel"
                } else {
                    val pctW = (cropRect.width * 100f).roundToInt()
                    val pctH = (cropRect.height * 100f).roundToInt()
                    "$pctW% × $pctH% • $ratioLabel"
                }
                val prefix = if (!titleLabel.isNullOrBlank()) "$titleLabel • " else ""
                val hint = when {
                    activeHandle != CropDragHandle.NONE -> "$prefix$sizeLabel"
                    !hasBasePhoto -> "${prefix}Drag edges to frame • $sizeLabel"
                    else -> "${prefix}Double-tap resets • $sizeLabel"
                }
                Text(
                    text = hint,
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                    color = if (activeHandle != CropDragHandle.NONE) ElectricCyan else Color.White.copy(alpha = 0.9f),
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp).testTag("crop_status_badge")
                )
            }
        }

        // Aspect Ratio Lock Bar (Free, 1:1, 4:5, 9:16, 16:9) + Portrait/Landscape Flip
        val aspectScrollState = rememberScrollState()
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScrollFade(aspectScrollState, Color(0xFF06080E), fadeWidth = 24.dp)
                .horizontalScroll(aspectScrollState)
                .padding(horizontal = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            CropAspectLock.entries.forEach { lock ->
                val isSel = aspectLock == lock
                Surface(
                    color = if (isSel) ElectricCyan.copy(alpha = 0.2f) else Color(0xFF141824),
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(
                        1.dp,
                        if (isSel) ElectricCyan else Color.White.copy(alpha = 0.16f)
                    ),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clickable {
                            StudioHaptics.tick(hapticView)
                            aspectLock = lock
                            flipOrientation = false
                            val ratio = lock.effectiveRatio(false)
                            if (ratio != null) {
                                val centered = CropGeometry.centeredAspectCrop(photoAspectRatio, ratio)
                                onDragStart()
                                onCropRectChange(centered)
                                onDragEnd(centered)
                            }
                        }
                        .testTag("crop_aspect_${lock.name.lowercase()}")
                ) {
                    Text(
                        if (isSel) lock.effectiveLabel(flipOrientation) else lock.label,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = if (isSel) FontWeight.SemiBold else FontWeight.Medium
                        ),
                        color = if (isSel) ElectricCyan else Color.White.copy(alpha = 0.9f),
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }
            if (aspectLock.isFlippable) {
                Surface(
                    color = if (flipOrientation) ElectricViolet.copy(alpha = 0.28f) else Color(0xFF141824),
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(
                        1.dp,
                        if (flipOrientation) ElectricViolet else Color.White.copy(alpha = 0.16f)
                    ),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clickable {
                            StudioHaptics.tick(hapticView)
                            val nextFlip = !flipOrientation
                            flipOrientation = nextFlip
                            val ratio = aspectLock.effectiveRatio(nextFlip)
                            if (ratio != null) {
                                val centered = CropGeometry.centeredAspectCrop(photoAspectRatio, ratio)
                                onDragStart()
                                onCropRectChange(centered)
                                onDragEnd(centered)
                            }
                        }
                        .testTag("crop_aspect_flip_btn")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp)
                    ) {
                        Icon(
                            Icons.Rounded.ScreenRotation,
                            contentDescription = "Flip aspect orientation",
                            tint = if (flipOrientation) ElectricCyan else Color.White.copy(alpha = 0.85f),
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            "Flip",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (flipOrientation) ElectricCyan else Color.White.copy(alpha = 0.9f),
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
        }

        // Main touch-draggable photo + crop handles area with compact visual gutter & generous touch hit targets
        BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 2.dp, vertical = 2.dp),
            contentAlignment = Alignment.Center
        ) {
            val handleGutterPx = with(density) { 14.dp.toPx() }
            val cornerHitPx = with(density) { 36.dp.toPx() }
            val edgeHitPx = with(density) { 26.dp.toPx() }

            val safeAspect = photoAspectRatio.coerceIn(0.25f, 4f)
            val availW = (constraints.maxWidth.toFloat() - handleGutterPx * 2f).coerceAtLeast(64f)
            val availH = (constraints.maxHeight.toFloat() - handleGutterPx * 2f).coerceAtLeast(64f)

            val photoW: Float
            val photoH: Float
            if (availW / availH > safeAspect) {
                photoH = availH
                photoW = photoH * safeAspect
            } else {
                photoW = availW
                photoH = photoW / safeAspect
            }

            val boxW = photoW + handleGutterPx * 2f
            val boxH = photoH + handleGutterPx * 2f

            val boxWDp = with(density) { boxW.toDp() }
            val boxHDp = with(density) { boxH.toDp() }
            val photoWDp = with(density) { photoW.toDp() }
            val photoHDp = with(density) { photoH.toDp() }
            val gutterDp = with(density) { handleGutterPx.toDp() }

            Box(
                modifier = Modifier
                    .size(width = boxWDp, height = boxHDp)
                    .testTag("crop_interactive_stage")
                    .pointerInput(photoW, photoH, handleGutterPx) {
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            val localX = down.position.x - handleGutterPx
                            val localY = down.position.y - handleGutterPx
                            val startRect = currentCropRect

                            val handle = CropGeometry.hitTestHandle(
                                touchX = localX,
                                touchY = localY,
                                rect = startRect,
                                viewWidthPx = photoW,
                                viewHeightPx = photoH,
                                cornerRadiusPx = cornerHitPx,
                                edgeHalfThicknessPx = edgeHitPx
                            )
                            if (handle == CropDragHandle.NONE) {
                                return@awaitEachGesture
                            }

                            down.consume()
                            StudioHaptics.tick(hapticView)
                            activeHandle = handle
                            currentOnDragStart()

                            val startX = down.position.x
                            val startY = down.position.y
                            var latestRect = startRect
                            var moved = false
                            var lastSnappedEdgeMask = 0

                            try {
                                while (true) {
                                    val event = awaitPointerEvent()
                                    val ch = event.changes.firstOrNull { it.id == down.id }
                                        ?: event.changes.firstOrNull()
                                    if (ch == null || !ch.pressed) break
                                    ch.consume()
                                    val rawDx = ch.position.x - startX
                                    val rawDy = ch.position.y - startY
                                    if (!moved && kotlin.math.hypot(rawDx.toDouble(), rawDy.toDouble()) > 6.0) {
                                        moved = true
                                    }
                                    val dxNorm = rawDx / photoW.coerceAtLeast(1f)
                                    val dyNorm = rawDy / photoH.coerceAtLeast(1f)
                                    latestRect = CropGeometry.applyDrag(
                                        startRect = startRect,
                                        handle = handle,
                                        dxNorm = dxNorm,
                                        dyNorm = dyNorm,
                                        lockedRatio = currentAspectLock.effectiveRatio(currentFlipOrientation),
                                        photoAspect = currentPhotoAspect
                                    )
                                    val snapMask =
                                        (if (latestRect.left == 0f) 1 else 0) or
                                        (if (latestRect.top == 0f) 2 else 0) or
                                        (if (latestRect.right == 1f) 4 else 0) or
                                        (if (latestRect.bottom == 1f) 8 else 0)
                                    val newlySnapped = snapMask and lastSnappedEdgeMask.inv()
                                    if (moved && newlySnapped != 0) {
                                        StudioHaptics.snap(hapticView)
                                    }
                                    lastSnappedEdgeMask = snapMask
                                    currentOnCropRectChange(latestRect)
                                }
                            } finally {
                                activeHandle = CropDragHandle.NONE
                                if (!moved && handle == CropDragHandle.MOVE) {
                                    val now = System.currentTimeMillis()
                                    if (now - lastTapMs < 320L && !startRect.isFull) {
                                        StudioHaptics.confirm(hapticView)
                                        currentOnReset()
                                        lastTapMs = 0L
                                    } else {
                                        lastTapMs = now
                                        currentOnDragEnd(latestRect)
                                    }
                                } else {
                                    currentOnDragEnd(latestRect)
                                }
                            }
                        }
                    }
            ) {
                // Stationary full uncropped base photo inside exact gutter margins
                Box(
                    modifier = Modifier
                        .padding(gutterDp)
                        .size(width = photoWDp, height = photoHDp)
                        .align(Alignment.Center)
                ) {
                    if (bitmap != null) {
                        Image(
                            bitmap = bitmap,
                            contentDescription = "Full photo for cropping",
                            contentScale = ContentScale.FillBounds,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Box(modifier = Modifier.fillMaxSize().background(Color(0xFF141926)))
                    }
                }

                // Crisp interactive crop overlay rendered in outer box coords so edge handles never clip
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val ox = handleGutterPx
                    val oy = handleGutterPx
                    val pw = photoW
                    val ph = photoH

                    val l = ox + cropRect.left * pw
                    val t = oy + cropRect.top * ph
                    val r = ox + cropRect.right * pw
                    val b = oy + cropRect.bottom * ph
                    val cw = (r - l).coerceAtLeast(1f)
                    val ch = (b - t).coerceAtLeast(1f)

                    // Dimmed mask strictly over photo outside the crop rectangle
                    val dim = Color(0xBA000000)
                    drawRect(dim, Offset(ox, oy), Size(pw, (t - oy).coerceAtLeast(0f)))
                    drawRect(dim, Offset(ox, b), Size(pw, (oy + ph - b).coerceAtLeast(0f)))
                    drawRect(dim, Offset(ox, t), Size((l - ox).coerceAtLeast(0f), ch))
                    drawRect(dim, Offset(r, t), Size((ox + pw - r).coerceAtLeast(0f), ch))

                    // Optional shape mask preview guide inside crop box
                    if (cropMaskShape == CropMaskShape.CIRCLE || cropMaskShape == CropMaskShape.ROUNDED) {
                        val dash = PathEffect.dashPathEffect(floatArrayOf(12f, 8f), 0f)
                        val guidePaint = Stroke(width = 2.5f, pathEffect = dash)
                        if (cropMaskShape == CropMaskShape.CIRCLE) {
                            drawCircle(
                                color = Color.White.copy(alpha = 0.72f),
                                radius = min(cw, ch) * 0.48f,
                                center = Offset((l + r) / 2f, (t + b) / 2f),
                                style = guidePaint
                            )
                        } else {
                            val rad = min(cw, ch) * 0.14f
                            drawRoundRect(
                                color = Color.White.copy(alpha = 0.72f),
                                topLeft = Offset(l, t),
                                size = Size(cw, ch),
                                cornerRadius = CornerRadius(rad, rad),
                                style = guidePaint
                            )
                        }
                    }

                    // Rule-of-thirds interior grid (subtle when idle, smoothly brightens while dragging)
                    val gridCol = Color.White.copy(alpha = gridAlphaAnimated)
                    val tw = cw / 3f
                    val th = ch / 3f
                    drawLine(gridCol, Offset(l + tw, t), Offset(l + tw, b), strokeWidth = 1.5f)
                    drawLine(gridCol, Offset(l + tw * 2f, t), Offset(l + tw * 2f, b), strokeWidth = 1.5f)
                    drawLine(gridCol, Offset(l, t + th), Offset(r, t + th), strokeWidth = 1.5f)
                    drawLine(gridCol, Offset(l, t + th * 2f), Offset(r, t + th * 2f), strokeWidth = 1.5f)

                    // Outer crop border
                    val borderStroke = if (activeHandle != CropDragHandle.NONE) 3.5f else 2.5f
                    drawRect(
                        color = ElectricCyan,
                        topLeft = Offset(l, t),
                        size = Size(cw, ch),
                        style = Stroke(width = borderStroke)
                    )

                    // Edge pill handles (Top, Bottom, Left, Right) scaled proportionally so small boxes stay crisp
                    val minSide = min(cw, ch)
                    val edgeBarLen = 28.dp.toPx().coerceAtMost(minSide * 0.28f).coerceAtLeast(10f)
                    val edgeBarThick = 3.5.dp.toPx().coerceAtMost(minSide * 0.04f).coerceAtLeast(2.dp.toPx())
                    val activeThick = 5.dp.toPx().coerceAtMost(minSide * 0.055f).coerceAtLeast(3.dp.toPx())

                    fun edgeColor(h: CropDragHandle) =
                        if (activeHandle == h || activeHandle == CropDragHandle.MOVE) ElectricCyan else Color.White

                    // Top edge handle
                    val topThick = if (activeHandle == CropDragHandle.TOP) activeThick else edgeBarThick
                    drawRoundRect(
                        color = edgeColor(CropDragHandle.TOP),
                        topLeft = Offset((l + r - edgeBarLen) / 2f, t - topThick / 2f),
                        size = Size(edgeBarLen, topThick),
                        cornerRadius = CornerRadius(topThick, topThick)
                    )
                    // Bottom edge handle
                    val botThick = if (activeHandle == CropDragHandle.BOTTOM) activeThick else edgeBarThick
                    drawRoundRect(
                        color = edgeColor(CropDragHandle.BOTTOM),
                        topLeft = Offset((l + r - edgeBarLen) / 2f, b - botThick / 2f),
                        size = Size(edgeBarLen, botThick),
                        cornerRadius = CornerRadius(botThick, botThick)
                    )
                    // Left edge handle
                    val leftThick = if (activeHandle == CropDragHandle.LEFT) activeThick else edgeBarThick
                    drawRoundRect(
                        color = edgeColor(CropDragHandle.LEFT),
                        topLeft = Offset(l - leftThick / 2f, (t + b - edgeBarLen) / 2f),
                        size = Size(leftThick, edgeBarLen),
                        cornerRadius = CornerRadius(leftThick, leftThick)
                    )
                    // Right edge handle
                    val rightThick = if (activeHandle == CropDragHandle.RIGHT) activeThick else edgeBarThick
                    drawRoundRect(
                        color = edgeColor(CropDragHandle.RIGHT),
                        topLeft = Offset(r - rightThick / 2f, (t + b - edgeBarLen) / 2f),
                        size = Size(rightThick, edgeBarLen),
                        cornerRadius = CornerRadius(rightThick, rightThick)
                    )

                    // Crisp Corner L-Brackets scaled proportionally so they never merge into a thick frame
                    val armLen = 18.dp.toPx().coerceAtMost(minSide * 0.22f).coerceAtLeast(8f)
                    val cornerThick = 3.2.dp.toPx().coerceAtMost(minSide * 0.045f).coerceAtLeast(2.dp.toPx())

                    fun cornerColor(h: CropDragHandle) =
                        if (activeHandle == h || activeHandle == CropDragHandle.MOVE) ElectricCyan else Color.White

                    // TL
                    drawLine(cornerColor(CropDragHandle.TOP_LEFT), Offset(l, t), Offset(l + armLen, t), cornerThick, StrokeCap.Round)
                    drawLine(cornerColor(CropDragHandle.TOP_LEFT), Offset(l, t), Offset(l, t + armLen), cornerThick, StrokeCap.Round)
                    // TR
                    drawLine(cornerColor(CropDragHandle.TOP_RIGHT), Offset(r, t), Offset(r - armLen, t), cornerThick, StrokeCap.Round)
                    drawLine(cornerColor(CropDragHandle.TOP_RIGHT), Offset(r, t), Offset(r, t + armLen), cornerThick, StrokeCap.Round)
                    // BL
                    drawLine(cornerColor(CropDragHandle.BOTTOM_LEFT), Offset(l, b), Offset(l + armLen, b), cornerThick, StrokeCap.Round)
                    drawLine(cornerColor(CropDragHandle.BOTTOM_LEFT), Offset(l, b), Offset(l, b - armLen), cornerThick, StrokeCap.Round)
                    // BR
                    drawLine(cornerColor(CropDragHandle.BOTTOM_RIGHT), Offset(r, b), Offset(r - armLen, b), cornerThick, StrokeCap.Round)
                    drawLine(cornerColor(CropDragHandle.BOTTOM_RIGHT), Offset(r, b), Offset(r, b - armLen), cornerThick, StrokeCap.Round)
                }
            }
        }

        // Frame Shape Cutout Strip (only non-duplicate mask shapes: Rect, Circle, Rounded)
        if (onSelectMaskShape != null) {
            val frameShapes = remember {
                listOf(
                    CropMaskShape.NONE to "Rect",
                    CropMaskShape.CIRCLE to "Circle",
                    CropMaskShape.ROUNDED to "Rounded"
                )
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "Shape:",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.65f),
                    maxLines = 1,
                    softWrap = false
                )
                frameShapes.forEach { (shape, shapeLabel) ->
                    val isSel = if (shape == CropMaskShape.NONE) {
                        cropMaskShape != CropMaskShape.CIRCLE && cropMaskShape != CropMaskShape.ROUNDED
                    } else {
                        cropMaskShape == shape
                    }
                    Surface(
                        color = if (isSel) ElectricViolet.copy(alpha = 0.28f) else Color(0xFF141824),
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(
                            1.dp,
                            if (isSel) ElectricViolet else Color.White.copy(alpha = 0.14f)
                        ),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clickable {
                                StudioHaptics.tick(hapticView)
                                onSelectMaskShape(shape)
                            }
                            .testTag("crop_mask_${shape.name.lowercase()}")
                    ) {
                        Text(
                            shapeLabel,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = if (isSel) FontWeight.SemiBold else FontWeight.Medium
                            ),
                            color = if (isSel) ElectricCyan else Color.White.copy(alpha = 0.85f),
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                }
            }
        }

        // Crisp bottom Crop Action Bar (48dp touch targets)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextButton(
                onClick = onCancel,
                modifier = Modifier.height(48.dp).testTag("crop_cancel_btn")
            ) {
                Icon(Icons.Rounded.Close, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text("Cancel", maxLines = 1, softWrap = false)
            }
            TextButton(
                onClick = onReset,
                enabled = !cropRect.isFull,
                modifier = Modifier.height(48.dp).testTag("crop_reset_btn")
            ) {
                Icon(Icons.Rounded.CropFree, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text("Reset", maxLines = 1, softWrap = false)
            }
            Button(
                onClick = onApply,
                colors = ButtonDefaults.buttonColors(containerColor = ElectricViolet),
                shape = RoundedCornerShape(10.dp),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                modifier = Modifier.height(48.dp).testTag("crop_apply_btn")
            ) {
                Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Apply Crop", maxLines = 1, softWrap = false)
            }
        }
    }
}
