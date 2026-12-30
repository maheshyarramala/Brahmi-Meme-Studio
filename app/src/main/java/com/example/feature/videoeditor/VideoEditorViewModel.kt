package com.example.feature.videoeditor

import android.content.Context
import android.net.Uri
import androidx.annotation.OptIn
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.util.UnstableApi
import com.example.core.audio.BuiltInSfx
import com.example.core.audio.BuiltInSfxCatalog
import com.example.core.common.CanvasPreset
import com.example.core.common.CanvasPresets
import com.example.core.common.UndoRedoStack
import com.example.core.common.newId
import com.example.core.storage.AppPreferences
import com.example.core.storage.MediaFileManager
import com.example.core.video.AudioMixer
import com.example.core.video.ClipManager
import com.example.core.video.ExportEngine
import com.example.core.video.MediaImportManager
import com.example.data.local.DialoguePreset
import com.example.core.video.PlayheadController
import com.example.core.video.TimelineEngine
import com.example.core.video.TrackManager
import com.example.domain.model.AppFont
import com.example.domain.model.AudioClip
import com.example.domain.model.CaptionAnimationPreset
import com.example.domain.model.ExportState
import com.example.domain.model.ImageFilterPreset
import com.example.domain.model.Keyframe
import com.example.domain.model.KeyframeEasing
import com.example.domain.model.SafeAreaPreset
import com.example.domain.model.TextOverlayClip
import com.example.domain.model.TrackType
import com.example.domain.model.TransitionType
import com.example.domain.model.VideoClip
import com.example.domain.model.VideoExportConfig
import com.example.domain.model.VideoProjectDocument
import com.example.domain.model.VoiceEffectPreset
import com.example.domain.repository.ExportHistoryRepository
import com.example.domain.repository.ProjectRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class VideoEditorUiState(
    val project: VideoProjectDocument = VideoProjectDocument(),
    val selectedClipId: String? = null,
    val selectedTextClipId: String? = null,
    val selectedAudioClipId: String? = null,
    val activeTool: String = "CLIP", // CLIP, TEXT, AUDIO, EFFECT, TRANSITION, KEYFRAME, CANVAS
    val zoomDpPerSecond: Float = 56f,
    val canUndo: Boolean = false,
    val canRedo: Boolean = false,
    val isImporting: Boolean = false,
    val isCropModeActive: Boolean = false,
    val isLoopPlayback: Boolean = false,
    val reverseProgressPercent: Int? = null,
    val reverseStageLabel: String? = null,
    val recentColors: List<Long> = emptyList(),
    val statusMessage: String? = null,
    val isSaved: Boolean = true
) {
    val totalDurationMs: Long get() = TimelineEngine.computeTotalDurationMs(project)
    val selectedVideoClip: VideoClip? get() = ClipManager.findClip(project, selectedClipId)
    val selectedTextClip: TextOverlayClip?
        get() = project.tracks.flatMap { it.textClips }.firstOrNull { it.id == selectedTextClipId }
    val selectedAudioClip: AudioClip?
        get() = project.tracks.flatMap { it.audioClips }.firstOrNull { it.id == selectedAudioClipId }
}

