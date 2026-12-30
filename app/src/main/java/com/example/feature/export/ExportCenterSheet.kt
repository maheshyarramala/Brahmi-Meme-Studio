package com.example.feature.export

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.core.common.formatFileSize
import com.example.core.export.AnimatedExportFormat
import com.example.core.export.MemeMotionPreset
import com.example.domain.model.ExportState
import com.example.domain.model.ImageExportConfig
import com.example.domain.model.ImageExportFormat
import com.example.domain.model.VideoExportConfig
import com.example.domain.model.VideoQualityPreset
import com.example.domain.model.VideoResolutionPreset
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import com.example.ui.components.ResettableSliderRow
import com.example.ui.components.StudioHaptics
import com.example.ui.components.horizontalScrollFade
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.ElectricViolet
import com.example.ui.theme.StudioCoral
import com.example.ui.theme.StudioEmerald

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ImageExportSheet(
    canvasWidthPx: Int,
    canvasHeightPx: Int,
    initialFormat: ImageExportFormat,
    initialQuality: Int,
    initialSaveToGallery: Boolean,
    exportState: ExportState,
    onExport: (ImageExportConfig) -> Unit,
    onExportAnimated: ((AnimatedExportFormat, MemeMotionPreset, Long, Boolean) -> Unit)? = null,
    onShare: (String, String) -> Unit,
    onDismiss: () -> Unit
) {
    val ctx = LocalContext.current
    val hapticView = LocalView.current
    val presetPrefs = remember(ctx) { ctx.getSharedPreferences("export_preset_prefs", Context.MODE_PRIVATE) }
    var format by remember {
        val savedName = presetPrefs.getString("last_img_format", null)
        val restored = savedName?.let { n -> ImageExportFormat.entries.firstOrNull { it.name == n } } ?: initialFormat
        mutableStateOf(restored)
    }
    var quality by remember {
        val restored = presetPrefs.getInt("last_img_quality", initialQuality).coerceIn(40, 100)
        mutableStateOf(restored)
    }
    var saveToGallery by remember { mutableStateOf(initialSaveToGallery) }
    var animatedFormat by remember { mutableStateOf<AnimatedExportFormat?>(null) }
    var motionPreset by remember { mutableStateOf(MemeMotionPreset.BOUNCE) }
    var animDurationMs by remember { mutableStateOf(2000L) }
    val config = ImageExportConfig(format, quality, saveToGallery)
    val estBytes = config.estimateSizeBytes(canvasWidthPx, canvasHeightPx)

    val persistImagePreset: (ImageExportFormat, Int) -> Unit = { fmt, q ->
        presetPrefs.edit()
            .putString("last_img_format", fmt.name)
            .putInt("last_img_quality", q.coerceIn(40, 100))
            .apply()
    }

    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = MaterialTheme.colorScheme.surface) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("Export Image Meme", style = MaterialTheme.typography.titleLarge)
            Text(
                if (animatedFormat == AnimatedExportFormat.ANIMATED_WEBP) {
                    "512×512 Animated WebP • Auto-fitted under 500 KB for WhatsApp"
                } else if (animatedFormat == AnimatedExportFormat.GIF) {
                    "Looping Reaction GIF • ${animDurationMs / 1000}s • Zero watermark"
                } else {
                    "${canvasWidthPx}×${canvasHeightPx} px • Zero watermark • Est. ${formatFileSize(estBytes)}"
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.secondary
            )

            if (onExportAnimated != null) {
                Text("Mode", style = MaterialTheme.typography.labelLarge)
                val imgModeScroll = rememberScrollState()
                val sheetBg = MaterialTheme.colorScheme.surface
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScrollFade(imgModeScroll, sheetBg)
                        .horizontalScroll(imgModeScroll),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = animatedFormat == null,
                        onClick = { animatedFormat = null },
                        label = { Text("Static Image") },
                        modifier = Modifier.testTag("export_img_mode_static")
                    )
                    FilterChip(
                        selected = animatedFormat == AnimatedExportFormat.GIF,
                        onClick = { animatedFormat = AnimatedExportFormat.GIF },
                        label = { Text("Looping GIF") },
                        modifier = Modifier.testTag("export_img_mode_gif")
                    )
                    FilterChip(
                        selected = animatedFormat == AnimatedExportFormat.ANIMATED_WEBP,
                        onClick = { animatedFormat = AnimatedExportFormat.ANIMATED_WEBP },
                        label = { Text("WA Sticker") },
                        modifier = Modifier.testTag("export_img_mode_webp_sticker")
                    )
                }
            }

            if (animatedFormat != null && onExportAnimated != null) {
                Text("Sticker / GIF Motion", style = MaterialTheme.typography.labelLarge)
                val motionScroll = rememberScrollState()
                val sheetBg = MaterialTheme.colorScheme.surface
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScrollFade(motionScroll, sheetBg)
                        .horizontalScroll(motionScroll),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    MemeMotionPreset.entries.forEach { m ->
                        FilterChip(
                            selected = motionPreset == m,
                            onClick = { motionPreset = m },
                            label = { Text(m.label) }
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(1800L to "2s Loop", 3000L to "3s Loop").forEach { (ms, lbl) ->
                        FilterChip(
                            selected = animDurationMs == ms,
                            onClick = { animDurationMs = ms },
                            label = { Text(lbl) }
                        )
                    }
                }
            } else {
                Text("Quick Social Presets", style = MaterialTheme.typography.labelLarge)
                val imgPresetScroll = rememberScrollState()
                val sheetBg = MaterialTheme.colorScheme.surface
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScrollFade(imgPresetScroll, sheetBg)
                        .horizontalScroll(imgPresetScroll),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = format == ImageExportFormat.JPG && quality == 75,
                        onClick = {
                            StudioHaptics.tick(hapticView)
                            format = ImageExportFormat.JPG; quality = 75
                            persistImagePreset(format, quality)
                        },
                        label = { Text("WhatsApp Status") },
                        modifier = Modifier.testTag("export_img_preset_whatsapp")
                    )
                    FilterChip(
                        selected = format == ImageExportFormat.WEBP && quality == 88,
                        onClick = {
                            StudioHaptics.tick(hapticView)
                            format = ImageExportFormat.WEBP; quality = 88
                            persistImagePreset(format, quality)
                        },
                        label = { Text("Instagram Reel Cover") },
                        modifier = Modifier.testTag("export_img_preset_ig_reel")
                    )
                    FilterChip(
                        selected = format == ImageExportFormat.PNG,
                        onClick = {
                            StudioHaptics.tick(hapticView)
                            format = ImageExportFormat.PNG; quality = 100
                            persistImagePreset(format, quality)
                        },
                        label = { Text("Square HD (PNG)") },
                        modifier = Modifier.testTag("export_img_preset_square_hd")
                    )
                    FilterChip(
                        selected = format == ImageExportFormat.JPG && quality == 92,
                        onClick = {
                            StudioHaptics.tick(hapticView)
                            format = ImageExportFormat.JPG; quality = 92
                            persistImagePreset(format, quality)
                        },
                        label = { Text("YouTube Thumb") },
                        modifier = Modifier.testTag("export_img_preset_yt_thumb")
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ImageExportFormat.entries.forEach { f ->
                        FilterChip(
                            selected = format == f,
                            onClick = {
                                StudioHaptics.tick(hapticView)
                                format = f
                                persistImagePreset(format, quality)
                            },
                            label = { Text(f.label) }
                        )
                    }
                }

                if (format != ImageExportFormat.PNG) {
                    ResettableSliderRow(
                        label = "Quality",
                        valueText = "$quality% • Est. ${formatFileSize(estBytes)}",
                        value = quality.toFloat(),
                        defaultValue = 88f,
                        onValueChange = { quality = it.toInt() },
                        onValueChangeFinished = { persistImagePreset(format, quality) },
                        valueRange = 40f..100f,
                        resetEpsilon = 1f,
                        sliderTestTag = "export_img_quality_slider",
                        resetTestTag = "export_img_quality_reset"
                    )
                }
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Save copy to Gallery", style = MaterialTheme.typography.titleSmall)
                Switch(checked = saveToGallery, onCheckedChange = { saveToGallery = it })
            }

            ExportStateBlock(exportState, onCancel = {}, onShare = onShare)

            if (exportState !is ExportState.Running) {
                val activeAnim = animatedFormat
                Button(
                    onClick = {
                        StudioHaptics.confirm(hapticView)
                        if (activeAnim != null && onExportAnimated != null) {
                            onExportAnimated(activeAnim, motionPreset, animDurationMs, saveToGallery)
                        } else {
                            persistImagePreset(format, quality)
                            onExport(config)
                        }
                    },
                    modifier = Modifier.fillMaxWidth().height(50.dp).testTag("export_image_confirm_btn"),
                    colors = ButtonDefaults.buttonColors(containerColor = if (activeAnim != null) ElectricCyan else ElectricViolet, contentColor = if (activeAnim != null) Color(0xFF06161F) else Color.White),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(Icons.Rounded.Download, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(if (activeAnim != null) "Export ${activeAnim.label}" else "Export ${format.label} (${formatFileSize(estBytes)})")
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VideoExportSheet(
    durationMs: Long,
    initialResolution: VideoResolutionPreset,
    initialFps: Int,
    initialSaveToGallery: Boolean,
    exportState: ExportState,
    onExport: (VideoExportConfig) -> Unit,
    onExportAnimated: ((AnimatedExportFormat, Long, Long, Int, Boolean) -> Unit)? = null,
    onLoadPreviewFrame: ((Long) -> android.graphics.Bitmap?)? = null,
    onCancelExport: () -> Unit,
    onShare: (String, String) -> Unit,
    onDismiss: () -> Unit
) {
    val ctx = LocalContext.current
    val hapticView = LocalView.current
    val presetPrefs = remember(ctx) { ctx.getSharedPreferences("export_preset_prefs", Context.MODE_PRIVATE) }
    var resolution by remember {
        val saved = presetPrefs.getString("last_vid_res", null)
        mutableStateOf(saved?.let { n -> VideoResolutionPreset.entries.firstOrNull { it.name == n } } ?: initialResolution)
    }
    var fps by remember { mutableStateOf(presetPrefs.getInt("last_vid_fps", initialFps).takeIf { it in listOf(24, 30, 60) } ?: initialFps) }
    var quality by remember {
        val saved = presetPrefs.getString("last_vid_quality", null)
        mutableStateOf(saved?.let { n -> VideoQualityPreset.entries.firstOrNull { it.name == n } } ?: VideoQualityPreset.BALANCED)
    }
    var saveToGallery by remember { mutableStateOf(initialSaveToGallery) }
    var animatedFormat by remember { mutableStateOf<AnimatedExportFormat?>(null) }
    var clipStartMs by remember { mutableStateOf(0L) }
    var clipDurationMs by remember { mutableStateOf(3000L.coerceAtMost(durationMs.coerceAtLeast(2000L))) }
    var animFps by remember { mutableStateOf(10) }

    val persistVideoPreset: (VideoResolutionPreset, Int, VideoQualityPreset) -> Unit = { r, f, q ->
        presetPrefs.edit()
            .putString("last_vid_res", r.name)
            .putInt("last_vid_fps", f)
            .putString("last_vid_quality", q.name)
            .apply()
    }

    val config = VideoExportConfig(resolution, fps, quality, saveToGallery = saveToGallery)
    val estBytes = config.estimateSizeBytes(durationMs)
    val maxStartMs = (durationMs - clipDurationMs).coerceAtLeast(0L)

    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = MaterialTheme.colorScheme.surface) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                when (animatedFormat) {
                    AnimatedExportFormat.GIF -> "Export Looping GIF"
                    AnimatedExportFormat.ANIMATED_WEBP -> "Export WhatsApp Sticker"
                    null -> "Export Video MP4"
                },
                style = MaterialTheme.typography.titleLarge
            )
            Text(
                when (animatedFormat) {
                    AnimatedExportFormat.GIF -> "360px • ${clipDurationMs / 1000f}s @ ${animFps} FPS • Looping GIF89a"
                    AnimatedExportFormat.ANIMATED_WEBP -> "512×512 • ${clipDurationMs / 1000f}s • Auto-fitted < 500 KB"
                    null -> "H.264 / AAC • ${String.format("%.1f", config.effectiveBitrateMbps)} Mbps • Est. ${formatFileSize(estBytes)}"
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.secondary
            )

            if (onExportAnimated != null) {
                val vidModeScroll = rememberScrollState()
                val sheetBg = MaterialTheme.colorScheme.surface
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScrollFade(vidModeScroll, sheetBg)
                        .horizontalScroll(vidModeScroll),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = animatedFormat == null,
                        onClick = { animatedFormat = null },
                        label = { Text("MP4 Video") },
                        modifier = Modifier.testTag("export_vid_mode_mp4")
                    )
                    FilterChip(
                        selected = animatedFormat == AnimatedExportFormat.GIF,
                        onClick = { animatedFormat = AnimatedExportFormat.GIF },
                        label = { Text("Looping GIF") },
                        modifier = Modifier.testTag("export_vid_mode_gif")
                    )
                    FilterChip(
                        selected = animatedFormat == AnimatedExportFormat.ANIMATED_WEBP,
                        onClick = { animatedFormat = AnimatedExportFormat.ANIMATED_WEBP },
                        label = { Text("WA Sticker (WebP)") },
                        modifier = Modifier.testTag("export_vid_mode_webp")
                    )
                }
            }

            if (animatedFormat != null && onExportAnimated != null) {
                var sampledThumb by remember { mutableStateOf<androidx.compose.ui.graphics.ImageBitmap?>(null) }
                androidx.compose.runtime.LaunchedEffect(animatedFormat, clipStartMs, maxStartMs) {
                    if (onLoadPreviewFrame != null) {
                        kotlinx.coroutines.delay(120L)
                        val bmp = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                            onLoadPreviewFrame(clipStartMs.coerceAtMost(maxStartMs))
                        }
                        sampledThumb = bmp?.asImageBitmap()
                    }
                }
                val thumb = sampledThumb
                if (thumb != null) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        androidx.compose.foundation.Image(
                            bitmap = thumb,
                            contentDescription = "Animated clip start frame preview",
                            contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                            modifier = Modifier
                                .size(86.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .border(1.dp, ElectricCyan.copy(alpha = 0.6f), RoundedCornerShape(12.dp))
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text("Loop Preview Frame", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.secondary)
                            Text(
                                "${"%.1f".format(clipStartMs.coerceAtMost(maxStartMs) / 1000f)}s → ${"%.1f".format((clipStartMs.coerceAtMost(maxStartMs) + clipDurationMs) / 1000f)}s",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                if (animatedFormat == AnimatedExportFormat.ANIMATED_WEBP) "Fits WhatsApp 512×512 limit" else "Loops seamlessly in chats",
                                style = MaterialTheme.typography.labelSmall,
                                color = StudioEmerald
                            )
                        }
                    }
                }
                Text("Duration: ${"%.1f".format(clipDurationMs / 1000f)}s (2s – 6s cap)", style = MaterialTheme.typography.labelLarge)
                Slider(
                    value = clipDurationMs.toFloat().coerceIn(2000f, 6000f),
                    onValueChange = { clipDurationMs = it.toLong() },
                    valueRange = 2000f..6000f
                )
                if (maxStartMs > 0L) {
                    Text("Start Offset: ${"%.1f".format(clipStartMs.coerceAtMost(maxStartMs) / 1000f)}s", style = MaterialTheme.typography.labelLarge)
                    Slider(
                        value = clipStartMs.coerceAtMost(maxStartMs).toFloat(),
                        onValueChange = { clipStartMs = it.toLong() },
                        valueRange = 0f..maxStartMs.toFloat()
                    )
                }
                Text("Animation FPS", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(8, 10, 12).forEach { f ->
                        FilterChip(selected = animFps == f, onClick = { animFps = f }, label = { Text("$f FPS") })
                    }
                }
            } else {
                Text("Quick Social Presets", style = MaterialTheme.typography.labelLarge)
                val vidPresetScroll = rememberScrollState()
                val sheetBg = MaterialTheme.colorScheme.surface
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScrollFade(vidPresetScroll, sheetBg)
                        .horizontalScroll(vidPresetScroll),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = resolution == VideoResolutionPreset.HD_720P && fps == 30 && quality == VideoQualityPreset.SMALL,
                        onClick = {
                            StudioHaptics.tick(hapticView)
                            resolution = VideoResolutionPreset.HD_720P
                            fps = 30
                            quality = VideoQualityPreset.SMALL
                            persistVideoPreset(resolution, fps, quality)
                        },
                        label = { Text("WhatsApp Status") },
                        modifier = Modifier.testTag("export_vid_preset_whatsapp")
                    )
                    FilterChip(
                        selected = resolution == VideoResolutionPreset.FHD_1080P && fps == 30 && quality == VideoQualityPreset.HIGH,
                        onClick = {
                            StudioHaptics.tick(hapticView)
                            resolution = VideoResolutionPreset.FHD_1080P
                            fps = 30
                            quality = VideoQualityPreset.HIGH
                            persistVideoPreset(resolution, fps, quality)
                        },
                        label = { Text("Instagram Reel") },
                        modifier = Modifier.testTag("export_vid_preset_ig_reel")
                    )
                    FilterChip(
                        selected = resolution == VideoResolutionPreset.FHD_1080P && fps == 60 && quality == VideoQualityPreset.HIGH,
                        onClick = {
                            StudioHaptics.tick(hapticView)
                            resolution = VideoResolutionPreset.FHD_1080P
                            fps = 60
                            quality = VideoQualityPreset.HIGH
                            persistVideoPreset(resolution, fps, quality)
                        },
                        label = { Text("YouTube 1080p60") },
                        modifier = Modifier.testTag("export_vid_preset_yt_1080p")
                    )
                }

                Text("Resolution", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    VideoResolutionPreset.entries.forEach { res ->
                        FilterChip(
                            selected = resolution == res,
                            onClick = {
                                StudioHaptics.tick(hapticView)
                                resolution = res
                                persistVideoPreset(resolution, fps, quality)
                            },
                            label = { Text(res.label.substringBefore(" ")) }
                        )
                    }
                }

                Text("Frame Rate", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(24, 30, 60).forEach { f ->
                        FilterChip(
                            selected = fps == f,
                            onClick = {
                                StudioHaptics.tick(hapticView)
                                fps = f
                                persistVideoPreset(resolution, fps, quality)
                            },
                            label = { Text("$f FPS") }
                        )
                    }
                }

                Text("Quality & Bitrate", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    VideoQualityPreset.entries.forEach { q ->
                        FilterChip(
                            selected = quality == q,
                            onClick = {
                                StudioHaptics.tick(hapticView)
                                quality = q
                                persistVideoPreset(resolution, fps, quality)
                            },
                            label = { Text(q.label) }
                        )
                    }
                }
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Save copy to Gallery (BrahmiMemeStudio)", style = MaterialTheme.typography.titleSmall)
                Switch(checked = saveToGallery, onCheckedChange = { saveToGallery = it })
            }

            ExportStateBlock(exportState, onCancel = onCancelExport, onShare = onShare)

            if (exportState is ExportState.Running) {
                OutlinedButton(
                    onClick = onCancelExport,
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                    border = BorderStroke(1.dp, StudioCoral)
                ) {
                    Icon(Icons.Rounded.Close, contentDescription = null, tint = StudioCoral)
                    Spacer(Modifier.width(6.dp))
                    Text("Cancel Export", color = StudioCoral)
                }
            } else {
                val activeAnim = animatedFormat
                Button(
                    onClick = {
                        StudioHaptics.confirm(hapticView)
                        if (activeAnim != null && onExportAnimated != null) {
                            onExportAnimated(activeAnim, clipStartMs.coerceAtMost(maxStartMs), clipDurationMs, animFps, saveToGallery)
                        } else {
                            persistVideoPreset(resolution, fps, quality)
                            onExport(config)
                        }
                    },
                    modifier = Modifier.fillMaxWidth().height(50.dp).testTag("export_video_confirm_btn"),
                    colors = ButtonDefaults.buttonColors(containerColor = ElectricCyan, contentColor = Color(0xFF06161F)),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(Icons.Rounded.Download, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        if (activeAnim != null) "Export ${activeAnim.label}"
                        else "Export MP4 (${resolution.label.substringBefore(" ")})"
                    )
                }
            }
        }
    }
}

