package com.example.feature.imageeditor

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.common.CanvasPreset
import com.example.core.common.CanvasPresets
import com.example.core.common.UndoRedoStack
import com.example.core.common.newId
import com.example.core.rendering.CompositionGridMode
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
import com.example.domain.model.TemplatePhotoSlot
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
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ShapeStylePreset(
    val fillColorHex: Long,
    val strokeColorHex: Long,
    val strokeWidthPx: Float,
    val labelColorHex: Long,
    val labelFontId: String,
    val opacity: Float
)

enum class EyedropperTarget {
    BRUSH,
    TEXT_FILL,
    TEXT_STROKE,
    TEXT_BG,
    TEXT_HIGHLIGHT,
    TEXT_GRADIENT,
    TEXT_3D,
    TEXT_SHADOW,
    TEXT_INNER_SHADOW,
    SHAPE_FILL,
    SHAPE_STROKE,
    SHAPE_LABEL,
    OVERLAY_SHADOW,
    OVERLAY_OUTLINE,
    OVERLAY_BORDER,
    SCRIM,
    BG_START,
    BG_END,
    HEADER_BAR,
    FRAME_COLOR
}

data class ImageEditorUiState(
    val document: ImageProjectDocument = ImageProjectDocument(),
    val selectedLayerId: String? = null,
    val selectedLayerIds: Set<String> = emptySet(),
    val selectedSlotId: String? = null,
    val activeTool: String = "TEXT", // PHOTO, TEXT, DRAW, SHAPE, ADJUST, CANVAS, LAYERS
    val activeBrushStyle: BrushStyle = BrushStyle.PEN,
    val activeBrushColorHex: Long = 0xFFFFD43BL,
    val activeBrushWidth: Float = 0.018f,
    val activeBrushOpacity: Float = 1f,
    val isEyedropperActive: Boolean = false,
    val eyedropperTarget: EyedropperTarget = EyedropperTarget.BRUSH,
    val recentColors: List<Long> = emptyList(),
    val isCropModeActive: Boolean = false,
    val cropTargetLayerId: String? = null,
    val isOverlayEraseMode: Boolean = false,
    val overlayEraseIsRestore: Boolean = false,
    val overlayEraseWidth: Float = 0.08f,
    val isCloneStampMode: Boolean = false,
    val cloneSourceXNorm: Float? = null,
    val cloneSourceYNorm: Float? = null,
    val cloneRadiusFraction: Float = 0.06f,
    val cloneHardness: Float = 0.5f,
    val cloneOpacity: Float = 0.9f,
    val isComparingOriginal: Boolean = false,
    val gridMode: CompositionGridMode = CompositionGridMode.OFF,
    val snapEnabled: Boolean = true,
    val copiedTextStyle: com.example.core.typography.TextStylePreset? = null,
    val copiedShapeStyle: ShapeStylePreset? = null,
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
    val selectedSlot: TemplatePhotoSlot? get() = document.photoSlots.find { it.id == selectedSlotId }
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
        autosaveJob?.cancel()
        undoStack.clear()
        val sel = initialSelectedId ?: doc.layers.lastOrNull()?.id
        _uiState.value = ImageEditorUiState(
            document = doc,
            selectedLayerId = sel,
            selectedSlotId = doc.photoSlots.firstOrNull()?.id,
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
            isCropModeActive = if (tool == "PHOTO") _uiState.value.isCropModeActive else false,
            cropTargetLayerId = if (tool == "PHOTO") _uiState.value.cropTargetLayerId else null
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

    /** Hit-test visible unlocked layers from top to bottom using rotated local bounds and actual resized dimensions. */
    fun selectLayerAt(normX: Float, normY: Float): String? {
        val doc = _uiState.value.document
        val aspect = (doc.canvasWidthPx.toFloat() / doc.canvasHeightPx.coerceAtLeast(1)).coerceIn(0.35f, 3f)
        val hit = doc.layers.asReversed().firstOrNull { layer ->
            if (!layer.isVisible || layer.isLocked) return@firstOrNull false
            val halfW: Float
            val halfH: Float
            when (layer) {
                is TextLayer -> {
                    val lines = layer.text.split('\n').size.coerceAtLeast(1)
                    val baseW = (layer.maxWidthFraction * 0.5f).coerceIn(0.10f, 0.50f)
                    halfW = (baseW * layer.scale).coerceIn(0.10f, 0.60f)
                    halfH = (0.075f * lines * layer.scale).coerceIn(0.06f, 0.42f)
                }
                is StickerLayer -> {
                    halfW = (0.14f * layer.scale).coerceIn(0.07f, 0.42f)
                    halfH = (0.14f * layer.scale).coerceIn(0.07f, 0.42f)
                }
                is ShapeLayer -> {
                    halfW = (layer.widthFraction * 0.5f * layer.scale).coerceIn(0.07f, 0.55f)
                    halfH = (layer.heightFraction * 0.5f * layer.scale).coerceIn(0.05f, 0.50f)
                }
                is ImageOverlayLayer -> {
                    halfW = (layer.widthFraction * 0.5f * layer.scale).coerceIn(0.08f, 0.72f)
                    halfH = (layer.widthFraction * 0.5f * layer.scale * aspect).coerceIn(0.08f, 0.72f)
                }
                is DrawingLayer -> return@firstOrNull false
            }
            val dx = (normX - layer.x) * aspect
            val dy = normY - layer.y
            val rad = -Math.toRadians(layer.rotationDeg.toDouble())
            val cosR = kotlin.math.cos(rad).toFloat()
            val sinR = kotlin.math.sin(rad).toFloat()
            val localX = (dx * cosR - dy * sinR) / aspect
            val localY = dx * sinR + dy * cosR
            kotlin.math.abs(localX) <= halfW && kotlin.math.abs(localY) <= halfH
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

    fun resetCrop(restoredAspectRatio: Float? = null) {
        commitMutation { doc ->
            val (nextW, nextH) = if (restoredAspectRatio != null && restoredAspectRatio > 0.1f) {
                computeCroppedCanvasSize(doc, restoredAspectRatio)
            } else {
                val preset = CanvasPresets.all.firstOrNull { it.id == doc.canvasPresetId }
                if (preset != null) preset.widthPx to preset.heightPx else doc.canvasWidthPx to doc.canvasHeightPx
            }
            doc.copy(
                canvasWidthPx = nextW,
                canvasHeightPx = nextH,
                baseAdjustments = doc.baseAdjustments.copy(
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
        val current = _uiState.value
        val hasBasePhoto = !current.document.baseImagePath.isNullOrBlank() ||
            !current.document.baseDrawableName.isNullOrBlank()
        val smartTargetId = if (active && !hasBasePhoto) {
            current.selectedImageOverlayLayer?.id
        } else {
            null
        }
        _uiState.value = current.copy(
            isCropModeActive = active,
            cropTargetLayerId = smartTargetId,
            isComparingOriginal = if (active) false else current.isComparingOriginal
        )
    }

    fun startOverlayCrop(layerId: String) {
        _uiState.value = _uiState.value.copy(
            selectedLayerId = layerId,
            activeTool = "PHOTO",
            isCropModeActive = true,
            cropTargetLayerId = layerId,
            isComparingOriginal = false
        )
    }

    fun commitOverlayCrop(layerId: String, left: Float, top: Float, right: Float, bottom: Float, exitCropMode: Boolean = true) {
        val safe = com.example.core.rendering.CropGeometry.clampRect(
            com.example.core.rendering.NormalizedCropRect(left, top, right, bottom)
        )
        commitMutation(recordUndo = true) { doc ->
            doc.copy(
                layers = doc.layers.map { l ->
                    if (l.id == layerId && l is ImageOverlayLayer) {
                        val prevWidth = (l.cropRight - l.cropLeft).coerceAtLeast(0.05f)
                        val scaledWidthFraction = (l.widthFraction * (safe.width / prevWidth)).coerceIn(0.08f, 1.4f)
                        l.copy(
                            widthFraction = scaledWidthFraction,
                            cropLeft = safe.left,
                            cropTop = safe.top,
                            cropRight = safe.right,
                            cropBottom = safe.bottom
                        )
                    } else l
                }
            )
        }
        if (exitCropMode) {
            _uiState.value = _uiState.value.copy(
                isCropModeActive = false,
                cropTargetLayerId = null,
                statusMessage = "Overlay cropped (${(safe.width * 100).toInt()}% × ${(safe.height * 100).toInt()}%)"
            )
        }
    }

    fun resetOverlayCrop(layerId: String) {
        commitOverlayCrop(layerId, 0f, 0f, 1f, 1f, exitCropMode = false)
    }

    fun alignSelectedLayer(normX: Float? = null, normY: Float? = null) {
        val selId = _uiState.value.selectedLayerId ?: return
        commitMutation(recordUndo = true) { doc ->
            doc.copy(
                layers = doc.layers.map { l ->
                    if (l.id == selId && !l.isLocked) {
                        l.withTransform(x = normX ?: l.x, y = normY ?: l.y)
                    } else l
                }
            )
        }
    }

    fun setCropEdges(left: Float, top: Float, right: Float, bottom: Float, recordUndo: Boolean = false) {
        val safe = com.example.core.rendering.CropGeometry.clampRect(
            com.example.core.rendering.NormalizedCropRect(left, top, right, bottom)
        )
        commitMutation(recordUndo = recordUndo) {
            it.copy(
                baseAdjustments = it.baseAdjustments.copy(
                    cropLeft = safe.left,
                    cropTop = safe.top,
                    cropRight = safe.right,
                    cropBottom = safe.bottom
                )
            )
        }
    }

    fun commitCropEdges(
        left: Float,
        top: Float,
        right: Float,
        bottom: Float,
        exitCropMode: Boolean = true,
        targetAspectRatio: Float? = null
    ) {
        val safe = com.example.core.rendering.CropGeometry.clampRect(
            com.example.core.rendering.NormalizedCropRect(left, top, right, bottom)
        )
        commitMutation(recordUndo = true) { doc ->
            val (nextW, nextH) = if (targetAspectRatio != null && targetAspectRatio > 0.1f) {
                computeCroppedCanvasSize(doc, targetAspectRatio)
            } else {
                doc.canvasWidthPx to doc.canvasHeightPx
            }
            doc.copy(
                canvasWidthPx = nextW,
                canvasHeightPx = nextH,
                baseAdjustments = doc.baseAdjustments.copy(
                    cropLeft = safe.left,
                    cropTop = safe.top,
                    cropRight = safe.right,
                    cropBottom = safe.bottom
                )
            )
        }
        if (exitCropMode) {
            val docNow = _uiState.value.document
            _uiState.value = _uiState.value.copy(
                isCropModeActive = false,
                statusMessage = "Cropped to ${docNow.canvasWidthPx}×${docNow.canvasHeightPx}"
            )
        }
    }

    private fun computeCroppedCanvasSize(doc: ImageProjectDocument, contentAspectRatio: Float): Pair<Int, Int> {
        val clampedContentRatio = contentAspectRatio.coerceIn(0.35f, 3.0f)
        val headerFrac = doc.headerBarHeightFraction.coerceIn(0f, 0.34f)
        val effCanvasAspect = (clampedContentRatio * (1f - headerFrac)).coerceIn(0.3f, 3.0f)
        val longSide = maxOf(doc.canvasWidthPx, doc.canvasHeightPx).coerceIn(720, 2048)
        val rawW: Int
        val rawH: Int
        if (effCanvasAspect >= 1f) {
            rawW = longSide
            rawH = kotlin.math.round(longSide / effCanvasAspect).toInt()
        } else {
            rawH = longSide
            rawW = kotlin.math.round(longSide * effCanvasAspect).toInt()
        }
        val evenW = (rawW.coerceIn(256, 2048) and -2).coerceAtLeast(256)
        val evenH = (rawH.coerceIn(256, 2048) and -2).coerceAtLeast(256)
        return evenW to evenH
    }

    fun applyCropPreset(shape: CropMaskShape) {
        commitMutation { doc ->
            val adj = doc.baseAdjustments
            when (shape) {
                CropMaskShape.NONE, CropMaskShape.CIRCLE, CropMaskShape.ROUNDED -> {
                    doc.copy(baseAdjustments = adj.copy(cropMaskShape = shape))
                }
                CropMaskShape.SQUARE, CropMaskShape.PORTRAIT_4_5, CropMaskShape.LANDSCAPE_16_9 -> {
                    val nextPreset = when (shape) {
                        CropMaskShape.SQUARE -> CanvasPresets.INSTAGRAM_SQUARE
                        CropMaskShape.PORTRAIT_4_5 -> CanvasPresets.INSTAGRAM_PORTRAIT
                        else -> CanvasPresets.YOUTUBE_THUMBNAIL
                    }
                    doc.copy(
                        canvasPresetId = nextPreset.id,
                        canvasWidthPx = nextPreset.widthPx,
                        canvasHeightPx = nextPreset.heightPx,
                        baseAdjustments = adj.copy(cropMaskShape = shape)
                    )
                }
            }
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
        val order = com.example.domain.model.SafeAreaPreset.entries
        val current = _uiState.value.document.safeAreaPreset
        val nextIdx = (order.indexOf(current) + 1) % order.size
        val next = order[nextIdx]
        setSafeAreaPreset(next)
    }

    fun setSafeAreaPreset(preset: com.example.domain.model.SafeAreaPreset) {
        commitMutation(recordUndo = false) {
            it.copy(
                safeAreaPreset = preset,
                showSafeArea = preset != com.example.domain.model.SafeAreaPreset.NONE
            )
        }
        _uiState.value = _uiState.value.copy(
            statusMessage = if (preset == com.example.domain.model.SafeAreaPreset.NONE) "Safe-zone guide Off" else "Safe-zone guide: ${preset.label}"
        )
    }

    fun setGridMode(mode: CompositionGridMode) {
        _uiState.value = _uiState.value.copy(gridMode = mode)
    }

    fun toggleSnapEnabled() {
        val next = !_uiState.value.snapEnabled
        _uiState.value = _uiState.value.copy(
            snapEnabled = next,
            statusMessage = if (next) "Magnetic Snap ON" else "Magnetic Snap OFF"
        )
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

    fun clearBasePhotoToColor(
        style: BackgroundStyle = BackgroundStyle.SOLID,
        startHex: Long? = null,
        endHex: Long? = null
    ) {
        commitMutation { doc ->
            doc.copy(
                baseImagePath = null,
                baseDrawableName = null,
                basePanelSplitColors = emptyList(),
                backgroundStyle = style,
                backgroundColorHex = startHex ?: doc.backgroundColorHex,
                backgroundEndColorHex = endHex ?: doc.backgroundEndColorHex,
                baseAdjustments = doc.baseAdjustments.copy(
                    cropLeft = 0f,
                    cropTop = 0f,
                    cropRight = 1f,
                    cropBottom = 1f,
                    rotationQuarterTurns = 0,
                    flipHorizontal = false,
                    flipVertical = false,
                    cropMaskShape = CropMaskShape.NONE
                )
            )
        }
        _uiState.value = _uiState.value.copy(
            isCropModeActive = false,
            cropTargetLayerId = null,
            statusMessage = when (style) {
                BackgroundStyle.CHECKERBOARD -> "Empty transparent background"
                BackgroundStyle.SOLID -> "Empty solid color background"
                else -> "Empty gradient background"
            }
        )
    }

    fun updateCanvasFrame(
        frameWidthPx: Float? = null,
        frameColorHex: Long? = null,
        headerBarHeightFraction: Float? = null,
        headerBarColorHex: Long? = null,
        recordUndo: Boolean = false
    ) {
        commitMutation(recordUndo = recordUndo) { doc ->
            doc.copy(
                frameWidthPx = frameWidthPx?.coerceIn(0f, 64f) ?: doc.frameWidthPx,
                frameColorHex = frameColorHex ?: doc.frameColorHex,
                headerBarHeightFraction = headerBarHeightFraction?.coerceIn(0f, 0.34f) ?: doc.headerBarHeightFraction,
                headerBarColorHex = headerBarColorHex ?: doc.headerBarColorHex
            )
        }
    }

    fun applyClassicCaptionBar(barColorHex: Long?, heightFraction: Float = 0.20f) {
        if (barColorHex == null) {
            updateCanvasFrame(headerBarHeightFraction = 0f, recordUndo = true)
            return
        }
        val currentDoc = _uiState.value.document
        val nextHeight = if (currentDoc.headerBarHeightFraction > 0.02f) currentDoc.headerBarHeightFraction else heightFraction
        commitMutation(recordUndo = true) { doc ->
            val updatedLayers = if (doc.layers.none { it is TextLayer }) {
                val luminance = (0.299 * ((barColorHex shr 16) and 0xFF) +
                    0.587 * ((barColorHex shr 8) and 0xFF) +
                    0.114 * (barColorHex and 0xFF))
                val autoTextColor = if (luminance > 150) 0xFF111520L else 0xFFFFFFFFL
                doc.layers + TextLayer(
                    name = "Top Caption",
                    text = "WHEN THE CODE COMPILES",
                    x = 0.5f,
                    y = (nextHeight * 0.5f).coerceIn(0.06f, 0.18f),
                    fontSizePx = 56f,
                    textColorHex = autoTextColor,
                    strokeWidthPx = 0f,
                    shadowEnabled = false
                )
            } else doc.layers
            doc.copy(
                headerBarHeightFraction = nextHeight,
                headerBarColorHex = barColorHex,
                layers = updatedLayers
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

    fun selectPhotoSlot(slotId: String?) {
        _uiState.value = _uiState.value.copy(selectedSlotId = slotId)
    }

    fun photoSlotAt(normX: Float, normY: Float): TemplatePhotoSlot? {
        return _uiState.value.document.photoSlots.asReversed().firstOrNull { slot ->
            normX in slot.left..slot.right && normY in slot.top..slot.bottom
        }
    }

    fun fillPhotoSlotFromUri(slotId: String, uri: Uri) {
        viewModelScope.launch {
            runCatching {
                val (file, _) = mediaFileManager.copyUriToPrivateStorage(uri, defaultExtension = "jpg")
                setPhotoSlotImagePath(slotId, file.absolutePath)
            }.onFailure {
                _uiState.value = _uiState.value.copy(statusMessage = "Failed to load photo into slot")
            }
        }
    }

    fun setPhotoSlotImagePath(slotId: String, path: String) {
        commitMutation { doc ->
            doc.copy(
                photoSlots = doc.photoSlots.map { slot ->
                    if (slot.id == slotId) slot.copy(imagePath = path, zoom = 1f, panX = 0f, panY = 0f) else slot
                }
            )
        }
        val label = _uiState.value.document.photoSlots.find { it.id == slotId }?.label ?: "slot"
        _uiState.value = _uiState.value.copy(
            selectedSlotId = slotId,
            activeTool = "PHOTO",
            statusMessage = "Added photo to $label"
        )
    }

    fun clearPhotoSlot(slotId: String) {
        commitMutation { doc ->
            doc.copy(
                photoSlots = doc.photoSlots.map { slot ->
                    if (slot.id == slotId) slot.copy(imagePath = null, zoom = 1f, panX = 0f, panY = 0f) else slot
                }
            )
        }
    }

    fun updatePhotoSlotTransform(
        slotId: String,
        zoom: Float? = null,
        panX: Float? = null,
        panY: Float? = null,
        recordUndo: Boolean = false
    ) {
        commitMutation(recordUndo = recordUndo) { doc ->
            doc.copy(
                photoSlots = doc.photoSlots.map { slot ->
                    if (slot.id == slotId) {
                        slot.copy(
                            zoom = (zoom ?: slot.zoom).coerceIn(1f, 4f),
                            panX = (panX ?: slot.panX).coerceIn(-1f, 1f),
                            panY = (panY ?: slot.panY).coerceIn(-1f, 1f)
                        )
                    } else slot
                }
            )
        }
    }

    fun swapPhotoSlots(idA: String, idB: String) {
        if (idA == idB) return
        commitMutation { doc ->
            val slotA = doc.photoSlots.find { it.id == idA } ?: return@commitMutation doc
            val slotB = doc.photoSlots.find { it.id == idB } ?: return@commitMutation doc
            doc.copy(
                photoSlots = doc.photoSlots.map { slot ->
                    when (slot.id) {
                        idA -> slot.copy(imagePath = slotB.imagePath, zoom = slotB.zoom, panX = slotB.panX, panY = slotB.panY)
                        idB -> slot.copy(imagePath = slotA.imagePath, zoom = slotA.zoom, panX = slotA.panX, panY = slotA.panY)
                        else -> slot
                    }
                }
            )
        }
        _uiState.value = _uiState.value.copy(selectedSlotId = idB, statusMessage = "Swapped slot photos")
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

    fun autoEnhanceBasePhoto() {
        val doc = _uiState.value.document
        val hasBase = !doc.baseImagePath.isNullOrBlank() || !doc.baseDrawableName.isNullOrBlank()
        if (!hasBase) {
            _uiState.value = _uiState.value.copy(statusMessage = "Add a base photo first to Auto Enhance")
            return
        }
        viewModelScope.launch(Dispatchers.Default) {
            val sample = renderEngine.renderUncroppedBaseForCrop(doc.copy(baseAdjustments = com.example.domain.model.ImageAdjustments()), maxDimensionPx = 256)
            if (sample == null) {
                kotlinx.coroutines.withContext(Dispatchers.Main) {
                    _uiState.value = _uiState.value.copy(statusMessage = "Could not analyze photo")
                }
                return@launch
            }
            val enhanced = com.example.core.rendering.AutoEnhanceEngine.analyze(sample, doc.baseAdjustments)
            kotlinx.coroutines.withContext(Dispatchers.Main) {
                commitMutation { it.copy(baseAdjustments = enhanced) }
                _uiState.value = _uiState.value.copy(statusMessage = "Auto-enhanced lighting & color")
            }
        }
    }

    fun applyLookPreset(preset: com.example.core.rendering.LookPreset) {
        commitMutation { it.copy(baseAdjustments = preset.applyTo(it.baseAdjustments)) }
        _uiState.value = _uiState.value.copy(statusMessage = "Applied look \"${preset.name}\"")
    }

    fun updatePanelStyle(gapPx: Float? = null, cornerRadiusPx: Float? = null) {
        commitMutation(recordUndo = false) {
            it.copy(
                panelGapPx = (gapPx ?: it.panelGapPx).coerceIn(0f, 48f),
                panelCornerRadiusPx = (cornerRadiusPx ?: it.panelCornerRadiusPx).coerceIn(0f, 64f)
            )
        }
    }

    fun centerSelectedLayerBoth() {
        val id = _uiState.value.selectedLayerId ?: return
        commitMutation { doc ->
            doc.copy(layers = doc.layers.map { if (it.id == id) it.withTransform(x = 0.5f, y = 0.5f) else it })
        }
        _uiState.value = _uiState.value.copy(statusMessage = "Centered layer")
    }

    fun fitSelectedOverlayWidth() {
        val overlay = _uiState.value.selectedImageOverlayLayer ?: return
        updateSelectedImageOverlay(recordUndo = true) {
            it.copy(x = 0.5f, widthFraction = 0.94f, scale = 1f, rotationDeg = 0f)
        }
        _uiState.value = _uiState.value.copy(statusMessage = "Fitted ${overlay.name} to width")
    }

    fun resetSelectedOverlayTransform() {
        val overlay = _uiState.value.selectedImageOverlayLayer ?: return
        updateSelectedImageOverlay(recordUndo = true) {
            it.copy(x = 0.5f, y = 0.5f, scale = 1f, rotationDeg = 0f, skewX = 0f, skewY = 0f)
        }
        _uiState.value = _uiState.value.copy(statusMessage = "Reset ${overlay.name} position")
    }

    fun setOverlayEraseMode(active: Boolean) {
        val hasOverlay = _uiState.value.selectedImageOverlayLayer != null
        _uiState.value = _uiState.value.copy(
            isOverlayEraseMode = active && hasOverlay,
            isEyedropperActive = if (active) false else _uiState.value.isEyedropperActive,
            isCropModeActive = if (active) false else _uiState.value.isCropModeActive,
            statusMessage = if (active && hasOverlay) "Paint over overlay edges to erase" else null
        )
    }

    fun setOverlayEraseIsRestore(restore: Boolean) {
        _uiState.value = _uiState.value.copy(overlayEraseIsRestore = restore)
    }

    fun setOverlayEraseWidth(widthFraction: Float) {
        _uiState.value = _uiState.value.copy(overlayEraseWidth = widthFraction.coerceIn(0.02f, 0.25f))
    }

    fun appendOverlayEraseStroke(layerId: String, stroke: DrawingStroke) {
        commitMutation { doc ->
            doc.copy(
                layers = doc.layers.map { l ->
                    if (l is ImageOverlayLayer && l.id == layerId) {
                        l.copy(eraseStrokes = l.eraseStrokes + stroke)
                    } else l
                }
            )
        }
    }

    fun undoOverlayEraseStroke(layerId: String) {
        commitMutation { doc ->
            doc.copy(
                layers = doc.layers.map { l ->
                    if (l is ImageOverlayLayer && l.id == layerId && l.eraseStrokes.isNotEmpty()) {
                        l.copy(eraseStrokes = l.eraseStrokes.dropLast(1))
                    } else l
                }
            )
        }
    }

    fun clearOverlayEraseStrokes(layerId: String) {
        commitMutation { doc ->
            doc.copy(
                layers = doc.layers.map { l ->
                    if (l is ImageOverlayLayer && l.id == layerId) {
                        l.copy(eraseStrokes = emptyList())
                    } else l
                }
            )
        }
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

    fun addBubblePreset(preset: com.example.data.local.BubblePreset) {
        // Stagger repeated stamps slightly so stacked taps stay easy to grab
        val existingCount = _uiState.value.document.layers.count { it is ShapeLayer }
        val offset = ((existingCount % 4) - 1.5f) * 0.03f
        val layer = preset.toShapeLayer(
            x = (0.5f + offset).coerceIn(0.25f, 0.75f),
            y = (0.42f + offset).coerceIn(0.20f, 0.78f)
        )
        commitMutation { it.copy(layers = it.layers + layer) }
        _uiState.value = _uiState.value.copy(
            selectedLayerId = layer.id,
            activeTool = "SHAPE",
            statusMessage = "Added ${preset.title}"
        )
    }

    fun applyBubblePresetToSelected(preset: com.example.data.local.BubblePreset) {
        if (_uiState.value.selectedShapeLayer == null) {
            addBubblePreset(preset)
            return
        }
        updateSelectedShape(recordUndo = true) { current ->
            current.copy(
                name = preset.title,
                kind = preset.kind,
                fillColorHex = preset.fillColorHex,
                strokeColorHex = preset.strokeColorHex,
                strokeWidthPx = preset.strokeWidthPx,
                labelColorHex = preset.labelColorHex,
                labelFontId = preset.labelFontId,
                tailDir = preset.tailDir,
                widthFraction = preset.widthFraction,
                heightFraction = preset.heightFraction,
                labelText = current.labelText.ifBlank { preset.labelText }
            )
        }
        _uiState.value = _uiState.value.copy(statusMessage = "Applied ${preset.title} style")
    }

    fun addQuickReactionStamp(stickerId: String, name: String) {
        val existingCount = _uiState.value.document.layers.count { it is StickerLayer }
        val offset = ((existingCount % 4) - 1.5f) * 0.035f
        val layer = StickerLayer(
            name = name,
            stickerId = stickerId,
            x = (0.5f + offset).coerceIn(0.22f, 0.78f),
            y = (0.5f + offset).coerceIn(0.22f, 0.78f)
        )
        commitMutation { it.copy(layers = it.layers + layer) }
        _uiState.value = _uiState.value.copy(
            selectedLayerId = layer.id,
            statusMessage = "Added $name stamp"
        )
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

    fun stampWatermarkBadge(config: com.example.core.watermark.WatermarkBadgeConfig) {
        viewModelScope.launch {
            runCatching {
                val outFile = kotlinx.coroutines.withContext(Dispatchers.IO) {
                    val file = java.io.File(mediaFileManager.watermarksDir, "badge_${System.currentTimeMillis()}.png")
                    com.example.core.watermark.WatermarkBadgeRenderer.renderToPngFile(config, file, targetHeightPx = 128)
                }
                val layer = ImageOverlayLayer(
                    name = "Badge ${config.formattedHandle}".take(24),
                    imageUriOrPath = outFile.absolutePath,
                    x = config.anchor.x,
                    y = config.anchor.y,
                    scale = 1f,
                    rotationDeg = config.tiltDeg,
                    opacity = config.opacity,
                    widthFraction = config.layerWidthFraction,
                    cornerRadiusPx = 0f
                )
                commitMutation { it.copy(layers = it.layers + layer) }
                _uiState.value = _uiState.value.copy(
                    selectedLayerId = layer.id,
                    activeTool = "PHOTO",
                    statusMessage = "Stamped badge ${config.formattedHandle}"
                )
            }.onFailure {
                _uiState.value = _uiState.value.copy(statusMessage = "Failed to render watermark badge")
            }
        }
    }

    fun setBrushStyle(style: BrushStyle) {
        _uiState.value = _uiState.value.copy(activeBrushStyle = style, isEyedropperActive = false)
    }

    fun setBrushColor(colorHex: Long) {
        recordRecentColor(colorHex)
        _uiState.value = _uiState.value.copy(activeBrushColorHex = colorHex, isEyedropperActive = false)
    }

    fun recordRecentColor(colorHex: Long) {
        val opaque = (0xFFL shl 24) or (colorHex and 0x00FFFFFFL)
        val rgb = opaque and 0x00FFFFFFL
        val updated = listOf(opaque) + _uiState.value.recentColors.filterNot { (it and 0x00FFFFFFL) == rgb }
        _uiState.value = _uiState.value.copy(recentColors = updated.take(8))
    }

    fun clearRecentColors() {
        if (_uiState.value.recentColors.isEmpty()) return
        _uiState.value = _uiState.value.copy(recentColors = emptyList(), statusMessage = "Recent colors cleared")
    }

    fun setEyedropperActive(active: Boolean, target: EyedropperTarget = EyedropperTarget.BRUSH) {
        _uiState.value = _uiState.value.copy(
            isEyedropperActive = active,
            eyedropperTarget = if (active) target else _uiState.value.eyedropperTarget,
            statusMessage = if (active) "Tap anywhere on canvas to pick color" else null
        )
    }

    fun pickBrushColorFromEyedropper(colorHex: Long) {
        val opaque = (0xFFL shl 24) or (colorHex and 0x00FFFFFFL)
        val target = _uiState.value.eyedropperTarget
        val rgb = opaque and 0x00FFFFFFL
        val updatedRecents = (listOf(opaque) + _uiState.value.recentColors.filterNot { (it and 0x00FFFFFFL) == rgb }).take(8)
        when (target) {
            EyedropperTarget.BRUSH -> {
                _uiState.value = _uiState.value.copy(activeBrushColorHex = opaque)
            }
            EyedropperTarget.TEXT_FILL -> {
                beginGestureUndo()
                updateSelectedText { it.copy(textColorHex = opaque) }
            }
            EyedropperTarget.TEXT_STROKE -> {
                beginGestureUndo()
                updateSelectedText { it.copy(strokeColorHex = opaque) }
            }
            EyedropperTarget.TEXT_BG -> {
                beginGestureUndo()
                val semiBg = (0xCCL shl 24) or rgb
                updateSelectedText { it.copy(backgroundColorHex = semiBg) }
            }
            EyedropperTarget.TEXT_HIGHLIGHT -> {
                beginGestureUndo()
                updateSelectedText { it.copy(highlightColorHex = opaque) }
            }
            EyedropperTarget.TEXT_GRADIENT -> {
                beginGestureUndo()
                updateSelectedText { it.copy(gradientEndColorHex = opaque) }
            }
            EyedropperTarget.TEXT_3D -> {
                beginGestureUndo()
                updateSelectedText { it.copy(depth3dColorHex = opaque) }
            }
            EyedropperTarget.TEXT_SHADOW -> {
                beginGestureUndo()
                updateSelectedText { it.copy(shadowColorHex = (0xDDL shl 24) or rgb) }
            }
            EyedropperTarget.TEXT_INNER_SHADOW -> {
                beginGestureUndo()
                updateSelectedText { it.copy(innerShadowColorHex = (0xDDL shl 24) or rgb) }
            }
            EyedropperTarget.SHAPE_FILL -> {
                updateSelectedShape(recordUndo = true) { it.copy(fillColorHex = opaque) }
            }
            EyedropperTarget.SHAPE_STROKE -> {
                updateSelectedShape(recordUndo = true) { it.copy(strokeColorHex = opaque) }
            }
            EyedropperTarget.SHAPE_LABEL -> {
                updateSelectedShape(recordUndo = true) { it.copy(labelColorHex = opaque) }
            }
            EyedropperTarget.OVERLAY_SHADOW -> {
                updateSelectedImageOverlay(recordUndo = true) { it.copy(shadowColorHex = (0xAAL shl 24) or rgb) }
            }
            EyedropperTarget.OVERLAY_OUTLINE -> {
                updateSelectedImageOverlay(recordUndo = true) { it.copy(outlineColorHex = opaque) }
            }
            EyedropperTarget.OVERLAY_BORDER -> {
                updateSelectedImageOverlay(recordUndo = true) { it.copy(borderColorHex = opaque) }
            }
            EyedropperTarget.SCRIM -> {
                beginGestureUndo()
                updateAdjustments { it.copy(scrimColorHex = opaque) }
            }
            EyedropperTarget.BG_START -> {
                val doc = _uiState.value.document
                setBackground(doc.backgroundStyle, opaque, doc.backgroundEndColorHex)
            }
            EyedropperTarget.BG_END -> {
                val doc = _uiState.value.document
                setBackground(doc.backgroundStyle, doc.backgroundColorHex, opaque)
            }
            EyedropperTarget.HEADER_BAR -> {
                updateCanvasFrame(headerBarColorHex = opaque, recordUndo = true)
            }
            EyedropperTarget.FRAME_COLOR -> {
                updateCanvasFrame(frameColorHex = opaque, recordUndo = true)
            }
        }
        _uiState.value = _uiState.value.copy(
            recentColors = updatedRecents,
            isEyedropperActive = false,
            eyedropperTarget = EyedropperTarget.BRUSH,
            statusMessage = String.format("Picked #%06X", rgb)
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
            doc.copy(layers = doc.layers.map { l -> if (l.id == selId && l is TextLayer && !l.isLocked) transform(l) else l })
        }
    }

    fun updateSelectedImageOverlay(recordUndo: Boolean = false, transform: (ImageOverlayLayer) -> ImageOverlayLayer) {
        val selId = _uiState.value.selectedLayerId ?: return
        commitMutation(recordUndo = recordUndo) { doc ->
            doc.copy(layers = doc.layers.map { l -> if (l.id == selId && l is ImageOverlayLayer && !l.isLocked) transform(l) else l })
        }
    }

    fun updateTextMaxWidthLive(layerId: String, maxWidthFraction: Float) {
        val clamped = maxWidthFraction.coerceIn(0.18f, 0.98f)
        commitMutation(recordUndo = false) { doc ->
            doc.copy(layers = doc.layers.map { l -> if (l.id == layerId && l is TextLayer && !l.isLocked) l.copy(maxWidthFraction = clamped) else l })
        }
    }

    fun updateOverlayWidthLive(layerId: String, widthFraction: Float) {
        val clamped = widthFraction.coerceIn(0.10f, 1.45f)
        commitMutation(recordUndo = false) { doc ->
            doc.copy(layers = doc.layers.map { l -> if (l.id == layerId && l is ImageOverlayLayer && !l.isLocked) l.copy(widthFraction = clamped) else l })
        }
    }

    fun updateShapeSizeLive(layerId: String, widthFraction: Float, heightFraction: Float) {
        val clampedW = widthFraction.coerceIn(0.10f, 0.98f)
        val clampedH = heightFraction.coerceIn(0.06f, 0.92f)
        commitMutation(recordUndo = false) { doc ->
            doc.copy(layers = doc.layers.map { l -> if (l.id == layerId && l is ShapeLayer && !l.isLocked) l.copy(widthFraction = clampedW, heightFraction = clampedH) else l })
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
        val groupId = sel.groupId
        commitMutation(recordUndo = true) { doc ->
            doc.copy(
                layers = doc.layers.map { l ->
                    val shouldMove = (l.id == sel.id) || (groupId != null && l.groupId == groupId)
                    if (shouldMove && !l.isLocked) l.withTransform(x = l.x + dxFraction, y = l.y + dyFraction) else l
                }
            )
        }
    }

    fun alignSelectedLayerToCanvas(targetX: Float? = null, targetY: Float? = null) {
        val sel = _uiState.value.selectedLayer ?: return
        if (sel.isLocked) return
        commitMutation(recordUndo = true) { doc ->
            doc.copy(
                layers = doc.layers.map { l ->
                    if (l.id == sel.id) {
                        l.withTransform(
                            x = targetX ?: l.x,
                            y = targetY ?: l.y
                        )
                    } else l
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

    /** Commit a completed drag/pinch/rotate gesture in a single undoable mutation (moves group siblings together). */
    fun commitLayerGestureTransform(
        layerId: String,
        dxFraction: Float,
        dyFraction: Float,
        scaleFactor: Float,
        rotationDelta: Float,
        recordUndo: Boolean = true
    ) {
        if (dxFraction == 0f && dyFraction == 0f && scaleFactor == 1f && rotationDelta == 0f) return
        commitMutation(recordUndo = recordUndo) { doc ->
            val anchor = doc.layers.find { it.id == layerId } ?: return@commitMutation doc
            val groupId = anchor.groupId
            val targetIds = if (groupId != null) {
                doc.layers.filter { it.groupId == groupId && !it.isLocked }.map { it.id }.toSet()
            } else {
                setOf(layerId)
            }
            doc.copy(
                layers = doc.layers.map { l ->
                    if (l.id in targetIds && !l.isLocked) {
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

    fun toggleMultiSelectLayer(layerId: String) {
        _uiState.update { cur ->
            val next = if (layerId in cur.selectedLayerIds) cur.selectedLayerIds - layerId else cur.selectedLayerIds + layerId
            cur.copy(selectedLayerIds = next, selectedLayerId = layerId)
        }
    }

    fun clearMultiSelect() {
        _uiState.update { it.copy(selectedLayerIds = emptySet()) }
    }

    fun groupSelectedLayers() {
        val state = _uiState.value
        val candidateIds = state.selectedLayerIds.filter { id -> state.document.layers.any { it.id == id } }.toSet()
        if (candidateIds.size < 2) {
            _uiState.update { it.copy(statusMessage = "Select 2 or more layers to group") }
            return
        }
        val newGroupId = com.example.core.common.newId("grp")
        commitMutation(recordUndo = true) { doc ->
            doc.copy(layers = doc.layers.map { l -> if (l.id in candidateIds) l.withGroup(newGroupId) else l })
        }
        _uiState.update { it.copy(selectedLayerIds = emptySet(), statusMessage = "Grouped ${candidateIds.size} layers") }
    }

    fun ungroupSelectedLayers() {
        val state = _uiState.value
        val targetGroupIds = buildSet {
            state.selectedLayer?.groupId?.let { add(it) }
            state.document.layers.filter { it.id in state.selectedLayerIds }.mapNotNull { it.groupId }.forEach { add(it) }
        }
        if (targetGroupIds.isEmpty()) return
        commitMutation(recordUndo = true) { doc ->
            doc.copy(layers = doc.layers.map { l -> if (l.groupId in targetGroupIds) l.withGroup(null) else l })
        }
        _uiState.update { it.copy(selectedLayerIds = emptySet(), statusMessage = "Ungrouped layers") }
    }

    fun setCloneStampMode(active: Boolean) {
        _uiState.update {
            it.copy(
                isCloneStampMode = active,
                isOverlayEraseMode = if (active) false else it.isOverlayEraseMode,
                isEyedropperActive = if (active) false else it.isEyedropperActive,
                statusMessage = if (active) {
                    if (it.cloneSourceXNorm == null) "Tap the photo to set Clone source point"
                    else "Drag on the photo to paint cloned pixels"
                } else null
            )
        }
    }

    fun setCloneSourcePoint(normX: Float, normY: Float) {
        _uiState.update {
            it.copy(
                cloneSourceXNorm = normX.coerceIn(0f, 1f),
                cloneSourceYNorm = normY.coerceIn(0f, 1f),
                statusMessage = "Source set • Now drag to clone"
            )
        }
    }

    fun setCloneParams(
        radiusFraction: Float? = null,
        hardness: Float? = null,
        opacity: Float? = null
    ) {
        _uiState.update { cur ->
            cur.copy(
                cloneRadiusFraction = radiusFraction?.coerceIn(0.015f, 0.25f) ?: cur.cloneRadiusFraction,
                cloneHardness = hardness?.coerceIn(0f, 1f) ?: cur.cloneHardness,
                cloneOpacity = opacity?.coerceIn(0.1f, 1f) ?: cur.cloneOpacity
            )
        }
    }

    fun applyCloneStroke(pointsNorm: List<Pair<Float, Float>>) {
        val state = _uiState.value
        val srcX = state.cloneSourceXNorm ?: return
        val srcY = state.cloneSourceYNorm ?: return
        val basePath = state.document.baseImagePath ?: run {
            _uiState.update { it.copy(statusMessage = "Import a base photo to use Clone Stamp") }
            return
        }
        if (pointsNorm.isEmpty()) return
        val params = com.example.core.rendering.CloneStampEngine.CloneParams(
            sourceXNorm = srcX,
            sourceYNorm = srcY,
            radiusFraction = state.cloneRadiusFraction,
            hardness = state.cloneHardness,
            opacity = state.cloneOpacity
        )
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                val baseBmp = android.graphics.BitmapFactory.decodeFile(basePath)
                    ?: error("Base photo could not be decoded")
                val stamped = com.example.core.rendering.CloneStampEngine.applyCloneStroke(baseBmp, pointsNorm, params)
                baseBmp.recycle()
                val outFile = java.io.File(mediaFileManager.importsDir, "clone_${System.currentTimeMillis()}.png")
                java.io.FileOutputStream(outFile).use { stream ->
                    stamped.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, stream)
                }
                stamped.recycle()
                commitMutation(recordUndo = true) { doc ->
                    doc.copy(baseImagePath = outFile.absolutePath)
                }
                _uiState.update { it.copy(statusMessage = "Clone stroke applied (Undo available)") }
            }.onFailure {
                _uiState.update { it.copy(statusMessage = "Clone stamp failed") }
            }
        }
    }

    fun addCustomStickerFromPath(filePath: String, displayName: String) {
        addImageOverlayFromPath(filePath, displayName.ifBlank { "Custom Sticker" })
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

    fun bringLayerToFront(layerId: String) {
        commitMutation { doc ->
            val target = doc.layers.find { it.id == layerId } ?: return@commitMutation doc
            if (doc.layers.lastOrNull()?.id == layerId) return@commitMutation doc
            doc.copy(layers = doc.layers.filterNot { it.id == layerId } + target)
        }
    }

    fun sendLayerToBack(layerId: String) {
        commitMutation { doc ->
            val target = doc.layers.find { it.id == layerId } ?: return@commitMutation doc
            if (doc.layers.firstOrNull()?.id == layerId) return@commitMutation doc
            doc.copy(layers = listOf(target) + doc.layers.filterNot { it.id == layerId })
        }
    }

    fun showAllLayers() {
        if (_uiState.value.document.layers.all { it.isVisible }) return
        commitMutation { doc ->
            doc.copy(layers = doc.layers.map { if (it.isVisible) it else it.withVisibility(true) })
        }
        _uiState.value = _uiState.value.copy(statusMessage = "All layers visible")
    }

    fun lockAllLayers(locked: Boolean) {
        if (_uiState.value.document.layers.all { it.isLocked == locked }) return
        commitMutation { doc ->
            doc.copy(layers = doc.layers.map { if (it.isLocked == locked) it else it.withLock(locked) })
        }
        _uiState.value = _uiState.value.copy(statusMessage = if (locked) "All layers locked" else "All layers unlocked")
    }

    fun deleteHiddenLayers() {
        val hiddenCount = _uiState.value.document.layers.count { !it.isVisible }
        if (hiddenCount == 0) return
        commitMutation { doc ->
            doc.copy(layers = doc.layers.filter { it.isVisible })
        }
        val selId = _uiState.value.selectedLayerId
        if (selId != null && _uiState.value.document.layers.none { it.id == selId }) {
            _uiState.value = _uiState.value.copy(selectedLayerId = _uiState.value.document.layers.lastOrNull()?.id)
        }
        _uiState.value = _uiState.value.copy(statusMessage = "Removed $hiddenCount hidden layer(s)")
    }

    fun renameLayer(layerId: String, newName: String) {
        val cleaned = newName.trim()
        if (cleaned.isEmpty()) return
        commitMutation(recordUndo = true) { doc ->
            doc.copy(layers = doc.layers.map { if (it.id == layerId) it.withName(cleaned) else it })
        }
        _uiState.value = _uiState.value.copy(statusMessage = "Renamed layer to \"$cleaned\"")
    }

    fun flattenVisibleLayers(customFonts: List<AppFont> = emptyList()) {
        val doc = _uiState.value.document
        val visibleLayers = doc.layers.filter { it.isVisible }
        if (visibleLayers.size < 2) {
            _uiState.value = _uiState.value.copy(statusMessage = "Need at least 2 visible layers to merge")
            return
        }
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                val maxW = doc.canvasWidthPx.coerceIn(256, 1440)
                val maxH = doc.canvasHeightPx.coerceIn(256, 1440)
                val mergedBmp = renderEngine.renderVisibleLayersToBitmap(doc, maxW, maxH, customFonts)
                val outFile = java.io.File(mediaFileManager.importsDir, "merged_layer_${System.currentTimeMillis()}.png")
                java.io.FileOutputStream(outFile).use { stream ->
                    mergedBmp.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, stream)
                }
                mergedBmp.recycle()
                val mergedLayer = ImageOverlayLayer(
                    name = "Merged (${visibleLayers.size})",
                    imageUriOrPath = outFile.absolutePath,
                    x = 0.5f,
                    y = 0.5f,
                    scale = 1f,
                    rotationDeg = 0f,
                    opacity = 1f,
                    widthFraction = 1f,
                    cornerRadiusPx = 0f
                )
                commitMutation(recordUndo = true) { cur ->
                    val hidden = cur.layers.filterNot { it.isVisible }
                    cur.copy(layers = hidden + mergedLayer)
                }
                _uiState.update { cur ->
                    cur.copy(
                        selectedLayerId = mergedLayer.id,
                        statusMessage = "Merged ${visibleLayers.size} visible layers (Undo available)"
                    )
                }
            }.onFailure {
                _uiState.update { cur -> cur.copy(statusMessage = "Could not flatten layers") }
            }
        }
    }

    fun copySelectedTextStyle() {
        val layer = _uiState.value.selectedTextLayer ?: return
        val preset = com.example.core.typography.TextStylePreset.fromLayer("Copied", layer)
        _uiState.value = _uiState.value.copy(
            copiedTextStyle = preset,
            statusMessage = "Copied style from \"${layer.name.take(14)}\""
        )
    }

    fun pasteTextStyleToSelected() {
        val preset = _uiState.value.copiedTextStyle ?: return
        val target = _uiState.value.selectedTextLayer ?: return
        commitMutation { doc ->
            doc.copy(layers = doc.layers.map { if (it.id == target.id) preset.applyTo(target) else it })
        }
        _uiState.value = _uiState.value.copy(statusMessage = "Pasted style to \"${target.name.take(14)}\"")
    }

    fun copySelectedShapeStyle() {
        val layer = _uiState.value.selectedShapeLayer ?: return
        val preset = ShapeStylePreset(
            fillColorHex = layer.fillColorHex,
            strokeColorHex = layer.strokeColorHex,
            strokeWidthPx = layer.strokeWidthPx,
            labelColorHex = layer.labelColorHex,
            labelFontId = layer.labelFontId,
            opacity = layer.opacity
        )
        _uiState.value = _uiState.value.copy(
            copiedShapeStyle = preset,
            statusMessage = "Copied shape style from \"${layer.name.take(14)}\""
        )
    }

    fun pasteShapeStyleToSelected() {
        val preset = _uiState.value.copiedShapeStyle ?: return
        val target = _uiState.value.selectedShapeLayer ?: return
        if (target.isLocked) return
        commitMutation { doc ->
            doc.copy(
                layers = doc.layers.map {
                    if (it.id == target.id) {
                        target.copy(
                            fillColorHex = preset.fillColorHex,
                            strokeColorHex = preset.strokeColorHex,
                            strokeWidthPx = preset.strokeWidthPx,
                            labelColorHex = preset.labelColorHex,
                            labelFontId = preset.labelFontId,
                            opacity = preset.opacity
                        )
                    } else it
                }
            )
        }
        _uiState.value = _uiState.value.copy(statusMessage = "Pasted shape style to \"${target.name.take(14)}\"")
    }

    fun setLayerAlignment(align: TextAlignMode) {
        updateSelectedText { it.copy(alignment = align) }
    }

    fun saveProjectNow(customFonts: List<AppFont> = emptyList()) {
        autosaveJob?.cancel()
        val doc = _uiState.value.document
        viewModelScope.launch(Dispatchers.IO) {
            val saved = runCatching {
                val thumb = renderEngine.renderDocumentToBitmap(doc, 360, 360, customFonts, null, false)
                val thumbPath = mediaFileManager.saveThumbnail(doc.projectId, thumb)
                thumb.recycle()
                projectRepository.saveImageProject(doc, thumbPath, isAutosave = false)
            }.isSuccess
            kotlinx.coroutines.withContext(Dispatchers.Main) {
                _uiState.update { cur ->
                    if (cur.document.projectId == doc.projectId) {
                        cur.copy(
                            isSaved = saved,
                            statusMessage = if (saved) "Project saved locally" else "Could not save project"
                        )
                    } else {
                        cur.copy(statusMessage = if (saved) "Project saved locally" else "Could not save project")
                    }
                }
            }
        }
    }

    fun saveAsPersonalTemplate(customTitle: String? = null, category: TemplateCategory = TemplateCategory.SOCIAL_MEDIA) {
        val doc = _uiState.value.document
        val finalTitle = customTitle?.trim()?.takeIf { it.isNotEmpty() } ?: doc.title
        viewModelScope.launch(Dispatchers.IO) {
            val ok = runCatching {
                templateRepository.savePersonalTemplate(finalTitle, category, doc.copy(title = finalTitle))
            }.isSuccess
            kotlinx.coroutines.withContext(Dispatchers.Main) {
                _uiState.update { cur ->
                    cur.copy(
                        statusMessage = if (ok) "Saved \"$finalTitle\" to My Templates" else "Could not save template"
                    )
                }
            }
        }
    }

    fun exportImage(config: ImageExportConfig, customFonts: List<AppFont>) {
        if (_uiState.value.exportState is ExportState.Running) return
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
                _uiState.update { cur ->
                    cur.copy(
                        exportState = ExportState.Success(
                            outputPath = outFile.absolutePath,
                            contentUri = galleryUri,
                            fileSizeBytes = size,
                            mimeType = config.format.mimeType,
                            formatLabel = config.format.label,
                            resolutionLabel = "${doc.canvasWidthPx}×${doc.canvasHeightPx}"
                        )
                    )
                }
            }.onFailure { err ->
                val message = when (err) {
                    is OutOfMemoryError -> "Not enough memory to export at this resolution. Lower canvas size or merge layers and retry."
                    else -> err.localizedMessage ?: "Export failed"
                }
                _uiState.update { cur ->
                    cur.copy(exportState = ExportState.Error(message))
                }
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
        if (_uiState.value.exportState is ExportState.Running) return
        val doc = _uiState.value.document
        _uiState.update { it.copy(exportState = ExportState.Running(8, "Preparing ${format.label}...")) }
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
                    _uiState.update { cur -> cur.copy(exportState = ExportState.Running(pct, stage)) }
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
                _uiState.update { cur ->
                    cur.copy(
                        exportState = ExportState.Success(
                            outputPath = outFile.absolutePath,
                            contentUri = galleryUri,
                            fileSizeBytes = size,
                            mimeType = format.mimeType,
                            formatLabel = format.label,
                            resolutionLabel = resLabel
                        )
                    )
                }
            }.onFailure { err ->
                _uiState.update { cur ->
                    cur.copy(
                        exportState = ExportState.Error(err.localizedMessage ?: "Animated export failed")
                    )
                }
            }
        }
    }

    fun resetExportState() {
        _uiState.update { it.copy(exportState = ExportState.Idle) }
    }

    fun clearStatusMessage() {
        _uiState.update { it.copy(statusMessage = null) }
    }

    private fun scheduleAutosave(doc: ImageProjectDocument) {
        _uiState.update { it.copy(isSaved = false) }
        autosaveJob?.cancel()
        autosaveJob = viewModelScope.launch(Dispatchers.IO) {
            delay(700L)
            val saved = runCatching {
                projectRepository.saveImageProject(doc, isAutosave = true)
                preferences.setLastAutosaveProjectId(doc.projectId)
            }.isSuccess
            _uiState.update { cur ->
                if (cur.document.projectId == doc.projectId) cur.copy(isSaved = saved) else cur
            }
        }
    }
}
