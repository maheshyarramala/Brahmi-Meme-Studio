package com.example.feature.videoeditor

import android.Manifest
import android.content.pm.PackageManager
import android.media.MediaRecorder
import android.net.Uri
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.OptIn
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.core.content.ContextCompat
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Redo
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.Animation
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.Audiotrack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.GridOn
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import com.example.core.video.AudioMixer
import com.example.core.video.AudioMixingMath
import com.example.core.video.ThumbnailGenerator
import com.example.core.video.TimelineEngine
import com.example.domain.model.AppFont
import com.example.domain.model.TrackType
import com.example.domain.model.VideoResolutionPreset
import com.example.feature.export.VideoExportSheet
import com.example.ui.components.EditorPanelResizeHandle
import com.example.ui.components.StudioHaptics
import com.example.ui.components.VerticalBottomScrollFade
import com.example.ui.components.horizontalScrollFade
import com.example.ui.components.rememberPersistedPanelState
import com.example.ui.theme.ElectricCyan
import kotlinx.coroutines.delay
import java.io.File
import kotlin.math.abs

/**
 * InShot-style multi-track video editor.
 * Playhead ticks are NOT collected here — only inside isolated leaf composables
 * (VideoPreviewStage, VideoTransportBar, TimelinePlayheadLine) — eliminating 30fps lag.
 */
