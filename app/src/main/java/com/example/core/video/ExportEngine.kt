package com.example.core.video

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.os.StatFs
import androidx.media3.common.C
import androidx.media3.common.Effect
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.SpeedParameters
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.SonicAudioProcessor
import androidx.media3.common.audio.SpeedProvider
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.Contrast
import androidx.media3.effect.Crop
import androidx.media3.effect.HslAdjustment
import androidx.media3.effect.OverlayEffect
import androidx.media3.effect.Presentation
import androidx.media3.effect.RgbAdjustment
import androidx.media3.effect.RgbFilter
import androidx.media3.effect.ScaleAndRotateTransformation
import androidx.media3.effect.TextureOverlay
import androidx.media3.transformer.Composition
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.EditedMediaItemSequence
import androidx.media3.transformer.Effects
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.ProgressHolder
import androidx.media3.transformer.Transformer
import com.example.core.storage.MediaFileManager
import com.example.domain.model.AppFont
import com.example.domain.model.ExportState
import com.example.domain.model.ImageFilterPreset
import com.example.domain.model.TrackType
import com.example.domain.model.VideoClip
import com.example.domain.model.VideoExportConfig
import com.example.domain.model.VideoProjectDocument
import com.example.domain.model.VoiceEffectPreset
import com.google.common.collect.ImmutableList
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.atomic.AtomicLong
import kotlin.math.abs

/**
 * Brahmi Meme Studio multi-track Media3 Transformer ExportEngine.
 *
 * Supports:
 * - Main video sequence with trim, speed, crop, rotate, flip, brightness, contrast, saturation, filters
 * - Multi-track PiP video & image overlays via VideoCompositorBuilder with accurate timeline offset gaps
 * - Freeze-frame extraction to real still JPEG frames when needed
 * - Multi-track audio mixing (main audio + background music + SFX) with EnvelopeGainAudioProcessor
 * - Frame-accurate composition-level animated captions via AnimatedTextOverlayRenderer
 * - Generation-safe cancellation (eliminating cancel/restart race conditions)
 */
