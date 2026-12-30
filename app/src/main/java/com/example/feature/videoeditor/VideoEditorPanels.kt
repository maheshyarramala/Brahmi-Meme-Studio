package com.example.feature.videoeditor

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.border
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.RotateRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Audiotrack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Flip
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.example.core.audio.BuiltInSfxCatalog
import com.example.core.common.formatTimeMs
import com.example.data.local.DialoguePresetCatalog
import com.example.domain.model.AppFont
import com.example.domain.model.CaptionAnimationPreset
import com.example.domain.model.ImageFilterPreset
import com.example.domain.model.TrackType
import com.example.domain.model.TransitionType
import com.example.domain.model.VoiceEffectPreset
import com.example.ui.components.HexColorPickerDialog
import com.example.ui.components.ResettableSliderRow
import com.example.ui.components.StudioHaptics
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.StudioCoral

private val captionColorPalette = listOf(
    0xFFFFFFFFL, 0xFF000000L, 0xFFFFD43BL, 0xFF00D2FFL,
    0xFF7B61FFL, 0xFFFF5E7EL, 0xFF00D6A0L, 0xFFFF6B35L
)

@Composable
internal fun VideoClipPanel(
    state: VideoEditorUiState,
    viewModel: VideoEditorViewModel,
    onAddVideo: () -> Unit,
    onAddOverlayVideo: () -> Unit,
    onAddOverlayImage: () -> Unit,
    onOpenCutoutStudio: () -> Unit = {},
    onOpenStickerLibrary: () -> Unit = {}
) {
    LazyColumn(contentPadding = PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.horizontalScroll(rememberScrollState())
            ) {
                FilterChip(selected = false, onClick = onAddVideo, label = { Text("+ Video") })
                FilterChip(selected = false, onClick = onAddOverlayVideo, label = { Text("+ Video PiP") })
                FilterChip(selected = false, onClick = onAddOverlayImage, label = { Text("+ Image PiP") })
                FilterChip(
                    selected = false,
                    onClick = onOpenStickerLibrary,
                    label = { Text("+ My Stickers") },
                    modifier = Modifier.testTag("video_open_sticker_library_btn")
                )
                FilterChip(
                    selected = false,
                    onClick = onOpenCutoutStudio,
                    leadingIcon = { Icon(Icons.Rounded.ContentCut, contentDescription = null, tint = ElectricCyan, modifier = Modifier.size(15.dp)) },
                    label = { Text("+ Cutout / BG") }
                )
                FilterChip(
                    selected = false,
                    onClick = { viewModel.splitSelectedClipAtPlayhead() },
                    leadingIcon = { Icon(Icons.Rounded.ContentCut, contentDescription = null, modifier = Modifier.size(15.dp)) },
                    label = { Text("Split") }
                )
                FilterChip(
                    selected = false,
                    onClick = { viewModel.duplicateSelectedClip() },
                    leadingIcon = { Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(15.dp)) },
                    label = { Text("Dup") }
                )
                FilterChip(selected = false, onClick = { viewModel.insertFreezeFrame() }, label = { Text("Freeze 2s") })
                FilterChip(
                    selected = false,
                    onClick = { viewModel.rotateSelected90() },
                    leadingIcon = { Icon(Icons.AutoMirrored.Rounded.RotateRight, contentDescription = null, modifier = Modifier.size(15.dp)) },
                    label = { Text("Rotate") }
                )
                FilterChip(
                    selected = false,
                    onClick = { viewModel.flipSelectedH() },
                    leadingIcon = { Icon(Icons.Rounded.Flip, contentDescription = null, modifier = Modifier.size(15.dp)) },
                    label = { Text("Flip") }
                )
                FilterChip(
                    selected = state.selectedVideoClip?.isMuted == true,
                    onClick = { viewModel.toggleSelectedMute() },
                    label = { Text(if (state.selectedVideoClip?.isMuted == true) "Unmute" else "Mute") }
                )
                FilterChip(
                    selected = false,
                    enabled = state.selectedVideoClip != null && state.selectedVideoClip?.isImageClip == false,
                    onClick = { viewModel.extractAudioFromSelectedClip() },
                    leadingIcon = { Icon(Icons.Rounded.Audiotrack, contentDescription = null, modifier = Modifier.size(15.dp)) },
                    label = { Text("Extract Audio") }
                )
                var showReverseDialog by remember { mutableStateOf(false) }
                FilterChip(
                    selected = state.reverseProgressPercent != null,
                    enabled = state.selectedVideoClip != null &&
                        state.selectedVideoClip?.isImageClip == false &&
                        state.selectedVideoClip?.isFreezeFrame == false &&
                        state.reverseProgressPercent == null,
                    onClick = { showReverseDialog = true },
                    label = { Text("Reverse") },
                    modifier = Modifier.testTag("video_reverse_clip_btn")
                )
                if (showReverseDialog) {
                    AlertDialog(
                        onDismissRequest = { showReverseDialog = false },
                        title = { Text("Reverse Video Clip") },
                        text = {
                            Text("Encodes a new reversed H.264 MP4 offline (max 60s, capped at 720p for safe memory usage). Original clip stays reversible via Undo.")
                        },
                        confirmButton = {
                            Button(
                                onClick = {
                                    showReverseDialog = false
                                    viewModel.reverseSelectedClip(com.example.core.video.ReverseAudioMode.REVERSE_AUDIO)
                                }
                            ) { Text("Reverse + Audio") }
                        },
                        dismissButton = {
                            Row {
                                TextButton(onClick = {
                                    showReverseDialog = false
                                    viewModel.reverseSelectedClip(com.example.core.video.ReverseAudioMode.MUTE)
                                }) { Text("Mute & Reverse") }
                                TextButton(onClick = { showReverseDialog = false }) { Text("Cancel") }
                            }
                        }
                    )
                }
                FilterChip(
                    selected = false,
                    onClick = { viewModel.deleteSelectedItem() },
                    leadingIcon = { Icon(Icons.Rounded.Delete, contentDescription = null, tint = StudioCoral, modifier = Modifier.size(15.dp)) },
                    label = { Text("Delete") }
                )
            }
        }
        val revPct = state.reverseProgressPercent
        if (revPct != null) {
            item {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier.fillMaxWidth().testTag("video_reverse_progress_card")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                state.reverseStageLabel ?: "Reversing video… $revPct%",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.secondary
                            )
                            androidx.compose.material3.LinearProgressIndicator(
                                progress = { (revPct / 100f).coerceIn(0f, 1f) },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        TextButton(
                            onClick = { viewModel.cancelReverse() },
                            modifier = Modifier.testTag("video_reverse_cancel_btn")
                        ) {
                            Text("Cancel")
                        }
                    }
                }
            }
        }
        val clip = state.selectedVideoClip
        if (clip != null) {
            item {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.horizontalScroll(rememberScrollState())
                ) {
                    Icon(Icons.Rounded.Speed, contentDescription = null, tint = ElectricCyan, modifier = Modifier.size(16.dp))
                    listOf(0.5f, 1.0f, 1.5f, 2.0f).forEach { spd ->
                        FilterChip(selected = clip.speed == spd, onClick = { viewModel.setSelectedSpeed(spd) }, label = { Text("${spd}x") })
                    }
                    if (clip.speed != 1.0f) {
                        FilterChip(
                            selected = false,
                            onClick = { viewModel.setSelectedSpeed(1.0f) },
                            label = { Text("Reset 1x") },
                            modifier = Modifier.testTag("vid_reset_speed_chip")
                        )
                    }
                    val clipHaptic = LocalView.current
                    FilterChip(selected = false, onClick = { StudioHaptics.tick(clipHaptic); viewModel.moveSelectedClip(-1) }, label = { Text("Move ←") })
                    FilterChip(selected = false, onClick = { StudioHaptics.tick(clipHaptic); viewModel.moveSelectedClip(+1) }, label = { Text("Move →") })
                }
            }
            item {
                val maxSrc = clip.sourceDurationMs.coerceAtLeast(500L).toFloat()
                val trimDurSec = ((clip.trimEndMs - clip.trimStartMs).coerceAtLeast(0L)) / 1000f
                Text(
                    "Trim: ${"%.2f".format(clip.trimStartMs / 1000f)}s – ${"%.2f".format(clip.trimEndMs / 1000f)}s (${"%.1f".format(trimDurSec)}s) • Vol ${(clip.volume * 100).toInt()}%",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.secondary
                )
                ResettableSliderRow(
                    label = "Trim Start",
                    valueText = "${"%.2f".format(clip.trimStartMs / 1000f)}s",
                    value = clip.trimStartMs.toFloat().coerceIn(0f, (maxSrc - 200f).coerceAtLeast(100f)),
                    defaultValue = 0f,
                    onValueChange = { s -> viewModel.trimSelectedClip(s.toLong(), clip.trimEndMs) },
                    valueRange = 0f..(maxSrc - 200f).coerceAtLeast(100f),
                    resetEpsilon = 20f,
                    resetTestTag = "vid_reset_trim_start"
                )
                ResettableSliderRow(
                    label = "Trim End",
                    valueText = "${"%.2f".format(clip.trimEndMs / 1000f)}s",
                    value = clip.trimEndMs.toFloat().coerceIn(clip.trimStartMs + 200f, maxSrc),
                    defaultValue = maxSrc,
                    onValueChange = { e -> viewModel.trimSelectedClip(clip.trimStartMs, e.toLong()) },
                    valueRange = (clip.trimStartMs + 200f).coerceAtMost(maxSrc - 1f)..maxSrc,
                    resetEpsilon = 20f,
                    resetTestTag = "vid_reset_trim_end"
                )
            }
            item {
                Text("Crop & Framing", style = MaterialTheme.typography.labelSmall)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                    FilterChip(
                        selected = state.isCropModeActive,
                        onClick = { viewModel.setCropModeActive(!state.isCropModeActive) },
                        label = { Text(if (state.isCropModeActive) "Crop Frame ON" else "Drag Crop", maxLines = 1, softWrap = false) },
                        modifier = Modifier.testTag("vid_crop_frame_btn")
                    )
                    FilterChip(
                        selected = clip.cropLeft == 0f && clip.cropRight == 1f && clip.cropTop == 0f && clip.cropBottom == 1f,
                        onClick = { viewModel.updateSelectedVideoClip(true) { it.copy(cropLeft = 0f, cropTop = 0f, cropRight = 1f, cropBottom = 1f) } },
                        label = { Text("Full") }
                    )
                    FilterChip(
                        selected = clip.cropLeft > 0.1f && clip.cropTop == 0f,
                        onClick = { viewModel.updateSelectedVideoClip(true) { it.copy(cropLeft = 0.15f, cropTop = 0f, cropRight = 0.85f, cropBottom = 1f) } },
                        label = { Text("Center Cut") }
                    )
                    FilterChip(
                        selected = clip.cropTop > 0.1f && clip.cropLeft == 0f,
                        onClick = { viewModel.updateSelectedVideoClip(true) { it.copy(cropLeft = 0f, cropTop = 0.15f, cropRight = 1f, cropBottom = 0.85f) } },
                        label = { Text("Letterbox") }
                    )
                }
            }
            item {
                ResettableSliderRow(
                    label = "Volume",
                    valueText = "${(clip.volume * 100).toInt()}%",
                    value = clip.volume,
                    defaultValue = 1f,
                    onValueChange = { v -> viewModel.updateSelectedVideoClip { it.copy(volume = v) } },
                    valueRange = 0f..2f,
                    sliderTestTag = "vid_clip_volume_slider",
                    resetTestTag = "vid_clip_volume_reset"
                )
                ResettableSliderRow(
                    label = "Fade In",
                    valueText = "${clip.fadeInMs}ms",
                    value = clip.fadeInMs.toFloat().coerceIn(0f, 3000f),
                    defaultValue = 0f,
                    onValueChange = { v -> viewModel.updateSelectedVideoClip { it.copy(fadeInMs = v.toLong()) } },
                    valueRange = 0f..3000f,
                    resetEpsilon = 1f,
                    sliderTestTag = "vid_clip_fade_in_slider",
                    resetTestTag = "vid_clip_fade_in_reset"
                )
                ResettableSliderRow(
                    label = "Fade Out",
                    valueText = "${clip.fadeOutMs}ms",
                    value = clip.fadeOutMs.toFloat().coerceIn(0f, 3000f),
                    defaultValue = 0f,
                    onValueChange = { v -> viewModel.updateSelectedVideoClip { it.copy(fadeOutMs = v.toLong()) } },
                    valueRange = 0f..3000f,
                    resetEpsilon = 1f,
                    sliderTestTag = "vid_clip_fade_out_slider",
                    resetTestTag = "vid_clip_fade_out_reset"
                )
                ResettableSliderRow(
                    label = "PiP Scale",
                    valueText = "${(clip.pipScale * 100).toInt()}%",
                    value = clip.pipScale,
                    defaultValue = 1f,
                    onValueChange = { s -> viewModel.updateSelectedVideoClip { it.copy(pipScale = s) } },
                    valueRange = 0.15f..1.5f,
                    sliderTestTag = "vid_clip_scale_slider",
                    resetTestTag = "vid_clip_scale_reset"
                )
                ResettableSliderRow(
                    label = "Opacity",
                    valueText = "${(clip.opacity * 100).toInt()}%",
                    value = clip.opacity,
                    defaultValue = 1f,
                    onValueChange = { o -> viewModel.updateSelectedVideoClip { it.copy(opacity = o) } },
                    valueRange = 0.1f..1f,
                    sliderTestTag = "vid_clip_opacity_slider",
                    resetTestTag = "vid_clip_opacity_reset"
                )
                val isOverlayClip = state.project.tracks.any { t ->
                    t.type != TrackType.MAIN_VIDEO && t.videoClips.any { it.id == clip.id }
                }
                if (isOverlayClip || state.activeTool == "PIP") {
                    val hapticView = LocalView.current
                    Text("PiP Frame Style", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                    ResettableSliderRow(
                        label = "Corner Radius",
                        valueText = "${clip.pipCornerRadiusDp.toInt()}dp",
                        value = clip.pipCornerRadiusDp,
                        defaultValue = 10f,
                        onValueChange = { r -> viewModel.updateSelectedVideoClip { it.copy(pipCornerRadiusDp = r) } },
                        valueRange = 0f..48f,
                        resetEpsilon = 0.5f,
                        sliderTestTag = "vid_pip_corner_slider",
                        resetTestTag = "vid_pip_corner_reset"
                    )
                    ResettableSliderRow(
                        label = "Border Width",
                        valueText = "${String.format("%.1f", clip.pipBorderWidthDp)}dp",
                        value = clip.pipBorderWidthDp,
                        defaultValue = 0f,
                        onValueChange = { w -> viewModel.updateSelectedVideoClip { it.copy(pipBorderWidthDp = w) } },
                        valueRange = 0f..10f,
                        resetEpsilon = 0.1f,
                        sliderTestTag = "vid_pip_border_slider",
                        resetTestTag = "vid_pip_border_reset"
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.horizontalScroll(rememberScrollState())
                    ) {
                        FilterChip(
                            selected = clip.pipShadowEnabled,
                            onClick = {
                                StudioHaptics.tick(hapticView)
                                viewModel.updateSelectedVideoClip { it.copy(pipShadowEnabled = !it.pipShadowEnabled) }
                            },
                            label = { Text(if (clip.pipShadowEnabled) "Shadow ON" else "Shadow", maxLines = 1, softWrap = false) },
                            modifier = Modifier.testTag("vid_pip_shadow_chip")
                        )
                        if (clip.pipBorderWidthDp > 0.25f) {
                            var showPipHexDialog by remember { mutableStateOf(false) }
                            val pipSwatches = remember(state.recentColors) {
                                val baseRgbs = captionColorPalette.map { it and 0x00FFFFFFL }.toSet()
                                state.recentColors.filter { (it and 0x00FFFFFFL) !in baseRgbs } + captionColorPalette
                            }
                            Box(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clickable {
                                        StudioHaptics.tick(hapticView)
                                        showPipHexDialog = true
                                    }
                                    .testTag("vid_pip_hex_picker"),
                                contentAlignment = Alignment.Center
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(26.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                                        .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Rounded.Add, contentDescription = "Custom border color", modifier = Modifier.size(16.dp))
                                }
                            }
                            if (state.recentColors.isNotEmpty()) {
                                FilterChip(
                                    selected = false,
                                    onClick = { StudioHaptics.tick(hapticView); viewModel.clearRecentColors() },
                                    leadingIcon = { Icon(Icons.Rounded.Close, contentDescription = null, modifier = Modifier.size(14.dp)) },
                                    label = { Text("Clear", maxLines = 1, softWrap = false) }
                                )
                            }
                            pipSwatches.forEach { hex ->
                                val isSelected = (clip.pipBorderColorHex and 0x00FFFFFFL) == (hex and 0x00FFFFFFL)
                                Box(
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .clickable {
                                            StudioHaptics.tick(hapticView)
                                            viewModel.updateSelectedVideoClip { it.copy(pipBorderColorHex = hex) }
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(26.dp)
                                            .clip(CircleShape)
                                            .background(Color(hex.toInt()))
                                            .then(
                                                if (isSelected) Modifier.border(2.dp, ElectricCyan, CircleShape)
                                                else Modifier.border(1.dp, Color.White.copy(alpha = 0.4f), CircleShape)
                                            )
                                    )
                                }
                            }
                            if (showPipHexDialog) {
                                HexColorPickerDialog(
                                    initialHex = clip.pipBorderColorHex,
                                    title = "PiP Border Color",
                                    onDismiss = { showPipHexDialog = false },
                                    onApply = { argb ->
                                        viewModel.recordRecentColor(argb)
                                        viewModel.updateSelectedVideoClip { it.copy(pipBorderColorHex = argb) }
                                        showPipHexDialog = false
                                    }
                                )
                            }
                        }
                    }
                }
            }
            item {
                Text("Chroma Key (Green Screen)", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.horizontalScroll(rememberScrollState())
                ) {
                    FilterChip(
                        selected = clip.chromaKeyEnabled,
                        onClick = { viewModel.setSelectedChromaKey(enabled = !clip.chromaKeyEnabled) },
                        label = { Text(if (clip.chromaKeyEnabled) "Key ON" else "Enable Key") }
                    )
                    if (clip.chromaKeyEnabled) {
                        listOf(
                            "Green" to 0xFF00FF00L,
                            "Blue" to 0xFF0044FFL,
                            "White" to 0xFFFFFFFFL,
                            "Black" to 0xFF000000L
                        ).forEach { (label, hex) ->
                            FilterChip(
                                selected = clip.chromaKeyColorHex == hex,
                                onClick = { viewModel.setSelectedChromaKey(colorHex = hex) },
                                label = { Text(label) }
                            )
                        }
                    }
                }
                if (clip.chromaKeyEnabled) {
                    ResettableSliderRow(
                        label = "Key Similarity",
                        valueText = "${(clip.chromaKeySimilarity * 100).toInt()}%",
                        value = clip.chromaKeySimilarity,
                        defaultValue = 0.28f,
                        onValueChange = { v -> viewModel.setSelectedChromaKey(similarity = v) },
                        valueRange = 0.08f..0.65f,
                        sliderTestTag = "vid_chroma_similarity_slider",
                        resetTestTag = "vid_chroma_similarity_reset"
                    )
                }
            }
        }
    }
}

