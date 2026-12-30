package com.example.feature.collage

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.common.CanvasPreset
import com.example.core.common.CanvasPresets
import com.example.core.common.UndoRedoStack
import com.example.core.common.newId
import com.example.core.rendering.CollageRenderEngine
import com.example.core.storage.AppPreferences
import com.example.core.storage.MediaFileManager
import com.example.data.local.DialoguePreset
import com.example.domain.model.AppFont
import com.example.domain.model.BackgroundStyle
import com.example.domain.model.CollageCaption
import com.example.domain.model.CollageCell
import com.example.domain.model.CollageFrameStyle
import com.example.domain.model.CollageLayout
import com.example.domain.model.CollageLayoutCatalog
import com.example.domain.model.CollageProjectDocument
import com.example.domain.model.ExportState
import com.example.domain.model.ImageExportConfig
import com.example.domain.model.ImageFilterPreset
import com.example.domain.repository.ExportHistoryRepository
import com.example.domain.repository.ProjectRepository
import java.io.File
import java.io.FileOutputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class CollageUiState(
    val document: CollageProjectDocument = CollageProjectDocument(),
    val selectedCellIndex: Int? = 0,
    val selectedCaptionId: String? = null,
    val swapSourceIndex: Int? = null,
    val activeTool: String = "LAYOUT", // LAYOUT, PHOTOS, TEXT, STYLE, BG
    val canUndo: Boolean = false,
    val canRedo: Boolean = false,
    val exportState: ExportState = ExportState.Idle,
    val statusMessage: String? = null,
    val isSaved: Boolean = true
) {
    val selectedCaption: CollageCaption? get() = document.captions.find { it.id == selectedCaptionId }
}