@OptIn(UnstableApi::class)
@Composable
fun VideoEditorScreen(
    state: VideoEditorUiState,
    viewModel: VideoEditorViewModel,
    fonts: List<AppFont>,
    defaultResolution: VideoResolutionPreset,
    defaultFps: Int,
    defaultSaveToGallery: Boolean,
    onOpenCutoutStudio: () -> Unit = {},
    onBack: () -> Unit,
    onShareFile: (String, String) -> Unit,
    thumbnailGenerator: ThumbnailGenerator? = null,
    modifier: Modifier = Modifier
) {
    BackHandler {
        if (state.isCropModeActive) viewModel.setCropModeActive(false) else onBack()
    }

    val context = LocalContext.current
    val isPlaying by viewModel.playhead.isPlaying.collectAsStateWithLifecycle()
    val exportState by viewModel.exportState.collectAsStateWithLifecycle()
    val animatedExportState by viewModel.animatedExportState.collectAsStateWithLifecycle()
    var showExportSheet by remember { mutableStateOf(false) }
    var showStickerLibrary by remember { mutableStateOf(false) }

    val exoPlayer = remember {
        ExoPlayer.Builder(context).build().apply {
            repeatMode = ExoPlayer.REPEAT_MODE_OFF
        }
    }
    val audioPlayers = remember { mutableStateMapOf<String, ExoPlayer>() }
    val overlayPlayers = remember { mutableStateMapOf<String, ExoPlayer>() }

    // Live voice-over recording state (guarded by RECORD_AUDIO runtime permission)
    var mediaRecorder by remember { mutableStateOf<MediaRecorder?>(null) }
    var voiceOverFile by remember { mutableStateOf<File?>(null) }
    var isRecordingVoiceOver by remember { mutableStateOf(false) }
    var recordingStartWallMs by remember { mutableStateOf(0L) }
    var recordingElapsedMs by remember { mutableStateOf(0L) }

    LaunchedEffect(isRecordingVoiceOver) {
        if (!isRecordingVoiceOver) {
            recordingElapsedMs = 0L
            return@LaunchedEffect
        }
        while (isRecordingVoiceOver) {
            recordingElapsedMs = (System.currentTimeMillis() - recordingStartWallMs).coerceAtLeast(0L)
            delay(150L)
        }
    }

    val stopVoiceOverRecording: () -> Unit = {
        val recorder = mediaRecorder
        val file = voiceOverFile
        val elapsed = (System.currentTimeMillis() - recordingStartWallMs).coerceAtLeast(300L)
        mediaRecorder = null
        voiceOverFile = null
        isRecordingVoiceOver = false
        if (recorder != null) {
            val stoppedOk = runCatching { recorder.stop() }.isSuccess
            runCatching { recorder.release() }
            if (stoppedOk && file != null && file.exists() && file.length() > 128L) {
                viewModel.importVoiceOverFile(file, elapsed)
            } else {
                runCatching { file?.delete() }
                viewModel.setStatusMessage("Voice-over recording too short")
            }
        }
    }

    val startVoiceOverRecording: () -> Unit = {
        val outFile = File(context.filesDir, "vo_${System.currentTimeMillis()}.m4a")
        runCatching {
            val recorder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                MediaRecorder(context)
            } else {
                @Suppress("DEPRECATION")
                MediaRecorder()
            }
            recorder.apply {
                setAudioSource(MediaRecorder.AudioSource.MIC)
                setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                setAudioEncodingBitRate(128_000)
                setAudioSamplingRate(44_100)
                setOutputFile(outFile.absolutePath)
                prepare()
                start()
            }
            mediaRecorder = recorder
            voiceOverFile = outFile
            recordingStartWallMs = System.currentTimeMillis()
            isRecordingVoiceOver = true
        }.onFailure {
            runCatching { outFile.delete() }
            viewModel.setStatusMessage("Microphone unavailable on this device")
        }
    }

    val recordAudioPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            startVoiceOverRecording()
        } else {
            viewModel.setStatusMessage("Microphone permission required to record voice-overs")
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            runCatching { mediaRecorder?.stop() }
            runCatching { mediaRecorder?.release() }
            mediaRecorder = null
            exoPlayer.release()
            audioPlayers.values.forEach { runCatching { it.release() } }
            audioPlayers.clear()
            overlayPlayers.values.forEach { runCatching { it.release() } }
            overlayPlayers.clear()
        }
    }

    val mainTrackMuted = remember(state.project) {
        state.project.tracks.firstOrNull { it.type == TrackType.MAIN_VIDEO }?.isMuted == true
    }
    val pipTrackMuted = remember(state.project) {
        state.project.tracks.firstOrNull { it.type == TrackType.OVERLAY_VIDEO }?.isMuted == true
    }
    val allOverlayVideoClips = remember(state.project) {
        state.project.tracks
            .filter { it.type == TrackType.OVERLAY_VIDEO }
            .flatMap { it.videoClips }
            .filter { !it.isImageClip }
    }
    val allProjectAudioClips = remember(state.project) {
        state.project.tracks
            .filter { it.type == TrackType.AUDIO || it.type == TrackType.SFX }
            .flatMap { it.audioClips }
    }

    // Keep audio player pool aligned with project audio clips
    LaunchedEffect(allProjectAudioClips.map { it.id to it.mediaPath }) {
        val validIds = allProjectAudioClips.map { it.id }.toSet()
        audioPlayers.keys.filter { it !in validIds }.forEach { id ->
            runCatching { audioPlayers.remove(id)?.release() }
        }
        allProjectAudioClips.forEach { ac ->
            if (!audioPlayers.containsKey(ac.id) && File(ac.mediaPath).exists()) {
                val player = ExoPlayer.Builder(context).build().apply {
                    setMediaItem(MediaItem.fromUri(Uri.fromFile(File(ac.mediaPath))))
                    prepare()
                }
                audioPlayers[ac.id] = player
            }
        }
    }

    // Keep live Video PiP ExoPlayer pool aligned with OVERLAY_VIDEO clips
    LaunchedEffect(allOverlayVideoClips.map { it.id to it.mediaPath }) {
        val validIds = allOverlayVideoClips.map { it.id }.toSet()
        overlayPlayers.keys.filter { it !in validIds }.forEach { id ->
            runCatching { overlayPlayers.remove(id)?.release() }
        }
        allOverlayVideoClips.forEach { oc ->
            if (!overlayPlayers.containsKey(oc.id) && File(oc.mediaPath).exists()) {
                val player = ExoPlayer.Builder(context).build().apply {
                    setMediaItem(MediaItem.fromUri(Uri.fromFile(File(oc.mediaPath))))
                    repeatMode = ExoPlayer.REPEAT_MODE_OFF
                    prepare()
                }
                overlayPlayers[oc.id] = player
            }
        }
    }

    // Sync Video PiP ExoPlayer volume/speed only when clip properties change
    LaunchedEffect(allOverlayVideoClips, pipTrackMuted) {
        allOverlayVideoClips.forEach { oc ->
            val player = overlayPlayers[oc.id] ?: return@forEach
            player.volume = if (pipTrackMuted || oc.isMuted) 0f else oc.volume.coerceIn(0f, 1f)
            player.setPlaybackSpeed(oc.speed.coerceIn(0.25f, 4f))
        }
    }

    // Track loaded main clip id so we don't call setMediaItem / prepare redundantly
    var loadedMainClipKey by remember { mutableStateOf<String?>(null) }

    // Reactive player synchronization collecting playheadMs WITHOUT recomposing the UI tree!
    LaunchedEffect(state.project, mainTrackMuted, isPlaying) {
        viewModel.playhead.positionMs.collect { posMs ->
            val activePair = TimelineEngine.findActiveMainClipAt(state.project, posMs)
            val mainClip = activePair?.first
            val clipKey = mainClip?.let { "${it.id}|${it.mediaPath}|${it.isImageClip}" }

            if (clipKey != loadedMainClipKey) {
                loadedMainClipKey = clipKey
                if (mainClip != null && !mainClip.isImageClip && File(mainClip.mediaPath).exists()) {
                    exoPlayer.setMediaItem(MediaItem.fromUri(Uri.fromFile(File(mainClip.mediaPath))))
                    exoPlayer.prepare()
                    exoPlayer.seekTo(activePair.second)
                } else {
                    exoPlayer.playWhenReady = false
                }
            }

            if (mainClip != null && !mainClip.isImageClip && File(mainClip.mediaPath).exists()) {
                val mainOffsetMs = (posMs - mainClip.timelineStartMs).coerceAtLeast(0L)
                val mainGain = com.example.core.video.AudioMixingMath.computeGainAtOffset(
                    clipVolume = mainClip.volume,
                    isMuted = mainTrackMuted || mainClip.isMuted,
                    offsetMs = mainOffsetMs,
                    durationMs = mainClip.effectiveDurationMs,
                    fadeInMs = mainClip.fadeInMs,
                    fadeOutMs = mainClip.fadeOutMs
                )
                exoPlayer.volume = mainGain.coerceIn(0f, 1f)
                exoPlayer.setPlaybackSpeed(mainClip.speed.coerceIn(0.25f, 4f))
                val targetSrc = activePair.second
                val drift = abs(exoPlayer.currentPosition - targetSrc)
                // Only force-seek while playing on major drift to avoid ExoPlayer stutter/rubber-banding
                if (!isPlaying && drift > 60L) {
                    exoPlayer.seekTo(targetSrc)
                } else if (isPlaying && drift > 520L && exoPlayer.playbackState == Player.STATE_READY) {
                    exoPlayer.seekTo(targetSrc)
                }
                exoPlayer.playWhenReady = isPlaying
            } else {
                exoPlayer.playWhenReady = false
            }

            // Sync Video PiP overlays
            val activeOverlayMap = TimelineEngine.findActiveOverlaysAt(state.project, posMs)
                .filter { !it.isImageClip }
                .associateBy { it.id }
            overlayPlayers.forEach { (id, player) ->
                val oc = activeOverlayMap[id]
                if (oc != null) {
                    val offsetTimeline = (posMs - oc.timelineStartMs).coerceIn(0L, oc.effectiveDurationMs)
                    val targetSrcMs = (oc.trimStartMs + (offsetTimeline * oc.speed).toLong())
                        .coerceIn(oc.trimStartMs, oc.trimEndMs)
                    val drift = abs(player.currentPosition - targetSrcMs)
                    if ((!isPlaying && drift > 80L) || (isPlaying && drift > 500L)) {
                        player.seekTo(targetSrcMs)
                    }
                    player.playWhenReady = isPlaying
                } else {
                    player.playWhenReady = false
                }
            }

            // Sync Audio & SFX players (supports looping, auto-ducking & voice FX pitch preview)
            val duckWindows = AudioMixingMath.collectDuckWindows(state.project)
            val activeAudioMap = TimelineEngine.findActiveAudioClipsAt(state.project, posMs)
                .associateBy { it.id }
            audioPlayers.forEach { (id, player) ->
                val ac = activeAudioMap[id]
                if (ac != null) {
                    val baseVol = AudioMixer.effectiveVolumeAt(ac, posMs)
                    val duckMult = AudioMixingMath.duckFactorAtTimelineMs(
                        timelineMs = posMs,
                        duckWindows = duckWindows,
                        enabled = state.project.autoDuckMusic && !ac.isVoiceOver && !ac.isSfx
                    )
                    val vol = (baseVol * duckMult).coerceIn(0f, 1f)
                    val spanMs = (ac.trimEndMs - ac.trimStartMs).coerceAtLeast(100L)
                    val rawOffsetMs = (posMs - ac.timelineStartMs).coerceAtLeast(0L)
                    val loopOffset = if (ac.isLooping) rawOffsetMs % spanMs else rawOffsetMs
                    val targetSrcMs = (ac.trimStartMs + loopOffset).coerceIn(ac.trimStartMs, ac.trimEndMs)
                    player.repeatMode = if (ac.isLooping) ExoPlayer.REPEAT_MODE_ONE else ExoPlayer.REPEAT_MODE_OFF
                    player.volume = vol
                    val targetPitch = ac.voiceEffect.pitchFactor
                    if (abs(player.playbackParameters.pitch - targetPitch) > 0.01f) {
                        player.playbackParameters = PlaybackParameters(1f, targetPitch)
                    }
                    val drift = abs(player.currentPosition - targetSrcMs)
                    if ((!isPlaying && drift > 80L) || (isPlaying && drift > 500L)) {
                        player.seekTo(targetSrcMs)
                    }
                    player.playWhenReady = isPlaying && vol > 0.001f
                } else {
                    // Check if any looping clip starts before posMs and should continue playing
                    val loopCandidate = state.project.tracks
                        .filter { (it.type == TrackType.AUDIO || it.type == TrackType.SFX) && !it.isMuted }
                        .flatMap { it.audioClips }
                        .firstOrNull { it.id == id && it.isLooping && !it.isMuted && posMs >= it.timelineStartMs }
                    if (loopCandidate != null) {
                        val spanMs = (loopCandidate.trimEndMs - loopCandidate.trimStartMs).coerceAtLeast(100L)
                        val loopOffset = (posMs - loopCandidate.timelineStartMs).coerceAtLeast(0L) % spanMs
                        val targetSrcMs = (loopCandidate.trimStartMs + loopOffset).coerceIn(loopCandidate.trimStartMs, loopCandidate.trimEndMs)
                        val duckMult = AudioMixingMath.duckFactorAtTimelineMs(
                            timelineMs = posMs,
                            duckWindows = duckWindows,
                            enabled = state.project.autoDuckMusic && !loopCandidate.isVoiceOver && !loopCandidate.isSfx
                        )
                        val vol = (loopCandidate.volume * duckMult).coerceIn(0f, 1f)
                        player.repeatMode = ExoPlayer.REPEAT_MODE_ONE
                        player.volume = vol
                        val targetPitch = loopCandidate.voiceEffect.pitchFactor
                        if (abs(player.playbackParameters.pitch - targetPitch) > 0.01f) {
                            player.playbackParameters = PlaybackParameters(1f, targetPitch)
                        }
                        val drift = abs(player.currentPosition - targetSrcMs)
                        if ((!isPlaying && drift > 80L) || (isPlaying && drift > 500L)) {
                            player.seekTo(targetSrcMs)
                        }
                        player.playWhenReady = isPlaying && vol > 0.001f
                    } else {
                        player.playWhenReady = false
                    }
                }
            }
        }
    }

    // Smooth playback clock: trusts ExoPlayer's hardware clock when playing a ready video clip
    LaunchedEffect(isPlaying, state.totalDurationMs, state.project, state.isLoopPlayback) {
        if (!isPlaying) return@LaunchedEffect
        var lastWallMs = System.currentTimeMillis()
        while (isPlaying) {
            delay(33L)
            val now = System.currentTimeMillis()
            val delta = (now - lastWallMs).coerceIn(0L, 120L)
            lastWallMs = now
            val total = state.totalDurationMs
            val current = viewModel.playhead.positionMs.value
            val activePair = TimelineEngine.findActiveMainClipAt(state.project, current)
            val mainClip = activePair?.first

            val next = if (
                mainClip != null &&
                !mainClip.isImageClip &&
                exoPlayer.playbackState == Player.STATE_READY &&
                exoPlayer.isPlaying
            ) {
                val srcDelta = (exoPlayer.currentPosition - mainClip.trimStartMs).coerceAtLeast(0L)
                val timelineFromPlayer = mainClip.timelineStartMs + (srcDelta / mainClip.speed.coerceAtLeast(0.25f)).toLong()
                // Guard against backward jitter on loop/clip boundary
                if (timelineFromPlayer >= current - 40L) timelineFromPlayer else current + delta
            } else {
                current + delta
            }

            if (total > 0L && next >= total) {
                if (state.isLoopPlayback) {
                    viewModel.playhead.seekTo(0L, total)
                    exoPlayer.seekTo(0L)
                    lastWallMs = System.currentTimeMillis()
                    continue
                } else {
                    viewModel.playhead.setPlaying(false)
                    viewModel.playhead.seekTo(0L, total)
                    break
                }
            }
            viewModel.playhead.seekTo(next, maxOf(total, 10_000L))
        }
    }

    // Zero-permission system pickers
    val videoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) viewModel.importVideoFromUri(uri, asOverlay = false)
    }
    val videoOverlayPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) viewModel.importVideoFromUri(uri, asOverlay = true)
    }
    val imageOverlayPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) viewModel.importImageClipFromUri(uri, asOverlay = true)
    }
    val audioPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) viewModel.importAudioFromUri(uri, isSfx = false)
    }
    val sfxPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) viewModel.importAudioFromUri(uri, isSfx = true)
    }

    val panelState = rememberPersistedPanelState("vid")

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        val totalEditorHeightDp = maxHeight
        val defaultPanelHeightDp = (totalEditorHeightDp * 0.18f).coerceIn(135.dp, 175.dp)
        val minPanelHeightDp = 100.dp
        // Reserve enough room for top bar, transport bar, timeline, and a clear video preview (~160dp+)
        val maxPanelHeightDp = (totalEditorHeightDp - 470.dp).coerceAtLeast(defaultPanelHeightDp).coerceAtMost(360.dp)
        val expandedPanelHeightDp = maxPanelHeightDp
        val basePanelHeightDp = if (panelState.isExpanded) expandedPanelHeightDp else defaultPanelHeightDp
        val targetPanelHeightDp = (basePanelHeightDp + panelState.heightOffsetDp.dp)
            .coerceIn(minPanelHeightDp, maxPanelHeightDp)
        var isDraggingPanel by remember { mutableStateOf(false) }
        val animatedPanelHeightDp by animateDpAsState(
            targetValue = targetPanelHeightDp,
            animationSpec = tween(durationMillis = if (isDraggingPanel) 0 else 200),
            label = "vid_panel_height"
        )
        val resolvedPanelHeightDp = if (isDraggingPanel) targetPanelHeightDp else animatedPanelHeightDp

        Column(modifier = Modifier.fillMaxSize()) {
        // Sleek single-tier top toolbar (+48dp more video preview space!)
        val hapticView = LocalView.current
        var showTopOverflowMenu by remember { mutableStateOf(false) }
        var showSafeAreaMenu by remember { mutableStateOf(false) }
        Surface(color = MaterialTheme.colorScheme.surface, tonalElevation = 2.dp) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 52.dp)
                    .padding(horizontal = 2.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("vid_editor_back")) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                }
                Column(
                    modifier = Modifier.weight(1f).padding(horizontal = 4.dp)
                ) {
                    Text(
                        state.project.title,
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (state.isSaved) "Saved ✓" else "Saving...",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (state.isSaved) com.example.ui.theme.StudioEmerald else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.testTag("vid_editor_saved_badge")
                    )
                }
                IconButton(onClick = { StudioHaptics.tick(hapticView); viewModel.undo() }, enabled = state.canUndo) {
                    Icon(Icons.AutoMirrored.Rounded.Undo, contentDescription = "Undo")
                }
                IconButton(onClick = { StudioHaptics.tick(hapticView); viewModel.redo() }, enabled = state.canRedo) {
                    Icon(Icons.AutoMirrored.Rounded.Redo, contentDescription = "Redo")
                }
                Box {
                    IconButton(
                        onClick = { StudioHaptics.tick(hapticView); showTopOverflowMenu = true },
                        modifier = Modifier.testTag("vid_editor_more_btn")
                    ) {
                        Icon(
                            Icons.Rounded.MoreVert,
                            contentDescription = "More tools",
                            tint = if (state.project.showSafeArea) ElectricCyan else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    DropdownMenu(
                        expanded = showTopOverflowMenu,
                        onDismissRequest = { showTopOverflowMenu = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text("Save video project") },
                            leadingIcon = { Icon(Icons.Rounded.Save, contentDescription = null, tint = ElectricCyan, modifier = Modifier.size(18.dp)) },
                            onClick = {
                                showTopOverflowMenu = false
                                viewModel.saveProjectNow()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Safe area: ${state.project.safeAreaPreset.label}") },
                            leadingIcon = {
                                Icon(
                                    Icons.Rounded.GridOn,
                                    contentDescription = null,
                                    tint = if (state.project.showSafeArea) ElectricCyan else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                            },
                            onClick = {
                                showTopOverflowMenu = false
                                showSafeAreaMenu = true
                            },
                            modifier = Modifier.testTag("vid_editor_safe_area_btn")
                        )
                    }
                    DropdownMenu(
                        expanded = showSafeAreaMenu,
                        onDismissRequest = { showSafeAreaMenu = false }
                    ) {
                        com.example.domain.model.SafeAreaPreset.entries.forEach { preset ->
                            val isCurrent = state.project.safeAreaPreset == preset
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        preset.label,
                                        color = if (isCurrent) ElectricCyan else MaterialTheme.colorScheme.onSurface
                                    )
                                },
                                trailingIcon = if (isCurrent) {
                                    { Icon(Icons.Rounded.Check, contentDescription = null, tint = ElectricCyan, modifier = Modifier.size(18.dp)) }
                                } else null,
                                onClick = {
                                    StudioHaptics.tick(hapticView)
                                    viewModel.setSafeAreaPreset(preset)
                                    showSafeAreaMenu = false
                                },
                                modifier = Modifier.testTag("vid_safe_area_item_${preset.name.lowercase()}")
                            )
                        }
                    }
                }
                IconButton(
                    onClick = { viewModel.resetExportState(); showExportSheet = true },
                    modifier = Modifier.padding(end = 2.dp).testTag("vid_editor_export_btn")
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(ElectricCyan),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Rounded.Download,
                            contentDescription = "Export video",
                            tint = Color(0xFF06161F),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }

        // Isolated Preview Stage (only this recomposes on playhead ticks!)
        VideoPreviewStage(
            state = state,
            viewModel = viewModel,
            exoPlayer = exoPlayer,
            overlayPlayers = overlayPlayers,
            onImportPrimaryVideo = {
                videoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly))
            },
            thumbnailGenerator = thumbnailGenerator,
            modifier = Modifier.weight(1f)
        )

        // Hide transport bar, timeline, tool panel & tab strip during Crop Mode so the video crop stage fills the screen
        if (!state.isCropModeActive) {
            // Isolated Transport Controls Strip with 1-tap Split, Duplicate & Mute
            val selVideo = state.selectedVideoClip
            val selAudio = state.selectedAudioClip
            val selText = state.selectedTextClip
            VideoTransportBar(
                viewModel = viewModel,
                totalDurationMs = state.totalDurationMs,
                isPlaying = isPlaying,
                isLoopPlayback = state.isLoopPlayback,
                zoomDpPerSecond = state.zoomDpPerSecond,
                canDuplicate = selVideo != null || selText != null,
                canMute = selVideo != null || selAudio != null,
                isMuted = selVideo?.isMuted ?: selAudio?.isMuted ?: false,
                onDuplicate = {
                    when {
                        selVideo != null -> viewModel.duplicateSelectedClip()
                        selText != null -> viewModel.duplicateSelectedTextClip()
                    }
                },
                onToggleMute = {
                    when {
                        selVideo != null -> viewModel.toggleSelectedMute()
                        selAudio != null -> viewModel.toggleSelectedAudioMute()
                    }
                },
                onAddVideo = {
                    videoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly))
                }
            )

            val populatedTrackCount = remember(state.project.tracks) {
                state.project.tracks.count { t ->
                    t.videoClips.isNotEmpty() || t.textClips.isNotEmpty() || t.audioClips.isNotEmpty()
                }.coerceAtLeast(1)
            }
            val adaptiveTimelineHeightDp = when (populatedTrackCount) {
                1 -> 116.dp
                2 -> 138.dp
                else -> 162.dp
            }

            // Multi-Track Interactive Timeline (GPU-translated playhead — ZERO clip/waveform recomposition!)
            VideoTimelineView(
                project = state.project,
                totalDurationMs = state.totalDurationMs,
                playheadMsFlow = viewModel.playhead.positionMs,
                zoomDpPerSecond = state.zoomDpPerSecond,
                isPlaying = isPlaying,
                selectedClipId = state.selectedClipId,
                selectedTextClipId = state.selectedTextClipId,
                selectedAudioClipId = state.selectedAudioClipId,
                onSeek = { viewModel.playhead.seekTo(it, maxOf(state.totalDurationMs, 10_000L)) },
                onZoomChange = { viewModel.setZoom(it) },
                onSelectVideoClip = { viewModel.selectVideoClip(it) },
                onSelectTextClip = { viewModel.selectTextClip(it) },
                onSelectAudioClip = { viewModel.selectAudioClip(it) },
                onTrimVideoClip = { id, s, e -> viewModel.trimVideoClipById(id, s, e) },
                onTrimAudioClip = { id, s, e -> viewModel.trimAudioClip(id, s, e) },
                onReorderVideoClip = { id, delta -> viewModel.moveVideoClipById(id, delta) },
                onToggleTrackMute = { viewModel.toggleTrackMute(it) },
                thumbnailGenerator = thumbnailGenerator,
                modifier = Modifier.height(adaptiveTimelineHeightDp)
            )

            // Resize handle above video tool panel (drag or tap to expand/shrink)
            EditorPanelResizeHandle(
                isExpanded = panelState.isExpanded,
                onToggleExpand = { panelState.toggleExpanded() },
                onDragDeltaDp = { deltaDp ->
                    panelState.updateOffset(
                        (panelState.heightOffsetDp + deltaDp.value)
                            .coerceIn(
                                (minPanelHeightDp - basePanelHeightDp).value,
                                (maxPanelHeightDp - basePanelHeightDp).value
                            )
                    )
                },
                onResetHeight = { panelState.reset() },
                onDragStateChange = { isDraggingPanel = it },
                testTagPrefix = "vid_panel_resize"
            )

            // Contextual Video Editing Tool Panel (responsive & drag-resizable, frozen at 0 recompositions during playback!)
            val panelBgFade = MaterialTheme.colorScheme.surface
            Surface(
                color = panelBgFade,
                modifier = Modifier.fillMaxWidth().height(resolvedPanelHeightDp)
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    Crossfade(
                        targetState = state.activeTool,
                        animationSpec = tween(150),
                        label = "vid_tool_panel_crossfade"
                    ) { tool ->
                    when (tool) {
                        "CANVAS" -> VideoCanvasPanel(state, viewModel)
                        "CLIP", "PIP" -> VideoClipPanel(
                            state = state,
                            viewModel = viewModel,
                            onAddVideo = { videoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)) },
                            onAddOverlayVideo = { videoOverlayPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)) },
                            onAddOverlayImage = { imageOverlayPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                            onOpenCutoutStudio = onOpenCutoutStudio,
                            onOpenStickerLibrary = { showStickerLibrary = true }
                        )
                        "TEXT" -> VideoTextPanel(state, viewModel, fonts)
                        "AUDIO" -> VideoAudioPanel(
                            state = state,
                            viewModel = viewModel,
                            onAddMusic = { audioPicker.launch(arrayOf("audio/*")) },
                            onAddSfx = { sfxPicker.launch(arrayOf("audio/*")) },
                            isRecordingVoiceOver = isRecordingVoiceOver,
                            recordingElapsedMs = recordingElapsedMs,
                            onToggleRecordVoiceOver = {
                                if (isRecordingVoiceOver) {
                                    stopVoiceOverRecording()
                                } else {
                                    val hasPerm = ContextCompat.checkSelfPermission(
                                        context,
                                        Manifest.permission.RECORD_AUDIO
                                    ) == PackageManager.PERMISSION_GRANTED
                                    if (hasPerm) {
                                        startVoiceOverRecording()
                                    } else {
                                        recordAudioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                    }
                                }
                            }
                        )
                        "EFFECT" -> VideoEffectsPanel(state, viewModel)
                        "TRANSITION" -> VideoTransitionPanel(state, viewModel)
                        "KEYFRAME" -> VideoKeyframePanel(state, viewModel)
                    }
                    }
                    VerticalBottomScrollFade(
                        fadeColor = panelBgFade,
                        modifier = Modifier.align(Alignment.BottomCenter)
                    )
                }
            }

            // InShot-style Bottom Tool Strip
            val toolStripColor = MaterialTheme.colorScheme.surfaceContainerLow
            val toolStripScroll = rememberScrollState()
            Surface(color = toolStripColor, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScrollFade(toolStripScroll, toolStripColor)
                        .horizontalScroll(toolStripScroll)
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    VidToolTab("CANVAS", "Canvas", Icons.Rounded.AspectRatio, state.activeTool) { viewModel.selectTool("CANVAS") }
                    VidToolTab("AUDIO", "Music", Icons.Rounded.Audiotrack, state.activeTool) { viewModel.selectTool("AUDIO") }
                    VidToolTab("TEXT", "Text", Icons.Rounded.TextFields, state.activeTool) { viewModel.selectTool("TEXT") }
                    VidToolTab("PIP", "PiP", Icons.Rounded.PictureInPictureAlt, state.activeTool) { viewModel.selectTool("PIP") }
                    VidToolTab("EFFECT", "Filter", Icons.Rounded.Tune, state.activeTool) { viewModel.selectTool("EFFECT") }
                    VidToolTab("CLIP", "Clip", Icons.Rounded.ContentCut, state.activeTool) { viewModel.selectTool("CLIP") }
                    VidToolTab("TRANSITION", "Transition", Icons.Rounded.FastForward, state.activeTool) { viewModel.selectTool("TRANSITION") }
                    VidToolTab("KEYFRAME", "Animate", Icons.Rounded.Animation, state.activeTool) { viewModel.selectTool("KEYFRAME") }
                }
            }
        }
        }
    }

    if (showExportSheet) {
        VideoExportSheet(
            durationMs = state.totalDurationMs,
            initialResolution = defaultResolution,
            initialFps = defaultFps,
            initialSaveToGallery = defaultSaveToGallery,
            exportState = animatedExportState ?: exportState,
            onExport = { cfg ->
                viewModel.resetExportState()
                viewModel.startExport(cfg, fonts)
            },
            onExportAnimated = { fmt, startMs, durMs, fps, save ->
                viewModel.startAnimatedExport(context, fmt, startMs, durMs, fps, save, fonts)
            },
            onLoadPreviewFrame = { offsetMs ->
                val mainClips = state.project.tracks
                    .firstOrNull { it.type == com.example.domain.model.TrackType.MAIN_VIDEO }
                    ?.videoClips
                    .orEmpty()
                val targetClip = mainClips.firstOrNull { offsetMs in it.timelineStartMs..it.timelineEndMs }
                    ?: mainClips.firstOrNull()
                if (targetClip == null) null
                else runCatching {
                    if (targetClip.isImageClip) {
                        android.graphics.BitmapFactory.decodeFile(targetClip.mediaPath)
                    } else {
                        val mmr = android.media.MediaMetadataRetriever()
                        try {
                            mmr.setDataSource(targetClip.mediaPath)
                            val relMs = ((offsetMs - targetClip.timelineStartMs).coerceAtLeast(0L) * targetClip.speed).toLong()
                            val localMs = (relMs + targetClip.trimStartMs)
                                .coerceAtMost(targetClip.sourceDurationMs.coerceAtLeast(100L))
                            mmr.getFrameAtTime(localMs * 1000L, android.media.MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                        } finally {
                            runCatching { mmr.release() }
                        }
                    }
                }.getOrNull()
            },
            onCancelExport = { viewModel.cancelExport() },
            onShare = onShareFile,
            onDismiss = { showExportSheet = false }
        )
    }

    if (showStickerLibrary) {
        com.example.feature.imageeditor.CustomStickerLibraryDialog(
            onDismiss = { showStickerLibrary = false },
            onSelectSticker = { asset ->
                viewModel.addImageClipFromPath(asset.filePath, asset.name, asOverlay = true)
            }
        )
    }
}

@Composable
private fun VidToolTab(id: String, label: String, icon: ImageVector, activeTool: String, onClick: () -> Unit) {
    val active = id == activeTool
    val hapticView = LocalView.current
    val pillColor by animateColorAsState(
        targetValue = if (active) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent,
        animationSpec = tween(160),
        label = "vid_tab_pill"
    )
    val contentColor by animateColorAsState(
        targetValue = if (active) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant,
        animationSpec = tween(160),
        label = "vid_tab_content"
    )
    Surface(
        onClick = {
            if (!active) StudioHaptics.tick(hapticView)
            onClick()
        },
        shape = RoundedCornerShape(10.dp),
        color = pillColor,
        modifier = Modifier.testTag("vid_tool_$id")
    ) {
        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(icon, contentDescription = label, tint = contentColor, modifier = Modifier.size(18.dp))
            Text(label, style = MaterialTheme.typography.labelSmall, color = contentColor)
        }
    }
}
