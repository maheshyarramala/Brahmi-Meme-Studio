package com.example.feature.cutout

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Redo
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Colorize
import androidx.compose.material.icons.rounded.Collections
import androidx.compose.material.icons.rounded.Compare
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Healing
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import com.example.ui.components.EditorPanelResizeHandle
import com.example.ui.components.VerticalBottomScrollFade
import com.example.ui.components.horizontalScrollFade
import com.example.ui.components.rememberPersistedPanelState
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import com.example.ui.components.ResettableSliderRow
import com.example.ui.components.StudioHaptics
import com.example.ui.components.StudioStatusPill
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.core.cutout.CutoutEngine
import com.example.core.cutout.CutoutItem
import com.example.core.cutout.CutoutTool
import com.example.core.storage.MediaFileManager
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.ElectricViolet
import com.example.ui.theme.StudioCoral
import com.example.ui.theme.StudioEmerald
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

/**
 * PicsArt / PixelLab style offline Cutout Studio & Background Eraser.
 * Supports:
 * - Freehand Lasso mask (with feather & invert)
 * - Erase & Restore brushes
 * - Tap-to-Erase flood fill & global Color-Key background removal
 * - Undo/Redo/Reset snapshots
 * - Local reusable "My Cutouts" transparent PNG library
 */
