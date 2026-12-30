package com.example.feature.videoeditor

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Build
import android.view.ViewGroup
import androidx.annotation.OptIn
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateRotation
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.MovieCreation
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.ZoomIn
import androidx.compose.material.icons.rounded.ZoomOut
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import coil.compose.AsyncImage
import com.example.core.common.formatTimeMs
import com.example.core.typography.FontCatalog
import com.example.core.video.ChromaKeyProcessor
import com.example.core.video.KeyframeEngine
import com.example.core.video.ThumbnailGenerator
import com.example.core.video.TimelineEngine
import com.example.core.video.TransitionEngine
import com.example.ui.components.horizontalScrollFade
import com.example.domain.model.ImageFilterPreset
import com.example.domain.model.SafeAreaPreset
import com.example.ui.components.StudioHaptics
import com.example.ui.components.StudioStatusPill
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.ElectricViolet
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Isolated preview stage that collects playheadMs ONLY for itself so the timeline,
 * toolbar, and editing panels suffer zero recomposition during video playback.
 */
@OptIn(UnstableApi::class)
@Composable
internal fun VideoPreviewStage(
    state: VideoEditorUiState,
    viewModel: VideoEditorViewModel,
    exoPlayer: ExoPlayer,
    overlayPlayers: Map<String, ExoPlayer>,
    onImportPrimaryVideo: () -> Unit,
    thumbnailGenerator: ThumbnailGenerator? = null,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    val playheadMs by viewModel.playhead.positionMs.collectAsStateWithLifecycle()

    val activeClipPair = remember(state.project, playheadMs) {
        TimelineEngine.findActiveMainClipAt(state.project, playheadMs)
    }
    val activeClip = activeClipPair?.first
    val activeOverlays = remember(state.project, playheadMs) {
        TimelineEngine.findActiveOverlaysAt(state.project, playheadMs)
    }
    val activeTextClips = remember(state.project, playheadMs) {
        TimelineEngine.findActiveTextClipsAt(state.project, playheadMs)
    }

    val canvasAspect = (state.project.canvasWidthPx.toFloat() / state.project.canvasHeightPx.coerceAtLeast(1))
        .coerceIn(0.45f, 2.2f)

    val cropTargetClip = state.selectedVideoClip
    if (state.isCropModeActive && cropTargetClip != null && File(cropTargetClip.mediaPath).exists()) {
        LaunchedEffect(cropTargetClip.id) {
            exoPlayer.pause()
        }
        var cropFrameBmp by remember(cropTargetClip.id, cropTargetClip.mediaPath) { mutableStateOf<Bitmap?>(null) }
        LaunchedEffect(cropTargetClip.id, cropTargetClip.mediaPath, cropTargetClip.trimStartMs, cropTargetClip.isImageClip) {
            cropFrameBmp = withContext(Dispatchers.IO) {
                runCatching {
                    if (cropTargetClip.isImageClip) {
                        val opts = BitmapFactory.Options().apply { inSampleSize = 2 }
                        BitmapFactory.decodeFile(cropTargetClip.mediaPath, opts)
                    } else {
                        val sampleMs = (cropTargetClip.trimStartMs + ((playheadMs - cropTargetClip.timelineStartMs).coerceAtLeast(0L) * cropTargetClip.speed).toLong())
                            .coerceIn(cropTargetClip.trimStartMs, cropTargetClip.trimEndMs)
                        val r = android.media.MediaMetadataRetriever()
                        try {
                            r.setDataSource(cropTargetClip.mediaPath)
                            r.getFrameAtTime(sampleMs * 1000L, android.media.MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                        } finally {
                            runCatching { r.release() }
                        }
                    }
                }.getOrNull()
            }
        }
        var draftRect by remember(cropTargetClip.id) {
            mutableStateOf(
                com.example.core.rendering.NormalizedCropRect(
                    cropTargetClip.cropLeft,
                    cropTargetClip.cropTop,
                    cropTargetClip.cropRight,
                    cropTargetClip.cropBottom
                )
            )
        }
        val initialRect = remember(cropTargetClip.id) {
            com.example.core.rendering.NormalizedCropRect(
                cropTargetClip.cropLeft,
                cropTargetClip.cropTop,
                cropTargetClip.cropRight,
                cropTargetClip.cropBottom
            )
        }
        val frameAspect = cropFrameBmp?.let {
            (it.width.toFloat() / it.height.coerceAtLeast(1)).coerceIn(0.25f, 4f)
        } ?: canvasAspect

        Box(
            modifier = modifier
                .fillMaxWidth()
                .background(Color(0xFF05070C))
                .padding(horizontal = 8.dp, vertical = 4.dp),
            contentAlignment = Alignment.Center
        ) {
            com.example.feature.imageeditor.InteractiveCropStage(
                bitmap = cropFrameBmp?.asImageBitmap(),
                photoAspectRatio = frameAspect,
                cropRect = draftRect,
                cropMaskShape = com.example.domain.model.CropMaskShape.NONE,
                hasBasePhoto = cropFrameBmp != null,
                titleLabel = "Video Clip",
                sourceWidthPx = cropFrameBmp?.width ?: state.project.canvasWidthPx,
                sourceHeightPx = cropFrameBmp?.height ?: state.project.canvasHeightPx,
                onDragStart = {},
                onCropRectChange = { draftRect = it },
                onDragEnd = { draftRect = it },
                onApply = {
                    viewModel.commitSelectedVideoCrop(
                        draftRect.left,
                        draftRect.top,
                        draftRect.right,
                        draftRect.bottom,
                        exitCropMode = true
                    )
                },
                onReset = {
                    draftRect = com.example.core.rendering.NormalizedCropRect(0f, 0f, 1f, 1f)
                },
                onCancel = {
                    draftRect = initialRect
                    viewModel.setCropModeActive(false)
                }
            )
        }
        return
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .background(Color(0xFF05070C))
            .padding(horizontal = 8.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        val frameMod = if (activeClip != null && File(activeClip.mediaPath).exists()) {
            Modifier.aspectRatio(canvasAspect, matchHeightConstraintsFirst = maxWidth / maxHeight > canvasAspect)
                .clip(RoundedCornerShape(8.dp))
                .background(Color.Black)
        } else {
            Modifier.fillMaxSize()
        }

        BoxWithConstraints(modifier = frameMod, contentAlignment = Alignment.Center) {
            val viewportW = constraints.maxWidth.toFloat().coerceAtLeast(1f)
            val viewportH = constraints.maxHeight.toFloat().coerceAtLeast(1f)

            if (activeClip != null && File(activeClip.mediaPath).exists()) {
                // InShot-style blurred backdrop fill matching active clip colors
                if (state.project.blurredBgEnabled) {
                    var blurredBackdrop by remember(activeClip.mediaPath, activeClip.trimStartMs, activeClip.isImageClip) {
                        mutableStateOf<Bitmap?>(null)
                    }
                    LaunchedEffect(activeClip.mediaPath, activeClip.trimStartMs, activeClip.isImageClip) {
                        blurredBackdrop = withContext(Dispatchers.IO) {
                            runCatching {
                                val src = if (activeClip.isImageClip) {
                                    val opts = BitmapFactory.Options().apply { inSampleSize = 8 }
                                    BitmapFactory.decodeFile(activeClip.mediaPath, opts)
                                } else {
                                    thumbnailGenerator?.getFrame(activeClip.mediaPath, activeClip.trimStartMs, 180, 180)
                                }
                                src?.let { ChromaKeyProcessor.fastBoxBlur(it, downscale = 8) }
                            }.getOrNull()
                        }
                    }
                    val blurBmp = blurredBackdrop
                    if (blurBmp != null && !blurBmp.isRecycled) {
                        Image(
                            bitmap = blurBmp.asImageBitmap(),
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                        Box(modifier = Modifier.fillMaxSize().background(Color(0x33000000)))
                    }
                }

                val tr = TransitionEngine.evaluateIn(
                    activeClip.transitionIn,
                    playheadMs - activeClip.timelineStartMs,
                    activeClip.transitionDurationMs
                )
                val kf = KeyframeEngine.interpolate(
                    activeClip.keyframes,
                    playheadMs - activeClip.timelineStartMs,
                    fallbackScale = 1f
                )
                val cropW = (activeClip.cropRight - activeClip.cropLeft).coerceIn(0.2f, 1f)
                val cropH = (activeClip.cropBottom - activeClip.cropTop).coerceIn(0.2f, 1f)
                val cropScale = maxOf(1f / cropW, 1f / cropH)
                val cropShiftX = (0.5f - (activeClip.cropLeft + activeClip.cropRight) / 2f) * viewportW
                val cropShiftY = (0.5f - (activeClip.cropTop + activeClip.cropBottom) / 2f) * viewportH
                val transformMod = Modifier
                    .fillMaxSize()
                    .clipToBounds()
                    .graphicsLayer {
                        alpha = (tr.alpha * kf.opacity * activeClip.opacity).coerceIn(0f, 1f)
                        scaleX = cropScale * tr.scale * kf.scale * if (activeClip.flipHorizontal) -1f else 1f
                        scaleY = cropScale * tr.scale * kf.scale * if (activeClip.flipVertical) -1f else 1f
                        translationX = cropShiftX
                        translationY = cropShiftY
                        rotationZ = (activeClip.rotationQuarterTurns * 90f) + kf.rotationDeg
                    }
                if (activeClip.isImageClip) {
                    val previewColorFilter = remember(
                        activeClip.filterPreset,
                        activeClip.brightness,
                        activeClip.contrast,
                        activeClip.saturation
                    ) {
                        buildPreviewColorFilter(
                            activeClip.filterPreset,
                            activeClip.brightness,
                            activeClip.contrast,
                            activeClip.saturation
                        )
                    }
                    AsyncImage(
                        model = File(activeClip.mediaPath),
                        contentDescription = activeClip.displayName,
                        contentScale = ContentScale.Fit,
                        colorFilter = previewColorFilter,
                        modifier = transformMod
                    )
                } else {
                    val videoMatrix = remember(
                        activeClip.filterPreset,
                        activeClip.brightness,
                        activeClip.contrast,
                        activeClip.saturation
                    ) {
                        buildAndroidColorMatrix(
                            activeClip.filterPreset,
                            activeClip.brightness,
                            activeClip.contrast,
                            activeClip.saturation
                        )
                    }
                    AndroidView(
                        factory = { ctx ->
                            PlayerView(ctx).apply {
                                useController = false
                                player = exoPlayer
                                layoutParams = ViewGroup.LayoutParams(
                                    ViewGroup.LayoutParams.MATCH_PARENT,
                                    ViewGroup.LayoutParams.MATCH_PARENT
                                )
                            }
                        },
                        update = { view ->
                            if (view.player !== exoPlayer) view.player = exoPlayer
                            applyVideoFilterRenderEffect(view, videoMatrix)
                        },
                        modifier = transformMod
                    )
                    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
                        val gradeOverlay = remember(activeClip.filterPreset, activeClip.brightness) {
                            buildPreviewTintOverlay(activeClip.filterPreset, activeClip.brightness)
                        }
                        if (gradeOverlay != Color.Transparent) {
                            Box(modifier = Modifier.fillMaxSize().background(gradeOverlay))
                        }
                    }
                }
            } else {
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(24.dp)) {
                    Icon(Icons.Rounded.MovieCreation, contentDescription = null, tint = ElectricCyan, modifier = Modifier.size(44.dp))
                    Spacer(Modifier.height(8.dp))
                    Text("Import Video Clips to Start", style = MaterialTheme.typography.titleMedium, color = Color.White)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "InShot-style multi-track editor with 1-tap Split, Music/SFX, PiP & animated Telugu/Hindi captions.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color(0xFF9AA5C4),
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(12.dp))
                    Button(
                        onClick = onImportPrimaryVideo,
                        colors = ButtonDefaults.buttonColors(containerColor = ElectricViolet),
                        modifier = Modifier.testTag("vid_import_primary_btn")
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Import Video")
                    }
                }
            }

            // Active Image & Video PiP Overlay Layers (draggable & animated)
            activeOverlays.forEach { oc ->
                key(oc.id) {
                    val okf = KeyframeEngine.interpolate(
                        oc.keyframes,
                        playheadMs - oc.timelineStartMs,
                        fallbackScale = oc.pipScale,
                        fallbackX = oc.pipX,
                        fallbackY = oc.pipY
                    )
                    val otr = TransitionEngine.evaluateIn(
                        oc.transitionIn,
                        playheadMs - oc.timelineStartMs,
                        oc.transitionDurationMs
                    )
                    val pipSizeDp = with(density) { (minOf(viewportW, viewportH) * okf.scale.coerceIn(0.15f, 1.3f)).toDp() }
                    val isSelected = oc.id == state.selectedClipId
                    val centerX = okf.x * viewportW
                    val centerY = okf.y * viewportH
                    val halfPx = with(density) { (pipSizeDp / 2).toPx() }
                    val pipShape = RoundedCornerShape(oc.pipCornerRadiusDp.coerceIn(0f, 48f).dp)
                    val pipBorderModifier = when {
                        isSelected -> Modifier.border(2.dp, ElectricCyan, pipShape)
                        oc.pipBorderWidthDp > 0.25f -> Modifier.border(
                            oc.pipBorderWidthDp.coerceIn(0f, 10f).dp,
                            Color(oc.pipBorderColorHex.toInt()),
                            pipShape
                        )
                        else -> Modifier
                    }
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .offset {
                                IntOffset(
                                    (centerX - halfPx).roundToInt(),
                                    (centerY - halfPx).roundToInt()
                                )
                            }
                            .size(pipSizeDp)
                            .then(
                                if (oc.pipShadowEnabled) Modifier.shadow(10.dp, pipShape, clip = false)
                                else Modifier
                            )
                            .clip(pipShape)
                            .then(pipBorderModifier)
                            .graphicsLayer {
                                alpha = (oc.opacity * okf.opacity * otr.alpha).coerceIn(0f, 1f)
                                scaleX = otr.scale * if (oc.flipHorizontal) -1f else 1f
                                scaleY = otr.scale * if (oc.flipVertical) -1f else 1f
                                rotationZ = (oc.rotationQuarterTurns * 90f) + okf.rotationDeg
                            }
                            .clickable { viewModel.selectVideoClip(oc.id) }
                            .pointerInput(oc.id, viewportW, viewportH) {
                                awaitEachGesture {
                                    awaitFirstDown(requireUnconsumed = false)
                                    var moved = false
                                    while (true) {
                                        val event = awaitPointerEvent()
                                        if (event.changes.none { it.pressed }) break
                                        val pan = event.calculatePan()
                                        val zoom = event.calculateZoom()
                                        val rot = event.calculateRotation()
                                        if (pan != Offset.Zero || zoom != 1f || rot != 0f) {
                                            moved = true
                                            event.changes.forEach { it.consume() }
                                            if (viewportW > 0f && viewportH > 0f) {
                                                viewModel.transformOverlayClip(
                                                    clipId = oc.id,
                                                    dxFraction = pan.x / viewportW,
                                                    dyFraction = pan.y / viewportH,
                                                    scaleFactor = zoom,
                                                    rotationDeltaDeg = rot
                                                )
                                            }
                                        }
                                    }
                                    if (!moved) viewModel.selectVideoClip(oc.id)
                                }
                            }
                    ) {
                        val pipFilter = remember(oc.filterPreset, oc.brightness, oc.contrast, oc.saturation) {
                            buildPreviewColorFilter(oc.filterPreset, oc.brightness, oc.contrast, oc.saturation)
                        }
                        val pipMatrix = remember(oc.filterPreset, oc.brightness, oc.contrast, oc.saturation) {
                            buildAndroidColorMatrix(oc.filterPreset, oc.brightness, oc.contrast, oc.saturation)
                        }
                        if (oc.isImageClip && File(oc.mediaPath).exists()) {
                            if (oc.chromaKeyEnabled) {
                                var keyedBitmap by remember(oc.mediaPath, oc.chromaKeyColorHex, oc.chromaKeySimilarity) {
                                    mutableStateOf<Bitmap?>(null)
                                }
                                LaunchedEffect(oc.mediaPath, oc.chromaKeyColorHex, oc.chromaKeySimilarity) {
                                    keyedBitmap = withContext(Dispatchers.IO) {
                                        runCatching {
                                            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                                            BitmapFactory.decodeFile(oc.mediaPath, bounds)
                                            var sample = 1
                                            while (maxOf(bounds.outWidth, bounds.outHeight) / sample > 512) {
                                                sample *= 2
                                            }
                                            val src = BitmapFactory.decodeFile(
                                                oc.mediaPath,
                                                BitmapFactory.Options().apply { inSampleSize = sample }
                                            ) ?: return@runCatching null
                                            val keyed = ChromaKeyProcessor.applyChromaKey(
                                                src,
                                                oc.chromaKeyColorHex,
                                                oc.chromaKeySimilarity
                                            )
                                            src.recycle()
                                            keyed
                                        }.getOrNull()
                                    }
                                }
                                val bmp = keyedBitmap
                                if (bmp != null && !bmp.isRecycled) {
                                    Image(
                                        bitmap = bmp.asImageBitmap(),
                                        contentDescription = oc.displayName,
                                        contentScale = ContentScale.Crop,
                                        colorFilter = pipFilter,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }
                            } else {
                                AsyncImage(
                                    model = File(oc.mediaPath),
                                    contentDescription = oc.displayName,
                                    contentScale = ContentScale.Crop,
                                    colorFilter = pipFilter,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                        } else {
                            val pipPlayer = overlayPlayers[oc.id]
                            if (pipPlayer != null) {
                                Box(modifier = Modifier.fillMaxSize()) {
                                    AndroidView(
                                        factory = { ctx ->
                                            PlayerView(ctx).apply {
                                                useController = false
                                                player = pipPlayer
                                                layoutParams = ViewGroup.LayoutParams(
                                                    ViewGroup.LayoutParams.MATCH_PARENT,
                                                    ViewGroup.LayoutParams.MATCH_PARENT
                                                )
                                            }
                                        },
                                        update = { view ->
                                            if (view.player !== pipPlayer) view.player = pipPlayer
                                            applyVideoFilterRenderEffect(view, pipMatrix)
                                        },
                                        modifier = Modifier.fillMaxSize()
                                    )
                                    if (oc.chromaKeyEnabled) {
                                        Surface(
                                            color = Color(0xCC0A2E1A),
                                            shape = RoundedCornerShape(4.dp),
                                            border = BorderStroke(1.dp, Color(0xFF00D6A0)),
                                            modifier = Modifier.align(Alignment.TopEnd).padding(4.dp)
                                        ) {
                                            Text(
                                                "KEY ON",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = Color(0xFF00D6A0),
                                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                                            )
                                        }
                                    }
                                }
                            } else {
                                Box(
                                    modifier = Modifier.fillMaxSize().background(Color(0xBB18213A)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(6.dp)) {
                                        Icon(Icons.Rounded.MovieCreation, contentDescription = null, tint = ElectricCyan, modifier = Modifier.size(22.dp))
                                        Text(oc.displayName, style = MaterialTheme.typography.labelSmall, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                }
                            }
                        }
                        if (isSelected) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .size(48.dp)
                                    .testTag("vid_pip_resize_handle_${oc.id}")
                                    .pointerInput(oc.id, viewportW, viewportH) {
                                        awaitEachGesture {
                                            val down = awaitFirstDown(requireUnconsumed = false)
                                            down.consume()
                                            var lastPos = down.position
                                            while (true) {
                                                val ev = awaitPointerEvent()
                                                val ch = ev.changes.firstOrNull { it.id == down.id } ?: ev.changes.firstOrNull()
                                                if (ch == null || !ch.pressed) break
                                                ch.consume()
                                                val delta = ch.position - lastPos
                                                lastPos = ch.position
                                                val factor = (1f + (delta.x + delta.y) / 220f).coerceIn(0.85f, 1.18f)
                                                viewModel.transformOverlayClip(
                                                    clipId = oc.id,
                                                    dxFraction = 0f,
                                                    dyFraction = 0f,
                                                    scaleFactor = factor,
                                                    rotationDeltaDeg = 0f
                                                )
                                            }
                                        }
                                    },
                                contentAlignment = Alignment.BottomEnd
                            ) {
                                Box(
                                    modifier = Modifier
                                        .padding(4.dp)
                                        .size(12.dp)
                                        .clip(CircleShape)
                                        .background(Color.White)
                                        .border(2.dp, ElectricCyan, CircleShape)
                                )
                            }
                        }
                    }
                }
            }

            // Synchronized, Draggable, Animated Text/Subtitle Preview Layer
            activeTextClips.forEach { tc ->
                key(tc.id) {
                    val localMs = (playheadMs - tc.timelineStartMs).coerceAtLeast(0L)
                    val anim = KeyframeEngine.evaluateCaptionPreset(tc.animationPreset, localMs, tc.durationMs)
                    val kf = KeyframeEngine.interpolate(
                        tc.keyframes,
                        localMs,
                        fallbackScale = tc.scale,
                        fallbackX = tc.x,
                        fallbackY = tc.y
                    )
                    val shownText = if (anim.visibleCharFraction < 1f) {
                        tc.text.take((tc.text.length * anim.visibleCharFraction).toInt().coerceAtLeast(1))
                    } else tc.text
                    val isSelected = tc.id == state.selectedTextClipId

                    val pxX = (kf.x + anim.translateXFraction) * viewportW
                    val pxY = (kf.y + anim.translateYFraction) * viewportH
                    var textHalfW by remember(tc.id) { mutableStateOf(0f) }
                    var textHalfH by remember(tc.id) { mutableStateOf(0f) }
                    val exportScale = viewportW / 1080f
                    val previewSp = with(density) { (tc.fontSizeSp * 2.2f * exportScale).coerceAtLeast(12f).toSp() }
                    val strokePx = (tc.strokeWidthPx * 1.4f * exportScale).coerceAtLeast(0f)
                    val fontFamily = FontCatalog.composeFontFamily(tc.fontId)
                    val shadowObj = if (tc.shadowEnabled) {
                        Shadow(
                            color = Color.Black.copy(alpha = 0.85f),
                            offset = Offset(0f, (4f * exportScale).coerceAtLeast(1f)),
                            blurRadius = (8f * exportScale).coerceAtLeast(2f)
                        )
                    } else null

                    Box(
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .offset {
                                IntOffset(
                                    (pxX - textHalfW).roundToInt(),
                                    (pxY - textHalfH).roundToInt()
                                )
                            }
                            .onSizeChanged {
                                textHalfW = it.width / 2f
                                textHalfH = it.height / 2f
                            }
                            .graphicsLayer {
                                alpha = (tc.opacity * anim.opacity * kf.opacity).coerceIn(0f, 1f)
                                scaleX = kf.scale * anim.scale
                                scaleY = kf.scale * anim.scale
                                rotationZ = tc.rotationDeg + kf.rotationDeg
                            }
                            .then(if (isSelected) Modifier.border(1.5.dp, ElectricCyan, RoundedCornerShape(8.dp)) else Modifier)
                            .background(Color(tc.backgroundColorHex), RoundedCornerShape(8.dp))
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                            .clickable { viewModel.selectTextClip(tc.id) }
                            .pointerInput(tc.id, viewportW, viewportH) {
                                awaitEachGesture {
                                    awaitFirstDown(requireUnconsumed = false)
                                    var moved = false
                                    while (true) {
                                        val event = awaitPointerEvent()
                                        if (event.changes.none { it.pressed }) break
                                        val pan = event.calculatePan()
                                        val zoom = event.calculateZoom()
                                        val rot = event.calculateRotation()
                                        if (pan != Offset.Zero || zoom != 1f || rot != 0f) {
                                            moved = true
                                            event.changes.forEach { it.consume() }
                                            if (viewportW > 0f && viewportH > 0f) {
                                                viewModel.transformTextClip(
                                                    clipId = tc.id,
                                                    dxFraction = pan.x / viewportW,
                                                    dyFraction = pan.y / viewportH,
                                                    scaleFactor = zoom,
                                                    rotationDeltaDeg = rot
                                                )
                                            }
                                        }
                                    }
                                    if (!moved) viewModel.selectTextClip(tc.id)
                                }
                            }
                    ) {
                        if (strokePx > 0.5f) {
                            Text(
                                text = shownText,
                                style = TextStyle(
                                    fontFamily = fontFamily,
                                    fontSize = previewSp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(tc.strokeColorHex),
                                    textAlign = TextAlign.Center,
                                    drawStyle = Stroke(width = strokePx, join = StrokeJoin.Round),
                                    shadow = shadowObj
                                )
                            )
                        }
                        Text(
                            text = shownText,
                            style = TextStyle(
                                fontFamily = fontFamily,
                                fontSize = previewSp,
                                fontWeight = FontWeight.Bold,
                                color = Color(tc.textColorHex),
                                textAlign = TextAlign.Center,
                                shadow = if (strokePx <= 0.5f) shadowObj else null
                            )
                        )
                        if (isSelected) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .offset(x = 16.dp, y = 14.dp)
                                    .size(48.dp)
                                    .testTag("vid_text_resize_handle_${tc.id}")
                                    .pointerInput(tc.id, viewportW, viewportH) {
                                        awaitEachGesture {
                                            val down = awaitFirstDown(requireUnconsumed = false)
                                            down.consume()
                                            var lastPos = down.position
                                            while (true) {
                                                val ev = awaitPointerEvent()
                                                val ch = ev.changes.firstOrNull { it.id == down.id } ?: ev.changes.firstOrNull()
                                                if (ch == null || !ch.pressed) break
                                                ch.consume()
                                                val delta = ch.position - lastPos
                                                lastPos = ch.position
                                                val factor = (1f + (delta.x + delta.y) / 180f).coerceIn(0.85f, 1.18f)
                                                viewModel.transformTextClip(
                                                    clipId = tc.id,
                                                    dxFraction = 0f,
                                                    dyFraction = 0f,
                                                    scaleFactor = factor,
                                                    rotationDeltaDeg = 0f
                                                )
                                            }
                                        }
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(12.dp)
                                        .clip(CircleShape)
                                        .background(Color.White)
                                        .border(2.dp, ElectricCyan, CircleShape)
                                )
                            }
                        }
                    }
                }
            }

            // Platform-accurate Safe-Zone Overlay Guide
            if (state.project.showSafeArea && state.project.safeAreaPreset != SafeAreaPreset.NONE) {
                val preset = state.project.safeAreaPreset
                Box(modifier = Modifier.fillMaxSize()) {
                    when (preset) {
                        SafeAreaPreset.IG_REEL -> {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .fillMaxWidth()
                                    .fillMaxHeight(0.18f)
                                    .background(Color(0x33FF5E7E))
                            )
                            Box(
                                modifier = Modifier
                                    .align(Alignment.CenterEnd)
                                    .width(42.dp)
                                    .fillMaxHeight(0.56f)
                                    .background(Color(0x33FF5E7E))
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(start = 18.dp, top = 28.dp, end = 48.dp, bottom = 58.dp)
                                    .border(1.dp, ElectricCyan.copy(alpha = 0.7f), RoundedCornerShape(8.dp))
                            )
                        }
                        SafeAreaPreset.YOUTUBE -> {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 24.dp, vertical = 18.dp)
                                    .border(1.dp, ElectricCyan.copy(alpha = 0.75f), RoundedCornerShape(8.dp))
                            )
                            Box(
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .padding(end = 10.dp, bottom = 10.dp)
                                    .size(width = 62.dp, height = 22.dp)
                                    .background(Color(0x55FF5E7E), RoundedCornerShape(4.dp))
                            )
                        }
                        SafeAreaPreset.WHATSAPP -> {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopCenter)
                                    .fillMaxWidth()
                                    .fillMaxHeight(0.10f)
                                    .background(Color(0x33FF5E7E))
                            )
                            Box(
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .fillMaxWidth()
                                    .fillMaxHeight(0.14f)
                                    .background(Color(0x33FF5E7E))
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 16.dp, vertical = 34.dp)
                                    .border(1.dp, ElectricCyan.copy(alpha = 0.7f), RoundedCornerShape(8.dp))
                            )
                        }
                        SafeAreaPreset.NONE -> Unit
                    }
                    Surface(
                        color = Color(0xCC0A0D16),
                        shape = RoundedCornerShape(50),
                        border = BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.65f)),
                        modifier = Modifier.align(Alignment.TopStart).padding(8.dp)
                    ) {
                        Text(
                            text = preset.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = ElectricCyan,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
            }

            StudioStatusPill(
                message = state.statusMessage,
                onDismiss = { viewModel.clearStatus() },
                compact = true,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = if (state.project.showSafeArea) 34.dp else 4.dp)
            )
        }
    }
}