@Composable
private fun ExportStateBlock(
    state: ExportState,
    onCancel: () -> Unit,
    onShare: (String, String) -> Unit
) {
    when (state) {
        is ExportState.Idle -> Unit
        is ExportState.Running -> {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(state.stageLabel, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.secondary)
                    LinearProgressIndicator(
                        progress = { (state.progressPercent / 100f).coerceIn(0.02f, 1f) },
                        modifier = Modifier.fillMaxWidth().height(6.dp)
                    )
                }
            }
        }
        is ExportState.Success -> {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = StudioEmerald.copy(alpha = 0.14f),
                border = BorderStroke(1.dp, StudioEmerald.copy(alpha = 0.5f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                val ctx = LocalContext.current
                val hapticView = LocalView.current
                var copiedImage by remember(state.outputPath) { mutableStateOf(false) }
                val isImage = state.mimeType.startsWith("image/")
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = StudioEmerald)
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Export Complete!", style = MaterialTheme.typography.titleSmall, color = StudioEmerald)
                            Text(
                                "${state.formatLabel} • ${formatFileSize(state.fileSizeBytes)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                        if (isImage) {
                            OutlinedButton(
                                onClick = {
                                    val copied = runCatching {
                                        val file = java.io.File(state.outputPath)
                                        val uri = androidx.core.content.FileProvider.getUriForFile(
                                            ctx,
                                            "${ctx.packageName}.fileprovider",
                                            file
                                        )
                                        val cm = ctx.getSystemService(ClipboardManager::class.java)
                                        cm?.setPrimaryClip(ClipData.newUri(ctx.contentResolver, "Meme Image", uri))
                                        true
                                    }.getOrDefault(false)
                                    if (copied) {
                                        StudioHaptics.confirm(hapticView)
                                        copiedImage = true
                                    }
                                },
                                border = BorderStroke(1.dp, ElectricCyan),
                                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                modifier = Modifier.weight(1f).testTag("export_copy_image_btn")
                            ) {
                                Icon(
                                    if (copiedImage) Icons.Rounded.Check else Icons.Rounded.ContentCopy,
                                    contentDescription = "Copy image",
                                    tint = ElectricCyan,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(if (copiedImage) "Copied" else "Copy", color = MaterialTheme.colorScheme.secondary, maxLines = 1, softWrap = false)
                            }
                        }
                        Button(
                            onClick = {
                                val file = java.io.File(state.outputPath)
                                val launched = runCatching {
                                    val uri = androidx.core.content.FileProvider.getUriForFile(
                                        ctx,
                                        "${ctx.packageName}.fileprovider",
                                        file
                                    )
                                    val intent = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                                        type = state.mimeType
                                        putExtra(android.content.Intent.EXTRA_STREAM, uri)
                                        setPackage("com.whatsapp")
                                        addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                    }
                                    ctx.startActivity(intent)
                                    true
                                }.getOrDefault(false)
                                if (!launched) onShare(state.outputPath, state.mimeType)
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF25D366), contentColor = Color(0xFF041C10)),
                            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                            modifier = Modifier.weight(1f).testTag("export_whatsapp_share_btn")
                        ) {
                            Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("WhatsApp", maxLines = 1, softWrap = false)
                        }
                        OutlinedButton(
                            onClick = { onShare(state.outputPath, state.mimeType) },
                            border = BorderStroke(1.dp, StudioEmerald),
                            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                            modifier = Modifier.weight(1f).testTag("export_system_share_btn")
                        ) {
                            Icon(Icons.Rounded.Share, contentDescription = null, tint = StudioEmerald, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Share", color = StudioEmerald, maxLines = 1, softWrap = false)
                        }
                    }
                }
            }
        }
        is ExportState.Cancelled -> {
            Text(state.message, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        is ExportState.Error -> {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = StudioCoral.copy(alpha = 0.15f),
                border = BorderStroke(1.dp, StudioCoral.copy(alpha = 0.5f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.ErrorOutline, contentDescription = null, tint = StudioCoral)
                    Spacer(Modifier.width(8.dp))
                    Text(state.message, style = MaterialTheme.typography.bodyMedium, color = StudioCoral)
                }
            }
        }
    }
}
