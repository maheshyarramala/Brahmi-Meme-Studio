package com.example.feature.collage

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import android.graphics.BitmapFactory
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Redo
import androidx.compose.material.icons.automirrored.rounded.RotateLeft
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Crop
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Flip
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.example.core.common.CanvasPresets
import com.example.core.cutout.CutoutEngine
import com.example.core.cutout.CutoutItem
import com.example.core.rendering.CollageRenderEngine
import com.example.core.rendering.NormalizedCropRect
import com.example.data.local.DialoguePresetCatalog
import com.example.domain.model.AppFont
import com.example.domain.model.BackgroundStyle
import com.example.domain.model.CollageFrameStyle
import com.example.domain.model.CollageLayoutCatalog
import com.example.domain.model.CropMaskShape
import com.example.domain.model.ImageExportFormat
import com.example.domain.model.ImageFilterPreset
import com.example.feature.export.ImageExportSheet
import com.example.feature.imageeditor.InteractiveCropStage
import com.example.ui.components.EditorPanelResizeHandle
import com.example.ui.components.ResettableSliderRow
import com.example.ui.components.StudioHaptics
import com.example.ui.components.StudioStatusPill
import com.example.ui.components.VerticalBottomScrollFade
import com.example.ui.components.horizontalScrollFade
import com.example.ui.components.rememberPersistedPanelState
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.ElectricViolet
import com.example.ui.theme.StudioCoral
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private val collagePalette = listOf(
    0xFF0E1320L, 0xFFFFFFFFL, 0xFF000000L, 0xFF1F2937L,
    0xFF7B61FFL, 0xFF00D2FFL, 0xFFFF5E7EL, 0xFFFFD43BL,
    0xFF00D6A0L, 0xFF281F4AL
)