/**
 * Isolated InShot-style transport controls strip: only the time label recomposes on playhead ticks.
 */
@Composable
internal fun VideoTransportBar(
    viewModel: VideoEditorViewModel,
    totalDurationMs: Long,
    isPlaying: Boolean,
    isLoopPlayback: Boolean = false,
    zoomDpPerSecond: Float,
    canDuplicate: Boolean = false,
    canMute: Boolean = false,
    isMuted: Boolean = false,
    onDuplicate: () -> Unit = {},
    onToggleMute: () -> Unit = {},
    onAddVideo: () -> Unit
) {
    val hapticView = LocalView.current
    Surface(color = MaterialTheme.colorScheme.surfaceContainerLow) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            PlayheadTimeReadout(viewModel, totalDurationMs)
            val actionsScroll = rememberScrollState()
            val barFade = MaterialTheme.colorScheme.surface
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .weight(1f)
                    .horizontalScrollFade(actionsScroll, barFade)
                    .horizontalScroll(actionsScroll),
                horizontalArrangement = Arrangement.Center
            ) {
                IconButton(
                    onClick = {
                        StudioHaptics.tick(hapticView)
                        viewModel.splitSelectedClipAtPlayhead()
                    },
                    modifier = Modifier.testTag("vid_quick_split_btn")
                ) {
                    Icon(Icons.Rounded.ContentCut, contentDescription = "Split at playhead", modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.secondary)
                }
                IconButton(
                    onClick = {
                        StudioHaptics.tick(hapticView)
                        onDuplicate()
                    },
                    enabled = canDuplicate,
                    modifier = Modifier.testTag("vid_quick_dup_btn")
                ) {
                    Icon(
                        Icons.Rounded.ContentCopy,
                        contentDescription = "Duplicate selected clip",
                        modifier = Modifier.size(17.dp),
                        tint = if (canDuplicate) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
                    )
                }
                IconButton(
                    onClick = {
                        StudioHaptics.tick(hapticView)
                        onToggleMute()
                    },
                    enabled = canMute,
                    modifier = Modifier.testTag("vid_quick_mute_btn")
                ) {
                    Icon(
                        if (isMuted) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
                        contentDescription = if (isMuted) "Unmute selected clip" else "Mute selected clip",
                        modifier = Modifier.size(18.dp),
                        tint = when {
                            !canMute -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
                            isMuted -> Color(0xFFFF6B6B)
                            else -> MaterialTheme.colorScheme.onSurface
                        }
                    )
                }
                IconButton(
                    onClick = {
                        StudioHaptics.tick(hapticView)
                        viewModel.stepFrame(-1)
                    },
                    modifier = Modifier.testTag("vid_step_back_btn")
                ) {
                    Icon(Icons.Rounded.ChevronLeft, contentDescription = "Step back 1 frame", modifier = Modifier.size(19.dp))
                }
                IconButton(
                    onClick = {
                        if (totalDurationMs > 0L) {
                            StudioHaptics.tick(hapticView)
                            viewModel.playhead.setPlaying(!isPlaying)
                        }
                    },
                    modifier = Modifier.testTag("vid_play_pause_btn")
                ) {
                    Icon(
                        imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = "Play/Pause",
                        tint = MaterialTheme.colorScheme.secondary
                    )
                }
                IconButton(
                    onClick = {
                        StudioHaptics.tick(hapticView)
                        viewModel.stepFrame(+1)
                    },
                    modifier = Modifier.testTag("vid_step_forward_btn")
                ) {
                    Icon(Icons.Rounded.ChevronRight, contentDescription = "Step forward 1 frame", modifier = Modifier.size(19.dp))
                }
                IconButton(
                    onClick = {
                        StudioHaptics.tick(hapticView)
                        viewModel.toggleLoopPlayback()
                    },
                    modifier = Modifier.testTag("vid_loop_playback_btn")
                ) {
                    Icon(
                        Icons.Rounded.Repeat,
                        contentDescription = if (isLoopPlayback) "Loop playback ON" else "Loop playback OFF",
                        modifier = Modifier.size(17.dp),
                        tint = if (isLoopPlayback) ElectricCyan else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = { viewModel.setZoom(zoomDpPerSecond - 14f) }) {
                    Icon(Icons.Rounded.ZoomOut, contentDescription = "Zoom out timeline", modifier = Modifier.size(18.dp))
                }
                IconButton(onClick = { viewModel.setZoom(zoomDpPerSecond + 14f) }) {
                    Icon(Icons.Rounded.ZoomIn, contentDescription = "Zoom in timeline", modifier = Modifier.size(18.dp))
                }
            }
            IconButton(onClick = onAddVideo) {
                Icon(Icons.Rounded.Add, contentDescription = "Add video clip", tint = ElectricViolet)
            }
        }
    }
}