@Composable
internal fun VideoTextPanel(state: VideoEditorUiState, viewModel: VideoEditorViewModel, fonts: List<AppFont>) {
    var dialogueLang by remember { mutableStateOf("TE") }
    var showSrtDialog by remember { mutableStateOf(false) }
    var srtDraft by remember { mutableStateOf("") }
    val ctx = LocalContext.current
    if (showSrtDialog) {
        AlertDialog(
            onDismissRequest = { showSrtDialog = false },
            title = { Text("SRT Subtitles (EN / TE / HI)") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Paste SRT cues below to import onto the timeline, or copy current captions as UTF-8 SRT.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = srtDraft,
                        onValueChange = { srtDraft = it },
                        label = { Text("SRT text") },
                        placeholder = { Text("1\n00:00:00,000 --> 00:00:02,500\nఇది మామూలు కాదు!") },
                        minLines = 5,
                        maxLines = 9,
                        modifier = Modifier.fillMaxWidth().testTag("vid_srt_text_input")
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.importSrtSubtitles(srtDraft)
                        showSrtDialog = false
                    },
                    modifier = Modifier.testTag("vid_srt_import_confirm")
                ) {
                    Text("Import")
                }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    TextButton(
                        onClick = {
                            val exported = viewModel.exportSrtSubtitles()
                            srtDraft = exported
                            if (exported.isNotBlank()) {
                                val cm = ctx.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                                cm.setPrimaryClip(android.content.ClipData.newPlainText("Brahmi SRT", exported))
                                android.widget.Toast.makeText(ctx, "Copied SRT to clipboard", android.widget.Toast.LENGTH_SHORT).show()
                            } else {
                                android.widget.Toast.makeText(ctx, "No captions to export yet", android.widget.Toast.LENGTH_SHORT).show()
                            }
                        },
                        modifier = Modifier.testTag("vid_srt_export_copy")
                    ) {
                        Text("Copy SRT")
                    }
                    TextButton(onClick = { showSrtDialog = false }) { Text("Close") }
                }
            }
        )
    }
    LazyColumn(contentPadding = PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                FilterChip(selected = false, onClick = { viewModel.addTextOverlay("MEME TEXT", false) }, label = { Text("+ Caption") })
                FilterChip(selected = false, onClick = { viewModel.addTextOverlay("Subtitle line", true) }, label = { Text("+ Subtitle") })
                FilterChip(selected = false, onClick = { viewModel.addTextOverlay("ఇది మామూలు కాదు!", false, "noto_sans_telugu") }, label = { Text("+ Telugu") })
                FilterChip(selected = false, onClick = { viewModel.addTextOverlay("क्या बात है भाई!", false, "noto_sans_devanagari") }, label = { Text("+ Hindi") })
                FilterChip(
                    selected = false,
                    onClick = {
                        srtDraft = viewModel.exportSrtSubtitles()
                        showSrtDialog = true
                    },
                    label = { Text("SRT", maxLines = 1, softWrap = false) },
                    modifier = Modifier.testTag("vid_text_srt_chip")
                )
                if (state.selectedTextClip != null) {
                    FilterChip(
                        selected = false,
                        onClick = { viewModel.duplicateSelectedTextClip() },
                        leadingIcon = { Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(15.dp)) },
                        label = { Text("Dup", maxLines = 1, softWrap = false) },
                        modifier = Modifier.testTag("vid_text_dup_chip")
                    )
                    FilterChip(
                        selected = false,
                        onClick = { viewModel.deleteSelectedItem() },
                        leadingIcon = { Icon(Icons.Rounded.Delete, contentDescription = null, tint = StudioCoral, modifier = Modifier.size(15.dp)) },
                        label = { Text("Delete", maxLines = 1, softWrap = false) }
                    )
                }
            }
        }
        item {
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.horizontalScroll(rememberScrollState())
            ) {
                Text("Dialogues:", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                listOf("TE" to "Telugu", "HI" to "Hindi", "EN" to "English").forEach { (code, label) ->
                    FilterChip(
                        selected = dialogueLang == code,
                        onClick = { dialogueLang = code },
                        label = { Text(label) }
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                DialoguePresetCatalog.byLanguage(dialogueLang).forEach { preset ->
                    FilterChip(
                        selected = false,
                        onClick = { viewModel.addDialoguePreset(preset) },
                        label = { Text(preset.text, maxLines = 1) }
                    )
                }
            }
        }
        val tc = state.selectedTextClip
        if (tc != null) {
            item {
                OutlinedTextField(
                    value = tc.text,
                    onValueChange = { txt -> viewModel.updateSelectedTextClip { it.copy(text = txt) } },
                    singleLine = true,
                    label = { Text("Caption text (drag text directly on preview)") },
                    modifier = Modifier.fillMaxWidth()
                )
            }
            item {
                val hapticView = LocalView.current
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Motion Preset", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                    FilterChip(
                        selected = false,
                        onClick = {
                            StudioHaptics.tick(hapticView)
                            viewModel.playhead.seekTo(tc.timelineStartMs, maxOf(state.totalDurationMs, 10_000L))
                            viewModel.playhead.setPlaying(true)
                        },
                        leadingIcon = { Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(15.dp), tint = ElectricCyan) },
                        label = { Text("Preview", maxLines = 1, softWrap = false) },
                        modifier = Modifier.testTag("vid_text_preview_anim_chip")
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                    CaptionAnimationPreset.entries.forEach { preset ->
                        FilterChip(
                            selected = tc.animationPreset == preset,
                            onClick = {
                                StudioHaptics.tick(hapticView)
                                viewModel.updateSelectedTextClip { it.copy(animationPreset = preset) }
                            },
                            label = { Text(preset.label, maxLines = 1, softWrap = false) }
                        )
                    }
                }
            }
            item {
                val maxTimeline = maxOf(state.totalDurationMs, 10_000L).toFloat()
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState())
                ) {
                    FilterChip(
                        selected = false,
                        onClick = { viewModel.snapSelectedTextStartToPlayhead() },
                        label = { Text("Start Here", maxLines = 1, softWrap = false) },
                        modifier = Modifier.testTag("vid_text_start_here")
                    )
                    FilterChip(
                        selected = false,
                        onClick = { viewModel.snapSelectedTextEndToPlayhead() },
                        label = { Text("End Here", maxLines = 1, softWrap = false) },
                        modifier = Modifier.testTag("vid_text_end_here")
                    )
                    FilterChip(
                        selected = false,
                        onClick = { viewModel.spanSelectedTextFullTimeline() },
                        label = { Text("Full Video", maxLines = 1, softWrap = false) },
                        modifier = Modifier.testTag("vid_text_full_timeline")
                    )
                }
                ResettableSliderRow(
                    label = "Start Time",
                    valueText = formatTimeMs(tc.timelineStartMs),
                    value = tc.timelineStartMs.toFloat().coerceIn(0f, maxTimeline),
                    defaultValue = 0f,
                    onValueChange = { v -> viewModel.updateSelectedTextClip { it.copy(timelineStartMs = v.toLong()) } },
                    valueRange = 0f..maxTimeline,
                    resetEpsilon = 10f,
                    sliderTestTag = "vid_text_start_slider",
                    resetTestTag = "vid_text_start_reset"
                )
                ResettableSliderRow(
                    label = "Duration",
                    valueText = formatTimeMs(tc.durationMs),
                    value = tc.durationMs.toFloat().coerceIn(400f, 15_000f),
                    defaultValue = 3000f,
                    onValueChange = { v -> viewModel.updateSelectedTextClip { it.copy(durationMs = v.toLong()) } },
                    valueRange = 400f..15_000f,
                    resetEpsilon = 20f,
                    sliderTestTag = "vid_text_duration_slider",
                    resetTestTag = "vid_text_duration_reset"
                )
            }
            item {
                ResettableSliderRow(
                    label = "Scale",
                    valueText = "${(tc.scale * 100).toInt()}%",
                    value = tc.scale,
                    defaultValue = 1f,
                    onValueChange = { s -> viewModel.updateSelectedTextClip { it.copy(scale = s) } },
                    valueRange = 0.5f..2.5f,
                    sliderTestTag = "vid_text_scale_slider",
                    resetTestTag = "vid_text_scale_reset"
                )
                ResettableSliderRow(
                    label = "Rotate",
                    valueText = "${tc.rotationDeg.toInt()}°",
                    value = tc.rotationDeg,
                    defaultValue = 0f,
                    onValueChange = { r -> viewModel.updateSelectedTextClip { it.copy(rotationDeg = r) } },
                    valueRange = -180f..180f,
                    resetEpsilon = 0.5f,
                    sliderTestTag = "vid_text_rotate_slider",
                    resetTestTag = "vid_text_rotate_reset"
                )
                ResettableSliderRow(
                    label = "Opacity",
                    valueText = "${(tc.opacity * 100).toInt()}%",
                    value = tc.opacity,
                    defaultValue = 1f,
                    onValueChange = { o -> viewModel.updateSelectedTextClip { it.copy(opacity = o) } },
                    valueRange = 0.1f..1f,
                    sliderTestTag = "vid_text_opacity_slider",
                    resetTestTag = "vid_text_opacity_reset"
                )
            }
            item {
                Text("Font", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                    fonts.forEach { f ->
                        FilterChip(
                            selected = tc.fontId == f.id,
                            onClick = { viewModel.updateSelectedTextClip { it.copy(fontId = f.id) } },
                            label = { Text(f.displayName) }
                        )
                    }
                }
            }
            item {
                Text("Quick Caption Styles", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                    FilterChip(
                        selected = false,
                        onClick = { viewModel.updateSelectedTextClip { it.copy(textColorHex = 0xFFFFFFFFL, strokeColorHex = 0xFF000000L, strokeWidthPx = 6f, backgroundColorHex = 0x00000000L) } },
                        label = { Text("Classic", maxLines = 1, softWrap = false) },
                        modifier = Modifier.testTag("vid_text_style_classic")
                    )
                    FilterChip(
                        selected = false,
                        onClick = { viewModel.updateSelectedTextClip { it.copy(textColorHex = 0xFFFFE02AL, strokeColorHex = 0xFF000000L, strokeWidthPx = 8f, backgroundColorHex = 0x00000000L) } },
                        label = { Text("Gold Pop", maxLines = 1, softWrap = false) },
                        modifier = Modifier.testTag("vid_text_style_gold")
                    )
                    FilterChip(
                        selected = false,
                        onClick = { viewModel.updateSelectedTextClip { it.copy(textColorHex = 0xFFFFFFFFL, strokeColorHex = 0xFF000000L, strokeWidthPx = 0f, backgroundColorHex = 0xE6D91E2AL) } },
                        label = { Text("Breaking", maxLines = 1, softWrap = false) },
                        modifier = Modifier.testTag("vid_text_style_breaking")
                    )
                    FilterChip(
                        selected = false,
                        onClick = { viewModel.updateSelectedTextClip { it.copy(textColorHex = 0xFF00E5FFL, strokeColorHex = 0xFF0B0E18L, strokeWidthPx = 7f, backgroundColorHex = 0x990A0D16L) } },
                        label = { Text("Neon", maxLines = 1, softWrap = false) },
                        modifier = Modifier.testTag("vid_text_style_neon")
                    )
                    FilterChip(
                        selected = false,
                        onClick = { viewModel.updateSelectedTextClip { it.copy(textColorHex = 0xFFFFFFFFL, strokeColorHex = 0xFF000000L, strokeWidthPx = 0f, backgroundColorHex = 0xCC0A0D16L, isSubtitle = true) } },
                        label = { Text("Sub Bar", maxLines = 1, softWrap = false) },
                        modifier = Modifier.testTag("vid_text_style_subbar")
                    )
                }
                val textHaptic = LocalView.current
                var showCaptionHexDialog by remember { mutableStateOf(false) }
                val textSwatches = remember(state.recentColors) {
                    val baseRgbs = captionColorPalette.map { it and 0x00FFFFFFL }.toSet()
                    state.recentColors.filter { (it and 0x00FFFFFFL) !in baseRgbs } + captionColorPalette
                }
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically, modifier = Modifier.horizontalScroll(rememberScrollState())) {
                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clickable {
                                StudioHaptics.tick(textHaptic)
                                showCaptionHexDialog = true
                            }
                            .testTag("vid_text_hex_picker"),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(26.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                                .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = "Custom caption color", modifier = Modifier.size(16.dp))
                        }
                    }
                    if (state.recentColors.isNotEmpty()) {
                        FilterChip(
                            selected = false,
                            onClick = { StudioHaptics.tick(textHaptic); viewModel.clearRecentColors() },
                            leadingIcon = { Icon(Icons.Rounded.Close, contentDescription = null, modifier = Modifier.size(14.dp)) },
                            label = { Text("Clear", maxLines = 1, softWrap = false) }
                        )
                    }
                    textSwatches.forEach { hex ->
                        val isSelected = (tc.textColorHex and 0x00FFFFFFL) == (hex and 0x00FFFFFFL)
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clickable {
                                    StudioHaptics.tick(textHaptic)
                                    viewModel.updateSelectedTextClip { it.copy(textColorHex = hex) }
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(26.dp)
                                    .clip(CircleShape)
                                    .background(Color(hex))
                                    .then(
                                        if (isSelected) Modifier.border(2.dp, ElectricCyan, CircleShape)
                                        else Modifier.border(1.dp, Color.White.copy(alpha = 0.35f), CircleShape)
                                    )
                            )
                        }
                    }
                    FilterChip(
                        selected = android.graphics.Color.alpha(tc.backgroundColorHex.toInt()) > 0,
                        onClick = {
                            StudioHaptics.tick(textHaptic)
                            viewModel.updateSelectedTextClip {
                                val hasBg = android.graphics.Color.alpha(it.backgroundColorHex.toInt()) > 0
                                it.copy(backgroundColorHex = if (hasBg) 0x00000000L else 0xCC0A0D16L)
                            }
                        },
                        label = { Text("BG Box") }
                    )
                }
                if (showCaptionHexDialog) {
                    HexColorPickerDialog(
                        initialHex = tc.textColorHex,
                        title = "Caption Color",
                        onDismiss = { showCaptionHexDialog = false },
                        onApply = { argb ->
                            viewModel.recordRecentColor(argb)
                            viewModel.updateSelectedTextClip { it.copy(textColorHex = argb) }
                            showCaptionHexDialog = false
                        }
                    )
                }
            }
        }
    }
}