@OptIn(UnstableApi::class)
class VideoEditorViewModel(
    private val projectRepository: ProjectRepository,
    private val exportHistoryRepository: ExportHistoryRepository,
    private val mediaFileManager: MediaFileManager,
    private val mediaImportManager: MediaImportManager,
    private val preferences: AppPreferences,
    val exportEngine: ExportEngine
) : ViewModel() {

    val playhead = PlayheadController()
    val exportState: StateFlow<ExportState> = exportEngine.exportState
    private val _animatedExportState = MutableStateFlow<ExportState?>(null)
    val animatedExportState: StateFlow<ExportState?> = _animatedExportState.asStateFlow()
    private var animatedExportJob: Job? = null
    private var reverseJob: Job? = null

    private val undoStack = UndoRedoStack<VideoProjectDocument>(maxHistory = 35)
    private var autosaveJob: Job? = null

    private val _uiState = MutableStateFlow(VideoEditorUiState())
    val uiState: StateFlow<VideoEditorUiState> = _uiState.asStateFlow()

    fun loadProject(project: VideoProjectDocument) {
        autosaveJob?.cancel()
        reverseJob?.cancel()
        undoStack.clear()
        val firstClip = project.tracks.firstOrNull { it.type == TrackType.MAIN_VIDEO }?.videoClips?.firstOrNull()?.id
        _uiState.value = VideoEditorUiState(project = project, selectedClipId = firstClip)
        playhead.seekTo(0L, TimelineEngine.computeTotalDurationMs(project))
        playhead.setPlaying(false)
    }

    fun newBlankProject(preset: CanvasPreset = CanvasPresets.INSTAGRAM_REELS, showSafeArea: Boolean = false) {
        val doc = VideoProjectDocument(
            projectId = newId("vidproj"),
            title = "Brahmi Video ${preset.shortLabel}",
            canvasPresetId = preset.id,
            canvasWidthPx = preset.widthPx,
            canvasHeightPx = preset.heightPx,
            showSafeArea = showSafeArea,
            safeAreaPreset = if (showSafeArea) SafeAreaPreset.IG_REEL else SafeAreaPreset.NONE
        )
        loadProject(doc)
    }

    private fun commit(recordUndo: Boolean = true, transform: (VideoProjectDocument) -> VideoProjectDocument) {
        val cur = _uiState.value.project
        if (recordUndo) undoStack.pushUndoState(cur)
        val updated = transform(cur)
        _uiState.value = _uiState.value.copy(
            project = updated,
            canUndo = undoStack.canUndo,
            canRedo = undoStack.canRedo
        )
        scheduleAutosave(updated)
    }

    fun undo() {
        val prev = undoStack.undo(_uiState.value.project) ?: return
        _uiState.value = _uiState.value.copy(project = prev, canUndo = undoStack.canUndo, canRedo = undoStack.canRedo)
        scheduleAutosave(prev)
    }

    fun redo() {
        val next = undoStack.redo(_uiState.value.project) ?: return
        _uiState.value = _uiState.value.copy(project = next, canUndo = undoStack.canUndo, canRedo = undoStack.canRedo)
        scheduleAutosave(next)
    }

    fun selectTool(tool: String) {
        val keepCrop = tool == "CLIP" || tool == "PIP"
        _uiState.value = _uiState.value.copy(
            activeTool = tool,
            isCropModeActive = if (keepCrop) _uiState.value.isCropModeActive else false
        )
    }

    fun setZoom(dpPerSecond: Float) {
        _uiState.value = _uiState.value.copy(zoomDpPerSecond = dpPerSecond.coerceIn(24f, 160f))
    }

    fun selectVideoClip(clipId: String?) {
        _uiState.value = _uiState.value.copy(selectedClipId = clipId, selectedTextClipId = null, selectedAudioClipId = null, activeTool = "CLIP")
    }

    fun selectTextClip(clipId: String?) {
        _uiState.value = _uiState.value.copy(selectedTextClipId = clipId, selectedClipId = null, selectedAudioClipId = null, activeTool = "TEXT")
    }

    fun selectAudioClip(clipId: String?) {
        _uiState.value = _uiState.value.copy(selectedAudioClipId = clipId, selectedClipId = null, selectedTextClipId = null, activeTool = "AUDIO")
    }

    fun importVideoFromUri(uri: Uri, asOverlay: Boolean = false) {
        _uiState.value = _uiState.value.copy(isImporting = true)
        viewModelScope.launch {
            runCatching {
                val (file, name) = mediaFileManager.copyUriToPrivateStorage(uri, defaultExtension = "mp4")
                val meta = mediaImportManager.probeMedia(file.absolutePath, isImage = false)
                val clip = VideoClip(
                    mediaPath = file.absolutePath,
                    displayName = name.substringBeforeLast(".").take(20),
                    sourceDurationMs = meta.durationMs,
                    trimEndMs = meta.durationMs,
                    timelineStartMs = if (asOverlay) playhead.positionMs.value else _uiState.value.totalDurationMs,
                    pipScale = if (asOverlay) 0.42f else 1f
                )
                val targetTrack = if (asOverlay) TrackType.OVERLAY_VIDEO else TrackType.MAIN_VIDEO
                commit { TimelineEngine.addVideoClip(it, targetTrack, clip) }
                _uiState.value = _uiState.value.copy(
                    isImporting = false,
                    selectedClipId = clip.id,
                    statusMessage = "Imported ${clip.displayName}"
                )
            }.onFailure {
                _uiState.value = _uiState.value.copy(isImporting = false, statusMessage = "Could not import video")
            }
        }
    }

    fun importImageClipFromUri(uri: Uri, asOverlay: Boolean = true) {
        _uiState.value = _uiState.value.copy(isImporting = true)
        viewModelScope.launch {
            runCatching {
                val (file, name) = mediaFileManager.copyUriToPrivateStorage(uri, defaultExtension = "png")
                val clip = VideoClip(
                    mediaPath = file.absolutePath,
                    displayName = name.substringBeforeLast(".").take(18),
                    isImageClip = true,
                    sourceDurationMs = 4000L,
                    trimEndMs = 4000L,
                    isMuted = true,
                    timelineStartMs = if (asOverlay) playhead.positionMs.value else _uiState.value.totalDurationMs,
                    pipScale = if (asOverlay) 0.45f else 1f
                )
                val targetTrack = if (asOverlay) TrackType.OVERLAY_IMAGE else TrackType.MAIN_VIDEO
                commit { TimelineEngine.addVideoClip(it, targetTrack, clip) }
                _uiState.value = _uiState.value.copy(
                    isImporting = false,
                    selectedClipId = clip.id,
                    statusMessage = "Added image clip"
                )
            }.onFailure {
                _uiState.value = _uiState.value.copy(isImporting = false, statusMessage = "Could not import image")
            }
        }
    }

    fun addImageClipFromPath(filePath: String, displayName: String, asOverlay: Boolean = true) {
        val clip = VideoClip(
            mediaPath = filePath,
            displayName = displayName.take(18).ifBlank { "Cutout" },
            isImageClip = true,
            sourceDurationMs = 4000L,
            trimEndMs = 4000L,
            isMuted = true,
            timelineStartMs = if (asOverlay) playhead.positionMs.value else _uiState.value.totalDurationMs,
            pipScale = if (asOverlay) 0.45f else 1f
        )
        val targetTrack = if (asOverlay) TrackType.OVERLAY_IMAGE else TrackType.MAIN_VIDEO
        commit { TimelineEngine.addVideoClip(it, targetTrack, clip) }
        _uiState.value = _uiState.value.copy(
            selectedClipId = clip.id,
            statusMessage = "Added cutout \"$displayName\""
        )
    }

    fun importAudioFromUri(uri: Uri, isSfx: Boolean = false) {
        _uiState.value = _uiState.value.copy(isImporting = true)
        viewModelScope.launch {
            runCatching {
                val (file, name) = mediaFileManager.copyUriToPrivateStorage(uri, defaultExtension = "mp3")
                val meta = mediaImportManager.probeMedia(file.absolutePath, isImage = false)
                val peaks = AudioMixer.extractWaveformPeaks(file.absolutePath, bucketCount = 44)
                val clip = AudioClip(
                    mediaPath = file.absolutePath,
                    displayName = name.substringBeforeLast(".").take(18),
                    isSfx = isSfx,
                    sourceDurationMs = meta.durationMs,
                    trimEndMs = meta.durationMs,
                    timelineStartMs = playhead.positionMs.value,
                    waveformPeaks = peaks
                )
                commit { TimelineEngine.addAudioClip(it, clip) }
                _uiState.value = _uiState.value.copy(
                    isImporting = false,
                    selectedAudioClipId = clip.id,
                    activeTool = "AUDIO",
                    statusMessage = "Added audio ${clip.displayName}"
                )
            }.onFailure {
                _uiState.value = _uiState.value.copy(isImporting = false, statusMessage = "Could not import audio")
            }
        }
    }

    fun addBuiltInSfx(context: Context, sfx: BuiltInSfx) {
        viewModelScope.launch {
            runCatching {
                val asset = BuiltInSfxCatalog.ensureSfxFile(context, sfx)
                val clip = AudioClip(
                    mediaPath = asset.file.absolutePath,
                    displayName = sfx.label,
                    isSfx = true,
                    sourceDurationMs = asset.durationMs,
                    trimEndMs = asset.durationMs,
                    timelineStartMs = playhead.positionMs.value,
                    waveformPeaks = asset.waveformPeaks
                )
                commit { TimelineEngine.addAudioClip(it, clip) }
                _uiState.value = _uiState.value.copy(
                    selectedAudioClipId = clip.id,
                    activeTool = "AUDIO",
                    statusMessage = "Added SFX: ${sfx.label}"
                )
            }.onFailure {
                _uiState.value = _uiState.value.copy(statusMessage = "Could not generate SFX")
            }
        }
    }

    fun addDialoguePreset(preset: DialoguePreset) {
        val start = playhead.positionMs.value
        val clip = TextOverlayClip(
            text = preset.text,
            isSubtitle = false,
            timelineStartMs = start,
            durationMs = 3000L,
            y = 0.78f,
            fontId = preset.fontId,
            textColorHex = preset.textColorHex,
            strokeColorHex = preset.strokeColorHex,
            backgroundColorHex = preset.bgHex,
            animationPreset = CaptionAnimationPreset.POP_IN
        )
        commit { TimelineEngine.addTextClip(it, clip) }
        _uiState.value = _uiState.value.copy(
            selectedTextClipId = clip.id,
            activeTool = "TEXT",
            statusMessage = "Added ${preset.language} caption"
        )
    }

    // --- Clip Editing Operations ---
    fun splitSelectedClipAtPlayhead() {
        val pos = playhead.positionMs.value
        val state = _uiState.value

        // 1. Try explicitly selected audio clip first
        val audioId = state.selectedAudioClipId
        if (audioId != null) {
            val before = state.project
            val after = TimelineEngine.splitAudioClipAt(before, audioId, pos)
            if (after != before) {
                commit { TimelineEngine.splitAudioClipAt(it, audioId, pos) }
                _uiState.value = _uiState.value.copy(statusMessage = "Split audio at ${pos}ms")
            } else {
                _uiState.value = _uiState.value.copy(statusMessage = "Move playhead inside the audio clip to split")
            }
            return
        }

        // 2. Try selected video clip, or auto-detect active main video clip under playhead
        val targetVideoId = state.selectedClipId
            ?: TimelineEngine.findActiveMainClipAt(state.project, pos)?.first?.id
        if (targetVideoId != null) {
            val before = state.project
            val after = TimelineEngine.splitVideoClipAt(before, targetVideoId, pos)
            if (after != before) {
                commit { TimelineEngine.splitVideoClipAt(it, targetVideoId, pos) }
                _uiState.value = _uiState.value.copy(
                    selectedClipId = targetVideoId,
                    statusMessage = "Split clip at ${pos}ms"
                )
            } else {
                _uiState.value = _uiState.value.copy(statusMessage = "Move playhead inside the clip (away from edges) to split")
            }
            return
        }

        // 3. Fallback: check active audio clip under playhead
        val activeAudio = TimelineEngine.findActiveAudioClipsAt(state.project, pos).firstOrNull()
        if (activeAudio != null) {
            val before = state.project
            val after = TimelineEngine.splitAudioClipAt(before, activeAudio.id, pos)
            if (after != before) {
                commit { TimelineEngine.splitAudioClipAt(it, activeAudio.id, pos) }
                _uiState.value = _uiState.value.copy(
                    selectedAudioClipId = activeAudio.id,
                    statusMessage = "Split audio at ${pos}ms"
                )
            } else {
                _uiState.value = _uiState.value.copy(statusMessage = "Move playhead inside the clip to split")
            }
            return
        }

        _uiState.value = _uiState.value.copy(statusMessage = "No clip under the playhead to split")
    }

    fun duplicateSelectedClip() {
        val selId = _uiState.value.selectedClipId ?: return
        commit { TimelineEngine.duplicateVideoClip(it, selId) }
    }

    fun deleteSelectedItem() {
        val st = _uiState.value
        when {
            st.selectedClipId != null -> {
                commit { TimelineEngine.deleteVideoClip(it, st.selectedClipId) }
                _uiState.value = _uiState.value.copy(selectedClipId = null)
            }
            st.selectedTextClipId != null -> {
                commit { TimelineEngine.deleteTextClip(it, st.selectedTextClipId) }
                _uiState.value = _uiState.value.copy(selectedTextClipId = null)
            }
            st.selectedAudioClipId != null -> {
                commit { TimelineEngine.deleteAudioClip(it, st.selectedAudioClipId) }
                _uiState.value = _uiState.value.copy(selectedAudioClipId = null)
            }
        }
    }

    fun moveSelectedClip(delta: Int) {
        val selId = _uiState.value.selectedClipId ?: return
        commit { TimelineEngine.moveVideoClip(it, selId, delta) }
    }

    fun insertFreezeFrame() {
        val selId = _uiState.value.selectedClipId ?: return
        val pos = playhead.positionMs.value
        val clip = ClipManager.findClip(_uiState.value.project, selId) ?: return
        if (clip.isImageClip) {
            commit { TimelineEngine.insertFreezeFrame(it, selId, pos, 2000L) }
            return
        }
        viewModelScope.launch(Dispatchers.IO) {
            val offsetTimeline = (pos - clip.timelineStartMs).coerceIn(0L, clip.effectiveDurationMs)
            val sourceMs = (clip.trimStartMs + (offsetTimeline * clip.speed).toLong())
                .coerceIn(clip.trimStartMs, clip.trimEndMs)
            val extractedFile = extractStillFrame(clip.mediaPath, sourceMs)
            if (extractedFile != null) {
                commit { doc ->
                    val tracks = doc.tracks.map { track ->
                        val idx = track.videoClips.indexOfFirst { it.id == selId }
                        if (idx == -1) return@map track
                        val baseClip = track.videoClips[idx]
                        val freezeClip = baseClip.copy(
                            id = newId("frz"),
                            mediaPath = extractedFile.absolutePath,
                            displayName = "${baseClip.displayName} (Freeze)",
                            isImageClip = true,
                            isFreezeFrame = true,
                            sourceDurationMs = 2000L,
                            trimStartMs = 0L,
                            trimEndMs = 2000L,
                            speed = 1f,
                            isMuted = true,
                            timelineStartMs = pos
                        )
                        val mutable = track.videoClips.toMutableList()
                        mutable.add(idx + 1, freezeClip)
                        track.copy(videoClips = if (track.type == TrackType.MAIN_VIDEO) TimelineEngine.packMainTrack(mutable) else mutable)
                    }
                    doc.copy(tracks = tracks)
                }
                _uiState.value = _uiState.value.copy(statusMessage = "Inserted 2s freeze frame")
            } else {
                commit { TimelineEngine.insertFreezeFrame(it, selId, pos, 2000L) }
            }
        }
    }

    private fun extractStillFrame(videoPath: String, timeMs: Long): java.io.File? {
        val retriever = android.media.MediaMetadataRetriever()
        return try {
            retriever.setDataSource(videoPath)
            val bmp = retriever.getFrameAtTime(timeMs.coerceAtLeast(0L) * 1000L, android.media.MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                ?: return null
            val outFile = java.io.File(mediaFileManager.importsDir, "freeze_${System.currentTimeMillis()}_${java.util.UUID.randomUUID().toString().take(6)}.jpg")
            java.io.FileOutputStream(outFile).use { out ->
                bmp.compress(android.graphics.Bitmap.CompressFormat.JPEG, 92, out)
            }
            bmp.recycle()
            outFile
        } catch (_: Exception) {
            null
        } finally {
            runCatching { retriever.release() }
        }
    }

    fun trimSelectedClip(startMs: Long, endMs: Long) {
        val selId = _uiState.value.selectedClipId ?: return
        commit(recordUndo = false) { TimelineEngine.trimVideoClip(it, selId, startMs, endMs) }
    }

    fun trimVideoClipById(clipId: String, startMs: Long, endMs: Long) {
        commit(recordUndo = false) { TimelineEngine.trimVideoClip(it, clipId, startMs, endMs) }
    }

    fun moveVideoClipById(clipId: String, delta: Int) {
        if (delta == 0) return
        commit { TimelineEngine.moveVideoClip(it, clipId, delta) }
    }

    fun trimAudioClip(clipId: String, startMs: Long, endMs: Long) {
        commit(recordUndo = false) { doc ->
            val current = doc.tracks.flatMap { it.audioClips }.firstOrNull { it.id == clipId } ?: return@commit doc
            val safeStart = startMs.coerceIn(0L, current.sourceDurationMs - 200L)
            val safeEnd = endMs.coerceIn(safeStart + 200L, current.sourceDurationMs)
            TimelineEngine.updateAudioClip(doc, current.copy(trimStartMs = safeStart, trimEndMs = safeEnd))
        }
    }

    fun toggleSelectedAudioLoop() {
        updateSelectedAudioClip { it.copy(isLooping = !it.isLooping) }
    }

    fun extractAudioFromSelectedClip() {
        val clip = _uiState.value.selectedVideoClip ?: return
        if (clip.isImageClip || clip.isFreezeFrame) {
            _uiState.value = _uiState.value.copy(statusMessage = "Image clips have no audio track")
            return
        }
        _uiState.value = _uiState.value.copy(isImporting = true)
        viewModelScope.launch(Dispatchers.IO) {
            val outFile = java.io.File(
                mediaFileManager.importsDir,
                "extracted_${System.currentTimeMillis()}_${java.util.UUID.randomUUID().toString().take(6)}.m4a"
            )
            val extractedOk = extractAudioTrackLossless(clip.mediaPath, outFile)
            if (extractedOk && outFile.exists() && outFile.length() > 128L) {
                val meta = mediaImportManager.probeMedia(outFile.absolutePath, isImage = false)
                val peaks = AudioMixer.extractWaveformPeaks(outFile.absolutePath, bucketCount = 44)
                val audioClip = AudioClip(
                    mediaPath = outFile.absolutePath,
                    displayName = "${clip.displayName} Audio",
                    isSfx = false,
                    sourceDurationMs = meta.durationMs,
                    trimStartMs = clip.trimStartMs.coerceIn(0L, (meta.durationMs - 200L).coerceAtLeast(0L)),
                    trimEndMs = clip.trimEndMs.coerceIn(200L, meta.durationMs),
                    timelineStartMs = clip.timelineStartMs,
                    volume = clip.volume,
                    waveformPeaks = peaks
                )
                commit { doc ->
                    val mutedDoc = TimelineEngine.updateVideoClip(doc, { it.copy(isMuted = true) }, clip.id)
                    TimelineEngine.addAudioClip(mutedDoc, audioClip)
                }
                _uiState.value = _uiState.value.copy(
                    isImporting = false,
                    selectedAudioClipId = audioClip.id,
                    activeTool = "AUDIO",
                    statusMessage = "Extracted audio to Music track"
                )
            } else {
                runCatching { outFile.delete() }
                _uiState.value = _uiState.value.copy(
                    isImporting = false,
                    statusMessage = "No audio track found in selected video"
                )
            }
        }
    }

    private fun extractAudioTrackLossless(inputPath: String, outputFile: java.io.File): Boolean {
        val extractor = android.media.MediaExtractor()
        var muxer: android.media.MediaMuxer? = null
        return try {
            extractor.setDataSource(inputPath)
            var audioIdx = -1
            var format: android.media.MediaFormat? = null
            for (i in 0 until extractor.trackCount) {
                val fmt = extractor.getTrackFormat(i)
                val mime = fmt.getString(android.media.MediaFormat.KEY_MIME) ?: ""
                if (mime.startsWith("audio/")) {
                    audioIdx = i
                    format = fmt
                    break
                }
            }
            if (audioIdx == -1 || format == null) return false
            extractor.selectTrack(audioIdx)
            muxer = android.media.MediaMuxer(outputFile.absolutePath, android.media.MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            val muxTrack = muxer.addTrack(format)
            muxer.start()
            val maxBuf = if (format.containsKey(android.media.MediaFormat.KEY_MAX_INPUT_SIZE)) {
                format.getInteger(android.media.MediaFormat.KEY_MAX_INPUT_SIZE).coerceAtLeast(65536)
            } else 256 * 1024
            val buffer = java.nio.ByteBuffer.allocate(maxBuf)
            val info = android.media.MediaCodec.BufferInfo()
            while (true) {
                info.offset = 0
                val sampleSize = extractor.readSampleData(buffer, 0)
                if (sampleSize < 0) break
                info.size = sampleSize
                info.presentationTimeUs = extractor.sampleTime.coerceAtLeast(0L)
                val sampleFlags = extractor.sampleFlags
                info.flags = if ((sampleFlags and android.media.MediaExtractor.SAMPLE_FLAG_SYNC) != 0) {
                    android.media.MediaCodec.BUFFER_FLAG_KEY_FRAME
                } else 0
                muxer.writeSampleData(muxTrack, buffer, info)
                extractor.advance()
            }
            true
        } catch (_: Exception) {
            false
        } finally {
            runCatching { muxer?.stop() }
            runCatching { muxer?.release() }
            runCatching { extractor.release() }
        }
    }

    fun setSelectedSpeed(speed: Float) {
        val selId = _uiState.value.selectedClipId ?: return
        commit { ClipManager.setSpeed(it, selId, speed) }
    }

    fun toggleSelectedMute() {
        val selId = _uiState.value.selectedClipId ?: return
        commit { ClipManager.toggleMute(it, selId) }
    }

    fun rotateSelected90() {
        val selId = _uiState.value.selectedClipId ?: return
        commit { ClipManager.rotate90(it, selId) }
    }

    fun flipSelectedH() {
        val selId = _uiState.value.selectedClipId ?: return
        commit { ClipManager.flipHorizontal(it, selId) }
    }

    fun setSelectedFilter(filter: ImageFilterPreset) {
        val selId = _uiState.value.selectedClipId ?: return
        commit { ClipManager.setFilter(it, selId, filter) }
    }

    fun setSelectedAdjustments(brightness: Float? = null, contrast: Float? = null, saturation: Float? = null, blur: Float? = null) {
        val selId = _uiState.value.selectedClipId ?: return
        commit(recordUndo = false) { ClipManager.setAdjustments(it, selId, brightness, contrast, saturation, blur) }
    }

    fun setSelectedTransition(transition: TransitionType) {
        val selId = _uiState.value.selectedClipId ?: return
        commit { ClipManager.setTransition(it, selId, transition) }
    }

    fun applyFilterToAllMainClips(filter: ImageFilterPreset) {
        commit { doc ->
            doc.copy(
                tracks = doc.tracks.map { track ->
                    if (track.type == TrackType.MAIN_VIDEO) {
                        track.copy(videoClips = track.videoClips.map { it.copy(filterPreset = filter) })
                    } else track
                }
            )
        }
        _uiState.value = _uiState.value.copy(statusMessage = "Applied ${filter.label} to all main clips")
    }

    fun applyTransitionToAllMainClips(transition: TransitionType, durationMs: Long? = null) {
        commit { doc ->
            doc.copy(
                tracks = doc.tracks.map { track ->
                    if (track.type == TrackType.MAIN_VIDEO) {
                        track.copy(
                            videoClips = track.videoClips.map {
                                it.copy(
                                    transitionIn = transition,
                                    transitionDurationMs = durationMs ?: it.transitionDurationMs
                                )
                            }
                        )
                    } else track
                }
            )
        }
        _uiState.value = _uiState.value.copy(statusMessage = "Applied ${transition.label} transition to all clips")
    }

    fun setCropModeActive(active: Boolean) {
        _uiState.value = _uiState.value.copy(isCropModeActive = active)
    }

    fun commitSelectedVideoCrop(left: Float, top: Float, right: Float, bottom: Float, exitCropMode: Boolean = true) {
        val selId = _uiState.value.selectedClipId ?: return
        val safe = com.example.core.rendering.CropGeometry.clampRect(
            com.example.core.rendering.NormalizedCropRect(left, top, right, bottom)
        )
        commit(recordUndo = exitCropMode) { doc ->
            TimelineEngine.updateVideoClip(doc, { clip ->
                clip.copy(
                    cropLeft = safe.left,
                    cropTop = safe.top,
                    cropRight = safe.right,
                    cropBottom = safe.bottom
                )
            }, selId)
        }
        if (exitCropMode) {
            _uiState.value = _uiState.value.copy(
                isCropModeActive = false,
                statusMessage = "Video crop applied (${(safe.width * 100).toInt()}% × ${(safe.height * 100).toInt()}%)"
            )
        }
    }

    fun updateSelectedVideoClip(recordUndo: Boolean = false, transform: (VideoClip) -> VideoClip) {
        val selId = _uiState.value.selectedClipId ?: return
        commit(recordUndo = recordUndo) { TimelineEngine.updateVideoClip(it, transform, selId) }
    }

    fun moveOverlayClipBy(clipId: String, dxFraction: Float, dyFraction: Float) {
        transformOverlayClip(clipId, dxFraction, dyFraction, 1f, 0f)
    }

    fun transformOverlayClip(
        clipId: String,
        dxFraction: Float,
        dyFraction: Float,
        scaleFactor: Float,
        rotationDeltaDeg: Float
    ) {
        commit(recordUndo = false) { doc ->
            TimelineEngine.updateVideoClip(doc, { c ->
                val curDeg = c.keyframes.lastOrNull()?.rotationDeg
                val nextScale = (c.pipScale * scaleFactor).coerceIn(0.15f, 1.5f)
                val nextRot = (curDeg ?: 0f) + rotationDeltaDeg
                val updatedKfs = if (c.keyframes.isNotEmpty() && rotationDeltaDeg != 0f) {
                    c.keyframes.map { it.copy(rotationDeg = it.rotationDeg + rotationDeltaDeg) }
                } else c.keyframes
                c.copy(
                    pipX = (c.pipX + dxFraction).coerceIn(0.05f, 0.95f),
                    pipY = (c.pipY + dyFraction).coerceIn(0.05f, 0.95f),
                    pipScale = nextScale,
                    rotationQuarterTurns = if (updatedKfs === c.keyframes && rotationDeltaDeg != 0f) {
                        c.rotationQuarterTurns
                    } else c.rotationQuarterTurns,
                    keyframes = if (rotationDeltaDeg != 0f && c.keyframes.isEmpty()) {
                        listOf(
                            Keyframe(
                                timeOffsetMs = 0L,
                                x = (c.pipX + dxFraction).coerceIn(0.05f, 0.95f),
                                y = (c.pipY + dyFraction).coerceIn(0.05f, 0.95f),
                                scale = nextScale,
                                rotationDeg = nextRot,
                                opacity = c.opacity
                            )
                        )
                    } else updatedKfs
                )
            }, clipId)
        }
    }

    fun addKeyframeAtPlayhead(scale: Float = 1.15f) {
        val pos = playhead.positionMs.value
        val selTextId = _uiState.value.selectedTextClipId
        if (selTextId != null) {
            var addedOffset = 0L
            commit { doc ->
                val curText = doc.tracks.flatMap { it.textClips }.firstOrNull { it.id == selTextId } ?: return@commit doc
                val offset = (pos - curText.timelineStartMs).coerceIn(0L, curText.durationMs)
                addedOffset = offset
                val kf = Keyframe(
                    timeOffsetMs = offset,
                    x = curText.x,
                    y = curText.y,
                    scale = scale,
                    rotationDeg = curText.rotationDeg,
                    opacity = curText.opacity,
                    easing = KeyframeEasing.EASE_IN_OUT
                )
                TimelineEngine.updateTextClip(doc, curText.copy(keyframes = (curText.keyframes + kf).sortedBy { k -> k.timeOffsetMs }))
            }
            _uiState.value = _uiState.value.copy(statusMessage = "Text keyframe added at ${addedOffset}ms")
            return
        }
        val selId = _uiState.value.selectedClipId
        if (selId != null) {
            var addedOffset = 0L
            commit { doc ->
                val clip = ClipManager.findClip(doc, selId) ?: return@commit doc
                val offset = (pos - clip.timelineStartMs).coerceIn(0L, clip.effectiveDurationMs)
                addedOffset = offset
                val kf = Keyframe(
                    timeOffsetMs = offset,
                    x = clip.pipX,
                    y = clip.pipY,
                    scale = scale,
                    opacity = clip.opacity,
                    easing = KeyframeEasing.EASE_IN_OUT
                )
                TimelineEngine.updateVideoClip(doc, { c -> c.copy(keyframes = (c.keyframes + kf).sortedBy { k -> k.timeOffsetMs }) }, selId)
            }
            _uiState.value = _uiState.value.copy(statusMessage = "Keyframe added at ${addedOffset}ms")
        } else {
            _uiState.value = _uiState.value.copy(statusMessage = "Select a video or text clip first")
        }
    }

    fun clearKeyframesOnSelected() {
        val selTextId = _uiState.value.selectedTextClipId
        if (selTextId != null) {
            commit { doc ->
                val curText = doc.tracks.flatMap { it.textClips }.firstOrNull { it.id == selTextId } ?: return@commit doc
                TimelineEngine.updateTextClip(doc, curText.copy(keyframes = emptyList()))
            }
            _uiState.value = _uiState.value.copy(statusMessage = "Cleared text keyframes")
            return
        }
        val selId = _uiState.value.selectedClipId ?: return
        commit { TimelineEngine.updateVideoClip(it, { c -> c.copy(keyframes = emptyList()) }, selId) }
        _uiState.value = _uiState.value.copy(statusMessage = "Cleared clip keyframes")
    }

    // --- Text & Subtitles ---
    fun addTextOverlay(text: String = "MEME CAPTION", isSubtitle: Boolean = false, fontId: String = "anton") {
        val start = playhead.positionMs.value
        val clip = TextOverlayClip(
            text = text,
            isSubtitle = isSubtitle,
            timelineStartMs = start,
            durationMs = 3000L,
            y = if (isSubtitle) 0.82f else 0.16f,
            fontId = fontId,
            backgroundColorHex = if (isSubtitle) 0xBB0A0D16L else 0x00000000L,
            animationPreset = if (isSubtitle) CaptionAnimationPreset.FADE else CaptionAnimationPreset.POP_IN
        )
        commit { TimelineEngine.addTextClip(it, clip) }
        _uiState.value = _uiState.value.copy(selectedTextClipId = clip.id, activeTool = "TEXT")
    }

    fun updateSelectedTextClip(transform: (TextOverlayClip) -> TextOverlayClip) {
        val selId = _uiState.value.selectedTextClipId ?: return
        commit(recordUndo = false) { doc ->
            val current = doc.tracks.flatMap { it.textClips }.firstOrNull { it.id == selId } ?: return@commit doc
            TimelineEngine.updateTextClip(doc, transform(current))
        }
    }

    fun duplicateSelectedTextClip() {
        val sel = _uiState.value.selectedTextClip ?: return
        val copy = sel.copy(
            id = com.example.core.common.newId("tclip"),
            y = (sel.y + 0.08f).coerceAtMost(0.92f)
        )
        commit { doc -> TimelineEngine.addTextClip(doc, copy) }
        _uiState.value = _uiState.value.copy(selectedTextClipId = copy.id, statusMessage = "Duplicated caption")
    }

    fun snapSelectedTextStartToPlayhead() {
        val selId = _uiState.value.selectedTextClipId ?: return
        val now = playhead.positionMs.value
        commit { doc ->
            val current = doc.tracks.flatMap { it.textClips }.firstOrNull { it.id == selId } ?: return@commit doc
            TimelineEngine.updateTextClip(doc, current.copy(timelineStartMs = now.coerceAtLeast(0L)))
        }
        _uiState.value = _uiState.value.copy(statusMessage = "Caption start snapped to ${com.example.core.common.formatTimeMs(now)}")
    }

    fun importSrtSubtitles(rawSrt: String, defaultFontId: String = "noto_sans_telugu"): Int {
        val parsed = com.example.core.video.SrtSubtitleCodec.parseSrt(rawSrt, defaultFontId = defaultFontId)
        if (parsed.isEmpty()) {
            _uiState.value = _uiState.value.copy(statusMessage = "No valid SRT cues found")
            return 0
        }
        commit { doc ->
            var next = doc
            parsed.forEach { clip -> next = TimelineEngine.addTextClip(next, clip) }
            next
        }
        _uiState.value = _uiState.value.copy(
            selectedTextClipId = parsed.first().id,
            activeTool = "TEXT",
            statusMessage = "Imported ${parsed.size} SRT subtitle cue(s)"
        )
        return parsed.size
    }

    fun exportSrtSubtitles(): String {
        val clips = _uiState.value.project.tracks.flatMap { it.textClips }
        return com.example.core.video.SrtSubtitleCodec.exportSrt(clips)
    }

    fun snapSelectedTextEndToPlayhead() {
        val selId = _uiState.value.selectedTextClipId ?: return
        val now = playhead.positionMs.value
        commit { doc ->
            val current = doc.tracks.flatMap { it.textClips }.firstOrNull { it.id == selId } ?: return@commit doc
            val newDur = (now - current.timelineStartMs).coerceAtLeast(400L)
            TimelineEngine.updateTextClip(doc, current.copy(durationMs = newDur))
        }
        _uiState.value = _uiState.value.copy(statusMessage = "Caption end snapped to ${com.example.core.common.formatTimeMs(now)}")
    }

    fun spanSelectedTextFullTimeline() {
        val selId = _uiState.value.selectedTextClipId ?: return
        val total = _uiState.value.totalDurationMs.coerceAtLeast(1000L)
        commit { doc ->
            val current = doc.tracks.flatMap { it.textClips }.firstOrNull { it.id == selId } ?: return@commit doc
            TimelineEngine.updateTextClip(doc, current.copy(timelineStartMs = 0L, durationMs = total))
        }
        _uiState.value = _uiState.value.copy(statusMessage = "Caption set to full video duration")
    }

    fun moveTextClipBy(clipId: String, dxFraction: Float, dyFraction: Float) {
        transformTextClip(clipId, dxFraction, dyFraction, 1f, 0f)
    }

    fun transformTextClip(
        clipId: String,
        dxFraction: Float,
        dyFraction: Float,
        scaleFactor: Float,
        rotationDeltaDeg: Float
    ) {
        commit(recordUndo = false) { doc ->
            val current = doc.tracks.flatMap { it.textClips }.firstOrNull { it.id == clipId } ?: return@commit doc
            TimelineEngine.updateTextClip(
                doc,
                current.copy(
                    x = (current.x + dxFraction).coerceIn(0.05f, 0.95f),
                    y = (current.y + dyFraction).coerceIn(0.05f, 0.95f),
                    scale = (current.scale * scaleFactor).coerceIn(0.4f, 3.0f),
                    rotationDeg = current.rotationDeg + rotationDeltaDeg
                )
            )
        }
    }

    // --- Audio ---
    fun updateSelectedAudioClip(transform: (AudioClip) -> AudioClip) {
        val selId = _uiState.value.selectedAudioClipId ?: return
        commit(recordUndo = false) { doc ->
            val current = doc.tracks.flatMap { it.audioClips }.firstOrNull { it.id == selId } ?: return@commit doc
            TimelineEngine.updateAudioClip(doc, transform(current))
        }
    }

    fun toggleSelectedAudioMute() {
        updateSelectedAudioClip { it.copy(isMuted = !it.isMuted) }
    }

    fun toggleTrackMute(trackId: String) {
        commit { TrackManager.toggleTrackMute(it, trackId) }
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

    fun toggleSafeArea() {
        val cur = _uiState.value.project
        val nextPreset = if (cur.safeAreaPreset == SafeAreaPreset.NONE && !cur.showSafeArea) {
            SafeAreaPreset.IG_REEL
        } else {
            val entries = SafeAreaPreset.entries
            val nextIdx = (entries.indexOf(cur.safeAreaPreset) + 1) % entries.size
            entries[nextIdx]
        }
        setSafeAreaPreset(nextPreset)
    }

    fun setSafeAreaPreset(preset: SafeAreaPreset) {
        commit(recordUndo = false) {
            it.copy(
                safeAreaPreset = preset,
                showSafeArea = preset != SafeAreaPreset.NONE
            )
        }
        _uiState.value = _uiState.value.copy(statusMessage = "Safe Zone: ${preset.label}")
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

    fun toggleLoopPlayback() {
        val next = !_uiState.value.isLoopPlayback
        _uiState.value = _uiState.value.copy(
            isLoopPlayback = next,
            statusMessage = if (next) "Loop playback ON" else "Loop playback OFF"
        )
    }

    fun stepFrame(deltaFrames: Int) {
        val fps = _uiState.value.project.fps.coerceIn(15, 60)
        val frameMs = (1000L / fps).coerceAtLeast(16L)
        val total = maxOf(_uiState.value.totalDurationMs, 10_000L)
        val next = (playhead.positionMs.value + deltaFrames * frameMs).coerceIn(0L, total)
        playhead.setPlaying(false)
        playhead.seekTo(next, total)
    }

    fun jumpToPrevBeat() {
        val beats = _uiState.value.project.beatMarkersMs.sorted()
        if (beats.isEmpty()) return
        val cur = playhead.positionMs.value
        val target = beats.lastOrNull { it < cur - 40L } ?: beats.last()
        playhead.seekTo(target, maxOf(_uiState.value.totalDurationMs, 10_000L))
    }

    fun jumpToNextBeat() {
        val beats = _uiState.value.project.beatMarkersMs.sorted()
        if (beats.isEmpty()) return
        val cur = playhead.positionMs.value
        val target = beats.firstOrNull { it > cur + 40L } ?: beats.first()
        playhead.seekTo(target, maxOf(_uiState.value.totalDurationMs, 10_000L))
    }

    fun toggleBlurredBg() {
        commit { it.copy(blurredBgEnabled = !it.blurredBgEnabled) }
    }

    fun toggleAutoDuckMusic() {
        commit { it.copy(autoDuckMusic = !it.autoDuckMusic) }
        _uiState.value = _uiState.value.copy(
            statusMessage = if (_uiState.value.project.autoDuckMusic) {
                "Auto-ducking ON: music lowers under voice/SFX"
            } else {
                "Auto-ducking OFF"
            }
        )
    }

    fun addBeatMarkerAtPlayhead() {
        val pos = playhead.positionMs.value
        commit { doc ->
            val existsNearby = doc.beatMarkersMs.any { kotlin.math.abs(it - pos) < 80L }
            if (existsNearby) doc else doc.copy(beatMarkersMs = (doc.beatMarkersMs + pos).sorted())
        }
        _uiState.value = _uiState.value.copy(statusMessage = "Beat marker at ${com.example.core.common.formatTimeMs(pos)}")
    }

    fun clearBeatMarkers() {
        commit { it.copy(beatMarkersMs = emptyList()) }
        _uiState.value = _uiState.value.copy(statusMessage = "Cleared beat markers")
    }

    fun setSelectedChromaKey(
        enabled: Boolean? = null,
        colorHex: Long? = null,
        similarity: Float? = null
    ) {
        val selId = _uiState.value.selectedClipId ?: return
        commit(recordUndo = enabled != null) { doc ->
            TimelineEngine.updateVideoClip(doc, { clip ->
                clip.copy(
                    chromaKeyEnabled = enabled ?: clip.chromaKeyEnabled,
                    chromaKeyColorHex = colorHex ?: clip.chromaKeyColorHex,
                    chromaKeySimilarity = (similarity ?: clip.chromaKeySimilarity).coerceIn(0.05f, 0.85f)
                )
            }, selId)
        }
    }

    fun setSelectedAudioVoiceEffect(preset: VoiceEffectPreset) {
        val selId = _uiState.value.selectedAudioClipId ?: return
        commit { doc ->
            val current = doc.tracks.flatMap { it.audioClips }.firstOrNull { it.id == selId } ?: return@commit doc
            TimelineEngine.updateAudioClip(doc, current.copy(voiceEffect = preset))
        }
        _uiState.value = _uiState.value.copy(statusMessage = "Voice FX: ${preset.label}")
    }

    fun importVoiceOverFile(file: java.io.File, fallbackDurationMs: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                val probed = mediaImportManager.probeMedia(file.absolutePath, isImage = false).durationMs
                val durationMs = maxOf(probed, fallbackDurationMs, 300L)
                val peaks = AudioMixer.extractWaveformPeaks(file.absolutePath, bucketCount = 44)
                val clip = AudioClip(
                    mediaPath = file.absolutePath,
                    displayName = "Voice-Over",
                    isSfx = true,
                    isVoiceOver = true,
                    sourceDurationMs = durationMs,
                    trimEndMs = durationMs,
                    timelineStartMs = playhead.positionMs.value,
                    waveformPeaks = peaks
                )
                commit { TimelineEngine.addAudioClip(it, clip) }
                _uiState.value = _uiState.value.copy(
                    selectedAudioClipId = clip.id,
                    activeTool = "AUDIO",
                    statusMessage = "Added voice-over (${com.example.core.common.formatTimeMs(durationMs)})"
                )
            }.onFailure {
                _uiState.value = _uiState.value.copy(statusMessage = "Could not import voice-over")
            }
        }
    }

    fun setStatusMessage(message: String) {
        _uiState.value = _uiState.value.copy(statusMessage = message)
    }

    fun saveProjectNow() {
        val doc = _uiState.value.project
        _uiState.value = _uiState.value.copy(isSaved = false)
        viewModelScope.launch(Dispatchers.IO) {
            val saved = runCatching {
                projectRepository.saveVideoProject(doc, isAutosave = false)
            }.isSuccess
            _uiState.value = _uiState.value.copy(
                isSaved = saved,
                statusMessage = if (saved) "Video project saved locally" else "Could not save project"
            )
        }
    }

    fun startExport(config: VideoExportConfig, customFonts: List<AppFont>) {
        if (exportEngine.exportState.value is ExportState.Running) return
        val doc = _uiState.value.project
        exportEngine.startVideoExport(
            project = doc,
            config = config,
            customFonts = customFonts,
            scope = viewModelScope
        ) { outPath, uri, size, resLabel ->
            viewModelScope.launch(Dispatchers.IO) {
                exportHistoryRepository.recordExport(
                    projectId = doc.projectId,
                    projectTitle = doc.title,
                    outputPath = outPath,
                    contentUri = uri,
                    mimeType = "video/mp4",
                    formatLabel = "MP4 (H.264)",
                    resolutionLabel = resLabel,
                    fileSizeBytes = size
                )
            }
        }
    }

    fun reverseSelectedClip(audioMode: com.example.core.video.ReverseAudioMode) {
        if (reverseJob?.isActive == true) return
        val clip = _uiState.value.selectedVideoClip ?: return
        if (clip.isImageClip || clip.isFreezeFrame) {
            _uiState.value = _uiState.value.copy(statusMessage = "Select a video clip to reverse")
            return
        }
        val durationMs = (clip.trimEndMs - clip.trimStartMs).coerceAtLeast(0L)
        if (!com.example.core.video.ReverseVideoEngine.isDurationSafeForOfflineReverse(durationMs)) {
            _uiState.value = _uiState.value.copy(
                statusMessage = "Trim or split clip to 60s or less for offline reverse"
            )
            return
        }
        playhead.setPlaying(false)
        val outFile = java.io.File(mediaFileManager.importsDir, "reversed_${System.currentTimeMillis()}.mp4")
        val tempDir = mediaFileManager.shareCacheDir.parentFile ?: mediaFileManager.importsDir
        _uiState.value = _uiState.value.copy(reverseProgressPercent = 2, reverseStageLabel = "Preparing offline reverse…")

        reverseJob = viewModelScope.launch(Dispatchers.IO) {
            try {
                val res = com.example.core.video.ReverseVideoEngine.reverseVideoToMp4(
                    sourceFile = java.io.File(clip.mediaPath),
                    outputFile = outFile,
                    tempDir = tempDir,
                    config = com.example.core.video.ReverseVideoEngine.ReverseConfig(
                        trimStartMs = clip.trimStartMs,
                        trimEndMs = clip.trimEndMs,
                        fps = 24,
                        maxLongSidePx = 720,
                        audioMode = audioMode
                    ),
                    onProgress = { pct, stage ->
                        _uiState.value = _uiState.value.copy(
                            reverseProgressPercent = pct,
                            reverseStageLabel = stage
                        )
                    }
                )
                val finalDuration = res.durationMs.coerceAtLeast(200L)
                kotlinx.coroutines.withContext(Dispatchers.Main) {
                    commit { proj ->
                        proj.copy(
                            tracks = proj.tracks.map { track ->
                                track.copy(
                                    videoClips = track.videoClips.map { c ->
                                        if (c.id == clip.id) {
                                            c.copy(
                                                mediaPath = res.outputFile.absolutePath,
                                                displayName = "${c.displayName.take(12)} (Rev)",
                                                sourceDurationMs = finalDuration,
                                                trimStartMs = 0L,
                                                trimEndMs = finalDuration,
                                                isMuted = !res.hasReversedAudio
                                            )
                                        } else c
                                    }
                                )
                            }
                        )
                    }
                    _uiState.value = _uiState.value.copy(
                        reverseProgressPercent = null,
                        reverseStageLabel = null,
                        statusMessage = if (res.hasReversedAudio) {
                            "Reversed video + audio (${res.frameCount} frames)"
                        } else {
                            "Reversed video (${res.frameCount} frames, muted)"
                        }
                    )
                }
            } catch (_: kotlinx.coroutines.CancellationException) {
                runCatching { outFile.delete() }
                kotlinx.coroutines.withContext(Dispatchers.Main) {
                    _uiState.value = _uiState.value.copy(
                        reverseProgressPercent = null,
                        reverseStageLabel = null,
                        statusMessage = "Reverse cancelled and temp files cleaned"
                    )
                }
            } catch (t: Throwable) {
                runCatching { outFile.delete() }
                kotlinx.coroutines.withContext(Dispatchers.Main) {
                    _uiState.value = _uiState.value.copy(
                        reverseProgressPercent = null,
                        reverseStageLabel = null,
                        statusMessage = t.localizedMessage ?: "Reverse video failed on this codec"
                    )
                }
            }
        }
    }

    fun cancelReverse() {
        reverseJob?.cancel()
        reverseJob = null
    }

    fun startAnimatedExport(
        context: android.content.Context,
        format: com.example.core.export.AnimatedExportFormat,
        startMs: Long,
        durationMs: Long,
        fps: Int,
        saveToGallery: Boolean,
        customFonts: List<AppFont>
    ) {
        val doc = _uiState.value.project
        val appContext = context.applicationContext
        animatedExportJob?.cancel()
        _animatedExportState.value = ExportState.Running(5, "Preparing ${format.label}...")
        animatedExportJob = viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                val outFile = mediaFileManager.createExportFile(doc.title, format.extension)
                com.example.core.export.AnimatedMediaEncoder.exportAnimatedVideoClip(
                    context = appContext,
                    project = doc,
                    outputFile = outFile,
                    format = format,
                    startTimelineMs = startMs,
                    durationMs = durationMs,
                    fps = fps,
                    customFonts = customFonts
                ) { pct, stage ->
                    _animatedExportState.value = ExportState.Running(pct, stage)
                }
                val size = outFile.length()
                val resLabel = if (format == com.example.core.export.AnimatedExportFormat.ANIMATED_WEBP) "512×512" else "360px"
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
                _animatedExportState.value = ExportState.Success(
                    outputPath = outFile.absolutePath,
                    contentUri = galleryUri,
                    fileSizeBytes = size,
                    mimeType = format.mimeType,
                    formatLabel = format.label,
                    resolutionLabel = resLabel
                )
            }.onFailure { err ->
                if (err is kotlinx.coroutines.CancellationException) throw err
                _animatedExportState.value = ExportState.Error(err.localizedMessage ?: "Animated export failed")
            }
        }
    }

    fun cancelExport() {
        animatedExportJob?.cancel()
        animatedExportJob = null
        _animatedExportState.value = null
        exportEngine.cancelExport()
    }

    fun resetExportState() {
        _animatedExportState.value = null
        exportEngine.resetState()
    }
    fun clearStatus() { _uiState.value = _uiState.value.copy(statusMessage = null) }

    private fun scheduleAutosave(doc: VideoProjectDocument) {
        _uiState.value = _uiState.value.copy(isSaved = false)
        autosaveJob?.cancel()
        autosaveJob = viewModelScope.launch(Dispatchers.IO) {
            delay(700L)
            val saved = runCatching {
                projectRepository.saveVideoProject(doc, isAutosave = true)
                preferences.setLastAutosaveProjectId(doc.projectId)
            }.isSuccess
            if (saved && _uiState.value.project.projectId == doc.projectId) {
                _uiState.value = _uiState.value.copy(isSaved = true)
            }
        }
    }
}