@Composable
fun CutoutStudioScreen(
    mediaFileManager: MediaFileManager,
    initialImagePath: String? = null,
    insertActionLabel: String? = null,
    onCutoutSavedAndInsert: ((filePath: String, displayName: String) -> Unit)? = null,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler { onBack() }

    val scope = rememberCoroutineScope()
    val hapticView = LocalView.current
    var originalBitmap by remember { mutableStateOf<android.graphics.Bitmap?>(null) }
    var workingBitmap by remember { mutableStateOf<android.graphics.Bitmap?>(null) }
    val undoHistory = remember { mutableStateListOf<android.graphics.Bitmap>() }
    val redoHistory = remember { mutableStateListOf<android.graphics.Bitmap>() }

    var activeTool by remember { mutableStateOf(CutoutTool.LASSO) }
    var showLibraryTab by remember { mutableStateOf(false) }
    var brushRadius by remember { mutableFloatStateOf(0.045f) }
    var brushHardness by remember { mutableFloatStateOf(0.75f) }
    var featherPx by remember { mutableFloatStateOf(2f) }
    var defringePx by remember { mutableIntStateOf(1) }
    var backdrop by remember { mutableStateOf(CutoutBackdrop.CHECKER) }
    var invertLasso by remember { mutableStateOf(false) }
    var tolerance by remember { mutableFloatStateOf(0.18f) }
    var isProcessing by remember { mutableStateOf(false) }
    var statusMessage by remember { mutableStateOf<String?>(null) }

    var savedCutouts by remember { mutableStateOf<List<CutoutItem>>(emptyList()) }
    var showSaveDialog by remember { mutableStateOf(false) }
    var cutoutNameInput by remember { mutableStateOf("My Cutout") }
    var saveOutlineColor by remember { mutableStateOf<Int?>(null) }
    var saveOutlineWidth by remember { mutableFloatStateOf(12f) }

    val livePoints = remember { mutableStateListOf<Pair<Float, Float>>() }
    var activeCursor by remember { mutableStateOf<Offset?>(null) }
    var viewZoom by remember { mutableFloatStateOf(1f) }
    var viewPanX by remember { mutableFloatStateOf(0f) }
    var viewPanY by remember { mutableFloatStateOf(0f) }
    var isComparingOriginal by remember { mutableStateOf(false) }
    val currentViewZoom by rememberUpdatedState(viewZoom)
    val currentBrushHardness by rememberUpdatedState(brushHardness)

    fun refreshLibrary() {
        scope.launch {
            savedCutouts = withContext(Dispatchers.IO) {
                CutoutEngine.listCutouts(mediaFileManager.cutoutsDir)
            }
        }
    }

    fun pushWorkingBitmap(next: android.graphics.Bitmap) {
        workingBitmap?.let { cur ->
            undoHistory.add(cur)
            if (undoHistory.size > 12) undoHistory.removeAt(0)
        }
        redoHistory.clear()
        workingBitmap = next
    }

    fun loadImageFromPath(path: String) {
        scope.launch {
            isProcessing = true
            val decoded = withContext(Dispatchers.IO) {
                CutoutEngine.decodeWorkingBitmap(path, maxDim = 1080)
            }
            if (decoded != null) {
                originalBitmap = decoded
                workingBitmap = decoded.copy(android.graphics.Bitmap.Config.ARGB_8888, true)
                undoHistory.clear()
                redoHistory.clear()
                showLibraryTab = false
                viewZoom = 1f; viewPanX = 0f; viewPanY = 0f
                isComparingOriginal = false
                statusMessage = "Loaded photo — pick a tool below (pinch to zoom)"
            } else {
                statusMessage = "Could not load selected image"
            }
            isProcessing = false
        }
    }

    LaunchedEffect(Unit) {
        refreshLibrary()
        if (!initialImagePath.isNullOrBlank()) {
            loadImageFromPath(initialImagePath)
        }
    }

    val photoPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                isProcessing = true
                runCatching {
                    val (file, name) = mediaFileManager.copyUriToPrivateStorage(uri, defaultExtension = "png")
                    cutoutNameInput = name.substringBeforeLast(".").take(22).ifBlank { "My Cutout" }
                    file.absolutePath
                }.onSuccess { path ->
                    loadImageFromPath(path)
                }.onFailure {
                    isProcessing = false
                    statusMessage = "Failed to import photo"
                }
            }
        }
    }

    val panelState = rememberPersistedPanelState("cutout")

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        val totalHeightDp = maxHeight
        val defaultPanelHeightDp = (totalHeightDp * 0.23f).coerceIn(160.dp, 210.dp)
        val expandedPanelHeightDp = (totalHeightDp * 0.46f).coerceIn(280.dp, 400.dp)
        val minPanelHeightDp = 116.dp
        val maxPanelHeightDp = (totalHeightDp * 0.52f).coerceAtLeast(expandedPanelHeightDp)
        val basePanelHeightDp = if (panelState.isExpanded) expandedPanelHeightDp else defaultPanelHeightDp
        val targetPanelHeightDp = (basePanelHeightDp + panelState.heightOffsetDp.dp)
            .coerceIn(minPanelHeightDp, maxPanelHeightDp)
        var isDraggingPanel by remember { mutableStateOf(false) }
        val animatedPanelHeightDp by animateDpAsState(
            targetValue = targetPanelHeightDp,
            animationSpec = tween(durationMillis = if (isDraggingPanel) 0 else 200),
            label = "cutout_panel_height"
        )
        val resolvedPanelHeightDp = if (isDraggingPanel) targetPanelHeightDp else animatedPanelHeightDp

        Column(modifier = Modifier.fillMaxSize()) {
        // Top Toolbar — two-tier layout prevents overflow on narrow phone screens
        Surface(color = MaterialTheme.colorScheme.surface, tonalElevation = 2.dp) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("cutout_back_btn")) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                    Text(
                        text = "Cutout Studio",
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f).padding(horizontal = 6.dp)
                    )
                    Button(
                        onClick = { showSaveDialog = true },
                        enabled = workingBitmap != null && !isProcessing,
                        colors = ButtonDefaults.buttonColors(containerColor = ElectricCyan, contentColor = Color(0xFF06161F)),
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                        modifier = Modifier.padding(end = 6.dp).testTag("cutout_save_btn")
                    ) {
                        Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Save", style = MaterialTheme.typography.labelLarge, maxLines = 1, softWrap = false)
                    }
                }
                Surface(color = MaterialTheme.colorScheme.surfaceContainerLow, modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        IconButton(
                            onClick = {
                                photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            },
                            modifier = Modifier.testTag("cutout_pick_photo_btn")
                        ) {
                            Icon(Icons.Rounded.AddPhotoAlternate, contentDescription = "Open photo")
                        }
                        IconButton(
                            onClick = {
                                if (undoHistory.isNotEmpty()) {
                                    StudioHaptics.tick(hapticView)
                                    workingBitmap?.let { redoHistory.add(it) }
                                    workingBitmap = undoHistory.removeAt(undoHistory.lastIndex)
                                }
                            },
                            enabled = undoHistory.isNotEmpty(),
                            modifier = Modifier.testTag("cutout_undo_btn")
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.Undo, contentDescription = "Undo")
                        }
                        IconButton(
                            onClick = {
                                if (redoHistory.isNotEmpty()) {
                                    StudioHaptics.tick(hapticView)
                                    workingBitmap?.let { undoHistory.add(it) }
                                    workingBitmap = redoHistory.removeAt(redoHistory.lastIndex)
                                }
                            },
                            enabled = redoHistory.isNotEmpty(),
                            modifier = Modifier.testTag("cutout_redo_btn")
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.Redo, contentDescription = "Redo")
                        }
                        IconButton(
                            onClick = { isComparingOriginal = !isComparingOriginal },
                            enabled = originalBitmap != null && workingBitmap != null,
                            modifier = Modifier.testTag("cutout_compare_btn")
                        ) {
                            Icon(
                                Icons.Rounded.Compare,
                                contentDescription = "Compare original",
                                tint = if (isComparingOriginal) ElectricCyan else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(
                            onClick = {
                                originalBitmap?.let { orig ->
                                    pushWorkingBitmap(orig.copy(android.graphics.Bitmap.Config.ARGB_8888, true))
                                    viewZoom = 1f; viewPanX = 0f; viewPanY = 0f
                                    statusMessage = "Reset to original"
                                }
                            },
                            enabled = originalBitmap != null && undoHistory.isNotEmpty()
                        ) {
                            Icon(Icons.Rounded.Refresh, contentDescription = "Reset cutout")
                        }
                    }
                }
            }
        }

        // Interactive Cutout Canvas
        BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .background(if (workingBitmap != null) Color(0xFF090C14) else MaterialTheme.colorScheme.surfaceContainerLowest)
                .padding(12.dp),
            contentAlignment = Alignment.Center
        ) {
            val bmp = workingBitmap
            if (bmp != null) {
                val maxW = constraints.maxWidth.toFloat().coerceAtLeast(1f)
                val maxH = constraints.maxHeight.toFloat().coerceAtLeast(1f)
                val imgAspect = bmp.width.toFloat() / bmp.height.coerceAtLeast(1)
                val boxAspect = maxW / maxH
                val drawRect = remember(maxW, maxH, imgAspect, boxAspect) {
                    if (imgAspect > boxAspect) {
                        val h = maxW / imgAspect
                        Rect(0f, (maxH - h) / 2f, maxW, (maxH + h) / 2f)
                    } else {
                        val w = maxH * imgAspect
                        Rect((maxW - w) / 2f, 0f, (maxW + w) / 2f, maxH)
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(RoundedCornerShape(8.dp))
                        .pointerInput(showLibraryTab) {
                            if (showLibraryTab) return@pointerInput
                            awaitEachGesture {
                                awaitFirstDown(requireUnconsumed = false)
                                do {
                                    val event = awaitPointerEvent()
                                    if (event.changes.count { it.pressed } >= 2) {
                                        val zoom = event.calculateZoom()
                                        val pan = event.calculatePan()
                                        val nextZoom = (viewZoom * zoom).coerceIn(1f, 4f)
                                        viewZoom = nextZoom
                                        if (nextZoom > 1.02f) {
                                            val maxOff = (nextZoom - 1f) * maxW * 0.45f
                                            val maxOffY = (nextZoom - 1f) * maxH * 0.45f
                                            viewPanX = (viewPanX + pan.x).coerceIn(-maxOff, maxOff)
                                            viewPanY = (viewPanY + pan.y).coerceIn(-maxOffY, maxOffY)
                                        } else {
                                            viewPanX = 0f; viewPanY = 0f
                                        }
                                        livePoints.clear()
                                        activeCursor = null
                                        event.changes.forEach { it.consume() }
                                    }
                                } while (event.changes.any { it.pressed })
                            }
                        }
                        .graphicsLayer {
                            scaleX = viewZoom
                            scaleY = viewZoom
                            translationX = viewPanX
                            translationY = viewPanY
                        }
                        .pointerInput(bmp, activeTool, tolerance, showLibraryTab, isComparingOriginal) {
                            if (showLibraryTab || isComparingOriginal) return@pointerInput
                            if (activeTool == CutoutTool.TAP_COLOR_ERASE || activeTool == CutoutTool.GLOBAL_COLOR_KEY) {
                                detectTapGestures { pos ->
                                    if (!drawRect.contains(pos) || isProcessing) return@detectTapGestures
                                    val nx = ((pos.x - drawRect.left) / drawRect.width).coerceIn(0f, 1f)
                                    val ny = ((pos.y - drawRect.top) / drawRect.height).coerceIn(0f, 1f)
                                    scope.launch {
                                        isProcessing = true
                                        val next = withContext(Dispatchers.Default) {
                                            CutoutEngine.floodEraseFromPoint(
                                                working = bmp,
                                                normX = nx,
                                                normY = ny,
                                                tolerance = tolerance,
                                                globalKey = activeTool == CutoutTool.GLOBAL_COLOR_KEY
                                            )
                                        }
                                        pushWorkingBitmap(next)
                                        isProcessing = false
                                        statusMessage = if (activeTool == CutoutTool.GLOBAL_COLOR_KEY) {
                                            "Removed matching color globally"
                                        } else {
                                            "Erased connected background region"
                                        }
                                    }
                                }
                            }
                        }
                        .pointerInput(bmp, originalBitmap, activeTool, brushRadius, featherPx, invertLasso, showLibraryTab, isComparingOriginal) {
                            if (showLibraryTab || isComparingOriginal) return@pointerInput
                            if (activeTool == CutoutTool.LASSO || activeTool == CutoutTool.ERASE_BRUSH || activeTool == CutoutTool.RESTORE_BRUSH) {
                                detectDragGestures(
                                    onDragStart = { start ->
                                        livePoints.clear()
                                        val touchOffsetPx = (36.dp.toPx() / currentViewZoom.coerceAtLeast(1f)).coerceAtLeast(10f)
                                        val offsetPos = if (activeTool == CutoutTool.ERASE_BRUSH || activeTool == CutoutTool.RESTORE_BRUSH) {
                                            Offset(start.x, (start.y - touchOffsetPx).coerceAtLeast(drawRect.top))
                                        } else start
                                        val nx = ((offsetPos.x - drawRect.left) / drawRect.width).coerceIn(0f, 1f)
                                        val ny = ((offsetPos.y - drawRect.top) / drawRect.height).coerceIn(0f, 1f)
                                        livePoints.add(nx to ny)
                                        activeCursor = offsetPos
                                    },
                                    onDrag = { change, _ ->
                                        if (change.isConsumed) return@detectDragGestures
                                        change.consume()
                                        val pos = change.position
                                        val touchOffsetPx = (36.dp.toPx() / currentViewZoom.coerceAtLeast(1f)).coerceAtLeast(10f)
                                        val offsetPos = if (activeTool == CutoutTool.ERASE_BRUSH || activeTool == CutoutTool.RESTORE_BRUSH) {
                                            Offset(pos.x, (pos.y - touchOffsetPx).coerceAtLeast(drawRect.top))
                                        } else pos
                                        val nx = ((offsetPos.x - drawRect.left) / drawRect.width).coerceIn(0f, 1f)
                                        val ny = ((offsetPos.y - drawRect.top) / drawRect.height).coerceIn(0f, 1f)
                                        livePoints.add(nx to ny)
                                        activeCursor = offsetPos
                                    },
                                    onDragEnd = {
                                        val pts = livePoints.toList()
                                        livePoints.clear()
                                        activeCursor = null
                                        val orig = originalBitmap ?: return@detectDragGestures
                                        if (pts.isEmpty() || isProcessing) return@detectDragGestures
                                        scope.launch {
                                            isProcessing = true
                                            val next = withContext(Dispatchers.Default) {
                                                when (activeTool) {
                                                    CutoutTool.LASSO -> CutoutEngine.applyLassoCutout(
                                                        working = bmp,
                                                        normalizedPoints = pts,
                                                        featherPx = featherPx,
                                                        invert = invertLasso
                                                    )
                                                    CutoutTool.ERASE_BRUSH -> CutoutEngine.applyBrushStroke(
                                                        working = bmp,
                                                        original = orig,
                                                        normalizedPoints = pts,
                                                        radiusFraction = brushRadius,
                                                        restore = false,
                                                        featherPx = featherPx,
                                                        brushHardness = currentBrushHardness
                                                    )
                                                    CutoutTool.RESTORE_BRUSH -> CutoutEngine.applyBrushStroke(
                                                        working = bmp,
                                                        original = orig,
                                                        normalizedPoints = pts,
                                                        radiusFraction = brushRadius,
                                                        restore = true,
                                                        featherPx = featherPx,
                                                        brushHardness = currentBrushHardness
                                                    )
                                                    else -> bmp
                                                }
                                            }
                                            pushWorkingBitmap(next)
                                            isProcessing = false
                                        }
                                    },
                                    onDragCancel = {
                                        livePoints.clear()
                                        activeCursor = null
                                    }
                                )
                            }
                        }
                ) {
                    val displayBmp = if (isComparingOriginal) (originalBitmap ?: bmp) else bmp
                    val imgBmp = remember(displayBmp) { displayBmp.asImageBitmap() }
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        // Preview backdrop drawn precisely beneath the fitted image rect
                        when (backdrop) {
                            CutoutBackdrop.CHECKER -> drawCheckerboard(drawRect, cellPx = 16.dp.toPx() / viewZoom.coerceAtLeast(1f))
                            CutoutBackdrop.BLACK -> drawRect(color = Color.Black, topLeft = drawRect.topLeft, size = drawRect.size)
                            CutoutBackdrop.WHITE -> drawRect(color = Color.White, topLeft = drawRect.topLeft, size = drawRect.size)
                            CutoutBackdrop.GREEN -> drawRect(color = Color(0xFF00E676), topLeft = drawRect.topLeft, size = drawRect.size)
                        }
                        drawImage(
                            image = imgBmp,
                            dstOffset = IntOffset(drawRect.left.roundToInt(), drawRect.top.roundToInt()),
                            dstSize = IntSize(drawRect.width.roundToInt().coerceAtLeast(1), drawRect.height.roundToInt().coerceAtLeast(1))
                        )

                        // Live gesture preview overlay
                        if (livePoints.size >= 2) {
                            val path = Path().apply {
                                moveTo(
                                    drawRect.left + livePoints[0].first * drawRect.width,
                                    drawRect.top + livePoints[0].second * drawRect.height
                                )
                                for (i in 1 until livePoints.size) {
                                    lineTo(
                                        drawRect.left + livePoints[i].first * drawRect.width,
                                        drawRect.top + livePoints[i].second * drawRect.height
                                    )
                                }
                                if (activeTool == CutoutTool.LASSO) close()
                            }
                            when (activeTool) {
                                CutoutTool.LASSO -> {
                                    drawPath(path, color = ElectricCyan.copy(alpha = 0.20f))
                                    drawPath(path, color = ElectricCyan, style = Stroke(width = 3.dp.toPx() / viewZoom, cap = StrokeCap.Round, join = StrokeJoin.Round))
                                }
                                CutoutTool.ERASE_BRUSH -> {
                                    val sw = brushRadius * minOf(drawRect.width, drawRect.height) * 2f
                                    drawPath(path, color = StudioCoral.copy(alpha = 0.45f), style = Stroke(width = sw, cap = StrokeCap.Round, join = StrokeJoin.Round))
                                }
                                CutoutTool.RESTORE_BRUSH -> {
                                    val sw = brushRadius * minOf(drawRect.width, drawRect.height) * 2f
                                    drawPath(path, color = StudioEmerald.copy(alpha = 0.45f), style = Stroke(width = sw, cap = StrokeCap.Round, join = StrokeJoin.Round))
                                }
                                else -> Unit
                            }
                        }

                        // Zoom-accurate high-contrast brush ring cursor
                        activeCursor?.let { cursor ->
                            if (activeTool == CutoutTool.ERASE_BRUSH || activeTool == CutoutTool.RESTORE_BRUSH) {
                                val r = brushRadius * minOf(drawRect.width, drawRect.height)
                                val ringColor = if (activeTool == CutoutTool.RESTORE_BRUSH) StudioEmerald else StudioCoral
                                val strokeW = 2.dp.toPx() / viewZoom
                                drawCircle(
                                    color = Color.Black.copy(alpha = 0.72f),
                                    radius = r,
                                    center = cursor,
                                    style = Stroke(width = strokeW * 2.1f)
                                )
                                drawCircle(
                                    color = ringColor,
                                    radius = r,
                                    center = cursor,
                                    style = Stroke(width = strokeW)
                                )
                                // Center precision crosshair
                                val crossArm = (5.dp.toPx() / viewZoom).coerceAtLeast(1.5f)
                                drawLine(
                                    color = ringColor,
                                    start = Offset(cursor.x - crossArm, cursor.y),
                                    end = Offset(cursor.x + crossArm, cursor.y),
                                    strokeWidth = strokeW * 0.75f
                                )
                                drawLine(
                                    color = ringColor,
                                    start = Offset(cursor.x, cursor.y - crossArm),
                                    end = Offset(cursor.x, cursor.y + crossArm),
                                    strokeWidth = strokeW * 0.75f
                                )
                                drawCircle(color = ringColor, radius = 2.dp.toPx() / viewZoom, center = cursor)
                            }
                        }
                    }
                }
                // Backdrop switcher chips (top-left) so white fringes / halos jump out immediately
                Surface(
                    color = Color(0xCC0D111D),
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f)),
                    modifier = Modifier.align(Alignment.TopStart).padding(4.dp)
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                    ) {
                        CutoutBackdrop.entries.forEach { bd ->
                            val selected = backdrop == bd
                            Box(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clickable {
                                        StudioHaptics.tick(hapticView)
                                        backdrop = bd
                                    }
                                    .testTag("cutout_bg_${bd.name.lowercase()}"),
                                contentAlignment = Alignment.Center
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(20.dp)
                                        .clip(CircleShape)
                                        .background(bd.swatchColor)
                                        .border(
                                            width = if (selected) 2.5.dp else 1.dp,
                                            color = if (selected) ElectricCyan else Color.White.copy(alpha = 0.4f),
                                            shape = CircleShape
                                        )
                                )
                            }
                        }
                    }
                }
                Row(
                    modifier = Modifier.align(Alignment.TopEnd).padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (isComparingOriginal) {
                        Surface(color = Color(0xCC0D111D), shape = RoundedCornerShape(50)) {
                            Text("ORIGINAL", style = MaterialTheme.typography.labelSmall, color = ElectricCyan, modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp))
                        }
                    }
                    listOf(1f to "1×", 2f to "2×", 3f to "3×", 4f to "4×").forEach { (z, lbl) ->
                        Surface(
                            onClick = {
                                StudioHaptics.tick(hapticView)
                                viewZoom = z
                                if (z <= 1.05f) { viewPanX = 0f; viewPanY = 0f }
                            },
                            color = if (kotlin.math.abs(viewZoom - z) < 0.25f) ElectricCyan.copy(alpha = 0.28f) else Color(0xBB0D111D),
                            shape = RoundedCornerShape(50),
                            border = BorderStroke(1.dp, ElectricCyan.copy(alpha = if (kotlin.math.abs(viewZoom - z) < 0.25f) 0.9f else 0.4f)),
                            modifier = Modifier.minimumInteractiveComponentSize().testTag("cutout_zoom_${lbl.removeSuffix("×")}x")
                        ) {
                            Text(
                                lbl,
                                style = MaterialTheme.typography.labelSmall,
                                color = ElectricCyan,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            } else {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(24.dp)
                ) {
                    Icon(Icons.Rounded.ContentCut, contentDescription = null, tint = ElectricCyan, modifier = Modifier.size(48.dp))
                    Spacer(Modifier.height(10.dp))
                    Text("Cutout Studio & BG Eraser", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "Slice out reaction faces with Lasso, Erase/Restore brushes, or tap to remove white/green backgrounds — 100% offline.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(16.dp))
                    Button(
                        onClick = {
                            photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = ElectricViolet),
                        modifier = Modifier.testTag("cutout_import_empty_btn")
                    ) {
                        Icon(Icons.Rounded.AddPhotoAlternate, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Pick Photo to Cut Out")
                    }
                }
            }

            if (isProcessing) {
                Surface(
                    color = Color(0xCC0D111D),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.align(Alignment.Center)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), color = ElectricCyan, strokeWidth = 2.dp)
                        Text("Processing cutout…", color = Color.White, style = MaterialTheme.typography.labelLarge)
                    }
                }
            }

            StudioStatusPill(
                message = statusMessage,
                onDismiss = { statusMessage = null },
                compact = true,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 6.dp)
            )
        }

        EditorPanelResizeHandle(
            isExpanded = panelState.isExpanded,
            onToggleExpand = { panelState.toggleExpanded() },
            onDragDeltaDp = { deltaDp ->
                panelState.updateOffset(
                    (panelState.heightOffsetDp + deltaDp.value)
                        .coerceIn(
                            (minPanelHeightDp - basePanelHeightDp).value,
                            (maxPanelHeightDp - basePanelHeightDp).value
                        )
                )
            },
            onResetHeight = { panelState.reset() },
            onDragStateChange = { isDraggingPanel = it },
            testTagPrefix = "cutout_panel_resize"
        )

        // Contextual Tool Controls Panel (responsive & drag-resizable)
        val panelBgFade = MaterialTheme.colorScheme.surface
        Surface(
            color = panelBgFade,
            tonalElevation = 3.dp,
            modifier = Modifier
                .fillMaxWidth()
                .height(resolvedPanelHeightDp)
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
            Crossfade(
                targetState = showLibraryTab to activeTool,
                animationSpec = tween(150),
                label = "cutout_tool_crossfade"
            ) { (isLibrary, currentTool) ->
            if (isLibrary) {
                MyCutoutsPanel(
                    cutouts = savedCutouts,
                    insertLabel = insertActionLabel ?: "Edit",
                    onSelect = { item ->
                        if (onCutoutSavedAndInsert != null) {
                            onCutoutSavedAndInsert(item.file.absolutePath, item.name)
                        } else {
                            loadImageFromPath(item.file.absolutePath)
                        }
                    },
                    onDelete = { item ->
                        scope.launch {
                            withContext(Dispatchers.IO) { CutoutEngine.deleteCutout(item) }
                            refreshLibrary()
                            statusMessage = "Deleted \"${item.name}\""
                        }
                    }
                )
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    val runEdgeCleanup: () -> Unit = {
                        val cur = workingBitmap
                        if (cur != null && !isProcessing) {
                            StudioHaptics.confirm(hapticView)
                            scope.launch {
                                isProcessing = true
                                val px = defringePx
                                val next = withContext(Dispatchers.Default) {
                                    CutoutEngine.contractAndDefringe(cur, px)
                                }
                                pushWorkingBitmap(next)
                                isProcessing = false
                                statusMessage = "Defringed halo edges (${px}px)"
                            }
                        }
                    }
                    val runGlobalFeather: () -> Unit = {
                        val cur = workingBitmap
                        if (cur != null && !isProcessing && featherPx >= 0.75f) {
                            StudioHaptics.confirm(hapticView)
                            scope.launch {
                                isProcessing = true
                                val f = featherPx
                                val next = withContext(Dispatchers.Default) {
                                    CutoutEngine.applyGlobalEdgeFeather(cur, f)
                                }
                                pushWorkingBitmap(next)
                                isProcessing = false
                                statusMessage = "Applied ${f.toInt()}px global edge feather"
                            }
                        }
                    }
                    when (currentTool) {
                        CutoutTool.LASSO -> {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    "Draw a loop around subject",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.secondary
                                )
                                FilterChip(
                                    selected = invertLasso,
                                    onClick = {
                                        StudioHaptics.tick(hapticView)
                                        invertLasso = !invertLasso
                                    },
                                    label = { Text(if (invertLasso) "Erase Inside" else "Keep Inside") }
                                )
                            }
                            ResettableSliderRow(
                                label = "Global Edge Feather",
                                valueText = "${featherPx.toInt()}px",
                                value = featherPx,
                                defaultValue = 2f,
                                onValueChange = { featherPx = it },
                                valueRange = 0f..20f,
                                resetEpsilon = 0.25f,
                                sliderTestTag = "cutout_lasso_feather_slider",
                                resetTestTag = "cutout_lasso_feather_reset"
                            )
                        }
                        CutoutTool.ERASE_BRUSH, CutoutTool.RESTORE_BRUSH -> {
                            Text(
                                if (activeTool == CutoutTool.RESTORE_BRUSH) "Paint to restore original pixels"
                                else "Paint to erase background manually",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (activeTool == CutoutTool.RESTORE_BRUSH) StudioEmerald else ElectricCyan
                            )
                            ResettableSliderRow(
                                label = "Brush Size",
                                valueText = "${(brushRadius * 1000).toInt()}",
                                value = brushRadius,
                                defaultValue = 0.045f,
                                onValueChange = { brushRadius = it },
                                valueRange = 0.015f..0.12f,
                                resetEpsilon = 0.002f,
                                sliderTestTag = "cutout_brush_size_slider",
                                resetTestTag = "cutout_brush_size_reset"
                            )
                            ResettableSliderRow(
                                label = "Brush Hardness",
                                valueText = "${(brushHardness * 100).toInt()}%",
                                value = brushHardness,
                                defaultValue = 0.75f,
                                onValueChange = { brushHardness = it },
                                valueRange = 0f..1f,
                                resetEpsilon = 0.03f,
                                sliderTestTag = "cutout_brush_hardness_slider",
                                resetTestTag = "cutout_brush_hardness_reset"
                            )
                            ResettableSliderRow(
                                label = "Global Edge Feather",
                                valueText = "${featherPx.toInt()}px",
                                value = featherPx,
                                defaultValue = 2f,
                                onValueChange = { featherPx = it },
                                valueRange = 0f..20f,
                                resetEpsilon = 0.25f,
                                sliderTestTag = "cutout_feather_slider",
                                resetTestTag = "cutout_feather_reset"
                            )
                        }
                        CutoutTool.TAP_COLOR_ERASE, CutoutTool.GLOBAL_COLOR_KEY -> {
                            val bgRowScroll = rememberScrollState()
                            val bgRowFade = MaterialTheme.colorScheme.surface
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScrollFade(bgRowScroll, bgRowFade)
                                    .horizontalScroll(bgRowScroll),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Quick BG:", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                                FilterChip(
                                    selected = false,
                                    enabled = workingBitmap != null && !isProcessing,
                                    onClick = {
                                        val cur = workingBitmap ?: return@FilterChip
                                        scope.launch {
                                            isProcessing = true
                                            val next = withContext(Dispatchers.Default) {
                                                CutoutEngine.removeEdgeBackground(cur, tolerance)
                                            }
                                            pushWorkingBitmap(next)
                                            isProcessing = false
                                            statusMessage = "Auto-removed outer edge background"
                                        }
                                    },
                                    label = { Text("Auto Edges", maxLines = 1, softWrap = false) },
                                    modifier = Modifier.testTag("cutout_auto_edge_bg_btn")
                                )
                                listOf(
                                    "White" to android.graphics.Color.WHITE,
                                    "Green" to android.graphics.Color.GREEN,
                                    "Black" to android.graphics.Color.BLACK
                                ).forEach { (label, colorInt) ->
                                    FilterChip(
                                        selected = false,
                                        enabled = workingBitmap != null && !isProcessing,
                                        onClick = {
                                            val cur = workingBitmap ?: return@FilterChip
                                            scope.launch {
                                                isProcessing = true
                                                val next = withContext(Dispatchers.Default) {
                                                    CutoutEngine.removeColorGlobal(cur, colorInt, tolerance)
                                                }
                                                pushWorkingBitmap(next)
                                                isProcessing = false
                                                statusMessage = "Removed $label background"
                                            }
                                        },
                                        label = { Text(label) }
                                    )
                                }
                            }
                            ResettableSliderRow(
                                label = "Color Tolerance",
                                valueText = "${(tolerance * 100).toInt()}%",
                                value = tolerance,
                                defaultValue = 0.18f,
                                onValueChange = { tolerance = it },
                                valueRange = 0.04f..0.55f,
                                resetEpsilon = 0.01f,
                                sliderTestTag = "cutout_tolerance_slider",
                                resetTestTag = "cutout_tolerance_reset"
                            )
                        }
                    }
                    // Shared Halo / Defringe (1-3px) & Global Edge Feather actions
                    val haloScroll = rememberScrollState()
                    val haloFade = MaterialTheme.colorScheme.surface
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScrollFade(haloScroll, haloFade)
                            .horizontalScroll(haloScroll)
                    ) {
                        Text("Halo Fix:", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                        listOf(1, 2, 3).forEach { px ->
                            FilterChip(
                                selected = defringePx == px,
                                onClick = {
                                    StudioHaptics.tick(hapticView)
                                    defringePx = px
                                },
                                label = { Text("${px}px") },
                                modifier = Modifier.testTag("cutout_defringe_${px}px")
                            )
                        }
                        FilterChip(
                            selected = false,
                            enabled = workingBitmap != null && !isProcessing,
                            onClick = runEdgeCleanup,
                            label = { Text("Defringe", maxLines = 1, softWrap = false) },
                            modifier = Modifier.testTag("cutout_defringe_apply_btn")
                        )
                        FilterChip(
                            selected = false,
                            enabled = workingBitmap != null && !isProcessing && featherPx >= 0.75f,
                            onClick = runGlobalFeather,
                            label = { Text("Smooth Edge", maxLines = 1, softWrap = false) },
                            modifier = Modifier.testTag("cutout_apply_feather_btn")
                        )
                    }
                }
            }
            }
            VerticalBottomScrollFade(
                fadeColor = panelBgFade,
                modifier = Modifier.align(Alignment.BottomCenter)
            )
            }
        }

        // Bottom Tool Strip
        val toolStripColor = MaterialTheme.colorScheme.surfaceContainerLow
        val toolStripScroll = rememberScrollState()
        Surface(
            color = toolStripColor,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScrollFade(toolStripScroll, toolStripColor)
                    .horizontalScroll(toolStripScroll)
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                CutoutTab("Lasso", Icons.Rounded.ContentCut, !showLibraryTab && activeTool == CutoutTool.LASSO, "cutout_tab_lasso") {
                    showLibraryTab = false; activeTool = CutoutTool.LASSO
                }
                CutoutTab("Erase", Icons.Rounded.AutoFixHigh, !showLibraryTab && activeTool == CutoutTool.ERASE_BRUSH, "cutout_tab_erase") {
                    showLibraryTab = false; activeTool = CutoutTool.ERASE_BRUSH
                }
                CutoutTab("Restore", Icons.Rounded.Healing, !showLibraryTab && activeTool == CutoutTool.RESTORE_BRUSH, "cutout_tab_restore") {
                    showLibraryTab = false; activeTool = CutoutTool.RESTORE_BRUSH
                }
                CutoutTab("Tap BG", Icons.Rounded.Brush, !showLibraryTab && activeTool == CutoutTool.TAP_COLOR_ERASE, "cutout_tab_tapbg") {
                    showLibraryTab = false; activeTool = CutoutTool.TAP_COLOR_ERASE
                }
                CutoutTab("Color Key", Icons.Rounded.Colorize, !showLibraryTab && activeTool == CutoutTool.GLOBAL_COLOR_KEY, "cutout_tab_key") {
                    showLibraryTab = false; activeTool = CutoutTool.GLOBAL_COLOR_KEY
                }
                CutoutTab("My Cutouts (${savedCutouts.size})", Icons.Rounded.Collections, showLibraryTab, "cutout_tab_library") {
                    showLibraryTab = true; refreshLibrary()
                }
            }
        }
        }
    }

    if (showSaveDialog) {
        AlertDialog(
            onDismissRequest = { showSaveDialog = false },
            title = { Text("Save Transparent Cutout") },
            text = {
                Column(
                    modifier = Modifier
                        .verticalScroll(rememberScrollState())
                        .imePadding(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        "Saved locally as a trimmed PNG in My Cutouts for instant reuse in images & video PiP.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = cutoutNameInput,
                        onValueChange = { cutoutNameInput = it },
                        label = { Text("Cutout name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("cutout_name_input")
                    )
                    Text("Sticker Die-Cut Border (optional)", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary)
                    val borderScroll = rememberScrollState()
                    val borderFade = MaterialTheme.colorScheme.surfaceContainerHigh
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScrollFade(borderScroll, borderFade)
                            .horizontalScroll(borderScroll)
                    ) {
                        val borderChoices = listOf(
                            "Off" to null,
                            "White" to android.graphics.Color.WHITE,
                            "Gold" to 0xFFFFD43BL.toInt(),
                            "Cyan" to 0xFF00E5FFL.toInt(),
                            "Black" to 0xFF111520L.toInt()
                        )
                        borderChoices.forEach { (label, colorVal) ->
                            FilterChip(
                                selected = saveOutlineColor == colorVal,
                                onClick = { saveOutlineColor = colorVal },
                                label = { Text(label, maxLines = 1, softWrap = false) },
                                modifier = Modifier.testTag("cutout_save_border_${label.lowercase()}")
                            )
                        }
                    }
                    if (saveOutlineColor != null) {
                        Text("Border Thickness: ${saveOutlineWidth.toInt()}px", style = MaterialTheme.typography.labelSmall)
                        Slider(
                            value = saveOutlineWidth,
                            onValueChange = { saveOutlineWidth = it },
                            valueRange = 4f..24f
                        )
                    }
                    Button(
                        onClick = {
                            val bmp = workingBitmap ?: return@Button
                            val name = cutoutNameInput.ifBlank { "WA Sticker" }
                            val outlineCol = saveOutlineColor
                            val outlineW = saveOutlineWidth
                            showSaveDialog = false
                            scope.launch {
                                isProcessing = true
                                val stickerResult = withContext(Dispatchers.IO) {
                                    runCatching {
                                        val prepared = if (outlineCol != null) {
                                            CutoutEngine.applyStickerOutline(bmp, outlineW, outlineCol)
                                        } else bmp
                                        val trimmed = CutoutEngine.trimTransparentBounds(prepared, paddingPx = 8)
                                        val sq = android.graphics.Bitmap.createBitmap(512, 512, android.graphics.Bitmap.Config.ARGB_8888)
                                        try {
                                            val c = android.graphics.Canvas(sq)
                                            val sc = minOf(480f / trimmed.width.coerceAtLeast(1), 480f / trimmed.height.coerceAtLeast(1))
                                            val dw = trimmed.width * sc
                                            val dh = trimmed.height * sc
                                            c.drawBitmap(trimmed, null, android.graphics.RectF((512f - dw) / 2f, (512f - dh) / 2f, (512f + dw) / 2f, (512f + dh) / 2f), android.graphics.Paint(android.graphics.Paint.FILTER_BITMAP_FLAG))
                                            val out = mediaFileManager.createExportFile("${name}_sticker", "webp")
                                            java.io.FileOutputStream(out).use { fos ->
                                                val cf = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R) {
                                                    android.graphics.Bitmap.CompressFormat.WEBP_LOSSY
                                                } else {
                                                    @Suppress("DEPRECATION")
                                                    android.graphics.Bitmap.CompressFormat.WEBP
                                                }
                                                sq.compress(cf, 86, fos)
                                            }
                                            mediaFileManager.saveFileToGallery(out, "image/webp", out.name)
                                            CutoutEngine.saveCutoutPng(mediaFileManager.cutoutsDir, name, prepared)
                                            out
                                        } finally {
                                            if (trimmed !== prepared) trimmed.recycle()
                                            if (prepared !== bmp) prepared.recycle()
                                            sq.recycle()
                                        }
                                    }
                                }
                                isProcessing = false
                                stickerResult.onSuccess { stickerFile ->
                                    refreshLibrary()
                                    statusMessage = "Saved WA Sticker (${stickerFile.name})"
                                    mediaFileManager.shareExportedFile(stickerFile.absolutePath, "image/webp")
                                }.onFailure { err ->
                                    statusMessage = "WA Sticker failed: ${err.localizedMessage ?: "unknown error"}"
                                }
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = StudioEmerald, contentColor = Color(0xFF041C14)),
                        modifier = Modifier.fillMaxWidth().testTag("cutout_export_wa_sticker_btn")
                    ) {
                        Text("Save & Share as WA Sticker (512×512)")
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val bmp = workingBitmap ?: return@Button
                        val name = cutoutNameInput.ifBlank { "My Cutout" }
                        val outlineCol = saveOutlineColor
                        val outlineW = saveOutlineWidth
                        showSaveDialog = false
                        scope.launch {
                            isProcessing = true
                            val saved = withContext(Dispatchers.IO) {
                                val prepared = if (outlineCol != null) {
                                    CutoutEngine.applyStickerOutline(bmp, outlineW, outlineCol)
                                } else bmp
                                try {
                                    CutoutEngine.saveCutoutPng(mediaFileManager.cutoutsDir, name, prepared)
                                } finally {
                                    if (prepared !== bmp) prepared.recycle()
                                }
                            }
                            isProcessing = false
                            refreshLibrary()
                            if (onCutoutSavedAndInsert != null) {
                                onCutoutSavedAndInsert(saved.absolutePath, name)
                            } else {
                                showLibraryTab = true
                                statusMessage = "Saved \"$name\" to My Cutouts"
                            }
                        }
                    },
                    modifier = Modifier.testTag("cutout_confirm_save_btn")
                ) {
                    Text(insertActionLabel ?: "Save to Library")
                }
            },
            dismissButton = {
                TextButton(onClick = { showSaveDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun MyCutoutsPanel(
    cutouts: List<CutoutItem>,
    insertLabel: String,
    onSelect: (CutoutItem) -> Unit,
    onDelete: (CutoutItem) -> Unit
) {
    if (cutouts.isEmpty()) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(
                "No saved cutouts yet. Cut out a photo & tap Save!",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        return
    }
    LazyRow(
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxSize()
    ) {
        items(cutouts, key = { it.id }) { item ->
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.width(108.dp)
            ) {
                Column(
                    modifier = Modifier.padding(6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier
                            .size(66.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color(0xFF1A2030))
                            .clickable { onSelect(item) },
                        contentAlignment = Alignment.Center
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            drawCheckerboard(Rect(0f, 0f, size.width, size.height), cellPx = 8.dp.toPx())
                        }
                        AsyncImage(
                            model = item.file,
                            contentDescription = item.name,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxSize().padding(3.dp)
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        item.name,
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            insertLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = ElectricCyan,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clickable { onSelect(item) }
                                .padding(horizontal = 4.dp, vertical = 2.dp)
                        )
                        IconButton(onClick = { onDelete(item) }) {
                            Icon(Icons.Rounded.Delete, contentDescription = "Delete ${item.name}", tint = StudioCoral, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CutoutTab(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    testTag: String,
    onClick: () -> Unit
) {
    val hapticView = LocalView.current
    val pillColor by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
        animationSpec = tween(160),
        label = "cutout_tab_pill"
    )
    val contentColor by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant,
        animationSpec = tween(160),
        label = "cutout_tab_content"
    )
    Surface(
        onClick = {
            if (!selected) StudioHaptics.tick(hapticView)
            onClick()
        },
        shape = RoundedCornerShape(12.dp),
        color = pillColor,
        modifier = Modifier.testTag(testTag)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                icon,
                contentDescription = label,
                tint = contentColor,
                modifier = Modifier.size(19.dp)
            )
            Spacer(Modifier.height(2.dp))
            Text(
                label,
                style = MaterialTheme.typography.labelSmall,
                color = contentColor,
                maxLines = 1
            )
        }
    }
}

private enum class CutoutBackdrop(val label: String, val swatchColor: Color) {
    CHECKER("Checker", Color(0xFF475569)),
    BLACK("Black", Color(0xFF000000)),
    WHITE("White", Color(0xFFFFFFFF)),
    GREEN("Green", Color(0xFF00E676))
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawCheckerboard(rect: Rect, cellPx: Float) {
    val c1 = Color(0xFF1F2533)
    val c2 = Color(0xFF2B3346)
    val cols = (rect.width / cellPx).toInt() + 1
    val rows = (rect.height / cellPx).toInt() + 1
    for (r in 0 until rows) {
        val top = rect.top + r * cellPx
        val h = minOf(cellPx, rect.bottom - top)
        if (h <= 0f) continue
        for (c in 0 until cols) {
            val left = rect.left + c * cellPx
            val w = minOf(cellPx, rect.right - left)
            if (w <= 0f) continue
            drawRect(
                color = if ((r + c) % 2 == 0) c1 else c2,
                topLeft = Offset(left, top),
                size = Size(w, h)
            )
        }
    }
}
