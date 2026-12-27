package com.example.domain.model

enum class ProjectType(val label: String) {
    IMAGE("Image"),
    VIDEO("Video"),
    COLLAGE("Collage")
}

data class ProjectSummary(
    val id: String,
    val title: String,
    val type: ProjectType,
    val canvasPresetId: String,
    val widthPx: Int,
    val heightPx: Int,
    val durationMs: Long,
    val thumbnailPath: String?,
    val isFavorite: Boolean,
    val isAutosaved: Boolean,
    val schemaVersion: Int,
    val createdAtMs: Long,
    val updatedAtMs: Long
)

data class ExportRecord(
    val id: String,
    val projectId: String?,
    val projectTitle: String,
    val outputPath: String,
    val contentUri: String?,
    val mimeType: String,
    val formatLabel: String,
    val resolutionLabel: String,
    val fileSizeBytes: Long,
    val exportedAtMs: Long
)