@UnstableApi
class ExportEngine(
    private val context: Context,
    private val mediaFileManager: MediaFileManager
) {
    private class ActiveSession(
        val generation: Long,
        var transformer: Transformer? = null,
        var textOverlay: AnimatedTextOverlayRenderer? = null,
        val tempFiles: MutableList<File> = mutableListOf(),
        var progressRunnable: Runnable? = null
    )

    private val mainHandler = Handler(Looper.getMainLooper())
    private val generationCounter = AtomicLong(0L)
    @Volatile
    private var activeSession: ActiveSession? = null

    private val _exportState = MutableStateFlow<ExportState>(ExportState.Idle)
    val exportState: StateFlow<ExportState> = _exportState.asStateFlow()

    fun resetState() {
        _exportState.value = ExportState.Idle
    }

    fun startVideoExport(
        project: VideoProjectDocument,
        config: VideoExportConfig,
        customFonts: List<AppFont>,
        scope: CoroutineScope,
        onExportCompleted: ((outputPath: String, contentUri: String?, sizeBytes: Long, resLabel: String) -> Unit)? = null
    ) {
        val mainTrack = project.tracks.firstOrNull { it.type == TrackType.MAIN_VIDEO }
        val mainClips = mainTrack?.videoClips?.filter { File(it.mediaPath).exists() }.orEmpty()
        if (mainClips.isEmpty()) {
            _exportState.value = ExportState.Error("Add at least one video clip to export MP4.")
            return
        }

        // Pre-flight storage check (require estimated size + 25 MB safety headroom)
        val totalDurationMs = TimelineEngine.computeTotalDurationMs(project).coerceAtLeast(1000L)
        val estimatedBytes = config.estimateSizeBytes(totalDurationMs)
        val availableBytes = queryAvailableStorageBytes()
        if (availableBytes > 0L && availableBytes < estimatedBytes + 25L * 1024L * 1024L) {
            _exportState.value = ExportState.Error(
                "Insufficient storage space. Free up space and retry export."
            )
            return
        }

        // Cancel any prior export safely using captured session reference so it cannot touch this new session
        cancelExport()

        val myGen = generationCounter.incrementAndGet()
        val session = ActiveSession(generation = myGen)
        activeSession = session

        val outputFile = mediaFileManager.createExportFile(project.title, "mp4")
        val (targetW, targetH) = computeExportDimensions(
            canvasWidthPx = project.canvasWidthPx,
            canvasHeightPx = project.canvasHeightPx,
            resolution = config.resolution
        )
        val resLabel = "${targetW}×${targetH} • ${config.fps}fps"

        val sequences = mutableListOf<EditedMediaItemSequence>()
        val overlaySpecs = mutableListOf<CompositedOverlaySpec>()

        // 1. Sequence 0: Main video track
        val mainEditedItems = mainClips.map { clip ->
            buildEditedVideoItem(clip, config.fps, muteTrack = mainTrack?.isMuted == true, session = session)
        }
        @Suppress("DEPRECATION")
        sequences.add(EditedMediaItemSequence.Builder(mainEditedItems).build())

        // 2. Additional Overlay Video & Image PiP Sequences
        // Group clips into non-overlapping lanes and insert transparent PNG gaps so frames align to timelineStartMs.
        val overlayTracks = project.tracks.filter {
            (it.type == TrackType.OVERLAY_VIDEO || it.type == TrackType.OVERLAY_IMAGE) && !it.isHidden
        }
        overlayTracks.forEach { track ->
            val validOverlays = track.videoClips
                .filter { File(it.mediaPath).exists() }
                .sortedBy { it.timelineStartMs }
            if (validOverlays.isEmpty()) return@forEach

            val lanes = mutableListOf<MutableList<VideoClip>>()
            validOverlays.forEach { oc ->
                val lane = lanes.firstOrNull { existing -> existing.last().timelineEndMs <= oc.timelineStartMs }
                if (lane != null) {
                    lane.add(oc)
                } else {
                    lanes.add(mutableListOf(oc))
                }
            }

            lanes.forEach { laneClips ->
                val inputId = sequences.size
                val overlayItems = mutableListOf<EditedMediaItem>()
                var cursorMs = 0L
                laneClips.forEach { oc ->
                    val gapMs = oc.timelineStartMs - cursorMs
                    if (gapMs > 40L) {
                        val gapPng = ensureTransparentGapPng(session)
                        if (gapPng != null) {
                            overlayItems.add(
                                EditedMediaItem.Builder(MediaItem.fromUri(Uri.fromFile(gapPng)))
                                    .setRemoveAudio(true)
                                    .setDurationUs(gapMs * 1000L)
                                    .setFrameRate(config.fps)
                                    .build()
                            )
                            cursorMs = oc.timelineStartMs
                        }
                    }
                    overlaySpecs.add(CompositedOverlaySpec(inputId = inputId, clip = oc))
                    overlayItems.add(
                        buildEditedVideoItem(oc, config.fps, muteTrack = track.isMuted || oc.isMuted, session = session, isOverlay = true)
                    )
                    cursorMs = maxOf(cursorMs, oc.timelineEndMs)
                }
                if (overlayItems.isNotEmpty()) {
                    @Suppress("DEPRECATION")
                    sequences.add(EditedMediaItemSequence.Builder(overlayItems).build())
                }
            }
        }

        // 3. Additional Mixed Audio Sequences (Background Music & Sound Effects)
        // Prepends a real silent PCM WAV gap whenever timelineStartMs > 0 so audio starts on beat.
        val duckWindows = AudioMixingMath.collectDuckWindows(project)
        val audioClips = AudioMixingMath.collectExportableAudioClips(project)
            .filter { File(it.mediaPath).exists() }
        audioClips.forEach { ac ->
            val audioItems = mutableListOf<EditedMediaItem>()
            if (ac.timelineStartMs > 50L) {
                val silenceFile = createSilentWavFile(ac.timelineStartMs)
                if (silenceFile != null) {
                    session.tempFiles.add(silenceFile)
                    audioItems.add(
                        EditedMediaItem.Builder(MediaItem.fromUri(Uri.fromFile(silenceFile)))
                            .setRemoveVideo(true)
                            .build()
                    )
                }
            }
            val clipDurMs = ac.effectiveDurationMs.coerceAtLeast(100L)
            val remainingProjectMs = (totalDurationMs - ac.timelineStartMs).coerceAtLeast(clipDurMs)
            val targetTotalMs = if (ac.isLooping) remainingProjectMs else clipDurMs
            var addedMs = 0L
            var loopIdx = 0
            while (addedMs < targetTotalMs && loopIdx < 32) {
                val segLenMs = minOf(clipDurMs, targetTotalMs - addedMs).coerceAtLeast(100L)
                val segEndSrcMs = (ac.trimStartMs + segLenMs).coerceAtMost(ac.trimEndMs.coerceAtLeast(ac.trimStartMs + 100L))
                val audioMediaItem = MediaItem.Builder()
                    .setUri(Uri.fromFile(File(ac.mediaPath)))
                    .setClippingConfiguration(
                        MediaItem.ClippingConfiguration.Builder()
                            .setStartPositionMs(ac.trimStartMs.coerceAtLeast(0L))
                            .setEndPositionMs(segEndSrcMs)
                            .build()
                    )
                    .build()
                val audioProcessors = mutableListOf<AudioProcessor>()
                if (ac.voiceEffect.pitchFactor != 1.0f) {
                    audioProcessors.add(
                        SonicAudioProcessor().apply {
                            setPitch(ac.voiceEffect.pitchFactor)
                        }
                    )
                }
                audioProcessors.add(
                    EnvelopeGainAudioProcessor(
                        clipVolume = ac.volume,
                        durationMs = segLenMs,
                        fadeInMs = if (loopIdx == 0) ac.fadeInMs else 0L,
                        fadeOutMs = if (addedMs + segLenMs >= targetTotalMs) ac.fadeOutMs else 0L,
                        clipTimelineStartMs = ac.timelineStartMs + addedMs,
                        duckWindows = duckWindows,
                        autoDuckEnabled = project.autoDuckMusic && !ac.isVoiceOver && !ac.isSfx,
                        voiceEffect = ac.voiceEffect
                    )
                )
                val editedAudio = EditedMediaItem.Builder(audioMediaItem)
                    .setRemoveVideo(true)
                    .setEffects(Effects(audioProcessors, emptyList()))
                    .build()
                audioItems.add(editedAudio)
                addedMs += segLenMs
                loopIdx++
            }
            sequences.add(EditedMediaItemSequence.withAudioFrom(audioItems))
        }

        // 4. Composition-level frame-accurate animated text & subtitle overlay
        val allTextClips = project.tracks
            .filter { (it.type == TrackType.TEXT || it.type == TrackType.SUBTITLE) && !it.isHidden }
            .flatMap { it.textClips }
        val presentationMode = if (project.blurredBgEnabled) {
            Presentation.LAYOUT_SCALE_TO_FIT
        } else {
            Presentation.LAYOUT_SCALE_TO_FIT_WITH_CROP
        }
        val compositionVideoEffects = mutableListOf<Effect>(
            Presentation.createForWidthAndHeight(targetW, targetH, presentationMode)
        )
        if (allTextClips.isNotEmpty()) {
            val textOverlay = AnimatedTextOverlayRenderer(
                context = context,
                width = targetW,
                height = targetH,
                textClips = allTextClips,
                customFonts = customFonts,
                targetFps = config.fps
            )
            session.textOverlay = textOverlay
            compositionVideoEffects.add(OverlayEffect(ImmutableList.of<TextureOverlay>(textOverlay)))
        }

        val compositionBuilder = Composition.Builder(sequences)
            .setEffects(Effects(emptyList(), compositionVideoEffects))
        if (overlaySpecs.isNotEmpty()) {
            compositionBuilder.setVideoCompositorSettings(
                VideoCompositorBuilder(targetW, targetH, overlaySpecs)
            )
        }
        val composition = compositionBuilder.build()

        _exportState.value = ExportState.Running(
            progressPercent = 2,
            stageLabel = "Starting multi-track export (${sequences.size} tracks)..."
        )

        mainHandler.post {
            if (generationCounter.get() != myGen) {
                releaseSession(session)
                return@post
            }
            try {
                val transformer = Transformer.Builder(context)
                    .setVideoMimeType(MimeTypes.VIDEO_H264)
                    .setAudioMimeType(MimeTypes.AUDIO_AAC)
                    .addListener(object : Transformer.Listener {
                        override fun onCompleted(composition: Composition, exportResult: ExportResult) {
                            releaseSession(session)
                            if (generationCounter.get() != myGen) return
                            scope.launch(Dispatchers.IO) {
                                val size = outputFile.length()
                                val galleryUri = if (config.saveToGallery && outputFile.exists()) {
                                    mediaFileManager.saveFileToGallery(
                                        sourceFile = outputFile,
                                        mimeType = "video/mp4",
                                        displayName = outputFile.name
                                    )
                                } else null
                                if (generationCounter.get() != myGen) return@launch
                                _exportState.value = ExportState.Success(
                                    outputPath = outputFile.absolutePath,
                                    contentUri = galleryUri,
                                    fileSizeBytes = size,
                                    mimeType = "video/mp4",
                                    formatLabel = "MP4 (H.264 + AAC)",
                                    resolutionLabel = resLabel
                                )
                                onExportCompleted?.invoke(outputFile.absolutePath, galleryUri, size, resLabel)
                            }
                        }

                        override fun onError(
                            composition: Composition,
                            exportResult: ExportResult,
                            exportException: ExportException
                        ) {
                            releaseSession(session)
                            outputFile.delete()
                            if (generationCounter.get() != myGen) return
                            val msg = when (exportException.errorCode) {
                                ExportException.ERROR_CODE_ENCODER_INIT_FAILED ->
                                    "Hardware encoder unavailable for $resLabel. Try 720p or 30 FPS."
                                ExportException.ERROR_CODE_DECODER_INIT_FAILED ->
                                    "Unsupported input video codec. Convert clip to standard H.264 MP4."
                                ExportException.ERROR_CODE_IO_FILE_NOT_FOUND ->
                                    "One of the imported media files could not be found."
                                else -> exportException.localizedMessage ?: "Export failed due to codec error."
                            }
                            _exportState.value = ExportState.Error(msg)
                        }
                    })
                    .build()

                session.transformer = transformer
                transformer.start(composition, outputFile.absolutePath)
                startProgressPolling(session, transformer)
            } catch (e: Exception) {
                releaseSession(session)
                if (generationCounter.get() == myGen) {
                    _exportState.value = ExportState.Error(e.localizedMessage ?: "Could not start export.")
                }
            }
        }
    }

    fun cancelExport() {
        generationCounter.incrementAndGet()
        val stale = activeSession
        activeSession = null
        if (stale != null) {
            stopProgressPolling(stale)
            mainHandler.post {
                runCatching { stale.transformer?.cancel() }
                releaseSession(stale)
            }
        }
        if (_exportState.value is ExportState.Running) {
            _exportState.value = ExportState.Cancelled("Export cancelled and resources released")
        }
    }

    private fun releaseSession(session: ActiveSession) {
        stopProgressPolling(session)
        session.transformer = null
        runCatching { session.textOverlay?.release() }
        session.textOverlay = null
        session.tempFiles.forEach { runCatching { it.delete() } }
        session.tempFiles.clear()
        if (activeSession === session) {
            activeSession = null
        }
    }

    /** Creates or reuses a tiny transparent PNG used as a visual timeline gap for overlay sequences. */
    private fun ensureTransparentGapPng(session: ActiveSession): File? {
        return runCatching {
            val file = File(context.cacheDir, "overlay_gap_${System.nanoTime()}.png")
            val bmp = Bitmap.createBitmap(16, 16, Bitmap.Config.ARGB_8888)
            bmp.eraseColor(Color.TRANSPARENT)
            FileOutputStream(file).use { out ->
                bmp.compress(Bitmap.CompressFormat.PNG, 100, out)
            }
            bmp.recycle()
            session.tempFiles.add(file)
            file
        }.getOrNull()
    }

    /** Extracts a still JPEG frame from a video for legacy freeze-frame clips that still point at a video file. */
    private fun extractFreezeFrameJpeg(videoPath: String, timeMs: Long, session: ActiveSession): File? {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(videoPath)
            val frame = retriever.getFrameAtTime(timeMs.coerceAtLeast(0L) * 1000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                ?: return null
            val outFile = File(context.cacheDir, "freeze_${System.nanoTime()}.jpg")
            FileOutputStream(outFile).use { out ->
                frame.compress(Bitmap.CompressFormat.JPEG, 92, out)
            }
            frame.recycle()
            session.tempFiles.add(outFile)
            outFile
        } catch (_: Exception) {
            null
        } finally {
            runCatching { retriever.release() }
        }
    }

    /** Creates a compact 16-bit mono 44.1kHz silent WAV file used as a deterministic timeline offset gap. */
    private fun createSilentWavFile(durationMs: Long): File? {
        return runCatching {
            val sampleRate = 44100
            val numChannels = 1
            val bitsPerSample = 16
            val bytesPerSample = bitsPerSample / 8
            val totalSamples = ((sampleRate.toLong() * durationMs.coerceIn(50L, 600_000L)) / 1000L).toInt()
            val dataSize = totalSamples * numChannels * bytesPerSample
            val file = File(context.cacheDir, "silence_${System.nanoTime()}.wav")
            FileOutputStream(file).use { out ->
                val header = java.nio.ByteBuffer.allocate(44).order(java.nio.ByteOrder.LITTLE_ENDIAN)
                header.put("RIFF".toByteArray())
                header.putInt(36 + dataSize)
                header.put("WAVE".toByteArray())
                header.put("fmt ".toByteArray())
                header.putInt(16)
                header.putShort(1.toShort()) // PCM
                header.putShort(numChannels.toShort())
                header.putInt(sampleRate)
                header.putInt(sampleRate * numChannels * bytesPerSample)
                header.putShort((numChannels * bytesPerSample).toShort())
                header.putShort(bitsPerSample.toShort())
                header.put("data".toByteArray())
                header.putInt(dataSize)
                out.write(header.array())
                val chunk = ByteArray(8192)
                var remaining = dataSize
                while (remaining > 0) {
                    val toWrite = minOf(remaining, chunk.size)
                    out.write(chunk, 0, toWrite)
                    remaining -= toWrite
                }
            }
            file
        }.getOrNull()
    }

    private fun startProgressPolling(session: ActiveSession, transformer: Transformer) {
        val holder = ProgressHolder()
        val runnable = object : Runnable {
            override fun run() {
                if (generationCounter.get() != session.generation || activeSession !== session) return
                val state = runCatching { transformer.getProgress(holder) }
                    .getOrDefault(Transformer.PROGRESS_STATE_NOT_STARTED)
                if (state == Transformer.PROGRESS_STATE_AVAILABLE) {
                    val pct = holder.progress.coerceIn(0, 99)
                    _exportState.value = ExportState.Running(pct, "Encoding MP4 • $pct%")
                }
                if (state != Transformer.PROGRESS_STATE_NOT_STARTED && session.transformer != null) {
                    mainHandler.postDelayed(this, 320L)
                }
            }
        }
        session.progressRunnable = runnable
        mainHandler.postDelayed(runnable, 250L)
    }

    private fun stopProgressPolling(session: ActiveSession) {
        session.progressRunnable?.let { mainHandler.removeCallbacks(it) }
        session.progressRunnable = null
    }

    private fun buildEditedVideoItem(
        clip: VideoClip,
        fps: Int,
        muteTrack: Boolean,
        session: ActiveSession,
        isOverlay: Boolean = false
    ): EditedMediaItem {
        val resolvedFreezeImage = if (clip.isFreezeFrame && !clip.isImageClip) {
            extractFreezeFrameJpeg(clip.mediaPath, clip.trimStartMs, session)
        } else null
        val isStill = clip.isImageClip || resolvedFreezeImage != null
        val rawFile = resolvedFreezeImage ?: File(clip.mediaPath)
        val mediaFile = if (isStill && clip.chromaKeyEnabled && rawFile.exists()) {
            val keyedOut = File(context.cacheDir, "chromakey_${System.nanoTime()}.png")
            val created = ChromaKeyProcessor.exportKeyedPng(
                sourcePath = rawFile.absolutePath,
                keyColorHex = clip.chromaKeyColorHex,
                similarity = clip.chromaKeySimilarity,
                outFile = keyedOut
            )
            if (created != null) {
                session.tempFiles.add(created)
                created
            } else rawFile
        } else rawFile

        val mediaItemBuilder = MediaItem.Builder().setUri(Uri.fromFile(mediaFile))
        if (!isStill) {
            mediaItemBuilder.setClippingConfiguration(
                MediaItem.ClippingConfiguration.Builder()
                    .setStartPositionMs(clip.trimStartMs.coerceAtLeast(0L))
                    .setEndPositionMs(clip.trimEndMs.coerceAtLeast(clip.trimStartMs + 150L))
                    .build()
            )
        }
        val mediaItem = mediaItemBuilder.build()

        val videoEffects = buildClipEffects(clip, isOverlay)
        val audioProcessors = mutableListOf<AudioProcessor>()
        val removeAudio = muteTrack || clip.isMuted || clip.isFreezeFrame || isStill
        if (!removeAudio && (abs(clip.volume - 1f) > 0.04f || clip.fadeInMs > 0L || clip.fadeOutMs > 0L)) {
            audioProcessors.add(
                EnvelopeGainAudioProcessor(
                    clipVolume = clip.volume,
                    durationMs = clip.effectiveDurationMs,
                    fadeInMs = clip.fadeInMs,
                    fadeOutMs = clip.fadeOutMs
                )
            )
        }

        val clampedSpeed = clip.speed.coerceIn(0.25f, 4.0f)
        val applySpeed = !isStill && isSpeedModified(clampedSpeed)
        return EditedMediaItem.Builder(mediaItem)
            .setRemoveAudio(removeAudio)
            .setEffects(Effects(audioProcessors, videoEffects))
            .apply {
                if (isStill || clip.isFreezeFrame) {
                    setDurationUs(clip.effectiveDurationMs * 1000L)
                    setFrameRate(fps)
                } else if (applySpeed) {
                    // Synchronizes video frame timing and audio tempo with pitch preservation via Media3 Sonic.
                    setSpeed(createConstantSpeedParameters(clampedSpeed))
                }
            }
            .build()
    }

    private fun buildClipEffects(clip: VideoClip, isOverlay: Boolean = false): List<Effect> {
        val effects = mutableListOf<Effect>()

        if (clip.cropLeft > 0.01f || clip.cropTop > 0.01f || clip.cropRight < 0.99f || clip.cropBottom < 0.99f) {
            val ndcLeft = (clip.cropLeft * 2f) - 1f
            val ndcRight = (clip.cropRight * 2f) - 1f
            val ndcBottom = 1f - (clip.cropBottom * 2f)
            val ndcTop = 1f - (clip.cropTop * 2f)
            effects.add(Crop(ndcLeft, ndcRight, ndcBottom, ndcTop))
        }

        val deg = ((clip.rotationQuarterTurns % 4) * 90f)
        if (deg != 0f || clip.flipHorizontal || clip.flipVertical) {
            effects.add(
                ScaleAndRotateTransformation.Builder()
                    .setRotationDegrees(deg)
                    .setScale(if (clip.flipHorizontal) -1f else 1f, if (clip.flipVertical) -1f else 1f)
                    .build()
            )
        }

        if (abs(clip.brightness) > 0.02f) {
            val mult = (1f + clip.brightness * 0.6f).coerceIn(0.3f, 1.8f)
            effects.add(RgbAdjustment.Builder().setRedScale(mult).setGreenScale(mult).setBlueScale(mult).build())
        }
        if (abs(clip.contrast - 1f) > 0.05f) {
            effects.add(Contrast((clip.contrast - 1f).coerceIn(-0.8f, 0.8f)))
        }
        if (abs(clip.saturation - 1f) > 0.05f) {
            val satAdjust = ((clip.saturation - 1f) * 100f).coerceIn(-100f, 100f)
            effects.add(HslAdjustment.Builder().adjustSaturation(satAdjust).build())
        }
        when (clip.filterPreset) {
            ImageFilterPreset.GRAYSCALE, ImageFilterPreset.NOIR -> effects.add(RgbFilter.createGrayscaleFilter())
            ImageFilterPreset.VINTAGE -> effects.add(
                RgbAdjustment.Builder().setRedScale(1.1f).setGreenScale(0.95f).setBlueScale(0.75f).build()
            )
            ImageFilterPreset.WARM -> effects.add(RgbAdjustment.Builder().setRedScale(1.12f).setBlueScale(0.86f).build())
            ImageFilterPreset.COOL -> effects.add(RgbAdjustment.Builder().setRedScale(0.88f).setBlueScale(1.15f).build())
            ImageFilterPreset.DRAMATIC -> {
                effects.add(Contrast(0.28f))
                effects.add(HslAdjustment.Builder().adjustSaturation(-25f).build())
                effects.add(RgbAdjustment.Builder().setRedScale(0.95f).setBlueScale(1.06f).build())
            }
            ImageFilterPreset.VIVID -> {
                effects.add(Contrast(0.14f))
                effects.add(HslAdjustment.Builder().adjustSaturation(38f).build())
            }
            ImageFilterPreset.DEEP_FRIED -> {
                effects.add(Contrast(0.45f))
                effects.add(HslAdjustment.Builder().adjustSaturation(85f).build())
                effects.add(RgbAdjustment.Builder().setRedScale(1.25f).setBlueScale(0.75f).build())
            }
            ImageFilterPreset.RED_RAGE -> {
                effects.add(Contrast(0.25f))
                effects.add(RgbAdjustment.Builder().setRedScale(1.45f).setGreenScale(0.62f).setBlueScale(0.58f).build())
            }
            ImageFilterPreset.TEAL_ORANGE -> {
                effects.add(RgbAdjustment.Builder().setRedScale(1.16f).setGreenScale(1.02f).setBlueScale(1.18f).build())
            }
            ImageFilterPreset.SEPIA_GOLD -> {
                effects.add(HslAdjustment.Builder().adjustSaturation(-55f).build())
                effects.add(RgbAdjustment.Builder().setRedScale(1.18f).setGreenScale(1.04f).setBlueScale(0.72f).build())
            }
            ImageFilterPreset.INVERT -> {
                effects.add(RgbFilter.createInvertedFilter())
            }
            else -> {}
        }
        if (!clip.isImageClip && clip.chromaKeyEnabled) {
            effects.add(
                ChromaKeyGlEffect(
                    keyColorHex = clip.chromaKeyColorHex,
                    similarity = clip.chromaKeySimilarity
                )
            )
        }
        if (isOverlay && (clip.pipCornerRadiusDp > 0.5f || clip.pipBorderWidthDp > 0.25f || clip.pipShadowEnabled)) {
            effects.add(
                PipFrameGlEffect(
                    cornerRadiusDp = clip.pipCornerRadiusDp,
                    borderWidthDp = clip.pipBorderWidthDp,
                    borderColorHex = clip.pipBorderColorHex,
                    shadowEnabled = clip.pipShadowEnabled
                )
            )
        }
        return effects
    }

    private fun queryAvailableStorageBytes(): Long {
        return runCatching {
            val stat = StatFs(context.filesDir.absolutePath)
            stat.availableBytes
        }.getOrDefault(-1L)
    }

    companion object {
        /**
         * Computes even, H.264-compatible export dimensions preserving the project's true aspect ratio
         * so 1:1 exports square and 4:5 exports 4:5 instead of forcing 16:9 / 9:16.
         */
        fun computeExportDimensions(
            canvasWidthPx: Int,
            canvasHeightPx: Int,
            resolution: com.example.domain.model.VideoResolutionPreset
        ): Pair<Int, Int> {
            val safeW = canvasWidthPx.coerceAtLeast(1)
            val safeH = canvasHeightPx.coerceAtLeast(1)
            val aspect = safeW.toFloat() / safeH.toFloat()
            val shortSide = resolution.shortSidePx.coerceAtLeast(64)
            val longSide = resolution.longSidePx.coerceAtLeast(shortSide)

            val rawW: Int
            val rawH: Int
            if (aspect >= 1f) {
                val scaledW = kotlin.math.round(shortSide * aspect).toInt()
                if (scaledW <= longSide) {
                    rawW = scaledW
                    rawH = shortSide
                } else {
                    rawW = longSide
                    rawH = kotlin.math.round(longSide / aspect).toInt()
                }
            } else {
                val scaledH = kotlin.math.round(shortSide / aspect).toInt()
                if (scaledH <= longSide) {
                    rawW = shortSide
                    rawH = scaledH
                } else {
                    rawW = kotlin.math.round(longSide * aspect).toInt()
                    rawH = longSide
                }
            }
            val evenW = (rawW.coerceAtLeast(64) / 2) * 2
            val evenH = (rawH.coerceAtLeast(64) / 2) * 2
            return evenW to evenH
        }

        /** True when clip speed meaningfully differs from 1.0x realtime playback. */
        fun isSpeedModified(speed: Float): Boolean =
            speed.isFinite() && kotlin.math.abs(speed.coerceIn(0.25f, 4.0f) - 1f) > 0.02f

        /** Returns the exact exported clip duration in microseconds after applying speed. */
        fun computeSpeedAdjustedDurationUs(trimStartMs: Long, trimEndMs: Long, speed: Float): Long {
            val rawMs = (trimEndMs - trimStartMs).coerceAtLeast(150L)
            val safeSpeed = if (speed.isFinite()) speed.coerceIn(0.25f, 4.0f) else 1f
            return kotlin.math.round((rawMs * 1000.0) / safeSpeed.toDouble()).toLong().coerceAtLeast(100_000L)
        }

        /** Creates Media3 SpeedParameters applying a constant speed with pitch preservation. */
        fun createConstantSpeedParameters(speed: Float): SpeedParameters {
            val safeSpeed = if (speed.isFinite()) speed.coerceIn(0.25f, 4.0f) else 1f
            val provider = object : SpeedProvider {
                override fun getSpeed(timeUs: Long): Float = safeSpeed
                override fun getNextSpeedChangeTimeUs(timeUs: Long): Long = C.TIME_UNSET
            }
            return SpeedParameters(provider, true)
        }
    }
}
