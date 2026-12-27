package com.example.feature.imageeditor

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.common.CanvasPreset
import com.example.core.common.CanvasPresets
import com.example.core.common.UndoRedoStack
import com.example.core.common.newId
import com.example.core.rendering.ImageRenderEngine
import com.example.core.storage.AppPreferences
import com.example.core.storage.MediaFileManager
import com.example.data.local.DialoguePreset
import com.example.domain.model.AppFont
import com.example.domain.model.BackgroundStyle
import com.example.domain.model.BrushStyle
import com.example.domain.model.CropMaskShape
import com.example.domain.model.DrawingLayer
import com.example.domain.model.DrawingStroke
import com.example.domain.model.ExportState
import com.example.domain.model.ImageAdjustments
import com.example.domain.model.ImageExportConfig
import com.example.domain.model.ImageFilterPreset
import com.example.domain.model.ImageOverlayLayer
import com.example.domain.model.ImageProjectDocument
import com.example.domain.model.MemeLayer
import com.example.domain.model.ShapeKind
import com.example.domain.model.ShapeLayer
import com.example.domain.model.StickerLayer
import com.example.domain.model.TemplateCategory
import com.example.domain.model.TextAlignMode
import com.example.domain.model.TextLayer
import com.example.domain.repository.ExportHistoryRepository
import com.example.domain.repository.ProjectRepository
import com.example.domain.repository.TemplateRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class ImageEditorUiState(
    val document: ImageProjectDocument = ImageProjectDocument(),
    val selectedLayerId: String? = null,
    val activeTool: String = "TEXT", // PHOTO, TEXT, DRAW, SHAPE, ADJUST, CANVAS, LAYERS
    val activeBrushStyle: BrushStyle = BrushStyle.PEN,
    val activeBrushColorHex: Long = 0xFFFFD43BL,
    val activeBrushWidth: Float = 0.018f,
    val activeBrushOpacity: Float = 1f,
    val isEyedropperActive: Boolean = false,
    val isCropModeActive: Boolean = false,
    val isComparingOriginal: Boolean = false,
    val canUndo: Boolean = false,
    val canRedo: Boolean = false,
    val isSaved: Boolean = true,
    val exportState: ExportState = ExportState.Idle,
    val statusMessage: String? = null
) {
    val selectedLayer: MemeLayer? get() = document.layers.find { it.id == selectedLayerId }
    val selectedTextLayer: TextLayer? get() = selectedLayer as? TextLayer
    val selectedShapeLayer: ShapeLayer? get() = selectedLayer as? ShapeLayer
    val selectedImageOverlayLayer: ImageOverlayLayer? get() = selectedLayer as? ImageOverlayLayer
}