@Composable
internal fun VideoAudioPanel(
    state: VideoEditorUiState,
    viewModel: VideoEditorViewModel,
    onAddMusic: () -> Unit,
    onAddSfx: () -> Unit,
    isRecordingVoiceOver: Boolean = false,
    recordingElapsedMs: Long = 0L,
    onToggleRecordVoiceOver: () -> Unit = {}
) {
    val context = LocalContext.current
    val hapticView = LocalView.current
    val ac = state.selectedAudioClip
    LazyColumn(contentPadding = PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                FilterChip(
                    selected = isRecordingVoiceOver,
                    onClick = onToggleRecordVoiceOver,
                    leadingIcon = {
                        Icon(
                            imageVector = if (isRecordingVoiceOver) Icons.Rounded.Stop else Icons.Rounded.Mic,
                            contentDescription = if (isRecordingVoiceOver) "Stop recording" else "Record voice-over",
                            tint = if (isRecordingVoiceOver) StudioCoral else ElectricCyan,
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    label = {
                        Text(if (isRecordingVoiceOver) "Stop VO ${formatTimeMs(recordingElapsedMs)}" else "Record VO")
                    }
                )
                FilterChip(selected = false, onClick = onAddMusic, label = { Text("+ Import Music") })
                FilterChip(selected = false, onClick = onAddSfx, label = { Text("+ Import SFX") })
                FilterChip(
                    selected = state.project.autoDuckMusic,
                    onClick = {
                        StudioHaptics.tick(hapticView)
                        viewModel.toggleAutoDuckMusic()
                    },
                    label = { Text(if (state.project.autoDuckMusic) "Auto-Duck ON" else "Auto-Duck") }
                )
                FilterChip(
                    selected = false,
                    onClick = {
                        StudioHaptics.tick(hapticView)
                        viewModel.addBeatMarkerAtPlayhead()
                    },
                    label = { Text("+ Beat") }
                )
                if (state.project.beatMarkersMs.isNotEmpty()) {
                    FilterChip(
                        selected = false,
                        onClick = { StudioHaptics.tick(hapticView); viewModel.jumpToPrevBeat() },
                        leadingIcon = { Icon(Icons.Rounded.SkipPrevious, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        label = { Text("Prev Beat", maxLines = 1, softWrap = false) },
                        modifier = Modifier.testTag("vid_prev_beat_chip")
                    )
                    FilterChip(
                        selected = false,
                        onClick = { StudioHaptics.tick(hapticView); viewModel.jumpToNextBeat() },
                        leadingIcon = { Icon(Icons.Rounded.SkipNext, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        label = { Text("Next Beat", maxLines = 1, softWrap = false) },
                        modifier = Modifier.testTag("vid_next_beat_chip")
                    )
                    FilterChip(
                        selected = false,
                        onClick = { StudioHaptics.tick(hapticView); viewModel.clearBeatMarkers() },
                        label = { Text("Clear Beats (${state.project.beatMarkersMs.size})") }
                    )
                }
                FilterChip(
                    selected = false,
                    onClick = {
                        StudioHaptics.tick(hapticView)
                        viewModel.splitSelectedClipAtPlayhead()
                    },
                    label = { Text("Split") }
                )
                if (ac != null) {
                    FilterChip(
                        selected = ac.isMuted,
                        onClick = {
                            StudioHaptics.tick(hapticView)
                            viewModel.toggleSelectedAudioMute()
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = if (ac.isMuted) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
                                contentDescription = null,
                                modifier = Modifier.size(15.dp)
                            )
                        },
                        label = { Text(if (ac.isMuted) "Unmute" else "Mute") },
                        modifier = Modifier.testTag("vid_audio_mute_chip")
                    )
                    FilterChip(
                        selected = ac.isLooping,
                        onClick = {
                            StudioHaptics.tick(hapticView)
                            viewModel.toggleSelectedAudioLoop()
                        },
                        leadingIcon = { Icon(Icons.Rounded.Repeat, contentDescription = null, modifier = Modifier.size(15.dp)) },
                        label = { Text(if (ac.isLooping) "Loop ON" else "Loop") }
                    )
                }
                FilterChip(selected = false, onClick = { viewModel.deleteSelectedItem() }, label = { Text("Delete") })
            }
        }
        item {
            Text("Built-in Offline SFX Pack (tap to drop at playhead)", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                BuiltInSfxCatalog.all.forEach { sfx ->
                    FilterChip(
                        selected = false,
                        onClick = {
                            StudioHaptics.tick(hapticView)
                            viewModel.addBuiltInSfx(context, sfx)
                        },
                        label = { Text(sfx.label) }
                    )
                }
            }
        }
        if (ac != null) {
            item {
                val maxTimeline = maxOf(state.totalDurationMs, 10_000L).toFloat()
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(ac.displayName, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                    FilterChip(
                        selected = ac.isMuted,
                        onClick = {
                            StudioHaptics.tick(hapticView)
                            viewModel.toggleSelectedAudioMute()
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = if (ac.isMuted) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
                                contentDescription = null,
                                tint = if (ac.isMuted) StudioCoral else ElectricCyan,
                                modifier = Modifier.size(15.dp)
                            )
                        },
                        label = { Text(if (ac.isMuted) "Muted" else "Mute", maxLines = 1, softWrap = false) },
                        modifier = Modifier.testTag("vid_audio_quick_mute_chip")
                    )
                }
                ResettableSliderRow(
                    label = "Start Offset",
                    valueText = formatTimeMs(ac.timelineStartMs),
                    value = ac.timelineStartMs.toFloat().coerceIn(0f, maxTimeline),
                    defaultValue = 0f,
                    onValueChange = { v -> viewModel.updateSelectedAudioClip { it.copy(timelineStartMs = v.toLong()) } },
                    valueRange = 0f..maxTimeline,
                    resetEpsilon = 10f,
                    sliderTestTag = "vid_audio_offset_slider",
                    resetTestTag = "vid_audio_offset_reset"
                )
                ResettableSliderRow(
                    label = "Volume",
                    valueText = "${(ac.volume * 100).toInt()}%",
                    value = ac.volume,
                    defaultValue = 1f,
                    onValueChange = { v -> viewModel.updateSelectedAudioClip { it.copy(volume = v) } },
                    valueRange = 0f..2f,
                    sliderTestTag = "vid_audio_volume_slider",
                    resetTestTag = "vid_audio_volume_reset"
                )
            }
            item {
                val maxSrc = ac.sourceDurationMs.coerceAtLeast(500L).toFloat()
                ResettableSliderRow(
                    label = "Trim Start",
                    valueText = formatTimeMs(ac.trimStartMs),
                    value = ac.trimStartMs.toFloat().coerceIn(0f, (maxSrc - 200f).coerceAtLeast(0f)),
                    defaultValue = 0f,
                    onValueChange = { s -> viewModel.updateSelectedAudioClip { it.copy(trimStartMs = s.toLong()) } },
                    valueRange = 0f..(maxSrc - 200f).coerceAtLeast(100f),
                    resetEpsilon = 10f,
                    sliderTestTag = "vid_audio_trim_start_slider",
                    resetTestTag = "vid_audio_trim_start_reset"
                )
                ResettableSliderRow(
                    label = "Trim End",
                    valueText = formatTimeMs(ac.trimEndMs),
                    value = ac.trimEndMs.toFloat().coerceIn((ac.trimStartMs + 200f).coerceAtMost(maxSrc), maxSrc),
                    defaultValue = maxSrc,
                    onValueChange = { e -> viewModel.updateSelectedAudioClip { it.copy(trimEndMs = e.toLong()) } },
                    valueRange = (ac.trimStartMs + 200f).coerceAtMost(maxSrc - 1f)..maxSrc,
                    resetEpsilon = 10f,
                    sliderTestTag = "vid_audio_trim_end_slider",
                    resetTestTag = "vid_audio_trim_end_reset"
                )
            }
            item {
                Text("Voice Changer / DSP FX", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState())
                ) {
                    VoiceEffectPreset.entries.forEach { preset ->
                        FilterChip(
                            selected = ac.voiceEffect == preset,
                            onClick = {
                                StudioHaptics.tick(hapticView)
                                viewModel.setSelectedAudioVoiceEffect(preset)
                            },
                            label = { Text(preset.label) }
                        )
                    }
                }
            }
            item {
                ResettableSliderRow(
                    label = "Fade In",
                    valueText = "${ac.fadeInMs}ms",
                    value = ac.fadeInMs.toFloat().coerceIn(0f, 3000f),
                    defaultValue = 0f,
                    onValueChange = { v -> viewModel.updateSelectedAudioClip { it.copy(fadeInMs = v.toLong()) } },
                    valueRange = 0f..3000f,
                    resetEpsilon = 1f,
                    sliderTestTag = "vid_audio_fade_in_slider",
                    resetTestTag = "vid_audio_fade_in_reset"
                )
                ResettableSliderRow(
                    label = "Fade Out",
                    valueText = "${ac.fadeOutMs}ms",
                    value = ac.fadeOutMs.toFloat().coerceIn(0f, 3000f),
                    defaultValue = 0f,
                    onValueChange = { v -> viewModel.updateSelectedAudioClip { it.copy(fadeOutMs = v.toLong()) } },
                    valueRange = 0f..3000f,
                    resetEpsilon = 1f,
                    sliderTestTag = "vid_audio_fade_out_slider",
                    resetTestTag = "vid_audio_fade_out_reset"
                )
            }
        }
    }
}

@Composable
internal fun VideoEffectsPanel(state: VideoEditorUiState, viewModel: VideoEditorViewModel) {
    val clip = state.selectedVideoClip
    LazyColumn(contentPadding = PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        item {
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.horizontalScroll(rememberScrollState())
            ) {
                Text("Quick Looks:", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                FilterChip(
                    selected = false,
                    enabled = clip != null,
                    onClick = {
                        viewModel.setSelectedFilter(ImageFilterPreset.VIVID)
                        viewModel.setSelectedAdjustments(brightness = 0.05f, contrast = 1.15f, saturation = 1.25f)
                    },
                    label = { Text("Auto Pop", maxLines = 1, softWrap = false) },
                    modifier = Modifier.testTag("vid_look_autopop")
                )
                FilterChip(
                    selected = false,
                    enabled = clip != null,
                    onClick = {
                        viewModel.setSelectedFilter(ImageFilterPreset.TEAL_ORANGE)
                        viewModel.setSelectedAdjustments(brightness = -0.02f, contrast = 1.18f, saturation = 1.12f)
                    },
                    label = { Text("Cinema", maxLines = 1, softWrap = false) },
                    modifier = Modifier.testTag("vid_look_cinema")
                )
                FilterChip(
                    selected = false,
                    enabled = clip != null,
                    onClick = {
                        viewModel.setSelectedFilter(ImageFilterPreset.RED_RAGE)
                        viewModel.setSelectedAdjustments(brightness = 0.04f, contrast = 1.35f, saturation = 1.45f)
                    },
                    label = { Text("Triggered", maxLines = 1, softWrap = false) },
                    modifier = Modifier.testTag("vid_look_triggered")
                )
                FilterChip(
                    selected = false,
                    enabled = clip != null,
                    onClick = {
                        viewModel.setSelectedFilter(ImageFilterPreset.DEEP_FRIED)
                        viewModel.setSelectedAdjustments(brightness = 0.06f, contrast = 1.45f, saturation = 1.65f)
                    },
                    label = { Text("Deep Fried", maxLines = 1, softWrap = false) },
                    modifier = Modifier.testTag("vid_look_deepfried")
                )
            }
        }
        item {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.horizontalScroll(rememberScrollState())
            ) {
                val filterHaptic = LocalView.current
                if (clip != null) {
                    FilterChip(
                        selected = false,
                        onClick = { StudioHaptics.tick(filterHaptic); viewModel.applyFilterToAllMainClips(clip.filterPreset) },
                        label = { Text("Apply to All", maxLines = 1, softWrap = false) },
                        modifier = Modifier.testTag("vid_filter_apply_all_chip")
                    )
                }
                if (clip != null && (clip.filterPreset != ImageFilterPreset.NONE || clip.brightness != 0f || clip.contrast != 1f || clip.saturation != 1f)) {
                    FilterChip(
                        selected = false,
                        onClick = {
                            StudioHaptics.tick(filterHaptic)
                            viewModel.setSelectedFilter(ImageFilterPreset.NONE)
                            viewModel.setSelectedAdjustments(brightness = 0f, contrast = 1f, saturation = 1f)
                        },
                        label = { Text("Reset Filter", maxLines = 1, softWrap = false) },
                        modifier = Modifier.testTag("vid_reset_filter_chip")
                    )
                }
                ImageFilterPreset.entries.forEach { preset ->
                    FilterChip(selected = clip?.filterPreset == preset, onClick = { StudioHaptics.tick(filterHaptic); viewModel.setSelectedFilter(preset) }, label = { Text(preset.label, maxLines = 1, softWrap = false) })
                }
            }
        }
        if (clip != null) {
            item {
                val colorModified = clip.brightness != 0f || clip.contrast != 1f || clip.saturation != 1f
                if (colorModified) {
                    val cHaptic = LocalView.current
                    FilterChip(
                        selected = false,
                        onClick = {
                            StudioHaptics.tick(cHaptic)
                            viewModel.setSelectedAdjustments(brightness = 0f, contrast = 1f, saturation = 1f)
                        },
                        label = { Text("Reset Color", maxLines = 1, softWrap = false) },
                        modifier = Modifier.testTag("vid_reset_color_chip")
                    )
                }
                val bPct = (clip.brightness * 100).toInt()
                ResettableSliderRow(
                    label = "Brightness",
                    valueText = "${if (bPct > 0) "+$bPct" else "$bPct"}%",
                    value = clip.brightness,
                    defaultValue = 0f,
                    onValueChange = { v -> viewModel.setSelectedAdjustments(brightness = v) },
                    valueRange = -0.6f..0.6f,
                    resetTestTag = "vid_reset_brightness"
                )
                ResettableSliderRow(
                    label = "Contrast",
                    valueText = "${"%.2f".format(clip.contrast)}×",
                    value = clip.contrast,
                    defaultValue = 1f,
                    onValueChange = { v -> viewModel.setSelectedAdjustments(contrast = v) },
                    valueRange = 0.4f..2.0f,
                    resetTestTag = "vid_reset_contrast"
                )
                ResettableSliderRow(
                    label = "Saturation",
                    valueText = "${(clip.saturation * 100).toInt()}%",
                    value = clip.saturation,
                    defaultValue = 1f,
                    onValueChange = { v -> viewModel.setSelectedAdjustments(saturation = v) },
                    valueRange = 0f..2.0f,
                    resetTestTag = "vid_reset_saturation"
                )
            }
        }
    }
}

