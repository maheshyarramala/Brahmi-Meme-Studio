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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Audiotrack
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Flip
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RotateRight
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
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
import com.example.domain.model.TransitionType
import com.example.domain.model.VoiceEffectPreset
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
    onOpenCutoutStudio: () -> Unit = {}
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
                    leadingIcon = { Icon(Icons.Rounded.RotateRight, contentDescription = null, modifier = Modifier.size(15.dp)) },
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
                FilterChip(
                    selected = false,
                    onClick = { viewModel.deleteSelectedItem() },
                    leadingIcon = { Icon(Icons.Rounded.Delete, contentDescription = null, tint = StudioCoral, modifier = Modifier.size(15.dp)) },
                    label = { Text("Delete") }
                )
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
                    FilterChip(selected = false, onClick = { viewModel.moveSelectedClip(-1) }, label = { Text("Move ←") })
                    FilterChip(selected = false, onClick = { viewModel.moveSelectedClip(+1) }, label = { Text("Move →") })
                }
            }
            item {
                val maxSrc = clip.sourceDurationMs.coerceAtLeast(500L).toFloat()
                val trimDurSec = ((clip.trimEndMs - clip.trimStartMs).coerceAtLeast(0L)) / 1000f
                Text(
                    "Trim: ${"%.2f".format(clip.trimStartMs / 1000f)}s – ${"%.2f".format(clip.trimEndMs / 1000f)}s (${"%.1f".format(trimDurSec)}s) • Vol ${(clip.volume * 100).toInt()}%",
                    style = MaterialTheme.typography.labelSmall,
                    color = ElectricCyan
                )
                Slider(
                    value = clip.trimStartMs.toFloat().coerceIn(0f, maxSrc - 200f),
                    onValueChange = { s -> viewModel.trimSelectedClip(s.toLong(), clip.trimEndMs) },
                    valueRange = 0f..(maxSrc - 200f).coerceAtLeast(100f)
                )
                Slider(
                    value = clip.trimEndMs.toFloat().coerceIn(clip.trimStartMs + 200f, maxSrc),
                    onValueChange = { e -> viewModel.trimSelectedClip(clip.trimStartMs, e.toLong()) },
                    valueRange = (clip.trimStartMs + 200f).coerceAtMost(maxSrc - 1f)..maxSrc
                )
            }
            item {
                Text("Crop Preset", style = MaterialTheme.typography.labelSmall)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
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
                Text("Volume ${(clip.volume * 100).toInt()}% • Fade In ${clip.fadeInMs}ms • Fade Out ${clip.fadeOutMs}ms", style = MaterialTheme.typography.labelSmall)
                Slider(value = clip.volume, onValueChange = { v -> viewModel.updateSelectedVideoClip { it.copy(volume = v) } }, valueRange = 0f..2f)
                Slider(value = clip.fadeInMs.toFloat().coerceIn(0f, 3000f), onValueChange = { v -> viewModel.updateSelectedVideoClip { it.copy(fadeInMs = v.toLong()) } }, valueRange = 0f..3000f)
                Slider(value = clip.fadeOutMs.toFloat().coerceIn(0f, 3000f), onValueChange = { v -> viewModel.updateSelectedVideoClip { it.copy(fadeOutMs = v.toLong()) } }, valueRange = 0f..3000f)
                Text("PiP Scale ${(clip.pipScale * 100).toInt()}% • Opacity ${(clip.opacity * 100).toInt()}%", style = MaterialTheme.typography.labelSmall)
                Slider(value = clip.pipScale, onValueChange = { s -> viewModel.updateSelectedVideoClip { it.copy(pipScale = s) } }, valueRange = 0.15f..1.5f)
                Slider(value = clip.opacity, onValueChange = { o -> viewModel.updateSelectedVideoClip { it.copy(opacity = o) } }, valueRange = 0.1f..1f)
            }
            item {
                Text("Chroma Key (Green Screen)", style = MaterialTheme.typography.labelSmall, color = ElectricCyan)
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
                    Text(
                        "Key Similarity ${(clip.chromaKeySimilarity * 100).toInt()}%",
                        style = MaterialTheme.typography.labelSmall
                    )
                    Slider(
                        value = clip.chromaKeySimilarity,
                        onValueChange = { v -> viewModel.setSelectedChromaKey(similarity = v) },
                        valueRange = 0.08f..0.65f
                    )
                }
            }
        }
    }
}