@Composable
private fun PlayheadTimeReadout(viewModel: VideoEditorViewModel, totalDurationMs: Long) {
    val playheadMs by viewModel.playhead.positionMs.collectAsStateWithLifecycle()
    val hapticView = LocalView.current
    Box(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clickable {
                if (totalDurationMs > 0L) {
                    StudioHaptics.tick(hapticView)
                    val jumpTarget = if (playheadMs < totalDurationMs / 2L) totalDurationMs else 0L
                    viewModel.playhead.seekTo(jumpTarget, totalDurationMs)
                }
            }
            .padding(horizontal = 4.dp)
            .testTag("vid_playhead_jump_btn"),
        contentAlignment = Alignment.CenterStart
    ) {
        Text(
            "${formatTimeMs(playheadMs)} / ${formatTimeMs(totalDurationMs)}",
            style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
            color = MaterialTheme.colorScheme.secondary,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis
        )
    }
}

internal fun buildPreviewColorFilter(
    preset: ImageFilterPreset,
    brightness: Float,
    contrast: Float,
    saturation: Float
): ColorFilter? {
    val isNeutral = preset == ImageFilterPreset.NONE &&
        abs(brightness) < 0.02f &&
        abs(contrast - 1f) < 0.02f &&
        abs(saturation - 1f) < 0.02f
    if (isNeutral) return null

    val cm = ColorMatrix()
    when (preset) {
        ImageFilterPreset.GRAYSCALE, ImageFilterPreset.NOIR -> cm.setToSaturation(0f)
        ImageFilterPreset.VINTAGE -> cm.set(
            ColorMatrix(
                floatArrayOf(
                    1.1f, 0f, 0f, 0f, 12f,
                    0f, 0.95f, 0f, 0f, 6f,
                    0f, 0f, 0.75f, 0f, 0f,
                    0f, 0f, 0f, 1f, 0f
                )
            )
        )
        ImageFilterPreset.WARM -> cm.set(
            ColorMatrix(
                floatArrayOf(
                    1.12f, 0f, 0f, 0f, 0f,
                    0f, 1f, 0f, 0f, 0f,
                    0f, 0f, 0.86f, 0f, 0f,
                    0f, 0f, 0f, 1f, 0f
                )
            )
        )
        ImageFilterPreset.COOL -> cm.set(
            ColorMatrix(
                floatArrayOf(
                    0.88f, 0f, 0f, 0f, 0f,
                    0f, 1f, 0f, 0f, 0f,
                    0f, 0f, 1.15f, 0f, 0f,
                    0f, 0f, 0f, 1f, 0f
                )
            )
        )
        ImageFilterPreset.DRAMATIC -> cm.setToSaturation(0.75f)
        ImageFilterPreset.VIVID -> cm.setToSaturation(1.38f)
        ImageFilterPreset.DEEP_FRIED -> cm.setToSaturation(2.0f)
        ImageFilterPreset.RED_RAGE -> cm.set(
            ColorMatrix(
                floatArrayOf(
                    1.65f, 0f, 0f, 0f, 18f,
                    0f, 0.55f, 0f, 0f, -12f,
                    0f, 0f, 0.50f, 0f, -18f,
                    0f, 0f, 0f, 1f, 0f
                )
            )
        )
        ImageFilterPreset.TEAL_ORANGE -> cm.set(
            ColorMatrix(
                floatArrayOf(
                    1.20f, 0f, 0f, 0f, 8f,
                    0f, 1.02f, 0f, 0f, 0f,
                    0f, 0f, 1.22f, 0f, 10f,
                    0f, 0f, 0f, 1f, 0f
                )
            )
        )
        ImageFilterPreset.SEPIA_GOLD -> cm.set(
            ColorMatrix(
                floatArrayOf(
                    0.42f, 0.78f, 0.22f, 0f, 6f,
                    0.35f, 0.68f, 0.18f, 0f, 2f,
                    0.22f, 0.48f, 0.14f, 0f, -6f,
                    0f, 0f, 0f, 1f, 0f
                )
            )
        )
        ImageFilterPreset.INVERT -> cm.set(
            ColorMatrix(
                floatArrayOf(
                    -1f, 0f, 0f, 0f, 255f,
                    0f, -1f, 0f, 0f, 255f,
                    0f, 0f, -1f, 0f, 255f,
                    0f, 0f, 0f, 1f, 0f
                )
            )
        )
        else -> {}
    }

    if (abs(saturation - 1f) > 0.02f) {
        val sat = ColorMatrix().apply { setToSaturation(saturation.coerceIn(0f, 2f)) }
        cm.timesAssign(sat)
    }
    if (abs(contrast - 1f) > 0.02f || abs(brightness) > 0.02f) {
        val c = contrast.coerceIn(0.4f, 2f)
        val t = (1f - c) * 128f + brightness * 140f
        val bc = ColorMatrix(
            floatArrayOf(
                c, 0f, 0f, 0f, t,
                0f, c, 0f, 0f, t,
                0f, 0f, c, 0f, t,
                0f, 0f, 0f, 1f, 0f
            )
        )
        cm.timesAssign(bc)
    }
    return ColorFilter.colorMatrix(cm)
}

