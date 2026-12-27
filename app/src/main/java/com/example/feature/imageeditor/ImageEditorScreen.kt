package com.example.feature.imageeditor

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateRotation
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Redo
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.Compare
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.GridOn
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.cutout.CutoutEngine
import com.example.core.cutout.CutoutItem
import com.example.core.rendering.ImageRenderEngine
import com.example.core.storage.MediaFileManager
import com.example.domain.model.AppFont
import com.example.domain.model.BrushStyle
import com.example.domain.model.DrawingLayer
import com.example.domain.model.DrawingStroke
import com.example.domain.model.ImageExportFormat
import com.example.domain.model.StrokePoint
import com.example.domain.model.TemplateCategory
import com.example.feature.export.ImageExportSheet
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.ElectricViolet
import com.example.ui.theme.StudioCoral
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun ImageEditorScreen(
    state: ImageEditorUiState,
    viewModel: ImageEditorViewModel,
    fonts: List<AppFont>,
    renderEngine: ImageRenderEngine,
    mediaFileManager: MediaFileManager,
    defaultFormat: ImageExportFormat,
    defaultQuality: Int,
    defaultSaveToGallery: Boolean,
    creatorHandle: String = "",
    onOpenCutoutStudio: (String?) -> Unit = {},
    onBack: () -> Unit,
    onShareFile: (String, String) -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler { onBack() }

    var showExportSheet by remember { mutableStateOf(false) }
    var showSaveTemplateDialog by remember { mutableStateOf(false) }
    var templateTitleInput by remember { mutableStateOf("") }
    var templateCategoryInput by remember { mutableStateOf(TemplateCategory.SOCIAL_MEDIA) }
    var pendingCameraPath by remember { mutableStateOf<String?>(null) }

    // Active freehand stroke + committed strokes awaiting the async bitmap render (eliminates flicker!)
    val liveStrokePoints = remember { mutableStateListOf<StrokePoint>() }
    val pendingStrokes = remember { mutableStateListOf<DrawingStroke>() }
    var activeCursorPos by remember { mutableStateOf<Offset?>(null) }
    var docStrokeSignature by remember { mutableIntStateOf(0) }

    // Smooth 60fps gesture preview delta for layer drag/pinch/rotate (committed once on release)
    var gesturePanX by remember { mutableFloatStateOf(0f) }
    var gesturePanY by remember { mutableFloatStateOf(0f) }
    var gestureScale by remember { mutableFloatStateOf(1f) }
    var gestureRotation by remember { mutableFloatStateOf(0f) }
    var isDraggingLayer by remember { mutableStateOf(false) }

    // Canvas pinch-to-zoom for fine edits when no layer is selected
    var canvasZoom by remember { mutableFloatStateOf(1f) }
    var canvasPanX by remember { mutableFloatStateOf(0f) }
    var canvasPanY by remember { mutableFloatStateOf(0f) }

    val basePhotoPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri -> if (uri != null) viewModel.importBasePhotoFromUri(uri) }

    val overlayPhotoPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri -> if (uri != null) viewModel.importOverlayPhotoFromUri(uri) }

    val textTexturePicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri -> if (uri != null) viewModel.importTextTextureFromUri(uri) }

    var snapCenterX by remember { mutableStateOf(false) }
    var snapCenterY by remember { mutableStateOf(false) }
    var savedCutouts by remember { mutableStateOf<List<CutoutItem>>(emptyList()) }
    var lastTapTimeMs by remember { mutableStateOf(0L) }
    var lastTapLayerId by remember { mutableStateOf<String?>(null) }
    var quickEditLayerId by remember { mutableStateOf<String?>(null) }
    var quickEditText by remember { mutableStateOf("") }

    LaunchedEffect(state.activeTool) {
        if (state.activeTool == "PHOTO") {
            savedCutouts = withContext(Dispatchers.IO) {
                CutoutEngine.listCutouts(mediaFileManager.cutoutsDir)
            }
        }
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.TakePicture()
    ) { success ->
        val path = pendingCameraPath
        if (success && path != null) {
            viewModel.setBasePhotoPath(path)
        }
    }

    val doc = state.document
    val previewAspect = (doc.canvasWidthPx.toFloat() / doc.canvasHeightPx.coerceAtLeast(1)).coerceIn(0.45f, 2.2f)
    val currentStrokeCount = remember(doc.layers) {
        doc.layers.filterIsInstance<DrawingLayer>().sumOf { it.strokes.size }
    }

    // Separate static preview and active layer bitmap for true PicsArt-grade live dragging & eyedropper sampling
    var rawBaseBitmap by remember { mutableStateOf<android.graphics.Bitmap?>(null) }
    var previewBitmap by remember { mutableStateOf<ImageBitmap?>(null) }
    var activeLayerBitmap by remember { mutableStateOf<ImageBitmap?>(null) }
    var renderedStrokeCount by remember { mutableIntStateOf(0) }
    LaunchedEffect(doc, state.selectedLayerId, fonts, previewAspect, state.activeTool, state.isCropModeActive, state.isComparingOriginal) {
        val targetW = if (previewAspect >= 1f) 720 else (720 * previewAspect).toInt().coerceAtLeast(320)
        val targetH = (targetW / previewAspect).toInt().coerceAtLeast(320)
        val selLayer = doc.layers.find { it.id == state.selectedLayerId }
        val splitActiveLayer = !state.isComparingOriginal && selLayer != null && selLayer !is DrawingLayer && state.activeTool != "DRAW" && !state.isCropModeActive && selLayer.isVisible
        val (baseBmp, layerBmp) = withContext(Dispatchers.Default) {
            val renderDoc = if (state.isComparingOriginal) {
                doc.copy(
                    baseAdjustments = com.example.domain.model.ImageAdjustments(),
                    layers = emptyList(),
                    showSafeArea = false
                )
            } else doc
            val base = renderEngine.renderDocumentToBitmap(
                document = renderDoc,
                targetWidthPx = targetW,
                targetHeightPx = targetH,
                customFonts = fonts,
                selectedLayerId = null,
                drawSafeArea = if (state.isComparingOriginal) false else doc.showSafeArea,
                excludedLayerId = if (splitActiveLayer) selLayer?.id else null
            )
            val lyr = if (splitActiveLayer && selLayer != null) {
                renderEngine.renderSingleLayerToBitmap(
                    document = doc,
                    layer = selLayer,
                    targetWidthPx = targetW,
                    targetHeightPx = targetH,
                    customFonts = fonts,
                    showSelectionBox = true
                )
            } else null
            base to lyr
        }
        rawBaseBitmap = baseBmp
        previewBitmap = baseBmp.asImageBitmap()
        activeLayerBitmap = layerBmp?.asImageBitmap()
        renderedStrokeCount = currentStrokeCount
        if (pendingStrokes.isNotEmpty()) {
            pendingStrokes.clear()
        }
    }

    LaunchedEffect(currentStrokeCount) {
        if (currentStrokeCount < renderedStrokeCount) {
            pendingStrokes.clear()
        }
        docStrokeSignature = currentStrokeCount
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // Top Toolbar
        Surface(color = MaterialTheme.colorScheme.surface, tonalElevation = 2.dp) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("img_editor_back")) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = doc.title,
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (state.isSaved) "Saved ✓" else "Saving...",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (state.isSaved) com.example.ui.theme.StudioEmerald else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.testTag("img_editor_saved_badge")
                    )
                }
                IconButton(onClick = { viewModel.undo() }, enabled = state.canUndo) {
                    Icon(Icons.AutoMirrored.Rounded.Undo, contentDescription = "Undo")
                }
                IconButton(onClick = { viewModel.redo() }, enabled = state.canRedo) {
                    Icon(Icons.AutoMirrored.Rounded.Redo, contentDescription = "Redo")
                }
                IconButton(
                    onClick = { viewModel.setComparingOriginal(!state.isComparingOriginal) },
                    modifier = Modifier.testTag("img_editor_compare_btn")
                ) {
                    Icon(
                        Icons.Rounded.Compare,
                        contentDescription = "Before/After compare",
                        tint = if (state.isComparingOriginal) StudioCoral else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = { viewModel.toggleSafeArea() }) {
                    Icon(
                        Icons.Rounded.GridOn,
                        contentDescription = "Safe area guides",
                        tint = if (doc.showSafeArea) ElectricCyan else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = { viewModel.saveProjectNow(fonts) }) {
                    Icon(Icons.Rounded.Save, contentDescription = "Save project", tint = ElectricCyan)
                }
                Button(
                    onClick = { viewModel.resetExportState(); showExportSheet = true },
                    colors = ButtonDefaults.buttonColors(containerColor = ElectricViolet),
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier.padding(end = 6.dp).testTag("img_editor_export_btn")
                ) {
                    Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Export", style = MaterialTheme.typography.labelLarge)
                }
            }
        }

        // Interactive WYSIWYG Canvas Area
        BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .background(Color(0xFF06080E))
                .padding(12.dp),
            contentAlignment = Alignment.Center
        ) {
            val isDrawMode = state.activeTool == "DRAW"
            val isEyedropper = isDrawMode && state.isEyedropperActive
            val isCropMode = state.isCropModeActive && state.activeTool == "PHOTO"
            val selectedLayer = state.selectedLayer

            Box(
                modifier = Modifier
                    .aspectRatio(previewAspect, matchHeightConstraintsFirst = maxWidth / maxHeight > previewAspect)
                    .graphicsLayer {
                        scaleX = canvasZoom
                        scaleY = canvasZoom
                        translationX = canvasPanX
                        translationY = canvasPanY
                    }
                    .clip(RoundedCornerShape(8.dp))
                    // Eyedropper tap-to-pick pixel color handler
                    .pointerInput(isEyedropper, rawBaseBitmap) {
                        if (!isEyedropper) return@pointerInput
                        detectTapGestures { offset ->
                            val bmp = rawBaseBitmap ?: return@detectTapGestures
                            val px = ((offset.x / size.width.coerceAtLeast(1)) * bmp.width).toInt().coerceIn(0, bmp.width - 1)
                            val py = ((offset.y / size.height.coerceAtLeast(1)) * bmp.height).toInt().coerceIn(0, bmp.height - 1)
                            val colorInt = runCatching { bmp.getPixel(px, py) }.getOrDefault(android.graphics.Color.WHITE)
                            viewModel.pickBrushColorFromEyedropper(colorInt.toLong())
                        }
                    }
                    // Interactive visual crop corner-handle drag handler
                    .pointerInput(isCropMode, doc.baseAdjustments.cropLeft, doc.baseAdjustments.cropTop, doc.baseAdjustments.cropRight, doc.baseAdjustments.cropBottom) {
                        if (!isCropMode) return@pointerInput
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            val w = size.width.toFloat().coerceAtLeast(1f)
                            val h = size.height.toFloat().coerceAtLeast(1f)
                            val nx = (down.position.x / w).coerceIn(0f, 1f)
                            val ny = (down.position.y / h).coerceIn(0f, 1f)
                            val adj = doc.baseAdjustments
                            val distTL = kotlin.math.hypot((nx - adj.cropLeft).toDouble(), (ny - adj.cropTop).toDouble())
                            val distTR = kotlin.math.hypot((nx - adj.cropRight).toDouble(), (ny - adj.cropTop).toDouble())
                            val distBL = kotlin.math.hypot((nx - adj.cropLeft).toDouble(), (ny - adj.cropBottom).toDouble())
                            val distBR = kotlin.math.hypot((nx - adj.cropRight).toDouble(), (ny - adj.cropBottom).toDouble())
                            val minD = minOf(distTL, distTR, distBL, distBR)
                            val handle = when (minD) {
                                distTL -> 0
                                distTR -> 1
                                distBL -> 2
                                else -> 3
                            }
                            viewModel.beginGestureUndo()
                            while (true) {
                                val event = awaitPointerEvent()
                                val ch = event.changes.firstOrNull { it.id == down.id } ?: event.changes.firstOrNull()
                                if (ch == null || !ch.pressed) break
                                ch.consume()
                                val cx = (ch.position.x / w).coerceIn(0f, 1f)
                                val cy = (ch.position.y / h).coerceIn(0f, 1f)
                                val cur = viewModel.uiState.value.document.baseAdjustments
                                when (handle) {
                                    0 -> viewModel.setCropEdges(cx, cy, cur.cropRight, cur.cropBottom)
                                    1 -> viewModel.setCropEdges(cur.cropLeft, cy, cx, cur.cropBottom)
                                    2 -> viewModel.setCropEdges(cx, cur.cropTop, cur.cropRight, cy)
                                    else -> viewModel.setCropEdges(cur.cropLeft, cur.cropTop, cx, cy)
                                }
                            }
                        }
                    }
                    // Zero-slop drawing gesture handler in DRAW mode (non-eyedropper)
                    .pointerInput(isDrawMode, isEyedropper, state.activeBrushStyle, state.activeBrushColorHex, state.activeBrushWidth, state.activeBrushOpacity) {
                        if (!isDrawMode || isEyedropper) return@pointerInput
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            down.consume()
                            val w = size.width.toFloat().coerceAtLeast(1f)
                            val h = size.height.toFloat().coerceAtLeast(1f)

                            liveStrokePoints.clear()
                            val firstPt = StrokePoint(
                                (down.position.x / w).coerceIn(0f, 1f),
                                (down.position.y / h).coerceIn(0f, 1f)
                            )
                            liveStrokePoints.add(firstPt)
                            activeCursorPos = down.position

                            val isGeometric = state.activeBrushStyle == BrushStyle.LINE ||
                                state.activeBrushStyle == BrushStyle.ARROW ||
                                state.activeBrushStyle == BrushStyle.CIRCLE
                            val pointerId = down.id
                            while (true) {
                                val event = awaitPointerEvent()
                                val change = event.changes.firstOrNull { it.id == pointerId } ?: event.changes.firstOrNull()
                                if (change == null || !change.pressed) break
                                change.consume()
                                val nx = (change.position.x / w).coerceIn(0f, 1f)
                                val ny = (change.position.y / h).coerceIn(0f, 1f)
                                if (isGeometric) {
                                    if (liveStrokePoints.size == 1) liveStrokePoints.add(StrokePoint(nx, ny))
                                    else liveStrokePoints[liveStrokePoints.lastIndex] = StrokePoint(nx, ny)
                                } else {
                                    val prev = liveStrokePoints.lastOrNull()
                                    if (prev == null || kotlin.math.hypot((nx - prev.x).toDouble(), (ny - prev.y).toDouble()) >= 0.004) {
                                        liveStrokePoints.add(StrokePoint(nx, ny))
                                    }
                                }
                                activeCursorPos = change.position
                            }

                            if (liveStrokePoints.isNotEmpty()) {
                                val effectiveColor = withBrushOpacity(state.activeBrushColorHex, state.activeBrushOpacity)
                                val finishedStroke = DrawingStroke(
                                    style = state.activeBrushStyle,
                                    colorHex = effectiveColor,
                                    widthFraction = state.activeBrushWidth,
                                    points = liveStrokePoints.toList()
                                )
                                if (finishedStroke.style != BrushStyle.ERASER) {
                                    pendingStrokes.add(finishedStroke)
                                }
                                liveStrokePoints.clear()
                                activeCursorPos = null
                                viewModel.appendDrawingStroke(finishedStroke)
                            } else {
                                activeCursorPos = null
                            }
                        }
                    }
                    // Tap-to-select + live drag/pinch/rotate layer OR pinch-to-zoom canvas when no layer selected
                    .pointerInput(isDrawMode, isCropMode, state.selectedLayerId) {
                        if (isDrawMode || isCropMode) return@pointerInput
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            val w = size.width.toFloat().coerceAtLeast(1f)
                            val h = size.height.toFloat().coerceAtLeast(1f)
                            var moved = false
                            var totalPanX = 0f
                            var totalPanY = 0f
                            var totalScale = 1f
                            var totalRot = 0f

                            try {
                                while (true) {
                                    val event = awaitPointerEvent()
                                    if (event.changes.none { it.pressed }) break
                                    val pan = event.calculatePan()
                                    val zoom = event.calculateZoom()
                                    // Rotation is a two-finger transform only. A one-finger drag must
                                    // never introduce accidental rotation into the saved layer transform.
                                    val activePointerCount = event.changes.count { it.pressed }
                                    val rot = if (activePointerCount >= 2) {
                                        event.calculateRotation().takeIf { kotlin.math.abs(it) >= 0.15f } ?: 0f
                                    } else 0f
                                    if (pan != Offset.Zero || zoom != 1f || rot != 0f) {
                                        if (!moved && (kotlin.math.hypot(pan.x.toDouble(), pan.y.toDouble()) > 4.0 || zoom != 1f || rot != 0f)) {
                                            moved = true
                                        }
                                        if (moved) {
                                            event.changes.forEach { it.consume() }
                                            if (state.selectedLayerId != null) {
                                                val sel = state.selectedLayer
                                                isDraggingLayer = true
                                                totalPanX += pan.x / w
                                                totalPanY += pan.y / h
                                                totalScale = (totalScale * zoom).coerceIn(0.35f, 3.5f)
                                                totalRot += rot
                                                if (sel != null) {
                                                    val nextX = sel.x + totalPanX
                                                    val nextY = sel.y + totalPanY
                                                    if (kotlin.math.abs(nextX - 0.5f) <= 0.025f) {
                                                        gesturePanX = 0.5f - sel.x
                                                        snapCenterX = true
                                                    } else {
                                                        gesturePanX = totalPanX
                                                        snapCenterX = false
                                                    }
                                                    if (kotlin.math.abs(nextY - 0.5f) <= 0.025f) {
                                                        gesturePanY = 0.5f - sel.y
                                                        snapCenterY = true
                                                    } else {
                                                        gesturePanY = totalPanY
                                                        snapCenterY = false
                                                    }
                                                } else {
                                                    gesturePanX = totalPanX
                                                    gesturePanY = totalPanY
                                                }
                                                gestureScale = totalScale
                                                gestureRotation = totalRot
                                            } else {
                                                canvasZoom = (canvasZoom * zoom).coerceIn(1f, 4f)
                                                if (canvasZoom > 1.02f) {
                                                    canvasPanX = (canvasPanX + pan.x).coerceIn(-w * 0.6f, w * 0.6f)
                                                    canvasPanY = (canvasPanY + pan.y).coerceIn(-h * 0.6f, h * 0.6f)
                                                } else {
                                                    canvasPanX = 0f
                                                    canvasPanY = 0f
                                                }
                                            }
                                        }
                                    }
                                }
                            } finally {
                                val selId = state.selectedLayerId
                                if (moved && selId != null) {
                                    viewModel.commitLayerGestureTransform(
                                        layerId = selId,
                                        dxFraction = gesturePanX,
                                        dyFraction = gesturePanY,
                                        scaleFactor = totalScale,
                                        rotationDelta = totalRot
                                    )
                                } else if (!moved) {
                                    val nowTap = System.currentTimeMillis()
                                    val prevSelected = state.selectedLayerId
                                    viewModel.selectLayerAt(
                                        normX = (down.position.x / w).coerceIn(0f, 1f),
                                        normY = (down.position.y / h).coerceIn(0f, 1f)
                                    )
                                    val nowSelected = viewModel.uiState.value.selectedLayerId
                                    if (nowSelected != null && nowSelected == lastTapLayerId && nowSelected == prevSelected && nowTap - lastTapTimeMs < 360L) {
                                        val layer = viewModel.uiState.value.document.layers.find { it.id == nowSelected }
                                        when (layer) {
                                            is com.example.domain.model.TextLayer -> {
                                                quickEditLayerId = layer.id
                                                quickEditText = layer.text
                                            }
                                            is com.example.domain.model.ShapeLayer -> {
                                                quickEditLayerId = layer.id
                                                quickEditText = layer.labelText
                                            }
                                            else -> Unit
                                        }
                                        lastTapTimeMs = 0L
                                    } else {
                                        lastTapTimeMs = nowTap
                                        lastTapLayerId = nowSelected
                                    }
                                }
                                gesturePanX = 0f
                                gesturePanY = 0f
                                gestureScale = 1f
                                gestureRotation = 0f
                                snapCenterX = false
                                snapCenterY = false
                                isDraggingLayer = false
                            }
                        }
                    }
            ) {
                val bmp = previewBitmap
                if (bmp != null) {
                    Image(
                        bitmap = bmp,
                        contentDescription = "Meme canvas preview",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Box(modifier = Modifier.fillMaxSize().background(Color(0xFF141926)))
                }

                // True 60/120fps live transformed active layer (moves the REAL text/bubble/photo under finger!)
                val lyrBmp = activeLayerBitmap
                if (lyrBmp != null && selectedLayer != null && !isDrawMode && !isCropMode && !state.isComparingOriginal) {
                    Image(
                        bitmap = lyrBmp,
                        contentDescription = "Selected layer preview",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                transformOrigin = TransformOrigin(
                                    selectedLayer.x.coerceIn(0.05f, 0.95f),
                                    selectedLayer.y.coerceIn(0.05f, 0.95f)
                                )
                                translationX = gesturePanX * size.width
                                translationY = gesturePanY * size.height
                                scaleX = gestureScale
                                scaleY = gestureScale
                                rotationZ = gestureRotation
                            }
                    )
                }

                // Magnetic center snap guide lines while dragging
                if (isDraggingLayer && (snapCenterX || snapCenterY)) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        if (snapCenterX) {
                            drawLine(
                                color = ElectricCyan,
                                start = Offset(size.width / 2f, 0f),
                                end = Offset(size.width / 2f, size.height),
                                strokeWidth = 2.5f
                            )
                        }
                        if (snapCenterY) {
                            drawLine(
                                color = ElectricCyan,
                                start = Offset(0f, size.height / 2f),
                                end = Offset(size.width, size.height / 2f),
                                strokeWidth = 2.5f
                            )
                        }
                    }
                }

                if (state.isComparingOriginal) {
                    Surface(
                        color = Color(0xCC0A0D16),
                        shape = RoundedCornerShape(50),
                        border = BorderStroke(1.dp, StudioCoral.copy(alpha = 0.8f)),
                        modifier = Modifier.align(Alignment.TopStart).padding(8.dp)
                    ) {
                        Text(
                            "ORIGINAL",
                            style = MaterialTheme.typography.labelSmall,
                            color = StudioCoral,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }

                // Visual Crop Frame overlay with draggable corner handles
                if (isCropMode) {
                    val adj = doc.baseAdjustments
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val l = adj.cropLeft * size.width
                        val t = adj.cropTop * size.height
                        val r = adj.cropRight * size.width
                        val b = adj.cropBottom * size.height
                        val dim = Color(0x99000000)
                        drawRect(dim, Offset.Zero, Size(size.width, t))
                        drawRect(dim, Offset(0f, b), Size(size.width, size.height - b))
                        drawRect(dim, Offset(0f, t), Size(l, b - t))
                        drawRect(dim, Offset(r, t), Size(size.width - r, b - t))
                        drawRect(ElectricCyan, Offset(l, t), Size(r - l, b - t), style = Stroke(width = 3.5f))
                        // Rule of thirds guides
                        val tw = (r - l) / 3f
                        val th = (b - t) / 3f
                        val gCol = Color.White.copy(alpha = 0.4f)
                        drawLine(gCol, Offset(l + tw, t), Offset(l + tw, b), strokeWidth = 1.5f)
                        drawLine(gCol, Offset(l + tw * 2f, t), Offset(l + tw * 2f, b), strokeWidth = 1.5f)
                        drawLine(gCol, Offset(l, t + th), Offset(r, t + th), strokeWidth = 1.5f)
                        drawLine(gCol, Offset(l, t + th * 2f), Offset(r, t + th * 2f), strokeWidth = 1.5f)
                        // Corner dots
                        listOf(Offset(l, t), Offset(r, t), Offset(l, b), Offset(r, b)).forEach { pt ->
                            drawCircle(ElectricCyan, radius = 14f, center = pt)
                            drawCircle(Color.White, radius = 6f, center = pt)
                        }
                    }
                }

                // Live + pending committed drawing overlay
                if (pendingStrokes.isNotEmpty() || liveStrokePoints.isNotEmpty() || activeCursorPos != null) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val minDim = minOf(size.width, size.height)
                        pendingStrokes.forEach { stroke ->
                            drawComposeStroke(stroke, size.width, size.height, minDim)
                        }
                        if (liveStrokePoints.isNotEmpty()) {
                            val activeStroke = DrawingStroke(
                                style = state.activeBrushStyle,
                                colorHex = withBrushOpacity(state.activeBrushColorHex, state.activeBrushOpacity),
                                widthFraction = state.activeBrushWidth,
                                points = liveStrokePoints
                            )
                            drawComposeStroke(activeStroke, size.width, size.height, minDim)
                        }
                        val cursor = activeCursorPos
                        if (cursor != null && (state.activeBrushStyle == BrushStyle.ERASER || state.activeBrushStyle == BrushStyle.CENSOR_MOSAIC)) {
                            val radius = (state.activeBrushWidth * minDim * if (state.activeBrushStyle == BrushStyle.ERASER) 0.8f else 0.72f).coerceAtLeast(10f)
                            drawCircle(
                                color = Color.White.copy(alpha = 0.9f),
                                radius = radius,
                                center = cursor,
                                style = Stroke(width = 2.5f)
                            )
                        }
                    }
                }
            }

            if (canvasZoom > 1.05f) {
                Surface(
                    onClick = { canvasZoom = 1f; canvasPanX = 0f; canvasPanY = 0f },
                    color = Color(0xDD121726),
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.7f)),
                    modifier = Modifier.align(Alignment.TopEnd).padding(8.dp)
                ) {
                    Text(
                        "${(canvasZoom * 100).toInt()}% • Reset",
                        style = MaterialTheme.typography.labelSmall,
                        color = ElectricCyan,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
            }

            if (state.statusMessage != null) {
                Surface(
                    color = Color(0xDD121726),
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.6f)),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(8.dp)
                        .clickable { viewModel.clearStatusMessage() }
                ) {
                    Text(
                        state.statusMessage,
                        style = MaterialTheme.typography.labelMedium,
                        color = ElectricCyan,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                    )
                }
            }
        }

        // PicsArt-style Quick Layer Action Strip (visible whenever a layer is selected & not drawing)
        val selLayer = state.selectedLayer
        if (selLayer != null && state.activeTool != "DRAW") {
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainer,
                tonalElevation = 2.dp
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = selLayer.name,
                        style = MaterialTheme.typography.labelMedium,
                        color = ElectricCyan,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { viewModel.moveLayerOrder(selLayer.id, +1) }) {
                            Icon(Icons.Rounded.ArrowUpward, contentDescription = "Bring forward", modifier = Modifier.size(18.dp))
                        }
                        IconButton(onClick = { viewModel.moveLayerOrder(selLayer.id, -1) }) {
                            Icon(Icons.Rounded.ArrowDownward, contentDescription = "Send backward", modifier = Modifier.size(18.dp))
                        }
                        IconButton(onClick = { viewModel.toggleLayerLock(selLayer.id) }) {
                            Icon(
                                if (selLayer.isLocked) Icons.Rounded.Lock else Icons.Rounded.LockOpen,
                                contentDescription = "Lock/unlock layer",
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        IconButton(onClick = { viewModel.duplicateLayer(selLayer.id) }) {
                            Icon(Icons.Rounded.ContentCopy, contentDescription = "Duplicate layer", modifier = Modifier.size(18.dp))
                        }
                        IconButton(onClick = { viewModel.deleteLayer(selLayer.id) }) {
                            Icon(Icons.Rounded.Delete, contentDescription = "Delete layer", tint = StudioCoral, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }

        // Contextual Tool Panel
        Surface(
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 4.dp,
            modifier = Modifier.fillMaxWidth().height(225.dp)
        ) {
            when (state.activeTool) {
                "TEXT" -> TextToolPanel(
                    state = state,
                    viewModel = viewModel,
                    fonts = fonts,
                    creatorHandle = creatorHandle,
                    onPickTextTexture = {
                        textTexturePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    }
                )
                "DRAW" -> DrawToolPanel(state, viewModel)
                "SHAPE" -> ShapeToolPanel(state, viewModel)
                "PHOTO" -> PhotoToolPanel(
                    state = state,
                    viewModel = viewModel,
                    cutouts = savedCutouts,
                    onPickBasePhoto = {
                        basePhotoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    },
                    onPickOverlayPhoto = {
                        overlayPhotoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    },
                    onCameraCapture = {
                        val (file, uri) = mediaFileManager.createCameraCaptureUri()
                        pendingCameraPath = file.absolutePath
                        cameraLauncher.launch(uri)
                    },
                    onOpenCutoutStudio = onOpenCutoutStudio,
                    onInsertCutout = { item ->
                        viewModel.addImageOverlayFromPath(item.file.absolutePath, item.name)
                    }
                )
                "ADJUST" -> AdjustToolPanel(state, viewModel)
                "CANVAS" -> CanvasToolPanel(
                    state = state,
                    viewModel = viewModel,
                    onRequestSaveTemplate = {
                        templateTitleInput = doc.title
                        templateCategoryInput = TemplateCategory.SOCIAL_MEDIA
                        showSaveTemplateDialog = true
                    }
                )
                "LAYERS" -> LayersToolPanel(state, viewModel)
            }
        }

        // Clean PicsArt-style Bottom Editor Tool Strip (no Stickers)
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                EditorToolTab("PHOTO", "Photo", Icons.Rounded.AddPhotoAlternate, state.activeTool) { viewModel.selectTool("PHOTO") }
                EditorToolTab("TEXT", "Text", Icons.Rounded.TextFields, state.activeTool) { viewModel.selectTool("TEXT") }
                EditorToolTab("DRAW", "Draw", Icons.Rounded.Brush, state.activeTool) { viewModel.selectTool("DRAW") }
                EditorToolTab("SHAPE", "Bubbles", Icons.Rounded.Category, state.activeTool) { viewModel.selectTool("SHAPE") }
                EditorToolTab("ADJUST", "Filters", Icons.Rounded.Tune, state.activeTool) { viewModel.selectTool("ADJUST") }
                EditorToolTab("CANVAS", "Canvas", Icons.Rounded.Palette, state.activeTool) { viewModel.selectTool("CANVAS") }
                EditorToolTab("LAYERS", "Layers", Icons.Rounded.Layers, state.activeTool) { viewModel.selectTool("LAYERS") }
            }
        }
    }

    if (showExportSheet) {
        ImageExportSheet(
            canvasWidthPx = doc.canvasWidthPx,
            canvasHeightPx = doc.canvasHeightPx,
            initialFormat = defaultFormat,
            initialQuality = defaultQuality,
            initialSaveToGallery = defaultSaveToGallery,
            exportState = state.exportState,
            onExport = { cfg -> viewModel.exportImage(cfg, fonts) },
            onExportAnimated = { fmt, motion, durMs, save ->
                viewModel.exportAnimatedMeme(fmt, motion, durMs, save, fonts)
            },
            onShare = onShareFile,
            onDismiss = { showExportSheet = false }
        )
    }

    if (showSaveTemplateDialog) {
        AlertDialog(
            onDismissRequest = { showSaveTemplateDialog = false },
            title = { Text("Save as Personal Template") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = templateTitleInput,
                        onValueChange = { templateTitleInput = it },
                        label = { Text("Template name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text("Category", style = MaterialTheme.typography.labelMedium, color = ElectricCyan)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        TemplateCategory.entries.forEach { cat ->
                            FilterChip(
                                selected = templateCategoryInput == cat,
                                onClick = { templateCategoryInput = cat },
                                label = { Text(cat.label) }
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    viewModel.saveAsPersonalTemplate(templateTitleInput, templateCategoryInput)
                    showSaveTemplateDialog = false
                }) { Text("Save Template") }
            },
            dismissButton = {
                TextButton(onClick = { showSaveTemplateDialog = false }) { Text("Cancel") }
            }
        )
    }

    val editId = quickEditLayerId
    if (editId != null) {
        val targetLayer = doc.layers.find { it.id == editId }
        val isText = targetLayer is com.example.domain.model.TextLayer
        AlertDialog(
            onDismissRequest = { quickEditLayerId = null },
            title = { Text(if (isText) "Edit Caption" else "Edit Bubble Text") },
            text = {
                OutlinedTextField(
                    value = quickEditText,
                    onValueChange = { quickEditText = it },
                    label = { Text("Type TE / HI / EN text") },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth().testTag("img_quick_edit_input")
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.beginGestureUndo()
                        if (isText) {
                            viewModel.updateSelectedText { it.copy(text = quickEditText, name = quickEditText.take(16).ifBlank { "Text" }) }
                        } else if (targetLayer is com.example.domain.model.ShapeLayer) {
                            viewModel.updateSelectedShape { it.copy(labelText = quickEditText) }
                        }
                        quickEditLayerId = null
                    },
                    modifier = Modifier.testTag("img_quick_edit_save")
                ) { Text("Apply") }
            },
            dismissButton = {
                TextButton(onClick = { quickEditLayerId = null }) { Text("Cancel") }
            }
        )
    }
}

