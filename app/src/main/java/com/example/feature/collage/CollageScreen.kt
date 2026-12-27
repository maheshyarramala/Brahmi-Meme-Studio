package com.example.feature.collage

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.RotateLeft
import androidx.compose.material.icons.rounded.Save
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
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.core.common.CanvasPresets
import com.example.core.cutout.CutoutEngine
import com.example.core.cutout.CutoutItem
import com.example.core.rendering.CollageRenderEngine
import com.example.data.local.DialoguePresetCatalog
import com.example.domain.model.AppFont
import com.example.domain.model.BackgroundStyle
import com.example.domain.model.CollageFrameStyle
import com.example.domain.model.CollageLayoutCatalog
import com.example.domain.model.ImageExportFormat
import com.example.domain.model.ImageFilterPreset
import com.example.feature.export.ImageExportSheet
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.ElectricViolet
import com.example.ui.theme.StudioCoral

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

    var showExportSheet by remember { mutableStateOf(false) }
    var scrapbookHintDismissed by remember { mutableStateOf(false) }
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

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // Top Toolbar
        Surface(color = MaterialTheme.colorScheme.surface, tonalElevation = 2.dp) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("collage_back")) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                }
                Text(
                    doc.title,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = { viewModel.undo() }, enabled = state.canUndo) {
                    Icon(Icons.AutoMirrored.Rounded.Undo, contentDescription = "Undo")
                }
                IconButton(onClick = { viewModel.redo() }, enabled = state.canRedo) {
                    Icon(Icons.AutoMirrored.Rounded.Redo, contentDescription = "Redo")
                }
                IconButton(
                    onClick = { viewModel.renderCollageForImageEditor(fonts, onOpenInImageEditor) },
                    modifier = Modifier.testTag("collage_open_editor_btn")
                ) {
                    Icon(Icons.Rounded.AutoFixHigh, contentDescription = "Open in Image Editor", tint = StudioCoral)
                }
                IconButton(onClick = { viewModel.saveProjectNow(fonts) }, modifier = Modifier.testTag("collage_save_btn")) {
                    Icon(Icons.Rounded.Save, contentDescription = "Save collage", tint = ElectricCyan)
                }
                Button(
                    onClick = { viewModel.resetExportState(); showExportSheet = true },
                    colors = ButtonDefaults.buttonColors(containerColor = ElectricViolet),
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier.padding(end = 6.dp).testTag("collage_export_btn")
                ) {
                    Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Export", style = MaterialTheme.typography.labelLarge)
                }
            }
        }

        // Interactive Collage Canvas (tap cell to select/swap, drag/pinch to pan & zoom photo inside cell)
        BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .background(Color(0xFF06080E))
                .padding(14.dp),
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
                                        dragStartCell = hit
                                        viewModel.selectCell(hit)
                                        viewModel.setSwapSource(hit)
                                    }
                                },
                                onDrag = { change, _ ->
                                    change.consume()
                                    lastPosX = change.position.x / size.width.coerceAtLeast(1)
                                    lastPosY = change.position.y / size.height.coerceAtLeast(1)
                                },
                                onDragEnd = {
                                    val from = dragStartCell
                                    if (from != null) {
                                        val target = layout.slots.indexOfFirst { s ->
                                            lastPosX in s.left..s.right && lastPosY in s.top..s.bottom
                                        }
                                        if (target >= 0 && target != from) {
                                            viewModel.swapCells(from, target)
                                        } else {
                                            viewModel.setSwapSource(null)
                                        }
                                    }
                                    dragStartCell = null
                                },
                                onDragCancel = {
                                    viewModel.setSwapSource(null)
                                    dragStartCell = null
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
            }

            if (state.statusMessage != null) {
                Surface(
                    color = Color(0xDD121726),
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.6f)),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(8.dp)
                        .clickable { viewModel.clearStatus() }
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

        // Contextual Tool Panel
        Surface(
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 4.dp,
            modifier = Modifier.fillMaxWidth().height(215.dp)
        ) {
            when (state.activeTool) {
                "LAYOUT" -> LazyColumn(contentPadding = PaddingValues(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        Text("Collage Mode", style = MaterialTheme.typography.labelMedium, color = ElectricCyan)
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
                            Text("Scrapbook Actions (drag, pinch & rotate cards)", style = MaterialTheme.typography.labelMedium, color = ElectricCyan)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                                FilterChip(selected = false, onClick = { viewModel.addFreestyleCard() }, label = { Text("+ Card (${doc.cells.size}/9)") })
                                FilterChip(selected = false, onClick = { viewModel.scatterFreestyleCards() }, label = { Text("Scatter") })
                                FilterChip(selected = false, onClick = { viewModel.bringSelectedCellToFront() }, label = { Text("Bring Front") })
                                FilterChip(
                                    selected = false,
                                    onClick = { viewModel.resetSelectedFreestyleRotation() },
                                    leadingIcon = { Icon(Icons.Rounded.RotateLeft, contentDescription = null, modifier = Modifier.size(16.dp)) },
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
                            Text("Frame Style", style = MaterialTheme.typography.labelMedium, color = ElectricCyan)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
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
                            Text("Photo Count (2 – 9)", style = MaterialTheme.typography.labelMedium, color = ElectricCyan)
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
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
                            Text("Grid Layouts (${layout.photoCount} Photos)", style = MaterialTheme.typography.labelMedium, color = ElectricCyan)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                                CollageLayoutCatalog.layoutsForCount(layout.photoCount).forEach { l ->
                                    FilterChip(
                                        selected = l.id == doc.layoutId,
                                        onClick = { viewModel.setLayout(l) },
                                        label = { Text(l.label) }
                                    )
                                }
                            }
                        }
                    }
                    item {
                        Text("Aspect Ratio", style = MaterialTheme.typography.labelMedium, color = ElectricCyan)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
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
                "PHOTOS" -> LazyColumn(contentPadding = PaddingValues(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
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
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.horizontalScroll(rememberScrollState())
                        ) {
                            FilterChip(
                                selected = state.swapSourceIndex != null,
                                onClick = { viewModel.toggleSwapMode() },
                                leadingIcon = { Icon(Icons.Rounded.SwapHoriz, contentDescription = null, modifier = Modifier.size(18.dp)) },
                                label = { Text(if (state.swapSourceIndex != null) "Tap target cell..." else "Swap (or Long-Press)") }
                            )
                            FilterChip(
                                selected = false,
                                onClick = { viewModel.renderCollageForImageEditor(fonts, onOpenInImageEditor) },
                                leadingIcon = { Icon(Icons.Rounded.AutoFixHigh, contentDescription = null, modifier = Modifier.size(16.dp), tint = StudioCoral) },
                                label = { Text("Open in Image Editor") },
                                modifier = Modifier.testTag("collage_open_editor_chip")
                            )
                        }
                    }
                    if (savedCutouts.isNotEmpty()) {
                        item {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text("My Cutouts (tap to insert)", style = MaterialTheme.typography.labelSmall, color = ElectricCyan)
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
                            Text("Selected Cell Zoom: ${"%.2f".format(cell.zoom)}x  (drag photo to pan)", style = MaterialTheme.typography.labelSmall)
                            Slider(
                                value = cell.zoom,
                                onValueChange = {
                                    if (!zoomUndoPushed) { viewModel.beginGestureUndo(); zoomUndoPushed = true }
                                    viewModel.setSelectedCellZoom(it)
                                },
                                onValueChangeFinished = { zoomUndoPushed = false },
                                valueRange = 1f..4f
                            )
                            Text("Cell Brightness: ${(cell.brightness * 100).toInt()}%", style = MaterialTheme.typography.labelSmall)
                            Slider(
                                value = cell.brightness,
                                onValueChange = {
                                    if (!brightUndoPushed) { viewModel.beginGestureUndo(); brightUndoPushed = true }
                                    viewModel.setSelectedCellBrightness(it)
                                },
                                onValueChangeFinished = { brightUndoPushed = false },
                                valueRange = -0.6f..0.6f
                            )
                            Text("Cell Filter", style = MaterialTheme.typography.labelSmall, color = ElectricCyan)
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.horizontalScroll(rememberScrollState())
                            ) {
                                ImageFilterPreset.entries.forEach { preset ->
                                    FilterChip(
                                        selected = cell.filterPreset == preset,
                                        onClick = { viewModel.setSelectedCellFilter(preset) },
                                        label = { Text(preset.label) }
                                    )
                                }
                            }
                        }
                    }
                }
                "TEXT" -> {
                    val selectedCap = state.selectedCaption
                    var dialogueLang by remember { mutableStateOf("TE") }
                    LazyColumn(contentPadding = PaddingValues(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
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
                "STYLE" -> LazyColumn(contentPadding = PaddingValues(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    item {
                        Text("Frame Style", style = MaterialTheme.typography.labelMedium, color = ElectricCyan)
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
                        Text("Outer Border: ${doc.borderWidthPx.toInt()}px", style = MaterialTheme.typography.labelSmall)
                        Slider(
                            value = doc.borderWidthPx,
                            onValueChange = {
                                if (!borderUndo) { viewModel.beginGestureUndo(); borderUndo = true }
                                viewModel.updateStyle(borderPx = it)
                            },
                            onValueChangeFinished = { borderUndo = false },
                            valueRange = 0f..64f
                        )
                        Text("Inner Spacing: ${doc.spacingPx.toInt()}px", style = MaterialTheme.typography.labelSmall)
                        Slider(
                            value = doc.spacingPx,
                            onValueChange = {
                                if (!spacingUndo) { viewModel.beginGestureUndo(); spacingUndo = true }
                                viewModel.updateStyle(spacingPx = it)
                            },
                            onValueChangeFinished = { spacingUndo = false },
                            valueRange = 0f..48f
                        )
                        Text("Corner Radius: ${doc.cornerRadiusPx.toInt()}px", style = MaterialTheme.typography.labelSmall)
                        Slider(
                            value = doc.cornerRadiusPx,
                            onValueChange = {
                                if (!cornerUndo) { viewModel.beginGestureUndo(); cornerUndo = true }
                                viewModel.updateStyle(cornerPx = it)
                            },
                            onValueChangeFinished = { cornerUndo = false },
                            valueRange = 0f..72f
                        )
                    }
                }
                "BG" -> LazyColumn(contentPadding = PaddingValues(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(BackgroundStyle.SOLID, BackgroundStyle.GRADIENT_LINEAR, BackgroundStyle.GRADIENT_RADIAL).forEach { st ->
                                FilterChip(
                                    selected = doc.backgroundStyle == st,
                                    onClick = {
                                        viewModel.beginGestureUndo()
                                        viewModel.updateStyle(bgStyle = st)
                                    },
                                    label = { Text(st.name.take(8)) }
                                )
                            }
                        }
                    }
                    item {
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
                                            .size(34.dp)
                                            .clip(CircleShape)
                                            .background(Color(hex))
                                    )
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

        // Bottom Tool Strip
        Surface(color = MaterialTheme.colorScheme.surfaceContainerLow, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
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
}

@Composable
private fun CollageToolTab(id: String, label: String, icon: ImageVector, activeTool: String, onClick: () -> Unit) {
    val active = id == activeTool
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = if (active) ElectricViolet.copy(alpha = 0.22f) else Color.Transparent,
        modifier = Modifier.testTag("collage_tool_$id")
    ) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(icon, contentDescription = label, tint = if (active) ElectricCyan else MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
            Spacer(Modifier.height(2.dp))
            Text(label, style = MaterialTheme.typography.labelSmall, color = if (active) ElectricCyan else MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