class ImageEditorViewModel(
    private val projectRepository: ProjectRepository,
    private val templateRepository: TemplateRepository,
    private val exportHistoryRepository: ExportHistoryRepository,
    private val renderEngine: ImageRenderEngine,
    private val mediaFileManager: MediaFileManager,
    private val preferences: AppPreferences
) : ViewModel() {

    private val undoStack = UndoRedoStack<ImageProjectDocument>(maxHistory = 35)
    private var autosaveJob: Job? = null

    private val _uiState = MutableStateFlow(ImageEditorUiState())
    val uiState: StateFlow<ImageEditorUiState> = _uiState.asStateFlow()

    fun loadDocument(doc: ImageProjectDocument, initialSelectedId: String? = null) {
        undoStack.clear()
        val sel = initialSelectedId ?: doc.layers.lastOrNull()?.id
        _uiState.value = ImageEditorUiState(
            document = doc,
            selectedLayerId = sel,
            activeTool = if (doc.layers.any { it.id == sel && it is TextLayer }) "TEXT" else "CANVAS"
        )
    }

    fun newBlankProject(preset: CanvasPreset = CanvasPresets.INSTAGRAM_SQUARE, showSafeArea: Boolean = false) {
        val doc = ImageProjectDocument(
            projectId = newId("imgproj"),
            title = "Brahmi Meme ${preset.shortLabel}",
            canvasPresetId = preset.id,
            canvasWidthPx = preset.widthPx,
            canvasHeightPx = preset.heightPx,
            showSafeArea = showSafeArea,
            layers = listOf(
                TextLayer(name = "Top Caption", text = "TOP TEXT", x = 0.5f, y = 0.14f, isAllCaps = true),
                TextLayer(name = "Bottom Caption", text = "BOTTOM TEXT", x = 0.5f, y = 0.86f, isAllCaps = true)
            )
        )
        loadDocument(doc, doc.layers.first().id)
    }

    fun selectTool(tool: String) {
        _uiState.value = _uiState.value.copy(
            activeTool = tool,
            isEyedropperActive = if (tool == "DRAW") _uiState.value.isEyedropperActive else false,
            isCropModeActive = if (tool == "PHOTO") _uiState.value.isCropModeActive else false
        )
    }

    fun selectLayer(layerId: String?) {
        _uiState.value = _uiState.value.copy(selectedLayerId = layerId)
    }

    /** Push a single undo snapshot at the start of a drag/pinch gesture or slider edit. */
    fun beginGestureUndo() {
        undoStack.pushUndoState(_uiState.value.document)
        _uiState.value = _uiState.value.copy(canUndo = undoStack.canUndo, canRedo = undoStack.canRedo)
    }

    /** Hit-test visible unlocked layers from top to bottom and select the tapped one. */
    fun selectLayerAt(normX: Float, normY: Float): String? {
        val hit = _uiState.value.document.layers.asReversed().firstOrNull { layer ->
            if (!layer.isVisible || layer.isLocked) return@firstOrNull false
            val halfW: Float
            val halfH: Float
            when (layer) {
                is TextLayer -> {
                    val lines = layer.text.split('\n').size.coerceAtLeast(1)
                    halfW = (0.34f * layer.scale).coerceIn(0.14f, 0.48f)
                    halfH = (0.075f * lines * layer.scale).coerceIn(0.06f, 0.36f)
                }
                is StickerLayer -> {
                    halfW = (0.14f * layer.scale).coerceIn(0.07f, 0.38f)
                    halfH = (0.14f * layer.scale).coerceIn(0.07f, 0.38f)
                }
                is ShapeLayer -> {
                    halfW = (0.20f * layer.scale).coerceIn(0.09f, 0.45f)
                    halfH = (0.14f * layer.scale).coerceIn(0.07f, 0.38f)
                }
                is ImageOverlayLayer -> {
                    halfW = (0.22f * layer.scale).coerceIn(0.09f, 0.48f)
                    halfH = (0.22f * layer.scale).coerceIn(0.09f, 0.48f)
                }
                is DrawingLayer -> return@firstOrNull false
            }
            normX in (layer.x - halfW)..(layer.x + halfW) &&
                normY in (layer.y - halfH)..(layer.y + halfH)
        }
        val nextTool = when (hit) {
            is TextLayer -> "TEXT"
            is StickerLayer -> "LAYERS"
            is ShapeLayer -> "SHAPE"
            is ImageOverlayLayer -> "PHOTO"
            else -> _uiState.value.activeTool
        }
        _uiState.value = _uiState.value.copy(selectedLayerId = hit?.id, activeTool = nextTool)
        return hit?.id
    }

    fun resetCrop() {
        commitMutation {
            it.copy(
                baseAdjustments = it.baseAdjustments.copy(
                    cropLeft = 0f,
                    cropTop = 0f,
                    cropRight = 1f,
                    cropBottom = 1f,
                    cropMaskShape = CropMaskShape.NONE
                )
            )
        }
    }

    fun setCropModeActive(active: Boolean) {
        _uiState.value = _uiState.value.copy(isCropModeActive = active)
    }

    fun setCropEdges(left: Float, top: Float, right: Float, bottom: Float) {
        val safeL = left.coerceIn(0f, 0.8f)
        val safeT = top.coerceIn(0f, 0.8f)
        val safeR = right.coerceIn(safeL + 0.15f, 1f)
        val safeB = bottom.coerceIn(safeT + 0.15f, 1f)
        commitMutation(recordUndo = false) {
            it.copy(
                baseAdjustments = it.baseAdjustments.copy(
                    cropLeft = safeL,
                    cropTop = safeT,
                    cropRight = safeR,
                    cropBottom = safeB
                )
            )
        }
    }

    fun applyCropPreset(shape: CropMaskShape) {
        commitMutation { doc ->
            val adj = doc.baseAdjustments
            val (l, t, r, b) = when (shape) {
                CropMaskShape.NONE, CropMaskShape.CIRCLE, CropMaskShape.ROUNDED -> floatArrayOf(0f, 0f, 1f, 1f)
                CropMaskShape.SQUARE -> floatArrayOf(0.08f, 0.08f, 0.92f, 0.92f)
                CropMaskShape.PORTRAIT_4_5 -> floatArrayOf(0.14f, 0.04f, 0.86f, 0.96f)
                CropMaskShape.LANDSCAPE_16_9 -> floatArrayOf(0.04f, 0.22f, 0.96f, 0.78f)
            }
            val nextPreset = when (shape) {
                CropMaskShape.SQUARE -> CanvasPresets.INSTAGRAM_SQUARE
                CropMaskShape.PORTRAIT_4_5 -> CanvasPresets.INSTAGRAM_PORTRAIT
                CropMaskShape.LANDSCAPE_16_9 -> CanvasPresets.YOUTUBE_THUMBNAIL
                else -> null
            }
            doc.copy(
                canvasPresetId = nextPreset?.id ?: doc.canvasPresetId,
                canvasWidthPx = nextPreset?.widthPx ?: doc.canvasWidthPx,
                canvasHeightPx = nextPreset?.heightPx ?: doc.canvasHeightPx,
                baseAdjustments = adj.copy(
                    cropLeft = l,
                    cropTop = t,
                    cropRight = r,
                    cropBottom = b,
                    cropMaskShape = shape
                )
            )
        }
    }

    private fun commitMutation(recordUndo: Boolean = true, transform: (ImageProjectDocument) -> ImageProjectDocument) {
        val current = _uiState.value.document
        if (recordUndo) undoStack.pushUndoState(current)
        val updated = transform(current)
        _uiState.value = _uiState.value.copy(
            document = updated,
            canUndo = undoStack.canUndo,
            canRedo = undoStack.canRedo
        )
        scheduleAutosave(updated)
    }

    fun undo() {
        val prev = undoStack.undo(_uiState.value.document) ?: return
        _uiState.value = _uiState.value.copy(
            document = prev,
            canUndo = undoStack.canUndo,
            canRedo = undoStack.canRedo
        )
        scheduleAutosave(prev)
    }

    fun redo() {
        val next = undoStack.redo(_uiState.value.document) ?: return
        _uiState.value = _uiState.value.copy(
            document = next,
            canUndo = undoStack.canUndo,
            canRedo = undoStack.canRedo
        )
        scheduleAutosave(next)
    }

    fun renameDocument(newTitle: String) {
        commitMutation(recordUndo = false) { it.copy(title = newTitle.ifBlank { "Untitled Meme" }) }
    }

    fun setCanvasPreset(preset: CanvasPreset) {
        commitMutation {
            it.copy(
                canvasPresetId = preset.id,
                canvasWidthPx = preset.widthPx,
                canvasHeightPx = preset.heightPx
            )
        }
    }

    fun toggleSafeArea() {
        commitMutation(recordUndo = false) { it.copy(showSafeArea = !it.showSafeArea) }
    }

    fun setBackground(style: BackgroundStyle, startHex: Long, endHex: Long) {
        commitMutation {
            it.copy(
                backgroundStyle = style,
                backgroundColorHex = startHex,
                backgroundEndColorHex = endHex,
                basePanelSplitColors = emptyList()
            )
        }
    }

    fun importBasePhotoFromUri(uri: Uri) {
        viewModelScope.launch {
            runCatching {
                val (file, _) = mediaFileManager.copyUriToPrivateStorage(uri, defaultExtension = "jpg")
                commitMutation {
                    it.copy(
                        baseImagePath = file.absolutePath,
                        baseDrawableName = null,
                        basePanelSplitColors = emptyList()
                    )
                }
            }.onFailure {
                _uiState.value = _uiState.value.copy(statusMessage = "Failed to import photo")
            }
        }
    }

    fun setBasePhotoPath(path: String) {
        commitMutation {
            it.copy(baseImagePath = path, baseDrawableName = null, basePanelSplitColors = emptyList())
        }
    }

    fun importOverlayPhotoFromUri(uri: Uri) {
        viewModelScope.launch {
            runCatching {
                val (file, name) = mediaFileManager.copyUriToPrivateStorage(uri, defaultExtension = "png")
                val layer = ImageOverlayLayer(name = name.take(16), imageUriOrPath = file.absolutePath)
                commitMutation { it.copy(layers = it.layers + layer) }
                _uiState.value = _uiState.value.copy(selectedLayerId = layer.id, activeTool = "PHOTO")
            }
        }
    }

    fun addImageOverlayFromPath(filePath: String, displayName: String) {
        val layer = ImageOverlayLayer(
            name = displayName.take(16).ifBlank { "Cutout" },
            imageUriOrPath = filePath,
            cornerRadiusPx = 0f
        )
        commitMutation { it.copy(layers = it.layers + layer) }
        _uiState.value = _uiState.value.copy(
            selectedLayerId = layer.id,
            activeTool = "PHOTO",
            statusMessage = "Inserted cutout \"$displayName\""
        )
    }

    fun updateAdjustments(update: (ImageAdjustments) -> ImageAdjustments) {
        commitMutation(recordUndo = false) { it.copy(baseAdjustments = update(it.baseAdjustments)) }
    }

    fun setFilterPreset(preset: ImageFilterPreset) {
        commitMutation { it.copy(baseAdjustments = it.baseAdjustments.copy(filterPreset = preset)) }
    }

    fun rotateBase90() {
        commitMutation {
            it.copy(baseAdjustments = it.baseAdjustments.copy(rotationQuarterTurns = (it.baseAdjustments.rotationQuarterTurns + 1) % 4))
        }
    }

    fun flipBaseHorizontal() {
        commitMutation { it.copy(baseAdjustments = it.baseAdjustments.copy(flipHorizontal = !it.baseAdjustments.flipHorizontal)) }
    }

    fun flipBaseVertical() {
        commitMutation { it.copy(baseAdjustments = it.baseAdjustments.copy(flipVertical = !it.baseAdjustments.flipVertical)) }
    }

    fun addTextLayer(text: String = "NEW TEXT", fontId: String = "anton", y: Float = 0.5f) {
        val layer = TextLayer(name = text.take(16).ifBlank { "Text" }, text = text, fontId = fontId, y = y)
        commitMutation { it.copy(layers = it.layers + layer) }
        _uiState.value = _uiState.value.copy(selectedLayerId = layer.id, activeTool = "TEXT")
    }

    fun addStickerLayer(stickerId: String, name: String) {
        val layer = StickerLayer(name = name, stickerId = stickerId, x = 0.5f, y = 0.5f)
        commitMutation { it.copy(layers = it.layers + layer) }
        _uiState.value = _uiState.value.copy(selectedLayerId = layer.id, activeTool = "LAYERS")
    }

    fun addShapeLayer(kind: ShapeKind) {
        val layer = ShapeLayer(
            name = kind.label,
            kind = kind,
            x = 0.5f,
            y = 0.5f,
            labelText = if (kind.name.startsWith("SPEECH")) "Caption!" else ""
        )
        commitMutation { it.copy(layers = it.layers + layer) }
        _uiState.value = _uiState.value.copy(selectedLayerId = layer.id, activeTool = "SHAPE")
    }

    fun addDialoguePreset(preset: DialoguePreset) {
        val layer = TextLayer(
            name = preset.text.take(16),
            text = preset.text,
            fontId = preset.fontId,
            fontSizePx = if (preset.language == "EN") 68f else 62f,
            textColorHex = preset.textColorHex,
            strokeColorHex = preset.strokeColorHex,
            backgroundColorHex = preset.bgHex,
            x = 0.5f,
            y = 0.5f
        )
        commitMutation { it.copy(layers = it.layers + layer) }
        _uiState.value = _uiState.value.copy(selectedLayerId = layer.id, activeTool = "TEXT", statusMessage = "Added ${preset.language} dialogue")
    }

    fun stampCreatorHandle(rawHandle: String) {
        val clean = rawHandle.trim()
        if (clean.isBlank()) return
        val formatted = if (clean.startsWith("@")) clean else "@$clean"
        val layer = TextLayer(
            name = formatted,
            text = formatted,
            fontId = "oswald",
            fontSizePx = 38f,
            fontWeight = 600,
            textColorHex = 0xEEFFFFFFL,
            strokeColorHex = 0xFF000000L,
            strokeWidthPx = 4f,
            backgroundColorHex = 0x880A0D16L,
            backgroundPaddingPx = 12f,
            backgroundCornerPx = 14f,
            opacity = 0.88f,
            x = 0.82f,
            y = 0.93f
        )
        commitMutation { it.copy(layers = it.layers + layer) }
        _uiState.value = _uiState.value.copy(selectedLayerId = layer.id, statusMessage = "Stamped $formatted")
    }

    fun setBrushStyle(style: BrushStyle) {
        _uiState.value = _uiState.value.copy(activeBrushStyle = style, isEyedropperActive = false)
    }

    fun setBrushColor(colorHex: Long) {
        _uiState.value = _uiState.value.copy(activeBrushColorHex = colorHex, isEyedropperActive = false)
    }

    fun setEyedropperActive(active: Boolean) {
        _uiState.value = _uiState.value.copy(
            isEyedropperActive = active,
            statusMessage = if (active) "Tap anywhere on canvas to pick color" else null
        )
    }

    fun pickBrushColorFromEyedropper(colorHex: Long) {
        val opaque = (0xFFL shl 24) or (colorHex and 0x00FFFFFFL)
        _uiState.value = _uiState.value.copy(
            activeBrushColorHex = opaque,
            isEyedropperActive = false,
            statusMessage = String.format("Picked #%06X", opaque and 0x00FFFFFFL)
        )
    }

    fun setBrushWidth(widthFraction: Float) {
        _uiState.value = _uiState.value.copy(activeBrushWidth = widthFraction.coerceIn(0.008f, 0.08f))
    }

    fun setBrushOpacity(opacity: Float) {
        _uiState.value = _uiState.value.copy(activeBrushOpacity = opacity.coerceIn(0.15f, 1f))
    }

    fun updateSelectedShape(recordUndo: Boolean = false, transform: (ShapeLayer) -> ShapeLayer) {
        val selId = _uiState.value.selectedLayerId ?: return
        commitMutation(recordUndo = recordUndo) { doc ->
            doc.copy(layers = doc.layers.map { l -> if (l.id == selId && l is ShapeLayer) transform(l) else l })
        }
    }

    fun appendDrawingStroke(stroke: DrawingStroke) {
        if (stroke.points.isEmpty()) return
        commitMutation { doc ->
            val existingIdx = doc.layers.indexOfLast { it is DrawingLayer }
            if (existingIdx >= 0) {
                val updated = doc.layers.toMutableList()
                val dl = updated[existingIdx] as DrawingLayer
                updated[existingIdx] = dl.copy(strokes = dl.strokes + stroke)
                doc.copy(layers = updated)
            } else {
                doc.copy(layers = doc.layers + DrawingLayer(strokes = listOf(stroke)))
            }
        }
    }

    fun undoLastStroke() {
        commitMutation { doc ->
            val existingIdx = doc.layers.indexOfLast { it is DrawingLayer }
            if (existingIdx < 0) return@commitMutation doc
            val updated = doc.layers.toMutableList()
            val dl = updated[existingIdx] as DrawingLayer
            if (dl.strokes.size <= 1) updated.removeAt(existingIdx)
            else updated[existingIdx] = dl.copy(strokes = dl.strokes.dropLast(1))
            doc.copy(layers = updated)
        }
    }

    fun clearDrawing() {
        if (_uiState.value.document.layers.none { it is DrawingLayer }) return
        commitMutation { doc -> doc.copy(layers = doc.layers.filterNot { it is DrawingLayer }) }
        _uiState.value = _uiState.value.copy(statusMessage = "Cleared ink & censor strokes")
    }

    fun updateSelectedText(transform: (TextLayer) -> TextLayer) {
        val selId = _uiState.value.selectedLayerId ?: return
        commitMutation(recordUndo = false) { doc ->
            doc.copy(layers = doc.layers.map { l -> if (l.id == selId && l is TextLayer) transform(l) else l })
        }
    }

    fun updateSelectedImageOverlay(recordUndo: Boolean = false, transform: (ImageOverlayLayer) -> ImageOverlayLayer) {
        val selId = _uiState.value.selectedLayerId ?: return
        commitMutation(recordUndo = recordUndo) { doc ->
            doc.copy(layers = doc.layers.map { l -> if (l.id == selId && l is ImageOverlayLayer) transform(l) else l })
        }
    }

    fun importTextTextureFromUri(uri: Uri) {
        val selId = _uiState.value.selectedLayerId ?: return
        viewModelScope.launch {
            runCatching {
                val (file, _) = mediaFileManager.copyUriToPrivateStorage(uri, defaultExtension = "jpg")
                commitMutation { doc ->
                    doc.copy(
                        layers = doc.layers.map { l ->
                            if (l.id == selId && l is TextLayer) l.copy(textureImagePath = file.absolutePath) else l
                        }
                    )
                }
                _uiState.value = _uiState.value.copy(statusMessage = "Photo texture applied to text")
            }.onFailure {
                _uiState.value = _uiState.value.copy(statusMessage = "Could not load texture image")
            }
        }
    }

    fun clearTextTexture() {
        val selId = _uiState.value.selectedLayerId ?: return
        commitMutation { doc ->
            doc.copy(layers = doc.layers.map { l -> if (l.id == selId && l is TextLayer) l.copy(textureImagePath = null) else l })
        }
    }

    fun setComparingOriginal(comparing: Boolean) {
        _uiState.value = _uiState.value.copy(isComparingOriginal = comparing)
    }

    fun nudgeSelectedLayer(dxFraction: Float, dyFraction: Float) {
        val sel = _uiState.value.selectedLayer ?: return
        if (sel.isLocked) return
        commitMutation(recordUndo = true) { doc ->
            doc.copy(
                layers = doc.layers.map { l ->
                    if (l.id == sel.id) l.withTransform(x = l.x + dxFraction, y = l.y + dyFraction) else l
                }
            )
        }
    }

    fun applyFontToSelectedText(fontId: String) {
        updateSelectedText { it.copy(fontId = fontId) }
        viewModelScope.launch { preferences.recordRecentFont(fontId) }
    }

    fun dragSelectedLayer(dxFraction: Float, dyFraction: Float) {
        val sel = _uiState.value.selectedLayer ?: return
        if (sel.isLocked) return
        commitMutation(recordUndo = false) { doc ->
            doc.copy(
                layers = doc.layers.map { l ->
                    if (l.id == sel.id) l.withTransform(x = l.x + dxFraction, y = l.y + dyFraction) else l
                }
            )
        }
    }

    fun transformSelectedLayer(scaleFactor: Float? = null, rotationDelta: Float? = null, opacity: Float? = null) {
        val sel = _uiState.value.selectedLayer ?: return
        if (sel.isLocked) return
        commitMutation(recordUndo = false) { doc ->
            doc.copy(
                layers = doc.layers.map { l ->
                    if (l.id == sel.id) {
                        l.withTransform(
                            scale = if (scaleFactor != null) l.scale * scaleFactor else l.scale,
                            rotationDeg = if (rotationDelta != null) l.rotationDeg + rotationDelta else l.rotationDeg,
                            opacity = opacity ?: l.opacity
                        )
                    } else l
                }
            )
        }
    }

    /** Commit a completed drag/pinch/rotate gesture in a single undoable mutation. */
    fun commitLayerGestureTransform(
        layerId: String,
        dxFraction: Float,
        dyFraction: Float,
        scaleFactor: Float,
        rotationDelta: Float
    ) {
        if (dxFraction == 0f && dyFraction == 0f && scaleFactor == 1f && rotationDelta == 0f) return
        commitMutation(recordUndo = true) { doc ->
            doc.copy(
                layers = doc.layers.map { l ->
                    if (l.id == layerId && !l.isLocked) {
                        l.withTransform(
                            x = l.x + dxFraction,
                            y = l.y + dyFraction,
                            scale = l.scale * scaleFactor,
                            rotationDeg = l.rotationDeg + rotationDelta
                        )
                    } else l
                }
            )
        }
    }

    fun duplicateLayer(layerId: String) {
        val orig = _uiState.value.document.layers.find { it.id == layerId } ?: return
        val copy = orig.duplicateWithNewId()
        commitMutation { it.copy(layers = it.layers + copy) }
        _uiState.value = _uiState.value.copy(selectedLayerId = copy.id)
    }

    fun deleteLayer(layerId: String) {
        commitMutation { it.copy(layers = it.layers.filterNot { l -> l.id == layerId }) }
        if (_uiState.value.selectedLayerId == layerId) {
            _uiState.value = _uiState.value.copy(selectedLayerId = _uiState.value.document.layers.lastOrNull()?.id)
        }
    }

    fun toggleLayerVisibility(layerId: String) {
        commitMutation { doc ->
            doc.copy(layers = doc.layers.map { if (it.id == layerId) it.withVisibility(!it.isVisible) else it })
        }
    }

    fun toggleLayerLock(layerId: String) {
        commitMutation { doc ->
            doc.copy(layers = doc.layers.map { if (it.id == layerId) it.withLock(!it.isLocked) else it })
        }
    }

    fun moveLayerOrder(layerId: String, delta: Int) {
        commitMutation { doc ->
            val list = doc.layers.toMutableList()
            val idx = list.indexOfFirst { it.id == layerId }
            if (idx == -1) return@commitMutation doc
            val target = (idx + delta).coerceIn(0, list.lastIndex)
            if (target == idx) return@commitMutation doc
            val item = list.removeAt(idx)
            list.add(target, item)
            doc.copy(layers = list)
        }
    }

    fun setLayerAlignment(align: TextAlignMode) {
        updateSelectedText { it.copy(alignment = align) }
    }

    fun saveProjectNow(customFonts: List<AppFont> = emptyList()) {
        val doc = _uiState.value.document
        viewModelScope.launch(Dispatchers.IO) {
            val thumb = renderEngine.renderDocumentToBitmap(doc, 360, 360, customFonts, null, false)
            val thumbPath = mediaFileManager.saveThumbnail(doc.projectId, thumb)
            thumb.recycle()
            projectRepository.saveImageProject(doc, thumbPath, isAutosave = false)
            _uiState.value = _uiState.value.copy(isSaved = true, statusMessage = "Project saved locally")
        }
    }

    fun saveAsPersonalTemplate(customTitle: String? = null, category: TemplateCategory = TemplateCategory.SOCIAL_MEDIA) {
        val doc = _uiState.value.document
        val finalTitle = customTitle?.trim()?.takeIf { it.isNotEmpty() } ?: doc.title
        viewModelScope.launch(Dispatchers.IO) {
            templateRepository.savePersonalTemplate(finalTitle, category, doc.copy(title = finalTitle))
            _uiState.value = _uiState.value.copy(statusMessage = "Saved \"$finalTitle\" to My Templates")
        }
    }

    fun exportImage(config: ImageExportConfig, customFonts: List<AppFont>) {
        val doc = _uiState.value.document
        _uiState.value = _uiState.value.copy(exportState = ExportState.Running(20, "Rendering ${config.format.label}..."))
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                val outFile = mediaFileManager.createExportFile(doc.title, config.format.extension)
                renderEngine.exportToFile(doc, outFile, config.format, config.quality, customFonts)
                val size = outFile.length()
                val galleryUri = if (config.saveToGallery) {
                    mediaFileManager.saveFileToGallery(outFile, config.format.mimeType, outFile.name)
                } else null
                exportHistoryRepository.recordExport(
                    projectId = doc.projectId,
                    projectTitle = doc.title,
                    outputPath = outFile.absolutePath,
                    contentUri = galleryUri,
                    mimeType = config.format.mimeType,
                    formatLabel = config.format.label,
                    resolutionLabel = "${doc.canvasWidthPx}×${doc.canvasHeightPx}",
                    fileSizeBytes = size
                )
                _uiState.value = _uiState.value.copy(
                    exportState = ExportState.Success(
                        outputPath = outFile.absolutePath,
                        contentUri = galleryUri,
                        fileSizeBytes = size,
                        mimeType = config.format.mimeType,
                        formatLabel = config.format.label,
                        resolutionLabel = "${doc.canvasWidthPx}×${doc.canvasHeightPx}"
                    )
                )
            }.onFailure { err ->
                _uiState.value = _uiState.value.copy(
                    exportState = ExportState.Error(err.localizedMessage ?: "Export failed")
                )
            }
        }
    }

    fun exportAnimatedMeme(
        format: com.example.core.export.AnimatedExportFormat,
        motion: com.example.core.export.MemeMotionPreset,
        durationMs: Long,
        saveToGallery: Boolean,
        customFonts: List<AppFont>
    ) {
        val doc = _uiState.value.document
        _uiState.value = _uiState.value.copy(exportState = ExportState.Running(8, "Preparing ${format.label}..."))
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                val outFile = mediaFileManager.createExportFile("${doc.title}_${motion.name.lowercase()}", format.extension)
                com.example.core.export.AnimatedMediaEncoder.exportAnimatedImageMeme(
                    renderEngine = renderEngine,
                    document = doc,
                    outputFile = outFile,
                    format = format,
                    motion = motion,
                    durationMs = durationMs,
                    customFonts = customFonts
                ) { pct, stage ->
                    _uiState.value = _uiState.value.copy(exportState = ExportState.Running(pct, stage))
                }
                val size = outFile.length()
                val resLabel = if (format == com.example.core.export.AnimatedExportFormat.ANIMATED_WEBP) "512×512" else "384px"
                val galleryUri = if (saveToGallery) {
                    mediaFileManager.saveFileToGallery(outFile, format.mimeType, outFile.name)
                } else null
                exportHistoryRepository.recordExport(
                    projectId = doc.projectId,
                    projectTitle = doc.title,
                    outputPath = outFile.absolutePath,
                    contentUri = galleryUri,
                    mimeType = format.mimeType,
                    formatLabel = format.label,
                    resolutionLabel = resLabel,
                    fileSizeBytes = size
                )
                _uiState.value = _uiState.value.copy(
                    exportState = ExportState.Success(
                        outputPath = outFile.absolutePath,
                        contentUri = galleryUri,
                        fileSizeBytes = size,
                        mimeType = format.mimeType,
                        formatLabel = format.label,
                        resolutionLabel = resLabel
                    )
                )
            }.onFailure { err ->
                _uiState.value = _uiState.value.copy(
                    exportState = ExportState.Error(err.localizedMessage ?: "Animated export failed")
                )
            }
        }
    }

    fun resetExportState() {
        _uiState.value = _uiState.value.copy(exportState = ExportState.Idle)
    }

    fun clearStatusMessage() {
        _uiState.value = _uiState.value.copy(statusMessage = null)
    }

    private fun scheduleAutosave(doc: ImageProjectDocument) {
        _uiState.value = _uiState.value.copy(isSaved = false)
        autosaveJob?.cancel()
        autosaveJob = viewModelScope.launch(Dispatchers.IO) {
            delay(1500L)
            projectRepository.saveImageProject(doc, isAutosave = true)
            preferences.setLastAutosaveProjectId(doc.projectId)
            _uiState.value = _uiState.value.copy(isSaved = true)
        }
    }
}
