package com.example.feature.imageeditor

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateRotation
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Redo
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Compare
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.FitScreen
import androidx.compose.material.icons.rounded.GridOn
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import com.example.ui.components.EditorPanelResizeHandle
import com.example.ui.components.StudioHaptics
import com.example.ui.components.StudioStatusPill
import com.example.ui.components.VerticalBottomScrollFade
import com.example.ui.components.horizontalScrollFade
import com.example.ui.components.rememberPersistedPanelState
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import com.example.core.cutout.CutoutEngine
import com.example.core.cutout.CutoutItem
import com.example.core.rendering.ImageRenderEngine
import com.example.core.storage.MediaFileManager
import com.example.domain.model.AppFont
import com.example.domain.model.BrushStyle
import com.example.domain.model.DrawingLayer
import com.example.domain.model.DrawingStroke
import com.example.domain.model.ImageExportFormat
import com.example.domain.model.ImageFilterPreset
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
    BackHandler {
        if (state.isCropModeActive) viewModel.setCropModeActive(false) else onBack()
    }

    var showExportSheet by remember { mutableStateOf(false) }
    var showSaveTemplateDialog by remember { mutableStateOf(false) }
    var templateTitleInput by remember { mutableStateOf("") }
    var templateCategoryInput by remember { mutableStateOf(TemplateCategory.SOCIAL_MEDIA) }
    var pendingCameraPath by remember { mutableStateOf<String?>(null) }

    // Active freehand stroke + committed strokes awaiting the async bitmap render (eliminates flicker!)
    val liveStrokePoints = remember { mutableStateListOf<StrokePoint>() }
    val liveOverlayEraseScreenPts = remember { mutableStateListOf<StrokePoint>() }
    val pendingStrokes = remember { mutableStateListOf<DrawingStroke>() }
    var activeCursorPos by remember { mutableStateOf<Offset?>(null) }
    var docStrokeSignature by remember { mutableIntStateOf(0) }

    // Smooth 60fps gesture preview delta for layer drag/pinch/rotate (committed once on release)
    var gesturePanX by remember { mutableFloatStateOf(0f) }
    var gesturePanY by remember { mutableFloatStateOf(0f) }
    var gestureScale by remember { mutableFloatStateOf(1f) }
    var gestureRotation by remember { mutableFloatStateOf(0f) }
    var isDraggingLayer by remember { mutableStateOf(false) }
    var isDraggingHandle by remember { mutableStateOf(false) }
    var liveEdgeWidthFraction by remember { mutableStateOf<Float?>(null) }
    var liveEdgeHeightFraction by remember { mutableStateOf<Float?>(null) }
    var handleReadoutLabel by remember { mutableStateOf<String?>(null) }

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

    var pendingSlotId by remember { mutableStateOf<String?>(null) }
    val slotPhotoPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        val slotId = pendingSlotId
        pendingSlotId = null
        if (uri != null && slotId != null) {
            viewModel.fillPhotoSlotFromUri(slotId, uri)
        }
    }

    val hapticView = LocalView.current
    var activeVerticalGuides by remember { mutableStateOf<List<com.example.core.rendering.SnapGuideLine>>(emptyList()) }
    var activeHorizontalGuides by remember { mutableStateOf<List<com.example.core.rendering.SnapGuideLine>>(emptyList()) }
    var savedCutouts by remember { mutableStateOf<List<CutoutItem>>(emptyList()) }
    var lastTapTimeMs by remember { mutableStateOf(0L) }
    var lastTapLayerId by remember { mutableStateOf<String?>(null) }
    var quickEditLayerId by remember { mutableStateOf<String?>(null) }
    var quickEditText by remember { mutableStateOf("") }
    var showRenameDialog by remember { mutableStateOf(false) }
    var renameTitleInput by remember { mutableStateOf("") }
    var showBadgeBuilderDialog by remember { mutableStateOf(false) }
    var showCustomStickerLibrary by remember { mutableStateOf(false) }
    var eyedropperHoverPos by remember { mutableStateOf<Offset?>(null) }
    var eyedropperHoverColor by remember { mutableStateOf<Color?>(null) }
    var isPeekingOriginal by remember { mutableStateOf(false) }
    var showSafeAreaMenu by remember { mutableStateOf(false) }

    // Interactive Crop Mode state (smooth 60/120fps local draft, stationary uncropped photo)
    var cropPreviewBitmap by remember { mutableStateOf<ImageBitmap?>(null) }
    var cropPhotoAspect by remember { mutableFloatStateOf(1f) }
    var cropHasBasePhoto by remember { mutableStateOf(false) }
    var draftCropScreenRect by remember { mutableStateOf(com.example.core.rendering.NormalizedCropRect()) }
    var initialCropBeforeEntry by remember { mutableStateOf<com.example.core.rendering.NormalizedCropRect?>(null) }
    var isDraggingCrop by remember { mutableStateOf(false) }

    var filterThumbnails by remember { mutableStateOf<Map<ImageFilterPreset, ImageBitmap>>(emptyMap()) }
    LaunchedEffect(state.activeTool) {
        if (state.activeTool == "PHOTO") {
            savedCutouts = withContext(Dispatchers.IO) {
                CutoutEngine.listCutouts(mediaFileManager.cutoutsDir)
            }
        }
    }
    LaunchedEffect(
        state.activeTool,
        state.document.baseImagePath,
        state.document.baseDrawableName,
        state.document.backgroundStyle,
        state.document.backgroundColorHex,
        state.document.backgroundEndColorHex,
        state.document.basePanelSplitColors,
        state.document.baseAdjustments.brightness,
        state.document.baseAdjustments.contrast,
        state.document.baseAdjustments.saturation,
        state.document.baseAdjustments.warmth,
        state.document.baseAdjustments.cropLeft,
        state.document.baseAdjustments.cropTop,
        state.document.baseAdjustments.cropRight,
        state.document.baseAdjustments.cropBottom,
        state.document.baseAdjustments.rotationQuarterTurns,
        state.document.baseAdjustments.flipHorizontal,
        state.document.baseAdjustments.flipVertical,
        state.document.baseAdjustments.cropMaskShape
    ) {
        if (state.activeTool == "ADJUST") {
            val currentDoc = state.document
            val thumbs = withContext(Dispatchers.Default) {
                renderEngine.renderBaseFilterThumbnails(currentDoc, thumbSizePx = 96)
                    .mapValues { (_, bmp) -> bmp.asImageBitmap() }
            }
            filterThumbnails = thumbs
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
    val selLayer = remember(doc.layers, state.selectedLayerId) {
        doc.layers.find { it.id == state.selectedLayerId }
    }
    val splitActiveLayer = !state.isComparingOriginal &&
        !isPeekingOriginal &&
        selLayer != null &&
        selLayer !is DrawingLayer &&
        state.activeTool != "DRAW" &&
        !state.isCropModeActive &&
        selLayer.isVisible

    // Normalize the active split layer's transform in the base cache key so dragging/rotating/scaling
    // it never triggers a full background canvas re-render.
    val baseDocKey = remember(doc, splitActiveLayer, selLayer?.id) {
        if (splitActiveLayer) {
            doc.copy(
                layers = doc.layers.map { l ->
                    if (l.id == selLayer.id) {
                        l.withTransform(x = 0.5f, y = 0.5f, scale = 1f, rotationDeg = 0f)
                    } else l
                }
            )
        } else doc
    }

    var rawBaseBitmap by remember { mutableStateOf<android.graphics.Bitmap?>(null) }
    var previewBitmap by remember { mutableStateOf<ImageBitmap?>(null) }
    var originalPreviewBitmap by remember { mutableStateOf<ImageBitmap?>(null) }
    var splitCompareFraction by remember { mutableFloatStateOf(0.5f) }
    var activeLayerBitmap by remember { mutableStateOf<ImageBitmap?>(null) }
    var activeLayerBounds by remember { mutableStateOf<com.example.core.rendering.RenderedLayerBounds?>(null) }
    var activeLayerRenderedFor by remember { mutableStateOf<com.example.domain.model.MemeLayer?>(null) }
    var renderedStrokeCount by remember { mutableIntStateOf(0) }

    LaunchedEffect(baseDocKey, fonts, previewAspect, state.isComparingOriginal, isPeekingOriginal, splitActiveLayer, selLayer?.id) {
        val targetW = if (previewAspect >= 1f) 720 else (720 * previewAspect).toInt().coerceAtLeast(320)
        val targetH = (targetW / previewAspect).toInt().coerceAtLeast(320)
        val excludedId = if (splitActiveLayer) selLayer.id else null
        val (baseBmp, origBmp) = withContext(Dispatchers.Default) {
            val base = renderEngine.renderDocumentToBitmap(
                document = baseDocKey,
                targetWidthPx = targetW,
                targetHeightPx = targetH,
                customFonts = fonts,
                selectedLayerId = null,
                drawSafeArea = if (state.isComparingOriginal || isPeekingOriginal) false else baseDocKey.showSafeArea,
                drawSlotPlaceholders = !(state.isComparingOriginal || isPeekingOriginal),
                excludedLayerId = excludedId
            )
            val orig = if (state.isComparingOriginal || isPeekingOriginal) {
                val origDoc = baseDocKey.copy(
                    baseAdjustments = com.example.domain.model.ImageAdjustments(),
                    layers = emptyList(),
                    showSafeArea = false,
                    safeAreaPreset = com.example.domain.model.SafeAreaPreset.NONE
                )
                renderEngine.renderDocumentToBitmap(
                    document = origDoc,
                    targetWidthPx = targetW,
                    targetHeightPx = targetH,
                    customFonts = fonts,
                    selectedLayerId = null,
                    drawSafeArea = false,
                    drawSlotPlaceholders = false
                )
            } else null
            base to orig
        }
        rawBaseBitmap = baseBmp
        previewBitmap = baseBmp.asImageBitmap()
        originalPreviewBitmap = origBmp?.asImageBitmap()
        renderedStrokeCount = currentStrokeCount
        if (pendingStrokes.isNotEmpty()) {
            pendingStrokes.clear()
        }
    }

    LaunchedEffect(selLayer, previewAspect, fonts, splitActiveLayer) {
        if (!splitActiveLayer) {
            activeLayerBitmap = null
            activeLayerBounds = null
            activeLayerRenderedFor = null
            return@LaunchedEffect
        }
        if (activeLayerRenderedFor?.id != selLayer.id) {
            activeLayerBitmap = null
            activeLayerBounds = null
            activeLayerRenderedFor = null
        }
        val targetW = if (previewAspect >= 1f) 720 else (720 * previewAspect).toInt().coerceAtLeast(320)
        val targetH = (targetW / previewAspect).toInt().coerceAtLeast(320)
        val docSnapshot = doc
        val (lyr, bounds) = withContext(Dispatchers.Default) {
            renderEngine.renderSingleLayerWithBounds(
                document = docSnapshot,
                layer = selLayer,
                targetWidthPx = targetW,
                targetHeightPx = targetH,
                customFonts = fonts,
                showSelectionBox = false
            )
        }
        activeLayerBitmap = lyr.asImageBitmap()
        activeLayerBounds = bounds
        activeLayerRenderedFor = selLayer
    }

    LaunchedEffect(currentStrokeCount) {
        if (currentStrokeCount < renderedStrokeCount) {
            pendingStrokes.clear()
        }
        docStrokeSignature = currentStrokeCount
    }

    LaunchedEffect(
        state.activeTool,
        state.selectedLayerId,
        state.isCropModeActive,
        state.isEyedropperActive,
        state.isOverlayEraseMode,
        state.isCloneStampMode
    ) {
        if (state.isOverlayEraseMode && (state.activeTool != "PHOTO" || state.selectedImageOverlayLayer == null)) {
            viewModel.setOverlayEraseMode(false)
        }
        if (state.isCloneStampMode && state.activeTool != "DRAW") {
            viewModel.setCloneStampMode(false)
        }
        gesturePanX = 0f
        gesturePanY = 0f
        gestureScale = 1f
        gestureRotation = 0f
        isDraggingLayer = false
        isDraggingHandle = false
        liveEdgeWidthFraction = null
        liveEdgeHeightFraction = null
        handleReadoutLabel = null
        liveStrokePoints.clear()
        liveOverlayEraseScreenPts.clear()
        activeCursorPos = null
        activeVerticalGuides = emptyList()
        activeHorizontalGuides = emptyList()
    }

    val isCropModeActiveInEditor = state.isCropModeActive && state.activeTool == "PHOTO"
    val cropTargetOverlay = remember(isCropModeActiveInEditor, state.cropTargetLayerId, doc.layers) {
        if (isCropModeActiveInEditor && state.cropTargetLayerId != null) {
            doc.layers.find { it.id == state.cropTargetLayerId } as? com.example.domain.model.ImageOverlayLayer
        } else null
    }
    LaunchedEffect(isCropModeActiveInEditor, state.cropTargetLayerId) {
        if (isCropModeActiveInEditor) {
            canvasZoom = 1f
            canvasPanX = 0f
            canvasPanY = 0f
            val targetId = state.cropTargetLayerId
            if (targetId != null) {
                val ov = viewModel.uiState.value.document.layers.find { it.id == targetId } as? com.example.domain.model.ImageOverlayLayer
                initialCropBeforeEntry = if (ov != null) {
                    com.example.core.rendering.NormalizedCropRect(ov.cropLeft, ov.cropTop, ov.cropRight, ov.cropBottom)
                } else null
            } else {
                val adj = viewModel.uiState.value.document.baseAdjustments
                initialCropBeforeEntry = com.example.core.rendering.NormalizedCropRect(
                    left = adj.cropLeft,
                    top = adj.cropTop,
                    right = adj.cropRight,
                    bottom = adj.cropBottom
                )
            }
        } else {
            isDraggingCrop = false
            initialCropBeforeEntry = null
        }
    }
    LaunchedEffect(
        isCropModeActiveInEditor,
        state.cropTargetLayerId,
        cropTargetOverlay?.imageUriOrPath,
        doc.baseImagePath,
        doc.baseDrawableName,
        doc.baseAdjustments.rotationQuarterTurns,
        doc.baseAdjustments.flipHorizontal,
        doc.baseAdjustments.flipVertical,
        doc.baseAdjustments.filterPreset,
        doc.baseAdjustments.brightness,
        doc.baseAdjustments.contrast,
        doc.baseAdjustments.saturation,
        doc.baseAdjustments.warmth
    ) {
        if (!isCropModeActiveInEditor) return@LaunchedEffect
        val ov = cropTargetOverlay
        val uncropped = withContext(Dispatchers.Default) {
            if (ov != null) renderEngine.renderUncroppedOverlayForCrop(ov, maxDimensionPx = 960)
            else renderEngine.renderUncroppedBaseForCrop(doc, maxDimensionPx = 960)
        }
        if (uncropped != null) {
            cropHasBasePhoto = true
            cropPhotoAspect = (uncropped.width.toFloat() / uncropped.height.coerceAtLeast(1)).coerceIn(0.25f, 4f)
            cropPreviewBitmap = uncropped.asImageBitmap()
        } else {
            cropHasBasePhoto = false
            cropPhotoAspect = previewAspect
            cropPreviewBitmap = previewBitmap
        }
    }
    LaunchedEffect(
        isCropModeActiveInEditor,
        state.cropTargetLayerId,
        cropTargetOverlay?.cropLeft,
        cropTargetOverlay?.cropTop,
        cropTargetOverlay?.cropRight,
        cropTargetOverlay?.cropBottom,
        doc.baseAdjustments.cropLeft,
        doc.baseAdjustments.cropTop,
        doc.baseAdjustments.cropRight,
        doc.baseAdjustments.cropBottom,
        doc.baseAdjustments.rotationQuarterTurns,
        doc.baseAdjustments.flipHorizontal,
        doc.baseAdjustments.flipVertical
    ) {
        if (!isCropModeActiveInEditor || isDraggingCrop) return@LaunchedEffect
        val ov = cropTargetOverlay
        if (ov != null) {
            draftCropScreenRect = com.example.core.rendering.NormalizedCropRect(
                left = ov.cropLeft,
                top = ov.cropTop,
                right = ov.cropRight,
                bottom = ov.cropBottom
            )
        } else {
            val adj = doc.baseAdjustments
            val srcRect = com.example.core.rendering.NormalizedCropRect(
                left = adj.cropLeft,
                top = adj.cropTop,
                right = adj.cropRight,
                bottom = adj.cropBottom
            )
            draftCropScreenRect = com.example.core.rendering.CropGeometry.sourceCropToScreenRect(
                source = srcRect,
                rotationQuarterTurns = adj.rotationQuarterTurns,
                flipHorizontal = adj.flipHorizontal,
                flipVertical = adj.flipVertical
            )
        }
    }

    val panelState = rememberPersistedPanelState("img")
    val density = LocalDensity.current

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        val totalEditorHeightDp = maxHeight
        val defaultPanelHeightDp = (totalEditorHeightDp * 0.22f).coerceIn(155.dp, 200.dp)
        val expandedPanelHeightDp = (totalEditorHeightDp * 0.48f).coerceIn(300.dp, 420.dp)
        val minPanelHeightDp = 110.dp
        val maxPanelHeightDp = (totalEditorHeightDp * 0.56f).coerceAtLeast(expandedPanelHeightDp)
        val basePanelHeightDp = if (panelState.isExpanded) expandedPanelHeightDp else defaultPanelHeightDp
        val targetPanelHeightDp = (basePanelHeightDp + panelState.heightOffsetDp.dp)
            .coerceIn(minPanelHeightDp, maxPanelHeightDp)
        var isDraggingPanel by remember { mutableStateOf(false) }
        val animatedPanelHeightDp by animateDpAsState(
            targetValue = targetPanelHeightDp,
            animationSpec = tween(durationMillis = if (isDraggingPanel) 0 else 200),
            label = "img_panel_height"
        )
        val resolvedPanelHeightDp = if (isDraggingPanel) targetPanelHeightDp else animatedPanelHeightDp

        Column(modifier = Modifier.fillMaxSize()) {
        // Sleek single-tier top toolbar (+48dp more picture editing space!)
        var showTopOverflowMenu by remember { mutableStateOf(false) }
        Surface(color = MaterialTheme.colorScheme.surface, tonalElevation = 2.dp) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 52.dp)
                    .padding(horizontal = 2.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("img_editor_back")) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                }
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(8.dp))
                        .clickable {
                            renameTitleInput = doc.title
                            showRenameDialog = true
                        }
                        .padding(horizontal = 4.dp, vertical = 2.dp)
                        .testTag("img_editor_title_btn")
                ) {
                    Text(
                        text = doc.title,
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (state.isSaved) "Saved ✓" else "Saving...",
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                        color = if (state.isSaved) com.example.ui.theme.StudioEmerald else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.testTag("img_editor_saved_badge")
                    )
                }
                IconButton(onClick = { StudioHaptics.tick(hapticView); viewModel.undo() }, enabled = state.canUndo) {
                    Icon(Icons.AutoMirrored.Rounded.Undo, contentDescription = "Undo")
                }
                IconButton(onClick = { StudioHaptics.tick(hapticView); viewModel.redo() }, enabled = state.canRedo) {
                    Icon(Icons.AutoMirrored.Rounded.Redo, contentDescription = "Redo")
                }
                Box {
                    IconButton(
                        onClick = { StudioHaptics.tick(hapticView); showTopOverflowMenu = true },
                        modifier = Modifier.testTag("img_editor_more_btn")
                    ) {
                        Icon(
                            Icons.Rounded.MoreVert,
                            contentDescription = "More tools",
                            tint = if (state.isComparingOriginal || doc.showSafeArea) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    DropdownMenu(
                        expanded = showTopOverflowMenu,
                        onDismissRequest = { showTopOverflowMenu = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text("Save project") },
                            leadingIcon = { Icon(Icons.Rounded.Save, contentDescription = null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(18.dp)) },
                            onClick = {
                                showTopOverflowMenu = false
                                viewModel.saveProjectNow(fonts)
                            },
                            modifier = Modifier.testTag("img_editor_save_item")
                        )
                        DropdownMenuItem(
                            text = {
                                Text(
                                    if (state.isComparingOriginal) "Exit Before/After" else "Before/After compare",
                                    color = if (state.isComparingOriginal) StudioCoral else MaterialTheme.colorScheme.onSurface
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    Icons.Rounded.Compare,
                                    contentDescription = null,
                                    tint = if (state.isComparingOriginal) StudioCoral else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                            },
                            onClick = {
                                showTopOverflowMenu = false
                                viewModel.setComparingOriginal(!state.isComparingOriginal)
                            },
                            modifier = Modifier.testTag("img_editor_compare_btn")
                        )
                        DropdownMenuItem(
                            text = { Text("Safe area: ${doc.safeAreaPreset.label}") },
                            leadingIcon = {
                                Icon(
                                    Icons.Rounded.GridOn,
                                    contentDescription = null,
                                    tint = if (doc.showSafeArea) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                            },
                            onClick = {
                                showTopOverflowMenu = false
                                showSafeAreaMenu = true
                            },
                            modifier = Modifier.testTag("img_editor_safe_area_btn")
                        )
                    }
                    DropdownMenu(
                        expanded = showSafeAreaMenu,
                        onDismissRequest = { showSafeAreaMenu = false }
                    ) {
                        com.example.domain.model.SafeAreaPreset.entries.forEach { preset ->
                            val isCurrent = doc.safeAreaPreset == preset
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        preset.label,
                                        color = if (isCurrent) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurface
                                    )
                                },
                                trailingIcon = if (isCurrent) {
                                    { Icon(Icons.Rounded.Check, contentDescription = null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(18.dp)) }
                                } else null,
                                onClick = {
                                    StudioHaptics.tick(hapticView)
                                    viewModel.setSafeAreaPreset(preset)
                                    showSafeAreaMenu = false
                                },
                                modifier = Modifier.testTag("safe_area_item_${preset.name.lowercase()}")
                            )
                        }
                    }
                }
                IconButton(
                    onClick = { viewModel.resetExportState(); showExportSheet = true },
                    modifier = Modifier.padding(end = 2.dp).testTag("img_editor_export_btn")
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(ElectricViolet),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Rounded.Download,
                            contentDescription = "Export image",
                            tint = Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }

        val isCropModeActiveNow = state.isCropModeActive && state.activeTool == "PHOTO"
        // Interactive WYSIWYG Canvas Area
        BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .background(Color(0xFF06080E))
                .padding(if (isCropModeActiveNow) 2.dp else 6.dp),
            contentAlignment = Alignment.Center
        ) {
            val isDrawMode = state.activeTool == "DRAW"
            val isEyedropper = state.isEyedropperActive
            val isCropMode = state.isCropModeActive && state.activeTool == "PHOTO"
            val selectedLayer = state.selectedLayer
            val isCloneStampMode = state.isCloneStampMode && !isCropMode && !isEyedropper && isDrawMode
            val isOverlayEraseMode = state.isOverlayEraseMode && !isCropMode && !isEyedropper && !isCloneStampMode && state.selectedImageOverlayLayer != null
            val activeEraseOverlay = if (isOverlayEraseMode) state.selectedImageOverlayLayer else null

            if (isCropMode) {
                val activeOverlayTarget = cropTargetOverlay
                InteractiveCropStage(
                    bitmap = if (cropHasBasePhoto) cropPreviewBitmap else previewBitmap,
                    photoAspectRatio = if (cropHasBasePhoto) cropPhotoAspect else previewAspect,
                    cropRect = draftCropScreenRect,
                    cropMaskShape = if (activeOverlayTarget != null) com.example.domain.model.CropMaskShape.NONE else doc.baseAdjustments.cropMaskShape,
                    hasBasePhoto = cropHasBasePhoto,
                    titleLabel = if (activeOverlayTarget != null) "Overlay" else null,
                    sourceWidthPx = cropPreviewBitmap?.width ?: doc.canvasWidthPx,
                    sourceHeightPx = cropPreviewBitmap?.height ?: doc.canvasHeightPx,
                    onDragStart = {
                        isDraggingCrop = true
                        viewModel.beginGestureUndo()
                    },
                    onCropRectChange = { updated ->
                        draftCropScreenRect = updated
                    },
                    onDragEnd = { finalRect ->
                        isDraggingCrop = false
                        draftCropScreenRect = finalRect
                        if (activeOverlayTarget != null) {
                            viewModel.commitOverlayCrop(activeOverlayTarget.id, finalRect.left, finalRect.top, finalRect.right, finalRect.bottom, exitCropMode = false)
                        } else {
                            val adj = viewModel.uiState.value.document.baseAdjustments
                            val src = com.example.core.rendering.CropGeometry.screenRectToSourceCrop(
                                screen = finalRect,
                                rotationQuarterTurns = adj.rotationQuarterTurns,
                                flipHorizontal = adj.flipHorizontal,
                                flipVertical = adj.flipVertical
                            )
                            viewModel.setCropEdges(src.left, src.top, src.right, src.bottom, recordUndo = false)
                        }
                    },
                    onApply = {
                        if (activeOverlayTarget != null) {
                            initialCropBeforeEntry = null
                            viewModel.commitOverlayCrop(
                                activeOverlayTarget.id,
                                draftCropScreenRect.left,
                                draftCropScreenRect.top,
                                draftCropScreenRect.right,
                                draftCropScreenRect.bottom,
                                exitCropMode = true
                            )
                        } else {
                            val adj = viewModel.uiState.value.document.baseAdjustments
                            val src = com.example.core.rendering.CropGeometry.screenRectToSourceCrop(
                                screen = draftCropScreenRect,
                                rotationQuarterTurns = adj.rotationQuarterTurns,
                                flipHorizontal = adj.flipHorizontal,
                                flipVertical = adj.flipVertical
                            )
                            val screenAspect = (cropPhotoAspect * draftCropScreenRect.width) /
                                draftCropScreenRect.height.coerceAtLeast(0.01f)
                            initialCropBeforeEntry = null
                            viewModel.commitCropEdges(
                                src.left,
                                src.top,
                                src.right,
                                src.bottom,
                                exitCropMode = true,
                                targetAspectRatio = screenAspect
                            )
                        }
                    },
                    onReset = {
                        draftCropScreenRect = com.example.core.rendering.NormalizedCropRect(0f, 0f, 1f, 1f)
                        if (activeOverlayTarget != null) viewModel.resetOverlayCrop(activeOverlayTarget.id)
                        else viewModel.resetCrop(restoredAspectRatio = if (cropHasBasePhoto) cropPhotoAspect else null)
                    },
                    onCancel = {
                        val prev = initialCropBeforeEntry
                        initialCropBeforeEntry = null
                        if (prev != null) {
                            if (activeOverlayTarget != null) {
                                viewModel.commitOverlayCrop(activeOverlayTarget.id, prev.left, prev.top, prev.right, prev.bottom, exitCropMode = false)
                            } else {
                                viewModel.setCropEdges(prev.left, prev.top, prev.right, prev.bottom, recordUndo = false)
                            }
                        }
                        viewModel.setCropModeActive(false)
                    },
                    onSelectMaskShape = if (activeOverlayTarget == null) { shape ->
                        viewModel.applyCropPreset(shape)
                    } else null
                )
            } else {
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
                    // Eyedropper tap-or-drag live pixel color sampler with floating preview loupe
                    .pointerInput(isEyedropper, rawBaseBitmap) {
                        if (!isEyedropper) {
                            eyedropperHoverPos = null
                            eyedropperHoverColor = null
                            return@pointerInput
                        }
                        awaitEachGesture {
                            val bmp = rawBaseBitmap ?: return@awaitEachGesture
                            val down = awaitFirstDown(requireUnconsumed = false)
                            down.consume()
                            fun sampleAt(pos: Offset): Long {
                                if (bmp.isRecycled) return android.graphics.Color.WHITE.toLong()
                                val px = ((pos.x / size.width.coerceAtLeast(1)) * bmp.width).toInt().coerceIn(0, bmp.width - 1)
                                val py = ((pos.y / size.height.coerceAtLeast(1)) * bmp.height).toInt().coerceIn(0, bmp.height - 1)
                                return runCatching { bmp.getPixel(px, py) }.getOrDefault(android.graphics.Color.WHITE).toLong()
                            }
                            var lastColor = sampleAt(down.position)
                            eyedropperHoverPos = down.position
                            eyedropperHoverColor = Color(lastColor)
                            while (true) {
                                val event = awaitPointerEvent()
                                val ch = event.changes.firstOrNull { it.id == down.id } ?: event.changes.firstOrNull()
                                if (ch == null || !ch.pressed) break
                                ch.consume()
                                lastColor = sampleAt(ch.position)
                                eyedropperHoverPos = ch.position
                                eyedropperHoverColor = Color(lastColor)
                            }
                            eyedropperHoverPos = null
                            eyedropperHoverColor = null
                            viewModel.pickBrushColorFromEyedropper(lastColor)
                        }
                    }
                    // Overlay inline Erase / Restore gesture (maps touch points into overlay normalized [0..1] space; 2 fingers zoom/pan)
                    .pointerInput(isOverlayEraseMode, activeEraseOverlay?.id, state.overlayEraseIsRestore, state.overlayEraseWidth) {
                        if (!isOverlayEraseMode) return@pointerInput
                        awaitEachGesture {
                            val ov = state.selectedImageOverlayLayer ?: return@awaitEachGesture
                            val down = awaitFirstDown(requireUnconsumed = false)
                            down.consume()
                            val w = size.width.toFloat().coerceAtLeast(1f)
                            val h = size.height.toFloat().coerceAtLeast(1f)

                            // Fast bounds-only aspect lookup matching ImageRenderEngine crop logic (supports file paths & content:// URIs)
                            val ovAspect = runCatching {
                                val opts = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
                                if (ov.imageUriOrPath.startsWith("content://")) {
                                    hapticView.context.contentResolver.openInputStream(android.net.Uri.parse(ov.imageUriOrPath))?.use { stream ->
                                        android.graphics.BitmapFactory.decodeStream(stream, null, opts)
                                    }
                                } else {
                                    android.graphics.BitmapFactory.decodeFile(ov.imageUriOrPath, opts)
                                }
                                val cw = opts.outWidth * (ov.cropRight - ov.cropLeft).coerceAtLeast(0.1f)
                                val ch = opts.outHeight * (ov.cropBottom - ov.cropTop).coerceAtLeast(0.1f)
                                if (cw > 0f && ch > 0f) ch / cw else 1f
                            }.getOrDefault(1f)
                            val drawW = (w * ov.widthFraction).coerceAtLeast(1f)
                            val drawH = (drawW * ovAspect).coerceAtLeast(1f)
                            val rad = Math.toRadians(-ov.rotationDeg.toDouble())
                            val cosR = kotlin.math.cos(rad).toFloat()
                            val sinR = kotlin.math.sin(rad).toFloat()
                            val invScale = if (ov.scale > 0.05f) 1f / ov.scale else 1f
                            val fx = if (ov.flipHorizontal) -1f else 1f
                            val fy = if (ov.flipVertical) -1f else 1f

                            fun toOverlayUv(pos: Offset): StrokePoint {
                                val dx = (pos.x - ov.x * w) * invScale
                                val dy = (pos.y - ov.y * h) * invScale
                                val rx = (dx * cosR - dy * sinR) * fx
                                val ry = (dx * sinR + dy * cosR) * fy
                                return StrokePoint(
                                    x = (rx / drawW + 0.5f).coerceIn(-0.2f, 1.2f),
                                    y = (ry / drawH + 0.5f).coerceIn(-0.2f, 1.2f)
                                )
                            }

                            val localPts = mutableListOf<StrokePoint>()
                            var wasPinchZooming = false
                            liveOverlayEraseScreenPts.clear()
                            localPts.add(toOverlayUv(down.position))
                            liveOverlayEraseScreenPts.add(StrokePoint((down.position.x / w).coerceIn(0f, 1f), (down.position.y / h).coerceIn(0f, 1f)))
                            activeCursorPos = down.position

                            while (true) {
                                val event = awaitPointerEvent()
                                val pressedCount = event.changes.count { it.pressed }
                                if (pressedCount == 0) break
                                if (pressedCount >= 2) {
                                    wasPinchZooming = true
                                    localPts.clear()
                                    liveOverlayEraseScreenPts.clear()
                                    activeCursorPos = null
                                    event.changes.forEach { it.consume() }
                                    val zoom = event.calculateZoom()
                                    val pan = event.calculatePan()
                                    canvasZoom = (canvasZoom * zoom).coerceIn(1f, 5f)
                                    if (canvasZoom > 1.02f) {
                                        canvasPanX = (canvasPanX + pan.x * canvasZoom).coerceIn(-w * 0.8f * canvasZoom, w * 0.8f * canvasZoom)
                                        canvasPanY = (canvasPanY + pan.y * canvasZoom).coerceIn(-h * 0.8f * canvasZoom, h * 0.8f * canvasZoom)
                                    } else {
                                        canvasPanX = 0f
                                        canvasPanY = 0f
                                    }
                                    continue
                                }
                                if (wasPinchZooming) continue
                                val change = event.changes.firstOrNull { it.id == down.id } ?: event.changes.firstOrNull()
                                if (change == null || !change.pressed) break
                                change.consume()
                                val uv = toOverlayUv(change.position)
                                val prev = localPts.lastOrNull()
                                if (prev == null || kotlin.math.hypot((uv.x - prev.x).toDouble(), (uv.y - prev.y).toDouble()) >= 0.008) {
                                    localPts.add(uv)
                                    liveOverlayEraseScreenPts.add(StrokePoint((change.position.x / w).coerceIn(0f, 1f), (change.position.y / h).coerceIn(0f, 1f)))
                                }
                                activeCursorPos = change.position
                            }
                            liveOverlayEraseScreenPts.clear()
                            activeCursorPos = null
                            if (!wasPinchZooming && localPts.isNotEmpty()) {
                                viewModel.appendOverlayEraseStroke(
                                    layerId = ov.id,
                                    stroke = DrawingStroke(
                                        style = if (state.overlayEraseIsRestore) BrushStyle.PEN else BrushStyle.ERASER,
                                        widthFraction = state.overlayEraseWidth,
                                        points = localPts.toList()
                                    )
                                )
                            }
                        }
                    }
                    // Clone Stamp gesture handler: tap to set source (or when unset), drag to paint cloned pixels
                    .pointerInput(isCloneStampMode, state.cloneSourceXNorm, state.cloneSourceYNorm, state.cloneRadiusFraction, state.cloneHardness, state.cloneOpacity) {
                        if (!isCloneStampMode) return@pointerInput
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            down.consume()
                            val w = size.width.toFloat().coerceAtLeast(1f)
                            val h = size.height.toFloat().coerceAtLeast(1f)
                            val startNormX = (down.position.x / w).coerceIn(0f, 1f)
                            val startNormY = (down.position.y / h).coerceIn(0f, 1f)
                            if (state.cloneSourceXNorm == null || state.cloneSourceYNorm == null) {
                                viewModel.setCloneSourcePoint(startNormX, startNormY)
                                return@awaitEachGesture
                            }
                            val pts = mutableListOf(startNormX to startNormY)
                            activeCursorPos = down.position
                            var moved = false
                            while (true) {
                                val event = awaitPointerEvent()
                                val pressed = event.changes.filter { it.pressed }
                                if (pressed.isEmpty()) break
                                if (pressed.size >= 2) {
                                    pts.clear()
                                    activeCursorPos = null
                                    break
                                }
                                val c = pressed.first()
                                c.consume()
                                val nx = (c.position.x / w).coerceIn(0f, 1f)
                                val ny = (c.position.y / h).coerceIn(0f, 1f)
                                if (kotlin.math.hypot(nx - startNormX, ny - startNormY) > 0.01f) {
                                    moved = true
                                }
                                pts.add(nx to ny)
                                activeCursorPos = c.position
                            }
                            activeCursorPos = null
                            if (moved && pts.size >= 2) {
                                viewModel.applyCloneStroke(pts)
                            } else if (!moved) {
                                viewModel.setCloneSourcePoint(startNormX, startNormY)
                            }
                        }
                    }
                    // Zero-slop drawing gesture handler in DRAW mode (2-finger pinch-zoom & pan cancels accidental stroke)
                    .pointerInput(isDrawMode, isEyedropper, isOverlayEraseMode, isCloneStampMode, state.activeBrushStyle, state.activeBrushColorHex, state.activeBrushWidth, state.activeBrushOpacity) {
                        if (!isDrawMode || isEyedropper || isOverlayEraseMode || isCloneStampMode) return@pointerInput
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
                                state.activeBrushStyle == BrushStyle.CIRCLE ||
                                state.activeBrushStyle == BrushStyle.RECTANGLE
                            val pointerId = down.id
                            var wasPinchZooming = false
                            while (true) {
                                val event = awaitPointerEvent()
                                val pressedCount = event.changes.count { it.pressed }
                                if (pressedCount == 0) break
                                if (pressedCount >= 2) {
                                    wasPinchZooming = true
                                    liveStrokePoints.clear()
                                    activeCursorPos = null
                                    event.changes.forEach { it.consume() }
                                    val zoom = event.calculateZoom()
                                    val pan = event.calculatePan()
                                    canvasZoom = (canvasZoom * zoom).coerceIn(1f, 5f)
                                    if (canvasZoom > 1.02f) {
                                        canvasPanX = (canvasPanX + pan.x * canvasZoom).coerceIn(-w * 0.8f * canvasZoom, w * 0.8f * canvasZoom)
                                        canvasPanY = (canvasPanY + pan.y * canvasZoom).coerceIn(-h * 0.8f * canvasZoom, h * 0.8f * canvasZoom)
                                    } else {
                                        canvasPanX = 0f
                                        canvasPanY = 0f
                                    }
                                    continue
                                }
                                if (wasPinchZooming) continue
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

                            if (!wasPinchZooming && liveStrokePoints.isNotEmpty()) {
                                val effectiveColor = withBrushOpacity(state.activeBrushColorHex, state.activeBrushOpacity)
                                val finishedStroke = DrawingStroke(
                                    style = state.activeBrushStyle,
                                    colorHex = effectiveColor,
                                    widthFraction = state.activeBrushWidth,
                                    opacity = state.activeBrushOpacity,
                                    points = liveStrokePoints.toList()
                                )
                                if (finishedStroke.style != BrushStyle.ERASER && finishedStroke.style != BrushStyle.SPOT_HEAL) {
                                    pendingStrokes.add(finishedStroke)
                                }
                                liveStrokePoints.clear()
                                activeCursorPos = null
                                viewModel.appendDrawingStroke(finishedStroke)
                            } else {
                                liveStrokePoints.clear()
                                activeCursorPos = null
                            }
                        }
                    }
                    // Tap-to-select + live drag/pinch/rotate layer OR pinch-to-zoom canvas when no layer selected
                    .pointerInput(isDrawMode, isEyedropper, isCropMode, isOverlayEraseMode, isCloneStampMode, state.selectedLayerId) {
                        if (isDrawMode || isEyedropper || isCropMode || isOverlayEraseMode || isCloneStampMode) return@pointerInput
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            if (down.isConsumed || isDraggingHandle) return@awaitEachGesture
                            val w = size.width.toFloat().coerceAtLeast(1f)
                            val h = size.height.toFloat().coerceAtLeast(1f)
                            var moved = false
                            var totalPanX = 0f
                            var totalPanY = 0f
                            var totalScale = 1f
                            var totalRot = 0f

                            var snapReady = false
                            var dragStartSel: com.example.domain.model.MemeLayer? = null
                            var otherCentersX: List<Float> = emptyList()
                            var otherCentersY: List<Float> = emptyList()
                            var snapEnabledNow = false
                            var gridModeNow = com.example.core.rendering.CompositionGridMode.OFF

                            try {
                                while (true) {
                                    val event = awaitPointerEvent()
                                    if (isDraggingHandle) break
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
                                                if (!snapReady) {
                                                    val uiNow = viewModel.uiState.value
                                                    dragStartSel = uiNow.selectedLayer
                                                    snapEnabledNow = uiNow.snapEnabled
                                                    gridModeNow = uiNow.gridMode
                                                    val s = dragStartSel
                                                    if (s != null && snapEnabledNow) {
                                                        val others = uiNow.document.layers.filter {
                                                            it.id != s.id && it.isVisible && it !is DrawingLayer
                                                        }
                                                        otherCentersX = others.map { it.x }
                                                        otherCentersY = others.map { it.y }
                                                    }
                                                    snapReady = true
                                                }
                                                val sel = dragStartSel
                                                if (sel != null && sel.isLocked) {
                                                    continue
                                                }
                                                isDraggingLayer = true
                                                totalPanX += pan.x / w
                                                totalPanY += pan.y / h
                                                totalScale = (totalScale * zoom).coerceIn(0.35f, 3.5f)
                                                totalRot += rot
                                                if (sel != null && snapEnabledNow) {
                                                    val snap = com.example.core.rendering.SnapGuideEngine.computeSnap(
                                                        candidateX = sel.x + totalPanX,
                                                        candidateY = sel.y + totalPanY,
                                                        otherLayerCentersX = otherCentersX,
                                                        otherLayerCentersY = otherCentersY,
                                                        gridMode = gridModeNow
                                                    )
                                                    val prevHasV = activeVerticalGuides.isNotEmpty()
                                                    val prevHasH = activeHorizontalGuides.isNotEmpty()
                                                    gesturePanX = snap.snappedX - sel.x
                                                    gesturePanY = snap.snappedY - sel.y
                                                    if (activeVerticalGuides != snap.verticalGuides) {
                                                        activeVerticalGuides = snap.verticalGuides
                                                    }
                                                    if (activeHorizontalGuides != snap.horizontalGuides) {
                                                        activeHorizontalGuides = snap.horizontalGuides
                                                    }
                                                    if ((!prevHasV && snap.verticalGuides.isNotEmpty()) ||
                                                        (!prevHasH && snap.horizontalGuides.isNotEmpty())
                                                    ) {
                                                        StudioHaptics.snap(hapticView)
                                                    }
                                                } else {
                                                    gesturePanX = totalPanX
                                                    gesturePanY = totalPanY
                                                    if (activeVerticalGuides.isNotEmpty()) activeVerticalGuides = emptyList()
                                                    if (activeHorizontalGuides.isNotEmpty()) activeHorizontalGuides = emptyList()
                                                }
                                                gestureScale = totalScale
                                                gestureRotation = totalRot
                                            } else {
                                                canvasZoom = (canvasZoom * zoom).coerceIn(1f, 4f)
                                                if (canvasZoom > 1.02f) {
                                                    canvasPanX = (canvasPanX + pan.x * canvasZoom).coerceIn(-w * 0.6f * canvasZoom, w * 0.6f * canvasZoom)
                                                    canvasPanY = (canvasPanY + pan.y * canvasZoom).coerceIn(-h * 0.6f * canvasZoom, h * 0.6f * canvasZoom)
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
                                if (moved && isDraggingLayer && selId != null && !isDraggingHandle) {
                                    viewModel.commitLayerGestureTransform(
                                        layerId = selId,
                                        dxFraction = gesturePanX,
                                        dyFraction = gesturePanY,
                                        scaleFactor = totalScale,
                                        rotationDelta = totalRot
                                    )
                                } else if (!moved && !isDraggingHandle) {
                                    val nowTap = System.currentTimeMillis()
                                    val prevSelected = state.selectedLayerId
                                    val nx = (down.position.x / w).coerceIn(0f, 1f)
                                    val ny = (down.position.y / h).coerceIn(0f, 1f)
                                    viewModel.selectLayerAt(normX = nx, normY = ny)
                                    val nowSelected = viewModel.uiState.value.selectedLayerId
                                    if (nowSelected == null) {
                                        val hitSlot = viewModel.photoSlotAt(nx, ny)
                                        if (hitSlot != null) {
                                            viewModel.selectPhotoSlot(hitSlot.id)
                                            if (hitSlot.imagePath.isNullOrBlank()) {
                                                pendingSlotId = hitSlot.id
                                                slotPhotoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                            } else {
                                                viewModel.selectTool("PHOTO")
                                            }
                                        }
                                        lastTapTimeMs = nowTap
                                        lastTapLayerId = null
                                    } else if (nowSelected == lastTapLayerId && nowSelected == prevSelected && nowTap - lastTapTimeMs < 360L) {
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
                                activeVerticalGuides = emptyList()
                                activeHorizontalGuides = emptyList()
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

                // True 60/120fps live transformed active layer (holds exact GPU offset until bitmap catches up!)
                val lyrBmp = activeLayerBitmap
                if (lyrBmp != null && selectedLayer != null && !isDrawMode && !isCropMode && !state.isComparingOriginal) {
                    Image(
                        bitmap = lyrBmp,
                        contentDescription = "Selected layer preview",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                val rendered = activeLayerRenderedFor?.takeIf { it.id == selectedLayer.id }
                                val deltaX = if (rendered != null) selectedLayer.x - rendered.x else 0f
                                val deltaY = if (rendered != null) selectedLayer.y - rendered.y else 0f
                                val deltaScale = if (rendered != null && rendered.scale > 0.01f) {
                                    selectedLayer.scale / rendered.scale
                                } else 1f
                                val deltaRot = if (rendered != null) selectedLayer.rotationDeg - rendered.rotationDeg else 0f
                                val pivotX = rendered?.x ?: selectedLayer.x
                                val pivotY = rendered?.y ?: selectedLayer.y
                                transformOrigin = TransformOrigin(
                                    pivotX.coerceIn(0.05f, 0.95f),
                                    pivotY.coerceIn(0.05f, 0.95f)
                                )
                                translationX = (deltaX + gesturePanX) * size.width
                                translationY = (deltaY + gesturePanY) * size.height
                                scaleX = deltaScale * gestureScale
                                scaleY = deltaScale * gestureScale
                                rotationZ = deltaRot + gestureRotation
                            }
                    )
                }

                // Magnetic center snap guide lines while dragging
                // Optional editor-only composition grid overlay (never exported)
                if (state.gridMode.divisions >= 2 && !state.isComparingOriginal && !isCropMode) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val divs = state.gridMode.divisions
                        val lineCol = Color.White.copy(alpha = 0.28f)
                        for (i in 1 until divs) {
                            val fx = size.width * (i.toFloat() / divs)
                            val fy = size.height * (i.toFloat() / divs)
                            drawLine(
                                color = lineCol,
                                start = Offset(fx, 0f),
                                end = Offset(fx, size.height),
                                strokeWidth = 1.5f
                            )
                            drawLine(
                                color = lineCol,
                                start = Offset(0f, fy),
                                end = Offset(size.width, fy),
                                strokeWidth = 1.5f
                            )
                        }
                    }
                }

                // Live magnetic snap guide lines (center = cyan, other layer = gold, third/margin = soft white)
                if (isDraggingLayer && (activeVerticalGuides.isNotEmpty() || activeHorizontalGuides.isNotEmpty())) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        activeVerticalGuides.forEach { guide ->
                            val gx = guide.positionFraction * size.width
                            val guideColor = when (guide.kind) {
                                com.example.core.rendering.SnapTargetKind.CANVAS_CENTER -> ElectricCyan
                                com.example.core.rendering.SnapTargetKind.OTHER_LAYER -> Color(0xFFFFD43B)
                                else -> Color.White.copy(alpha = 0.72f)
                            }
                            drawLine(
                                color = guideColor,
                                start = Offset(gx, 0f),
                                end = Offset(gx, size.height),
                                strokeWidth = if (guide.kind == com.example.core.rendering.SnapTargetKind.CANVAS_CENTER ||
                                    guide.kind == com.example.core.rendering.SnapTargetKind.OTHER_LAYER
                                ) 2.5f else 1.8f
                            )
                        }
                        activeHorizontalGuides.forEach { guide ->
                            val gy = guide.positionFraction * size.height
                            val guideColor = when (guide.kind) {
                                com.example.core.rendering.SnapTargetKind.CANVAS_CENTER -> ElectricCyan
                                com.example.core.rendering.SnapTargetKind.OTHER_LAYER -> Color(0xFFFFD43B)
                                else -> Color.White.copy(alpha = 0.72f)
                            }
                            drawLine(
                                color = guideColor,
                                start = Offset(0f, gy),
                                end = Offset(size.width, gy),
                                strokeWidth = if (guide.kind == com.example.core.rendering.SnapTargetKind.CANVAS_CENTER ||
                                    guide.kind == com.example.core.rendering.SnapTargetKind.OTHER_LAYER
                                ) 2.5f else 1.8f
                            )
                        }
                    }
                }

                // Interactive razor-sharp corner & edge drag resize handles (Canva/CapCut style)
                val selBounds = activeLayerBounds
                if (selectedLayer != null && selBounds != null && !isDrawMode && !isCropMode && !isEyedropper && !isOverlayEraseMode && !isCloneStampMode && !state.isComparingOriginal && !isPeekingOriginal && selectedLayer.isVisible && selectedLayer !is DrawingLayer) {
                    LayerSelectionHandlesOverlay(
                        selectedLayer = selectedLayer,
                        bounds = selBounds,
                        canvasZoom = canvasZoom,
                        gesturePanX = gesturePanX,
                        gesturePanY = gesturePanY,
                        gestureScale = gestureScale,
                        gestureRotation = gestureRotation,
                        liveEdgeWidthFraction = liveEdgeWidthFraction,
                        liveEdgeHeightFraction = liveEdgeHeightFraction,
                        onHandleDragStart = {
                            isDraggingHandle = true
                            StudioHaptics.tick(hapticView)
                            viewModel.beginGestureUndo()
                        },
                        onCornerScaleChange = { scaleFactor, label ->
                            gestureScale = scaleFactor.coerceIn(0.25f, 4.5f)
                            handleReadoutLabel = label
                        },
                        onCornerScaleEnd = { finalScale ->
                            if (kotlin.math.abs(finalScale - 1f) >= 0.01f) {
                                viewModel.commitLayerGestureTransform(
                                    layerId = selectedLayer.id,
                                    dxFraction = 0f,
                                    dyFraction = 0f,
                                    scaleFactor = finalScale,
                                    rotationDelta = 0f,
                                    recordUndo = false
                                )
                            }
                            gestureScale = 1f
                            handleReadoutLabel = null
                            isDraggingHandle = false
                        },
                        onTextWidthChange = { nextW ->
                            liveEdgeWidthFraction = nextW
                            handleReadoutLabel = "Text Width ${(nextW * 100).roundToInt()}%"
                            viewModel.updateTextMaxWidthLive(selectedLayer.id, nextW)
                        },
                        onOverlayWidthChange = { nextW ->
                            liveEdgeWidthFraction = nextW
                            handleReadoutLabel = "Image Width ${(nextW * 100).roundToInt()}%"
                            viewModel.updateOverlayWidthLive(selectedLayer.id, nextW)
                        },
                        onShapeSizeChange = { nextW, nextH ->
                            liveEdgeWidthFraction = nextW
                            liveEdgeHeightFraction = nextH
                            handleReadoutLabel = "Size ${(nextW * 100).roundToInt()}% × ${(nextH * 100).roundToInt()}%"
                            viewModel.updateShapeSizeLive(selectedLayer.id, nextW, nextH)
                        },
                        onEdgeDragEnd = {
                            liveEdgeWidthFraction = null
                            liveEdgeHeightFraction = null
                            handleReadoutLabel = null
                            isDraggingHandle = false
                        },
                        modifier = Modifier.fillMaxSize()
                    )
                }

                // Compact numeric transform readout pill (isolated composable so drags never recompose canvas)
                val activeHandleReadout = handleReadoutLabel
                if (activeHandleReadout != null && !state.isComparingOriginal && !isCropMode) {
                    Surface(
                        color = Color(0xD80A0D16),
                        shape = RoundedCornerShape(50),
                        border = BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.7f)),
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 10.dp)
                            .testTag("layer_handle_readout_pill")
                    ) {
                        Text(
                            text = activeHandleReadout,
                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                            color = ElectricCyan,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                        )
                    }
                } else if (isDraggingLayer && selectedLayer != null && !state.isComparingOriginal && !isCropMode) {
                    LiveTransformReadoutPill(
                        selectedLayer = selectedLayer,
                        gesturePanX = { gesturePanX },
                        gesturePanY = { gesturePanY },
                        gestureScale = { gestureScale },
                        gestureRotation = { gestureRotation },
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 10.dp)
                    )
                }

                // Draggable Before / After Split Wipe comparison overlay
                if (state.isComparingOriginal) {
                    val origBmp = originalPreviewBitmap
                    if (origBmp != null) {
                        Image(
                            bitmap = origBmp,
                            contentDescription = "Original unedited image",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .fillMaxSize()
                                .drawWithContent {
                                    val splitX = size.width * splitCompareFraction.coerceIn(0.02f, 0.98f)
                                    clipRect(right = splitX) {
                                        this@drawWithContent.drawContent()
                                    }
                                }
                        )
                    }
                    var crossedCenter by remember { mutableStateOf(false) }
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .pointerInput(Unit) {
                                awaitEachGesture {
                                    val down = awaitFirstDown(requireUnconsumed = false)
                                    down.consume()
                                    val w = size.width.toFloat().coerceAtLeast(1f)
                                    splitCompareFraction = (down.position.x / w).coerceIn(0.05f, 0.95f)
                                    while (true) {
                                        val ev = awaitPointerEvent()
                                        val ch = ev.changes.firstOrNull { it.id == down.id } ?: ev.changes.firstOrNull()
                                        if (ch == null || !ch.pressed) break
                                        ch.consume()
                                        val next = (ch.position.x / w).coerceIn(0.05f, 0.95f)
                                        val nearMid = kotlin.math.abs(next - 0.5f) < 0.02f
                                        if (nearMid && !crossedCenter) {
                                            StudioHaptics.tick(hapticView)
                                            crossedCenter = true
                                        } else if (!nearMid) {
                                            crossedCenter = false
                                        }
                                        splitCompareFraction = next
                                    }
                                }
                            }
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val x = size.width * splitCompareFraction.coerceIn(0.05f, 0.95f)
                            drawLine(
                                color = Color.White,
                                start = Offset(x, 0f),
                                end = Offset(x, size.height),
                                strokeWidth = 3.5f
                            )
                            drawCircle(
                                color = Color(0xE60A0D16),
                                radius = 26f,
                                center = Offset(x, size.height * 0.5f)
                            )
                            drawCircle(
                                color = ElectricCyan,
                                radius = 26f,
                                center = Offset(x, size.height * 0.5f),
                                style = Stroke(width = 3f)
                            )
                            drawLine(
                                color = Color.White,
                                start = Offset(x - 10f, size.height * 0.5f),
                                end = Offset(x - 3f, size.height * 0.5f - 6f),
                                strokeWidth = 2.5f
                            )
                            drawLine(
                                color = Color.White,
                                start = Offset(x - 10f, size.height * 0.5f),
                                end = Offset(x - 3f, size.height * 0.5f + 6f),
                                strokeWidth = 2.5f
                            )
                            drawLine(
                                color = Color.White,
                                start = Offset(x + 10f, size.height * 0.5f),
                                end = Offset(x + 3f, size.height * 0.5f - 6f),
                                strokeWidth = 2.5f
                            )
                            drawLine(
                                color = Color.White,
                                start = Offset(x + 10f, size.height * 0.5f),
                                end = Offset(x + 3f, size.height * 0.5f + 6f),
                                strokeWidth = 2.5f
                            )
                        }
                        Surface(
                            color = Color(0xCC0A0D16),
                            shape = RoundedCornerShape(50),
                            border = BorderStroke(1.dp, StudioCoral.copy(alpha = 0.8f)),
                            modifier = Modifier.align(Alignment.TopStart).padding(8.dp)
                        ) {
                            Text(
                                "BEFORE",
                                style = MaterialTheme.typography.labelSmall,
                                color = StudioCoral,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                        Surface(
                            color = Color(0xCC0A0D16),
                            shape = RoundedCornerShape(50),
                            border = BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.8f)),
                            modifier = Modifier.align(Alignment.TopEnd).padding(8.dp)
                        ) {
                            Text(
                                "AFTER",
                                style = MaterialTheme.typography.labelSmall,
                                color = ElectricCyan,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }
                }

                // Press-and-hold full-canvas original peek overlay
                if (isPeekingOriginal && !state.isComparingOriginal) {
                    val origBmp = originalPreviewBitmap
                    if (origBmp != null) {
                        Image(
                            bitmap = origBmp,
                            contentDescription = "Original unedited preview",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    Surface(
                        color = Color(0xD80A0D16),
                        shape = RoundedCornerShape(50),
                        border = BorderStroke(1.dp, StudioCoral.copy(alpha = 0.85f)),
                        modifier = Modifier.align(Alignment.TopCenter).padding(top = 8.dp)
                    ) {
                        Text(
                            "ORIGINAL",
                            style = MaterialTheme.typography.labelSmall,
                            color = StudioCoral,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                        )
                    }
                }

                // Live + pending committed drawing overlay + brush preview ring + eyedropper hex loupe
                val edPos = eyedropperHoverPos
                val edCol = eyedropperHoverColor
                if (pendingStrokes.isNotEmpty() || liveStrokePoints.isNotEmpty() || liveOverlayEraseScreenPts.isNotEmpty() || activeCursorPos != null || (edPos != null && edCol != null)) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val minDim = minOf(size.width, size.height)
                        pendingStrokes.forEach { stroke ->
                            drawComposeStroke(stroke, size.width, size.height, minDim)
                        }
                        if (liveOverlayEraseScreenPts.isNotEmpty()) {
                            val trailCol = if (state.overlayEraseIsRestore) com.example.ui.theme.StudioEmerald.copy(alpha = 0.55f) else StudioCoral.copy(alpha = 0.55f)
                            val ovW = activeEraseOverlay?.let { size.width * it.widthFraction * it.scale } ?: (minDim * 0.4f)
                            val strokeW = (state.overlayEraseWidth * ovW).coerceAtLeast(8f)
                            if (liveOverlayEraseScreenPts.size == 1) {
                                val p = liveOverlayEraseScreenPts[0]
                                drawCircle(trailCol, radius = strokeW / 2f, center = Offset(p.x * size.width, p.y * size.height))
                            } else {
                                drawPath(
                                    buildComposeSmoothPath(liveOverlayEraseScreenPts, size.width, size.height),
                                    trailCol,
                                    style = Stroke(width = strokeW, cap = StrokeCap.Round, join = StrokeJoin.Round)
                                )
                            }
                        }
                        if (liveStrokePoints.isNotEmpty()) {
                            val activeStroke = DrawingStroke(
                                style = state.activeBrushStyle,
                                colorHex = withBrushOpacity(state.activeBrushColorHex, state.activeBrushOpacity),
                                widthFraction = state.activeBrushWidth,
                                opacity = state.activeBrushOpacity,
                                points = liveStrokePoints
                            )
                            drawComposeStroke(activeStroke, size.width, size.height, minDim)
                        }
                        val cursor = activeCursorPos
                        if (cursor != null) {
                            val radius = if (isOverlayEraseMode) {
                                val ovW = activeEraseOverlay?.let { size.width * it.widthFraction * it.scale } ?: (minDim * 0.4f)
                                (state.overlayEraseWidth * ovW * 0.5f).coerceAtLeast(8f)
                            } else {
                                val radiusMul = when (state.activeBrushStyle) {
                                    BrushStyle.ERASER -> 0.8f
                                    BrushStyle.HIGHLIGHTER -> 0.95f
                                    BrushStyle.CENSOR_MOSAIC -> 0.72f
                                    BrushStyle.CENSOR_BLUR -> 1.05f
                                    BrushStyle.CENSOR_REDACT -> 0.85f
                                    BrushStyle.SPOT_HEAL -> 0.95f
                                    else -> 0.5f
                                }
                                (state.activeBrushWidth * minDim * radiusMul).coerceAtLeast(8f)
                            }
                            val ringColor = if (isOverlayEraseMode) {
                                if (state.overlayEraseIsRestore) com.example.ui.theme.StudioEmerald else StudioCoral
                            } else when (state.activeBrushStyle) {
                                BrushStyle.ERASER -> StudioCoral
                                BrushStyle.SPOT_HEAL -> ElectricCyan
                                BrushStyle.CENSOR_MOSAIC, BrushStyle.CENSOR_BLUR, BrushStyle.CENSOR_REDACT -> Color.White.copy(alpha = 0.9f)
                                else -> Color(state.activeBrushColorHex).copy(alpha = 0.92f)
                            }
                            if (isOverlayEraseMode || state.activeBrushStyle == BrushStyle.ERASER) {
                                drawCircle(
                                    color = if (isOverlayEraseMode && state.overlayEraseIsRestore) com.example.ui.theme.StudioEmerald.copy(alpha = 0.18f) else Color.White.copy(alpha = 0.22f),
                                    radius = radius,
                                    center = cursor
                                )
                            }
                            drawCircle(
                                color = Color.Black.copy(alpha = 0.55f),
                                radius = radius + 1.5f,
                                center = cursor,
                                style = Stroke(width = 3f)
                            )
                            drawCircle(
                                color = ringColor,
                                radius = radius,
                                center = cursor,
                                style = Stroke(width = 2.4f)
                            )
                        }
                        if (edPos != null && edCol != null) {
                            val loupeY = (edPos.y - 68f).coerceAtLeast(42f)
                            val loupeCenter = Offset(edPos.x.coerceIn(42f, size.width - 42f), loupeY)
                            drawCircle(color = Color.Black.copy(alpha = 0.72f), radius = 38f, center = loupeCenter)
                            drawCircle(color = edCol, radius = 31f, center = loupeCenter)
                            drawCircle(color = Color.White, radius = 31f, center = loupeCenter, style = Stroke(width = 4f))
                            drawCircle(color = ElectricCyan, radius = 35f, center = loupeCenter, style = Stroke(width = 1.5f))
                            // Sample target reticle
                            drawCircle(color = Color.White, radius = 6f, center = edPos, style = Stroke(width = 2f))
                            drawCircle(color = Color.Black, radius = 8f, center = edPos, style = Stroke(width = 1f))
                        }
                        if (isCloneStampMode && state.cloneSourceXNorm != null && state.cloneSourceYNorm != null) {
                            val sx = state.cloneSourceXNorm * size.width
                            val sy = state.cloneSourceYNorm * size.height
                            drawCircle(color = Color.Black.copy(alpha = 0.7f), radius = 15f, center = Offset(sx, sy), style = Stroke(width = 3.5f))
                            drawCircle(color = ElectricCyan, radius = 15f, center = Offset(sx, sy), style = Stroke(width = 2f))
                            drawLine(ElectricCyan, Offset(sx - 22f, sy), Offset(sx + 22f, sy), strokeWidth = 1.6f)
                            drawLine(ElectricCyan, Offset(sx, sy - 22f), Offset(sx, sy + 22f), strokeWidth = 1.6f)
                        }
                    }
                    if (edPos != null && edCol != null) {
                        val rgb = (edCol.red * 255).toInt().shl(16) or
                            (edCol.green * 255).toInt().shl(8) or
                            (edCol.blue * 255).toInt()
                        val hexText = String.format(java.util.Locale.US, "#%06X", rgb and 0xFFFFFF)
                        Surface(
                            color = Color(0xE60A0D16),
                            shape = RoundedCornerShape(50),
                            border = BorderStroke(1.dp, edCol),
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .padding(top = 8.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(12.dp)
                                        .clip(CircleShape)
                                        .background(edCol)
                                        .border(1.dp, Color.White, CircleShape)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    hexText,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White
                                )
                            }
                        }
                    }
                }
            }
            }

            if (state.isOverlayEraseMode && !isCropMode && !isEyedropper && state.selectedImageOverlayLayer != null) {
                Surface(
                    color = Color(0xE60A0D16),
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(
                        1.dp,
                        if (state.overlayEraseIsRestore) com.example.ui.theme.StudioEmerald else StudioCoral
                    ),
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 8.dp)
                        .testTag("overlay_erase_active_pill")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(start = 12.dp, end = 4.dp, top = 2.dp, bottom = 2.dp)
                    ) {
                        Text(
                            if (state.overlayEraseIsRestore) "Restoring overlay • 2 fingers zoom" else "Erasing overlay • 2 fingers zoom",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (state.overlayEraseIsRestore) com.example.ui.theme.StudioEmerald else StudioCoral
                        )
                        IconButton(
                            onClick = { viewModel.setOverlayEraseMode(false) },
                            modifier = Modifier.testTag("overlay_erase_done_btn")
                        ) {
                            Icon(Icons.Rounded.Check, contentDescription = "Done erasing", tint = Color.White, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }

            if (isEyedropper && eyedropperHoverPos == null && !isCropMode) {
                Surface(
                    color = Color(0xE60A0D16),
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.8f)),
                    modifier = Modifier.align(Alignment.TopCenter).padding(top = 8.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(start = 12.dp, end = 4.dp, top = 2.dp, bottom = 2.dp)
                    ) {
                        Text(
                            "Tap canvas to pick color",
                            style = MaterialTheme.typography.labelSmall,
                            color = ElectricCyan
                        )
                        IconButton(
                            onClick = { viewModel.setEyedropperActive(false) },
                            modifier = Modifier.testTag("eyedropper_cancel_btn")
                        ) {
                            Icon(Icons.Rounded.Close, contentDescription = "Cancel color picker", tint = ElectricCyan, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }

            if (!isCropMode && canvasZoom > 1.05f) {
                Surface(
                    onClick = {
                        StudioHaptics.tick(hapticView)
                        canvasZoom = 1f
                        canvasPanX = 0f
                        canvasPanY = 0f
                    },
                    color = Color(0xDD121726),
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.7f)),
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(8.dp)
                        .testTag("img_editor_zoom_fit_btn")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Icon(Icons.Rounded.FitScreen, contentDescription = null, tint = ElectricCyan, modifier = Modifier.size(15.dp))
                        Text(
                            "Fit • ${(canvasZoom * 100).toInt()}%",
                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                            color = ElectricCyan
                        )
                    }
                }
            }

            if (!isCropMode && !state.isComparingOriginal && !isEyedropper && !isDraggingLayer) {
                Surface(
                    color = if (isPeekingOriginal) StudioCoral.copy(alpha = 0.25f) else Color(0xCC121726),
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(
                        1.dp,
                        if (isPeekingOriginal) StudioCoral else MaterialTheme.colorScheme.outlineVariant
                    ),
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(6.dp)
                        .minimumInteractiveComponentSize()
                        .pointerInput(Unit) {
                            awaitEachGesture {
                                awaitFirstDown(requireUnconsumed = false)
                                StudioHaptics.tick(hapticView)
                                isPeekingOriginal = true
                                try {
                                    while (true) {
                                        val ev = awaitPointerEvent()
                                        if (ev.changes.none { it.pressed }) break
                                    }
                                } finally {
                                    isPeekingOriginal = false
                                }
                            }
                        }
                        .testTag("img_editor_peek_btn")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                    ) {
                        Icon(
                            Icons.Rounded.Visibility,
                            contentDescription = "Hold to peek original image",
                            tint = if (isPeekingOriginal) StudioCoral else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            "Peek",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isPeekingOriginal) StudioCoral else MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            // Layer-anchored one-finger rotate handle pill (hidden during erase/crop/draw so it never blocks touches)
            if (!isCropMode && !isDrawMode && !isEyedropper && !isOverlayEraseMode && !isCloneStampMode && !isDraggingHandle && selectedLayer != null && !selectedLayer.isLocked && selectedLayer !is DrawingLayer) {
                LayerRotateHandleKnob(
                    selectedLayer = selectedLayer,
                    containerW = constraints.maxWidth.toFloat().coerceAtLeast(1f),
                    containerH = constraints.maxHeight.toFloat().coerceAtLeast(1f),
                    canvasZoom = canvasZoom,
                    canvasPanX = canvasPanX,
                    canvasPanY = canvasPanY,
                    gesturePanX = { gesturePanX },
                    gesturePanY = { gesturePanY },
                    gestureRotation = { gestureRotation },
                    getStartRotation = { viewModel.uiState.value.selectedLayer?.rotationDeg ?: selectedLayer.rotationDeg },
                    onGestureRotationChange = { gestureRotation = it },
                    onCommitRotation = { delta ->
                        viewModel.commitLayerGestureTransform(
                            layerId = selectedLayer.id,
                            dxFraction = 0f,
                            dyFraction = 0f,
                            scaleFactor = 1f,
                            rotationDelta = delta
                        )
                    },
                    modifier = Modifier.align(Alignment.TopStart)
                )
            }

            StudioStatusPill(
                message = state.statusMessage,
                onDismiss = { viewModel.clearStatusMessage() },
                compact = true,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = if (isEyedropper || isOverlayEraseMode || canvasZoom > 1.05f) 48.dp else 4.dp)
            )
        }

        // Hide redundant layer bar, tool panel, and tab strip in Crop Mode so the crop stage gets maximum screen height
        if (!isCropModeActiveNow) {
            val selLayer = state.selectedLayer
            val togglePanelExpand: () -> Unit = { panelState.toggleExpanded() }
            val onDragPanelDelta: (androidx.compose.ui.unit.Dp) -> Unit = { deltaDp ->
                panelState.updateOffset(
                    (panelState.heightOffsetDp + deltaDp.value)
                        .coerceIn(
                            (minPanelHeightDp - basePanelHeightDp).value,
                            (maxPanelHeightDp - basePanelHeightDp).value
                        )
                )
            }

            // PicsArt-style Quick Layer Action Strip (also acts as drag/expand handle when a layer is selected)
            AnimatedVisibility(
                visible = selLayer != null && state.activeTool != "DRAW",
                enter = expandVertically(tween(170)) + fadeIn(tween(150)),
                exit = shrinkVertically(tween(150)) + fadeOut(tween(120))
            ) {
                if (selLayer != null) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    tonalElevation = 2.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .pointerInput(basePanelHeightDp, maxPanelHeightDp) {
                            detectTapGestures(
                                onDoubleTap = {
                                    StudioHaptics.tick(hapticView)
                                    panelState.reset()
                                }
                            )
                        }
                        .pointerInput(basePanelHeightDp, maxPanelHeightDp) {
                            detectVerticalDragGestures(
                                onDragStart = { isDraggingPanel = true },
                                onDragEnd = { isDraggingPanel = false },
                                onDragCancel = { isDraggingPanel = false }
                            ) { _, dragAmountPx ->
                                val deltaDp = with(density) { (-dragAmountPx).toDp() }
                                onDragPanelDelta(deltaDp)
                            }
                        }
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 5.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .width(36.dp)
                                .height(4.dp)
                                .clip(RoundedCornerShape(50))
                                .background(
                                    if (isDraggingPanel) MaterialTheme.colorScheme.secondary
                                    else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
                                )
                        )
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 10.dp, end = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = selLayer.name,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.secondary,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            var showLayerMenu by remember(selLayer.id) { mutableStateOf(false) }
                            IconButton(onClick = { viewModel.toggleLayerLock(selLayer.id) }) {
                                Icon(
                                    if (selLayer.isLocked) Icons.Rounded.Lock else Icons.Rounded.LockOpen,
                                    contentDescription = "Lock/unlock layer",
                                    tint = if (selLayer.isLocked) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            IconButton(onClick = { viewModel.deleteLayer(selLayer.id) }) {
                                Icon(Icons.Rounded.Delete, contentDescription = "Delete layer", tint = StudioCoral, modifier = Modifier.size(18.dp))
                            }
                            Box {
                                IconButton(
                                    onClick = { StudioHaptics.tick(hapticView); showLayerMenu = true },
                                    modifier = Modifier.testTag("img_layer_more_btn")
                                ) {
                                    Icon(Icons.Rounded.MoreVert, contentDescription = "More layer actions", modifier = Modifier.size(18.dp))
                                }
                                DropdownMenu(
                                    expanded = showLayerMenu,
                                    onDismissRequest = { showLayerMenu = false }
                                ) {
                                    DropdownMenuItem(
                                        text = { Text("Bring forward") },
                                        leadingIcon = { Icon(Icons.Rounded.ArrowUpward, contentDescription = null, modifier = Modifier.size(18.dp)) },
                                        onClick = {
                                            showLayerMenu = false
                                            viewModel.moveLayerOrder(selLayer.id, +1)
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Send backward") },
                                        leadingIcon = { Icon(Icons.Rounded.ArrowDownward, contentDescription = null, modifier = Modifier.size(18.dp)) },
                                        onClick = {
                                            showLayerMenu = false
                                            viewModel.moveLayerOrder(selLayer.id, -1)
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Duplicate") },
                                        leadingIcon = { Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp)) },
                                        onClick = {
                                            showLayerMenu = false
                                            viewModel.duplicateLayer(selLayer.id)
                                        }
                                    )
                                }
                            }
                            IconButton(
                                onClick = {
                                    StudioHaptics.tick(hapticView)
                                    togglePanelExpand()
                                },
                                modifier = Modifier.testTag("img_panel_resize_toggle_btn")
                            ) {
                                Icon(
                                    if (panelState.isExpanded) Icons.Rounded.KeyboardArrowDown else Icons.Rounded.KeyboardArrowUp,
                                    contentDescription = if (panelState.isExpanded) "Shrink editing panel" else "Expand editing panel",
                                    tint = if (panelState.isExpanded) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                    }
                }
                }
            }
            if (selLayer == null || state.activeTool == "DRAW") {
                EditorPanelResizeHandle(
                    isExpanded = panelState.isExpanded,
                    onToggleExpand = togglePanelExpand,
                    onDragDeltaDp = onDragPanelDelta,
                    onResetHeight = { panelState.reset() },
                    onDragStateChange = { isDraggingPanel = it },
                    testTagPrefix = "img_panel_resize"
                )
            }

            // Contextual Tool Panel (responsive & drag-resizable)
            val panelBgFade = MaterialTheme.colorScheme.surface
            Surface(
                color = panelBgFade,
                tonalElevation = 4.dp,
                modifier = Modifier.fillMaxWidth().height(resolvedPanelHeightDp)
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    Crossfade(
                        targetState = state.activeTool,
                        animationSpec = tween(150),
                        label = "img_tool_panel_crossfade"
                    ) { tool ->
                    when (tool) {
                        "TEXT" -> TextToolPanel(
                            state = state,
                            viewModel = viewModel,
                            fonts = fonts,
                            creatorHandle = creatorHandle,
                            onPickTextTexture = {
                                textTexturePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            },
                            onOpenBadgeBuilder = { showBadgeBuilderDialog = true }
                        )
                        "DRAW" -> DrawToolPanel(state, viewModel)
                        "SHAPE" -> ShapeToolPanel(state, viewModel, fonts = fonts)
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
                            onOpenStickerLibrary = { showCustomStickerLibrary = true },
                            onInsertCutout = { item ->
                                viewModel.addImageOverlayFromPath(item.file.absolutePath, item.name)
                            },
                            onPickSlotPhoto = { slotId ->
                                pendingSlotId = slotId
                                slotPhotoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            }
                        )
                        "ADJUST" -> AdjustToolPanel(state, viewModel, filterThumbnails = filterThumbnails)
                        "CANVAS" -> CanvasToolPanel(
                            state = state,
                            viewModel = viewModel,
                            onRequestSaveTemplate = {
                                templateTitleInput = doc.title
                                templateCategoryInput = TemplateCategory.SOCIAL_MEDIA
                                showSaveTemplateDialog = true
                            }
                        )
                        "LAYERS" -> LayersToolPanel(state, viewModel, fonts = fonts)
                    }
                    }
                    VerticalBottomScrollFade(
                        fadeColor = panelBgFade,
                        modifier = Modifier.align(Alignment.BottomCenter)
                    )
                }
            }

            // Clean PicsArt-style Bottom Editor Tool Strip (no Stickers)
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
                        .padding(horizontal = 8.dp, vertical = 2.dp),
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

    if (showBadgeBuilderDialog) {
        WatermarkBadgeBuilderDialog(
            initialHandle = creatorHandle,
            onDismiss = { showBadgeBuilderDialog = false },
            onStampBadge = { cfg ->
                viewModel.stampWatermarkBadge(cfg)
                showBadgeBuilderDialog = false
            }
        )
    }

    if (showCustomStickerLibrary) {
        CustomStickerLibraryDialog(
            onDismiss = { showCustomStickerLibrary = false },
            onSelectSticker = { asset ->
                viewModel.addCustomStickerFromPath(asset.filePath, asset.name)
            }
        )
    }

    if (showSaveTemplateDialog) {
        AlertDialog(
            onDismissRequest = { showSaveTemplateDialog = false },
            title = { Text("Save as Personal Template") },
            text = {
                Column(
                    modifier = Modifier
                        .verticalScroll(rememberScrollState())
                        .imePadding(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = templateTitleInput,
                        onValueChange = { templateTitleInput = it },
                        label = { Text("Template name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text("Category", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary)
                    val catScroll = rememberScrollState()
                    val dlgBg = MaterialTheme.colorScheme.surfaceContainerHigh
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScrollFade(catScroll, dlgBg)
                            .horizontalScroll(catScroll),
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
                Column(
                    modifier = Modifier
                        .verticalScroll(rememberScrollState())
                        .imePadding()
                ) {
                    OutlinedTextField(
                        value = quickEditText,
                        onValueChange = { quickEditText = it },
                        label = { Text(if (isText) "TE / HI / EN (*wrap* words to highlight)" else "Type TE / HI / EN text") },
                        minLines = 2,
                        maxLines = 4,
                        modifier = Modifier.fillMaxWidth().testTag("img_quick_edit_input")
                    )
                }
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

    if (showRenameDialog) {
        AlertDialog(
            onDismissRequest = { showRenameDialog = false },
            title = { Text("Rename Meme Project") },
            text = {
                Column(
                    modifier = Modifier
                        .verticalScroll(rememberScrollState())
                        .imePadding()
                ) {
                    OutlinedTextField(
                        value = renameTitleInput,
                        onValueChange = { renameTitleInput = it },
                        label = { Text("Project title") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("img_rename_input")
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.renameDocument(renameTitleInput)
                        showRenameDialog = false
                    },
                    modifier = Modifier.testTag("img_rename_confirm")
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showRenameDialog = false }) { Text("Cancel") }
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
        BrushStyle.CENSOR_BLUR -> {
            val blurPreviewColor = Color(0x66B0C4DE)
            val width = strokePx * 2.1f
            if (stroke.points.size == 1) {
                val p = stroke.points[0]
                drawCircle(blurPreviewColor, radius = width / 2f, center = Offset(p.x * w, p.y * h))
            } else {
                val path = buildComposeSmoothPath(stroke.points, w, h)
                drawPath(path, blurPreviewColor, style = Stroke(width = width, cap = StrokeCap.Round, join = StrokeJoin.Round))
            }
        }
        BrushStyle.SPOT_HEAL -> {
            val healPreviewColor = Color(0x6600D2FF)
            val width = strokePx * 1.9f
            if (stroke.points.size == 1) {
                val p = stroke.points[0]
                drawCircle(healPreviewColor, radius = width / 2f, center = Offset(p.x * w, p.y * h))
            } else {
                val path = buildComposeSmoothPath(stroke.points, w, h)
                drawPath(path, healPreviewColor, style = Stroke(width = width, cap = StrokeCap.Round, join = StrokeJoin.Round))
            }
        }
        BrushStyle.CENSOR_REDACT -> {
            val barColor = Color(0xEE0C0E14)
            if (stroke.points.size == 1) {
                val pt = stroke.points[0]
                val hw = strokePx * 1.4f
                val hh = strokePx * 0.72f
                drawRoundRect(
                    color = barColor,
                    topLeft = Offset(pt.x * w - hw, pt.y * h - hh),
                    size = Size(hw * 2f, hh * 2f),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(6f, 6f)
                )
            } else {
                val p1 = stroke.points.first()
                val p2 = stroke.points.last()
                val pad = strokePx * 0.85f
                val left = minOf(p1.x, p2.x) * w - pad
                val top = minOf(p1.y, p2.y) * h - pad
                val right = maxOf(p1.x, p2.x) * w + pad
                val bottom = maxOf(p1.y, p2.y) * h + pad
                drawRoundRect(
                    color = barColor,
                    topLeft = Offset(left, top),
                    size = Size((right - left).coerceAtLeast(4f), (bottom - top).coerceAtLeast(4f)),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(8f, 8f)
                )
            }
        }
        BrushStyle.ERASER -> {
            val eraserFill = Color.White.copy(alpha = 0.28f)
            val eraserEdge = StudioCoral.copy(alpha = 0.85f)
            val width = strokePx * 1.6f
            if (stroke.points.size == 1) {
                val p = stroke.points[0]
                val c = Offset(p.x * w, p.y * h)
                drawCircle(eraserFill, radius = width / 2f, center = c)
                drawCircle(eraserEdge, radius = width / 2f, center = c, style = Stroke(width = 2f))
            } else {
                val path = buildComposeSmoothPath(stroke.points, w, h)
                drawPath(path, eraserFill, style = Stroke(width = width, cap = StrokeCap.Round, join = StrokeJoin.Round))
                drawPath(path, eraserEdge, style = Stroke(width = 2f, cap = StrokeCap.Round, join = StrokeJoin.Round))
            }
        }
        BrushStyle.LINE, BrushStyle.ARROW, BrushStyle.CIRCLE, BrushStyle.RECTANGLE -> {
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
                BrushStyle.RECTANGLE -> {
                    val left = minOf(start.x, end.x)
                    val top = minOf(start.y, end.y)
                    val rectW = kotlin.math.abs(end.x - start.x)
                    val rectH = kotlin.math.abs(end.y - start.y)
                    val r = (strokePx * 0.9f).coerceAtLeast(4f)
                    drawRoundRect(
                        color = color,
                        topLeft = Offset(left, top),
                        size = Size(rectW, rectH),
                        cornerRadius = androidx.compose.ui.geometry.CornerRadius(r, r),
                        style = Stroke(width = strokePx, join = StrokeJoin.Round)
                    )
                }
                BrushStyle.PEN,
                BrushStyle.HIGHLIGHTER,
                BrushStyle.NEON_GLOW,
                BrushStyle.ERASER,
                BrushStyle.CENSOR_MOSAIC,
                BrushStyle.CENSOR_BLUR,
                BrushStyle.CENSOR_REDACT,
                BrushStyle.SPOT_HEAL -> Unit
            }
        }
        BrushStyle.NEON_GLOW -> {
            val baseColor = Color(stroke.colorHex.toInt())
            val passes = listOf(
                Triple(strokePx * 2.9f, baseColor.copy(alpha = (baseColor.alpha * 0.24f).coerceIn(0f, 1f)), Unit),
                Triple(strokePx * 1.7f, baseColor.copy(alpha = (baseColor.alpha * 0.52f).coerceIn(0f, 1f)), Unit),
                Triple((strokePx * 0.58f).coerceAtLeast(2f), Color.White.copy(alpha = (baseColor.alpha * 0.96f).coerceIn(0f, 1f)), Unit)
            )
            if (stroke.points.size == 1) {
                val p = stroke.points[0]
                passes.forEach { (widthPx, c, _) ->
                    drawCircle(color = c, radius = widthPx / 2f, center = Offset(p.x * w, p.y * h))
                }
            } else {
                val path = buildComposeSmoothPath(stroke.points, w, h)
                passes.forEach { (widthPx, c, _) ->
                    drawPath(path, color = c, style = Stroke(width = widthPx, cap = StrokeCap.Round, join = StrokeJoin.Round))
                }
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
private fun LiveTransformReadoutPill(
    selectedLayer: com.example.domain.model.MemeLayer,
    gesturePanX: () -> Float,
    gesturePanY: () -> Float,
    gestureScale: () -> Float,
    gestureRotation: () -> Float,
    modifier: Modifier = Modifier
) {
    val liveX = ((selectedLayer.x + gesturePanX()) * 100).toInt()
    val liveY = ((selectedLayer.y + gesturePanY()) * 100).toInt()
    val liveScale = selectedLayer.scale * gestureScale()
    val liveRot = ((selectedLayer.rotationDeg + gestureRotation()).toInt() % 360)
    Surface(
        color = Color(0xD80A0D16),
        shape = RoundedCornerShape(50),
        border = BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.65f)),
        modifier = modifier
    ) {
        Text(
            text = "X $liveX% • Y $liveY% • ${String.format(java.util.Locale.US, "%.2f", liveScale)}× • ${liveRot}°",
            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
            color = ElectricCyan,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
        )
    }
}

private enum class ResizeHandleKind {
    TOP_LEFT, TOP_RIGHT, BOTTOM_LEFT, BOTTOM_RIGHT,
    EDGE_LEFT, EDGE_RIGHT, EDGE_TOP, EDGE_BOTTOM
}

@Composable
private fun LayerSelectionHandlesOverlay(
    selectedLayer: com.example.domain.model.MemeLayer,
    bounds: com.example.core.rendering.RenderedLayerBounds,
    canvasZoom: Float,
    gesturePanX: Float,
    gesturePanY: Float,
    gestureScale: Float,
    gestureRotation: Float,
    liveEdgeWidthFraction: Float?,
    liveEdgeHeightFraction: Float?,
    onHandleDragStart: () -> Unit,
    onCornerScaleChange: (Float, String) -> Unit,
    onCornerScaleEnd: (Float) -> Unit,
    onTextWidthChange: (Float) -> Unit,
    onOverlayWidthChange: (Float) -> Unit,
    onShapeSizeChange: (Float, Float) -> Unit,
    onEdgeDragEnd: () -> Unit,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    val invZoom = 1f / canvasZoom.coerceAtLeast(1f)
    val padPx = with(density) { 8.dp.toPx() } * invZoom
    val cornerR = with(density) { 7.5.dp.toPx() } * invZoom
    val strokeW = with(density) { 1.8.dp.toPx() } * invZoom
    val edgePillLen = with(density) { 20.dp.toPx() } * invZoom
    val edgePillThick = with(density) { 6.dp.toPx() } * invZoom
    val hitRadiusPx = with(density) { 26.dp.toPx() } * invZoom

    val curScale = selectedLayer.scale * gestureScale
    val rotDeg = selectedLayer.rotationDeg + gestureRotation
    val isLocked = selectedLayer.isLocked

    val isStraightText = selectedLayer is com.example.domain.model.TextLayer &&
        kotlin.math.abs(selectedLayer.curveDeg) < 4f
    val isOverlay = selectedLayer is com.example.domain.model.ImageOverlayLayer
    val isShape = selectedLayer is com.example.domain.model.ShapeLayer

    BoxWithConstraints(modifier = modifier) {
        val cw = constraints.maxWidth.toFloat().coerceAtLeast(1f)
        val ch = constraints.maxHeight.toFloat().coerceAtLeast(1f)

        val effectiveWFrac = when {
            isStraightText -> liveEdgeWidthFraction ?: bounds.boxWidthFraction
            isOverlay && liveEdgeWidthFraction != null -> {
                val baseW = selectedLayer.widthFraction.coerceAtLeast(0.05f)
                bounds.widthFraction * (liveEdgeWidthFraction / baseW)
            }
            isShape && liveEdgeWidthFraction != null -> liveEdgeWidthFraction
            else -> bounds.widthFraction
        }
        val effectiveHFrac = when {
            isOverlay && liveEdgeWidthFraction != null -> {
                val baseW = selectedLayer.widthFraction.coerceAtLeast(0.05f)
                bounds.heightFraction * (liveEdgeWidthFraction / baseW)
            }
            isShape && liveEdgeHeightFraction != null -> liveEdgeHeightFraction
            else -> bounds.heightFraction
        }

        val cx = (selectedLayer.x + gesturePanX) * cw
        val cy = (selectedLayer.y + gesturePanY) * ch
        val halfW = (effectiveWFrac * cw * curScale) * 0.5f + padPx
        val halfH = (effectiveHFrac * ch * curScale) * 0.5f + padPx
        val rad = Math.toRadians(rotDeg.toDouble())
        val cosR = kotlin.math.cos(rad).toFloat()
        val sinR = kotlin.math.sin(rad).toFloat()

        val currentLayerRef = androidx.compose.runtime.rememberUpdatedState(selectedLayer)
        val currentBoundsRef = androidx.compose.runtime.rememberUpdatedState(bounds)
        val currentHalfW = androidx.compose.runtime.rememberUpdatedState(halfW)
        val currentHalfH = androidx.compose.runtime.rememberUpdatedState(halfH)
        val currentCx = androidx.compose.runtime.rememberUpdatedState(cx)
        val currentCy = androidx.compose.runtime.rememberUpdatedState(cy)
        val currentCosR = androidx.compose.runtime.rememberUpdatedState(cosR)
        val currentSinR = androidx.compose.runtime.rememberUpdatedState(sinR)

        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(
                    if (!isLocked) {
                        Modifier.pointerInput(selectedLayer.id, cw, ch, invZoom) {
                            awaitEachGesture {
                                val down = awaitFirstDown(requireUnconsumed = false)
                                val lx0 = (down.position.x - currentCx.value) * currentCosR.value + (down.position.y - currentCy.value) * currentSinR.value
                                val ly0 = -(down.position.x - currentCx.value) * currentSinR.value + (down.position.y - currentCy.value) * currentCosR.value
                                val hw = currentHalfW.value
                                val hh = currentHalfH.value

                                fun dist(ax: Float, ay: Float): Float =
                                    kotlin.math.hypot((lx0 - ax).toDouble(), (ly0 - ay).toDouble()).toFloat()

                                val hit = when {
                                    dist(-hw, -hh) <= hitRadiusPx -> ResizeHandleKind.TOP_LEFT
                                    dist(hw, -hh) <= hitRadiusPx -> ResizeHandleKind.TOP_RIGHT
                                    dist(-hw, hh) <= hitRadiusPx -> ResizeHandleKind.BOTTOM_LEFT
                                    dist(hw, hh) <= hitRadiusPx -> ResizeHandleKind.BOTTOM_RIGHT
                                    dist(-hw, 0f) <= hitRadiusPx -> ResizeHandleKind.EDGE_LEFT
                                    dist(hw, 0f) <= hitRadiusPx -> ResizeHandleKind.EDGE_RIGHT
                                    dist(0f, -hh) <= hitRadiusPx -> ResizeHandleKind.EDGE_TOP
                                    dist(0f, hh) <= hitRadiusPx -> ResizeHandleKind.EDGE_BOTTOM
                                    else -> null
                                } ?: return@awaitEachGesture

                                down.consume()
                                onHandleDragStart()

                                val startLayer = currentLayerRef.value
                                val startScale = startLayer.scale.coerceAtLeast(0.15f)
                                val startCenterDist = kotlin.math.hypot(lx0.toDouble(), ly0.toDouble()).toFloat().coerceAtLeast(18f)
                                val startLocalAbsX = kotlin.math.abs(lx0).coerceAtLeast(18f)
                                val startLocalAbsY = kotlin.math.abs(ly0).coerceAtLeast(18f)
                                val startTextMaxW = (startLayer as? com.example.domain.model.TextLayer)?.maxWidthFraction ?: currentBoundsRef.value.boxWidthFraction
                                val startOverlayW = (startLayer as? com.example.domain.model.ImageOverlayLayer)?.widthFraction ?: 0.38f
                                val startShapeW = (startLayer as? com.example.domain.model.ShapeLayer)?.widthFraction ?: 0.36f
                                val startShapeH = (startLayer as? com.example.domain.model.ShapeLayer)?.heightFraction ?: 0.18f
                                val cR = currentCosR.value
                                val sR = currentSinR.value
                                val ox = currentCx.value
                                val oy = currentCy.value

                                var lastScaleFactor = 1f
                                var isCornerOrUniformScale = false
                                var lastEmitMs = 0L
                                var pendingTextW: Float? = null
                                var pendingOverlayW: Float? = null
                                var pendingShapeW: Float? = null
                                var pendingShapeH: Float? = null

                                try {
                                    while (true) {
                                        val ev = awaitPointerEvent()
                                        val chPt = ev.changes.firstOrNull { it.id == down.id } ?: ev.changes.firstOrNull()
                                        if (chPt == null || !chPt.pressed) break
                                        chPt.consume()
                                        val curLx = (chPt.position.x - ox) * cR + (chPt.position.y - oy) * sR
                                        val curLy = -(chPt.position.x - ox) * sR + (chPt.position.y - oy) * cR

                                        when (hit) {
                                            ResizeHandleKind.TOP_LEFT,
                                            ResizeHandleKind.TOP_RIGHT,
                                            ResizeHandleKind.BOTTOM_LEFT,
                                            ResizeHandleKind.BOTTOM_RIGHT -> {
                                                isCornerOrUniformScale = true
                                                val newDist = kotlin.math.hypot(curLx.toDouble(), curLy.toDouble()).toFloat()
                                                lastScaleFactor = (newDist / startCenterDist).coerceIn(0.25f, 4.5f)
                                                val previewScale = startScale * lastScaleFactor
                                                val label = if (startLayer is com.example.domain.model.TextLayer) {
                                                    "Text ${(startLayer.fontSizePx * previewScale).roundToInt()}px • ${String.format(java.util.Locale.US, "%.2f", previewScale)}×"
                                                } else {
                                                    "Scale ${String.format(java.util.Locale.US, "%.2f", previewScale)}×"
                                                }
                                                onCornerScaleChange(lastScaleFactor, label)
                                            }
                                            ResizeHandleKind.EDGE_LEFT, ResizeHandleKind.EDGE_RIGHT -> {
                                                when (startLayer) {
                                                    is com.example.domain.model.TextLayer -> {
                                                        if (kotlin.math.abs(startLayer.curveDeg) < 4f) {
                                                            val dx = kotlin.math.abs(curLx) - startLocalAbsX
                                                            val nextW = (startTextMaxW + (dx * 2f) / (cw * startScale)).coerceIn(0.18f, 0.98f)
                                                            pendingTextW = nextW
                                                            val nowMs = android.os.SystemClock.uptimeMillis()
                                                            if (nowMs - lastEmitMs >= 28L) {
                                                                lastEmitMs = nowMs
                                                                pendingTextW = null
                                                                onTextWidthChange(nextW)
                                                            }
                                                        } else {
                                                            isCornerOrUniformScale = true
                                                            lastScaleFactor = (kotlin.math.abs(curLx) / startLocalAbsX).coerceIn(0.25f, 4.5f)
                                                            onCornerScaleChange(lastScaleFactor, "Scale ${String.format(java.util.Locale.US, "%.2f", startScale * lastScaleFactor)}×")
                                                        }
                                                    }
                                                    is com.example.domain.model.ImageOverlayLayer -> {
                                                        val dx = kotlin.math.abs(curLx) - startLocalAbsX
                                                        val nextW = (startOverlayW + (dx * 2f) / (cw * startScale)).coerceIn(0.10f, 1.45f)
                                                        pendingOverlayW = nextW
                                                        val nowMs = android.os.SystemClock.uptimeMillis()
                                                        if (nowMs - lastEmitMs >= 24L) {
                                                            lastEmitMs = nowMs
                                                            pendingOverlayW = null
                                                            onOverlayWidthChange(nextW)
                                                        }
                                                    }
                                                    is com.example.domain.model.ShapeLayer -> {
                                                        val dx = kotlin.math.abs(curLx) - startLocalAbsX
                                                        val nextW = (startShapeW + (dx * 2f) / (cw * startScale)).coerceIn(0.10f, 0.98f)
                                                        pendingShapeW = nextW
                                                        pendingShapeH = startShapeH
                                                        val nowMs = android.os.SystemClock.uptimeMillis()
                                                        if (nowMs - lastEmitMs >= 24L) {
                                                            lastEmitMs = nowMs
                                                            pendingShapeW = null
                                                            pendingShapeH = null
                                                            onShapeSizeChange(nextW, startShapeH)
                                                        }
                                                    }
                                                    else -> {
                                                        isCornerOrUniformScale = true
                                                        lastScaleFactor = (kotlin.math.abs(curLx) / startLocalAbsX).coerceIn(0.25f, 4.5f)
                                                        onCornerScaleChange(lastScaleFactor, "Scale ${String.format(java.util.Locale.US, "%.2f", startScale * lastScaleFactor)}×")
                                                    }
                                                }
                                            }
                                            ResizeHandleKind.EDGE_TOP, ResizeHandleKind.EDGE_BOTTOM -> {
                                                if (startLayer is com.example.domain.model.ShapeLayer) {
                                                    val dy = kotlin.math.abs(curLy) - startLocalAbsY
                                                    val nextH = (startShapeH + (dy * 2f) / (ch * startScale)).coerceIn(0.06f, 0.92f)
                                                    pendingShapeW = startShapeW
                                                    pendingShapeH = nextH
                                                    val nowMs = android.os.SystemClock.uptimeMillis()
                                                    if (nowMs - lastEmitMs >= 24L) {
                                                        lastEmitMs = nowMs
                                                        pendingShapeW = null
                                                        pendingShapeH = null
                                                        onShapeSizeChange(startShapeW, nextH)
                                                    }
                                                } else {
                                                    isCornerOrUniformScale = true
                                                    lastScaleFactor = (kotlin.math.abs(curLy) / startLocalAbsY).coerceIn(0.25f, 4.5f)
                                                    val previewScale = startScale * lastScaleFactor
                                                    val label = if (startLayer is com.example.domain.model.TextLayer) {
                                                        "Text ${(startLayer.fontSizePx * previewScale).roundToInt()}px • ${String.format(java.util.Locale.US, "%.2f", previewScale)}×"
                                                    } else {
                                                        "Scale ${String.format(java.util.Locale.US, "%.2f", previewScale)}×"
                                                    }
                                                    onCornerScaleChange(lastScaleFactor, label)
                                                }
                                            }
                                        }
                                    }
                                } finally {
                                    if (isCornerOrUniformScale) {
                                        onCornerScaleEnd(lastScaleFactor)
                                    } else {
                                        pendingTextW?.let { onTextWidthChange(it) }
                                        pendingOverlayW?.let { onOverlayWidthChange(it) }
                                        val pw = pendingShapeW
                                        val ph = pendingShapeH
                                        if (pw != null && ph != null) {
                                            onShapeSizeChange(pw, ph)
                                        }
                                        onEdgeDragEnd()
                                    }
                                }
                            }
                        }
                    } else Modifier
                )
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawContext.canvas.save()
                drawContext.canvas.translate(cx, cy)
                drawContext.canvas.rotate(rotDeg)

                val boxColor = if (isLocked) Color(0xFFFFD43B).copy(alpha = 0.7f) else ElectricCyan
                val tl = Offset(-halfW, -halfH)
                val rectSz = Size(halfW * 2f, halfH * 2f)
                val cr = androidx.compose.ui.geometry.CornerRadius(6f * invZoom, 6f * invZoom)

                // Dark outer halo ensures selection box pops cleanly over white OR black memes
                drawRoundRect(
                    color = Color.Black.copy(alpha = 0.52f),
                    topLeft = tl,
                    size = rectSz,
                    cornerRadius = cr,
                    style = Stroke(width = strokeW * 2.1f)
                )
                drawRoundRect(
                    color = boxColor,
                    topLeft = tl,
                    size = rectSz,
                    cornerRadius = cr,
                    style = Stroke(
                        width = strokeW,
                        pathEffect = if (isLocked) androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(12f * invZoom, 8f * invZoom)) else null
                    )
                )

                if (!isLocked) {
                    // 4 crisp corner scale dots
                    listOf(
                        Offset(-halfW, -halfH),
                        Offset(halfW, -halfH),
                        Offset(-halfW, halfH),
                        Offset(halfW, halfH)
                    ).forEach { pt ->
                        drawCircle(Color.Black.copy(alpha = 0.5f), radius = cornerR + 2f * invZoom, center = pt)
                        drawCircle(Color.White, radius = cornerR, center = pt)
                        drawCircle(ElectricCyan, radius = cornerR, center = pt, style = Stroke(width = strokeW * 1.15f))
                    }

                    // Left & Right side edge pill handles (extend width for text/images/shapes)
                    listOf(-halfW, halfW).forEach { ex ->
                        val pillTL = Offset(ex - edgePillThick / 2f, -edgePillLen / 2f)
                        val pillSz = Size(edgePillThick, edgePillLen)
                        val pr = androidx.compose.ui.geometry.CornerRadius(edgePillThick / 2f, edgePillThick / 2f)
                        drawRoundRect(Color.Black.copy(alpha = 0.48f), topLeft = Offset(pillTL.x - 1.5f * invZoom, pillTL.y - 1.5f * invZoom), size = Size(pillSz.width + 3f * invZoom, pillSz.height + 3f * invZoom), cornerRadius = pr)
                        drawRoundRect(Color.White, topLeft = pillTL, size = pillSz, cornerRadius = pr)
                        drawRoundRect(ElectricCyan, topLeft = pillTL, size = pillSz, cornerRadius = pr, style = Stroke(width = strokeW * 0.9f))
                    }

                    // Top & Bottom edge pill handles (extend height for shapes, scale size for text/images)
                    listOf(-halfH, halfH).forEach { ey ->
                        val pillTL = Offset(-edgePillLen / 2f, ey - edgePillThick / 2f)
                        val pillSz = Size(edgePillLen, edgePillThick)
                        val pr = androidx.compose.ui.geometry.CornerRadius(edgePillThick / 2f, edgePillThick / 2f)
                        drawRoundRect(Color.Black.copy(alpha = 0.48f), topLeft = Offset(pillTL.x - 1.5f * invZoom, pillTL.y - 1.5f * invZoom), size = Size(pillSz.width + 3f * invZoom, pillSz.height + 3f * invZoom), cornerRadius = pr)
                        drawRoundRect(Color.White, topLeft = pillTL, size = pillSz, cornerRadius = pr)
                        drawRoundRect(ElectricCyan, topLeft = pillTL, size = pillSz, cornerRadius = pr, style = Stroke(width = strokeW * 0.9f))
                    }
                }
                drawContext.canvas.restore()
            }
        }
    }
}

@Composable
private fun LayerRotateHandleKnob(
    selectedLayer: com.example.domain.model.MemeLayer,
    containerW: Float,
    containerH: Float,
    canvasZoom: Float,
    canvasPanX: Float,
    canvasPanY: Float,
    gesturePanX: () -> Float,
    gesturePanY: () -> Float,
    gestureRotation: () -> Float,
    getStartRotation: () -> Float,
    onGestureRotationChange: (Float) -> Unit,
    onCommitRotation: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val hapticView = LocalView.current
    val density = LocalDensity.current
    val knobWpx = with(density) { 108.dp.toPx() }
    val knobHpx = with(density) { 48.dp.toPx() }
    val liftAbovePx = with(density) { 64.dp.toPx() }

    val liveRawAngle = selectedLayer.rotationDeg + gestureRotation()
    val liveNorm = (((liveRawAngle + 180f) % 360f) + 360f) % 360f - 180f
    val liveNearest45 = (kotlin.math.round(liveNorm / 45f) * 45f).toInt()
    val isAngleSnapped = kotlin.math.abs(liveNorm - liveNearest45) <= 3.5f
    val displayedAngle = if (isAngleSnapped) liveNearest45 else liveRawAngle.roundToInt()

    Surface(
        shape = RoundedCornerShape(50),
        color = if (isAngleSnapped) Color(0xEE0E1E2E) else Color(0xDD121726),
        border = BorderStroke(
            width = if (isAngleSnapped) 1.5.dp else 1.dp,
            color = if (isAngleSnapped) ElectricCyan else ElectricViolet.copy(alpha = 0.85f)
        ),
        modifier = modifier
            .offset {
                val curLayerX = (selectedLayer.x + gesturePanX()).coerceIn(0.05f, 0.95f)
                val curLayerY = (selectedLayer.y + gesturePanY()).coerceIn(0.05f, 0.95f)
                val rawAnchorX = containerW * 0.5f + ((curLayerX - 0.5f) * containerW * canvasZoom) + canvasPanX
                val rawAnchorY = containerH * 0.5f + ((curLayerY - 0.5f) * containerH * canvasZoom) + canvasPanY
                val targetOffX = (rawAnchorX - knobWpx * 0.5f).coerceIn(4f, (containerW - knobWpx - 4f).coerceAtLeast(4f))
                val aboveY = rawAnchorY - liftAbovePx - knobHpx * 0.5f
                val targetOffY = if (aboveY >= 4f) {
                    aboveY
                } else {
                    (rawAnchorY + liftAbovePx * 0.7f).coerceIn(4f, (containerH - knobHpx - 4f).coerceAtLeast(4f))
                }
                IntOffset(targetOffX.roundToInt(), targetOffY.roundToInt())
            }
            .minimumInteractiveComponentSize()
            .testTag("layer_rotate_drag_knob")
            .pointerInput(selectedLayer.id) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    down.consume()
                    StudioHaptics.tick(hapticView)
                    var startX = down.position.x
                    val startRotation = getStartRotation()
                    var rawDeltaDeg = 0f
                    var appliedDeltaDeg = 0f
                    var lastSnappedBucket: Int? = null
                    while (true) {
                        val event = awaitPointerEvent()
                        val ch = event.changes.firstOrNull { it.id == down.id } ?: event.changes.firstOrNull()
                        if (ch == null || !ch.pressed) break
                        ch.consume()
                        val dx = ch.position.x - startX
                        startX = ch.position.x
                        rawDeltaDeg += dx * 0.65f
                        val rawAngle = startRotation + rawDeltaDeg
                        val norm = (((rawAngle + 180f) % 360f) + 360f) % 360f - 180f
                        val nearest45 = (kotlin.math.round(norm / 45f) * 45f).toInt()
                        if (kotlin.math.abs(norm - nearest45) <= 3.5f) {
                            val snapOffset = nearest45 - norm
                            appliedDeltaDeg = rawDeltaDeg + snapOffset
                            if (lastSnappedBucket != nearest45) {
                                StudioHaptics.snap(hapticView)
                                lastSnappedBucket = nearest45
                            }
                        } else {
                            appliedDeltaDeg = rawDeltaDeg
                            lastSnappedBucket = null
                        }
                        onGestureRotationChange(appliedDeltaDeg)
                    }
                    if (kotlin.math.abs(appliedDeltaDeg) >= 0.5f) {
                        onCommitRotation(appliedDeltaDeg)
                    }
                    onGestureRotationChange(0f)
                }
            }
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.Redo,
                contentDescription = "Drag horizontally to rotate layer",
                tint = if (isAngleSnapped) ElectricCyan else ElectricViolet,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = if (isAngleSnapped) "${displayedAngle}° •" else "Rotate ${displayedAngle}°",
                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                color = if (isAngleSnapped) ElectricCyan else Color.White,
                maxLines = 1,
                softWrap = false
            )
        }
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
    val hapticView = LocalView.current
    val pillColor by animateColorAsState(
        targetValue = if (active) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
        animationSpec = tween(160),
        label = "img_tab_pill"
    )
    val contentColor by animateColorAsState(
        targetValue = if (active) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant,
        animationSpec = tween(160),
        label = "img_tab_content"
    )
    Surface(
        onClick = {
            if (!active) StudioHaptics.tick(hapticView)
            onClick()
        },
        shape = RoundedCornerShape(12.dp),
        color = pillColor,
        modifier = Modifier.testTag("img_tool_$id")
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(icon, contentDescription = label, tint = contentColor, modifier = Modifier.size(20.dp))
            Spacer(Modifier.height(2.dp))
            Text(label, style = MaterialTheme.typography.labelSmall, color = contentColor)
        }
    }
}