private fun withBrushOpacity(colorHex: Long, opacity: Float): Long {
    val alpha = (opacity.coerceIn(0.15f, 1f) * 255f).toInt()
    return (alpha.toLong() shl 24) or (colorHex and 0x00FFFFFFL)
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawComposeStroke(
    stroke: DrawingStroke,
    w: Float,
    h: Float,
    minDim: Float
) {
    if (stroke.points.isEmpty()) return
    val strokePx = (stroke.widthFraction * minDim).coerceAtLeast(4f)
    when (stroke.style) {
        BrushStyle.CENSOR_MOSAIC -> {
            stroke.points.forEach { pt ->
                drawCircle(
                    color = Color(0xAA4E566C),
                    radius = strokePx * 0.9f,
                    center = Offset(pt.x * w, pt.y * h)
                )
            }
        }
        BrushStyle.ERASER -> {
            val eraserColor = Color.White.copy(alpha = 0.35f)
            val width = strokePx * 1.6f
            if (stroke.points.size == 1) {
                val p = stroke.points[0]
                drawCircle(eraserColor, radius = width / 2f, center = Offset(p.x * w, p.y * h))
            } else {
                val path = buildComposeSmoothPath(stroke.points, w, h)
                drawPath(path, eraserColor, style = Stroke(width = width, cap = StrokeCap.Round, join = StrokeJoin.Round))
            }
        }
        BrushStyle.LINE, BrushStyle.ARROW, BrushStyle.CIRCLE -> {
            val p1 = stroke.points.first()
            val p2 = stroke.points.last()
            val start = Offset(p1.x * w, p1.y * h)
            val end = Offset(p2.x * w, p2.y * h)
            val color = Color(stroke.colorHex.toInt())
            when (stroke.style) {
                BrushStyle.LINE -> drawLine(color = color, start = start, end = end, strokeWidth = strokePx, cap = StrokeCap.Round)
                BrushStyle.ARROW -> {
                    drawLine(color = color, start = start, end = end, strokeWidth = strokePx, cap = StrokeCap.Round)
                    val angle = kotlin.math.atan2((end.y - start.y).toDouble(), (end.x - start.x).toDouble())
                    val headLen = (strokePx * 3.8f).coerceAtLeast(18f)
                    val a1 = angle - Math.PI / 6.0
                    val a2 = angle + Math.PI / 6.0
                    val headPath = Path().apply {
                        moveTo(end.x, end.y)
                        lineTo((end.x - headLen * kotlin.math.cos(a1)).toFloat(), (end.y - headLen * kotlin.math.sin(a1)).toFloat())
                        moveTo(end.x, end.y)
                        lineTo((end.x - headLen * kotlin.math.cos(a2)).toFloat(), (end.y - headLen * kotlin.math.sin(a2)).toFloat())
                    }
                    drawPath(headPath, color = color, style = Stroke(width = strokePx, cap = StrokeCap.Round, join = StrokeJoin.Round))
                }
                BrushStyle.CIRCLE -> {
                    val left = minOf(start.x, end.x)
                    val top = minOf(start.y, end.y)
                    val rectW = kotlin.math.abs(end.x - start.x)
                    val rectH = kotlin.math.abs(end.y - start.y)
                    drawOval(color = color, topLeft = Offset(left, top), size = Size(rectW, rectH), style = Stroke(width = strokePx))
                }
                else -> Unit
            }
        }
        BrushStyle.PEN, BrushStyle.HIGHLIGHTER -> {
            val alphaMul = if (stroke.style == BrushStyle.HIGHLIGHTER) 0.42f else 1f
            val baseColor = Color(stroke.colorHex.toInt())
            val color = baseColor.copy(alpha = (baseColor.alpha * alphaMul).coerceIn(0f, 1f))
            val width = if (stroke.style == BrushStyle.HIGHLIGHTER) strokePx * 1.9f else strokePx
            if (stroke.points.size == 1) {
                val p = stroke.points[0]
                drawCircle(color = color, radius = width / 2f, center = Offset(p.x * w, p.y * h))
            } else {
                val path = buildComposeSmoothPath(stroke.points, w, h)
                drawPath(path, color = color, style = Stroke(width = width, cap = StrokeCap.Round, join = StrokeJoin.Round))
            }
        }
    }
}

private fun buildComposeSmoothPath(points: List<StrokePoint>, w: Float, h: Float): Path {
    return Path().apply {
        var prevX = points[0].x * w
        var prevY = points[0].y * h
        moveTo(prevX, prevY)
        for (i in 1 until points.size) {
            val curX = points[i].x * w
            val curY = points[i].y * h
            val midX = (prevX + curX) * 0.5f
            val midY = (prevY + curY) * 0.5f
            quadraticTo(prevX, prevY, midX, midY)
            prevX = curX
            prevY = curY
        }
        lineTo(prevX, prevY)
    }
}

@Composable
private fun EditorToolTab(
    id: String,
    label: String,
    icon: ImageVector,
    activeTool: String,
    onClick: () -> Unit
) {
    val active = id == activeTool
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = if (active) ElectricViolet.copy(alpha = 0.22f) else Color.Transparent,
        modifier = Modifier.testTag("img_tool_$id")
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(icon, contentDescription = label, tint = if (active) ElectricCyan else MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
            Spacer(Modifier.height(2.dp))
            Text(label, style = MaterialTheme.typography.labelSmall, color = if (active) ElectricCyan else MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