@Composable
internal fun VideoTextPanel(state: VideoEditorUiState, viewModel: VideoEditorViewModel, fonts: List<AppFont>) {
    var dialogueLang by remember { mutableStateOf("TE") }
    LazyColumn(contentPadding = PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                FilterChip(selected = false, onClick = { viewModel.addTextOverlay("MEME TEXT", false) }, label = { Text("+ Caption") })
                FilterChip(selected = false, onClick = { viewModel.addTextOverlay("Subtitle line", true) }, label = { Text("+ Subtitle") })
                FilterChip(selected = false, onClick = { viewModel.addTextOverlay("ఇది మామూలు కాదు!", false, "noto_sans_telugu") }, label = { Text("+ Telugu") })
                FilterChip(selected = false, onClick = { viewModel.addTextOverlay("क्या बात है भाई!", false, "noto_sans_devanagari") }, label = { Text("+ Hindi") })
                if (state.selectedTextClip != null) {
                    FilterChip(
                        selected = false,
                        onClick = { viewModel.deleteSelectedItem() },
                        leadingIcon = { Icon(Icons.Rounded.Delete, contentDescription = null, tint = StudioCoral, modifier = Modifier.size(15.dp)) },
                        label = { Text("Delete") }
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
                Text("Dialogues:", style = MaterialTheme.typography.labelSmall, color = ElectricCyan)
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
                Text("Motion Preset", style = MaterialTheme.typography.labelSmall, color = ElectricCyan)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                    CaptionAnimationPreset.entries.forEach { preset ->
                        FilterChip(
                            selected = tc.animationPreset == preset,
                            onClick = { viewModel.updateSelectedTextClip { it.copy(animationPreset = preset) } },
                            label = { Text(preset.label) }
                        )
                    }
                }
            }
            item {
                val maxTimeline = maxOf(state.totalDurationMs, 10_000L).toFloat()
                Text(
                    "Start ${formatTimeMs(tc.timelineStartMs)} • Duration ${formatTimeMs(tc.durationMs)}",
                    style = MaterialTheme.typography.labelSmall
                )
                Slider(
                    value = tc.timelineStartMs.toFloat().coerceIn(0f, maxTimeline),
                    onValueChange = { v -> viewModel.updateSelectedTextClip { it.copy(timelineStartMs = v.toLong()) } },
                    valueRange = 0f..maxTimeline
                )
                Slider(
                    value = tc.durationMs.toFloat().coerceIn(400f, 15_000f),
                    onValueChange = { v -> viewModel.updateSelectedTextClip { it.copy(durationMs = v.toLong()) } },
                    valueRange = 400f..15_000f
                )
            }
            item {
                Text("Scale ${(tc.scale * 100).toInt()}% • Rotate ${tc.rotationDeg.toInt()}° • Opacity ${(tc.opacity * 100).toInt()}%", style = MaterialTheme.typography.labelSmall)
                Slider(value = tc.scale, onValueChange = { s -> viewModel.updateSelectedTextClip { it.copy(scale = s) } }, valueRange = 0.5f..2.5f)
                Slider(value = tc.rotationDeg, onValueChange = { r -> viewModel.updateSelectedTextClip { it.copy(rotationDeg = r) } }, valueRange = -180f..180f)
                Slider(value = tc.opacity, onValueChange = { o -> viewModel.updateSelectedTextClip { it.copy(opacity = o) } }, valueRange = 0.1f..1f)
            }
            item {
                Text("Font", style = MaterialTheme.typography.labelSmall, color = ElectricCyan)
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
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically, modifier = Modifier.horizontalScroll(rememberScrollState())) {
                    captionColorPalette.forEach { hex ->
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clickable { viewModel.updateSelectedTextClip { it.copy(textColorHex = hex) } },
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(26.dp)
                                    .clip(CircleShape)
                                    .background(Color(hex))
                            )
                        }
                    }
                    FilterChip(
                        selected = android.graphics.Color.alpha(tc.backgroundColorHex.toInt()) > 0,
                        onClick = {
                            viewModel.updateSelectedTextClip {
                                val hasBg = android.graphics.Color.alpha(it.backgroundColorHex.toInt()) > 0
                                it.copy(backgroundColorHex = if (hasBg) 0x00000000L else 0xCC0A0D16L)
                            }
                        },
                        label = { Text("BG Box") }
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
                    onClick = { viewModel.toggleAutoDuckMusic() },
                    label = { Text(if (state.project.autoDuckMusic) "Auto-Duck ON" else "Auto-Duck") }
                )
                FilterChip(
                    selected = false,
                    onClick = { viewModel.addBeatMarkerAtPlayhead() },
                    label = { Text("+ Beat") }
                )
                if (state.project.beatMarkersMs.isNotEmpty()) {
                    FilterChip(
                        selected = false,
                        onClick = { viewModel.clearBeatMarkers() },
                        label = { Text("Clear Beats (${state.project.beatMarkersMs.size})") }
                    )
                }
                FilterChip(selected = false, onClick = { viewModel.splitSelectedClipAtPlayhead() }, label = { Text("Split") })
                if (ac != null) {
                    FilterChip(
                        selected = ac.isMuted,
                        onClick = { viewModel.toggleSelectedAudioMute() },
                        label = { Text(if (ac.isMuted) "Unmute" else "Mute") }
                    )
                    FilterChip(
                        selected = ac.isLooping,
                        onClick = { viewModel.toggleSelectedAudioLoop() },
                        leadingIcon = { Icon(Icons.Rounded.Repeat, contentDescription = null, modifier = Modifier.size(15.dp)) },
                        label = { Text(if (ac.isLooping) "Loop ON" else "Loop") }
                    )
                }
                FilterChip(selected = false, onClick = { viewModel.deleteSelectedItem() }, label = { Text("Delete") })
            }
        }
        item {
            Text("Built-in Offline SFX Pack (tap to drop at playhead)", style = MaterialTheme.typography.labelSmall, color = ElectricCyan)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                BuiltInSfxCatalog.all.forEach { sfx ->
                    FilterChip(
                        selected = false,
                        onClick = { viewModel.addBuiltInSfx(context, sfx) },
                        label = { Text(sfx.label) }
                    )
                }
            }
        }
        if (ac != null) {
            item {
                val maxTimeline = maxOf(state.totalDurationMs, 10_000L).toFloat()
                Text(
                    "Start Offset: ${formatTimeMs(ac.timelineStartMs)} • Vol ${(ac.volume * 100).toInt()}%",
                    style = MaterialTheme.typography.labelSmall,
                    color = ElectricCyan
                )
                Slider(
                    value = ac.timelineStartMs.toFloat().coerceIn(0f, maxTimeline),
                    onValueChange = { v -> viewModel.updateSelectedAudioClip { it.copy(timelineStartMs = v.toLong()) } },
                    valueRange = 0f..maxTimeline
                )
                Slider(
                    value = ac.volume,
                    onValueChange = { v -> viewModel.updateSelectedAudioClip { it.copy(volume = v) } },
                    valueRange = 0f..2f
                )
            }
            item {
                val maxSrc = ac.sourceDurationMs.coerceAtLeast(500L).toFloat()
                Text(
                    "Trim: ${formatTimeMs(ac.trimStartMs)} – ${formatTimeMs(ac.trimEndMs)}",
                    style = MaterialTheme.typography.labelSmall
                )
                Slider(
                    value = ac.trimStartMs.toFloat().coerceIn(0f, maxSrc - 200f),
                    onValueChange = { s -> viewModel.updateSelectedAudioClip { it.copy(trimStartMs = s.toLong()) } },
                    valueRange = 0f..(maxSrc - 200f).coerceAtLeast(100f)
                )
                Slider(
                    value = ac.trimEndMs.toFloat().coerceIn(ac.trimStartMs + 200f, maxSrc),
                    onValueChange = { e -> viewModel.updateSelectedAudioClip { it.copy(trimEndMs = e.toLong()) } },
                    valueRange = (ac.trimStartMs + 200f).coerceAtMost(maxSrc - 1f)..maxSrc
                )
            }
            item {
                Text("Voice Changer / DSP FX", style = MaterialTheme.typography.labelSmall, color = ElectricCyan)
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState())
                ) {
                    VoiceEffectPreset.entries.forEach { preset ->
                        FilterChip(
                            selected = ac.voiceEffect == preset,
                            onClick = { viewModel.setSelectedAudioVoiceEffect(preset) },
                            label = { Text(preset.label) }
                        )
                    }
                }
            }
            item {
                Text("Fade In ${ac.fadeInMs}ms • Fade Out ${ac.fadeOutMs}ms", style = MaterialTheme.typography.labelSmall)
                Slider(
                    value = ac.fadeInMs.toFloat().coerceIn(0f, 3000f),
                    onValueChange = { v -> viewModel.updateSelectedAudioClip { it.copy(fadeInMs = v.toLong()) } },
                    valueRange = 0f..3000f
                )
                Slider(
                    value = ac.fadeOutMs.toFloat().coerceIn(0f, 3000f),
                    onValueChange = { v -> viewModel.updateSelectedAudioClip { it.copy(fadeOutMs = v.toLong()) } },
                    valueRange = 0f..3000f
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
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.horizontalScroll(rememberScrollState())
            ) {
                if (clip != null && (clip.filterPreset != ImageFilterPreset.NONE || clip.brightness != 0f || clip.contrast != 1f || clip.saturation != 1f)) {
                    FilterChip(
                        selected = false,
                        onClick = {
                            viewModel.setSelectedFilter(ImageFilterPreset.NONE)
                            viewModel.setSelectedAdjustments(brightness = 0f, contrast = 1f, saturation = 1f)
                        },
                        label = { Text("Reset Filter") },
                        modifier = Modifier.testTag("vid_reset_filter_chip")
                    )
                }
                ImageFilterPreset.entries.forEach { preset ->
                    FilterChip(selected = clip?.filterPreset == preset, onClick = { viewModel.setSelectedFilter(preset) }, label = { Text(preset.label) })
                }
            }
        }
        if (clip != null) {
            item {
                Text("Brightness • Contrast • Saturation", style = MaterialTheme.typography.labelSmall)
                Slider(value = clip.brightness, onValueChange = { v -> viewModel.setSelectedAdjustments(brightness = v) }, valueRange = -0.6f..0.6f)
                Slider(value = clip.contrast, onValueChange = { v -> viewModel.setSelectedAdjustments(contrast = v) }, valueRange = 0.4f..2.0f)
                Slider(value = clip.saturation, onValueChange = { v -> viewModel.setSelectedAdjustments(saturation = v) }, valueRange = 0f..2.0f)
            }
        }
    }
}