internal fun buildAndroidColorMatrix(
    preset: ImageFilterPreset,
    brightness: Float,
    contrast: Float,
    saturation: Float
): android.graphics.ColorMatrix? {
    val isNeutral = preset == ImageFilterPreset.NONE &&
        abs(brightness) < 0.02f &&
        abs(contrast - 1f) < 0.02f &&
        abs(saturation - 1f) < 0.02f
    if (isNeutral) return null

    val cm = android.graphics.ColorMatrix()
    when (preset) {
        ImageFilterPreset.GRAYSCALE, ImageFilterPreset.NOIR -> cm.setSaturation(0f)
        ImageFilterPreset.VINTAGE -> cm.set(
            floatArrayOf(
                1.1f, 0f, 0f, 0f, 12f,
                0f, 0.95f, 0f, 0f, 6f,
                0f, 0f, 0.75f, 0f, 0f,
                0f, 0f, 0f, 1f, 0f
            )
        )
        ImageFilterPreset.WARM -> cm.set(
            floatArrayOf(
                1.12f, 0f, 0f, 0f, 0f,
                0f, 1f, 0f, 0f, 0f,
                0f, 0f, 0.86f, 0f, 0f,
                0f, 0f, 0f, 1f, 0f
            )
        )
        ImageFilterPreset.COOL -> cm.set(
            floatArrayOf(
                0.88f, 0f, 0f, 0f, 0f,
                0f, 1f, 0f, 0f, 0f,
                0f, 0f, 1.15f, 0f, 0f,
                0f, 0f, 0f, 1f, 0f
            )
        )
        ImageFilterPreset.DRAMATIC -> cm.setSaturation(0.75f)
        ImageFilterPreset.VIVID -> cm.setSaturation(1.38f)
        ImageFilterPreset.DEEP_FRIED -> cm.setSaturation(2.0f)
        ImageFilterPreset.RED_RAGE -> cm.set(
            floatArrayOf(
                1.65f, 0f, 0f, 0f, 18f,
                0f, 0.55f, 0f, 0f, -12f,
                0f, 0f, 0.50f, 0f, -18f,
                0f, 0f, 0f, 1f, 0f
            )
        )
        ImageFilterPreset.TEAL_ORANGE -> cm.set(
            floatArrayOf(
                1.20f, 0f, 0f, 0f, 8f,
                0f, 1.02f, 0f, 0f, 0f,
                0f, 0f, 1.22f, 0f, 10f,
                0f, 0f, 0f, 1f, 0f
            )
        )
        ImageFilterPreset.SEPIA_GOLD -> cm.set(
            floatArrayOf(
                0.42f, 0.78f, 0.22f, 0f, 6f,
                0.35f, 0.68f, 0.18f, 0f, 2f,
                0.22f, 0.48f, 0.14f, 0f, -6f,
                0f, 0f, 0f, 1f, 0f
            )
        )
        ImageFilterPreset.INVERT -> cm.set(
            floatArrayOf(
                -1f, 0f, 0f, 0f, 255f,
                0f, -1f, 0f, 0f, 255f,
                0f, 0f, -1f, 0f, 255f,
                0f, 0f, 0f, 1f, 0f
            )
        )
        else -> {}
    }
    if (abs(saturation - 1f) > 0.02f) {
        val sat = android.graphics.ColorMatrix().apply { setSaturation(saturation.coerceIn(0f, 2f)) }
        cm.postConcat(sat)
    }
    if (abs(contrast - 1f) > 0.02f || abs(brightness) > 0.02f) {
        val c = contrast.coerceIn(0.4f, 2f)
        val t = (1f - c) * 128f + brightness * 140f
        cm.postConcat(
            android.graphics.ColorMatrix(
                floatArrayOf(
                    c, 0f, 0f, 0f, t,
                    0f, c, 0f, 0f, t,
                    0f, 0f, c, 0f, t,
                    0f, 0f, 0f, 1f, 0f
                )
            )
        )
    }
    return cm
}