@Composable
internal fun VideoTransitionPanel(state: VideoEditorUiState, viewModel: VideoEditorViewModel) {
    val clip = state.selectedVideoClip
    val hapticView = LocalView.current
    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                "Clip Transition In (${clip?.transitionDurationMs ?: 500L}ms)",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.secondary
            )
            if (clip != null) {
                FilterChip(
                    selected = false,
                    onClick = {
                        StudioHaptics.tick(hapticView)
                        viewModel.applyTransitionToAllMainClips(clip.transitionIn, clip.transitionDurationMs)
                    },
                    label = { Text("Apply to All", maxLines = 1, softWrap = false) },
                    modifier = Modifier.testTag("vid_transition_apply_all_chip")
                )
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
            TransitionType.entries.forEach { t ->
                FilterChip(selected = clip?.transitionIn == t, onClick = { StudioHaptics.tick(hapticView); viewModel.setSelectedTransition(t) }, label = { Text(t.label, maxLines = 1, softWrap = false) })
            }
        }
        if (clip != null && clip.transitionIn != TransitionType.NONE) {
            ResettableSliderRow(
                label = "Duration",
                valueText = "${clip.transitionDurationMs}ms",
                value = clip.transitionDurationMs.toFloat().coerceIn(200f, 2000f),
                defaultValue = 500f,
                onValueChange = { ms -> viewModel.updateSelectedVideoClip { it.copy(transitionDurationMs = ms.toLong()) } },
                valueRange = 200f..2000f,
                resetEpsilon = 10f,
                resetTestTag = "vid_reset_transition_duration"
            )
        }
    }
}