class CollageViewModel(
    private val projectRepository: ProjectRepository,
    private val exportHistoryRepository: ExportHistoryRepository,
    private val renderEngine: CollageRenderEngine,
    private val mediaFileManager: MediaFileManager,
    private val preferences: AppPreferences
) : ViewModel() {

    private val undoStack = UndoRedoStack<CollageProjectDocument>(maxHistory = 30)
    private var autosaveJob: Job? = null

    private val _uiState = MutableStateFlow(CollageUiState())
    val uiState: StateFlow<CollageUiState> = _uiState.asStateFlow()

    fun newProject(preset: CanvasPreset = CanvasPresets.INSTAGRAM_SQUARE) {
        undoStack.clear()
        val doc = CollageProjectDocument(
            projectId = newId("colproj"),
            title = "Brahmi Collage ${preset.shortLabel}",
            canvasPresetId = preset.id,
            canvasWidthPx = preset.widthPx,
            canvasHeightPx = preset.heightPx,
            layoutId = "c4_grid",
            cells = List(4) { CollageCell() }
        )
        _uiState.value = CollageUiState(document = doc, selectedCellIndex = 0)
    }

    fun loadProject(doc: CollageProjectDocument) {
        undoStack.clear()
        _uiState.value = CollageUiState(document = doc, selectedCellIndex = 0)
    }

    /** Push a single undo snapshot at the start of a drag, pinch, or slider edit. */
    fun beginGestureUndo() {
        undoStack.pushUndoState(_uiState.value.document)
        _uiState.value = _uiState.value.copy(canUndo = undoStack.canUndo, canRedo = undoStack.canRedo)
    }

    private fun commit(recordUndo: Boolean = true, transform: (CollageProjectDocument) -> CollageProjectDocument) {
        val cur = _uiState.value.document
        if (recordUndo) undoStack.pushUndoState(cur)
        val updated = transform(cur)
        _uiState.value = _uiState.value.copy(
            document = updated,
            canUndo = undoStack.canUndo,
            canRedo = undoStack.canRedo
        )
        scheduleAutosave(updated)
    }

    fun undo() {
        val prev = undoStack.undo(_uiState.value.document) ?: return
        _uiState.value = _uiState.value.copy(document = prev, canUndo = undoStack.canUndo, canRedo = undoStack.canRedo)
        scheduleAutosave(prev)
    }

    fun redo() {
        val next = undoStack.redo(_uiState.value.document) ?: return
        _uiState.value = _uiState.value.copy(document = next, canUndo = undoStack.canUndo, canRedo = undoStack.canRedo)
        scheduleAutosave(next)
    }

    fun selectTool(tool: String) {
        _uiState.value = _uiState.value.copy(activeTool = tool)
    }

    fun selectCell(index: Int) {
        val swapSrc = _uiState.value.swapSourceIndex
        if (swapSrc != null) {
            if (swapSrc != index) {
                commit { doc ->
                    val list = doc.cells.toMutableList()
                    if (swapSrc in list.indices && index in list.indices) {
                        val tmp = list[swapSrc]
                        list[swapSrc] = list[index]
                        list[index] = tmp
                    }
                    doc.copy(cells = list)
                }
                _uiState.value = _uiState.value.copy(
                    selectedCellIndex = index,
                    swapSourceIndex = null,
                    statusMessage = "Swapped cells ${swapSrc + 1} ↔ ${index + 1}"
                )
            } else {
                _uiState.value = _uiState.value.copy(swapSourceIndex = null)
            }
        } else {
            _uiState.value = _uiState.value.copy(selectedCellIndex = index)
        }
    }

    fun toggleSwapMode() {
        val cur = _uiState.value
        if (cur.swapSourceIndex != null) {
            _uiState.value = cur.copy(swapSourceIndex = null, statusMessage = "Swap cancelled")
        } else if (cur.selectedCellIndex != null) {
            _uiState.value = cur.copy(
                swapSourceIndex = cur.selectedCellIndex,
                statusMessage = "Tap another cell to swap with #${cur.selectedCellIndex + 1}"
            )
        }
    }

    fun swapCells(fromIndex: Int, toIndex: Int) {
        if (fromIndex == toIndex) return
        commit { doc ->
            val list = doc.cells.toMutableList()
            if (fromIndex in list.indices && toIndex in list.indices) {
                val tmp = list[fromIndex]
                list[fromIndex] = list[toIndex]
                list[toIndex] = tmp
            }
            doc.copy(cells = list)
        }
        _uiState.value = _uiState.value.copy(
            selectedCellIndex = toIndex,
            swapSourceIndex = null,
            statusMessage = "Swapped cells ${fromIndex + 1} ↔ ${toIndex + 1}"
        )
    }

    fun setSwapSource(index: Int?) {
        _uiState.value = _uiState.value.copy(
            swapSourceIndex = index,
            statusMessage = if (index != null) "Drag to another cell to swap with #${index + 1}" else null
        )
    }

    fun setLayout(layout: CollageLayout) {
        commit { doc ->
            val resized = List(layout.photoCount) { idx ->
                doc.cells.getOrNull(idx) ?: CollageCell()
            }
            doc.copy(layoutId = layout.id, cells = resized)
        }
        val sel = _uiState.value.selectedCellIndex?.coerceIn(0, layout.photoCount - 1) ?: 0
        _uiState.value = _uiState.value.copy(selectedCellIndex = sel, swapSourceIndex = null)
    }

    fun setPhotoCount(count: Int) {
        val layouts = CollageLayoutCatalog.layoutsForCount(count)
        setLayout(layouts.first())
    }

    fun importMultiplePhotos(uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            val copied = mutableListOf<String>()
            uris.take(9).forEach { uri ->
                runCatching {
                    val (file, _) = mediaFileManager.copyUriToPrivateStorage(uri, defaultExtension = "jpg")
                    copied.add(file.absolutePath)
                }
            }
            if (copied.isEmpty()) {
                _uiState.value = _uiState.value.copy(statusMessage = "Could not load selected photos")
                return@launch
            }
            commit { doc ->
                val targetCount = copied.size.coerceIn(2, 9)
                val targetLayout = if (copied.size >= 2) {
                    CollageLayoutCatalog.layoutsForCount(targetCount).first()
                } else {
                    CollageLayoutCatalog.byId(doc.layoutId)
                }
                val newCells = List(targetLayout.photoCount) { idx ->
                    val path = copied.getOrNull(idx)
                    if (path != null) CollageCell(imagePath = path) else doc.cells.getOrNull(idx) ?: CollageCell()
                }
                doc.copy(layoutId = targetLayout.id, cells = newCells)
            }
            _uiState.value = _uiState.value.copy(
                selectedCellIndex = 0,
                statusMessage = "Loaded ${copied.size} photos"
            )
        }
    }

    fun replaceCellPhoto(cellIndex: Int, uri: Uri) {
        viewModelScope.launch {
            runCatching {
                val (file, _) = mediaFileManager.copyUriToPrivateStorage(uri, defaultExtension = "jpg")
                commit { doc ->
                    val list = doc.cells.toMutableList()
                    if (cellIndex in list.indices) {
                        list[cellIndex] = list[cellIndex].copy(
                            imagePath = file.absolutePath,
                            panX = 0f,
                            panY = 0f,
                            zoom = 1f,
                            flipHorizontal = false,
                            flipVertical = false,
                            cropLeft = 0f,
                            cropTop = 0f,
                            cropRight = 1f,
                            cropBottom = 1f
                        )
                    }
                    doc.copy(cells = list)
                }
                _uiState.value = _uiState.value.copy(statusMessage = "Updated cell #${cellIndex + 1}")
            }.onFailure {
                _uiState.value = _uiState.value.copy(statusMessage = "Failed to load photo")
            }
        }
    }

    fun setBackgroundImage(uri: Uri) {
        viewModelScope.launch {
            runCatching {
                val (file, _) = mediaFileManager.copyUriToPrivateStorage(uri, defaultExtension = "jpg")
                commit { it.copy(backgroundImagePath = file.absolutePath) }
                _uiState.value = _uiState.value.copy(statusMessage = "Background image applied")
            }.onFailure {
                _uiState.value = _uiState.value.copy(statusMessage = "Failed to set background image")
            }
        }
    }

    fun clearBackgroundImage() {
        commit { it.copy(backgroundImagePath = null) }
    }

    fun panAndZoomSelectedCell(dx: Float, dy: Float, zoomFactor: Float? = null) {
        val idx = _uiState.value.selectedCellIndex ?: return
        commit(recordUndo = false) { doc ->
            val list = doc.cells.toMutableList()
            if (idx !in list.indices) return@commit doc
            val c = list[idx]
            list[idx] = c.copy(
                panX = (c.panX + dx).coerceIn(-1f, 1f),
                panY = (c.panY + dy).coerceIn(-1f, 1f),
                zoom = if (zoomFactor != null) (c.zoom * zoomFactor).coerceIn(1f, 4f) else c.zoom
            )
            doc.copy(cells = list)
        }
    }

    fun setSelectedCellZoom(zoom: Float) {
        val idx = _uiState.value.selectedCellIndex ?: return
        commit(recordUndo = false) { doc ->
            val list = doc.cells.toMutableList()
            if (idx !in list.indices) return@commit doc
            list[idx] = list[idx].copy(zoom = zoom.coerceIn(1f, 4f))
            doc.copy(cells = list)
        }
    }

    fun setSelectedCellBrightness(brightness: Float) {
        val idx = _uiState.value.selectedCellIndex ?: return
        commit(recordUndo = false) { doc ->
            val list = doc.cells.toMutableList()
            if (idx !in list.indices) return@commit doc
            list[idx] = list[idx].copy(brightness = brightness.coerceIn(-0.6f, 0.6f))
            doc.copy(cells = list)
        }
    }

    fun setSelectedCellFilter(preset: ImageFilterPreset) {
        val idx = _uiState.value.selectedCellIndex ?: return
        commit { doc ->
            val list = doc.cells.toMutableList()
            if (idx !in list.indices) return@commit doc
            list[idx] = list[idx].copy(filterPreset = preset)
            doc.copy(cells = list)
        }
    }

    fun applyFilterToAllCells(preset: ImageFilterPreset) {
        commit { doc ->
            doc.copy(cells = doc.cells.map { it.copy(filterPreset = preset) })
        }
        _uiState.value = _uiState.value.copy(statusMessage = "Applied ${preset.label} to all cells")
    }

    fun shuffleCells() {
        val curCells = _uiState.value.document.cells
        if (curCells.size < 2) return
        val filledIndices = curCells.indices.filter { !curCells[it].imagePath.isNullOrBlank() }
        if (filledIndices.size < 2) {
            _uiState.value = _uiState.value.copy(statusMessage = "Add at least 2 photos to shuffle")
            return
        }
        commit { doc ->
            val list = doc.cells.toMutableList()
            val snapshot = filledIndices.map { list[it] }
            val rotated = snapshot.drop(1) + snapshot.first()
            filledIndices.forEachIndexed { pos, cellIdx ->
                list[cellIdx] = rotated[pos]
            }
            doc.copy(cells = list)
        }
        _uiState.value = _uiState.value.copy(statusMessage = "Shuffled collage photos")
    }

    fun toggleSelectedCellFlipH() {
        val idx = _uiState.value.selectedCellIndex ?: return
        commit { doc ->
            val list = doc.cells.toMutableList()
            if (idx !in list.indices) return@commit doc
            list[idx] = list[idx].copy(flipHorizontal = !list[idx].flipHorizontal)
            doc.copy(cells = list)
        }
    }

    fun toggleSelectedCellFlipV() {
        val idx = _uiState.value.selectedCellIndex ?: return
        commit { doc ->
            val list = doc.cells.toMutableList()
            if (idx !in list.indices) return@commit doc
            list[idx] = list[idx].copy(flipVertical = !list[idx].flipVertical)
            doc.copy(cells = list)
        }
    }

    fun setSelectedCellBorderWidth(widthPx: Float) {
        val idx = _uiState.value.selectedCellIndex ?: return
        commit(recordUndo = false) { doc ->
            val list = doc.cells.toMutableList()
            if (idx !in list.indices) return@commit doc
            list[idx] = list[idx].copy(borderWidthPx = widthPx.coerceIn(0f, 24f))
            doc.copy(cells = list)
        }
    }

    fun setSelectedCellBorderColor(colorHex: Long) {
        val idx = _uiState.value.selectedCellIndex ?: return
        commit { doc ->
            val list = doc.cells.toMutableList()
            if (idx !in list.indices) return@commit doc
            val cur = list[idx]
            list[idx] = cur.copy(
                borderColorHex = colorHex,
                borderWidthPx = if (cur.borderWidthPx < 1f) 6f else cur.borderWidthPx
            )
            doc.copy(cells = list)
        }
    }

    fun setSelectedCellCrop(left: Float, top: Float, right: Float, bottom: Float) {
        val idx = _uiState.value.selectedCellIndex ?: return
        val cl = left.coerceIn(0f, 0.9f)
        val ct = top.coerceIn(0f, 0.9f)
        val cr = right.coerceIn(cl + 0.05f, 1f)
        val cb = bottom.coerceIn(ct + 0.05f, 1f)
        commit { doc ->
            val list = doc.cells.toMutableList()
            if (idx !in list.indices) return@commit doc
            list[idx] = list[idx].copy(
                cropLeft = cl,
                cropTop = ct,
                cropRight = cr,
                cropBottom = cb,
                panX = 0f,
                panY = 0f,
                zoom = 1f
            )
            doc.copy(cells = list)
        }
        _uiState.value = _uiState.value.copy(statusMessage = "Updated crop for cell #${idx + 1}")
    }

    fun resetSelectedCell() {
        val idx = _uiState.value.selectedCellIndex ?: return
        commit { doc ->
            val list = doc.cells.toMutableList()
            if (idx !in list.indices) return@commit doc
            list[idx] = list[idx].copy(
                panX = 0f,
                panY = 0f,
                zoom = 1f,
                brightness = 0f,
                filterPreset = ImageFilterPreset.NONE,
                flipHorizontal = false,
                flipVertical = false,
                borderWidthPx = 0f,
                borderColorHex = 0xFFFFFFFFL,
                cropLeft = 0f,
                cropTop = 0f,
                cropRight = 1f,
                cropBottom = 1f
            )
            doc.copy(cells = list)
        }
        _uiState.value = _uiState.value.copy(statusMessage = "Reset cell #${idx + 1} fit, border & filter")
    }

    fun clearSelectedCellPhoto() {
        val idx = _uiState.value.selectedCellIndex ?: return
        commit { doc ->
            val list = doc.cells.toMutableList()
            if (idx !in list.indices) return@commit doc
            list[idx] = list[idx].copy(
                imagePath = null,
                panX = 0f,
                panY = 0f,
                zoom = 1f,
                flipHorizontal = false,
                flipVertical = false,
                cropLeft = 0f,
                cropTop = 0f,
                cropRight = 1f,
                cropBottom = 1f
            )
            doc.copy(cells = list)
        }
        _uiState.value = _uiState.value.copy(statusMessage = "Cleared cell #${idx + 1}")
    }

    fun renderCollageForImageEditor(
        customFonts: List<AppFont> = emptyList(),
        onReady: (String, Int, Int) -> Unit
    ) {
        val doc = _uiState.value.document
        _uiState.value = _uiState.value.copy(statusMessage = "Opening in Image Editor...")
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                val outFile = File(mediaFileManager.importsDir, "collage_edit_${System.currentTimeMillis()}.png")
                val bmp = renderEngine.renderCollageToBitmap(
                    document = doc,
                    targetWidthPx = doc.canvasWidthPx,
                    targetHeightPx = doc.canvasHeightPx,
                    selectedCellIndex = null,
                    swapSourceIndex = null,
                    selectedCaptionId = null,
                    customFonts = customFonts
                )
                try {
                    FileOutputStream(outFile).use { out ->
                        bmp.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, out)
                    }
                } finally {
                    bmp.recycle()
                }
                outFile
            }.onSuccess { file ->
                kotlinx.coroutines.withContext(Dispatchers.Main) {
                    _uiState.value = _uiState.value.copy(statusMessage = null)
                    onReady(file.absolutePath, doc.canvasWidthPx, doc.canvasHeightPx)
                }
            }.onFailure {
                _uiState.value = _uiState.value.copy(statusMessage = "Could not render collage")
            }
        }
    }

    fun setFreestyleMode(enabled: Boolean) {
        commit { doc ->
            val nextCells = if (enabled) {
                scatterList(doc.cells)
            } else doc.cells
            doc.copy(isFreestyle = enabled, cells = nextCells)
        }
        _uiState.value = _uiState.value.copy(
            swapSourceIndex = null,
            statusMessage = if (enabled) "Scrapbook mode: drag, pinch & rotate cards" else "Grid mode"
        )
    }

    fun setFrameStyle(style: CollageFrameStyle) {
        commit { it.copy(frameStyle = style) }
    }

    fun scatterFreestyleCards() {
        commit { doc -> doc.copy(cells = scatterList(doc.cells)) }
        _uiState.value = _uiState.value.copy(statusMessage = "Cards rearranged")
    }

    fun addFreestyleCard() {
        val cur = _uiState.value.document
        if (cur.cells.size >= 9) {
            _uiState.value = _uiState.value.copy(statusMessage = "Maximum 9 cards in scrapbook")
            return
        }
        val offset = ((cur.cells.size % 5) - 2) * 0.06f
        val newCell = CollageCell(
            freeX = (0.5f + offset).coerceIn(0.2f, 0.8f),
            freeY = (0.5f - offset * 0.7f).coerceIn(0.2f, 0.8f),
            freeScale = 0.42f,
            freeRotationDeg = ((cur.cells.size % 4) - 1.5f) * 6f
        )
        commit { it.copy(cells = it.cells + newCell) }
        _uiState.value = _uiState.value.copy(selectedCellIndex = cur.cells.size)
    }

    fun bringSelectedCellToFront() {
        val idx = _uiState.value.selectedCellIndex ?: return
        val cur = _uiState.value.document
        if (idx !in cur.cells.indices || idx == cur.cells.lastIndex) return
        commit { doc ->
            val list = doc.cells.toMutableList()
            val item = list.removeAt(idx)
            list.add(item)
            doc.copy(cells = list)
        }
        _uiState.value = _uiState.value.copy(selectedCellIndex = cur.cells.lastIndex)
    }

    fun removeSelectedFreestyleCard() {
        val cur = _uiState.value.document
        if (!cur.isFreestyle || cur.cells.size <= 1) {
            _uiState.value = _uiState.value.copy(statusMessage = "Keep at least 1 card")
            return
        }
        val idx = _uiState.value.selectedCellIndex ?: return
        if (idx !in cur.cells.indices) return
        commit { doc ->
            doc.copy(cells = doc.cells.filterIndexed { i, _ -> i != idx })
        }
        val nextSel = (idx - 1).coerceAtLeast(0)
        _uiState.value = _uiState.value.copy(selectedCellIndex = nextSel, statusMessage = "Removed card")
    }

    fun resetSelectedFreestyleRotation() {
        val idx = _uiState.value.selectedCellIndex ?: return
        commit { doc ->
            val list = doc.cells.toMutableList()
            if (idx !in list.indices) return@commit doc
            list[idx] = list[idx].copy(freeRotationDeg = 0f)
            doc.copy(cells = list)
        }
        _uiState.value = _uiState.value.copy(statusMessage = "Tilt reset to 0°")
    }

    fun addCutoutImage(filePath: String) {
        val cur = _uiState.value.document
        if (cur.isFreestyle) {
            val emptyIdx = cur.cells.indexOfFirst { it.imagePath == null }
            if (emptyIdx >= 0) {
                commit { doc ->
                    val list = doc.cells.toMutableList()
                    list[emptyIdx] = list[emptyIdx].copy(
                        imagePath = filePath, panX = 0f, panY = 0f, zoom = 1f,
                        flipHorizontal = false, flipVertical = false,
                        cropLeft = 0f, cropTop = 0f, cropRight = 1f, cropBottom = 1f
                    )
                    doc.copy(cells = list)
                }
                _uiState.value = _uiState.value.copy(selectedCellIndex = emptyIdx, statusMessage = "Cutout added to card #${emptyIdx + 1}")
            } else if (cur.cells.size < 9) {
                val offset = ((cur.cells.size % 5) - 2) * 0.06f
                val newCell = CollageCell(
                    imagePath = filePath,
                    freeX = (0.5f + offset).coerceIn(0.2f, 0.8f),
                    freeY = (0.5f - offset * 0.6f).coerceIn(0.2f, 0.8f),
                    freeScale = 0.42f,
                    freeRotationDeg = ((cur.cells.size % 4) - 1.5f) * 5f
                )
                commit { it.copy(cells = it.cells + newCell) }
                _uiState.value = _uiState.value.copy(selectedCellIndex = cur.cells.size, statusMessage = "Cutout added as card")
            } else {
                val idx = (_uiState.value.selectedCellIndex ?: 0).coerceIn(cur.cells.indices)
                commit { doc ->
                    val list = doc.cells.toMutableList()
                    list[idx] = list[idx].copy(
                        imagePath = filePath, panX = 0f, panY = 0f, zoom = 1f,
                        flipHorizontal = false, flipVertical = false,
                        cropLeft = 0f, cropTop = 0f, cropRight = 1f, cropBottom = 1f
                    )
                    doc.copy(cells = list)
                }
                _uiState.value = _uiState.value.copy(statusMessage = "Cutout replaced card #${idx + 1}")
            }
        } else {
            val idx = (_uiState.value.selectedCellIndex ?: cur.cells.indexOfFirst { it.imagePath == null }.coerceAtLeast(0))
                .coerceIn(cur.cells.indices)
            commit { doc ->
                val list = doc.cells.toMutableList()
                list[idx] = list[idx].copy(
                    imagePath = filePath, panX = 0f, panY = 0f, zoom = 1f,
                    flipHorizontal = false, flipVertical = false,
                    cropLeft = 0f, cropTop = 0f, cropRight = 1f, cropBottom = 1f
                )
                doc.copy(cells = list)
            }
            _uiState.value = _uiState.value.copy(selectedCellIndex = idx, statusMessage = "Cutout placed in cell #${idx + 1}")
        }
    }

    fun transformSelectedFreestyleCard(dx: Float, dy: Float, scaleFactor: Float, rotationDeltaDeg: Float) {
        val idx = _uiState.value.selectedCellIndex ?: return
        commit(recordUndo = false) { doc ->
            val list = doc.cells.toMutableList()
            if (idx !in list.indices) return@commit doc
            val c = list[idx]
            val nextRot = ((c.freeRotationDeg + rotationDeltaDeg + 180f) % 360f + 360f) % 360f - 180f
            list[idx] = c.copy(
                freeX = (c.freeX + dx).coerceIn(0.08f, 0.92f),
                freeY = (c.freeY + dy).coerceIn(0.08f, 0.92f),
                freeScale = (c.freeScale * scaleFactor).coerceIn(0.18f, 0.92f),
                freeRotationDeg = nextRot
            )
            doc.copy(cells = list)
        }
    }

    fun hitTestFreestyleCell(normX: Float, normY: Float): Int? {
        val doc = _uiState.value.document
        for (i in doc.cells.indices.reversed()) {
            val c = doc.cells[i]
            val halfW = c.freeScale * 0.5f
            val halfH = halfW * if (doc.frameStyle == CollageFrameStyle.POLAROID) 1.18f else 0.95f
            val dx = normX - c.freeX
            val dy = normY - c.freeY
            if (kotlin.math.abs(dx) <= halfW && kotlin.math.abs(dy) <= halfH) return i
        }
        return null
    }

    private fun scatterList(cells: List<CollageCell>): List<CollageCell> {
        val spots = listOf(
            Triple(0.32f, 0.34f, -8f),
            Triple(0.68f, 0.35f, 7f),
            Triple(0.34f, 0.67f, 6f),
            Triple(0.67f, 0.66f, -6f),
            Triple(0.50f, 0.50f, -2f),
            Triple(0.24f, 0.50f, -12f),
            Triple(0.76f, 0.51f, 11f),
            Triple(0.50f, 0.25f, 4f),
            Triple(0.50f, 0.76f, -5f)
        )
        return cells.mapIndexed { idx, cell ->
            val (fx, fy, rot) = spots[idx % spots.size]
            val sc = if (cells.size <= 3) 0.48f else if (cells.size <= 6) 0.41f else 0.35f
            cell.copy(freeX = fx, freeY = fy, freeScale = sc, freeRotationDeg = rot)
        }
    }

    fun updateStyle(
        borderPx: Float? = null,
        spacingPx: Float? = null,
        cornerPx: Float? = null,
        bgColor: Long? = null,
        bgEndColor: Long? = null,
        bgStyle: BackgroundStyle? = null
    ) {
        commit(recordUndo = false) { doc ->
            doc.copy(
                borderWidthPx = borderPx ?: doc.borderWidthPx,
                spacingPx = spacingPx ?: doc.spacingPx,
                cornerRadiusPx = cornerPx ?: doc.cornerRadiusPx,
                backgroundColorHex = bgColor ?: doc.backgroundColorHex,
                backgroundEndColorHex = bgEndColor ?: doc.backgroundEndColorHex,
                backgroundStyle = bgStyle ?: doc.backgroundStyle
            )
        }
    }

    fun setCanvasPreset(preset: CanvasPreset) {
        commit {
            it.copy(
                canvasPresetId = preset.id,
                canvasWidthPx = preset.widthPx,
                canvasHeightPx = preset.heightPx
            )
        }
    }

    fun selectCaption(captionId: String?) {
        _uiState.value = _uiState.value.copy(selectedCaptionId = captionId)
    }

    fun addCaption(text: String = "COLLAGE CAPTION", fontId: String = "anton") {
        val cap = CollageCaption(text = text, fontId = fontId, x = 0.5f, y = 0.85f)
        commit { it.copy(captions = it.captions + cap) }
        _uiState.value = _uiState.value.copy(selectedCaptionId = cap.id, activeTool = "TEXT")
    }

    fun addDialoguePreset(preset: DialoguePreset) {
        val cap = CollageCaption(
            text = preset.text,
            fontId = preset.fontId,
            textColorHex = preset.textColorHex,
            strokeColorHex = preset.strokeColorHex,
            bgColorHex = preset.bgHex,
            x = 0.5f,
            y = 0.84f
        )
        commit { it.copy(captions = it.captions + cap) }
        _uiState.value = _uiState.value.copy(selectedCaptionId = cap.id, activeTool = "TEXT", statusMessage = "Added ${preset.language} caption")
    }

    fun updateSelectedCaption(transform: (CollageCaption) -> CollageCaption) {
        val selId = _uiState.value.selectedCaptionId ?: return
        commit(recordUndo = false) { doc ->
            doc.copy(captions = doc.captions.map { if (it.id == selId) transform(it) else it })
        }
    }

    fun moveSelectedCaptionBy(dxFraction: Float, dyFraction: Float) {
        val selId = _uiState.value.selectedCaptionId ?: return
        commit(recordUndo = false) { doc ->
            doc.copy(
                captions = doc.captions.map {
                    if (it.id == selId) {
                        it.copy(
                            x = (it.x + dxFraction).coerceIn(0.05f, 0.95f),
                            y = (it.y + dyFraction).coerceIn(0.05f, 0.95f)
                        )
                    } else it
                }
            )
        }
    }

    fun deleteSelectedCaption() {
        val selId = _uiState.value.selectedCaptionId ?: return
        commit { it.copy(captions = it.captions.filterNot { c -> c.id == selId }) }
        _uiState.value = _uiState.value.copy(selectedCaptionId = _uiState.value.document.captions.lastOrNull()?.id)
    }

    fun hitTestCaption(normX: Float, normY: Float): String? {
        return _uiState.value.document.captions.asReversed().firstOrNull { cap ->
            normX in (cap.x - 0.34f)..(cap.x + 0.34f) &&
                normY in (cap.y - 0.08f)..(cap.y + 0.08f)
        }?.id
    }

    fun saveProjectNow(customFonts: List<AppFont> = emptyList()) {
        val doc = _uiState.value.document
        _uiState.value = _uiState.value.copy(isSaved = false)
        viewModelScope.launch(Dispatchers.IO) {
            val saved = runCatching {
                val thumb = renderEngine.renderCollageToBitmap(doc, 360, 360, null, null, null, customFonts)
                val path = mediaFileManager.saveThumbnail(doc.projectId, thumb)
                thumb.recycle()
                projectRepository.saveCollageProject(doc, path, isAutosave = false)
            }.isSuccess
            _uiState.value = _uiState.value.copy(
                isSaved = saved,
                statusMessage = if (saved) "Collage saved locally" else "Could not save collage"
            )
        }
    }

    fun exportCollage(config: ImageExportConfig, customFonts: List<AppFont> = emptyList()) {
        val doc = _uiState.value.document
        _uiState.value = _uiState.value.copy(exportState = ExportState.Running(25, "Rendering collage ${config.format.label}..."))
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
                    exportState = ExportState.Error(err.localizedMessage ?: "Collage export failed")
                )
            }
        }
    }

    fun resetExportState() { _uiState.value = _uiState.value.copy(exportState = ExportState.Idle) }
    fun clearStatus() { _uiState.value = _uiState.value.copy(statusMessage = null) }

    private fun scheduleAutosave(doc: CollageProjectDocument) {
        _uiState.value = _uiState.value.copy(isSaved = false)
        autosaveJob?.cancel()
        autosaveJob = viewModelScope.launch(Dispatchers.IO) {
            delay(700L)
            val saved = runCatching {
                projectRepository.saveCollageProject(doc, isAutosave = true)
                preferences.setLastAutosaveProjectId(doc.projectId)
            }.isSuccess
            if (saved && _uiState.value.document.projectId == doc.projectId) {
                _uiState.value = _uiState.value.copy(isSaved = true)
            }
        }
    }
}