private fun applyVideoFilterRenderEffect(view: PlayerView, matrix: android.graphics.ColorMatrix?) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        view.setRenderEffect(
            matrix?.let {
                android.graphics.RenderEffect.createColorFilterEffect(
                    android.graphics.ColorMatrixColorFilter(it)
                )
            }
        )
    }
}

internal fun buildPreviewTintOverlay(preset: ImageFilterPreset, brightness: Float): Color {
    val presetTint = when (preset) {
        ImageFilterPreset.GRAYSCALE -> Color(0x55888888)
        ImageFilterPreset.NOIR -> Color(0x66121212)
        ImageFilterPreset.VINTAGE -> Color(0x38C48F4A)
        ImageFilterPreset.WARM -> Color(0x2EFF8A3D)
        ImageFilterPreset.COOL -> Color(0x2E3DA4FF)
        ImageFilterPreset.DRAMATIC -> Color(0x38151522)
        ImageFilterPreset.VIVID -> Color(0x18FFFFFF)
        ImageFilterPreset.DEEP_FRIED -> Color(0x44FF5A00)
        ImageFilterPreset.RED_RAGE -> Color(0x55DC2626)
        ImageFilterPreset.TEAL_ORANGE -> Color(0x2E0891B2)
        ImageFilterPreset.SEPIA_GOLD -> Color(0x40A16207)
        ImageFilterPreset.INVERT -> Color(0x386366F1)
        ImageFilterPreset.NONE -> Color.Transparent
    }
    return when {
        brightness > 0.06f -> Color.White.copy(alpha = (brightness * 0.45f).coerceIn(0f, 0.35f))
        brightness < -0.06f -> Color.Black.copy(alpha = (-brightness * 0.55f).coerceIn(0f, 0.45f))
        else -> presetTint
    }
}
