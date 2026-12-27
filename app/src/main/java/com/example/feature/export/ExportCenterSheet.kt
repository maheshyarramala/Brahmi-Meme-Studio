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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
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
    var format by remember { mutableStateOf(initialFormat) }
    var quality by remember { mutableStateOf(initialQuality) }
    var saveToGallery by remember { mutableStateOf(initialSaveToGallery) }
    var animatedFormat by remember { mutableStateOf<AnimatedExportFormat?>(null) }
    var motionPreset by remember { mutableStateOf(MemeMotionPreset.BOUNCE) }
    var animDurationMs by remember { mutableStateOf(2000L) }
    val config = ImageExportConfig(format, quality, saveToGallery)
    val estBytes = config.estimateSizeBytes(canvasWidthPx, canvasHeightPx)

    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = MaterialTheme.colorScheme.surface) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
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
                color = ElectricCyan
            )

            if (onExportAnimated != null) {
                Text("Mode", style = MaterialTheme.typography.labelLarge)
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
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
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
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
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = format == ImageExportFormat.JPG && quality == 75,
                        onClick = { format = ImageExportFormat.JPG; quality = 75 },
                        label = { Text("WhatsApp Status") },
                        modifier = Modifier.testTag("export_img_preset_whatsapp")
                    )
                    FilterChip(
                        selected = format == ImageExportFormat.WEBP && quality == 88,
                        onClick = { format = ImageExportFormat.WEBP; quality = 88 },
                        label = { Text("Instagram Reel Cover") },
                        modifier = Modifier.testTag("export_img_preset_ig_reel")
                    )
                    FilterChip(
                        selected = format == ImageExportFormat.PNG,
                        onClick = { format = ImageExportFormat.PNG; quality = 100 },
                        label = { Text("Square HD (PNG)") },
                        modifier = Modifier.testTag("export_img_preset_square_hd")
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ImageExportFormat.entries.forEach { f ->
                        FilterChip(
                            selected = format == f,
                            onClick = { format = f },
                            label = { Text(f.label) }
                        )
                    }
                }

                if (format != ImageExportFormat.PNG) {
                    Text("Compression Quality: $quality%", style = MaterialTheme.typography.labelLarge)
                    Slider(value = quality.toFloat(), onValueChange = { quality = it.toInt() }, valueRange = 40f..100f)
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
                        if (activeAnim != null && onExportAnimated != null) {
                            onExportAnimated(activeAnim, motionPreset, animDurationMs, saveToGallery)
                        } else {
                            onExport(config)
                        }
                    },
                    modifier = Modifier.fillMaxWidth().height(50.dp).testTag("export_image_confirm_btn"),
                    colors = ButtonDefaults.buttonColors(containerColor = if (activeAnim != null) ElectricCyan else ElectricViolet, contentColor = if (activeAnim != null) Color(0xFF06161F) else Color.White),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(Icons.Rounded.Download, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(if (activeAnim != null) "Export ${activeAnim.label}" else "Export ${format.label}")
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
    var resolution by remember { mutableStateOf(initialResolution) }
    var fps by remember { mutableStateOf(initialFps) }
    var quality by remember { mutableStateOf(VideoQualityPreset.BALANCED) }
    var saveToGallery by remember { mutableStateOf(initialSaveToGallery) }
    var animatedFormat by remember { mutableStateOf<AnimatedExportFormat?>(null) }
    var clipStartMs by remember { mutableStateOf(0L) }
    var clipDurationMs by remember { mutableStateOf(3000L.coerceAtMost(durationMs.coerceAtLeast(2000L))) }
    var animFps by remember { mutableStateOf(10) }

    val config = VideoExportConfig(resolution, fps, quality, saveToGallery = saveToGallery)
    val estBytes = config.estimateSizeBytes(durationMs)
    val maxStartMs = (durationMs - clipDurationMs).coerceAtLeast(0L)

    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = MaterialTheme.colorScheme.surface) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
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
                color = ElectricCyan
            )

            if (onExportAnimated != null) {
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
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
                            Text("Loop Preview Frame", style = MaterialTheme.typography.titleSmall, color = ElectricCyan)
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
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = resolution == VideoResolutionPreset.HD_720P && fps == 30 && quality == VideoQualityPreset.SMALL,
                        onClick = {
                            resolution = VideoResolutionPreset.HD_720P
                            fps = 30
                            quality = VideoQualityPreset.SMALL
                        },
                        label = { Text("WhatsApp Status") },
                        modifier = Modifier.testTag("export_vid_preset_whatsapp")
                    )
                    FilterChip(
                        selected = resolution == VideoResolutionPreset.FHD_1080P && fps == 30 && quality == VideoQualityPreset.HIGH,
                        onClick = {
                            resolution = VideoResolutionPreset.FHD_1080P
                            fps = 30
                            quality = VideoQualityPreset.HIGH
                        },
                        label = { Text("Instagram Reel") },
                        modifier = Modifier.testTag("export_vid_preset_ig_reel")
                    )
                    FilterChip(
                        selected = resolution == VideoResolutionPreset.FHD_1080P && fps == 60 && quality == VideoQualityPreset.HIGH,
                        onClick = {
                            resolution = VideoResolutionPreset.FHD_1080P
                            fps = 60
                            quality = VideoQualityPreset.HIGH
                        },
                        label = { Text("Square HD 60") },
                        modifier = Modifier.testTag("export_vid_preset_square_hd")
                    )
                }

                Text("Resolution", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    VideoResolutionPreset.entries.forEach { res ->
                        FilterChip(
                            selected = resolution == res,
                            onClick = { resolution = res },
                            label = { Text(res.label.substringBefore(" ")) }
                        )
                    }
                }

                Text("Frame Rate", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(24, 30, 60).forEach { f ->
                        FilterChip(selected = fps == f, onClick = { fps = f }, label = { Text("$f FPS") })
                    }
                }

                Text("Quality & Bitrate", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    VideoQualityPreset.entries.forEach { q ->
                        FilterChip(selected = quality == q, onClick = { quality = q }, label = { Text(q.label) })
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
                        if (activeAnim != null && onExportAnimated != null) {
                            onExportAnimated(activeAnim, clipStartMs.coerceAtMost(maxStartMs), clipDurationMs, animFps, saveToGallery)
                        } else {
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
                    Text(state.stageLabel, style = MaterialTheme.typography.titleSmall, color = ElectricCyan)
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
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = StudioEmerald)
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text("Export Complete!", style = MaterialTheme.typography.titleSmall, color = StudioEmerald)
                            Text(
                                "${state.formatLabel} • ${formatFileSize(state.fileSizeBytes)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                    Button(
                        onClick = { onShare(state.outputPath, state.mimeType) },
                        colors = ButtonDefaults.buttonColors(containerColor = StudioEmerald, contentColor = Color(0xFF041C14))
                    ) {
                        Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Share")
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
