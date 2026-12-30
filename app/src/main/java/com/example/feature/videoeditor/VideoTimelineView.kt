package com.example.feature.videoeditor

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.common.formatTimeMs
import com.example.core.video.ThumbnailGenerator
import com.example.domain.model.TrackType
import com.example.domain.model.VideoProjectDocument
import com.example.ui.components.StudioHaptics
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.TrackAudioColor
import com.example.ui.theme.TrackOverlayColor
import com.example.ui.theme.TrackSfxColor
import com.example.ui.theme.TrackSubtitleColor
import com.example.ui.theme.TrackTextColor
import com.example.ui.theme.TrackVideoColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Interactive multi-track timeline with ruler, timestamp ticks, playhead scrubber,
 * track labels, mute toggles, clip blocks, and real waveform peak visualization.
 */
@Composable
fun VideoTimelineView(
    project: VideoProjectDocument,
    totalDurationMs: Long,
    playheadMsFlow: StateFlow<Long>,
    zoomDpPerSecond: Float,
    isPlaying: Boolean = false,
    selectedClipId: String?,
    selectedTextClipId: String?,
    selectedAudioClipId: String?,
    onSeek: (Long) -> Unit,
    onZoomChange: (Float) -> Unit = {},
    onSelectVideoClip: (String) -> Unit,
    onSelectTextClip: (String) -> Unit,
    onSelectAudioClip: (String) -> Unit,
    onTrimVideoClip: (String, Long, Long) -> Unit = { _, _, _ -> },
    onTrimAudioClip: (String, Long, Long) -> Unit = { _, _, _ -> },
    onReorderVideoClip: (String, Int) -> Unit = { _, _ -> },
    onToggleTrackMute: (String) -> Unit,
    thumbnailGenerator: ThumbnailGenerator? = null,
    modifier: Modifier = Modifier
) {
    val displayDurationMs = maxOf(totalDurationMs + 3000L, 12_000L)
    val totalWidthDp = ((displayDurationMs / 1000f) * zoomDpPerSecond).dp
    val pxPerMs = with(LocalDensity.current) { zoomDpPerSecond.dp.toPx() / 1000f }
    val hScroll = rememberScrollState()
    val vScroll = rememberScrollState()

    // Auto-scroll timeline to keep playhead comfortably visible during playback
    LaunchedEffect(isPlaying, pxPerMs) {
        if (!isPlaying) return@LaunchedEffect
        playheadMsFlow.collect { posMs ->
            val playheadPx = (posMs * pxPerMs).toInt()
            val viewStart = hScroll.value
            val maxView = hScroll.viewportSize.takeIf { it > 0 } ?: 600
            if (playheadPx > viewStart + (maxView * 0.8f).toInt() || playheadPx < viewStart) {
                hScroll.scrollTo((playheadPx - (maxView * 0.25f).toInt()).coerceAtLeast(0))
            }
        }
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceContainerLowest)
            .verticalScroll(vScroll)
    ) {
        // Fixed Track Header Column
        Column(
            modifier = Modifier
                .width(102.dp)
                .background(MaterialTheme.colorScheme.surfaceContainer)
        ) {
            Box(modifier = Modifier.height(26.dp).fillMaxWidth(), contentAlignment = Alignment.Center) {
                Text("TRACKS", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            project.tracks.forEach { track ->
                Row(
                    modifier = Modifier
                        .height(48.dp)
                        .fillMaxWidth()
                        .padding(start = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = track.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = trackColor(track.type),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    if (track.type == TrackType.MAIN_VIDEO ||
                        track.type == TrackType.OVERLAY_VIDEO ||
                        track.type == TrackType.AUDIO ||
                        track.type == TrackType.SFX
                    ) {
                        IconButton(onClick = { onToggleTrackMute(track.id) }) {
                            Icon(
                                imageVector = if (track.isMuted) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
                                contentDescription = if (track.isMuted) "Unmute ${track.label}" else "Mute ${track.label}",
                                tint = if (track.isMuted) Color(0xFFFF5E7E) else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
        }

        // Scrollable Timeline Area (with two-finger pinch-to-zoom!)
        Box(
            modifier = Modifier
                .weight(1f)
                .pointerInput(zoomDpPerSecond) {
                    awaitEachGesture {
                        var currentZoom = zoomDpPerSecond
                        while (true) {
                            val event = awaitPointerEvent()
                            val pressedCount = event.changes.count { it.pressed }
                            if (pressedCount == 0) break
                            if (pressedCount >= 2) {
                                val z = event.calculateZoom()
                                if (kotlin.math.abs(z - 1f) > 0.01f) {
                                    event.changes.forEach { it.consume() }
                                    currentZoom = (currentZoom * z).coerceIn(24f, 160f)
                                    onZoomChange(currentZoom)
                                }
                            }
                        }
                    }
                }
                .horizontalScroll(hScroll)
        ) {
            Box(modifier = Modifier.width(totalWidthDp)) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    // Time Ruler (tap OR smooth horizontal drag to scrub!)
                    val secCount = (displayDurationMs / 1000L).toInt()
                    Row(
                        modifier = Modifier
                            .height(26.dp)
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.surfaceContainerLow)
                            .pointerInput(pxPerMs, displayDurationMs) {
                                detectTapGestures { offset ->
                                    if (pxPerMs > 0f) {
                                        val targetMs = (offset.x / pxPerMs).toLong().coerceIn(0L, displayDurationMs)
                                        onSeek(targetMs)
                                    }
                                }
                            }
                            .pointerInput(pxPerMs, displayDurationMs) {
                                detectHorizontalDragGestures { change, _ ->
                                    change.consume()
                                    if (pxPerMs > 0f) {
                                        val targetMs = (change.position.x / pxPerMs).toLong().coerceIn(0L, displayDurationMs)
                                        onSeek(targetMs)
                                    }
                                }
                            }
                    ) {
                        for (s in 0..secCount) {
                            Box(
                                modifier = Modifier
                                    .width(zoomDpPerSecond.dp)
                                    .fillMaxHeight(),
                                contentAlignment = Alignment.CenterStart
                            ) {
                                Text(
                                    text = formatTimeMs(s * 1000L, includeTenths = false),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(start = 3.dp)
                                )
                            }
                        }
                    }

                    // Golden beat markers overlay along timeline ruler
                    if (project.beatMarkersMs.isNotEmpty() && pxPerMs > 0f) {
                        Canvas(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(0.dp)
                        ) {
                            val markerColor = Color(0xFFFFD43B)
                            project.beatMarkersMs.forEach { beatMs ->
                                val bx = beatMs * pxPerMs
                                val yCenter = -7.dp.toPx()
                                val r = 4.5.dp.toPx()
                                val diamond = Path().apply {
                                    moveTo(bx, yCenter - r)
                                    lineTo(bx + r, yCenter)
                                    lineTo(bx, yCenter + r)
                                    lineTo(bx - r, yCenter)
                                    close()
                                }
                                drawPath(diamond, color = markerColor)
                            }
                        }
                    }

                    // Track Lanes
                    project.tracks.forEach { track ->
                        val accent = trackColor(track.type)
                        Box(
                            modifier = Modifier
                                .height(48.dp)
                                .fillMaxWidth()
                                .padding(vertical = 3.dp)
                                .background(MaterialTheme.colorScheme.surfaceContainerLow)
                        ) {
                            // Video / Image Overlay Clips with tiled LRU-cached filmstrip thumbnails
                            val timelineHapticView = LocalView.current
                            track.videoClips.forEach { clip ->
                                val startDp = ((clip.timelineStartMs / 1000f) * zoomDpPerSecond).dp
                                val widthVal = ((clip.effectiveDurationMs / 1000f) * zoomDpPerSecond).coerceAtLeast(28f)
                                val widthDp = widthVal.dp
                                val selected = clip.id == selectedClipId
                                val thumbCount = if (clip.isImageClip) 1 else (widthVal / 52f).toInt().coerceIn(1, 4)
                                var thumbBitmaps by remember(clip.mediaPath, clip.trimStartMs, clip.trimEndMs, clip.isImageClip, thumbCount) {
                                    mutableStateOf<List<Bitmap>>(emptyList())
                                }
                                LaunchedEffect(clip.mediaPath, clip.trimStartMs, clip.trimEndMs, clip.isImageClip, thumbCount) {
                                    thumbBitmaps = if (clip.isImageClip && File(clip.mediaPath).exists()) {
                                        withContext(Dispatchers.IO) {
                                            runCatching {
                                                val opts = BitmapFactory.Options().apply { inSampleSize = 4 }
                                                listOfNotNull(BitmapFactory.decodeFile(clip.mediaPath, opts))
                                            }.getOrDefault(emptyList())
                                        }
                                    } else {
                                        val span = (clip.trimEndMs - clip.trimStartMs).coerceAtLeast(200L)
                                        (0 until thumbCount).mapNotNull { idx ->
                                            val sampleMs = clip.trimStartMs + (span * idx) / thumbCount.coerceAtLeast(1)
                                            thumbnailGenerator?.getFrame(clip.mediaPath, sampleMs, 112, 64)
                                        }
                                    }
                                }
                                var reorderAccumPx by remember(clip.id) { mutableStateOf(0f) }
                                Box(
                                    modifier = Modifier
                                        .offset(x = startDp)
                                        .width(widthDp)
                                        .fillMaxHeight()
                                        .then(
                                            if (track.type == TrackType.MAIN_VIDEO) {
                                                Modifier.pointerInput(clip.id, widthDp) {
                                                    detectDragGesturesAfterLongPress(
                                                        onDragStart = { reorderAccumPx = 0f },
                                                        onDragEnd = {
                                                            val threshold = (size.width * 0.45f).coerceAtLeast(36f)
                                                            val delta = when {
                                                                reorderAccumPx > threshold -> +1
                                                                reorderAccumPx < -threshold -> -1
                                                                else -> 0
                                                            }
                                                            if (delta != 0) onReorderVideoClip(clip.id, delta)
                                                            reorderAccumPx = 0f
                                                        },
                                                        onDragCancel = { reorderAccumPx = 0f },
                                                        onDrag = { change, drag ->
                                                            change.consume()
                                                            reorderAccumPx += drag.x
                                                        }
                                                    )
                                                }
                                            } else Modifier
                                        )
                                ) {
                                    Surface(
                                        onClick = {
                                            StudioHaptics.tick(timelineHapticView)
                                            onSelectVideoClip(clip.id)
                                        },
                                        color = accent.copy(alpha = if (selected) 0.85f else 0.45f),
                                        shape = RoundedCornerShape(6.dp),
                                        border = if (selected) BorderStroke(2.dp, Color.White) else BorderStroke(1.dp, accent),
                                        modifier = Modifier.fillMaxSize()
                                    ) {
                                        Box(modifier = Modifier.fillMaxSize()) {
                                            val bmps = thumbBitmaps.filter { !it.isRecycled }
                                            if (bmps.isNotEmpty()) {
                                                Row(modifier = Modifier.fillMaxSize()) {
                                                    bmps.forEach { bmp ->
                                                        Image(
                                                            bitmap = bmp.asImageBitmap(),
                                                            contentDescription = null,
                                                            contentScale = ContentScale.Crop,
                                                            alpha = 0.56f,
                                                            modifier = Modifier.weight(1f).fillMaxHeight()
                                                        )
                                                    }
                                                }
                                            }
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxSize()
                                                    .background(Color(0x55060912))
                                                    .padding(horizontal = if (selected) 14.dp else 6.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    text = "${clip.displayName}${if (clip.speed != 1f) " ${clip.speed}x" else ""}${if (clip.isMuted) " 🔇" else ""}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = Color.White,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                    }
                                    // Direct draggable left/right edge trim handles on selected video clip
                                    if (selected && pxPerMs > 0f) {
                                        Box(
                                            modifier = Modifier
                                                .align(Alignment.CenterStart)
                                                .width(12.dp)
                                                .fillMaxHeight()
                                                .clip(RoundedCornerShape(topStart = 6.dp, bottomStart = 6.dp))
                                                .background(ElectricCyan)
                                                .pointerInput(clip.id, clip.trimStartMs, clip.trimEndMs, pxPerMs) {
                                                    detectHorizontalDragGestures { change, dragAmount ->
                                                        change.consume()
                                                        val deltaMs = ((dragAmount / pxPerMs) * clip.speed).toLong()
                                                        onTrimVideoClip(clip.id, clip.trimStartMs + deltaMs, clip.trimEndMs)
                                                    }
                                                }
                                        )
                                        Box(
                                            modifier = Modifier
                                                .align(Alignment.CenterEnd)
                                                .width(12.dp)
                                                .fillMaxHeight()
                                                .clip(RoundedCornerShape(topEnd = 6.dp, bottomEnd = 6.dp))
                                                .background(ElectricCyan)
                                                .pointerInput(clip.id, clip.trimStartMs, clip.trimEndMs, pxPerMs) {
                                                    detectHorizontalDragGestures { change, dragAmount ->
                                                        change.consume()
                                                        val deltaMs = ((dragAmount / pxPerMs) * clip.speed).toLong()
                                                        onTrimVideoClip(clip.id, clip.trimStartMs, clip.trimEndMs + deltaMs)
                                                    }
                                                }
                                        )
                                    }
                                }
                            }

                            // Text & Subtitle Clips
                            track.textClips.forEach { tc ->
                                val startDp = ((tc.timelineStartMs / 1000f) * zoomDpPerSecond).dp
                                val widthDp = (((tc.durationMs / 1000f) * zoomDpPerSecond).coerceAtLeast(24f)).dp
                                val selected = tc.id == selectedTextClipId
                                Surface(
                                    onClick = { onSelectTextClip(tc.id) },
                                    color = accent.copy(alpha = if (selected) 0.9f else 0.48f),
                                    shape = RoundedCornerShape(6.dp),
                                    border = if (selected) BorderStroke(2.dp, MaterialTheme.colorScheme.onSurface) else null,
                                    modifier = Modifier.offset(x = startDp).width(widthDp).fillMaxHeight()
                                ) {
                                    Box(modifier = Modifier.fillMaxSize().padding(horizontal = 6.dp), contentAlignment = Alignment.CenterStart) {
                                        Text(
                                            text = tc.text,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color(0xFF10131F),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }

                            // Audio & SFX Clips with Real Waveform Peaks
                            track.audioClips.forEach { ac ->
                                val startDp = ((ac.timelineStartMs / 1000f) * zoomDpPerSecond).dp
                                val widthDp = (((ac.effectiveDurationMs / 1000f) * zoomDpPerSecond).coerceAtLeast(24f)).dp
                                val selected = ac.id == selectedAudioClipId
                                Box(modifier = Modifier.offset(x = startDp).width(widthDp).fillMaxHeight()) {
                                    Surface(
                                        onClick = {
                                            StudioHaptics.tick(timelineHapticView)
                                            onSelectAudioClip(ac.id)
                                        },
                                        color = accent.copy(alpha = when {
                                            ac.isMuted -> 0.16f
                                            selected -> 0.65f
                                            else -> 0.34f
                                        }),
                                        shape = RoundedCornerShape(6.dp),
                                        border = if (selected) BorderStroke(2.dp, MaterialTheme.colorScheme.onSurface) else BorderStroke(1.dp, accent),
                                        modifier = Modifier.fillMaxSize()
                                    ) {
                                        Box(modifier = Modifier.fillMaxSize()) {
                                            val barBaseColor = MaterialTheme.colorScheme.onSurface
                                            Canvas(modifier = Modifier.fillMaxSize().padding(horizontal = if (selected) 12.dp else 2.dp, vertical = 4.dp)) {
                                                val peaks = ac.waveformPeaks.ifEmpty {
                                                    val bars = (size.width / 6f).toInt().coerceIn(6, 28)
                                                    List(bars) { idx -> 0.22f + ((idx * 17) % 5) * 0.12f }
                                                }
                                                val count = peaks.size
                                                val stepX = size.width / count.coerceAtLeast(1)
                                                val midY = size.height / 2f
                                                val durMs = ac.effectiveDurationMs.coerceAtLeast(1L).toFloat()
                                                val fadeInFrac = (ac.fadeInMs / durMs).coerceIn(0f, 0.48f)
                                                val fadeOutFrac = (ac.fadeOutMs / durMs).coerceIn(0f, 0.48f)
                                                val barAlpha = if (ac.isMuted) 0.24f else if (ac.waveformPeaks.isEmpty()) 0.36f else 0.78f
                                                peaks.forEachIndexed { i, peak ->
                                                    val posFrac = (i + 0.5f) / count.coerceAtLeast(1)
                                                    val env = when {
                                                        fadeInFrac > 0.01f && posFrac < fadeInFrac -> (posFrac / fadeInFrac).coerceIn(0.1f, 1f)
                                                        fadeOutFrac > 0.01f && posFrac > 1f - fadeOutFrac -> ((1f - posFrac) / fadeOutFrac).coerceIn(0.1f, 1f)
                                                        else -> 1f
                                                    }
                                                    val h = (peak * env * size.height * 0.85f).coerceAtLeast(2.5f)
                                                    val x = i * stepX + stepX / 2f
                                                    drawLine(
                                                        color = barBaseColor.copy(alpha = barAlpha),
                                                        start = Offset(x, midY - h / 2f),
                                                        end = Offset(x, midY + h / 2f),
                                                        strokeWidth = (stepX * 0.55f).coerceIn(1.5f, 4f)
                                                    )
                                                }
                                                if (fadeInFrac > 0.01f) {
                                                    val fx = size.width * fadeInFrac
                                                    drawLine(
                                                        color = ElectricCyan.copy(alpha = 0.85f),
                                                        start = Offset(0f, size.height),
                                                        end = Offset(fx, 0f),
                                                        strokeWidth = 1.5.dp.toPx()
                                                    )
                                                }
                                                if (fadeOutFrac > 0.01f) {
                                                    val fx = size.width * (1f - fadeOutFrac)
                                                    drawLine(
                                                        color = ElectricCyan.copy(alpha = 0.85f),
                                                        start = Offset(fx, 0f),
                                                        end = Offset(size.width, size.height),
                                                        strokeWidth = 1.5.dp.toPx()
                                                    )
                                                }
                                            }
                                            Text(
                                                text = "${if (ac.isMuted) "🔇 " else ""}${if (ac.isLooping) "↻ " else ""}${ac.displayName}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (ac.isMuted) MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f) else MaterialTheme.colorScheme.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.align(Alignment.TopStart).padding(horizontal = if (selected) 14.dp else 4.dp, vertical = 1.dp)
                                            )
                                        }
                                    }
                                    if (selected && pxPerMs > 0f) {
                                        Box(
                                            modifier = Modifier
                                                .align(Alignment.CenterStart)
                                                .width(11.dp)
                                                .fillMaxHeight()
                                                .clip(RoundedCornerShape(topStart = 6.dp, bottomStart = 6.dp))
                                                .background(ElectricCyan)
                                                .pointerInput(ac.id, ac.trimStartMs, ac.trimEndMs, pxPerMs) {
                                                    detectHorizontalDragGestures { change, dragAmount ->
                                                        change.consume()
                                                        val deltaMs = (dragAmount / pxPerMs).toLong()
                                                        onTrimAudioClip(ac.id, ac.trimStartMs + deltaMs, ac.trimEndMs)
                                                    }
                                                }
                                        )
                                        Box(
                                            modifier = Modifier
                                                .align(Alignment.CenterEnd)
                                                .width(11.dp)
                                                .fillMaxHeight()
                                                .clip(RoundedCornerShape(topEnd = 6.dp, bottomEnd = 6.dp))
                                                .background(ElectricCyan)
                                                .pointerInput(ac.id, ac.trimStartMs, ac.trimEndMs, pxPerMs) {
                                                    detectHorizontalDragGestures { change, dragAmount ->
                                                        change.consume()
                                                        val deltaMs = (dragAmount / pxPerMs).toLong()
                                                        onTrimAudioClip(ac.id, ac.trimStartMs, ac.trimEndMs + deltaMs)
                                                    }
                                                }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Subtle golden vertical beat guide lines spanning tracks
                val totalTracksHeightDp = (26 + project.tracks.size * 48).dp
                if (project.beatMarkersMs.isNotEmpty() && pxPerMs > 0f) {
                    Canvas(modifier = Modifier.width(totalWidthDp).height(totalTracksHeightDp)) {
                        val lineColor = Color(0x55FFD43B)
                        project.beatMarkersMs.forEach { beatMs ->
                            val bx = beatMs * pxPerMs
                            drawLine(
                                color = lineColor,
                                start = Offset(bx, 26.dp.toPx()),
                                end = Offset(bx, size.height),
                                strokeWidth = 1.dp.toPx()
                            )
                        }
                    }
                }

                // Isolated playhead line: updates GPU translationX only — ZERO recomposition of clip cards/waveforms!
                TimelinePlayheadLine(
                    playheadMsFlow = playheadMsFlow,
                    pxPerMs = pxPerMs,
                    heightDp = totalTracksHeightDp
                )
            }
        }
    }
}

@Composable
private fun TimelinePlayheadLine(
    playheadMsFlow: StateFlow<Long>,
    pxPerMs: Float,
    heightDp: androidx.compose.ui.unit.Dp
) {
    val playheadMs by playheadMsFlow.collectAsStateWithLifecycle()
    Box(
        modifier = Modifier
            .graphicsLayer {
                translationX = playheadMs * pxPerMs
            }
            .width(2.5.dp)
            .height(heightDp)
            .background(ElectricCyan)
    )
}

private fun trackColor(type: TrackType): Color = when (type) {
    TrackType.MAIN_VIDEO -> TrackVideoColor
    TrackType.OVERLAY_VIDEO, TrackType.OVERLAY_IMAGE -> TrackOverlayColor
    TrackType.TEXT -> TrackTextColor
    TrackType.SUBTITLE -> TrackSubtitleColor
    TrackType.AUDIO -> TrackAudioColor
    TrackType.SFX -> TrackSfxColor
}