@Composable
internal fun VideoKeyframePanel(state: VideoEditorUiState, viewModel: VideoEditorViewModel) {
    val selText = state.selectedTextClip
    val selClip = state.selectedVideoClip
    val targetLabel = when {
        selText != null -> "Text (${selText.keyframes.size} keyframes)"
        selClip != null -> "Clip (${selClip.keyframes.size} keyframes)"
        else -> "Select a video or text clip"
    }
    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Motion Keyframes — $targetLabel", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
            FilterChip(selected = false, onClick = { viewModel.addKeyframeAtPlayhead(1.0f) }, label = { Text("+ Normal (1.0x)") })
            FilterChip(selected = false, onClick = { viewModel.addKeyframeAtPlayhead(1.25f) }, label = { Text("+ Zoom In (1.25x)") })
            FilterChip(selected = false, onClick = { viewModel.addKeyframeAtPlayhead(1.5f) }, label = { Text("+ Punch Zoom (1.5x)") })
            if ((selText?.keyframes?.isNotEmpty() == true) || (selClip?.keyframes?.isNotEmpty() == true)) {
                FilterChip(selected = false, onClick = { viewModel.clearKeyframesOnSelected() }, label = { Text("Clear") })
            }
        }
    }
}

@Composable
internal fun VideoCanvasPanel(state: VideoEditorUiState, viewModel: VideoEditorViewModel) {
    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            "Canvas Aspect Ratio (InShot-style framing)",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.secondary
        )
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.horizontalScroll(rememberScrollState())
        ) {
            com.example.core.common.CanvasPresets.all.forEach { preset ->
                FilterChip(
                    selected = state.project.canvasPresetId == preset.id,
                    onClick = { viewModel.setCanvasPreset(preset) },
                    label = { Text("${preset.shortLabel} ${preset.platform}") }
                )
            }
        }
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.horizontalScroll(rememberScrollState())
        ) {
            val canvasHaptic = LocalView.current
            FilterChip(
                selected = state.project.blurredBgEnabled,
                onClick = { StudioHaptics.tick(canvasHaptic); viewModel.toggleBlurredBg() },
                label = { Text(if (state.project.blurredBgEnabled) "Blurred BG: ON" else "Blurred BG: OFF") }
            )
            FilterChip(
                selected = state.project.showSafeArea,
                onClick = { StudioHaptics.tick(canvasHaptic); viewModel.toggleSafeArea() },
                label = { Text("Safe Zone: ${state.project.safeAreaPreset.label}") }
            )
        }
        Text(
            "Current output: ${state.project.canvasWidthPx}×${state.project.canvasHeightPx} • Multi-track MP4",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

