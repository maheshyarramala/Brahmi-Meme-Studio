package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "projects")
data class ProjectEntity(
    @PrimaryKey val id: String,
    val title: String,
    val type: String, // "IMAGE" or "VIDEO"
    val canvasPresetId: String,
    val widthPx: Int,
    val heightPx: Int,
    val durationMs: Long,
    val thumbnailPath: String?,
    val isFavorite: Boolean,
    val isAutosaved: Boolean,
    val schemaVersion: Int,
    val documentJson: String,
    val createdAtMs: Long,
    val updatedAtMs: Long
)

@Entity(tableName = "custom_fonts")
data class CustomFontEntity(
    @PrimaryKey val id: String,
    val displayName: String,
    val filePath: String,
    val category: String,
    val supportsTelugu: Boolean,
    val supportsHindi: Boolean,
    val addedAtMs: Long
)

@Entity(tableName = "user_templates")
data class UserTemplateEntity(
    @PrimaryKey val id: String,
    val title: String,
    val category: String,
    val tagsCsv: String,
    val languageHint: String,
    val canvasPresetId: String,
    val documentJson: String,
    val createdAtMs: Long
)

@Entity(tableName = "export_history")
data class ExportHistoryEntity(
    @PrimaryKey val id: String,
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
