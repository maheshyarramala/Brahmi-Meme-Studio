package com.example.domain.model

enum class ImageExportFormat(val label: String, val extension: String, val mimeType: String) {
    PNG("PNG", "png", "image/png"),
    JPG("JPG", "jpg", "image/jpeg"),
    WEBP("WebP", "webp", "image/webp")
}

enum class VideoResolutionPreset(val label: String, val longSidePx: Int, val shortSidePx: Int) {
    HD_720P("720p HD", 1280, 720),
    FHD_1080P("1080p FHD", 1920, 1080),
    UHD_1440P("1440p QHD", 2560, 1440),
    UHD_4K("4K UHD", 3840, 2160)
}

enum class VideoQualityPreset(val label: String, val bitrateMbps720: Float, val bitrateMbps1080: Float) {
    SMALL("Compact", 3.5f, 6.0f),
    BALANCED("Balanced", 6.0f, 10.0f),
    HIGH("High", 9.0f, 16.0f),
    STUDIO("Studio", 14.0f, 24.0f)
}

data class ImageExportConfig(
    val format: ImageExportFormat = ImageExportFormat.PNG,
    val quality: Int = 92, // 10..100 for JPG/WebP
    val saveToGallery: Boolean = true
) {
    fun estimateSizeBytes(widthPx: Int, heightPx: Int): Long {
        val pixels = widthPx.toLong() * heightPx.toLong()
        val factor = when (format) {
            ImageExportFormat.PNG -> 1.15f
            ImageExportFormat.JPG -> 0.14f + (quality / 100f) * 0.35f
            ImageExportFormat.WEBP -> 0.08f + (quality / 100f) * 0.24f
        }
        return (pixels * factor).toLong().coerceAtLeast(32_768L)
    }
}

data class VideoExportConfig(
    val resolution: VideoResolutionPreset = VideoResolutionPreset.FHD_1080P,
    val fps: Int = 30,
    val quality: VideoQualityPreset = VideoQualityPreset.BALANCED,
    val customBitrateMbps: Float? = null,
    val saveToGallery: Boolean = true
) {
    val effectiveBitrateMbps: Float
        get() = customBitrateMbps ?: when (resolution) {
            VideoResolutionPreset.HD_720P -> quality.bitrateMbps720
            VideoResolutionPreset.FHD_1080P -> quality.bitrateMbps1080
            VideoResolutionPreset.UHD_1440P -> quality.bitrateMbps1080 * 1.6f
            VideoResolutionPreset.UHD_4K -> quality.bitrateMbps1080 * 2.5f
        }

    fun estimateSizeBytes(durationMs: Long): Long {
        val seconds = (durationMs.coerceAtLeast(1000L)) / 1000.0
        val bitsPerSec = (effectiveBitrateMbps + 0.192f) * 1_000_000.0 // video + AAC audio
        return ((bitsPerSec * seconds) / 8.0).toLong().coerceAtLeast(64_000L)
    }
}

sealed class ExportState {
    data object Idle : ExportState()
    data class Running(val progressPercent: Int, val stageLabel: String) : ExportState()
    data class Success(
        val outputPath: String,
        val contentUri: String?,
        val fileSizeBytes: Long,
        val mimeType: String,
        val formatLabel: String,
        val resolutionLabel: String
    ) : ExportState()
    data class Cancelled(val message: String = "Export cancelled") : ExportState()
    data class Error(val message: String) : ExportState()
}