@Composable
fun CollageScreen(
    state: CollageUiState,
    viewModel: CollageViewModel,
    fonts: List<AppFont> = emptyList(),
    renderEngine: CollageRenderEngine,
    defaultFormat: ImageExportFormat,
    defaultQuality: Int,
    defaultSaveToGallery: Boolean,
    onBack: () -> Unit,
    onShareFile: (String, String) -> Unit,
    onOpenInImageEditor: (String, Int, Int) -> Unit = { _, _, _ -> },
    cutoutsDir: File? = null,
    modifier: Modifier = Modifier
) {
    BackHandler { onBack() }

    val hapticView = LocalView.current
    var showExportSheet by remember { mutableStateOf(false) }
    var showCellCropDialog by remember { mutableStateOf(false) }
    var swapTargetIndex by remember { mutableStateOf<Int?>(null) }
    var scrapbookHintDismissed by remember { mutableStateOf(false) }
    var gridHintDismissed by remember { mutableStateOf(false) }
    var savedCutouts by remember { mutableStateOf<List<CutoutItem>>(emptyList()) }

    LaunchedEffect(cutoutsDir, state.activeTool) {
        if (cutoutsDir != null && state.activeTool == "PHOTOS") {
            savedCutouts = withContext(Dispatchers.IO) {
                CutoutEngine.listCutouts(cutoutsDir)
            }
        }
    }

    val multiPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickMultipleVisualMedia(maxItems = 9)
    ) { uris ->
        if (uris.isNotEmpty()) viewModel.importMultiplePhotos(uris)
    }

    val cellPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        val idx = state.selectedCellIndex ?: 0
        if (uri != null) viewModel.replaceCellPhoto(idx, uri)
    }

    val bgPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) viewModel.setBackgroundImage(uri)
    }

    val doc = state.document
    val layout = remember(doc.layoutId) { CollageLayoutCatalog.byId(doc.layoutId) }
    val previewAspect = (doc.canvasWidthPx.toFloat() / doc.canvasHeightPx.coerceAtLeast(1)).coerceIn(0.45f, 2.2f)

    var previewBitmap by remember { mutableStateOf<ImageBitmap?>(null) }
    val showSelCell = if (state.activeTool == "TEXT") null else state.selectedCellIndex
    LaunchedEffect(doc, showSelCell, state.swapSourceIndex, state.selectedCaptionId, fonts, previewAspect) {
        val tw = if (previewAspect >= 1f) 760 else (760 * previewAspect).toInt().coerceAtLeast(320)
        val th = (tw / previewAspect).toInt().coerceAtLeast(320)
        val rendered = withContext(Dispatchers.Default) {
            renderEngine.renderCollageToBitmap(
                document = doc,
                targetWidthPx = tw,
                targetHeightPx = th,
                selectedCellIndex = showSelCell,
                swapSourceIndex = state.swapSourceIndex,
                selectedCaptionId = state.selectedCaptionId,
                customFonts = fonts
            )
        }
        previewBitmap = rendered.asImageBitmap()
    }

    val panelState = rememberPersistedPanelState("collage")

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        val totalEditorHeightDp = maxHeight
        val defaultPanelHeightDp = (totalEditorHeightDp * 0.22f).coerceIn(155.dp, 195.dp)
        val expandedPanelHeightDp = (totalEditorHeightDp * 0.46f).coerceIn(290.dp, 400.dp)
        val minPanelHeightDp = 110.dp
        val maxPanelHeightDp = (totalEditorHeightDp * 0.54f).coerceAtLeast(expandedPanelHeightDp)
        val basePanelHeightDp = if (panelState.isExpanded) expandedPanelHeightDp else defaultPanelHeightDp
        val targetPanelHeightDp = (basePanelHeightDp + panelState.heightOffsetDp.dp)
            .coerceIn(minPanelHeightDp, maxPanelHeightDp)
        var isDraggingPanel by remember { mutableStateOf(false) }
        val animatedPanelHeightDp by animateDpAsState(
            targetValue = targetPanelHeightDp,
            animationSpec = tween(durationMillis = if (isDraggingPanel) 0 else 200),
            label = "collage_panel_height"
        )
        val resolvedPanelHeightDp = if (isDraggingPanel) targetPanelHeightDp else animatedPanelHeightDp

        Column(modifier = Modifier.fillMaxSize()) {
        // Sleek single-tier top toolbar (+48dp more collage canvas space!)
        var showTopOverflowMenu by remember { mutableStateOf(false) }
        Surface(color = MaterialTheme.colorScheme.surface, tonalElevation = 2.dp) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 52.dp)
                    .padding(horizontal = 2.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("collage_back")) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                }
                Column(
                    modifier = Modifier.weight(1f).padding(horizontal = 4.dp)
                ) {
                    Text(
                        doc.title,
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (state.isSaved) "Saved ✓" else "Saving...",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (state.isSaved) com.example.ui.theme.StudioEmerald else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.testTag("collage_saved_badge")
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
                        modifier = Modifier.testTag("collage_more_btn")
                    ) {
                        Icon(Icons.Rounded.MoreVert, contentDescription = "More actions")
                    }
                    androidx.compose.material3.DropdownMenu(
                        expanded = showTopOverflowMenu,
                        onDismissRequest = { showTopOverflowMenu = false }
                    ) {
                        androidx.compose.material3.DropdownMenuItem(
                            text = { Text("Save collage") },
                            leadingIcon = { Icon(Icons.Rounded.Save, contentDescription = null, tint = ElectricCyan, modifier = Modifier.size(18.dp)) },
                            onClick = {
                                showTopOverflowMenu = false
                                viewModel.saveProjectNow(fonts)
                            },
                            modifier = Modifier.testTag("collage_save_btn")
                        )
                        androidx.compose.material3.DropdownMenuItem(
                            text = { Text("Open in Image Editor") },
                            leadingIcon = { Icon(Icons.Rounded.AutoFixHigh, contentDescription = null, tint = StudioCoral, modifier = Modifier.size(18.dp)) },
                            onClick = {
                                showTopOverflowMenu = false
                                viewModel.renderCollageForImageEditor(fonts, onOpenInImageEditor)
                            },
                            modifier = Modifier.testTag("collage_open_editor_btn")
                        )
                    }
                }
                IconButton(
                    onClick = { viewModel.resetExportState(); showExportSheet = true },
                    modifier = Modifier.padding(end = 2.dp).testTag("collage_export_btn")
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
                            contentDescription = "Export collage",
                            tint = Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }

        // Interactive Collage Canvas (tap cell to select/swap, drag/pinch to pan & zoom photo inside cell)
        BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .background(Color(0xFF06080E))
                .padding(6.dp),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .aspectRatio(previewAspect, matchHeightConstraintsFirst = maxWidth / maxHeight > previewAspect)
                    .clip(RoundedCornerShape(8.dp))
                    .pointerInput(layout.id, doc.isFreestyle, doc.cells.size, state.swapSourceIndex, state.selectedCellIndex, state.activeTool, doc.captions.size) {
                        detectTapGestures { offset ->
                            val nx = offset.x / size.width.coerceAtLeast(1)
                            val ny = offset.y / size.height.coerceAtLeast(1)
                            val capHit = viewModel.hitTestCaption(nx, ny)
                            if (capHit != null) {
                                viewModel.selectCaption(capHit)
                                viewModel.selectTool("TEXT")
                                return@detectTapGestures
                            }
                            if (state.activeTool != "TEXT") {
                                val hit = if (doc.isFreestyle) {
                                    viewModel.hitTestFreestyleCell(nx, ny) ?: -1
                                } else {
                                    layout.slots.indexOfFirst { s ->
                                        nx in s.left..s.right && ny in s.top..s.bottom
                                    }
                                }
                                if (hit >= 0) viewModel.selectCell(hit)
                            } else {
                                viewModel.selectCaption(null)
                            }
                        }
                    }
                    .pointerInput(layout.id, doc.isFreestyle, state.activeTool) {
                        var dragStartCell: Int? = null
                        var lastPosX = 0f
                        var lastPosY = 0f
                        var lastHoverTarget: Int? = null
                        if (state.activeTool != "TEXT" && !doc.isFreestyle) {
                            detectDragGesturesAfterLongPress(
                                onDragStart = { startOffset ->
                                    val nx = startOffset.x / size.width.coerceAtLeast(1)
                                    val ny = startOffset.y / size.height.coerceAtLeast(1)
                                    lastPosX = nx
                                    lastPosY = ny
                                    val hit = layout.slots.indexOfFirst { s ->
                                        nx in s.left..s.right && ny in s.top..s.bottom
                                    }
                                    if (hit >= 0) {
                                        StudioHaptics.snap(hapticView)
                                        dragStartCell = hit
                                        lastHoverTarget = hit
                                        swapTargetIndex = hit
                                        viewModel.selectCell(hit)
                                        viewModel.setSwapSource(hit)
                                    }
                                },
                                onDrag = { change, _ ->
                                    change.consume()
                                    lastPosX = change.position.x / size.width.coerceAtLeast(1)
                                    lastPosY = change.position.y / size.height.coerceAtLeast(1)
                                    val hover = layout.slots.indexOfFirst { s ->
                                        lastPosX in s.left..s.right && lastPosY in s.top..s.bottom
                                    }.takeIf { it >= 0 }
                                    if (hover != lastHoverTarget) {
                                        if (hover != null && hover != dragStartCell) {
                                            StudioHaptics.tick(hapticView)
                                        }
                                        lastHoverTarget = hover
                                        swapTargetIndex = hover
                                    }
                                },
                                onDragEnd = {
                                    val from = dragStartCell
                                    if (from != null) {
                                        val target = layout.slots.indexOfFirst { s ->
                                            lastPosX in s.left..s.right && lastPosY in s.top..s.bottom
                                        }
                                        if (target >= 0 && target != from) {
                                            StudioHaptics.confirm(hapticView)
                                            viewModel.swapCells(from, target)
                                        } else {
                                            viewModel.setSwapSource(null)
                                        }
                                    }
                                    dragStartCell = null
                                    lastHoverTarget = null
                                    swapTargetIndex = null
                                },
                                onDragCancel = {
                                    viewModel.setSwapSource(null)
                                    dragStartCell = null
                                    lastHoverTarget = null
                                    swapTargetIndex = null
                                }
                            )
                        }
                    }
                    .pointerInput(state.selectedCellIndex, state.selectedCaptionId, state.activeTool, doc.isFreestyle) {
                        var lastUndoAtMs = 0L
                        detectTransformGestures { _, pan, zoom, rotation ->
                            val now = System.currentTimeMillis()
                            if (now - lastUndoAtMs > 600L) {
                                viewModel.beginGestureUndo()
                                lastUndoAtMs = now
                            }
                            if (state.activeTool == "TEXT" && state.selectedCaptionId != null) {
                                viewModel.moveSelectedCaptionBy(
                                    dxFraction = pan.x / size.width.toFloat().coerceAtLeast(1f),
                                    dyFraction = pan.y / size.height.toFloat().coerceAtLeast(1f)
                                )
                            } else if (doc.isFreestyle && state.selectedCellIndex != null) {
                                viewModel.transformSelectedFreestyleCard(
                                    dx = pan.x / size.width.toFloat().coerceAtLeast(1f),
                                    dy = pan.y / size.height.toFloat().coerceAtLeast(1f),
                                    scaleFactor = zoom,
                                    rotationDeltaDeg = rotation
                                )
                            } else if (state.selectedCellIndex != null) {
                                viewModel.panAndZoomSelectedCell(
                                    dx = pan.x / (size.width * 0.45f).coerceAtLeast(1f),
                                    dy = pan.y / (size.height * 0.45f).coerceAtLeast(1f),
                                    zoomFactor = if (zoom != 1f) zoom else null
                                )
                            }
                        }
                    }
            ) {
                val bmp = previewBitmap
                if (bmp != null) {
                    Image(
                        bitmap = bmp,
                        contentDescription = "Collage canvas preview",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Box(modifier = Modifier.fillMaxSize().background(Color(0xFF141926)))
                }

                // Pulsing swap-target highlight & "Release to swap" badge during long-press drag
                val activeSwapSrc = state.swapSourceIndex
                val activeSwapTarget = swapTargetIndex
                if (!doc.isFreestyle && activeSwapSrc != null && activeSwapTarget != null && activeSwapTarget != activeSwapSrc) {
                    val targetSlot = layout.slots.getOrNull(activeSwapTarget)
                    if (targetSlot != null) {
                        val pulseTransition = rememberInfiniteTransition(label = "swapTargetPulse")
                        val pulseAlpha by pulseTransition.animateFloat(
                            initialValue = 0.48f,
                            targetValue = 1f,
                            animationSpec = infiniteRepeatable(
                                animation = tween(durationMillis = 480),
                                repeatMode = RepeatMode.Reverse
                            ),
                            label = "swapPulseAlpha"
                        )
                        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                            val scaleFactor = maxWidth.value / doc.canvasWidthPx.coerceAtLeast(1).toFloat()
                            val borderDp = (doc.borderWidthPx * scaleFactor).dp
                            val halfGapDp = ((doc.spacingPx * scaleFactor) / 2f).dp
                            val innerW = (maxWidth - borderDp * 2f).coerceAtLeast(10.dp)
                            val innerH = (maxHeight - borderDp * 2f).coerceAtLeast(10.dp)
                            val slotLeft = borderDp + innerW * targetSlot.left + if (targetSlot.left > 0.001f) halfGapDp else 0.dp
                            val slotTop = borderDp + innerH * targetSlot.top + if (targetSlot.top > 0.001f) halfGapDp else 0.dp
                            val slotRight = borderDp + innerW * targetSlot.right - if (targetSlot.right < 0.999f) halfGapDp else 0.dp
                            val slotBottom = borderDp + innerH * targetSlot.bottom - if (targetSlot.bottom < 0.999f) halfGapDp else 0.dp
                            val slotW = (slotRight - slotLeft).coerceAtLeast(24.dp)
                            val slotH = (slotBottom - slotTop).coerceAtLeast(24.dp)
                            val radDp = (doc.cornerRadiusPx * scaleFactor).dp
                            Box(
                                modifier = Modifier
                                    .offset(x = slotLeft, y = slotTop)
                                    .size(width = slotW, height = slotH)
                                    .clip(RoundedCornerShape(radDp))
                                    .background(ElectricCyan.copy(alpha = 0.14f * pulseAlpha))
                                    .border(
                                        width = 3.5.dp,
                                        color = ElectricCyan.copy(alpha = pulseAlpha),
                                        shape = RoundedCornerShape(radDp)
                                    )
                                    .testTag("collage_swap_target_highlight"),
                                contentAlignment = Alignment.Center
                            ) {
                                Surface(
                                    color = Color(0xE60B1020),
                                    shape = RoundedCornerShape(50),
                                    border = BorderStroke(1.dp, ElectricCyan.copy(alpha = pulseAlpha))
                                ) {
                                    Text(
                                        text = "Release to swap",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = ElectricCyan,
                                        maxLines = 1,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (doc.isFreestyle && !scrapbookHintDismissed) {
                Surface(
                    color = Color(0xD9101522),
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(1.dp, ElectricViolet.copy(alpha = 0.65f)),
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(6.dp)
                        .clickable { scrapbookHintDismissed = true }
                        .testTag("collage_scrapbook_hint")
                ) {
                    Row(
                        modifier = Modifier.padding(start = 12.dp, end = 8.dp, top = 5.dp, bottom = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            "Drag, pinch & rotate cards • Tap to dismiss",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White
                        )
                        Icon(
                            Icons.Rounded.Close,
                            contentDescription = "Dismiss hint",
                            tint = Color.White.copy(alpha = 0.8f),
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            } else if (!doc.isFreestyle && state.selectedCellIndex != null && !gridHintDismissed) {
                Surface(
                    color = Color(0xD9101522),
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.65f)),
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(6.dp)
                        .clickable { gridHintDismissed = true }
                        .testTag("collage_grid_hint")
                ) {
                    Row(
                        modifier = Modifier.padding(start = 12.dp, end = 8.dp, top = 5.dp, bottom = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            "Drag/pinch to pan photo • Long-press to swap",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White
                        )
                        Icon(
                            Icons.Rounded.Close,
                            contentDescription = "Dismiss hint",
                            tint = Color.White.copy(alpha = 0.8f),
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }

            val hintVisible = (doc.isFreestyle && !scrapbookHintDismissed) ||
                (!doc.isFreestyle && state.selectedCellIndex != null && !gridHintDismissed)
            StudioStatusPill(
                message = state.statusMessage,
                onDismiss = { viewModel.clearStatus() },
                compact = true,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = if (hintVisible) 40.dp else 6.dp)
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
            testTagPrefix = "collage_panel_resize"
        )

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
                label = "collage_tool_panel_crossfade"
            ) { tool ->
            when (tool) {
                "LAYOUT" -> LazyColumn(contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    item {
                        Text("Collage Mode", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                            FilterChip(
                                selected = !doc.isFreestyle,
                                onClick = { viewModel.setFreestyleMode(false) },
                                label = { Text("Grid") },
                                modifier = Modifier.testTag("collage_mode_grid")
                            )
                            FilterChip(
                                selected = doc.isFreestyle,
                                onClick = { viewModel.setFreestyleMode(true) },
                                label = { Text("Scrapbook (Free)") },
                                modifier = Modifier.testTag("collage_mode_freestyle")
                            )
                        }
                    }
                    if (doc.isFreestyle) {
                        item {
                            Text("Scrapbook Actions (drag, pinch & rotate cards)", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary)
                            val scrapScroll = rememberScrollState()
                            val panelFade = MaterialTheme.colorScheme.surface
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScrollFade(scrapScroll, panelFade)
                                    .horizontalScroll(scrapScroll)
                            ) {
                                FilterChip(selected = false, onClick = { viewModel.addFreestyleCard() }, label = { Text("+ Card (${doc.cells.size}/9)") })
                                FilterChip(selected = false, onClick = { viewModel.scatterFreestyleCards() }, label = { Text("Scatter") })
                                FilterChip(selected = false, onClick = { viewModel.bringSelectedCellToFront() }, label = { Text("Bring Front") })
                                FilterChip(
                                    selected = false,
                                    onClick = { viewModel.resetSelectedFreestyleRotation() },
                                    leadingIcon = { Icon(Icons.AutoMirrored.Rounded.RotateLeft, contentDescription = null, modifier = Modifier.size(16.dp)) },
                                    label = { Text("Reset Tilt") },
                                    modifier = Modifier.testTag("collage_reset_tilt_chip")
                                )
                                FilterChip(
                                    selected = false,
                                    onClick = { viewModel.removeSelectedFreestyleCard() },
                                    leadingIcon = { Icon(Icons.Rounded.Delete, contentDescription = null, modifier = Modifier.size(16.dp), tint = StudioCoral) },
                                    label = { Text("Remove Card") },
                                    modifier = Modifier.testTag("collage_remove_card_chip")
                                )
                            }
                        }
                        item {
                            Text("Frame Style", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary)
                            val frameScroll = rememberScrollState()
                            val panelFade = MaterialTheme.colorScheme.surface
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScrollFade(frameScroll, panelFade)
                                    .horizontalScroll(frameScroll)
                            ) {
                                CollageFrameStyle.entries.forEach { st ->
                                    FilterChip(
                                        selected = doc.frameStyle == st,
                                        onClick = { viewModel.setFrameStyle(st) },
                                        label = { Text(st.label) }
                                    )
                                }
                            }
                        }
                    } else {
                        item {
                            Text("Photo Count (2 – 9)", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary)
                            val countScroll = rememberScrollState()
                            val panelFade = MaterialTheme.colorScheme.surface
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScrollFade(countScroll, panelFade)
                                    .horizontalScroll(countScroll)
                            ) {
                                (2..9).forEach { count ->
                                    FilterChip(
                                        selected = layout.photoCount == count,
                                        onClick = { viewModel.setPhotoCount(count) },
                                        label = { Text("$count") }
                                    )
                                }
                            }
                        }
                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Grid Layouts (${layout.photoCount} Photos)", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary)
                                FilterChip(
                                    selected = false,
                                    enabled = doc.cells.count { !it.imagePath.isNullOrBlank() } >= 2,
                                    onClick = {
                                        StudioHaptics.tick(hapticView)
                                        viewModel.shuffleCells()
                                    },
                                    leadingIcon = { Icon(Icons.Rounded.Shuffle, contentDescription = null, modifier = Modifier.size(16.dp)) },
                                    label = { Text("Shuffle", maxLines = 1, softWrap = false) },
                                    modifier = Modifier.testTag("collage_layout_shuffle_btn")
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                                CollageLayoutCatalog.layoutsForCount(layout.photoCount).forEach { l ->
                                    FilterChip(
                                        selected = l.id == doc.layoutId,
                                        onClick = {
                                            StudioHaptics.tick(hapticView)
                                            viewModel.setLayout(l)
                                        },
                                        label = { Text(l.label) }
                                    )
                                }
                            }
                        }
                    }
                    item {
                        Text("Aspect Ratio", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary)
                        val ratioScroll = rememberScrollState()
                        val panelFade = MaterialTheme.colorScheme.surface
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScrollFade(ratioScroll, panelFade)
                                .horizontalScroll(ratioScroll)
                        ) {
                            CanvasPresets.all.forEach { preset ->
                                FilterChip(
                                    selected = doc.canvasPresetId == preset.id,
                                    onClick = { viewModel.setCanvasPreset(preset) },
                                    label = { Text(preset.shortLabel) }
                                )
                            }
                        }
                    }
                }
                "PHOTOS" -> LazyColumn(contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                            Button(
                                onClick = { multiPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                                colors = ButtonDefaults.buttonColors(containerColor = ElectricViolet),
                                modifier = Modifier.weight(1f).testTag("collage_pick_multi_btn")
                            ) {
                                Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Select Photos")
                            }
                            Button(
                                onClick = { cellPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                                colors = ButtonDefaults.buttonColors(containerColor = ElectricCyan, contentColor = Color(0xFF06161F)),
                                modifier = Modifier.weight(1f).testTag("collage_replace_cell_btn")
                            ) {
                                Icon(Icons.Rounded.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Cell #${(state.selectedCellIndex ?: 0) + 1}")
                            }
                        }
                    }
                    item {
                        val cellActScroll = rememberScrollState()
                        val panelFade = MaterialTheme.colorScheme.surface
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScrollFade(cellActScroll, panelFade)
                                .horizontalScroll(cellActScroll)
                        ) {
                            FilterChip(
                                selected = state.swapSourceIndex != null,
                                onClick = { viewModel.toggleSwapMode() },
                                leadingIcon = { Icon(Icons.Rounded.SwapHoriz, contentDescription = null, modifier = Modifier.size(18.dp)) },
                                label = { Text(if (state.swapSourceIndex != null) "Tap target..." else "Swap", maxLines = 1, softWrap = false) }
                            )
                            FilterChip(
                                selected = false,
                                enabled = doc.cells.count { !it.imagePath.isNullOrBlank() } >= 2,
                                onClick = { viewModel.shuffleCells() },
                                leadingIcon = { Icon(Icons.Rounded.Shuffle, contentDescription = null, modifier = Modifier.size(16.dp)) },
                                label = { Text("Shuffle", maxLines = 1, softWrap = false) },
                                modifier = Modifier.testTag("collage_shuffle_btn")
                            )
                            val activeCell = state.selectedCellIndex?.let { doc.cells.getOrNull(it) }
                            if (activeCell != null) {
                                if (!activeCell.imagePath.isNullOrBlank()) {
                                    FilterChip(
                                        selected = activeCell.cropLeft > 0.005f || activeCell.cropTop > 0.005f || activeCell.cropRight < 0.995f || activeCell.cropBottom < 0.995f,
                                        onClick = {
                                            StudioHaptics.tick(hapticView)
                                            showCellCropDialog = true
                                        },
                                        leadingIcon = { Icon(Icons.Rounded.Crop, contentDescription = null, modifier = Modifier.size(16.dp)) },
                                        label = { Text("Crop Cell", maxLines = 1, softWrap = false) },
                                        modifier = Modifier.testTag("collage_crop_cell_btn")
                                    )
                                    FilterChip(
                                        selected = activeCell.flipHorizontal,
                                        onClick = {
                                            StudioHaptics.tick(hapticView)
                                            viewModel.toggleSelectedCellFlipH()
                                        },
                                        leadingIcon = { Icon(Icons.Rounded.Flip, contentDescription = null, modifier = Modifier.size(16.dp)) },
                                        label = { Text("Flip H", maxLines = 1, softWrap = false) },
                                        modifier = Modifier.testTag("collage_flip_h_btn")
                                    )
                                    FilterChip(
                                        selected = activeCell.flipVertical,
                                        onClick = {
                                            StudioHaptics.tick(hapticView)
                                            viewModel.toggleSelectedCellFlipV()
                                        },
                                        leadingIcon = { Icon(Icons.Rounded.Flip, contentDescription = null, modifier = Modifier.size(16.dp).rotate(90f)) },
                                        label = { Text("Flip V", maxLines = 1, softWrap = false) },
                                        modifier = Modifier.testTag("collage_flip_v_btn")
                                    )
                                }
                                FilterChip(
                                    selected = false,
                                    onClick = {
                                        StudioHaptics.confirm(hapticView)
                                        viewModel.resetSelectedCell()
                                    },
                                    leadingIcon = { Icon(Icons.AutoMirrored.Rounded.RotateLeft, contentDescription = null, modifier = Modifier.size(16.dp)) },
                                    label = { Text("Reset Cell", maxLines = 1, softWrap = false) },
                                    modifier = Modifier.testTag("collage_reset_cell_btn")
                                )
                                if (!activeCell.imagePath.isNullOrBlank()) {
                                    FilterChip(
                                        selected = false,
                                        onClick = {
                                            StudioHaptics.tick(hapticView)
                                            viewModel.clearSelectedCellPhoto()
                                        },
                                        leadingIcon = { Icon(Icons.Rounded.Delete, contentDescription = null, modifier = Modifier.size(16.dp), tint = StudioCoral) },
                                        label = { Text("Clear", maxLines = 1, softWrap = false) },
                                        modifier = Modifier.testTag("collage_clear_cell_btn")
                                    )
                                }
                            }
                            FilterChip(
                                selected = false,
                                onClick = { viewModel.renderCollageForImageEditor(fonts, onOpenInImageEditor) },
                                leadingIcon = { Icon(Icons.Rounded.AutoFixHigh, contentDescription = null, modifier = Modifier.size(16.dp), tint = StudioCoral) },
                                label = { Text("Open in Image Editor", maxLines = 1, softWrap = false) },
                                modifier = Modifier.testTag("collage_open_editor_chip")
                            )
                        }
                    }
                    if (savedCutouts.isNotEmpty()) {
                        item {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text("My Cutouts (tap to insert)", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.horizontalScroll(rememberScrollState())
                                ) {
                                    savedCutouts.forEach { cutout ->
                                        Surface(
                                            onClick = { viewModel.addCutoutImage(cutout.file.absolutePath) },
                                            shape = RoundedCornerShape(10.dp),
                                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                            modifier = Modifier.size(56.dp).testTag("collage_cutout_${cutout.id}")
                                        ) {
                                            AsyncImage(
                                                model = cutout.file,
                                                contentDescription = cutout.name,
                                                contentScale = ContentScale.Fit,
                                                modifier = Modifier.fillMaxSize().padding(4.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                    val cell = state.selectedCellIndex?.let { doc.cells.getOrNull(it) }
                    if (cell != null) {
                        item {
                            var zoomUndoPushed by remember { mutableStateOf(false) }
                            var brightUndoPushed by remember { mutableStateOf(false) }
                            var cellBorderUndoPushed by remember { mutableStateOf(false) }
                            ResettableSliderRow(
                                label = "Cell Zoom",
                                valueText = "${"%.2f".format(cell.zoom)}×",
                                value = cell.zoom,
                                defaultValue = 1f,
                                onValueChange = {
                                    if (!zoomUndoPushed) { viewModel.beginGestureUndo(); zoomUndoPushed = true }
                                    viewModel.setSelectedCellZoom(it)
                                },
                                onValueChangeFinished = { zoomUndoPushed = false },
                                valueRange = 1f..4f,
                                resetEpsilon = 0.02f,
                                resetTestTag = "collage_cell_zoom_reset"
                            )
                            ResettableSliderRow(
                                label = "Cell Brightness",
                                valueText = "${(cell.brightness * 100).toInt()}%",
                                value = cell.brightness,
                                defaultValue = 0f,
                                onValueChange = {
                                    if (!brightUndoPushed) { viewModel.beginGestureUndo(); brightUndoPushed = true }
                                    viewModel.setSelectedCellBrightness(it)
                                },
                                onValueChangeFinished = { brightUndoPushed = false },
                                valueRange = -0.6f..0.6f,
                                resetEpsilon = 0.02f,
                                resetTestTag = "collage_cell_bright_reset"
                            )
                            ResettableSliderRow(
                                label = "Cell Border",
                                valueText = "${cell.borderWidthPx.toInt()}px",
                                value = cell.borderWidthPx,
                                defaultValue = 0f,
                                onValueChange = {
                                    if (!cellBorderUndoPushed) { viewModel.beginGestureUndo(); cellBorderUndoPushed = true }
                                    viewModel.setSelectedCellBorderWidth(it)
                                },
                                onValueChangeFinished = { cellBorderUndoPushed = false },
                                valueRange = 0f..24f,
                                resetEpsilon = 0.5f,
                                resetTestTag = "collage_cell_border_reset"
                            )
                            Text("Cell Border Color", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(2.dp),
                                modifier = Modifier.horizontalScroll(rememberScrollState())
                            ) {
                                collagePalette.forEach { hex ->
                                    val isSelectedColor = cell.borderColorHex == hex && cell.borderWidthPx > 0.5f
                                    Box(
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .clickable {
                                                StudioHaptics.tick(hapticView)
                                                viewModel.setSelectedCellBorderColor(hex)
                                            }
                                            .testTag("collage_cell_border_color_${hex.toString(16)}"),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(28.dp)
                                                .clip(CircleShape)
                                                .background(Color(hex))
                                                .border(
                                                    width = if (isSelectedColor) 2.5.dp else 1.dp,
                                                    color = if (isSelectedColor) ElectricCyan else Color.White.copy(alpha = 0.3f),
                                                    shape = CircleShape
                                                )
                                        )
                                    }
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Cell Filter", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                                FilterChip(
                                    selected = false,
                                    onClick = {
                                        StudioHaptics.confirm(hapticView)
                                        viewModel.applyFilterToAllCells(cell.filterPreset)
                                    },
                                    label = { Text("Apply to All", maxLines = 1, softWrap = false) },
                                    modifier = Modifier.testTag("collage_filter_apply_all_btn")
                                )
                            }
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.horizontalScroll(rememberScrollState())
                            ) {
                                ImageFilterPreset.entries.forEach { preset ->
                                    FilterChip(
                                        selected = cell.filterPreset == preset,
                                        onClick = {
                                            StudioHaptics.tick(hapticView)
                                            viewModel.setSelectedCellFilter(preset)
                                        },
                                        label = { Text(preset.label, maxLines = 1, softWrap = false) }
                                    )
                                }
                            }
                        }
                    }
                }
                "TEXT" -> {
                    val selectedCap = state.selectedCaption
                    var dialogueLang by remember { mutableStateOf("TE") }
                    LazyColumn(contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        item {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically, modifier = Modifier.horizontalScroll(rememberScrollState())) {
                                FilterChip(selected = false, onClick = { viewModel.addCaption("MEME COLLAGE", "anton") }, label = { Text("+ Caption") })
                                FilterChip(selected = dialogueLang == "TE", onClick = { dialogueLang = "TE" }, label = { Text("TE") })
                                FilterChip(selected = dialogueLang == "HI", onClick = { dialogueLang = "HI" }, label = { Text("HI") })
                                FilterChip(selected = dialogueLang == "EN", onClick = { dialogueLang = "EN" }, label = { Text("EN") })
                                if (selectedCap != null) {
                                    FilterChip(
                                        selected = android.graphics.Color.alpha(selectedCap.bgColorHex.toInt()) > 0,
                                        onClick = {
                                            viewModel.beginGestureUndo()
                                            viewModel.updateSelectedCaption {
                                                val hasBg = android.graphics.Color.alpha(it.bgColorHex.toInt()) > 0
                                                it.copy(bgColorHex = if (hasBg) 0x00000000L else 0xCC0A0D16L)
                                            }
                                        },
                                        label = { Text("BG Box") }
                                    )
                                    IconButton(onClick = { viewModel.deleteSelectedCaption() }) {
                                        Icon(Icons.Rounded.Delete, contentDescription = "Delete caption", tint = StudioCoral)
                                    }
                                }
                            }
                        }
                        item {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                                DialoguePresetCatalog.byLanguage(dialogueLang).forEach { preset ->
                                    FilterChip(
                                        selected = false,
                                        onClick = { viewModel.addDialoguePreset(preset) },
                                        label = { Text(preset.text.take(20), maxLines = 1) }
                                    )
                                }
                            }
                        }
                        if (selectedCap != null) {
                            item {
                                OutlinedTextField(
                                    value = selectedCap.text,
                                    onValueChange = { txt -> viewModel.updateSelectedCaption { it.copy(text = txt) } },
                                    label = { Text("Caption text (drag on canvas to move)") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth().testTag("collage_caption_input")
                                )
                            }
                            item {
                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                                    collagePalette.forEach { hex ->
                                        Box(
                                            modifier = Modifier
                                                .minimumInteractiveComponentSize()
                                                .clickable {
                                                    viewModel.beginGestureUndo()
                                                    viewModel.updateSelectedCaption { it.copy(textColorHex = hex) }
                                                },
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(28.dp)
                                                    .clip(CircleShape)
                                                    .background(Color(hex))
                                            )
                                        }
                                    }
                                }
                                var sizeUndoPushed by remember { mutableStateOf(false) }
                                Text("Font Size: ${selectedCap.fontSizeSp.toInt()}sp", style = MaterialTheme.typography.labelSmall)
                                Slider(
                                    value = selectedCap.fontSizeSp,
                                    onValueChange = { v ->
                                        if (!sizeUndoPushed) { viewModel.beginGestureUndo(); sizeUndoPushed = true }
                                        viewModel.updateSelectedCaption { it.copy(fontSizeSp = v) }
                                    },
                                    onValueChangeFinished = { sizeUndoPushed = false },
                                    valueRange = 20f..86f
                                )
                            }
                        }
                    }
                }
                "STYLE" -> LazyColumn(contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    item {
                        Text("Frame Style", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                            CollageFrameStyle.entries.forEach { st ->
                                FilterChip(
                                    selected = doc.frameStyle == st,
                                    onClick = { viewModel.setFrameStyle(st) },
                                    label = { Text(st.label) },
                                    modifier = Modifier.testTag("collage_frame_${st.name}")
                                )
                            }
                        }
                    }
                    item {
                        var borderUndo by remember { mutableStateOf(false) }
                        var spacingUndo by remember { mutableStateOf(false) }
                        var cornerUndo by remember { mutableStateOf(false) }
                        ResettableSliderRow(
                            label = "Outer Border",
                            valueText = "${doc.borderWidthPx.toInt()}px",
                            value = doc.borderWidthPx,
                            defaultValue = 16f,
                            onValueChange = {
                                if (!borderUndo) { viewModel.beginGestureUndo(); borderUndo = true }
                                viewModel.updateStyle(borderPx = it)
                            },
                            onValueChangeFinished = { borderUndo = false },
                            valueRange = 0f..64f,
                            resetEpsilon = 0.5f,
                            resetTestTag = "collage_border_reset"
                        )
                        ResettableSliderRow(
                            label = "Inner Spacing",
                            valueText = "${doc.spacingPx.toInt()}px",
                            value = doc.spacingPx,
                            defaultValue = 12f,
                            onValueChange = {
                                if (!spacingUndo) { viewModel.beginGestureUndo(); spacingUndo = true }
                                viewModel.updateStyle(spacingPx = it)
                            },
                            onValueChangeFinished = { spacingUndo = false },
                            valueRange = 0f..48f,
                            resetEpsilon = 0.5f,
                            resetTestTag = "collage_spacing_reset"
                        )
                        ResettableSliderRow(
                            label = "Corner Radius",
                            valueText = "${doc.cornerRadiusPx.toInt()}px",
                            value = doc.cornerRadiusPx,
                            defaultValue = 16f,
                            onValueChange = {
                                if (!cornerUndo) { viewModel.beginGestureUndo(); cornerUndo = true }
                                viewModel.updateStyle(cornerPx = it)
                            },
                            onValueChangeFinished = { cornerUndo = false },
                            valueRange = 0f..72f,
                            resetEpsilon = 0.5f,
                            resetTestTag = "collage_corner_reset"
                        )
                    }
                }
                "BG" -> {
                    val isGrad = doc.backgroundStyle == BackgroundStyle.GRADIENT_LINEAR ||
                        doc.backgroundStyle == BackgroundStyle.GRADIENT_RADIAL
                    LazyColumn(contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        item {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf(
                                    BackgroundStyle.SOLID to "Solid",
                                    BackgroundStyle.GRADIENT_LINEAR to "Linear",
                                    BackgroundStyle.GRADIENT_RADIAL to "Radial"
                                ).forEach { (st, lbl) ->
                                    FilterChip(
                                        selected = doc.backgroundStyle == st,
                                        onClick = {
                                            viewModel.beginGestureUndo()
                                            viewModel.updateStyle(bgStyle = st)
                                        },
                                        label = { Text(lbl, maxLines = 1, softWrap = false) },
                                        modifier = Modifier.testTag("collage_bg_${st.name.lowercase()}")
                                    )
                                }
                            }
                        }
                        item {
                            Text("Quick Studio Backgrounds", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                            Spacer(Modifier.height(4.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                                val presets = listOf(
                                    Triple("Midnight", BackgroundStyle.GRADIENT_LINEAR, 0xFF131826L to 0xFF281F4AL),
                                    Triple("Sunset", BackgroundStyle.GRADIENT_LINEAR, 0xFFFF5E62L to 0xFFFF9966L),
                                    Triple("Cyber", BackgroundStyle.GRADIENT_LINEAR, 0xFF00D2FFL to 0xFF6C5CE7L),
                                    Triple("Emerald", BackgroundStyle.GRADIENT_LINEAR, 0xFF0B8793L to 0xFF00D2A0L),
                                    Triple("Crimson", BackgroundStyle.GRADIENT_RADIAL, 0xFFFF3B5CL to 0xFF240B36L),
                                    Triple("White", BackgroundStyle.SOLID, 0xFFFFFFFFL to 0xFFFFFFFFL),
                                    Triple("Black", BackgroundStyle.SOLID, 0xFF000000L to 0xFF000000L),
                                    Triple("Comic", BackgroundStyle.SOLID, 0xFFFFD43BL to 0xFFFFD43BL)
                                )
                                presets.forEach { (label, st, colors) ->
                                    val brush = if (st == BackgroundStyle.SOLID) {
                                        androidx.compose.ui.graphics.SolidColor(Color(colors.first.toInt()))
                                    } else {
                                        androidx.compose.ui.graphics.Brush.linearGradient(
                                            listOf(Color(colors.first.toInt()), Color(colors.second.toInt()))
                                        )
                                    }
                                    val cInt = colors.first.toInt()
                                    val lum = 0.299 * ((cInt shr 16) and 0xFF) +
                                        0.587 * ((cInt shr 8) and 0xFF) +
                                        0.114 * (cInt and 0xFF)
                                    val textCol = if (lum > 150.0) Color(0xFF111520) else Color.White
                                    val isSelected = doc.backgroundStyle == st &&
                                        (doc.backgroundColorHex and 0x00FFFFFFL) == (colors.first and 0x00FFFFFFL) &&
                                        (st == BackgroundStyle.SOLID ||
                                            (doc.backgroundEndColorHex and 0x00FFFFFFL) == (colors.second and 0x00FFFFFFL))
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = Color.Transparent,
                                        border = BorderStroke(
                                            width = if (isSelected) 2.5.dp else 1.dp,
                                            color = if (isSelected) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.outlineVariant
                                        ),
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .clickable {
                                                viewModel.beginGestureUndo()
                                                viewModel.updateStyle(bgStyle = st, bgColor = colors.first, bgEndColor = colors.second)
                                            }
                                            .testTag("collage_bg_preset_${label.lowercase()}")
                                    ) {
                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier.background(brush).padding(horizontal = 12.dp, vertical = 10.dp)
                                        ) {
                                            Text(label, style = MaterialTheme.typography.labelSmall, color = textCol, maxLines = 1)
                                        }
                                    }
                                }
                            }
                        }
                        item {
                            Text(if (isGrad) "Start Color" else "Background Color", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                                collagePalette.forEach { hex ->
                                    Box(
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .clickable {
                                                viewModel.beginGestureUndo()
                                                viewModel.updateStyle(bgColor = hex)
                                            },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(30.dp)
                                                .clip(CircleShape)
                                                .background(Color(hex))
                                        )
                                    }
                                }
                            }
                            if (isGrad) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("End Color", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    FilterChip(
                                        selected = false,
                                        onClick = {
                                            viewModel.beginGestureUndo()
                                            viewModel.updateStyle(bgColor = doc.backgroundEndColorHex, bgEndColor = doc.backgroundColorHex)
                                        },
                                        leadingIcon = { Icon(Icons.Rounded.SwapHoriz, contentDescription = "Swap gradient colors", modifier = Modifier.size(16.dp)) },
                                        label = { Text("Swap", maxLines = 1, softWrap = false) },
                                        modifier = Modifier.testTag("collage_bg_swap")
                                    )
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                                    collagePalette.forEach { hex ->
                                        Box(
                                            modifier = Modifier
                                                .minimumInteractiveComponentSize()
                                                .clickable {
                                                    viewModel.beginGestureUndo()
                                                    viewModel.updateStyle(bgEndColor = hex)
                                                },
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(30.dp)
                                                    .clip(CircleShape)
                                                    .background(Color(hex))
                                            )
                                        }
                                    }
                                }
                            }
                        }
                        item {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(onClick = { bgPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }) {
                                    Text("Background Image")
                                }
                                if (doc.backgroundImagePath != null) {
                                    FilterChip(selected = false, onClick = { viewModel.clearBackgroundImage() }, label = { Text("Remove Image") })
                                }
                            }
                        }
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
        Surface(color = MaterialTheme.colorScheme.surfaceContainerLow, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 3.dp),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                CollageToolTab("LAYOUT", "Layouts", Icons.Rounded.GridView, state.activeTool) { viewModel.selectTool("LAYOUT") }
                CollageToolTab("PHOTOS", "Photos", Icons.Rounded.PhotoLibrary, state.activeTool) { viewModel.selectTool("PHOTOS") }
                CollageToolTab("TEXT", "Text", Icons.Rounded.TextFields, state.activeTool) { viewModel.selectTool("TEXT") }
                CollageToolTab("STYLE", "Spacing", Icons.Rounded.Tune, state.activeTool) { viewModel.selectTool("STYLE") }
                CollageToolTab("BG", "Background", Icons.Rounded.Palette, state.activeTool) { viewModel.selectTool("BG") }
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
            onExport = { cfg -> viewModel.exportCollage(cfg, fonts) },
            onShare = onShareFile,
            onDismiss = { showExportSheet = false }
        )
    }

    val cropIdx = state.selectedCellIndex
    val cropCell = cropIdx?.let { doc.cells.getOrNull(it) }
    val cropPath = cropCell?.imagePath
    if (showCellCropDialog && cropIdx != null && cropCell != null && !cropPath.isNullOrBlank()) {
        Dialog(
            onDismissRequest = { showCellCropDialog = false },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            var cropBitmap by remember(cropPath) { mutableStateOf<ImageBitmap?>(null) }
            var srcW by remember(cropPath) { mutableIntStateOf(0) }
            var srcH by remember(cropPath) { mutableIntStateOf(0) }
            var draftRect by remember(cropIdx, cropPath) {
                mutableStateOf(
                    NormalizedCropRect(
                        left = cropCell.cropLeft,
                        top = cropCell.cropTop,
                        right = cropCell.cropRight,
                        bottom = cropCell.cropBottom
                    )
                )
            }
            LaunchedEffect(cropPath) {
                withContext(Dispatchers.IO) {
                    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    BitmapFactory.decodeFile(cropPath, bounds)
                    if (bounds.outWidth > 0 && bounds.outHeight > 0) {
                        var sample = 1
                        while (maxOf(bounds.outWidth / sample, bounds.outHeight / sample) > 1400) {
                            sample *= 2
                        }
                        val decoded = BitmapFactory.decodeFile(
                            cropPath,
                            BitmapFactory.Options().apply { inSampleSize = sample }
                        )
                        if (decoded != null) {
                            withContext(Dispatchers.Main) {
                                srcW = bounds.outWidth
                                srcH = bounds.outHeight
                                cropBitmap = decoded.asImageBitmap()
                            }
                        }
                    }
                }
            }
            Surface(
                color = Color(0xFF070A12),
                modifier = Modifier.fillMaxSize()
            ) {
                val aspect = if (srcW > 0 && srcH > 0) {
                    (srcW.toFloat() / srcH.toFloat()).coerceIn(0.3f, 3.3f)
                } else 1f
                InteractiveCropStage(
                    bitmap = cropBitmap,
                    photoAspectRatio = aspect,
                    cropRect = draftRect,
                    cropMaskShape = CropMaskShape.NONE,
                    hasBasePhoto = true,
                    titleLabel = "Cell #${cropIdx + 1}",
                    sourceWidthPx = srcW,
                    sourceHeightPx = srcH,
                    onDragStart = {},
                    onCropRectChange = { draftRect = it },
                    onDragEnd = { draftRect = it },
                    onApply = {
                        StudioHaptics.confirm(hapticView)
                        viewModel.setSelectedCellCrop(draftRect.left, draftRect.top, draftRect.right, draftRect.bottom)
                        showCellCropDialog = false
                    },
                    onReset = {
                        StudioHaptics.tick(hapticView)
                        draftRect = NormalizedCropRect(0f, 0f, 1f, 1f)
                    },
                    onCancel = { showCellCropDialog = false },
                    modifier = Modifier.fillMaxSize().padding(vertical = 18.dp, horizontal = 8.dp)
                )
            }
        }
    }
}

@Composable
private fun CollageToolTab(id: String, label: String, icon: ImageVector, activeTool: String, onClick: () -> Unit) {
    val active = id == activeTool
    val hapticView = LocalView.current
    val pillColor by animateColorAsState(
        targetValue = if (active) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
        animationSpec = tween(160),
        label = "collage_tab_pill"
    )
    val contentColor by animateColorAsState(
        targetValue = if (active) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant,
        animationSpec = tween(160),
        label = "collage_tab_content"
    )
    Surface(
        onClick = {
            if (!active) StudioHaptics.tick(hapticView)
            onClick()
        },
        shape = RoundedCornerShape(12.dp),
        color = pillColor,
        modifier = Modifier.testTag("collage_tool_$id")
    ) {
        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(icon, contentDescription = label, tint = contentColor, modifier = Modifier.size(20.dp))
            Spacer(Modifier.height(2.dp))
            Text(label, style = MaterialTheme.typography.labelSmall, maxLines = 1, softWrap = false, color = contentColor)
        }
    }
}