@Composable
internal fun VideoTransitionPanel(state: VideoEditorUiState, viewModel: VideoEditorViewModel) {
    val clip = state.selectedVideoClip
    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            "Clip Transition In (${clip?.transitionDurationMs ?: 500L}ms)",
            style = MaterialTheme.typography.labelMedium,
            color = ElectricCyan
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
            TransitionType.entries.forEach { t ->
                FilterChip(selected = clip?.transitionIn == t, onClick = { viewModel.setSelectedTransition(t) }, label = { Text(t.label) })
            }
        }
        if (clip != null && clip.transitionIn != TransitionType.NONE) {
            Slider(
                value = clip.transitionDurationMs.toFloat().coerceIn(200f, 2000f),
                onValueChange = { ms -> viewModel.updateSelectedVideoClip { it.copy(transitionDurationMs = ms.toLong()) } },
                valueRange = 200f..2000f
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
        Text("Motion Keyframes — $targetLabel", style = MaterialTheme.typography.labelMedium, color = ElectricCyan)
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
            color = ElectricCyan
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
            FilterChip(
                selected = state.project.blurredBgEnabled,
                onClick = { viewModel.toggleBlurredBg() },
                label = { Text(if (state.project.blurredBgEnabled) "Blurred BG: ON" else "Blurred BG: OFF") }
            )
            FilterChip(
                selected = state.project.showSafeArea,
                onClick = { viewModel.toggleSafeArea() },
                label = { Text(if (state.project.showSafeArea) "Safe Zone: ON" else "Safe Zone: OFF") }
            )
        }
        Text(
            "Current output: ${state.project.canvasWidthPx}×${state.project.canvasHeightPx} • Multi-track MP4",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

