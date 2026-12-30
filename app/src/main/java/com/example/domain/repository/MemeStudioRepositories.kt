package com.example.domain.repository

import com.example.core.common.newId
import com.example.core.typography.FontCatalog
import com.example.data.local.CustomFontDao
import com.example.data.local.CustomFontEntity
import com.example.data.local.ExportHistoryDao
import com.example.data.local.ExportHistoryEntity
import com.example.data.local.ProjectDao
import com.example.data.local.ProjectEntity
import com.example.data.local.ProjectSerializer
import com.example.data.local.TemplateCatalogData
import com.example.data.local.UserTemplateDao
import com.example.data.local.UserTemplateEntity
import com.example.domain.model.AppFont
import com.example.domain.model.CollageProjectDocument
import com.example.domain.model.ExportRecord
import com.example.domain.model.FontCategory
import com.example.domain.model.FontScript
import com.example.domain.model.ImageProjectDocument
import com.example.domain.model.MemeTemplate
import com.example.domain.model.ProjectSummary
import com.example.domain.model.ProjectType
import com.example.domain.model.TemplateCategory
import com.example.domain.model.VideoProjectDocument
import com.example.core.video.TimelineEngine
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart

class ProjectRepository(private val projectDao: ProjectDao) {

    fun observeAllProjects(): Flow<List<ProjectSummary>> =
        projectDao.observeAllProjects().map { list -> list.map { it.toSummary() } }

    fun observeFavoriteProjects(): Flow<List<ProjectSummary>> =
        projectDao.observeFavoriteProjects().map { list -> list.map { it.toSummary() } }

    suspend fun getLatestAutosaved(): ProjectSummary? =
        projectDao.getLatestAutosavedProject()?.toSummary()

    suspend fun loadImageProject(id: String): ImageProjectDocument? {
        val entity = projectDao.getProjectById(id) ?: return null
        if (entity.type != ProjectType.IMAGE.name) return null
        return runCatching { ProjectSerializer.decodeImageProject(entity.documentJson) }.getOrNull()
    }

    suspend fun loadVideoProject(id: String): VideoProjectDocument? {
        val entity = projectDao.getProjectById(id) ?: return null
        if (entity.type != ProjectType.VIDEO.name) return null
        return runCatching { ProjectSerializer.decodeVideoProject(entity.documentJson) }.getOrNull()
    }

    suspend fun loadCollageProject(id: String): CollageProjectDocument? {
        val entity = projectDao.getProjectById(id) ?: return null
        if (entity.type != ProjectType.COLLAGE.name) return null
        return runCatching { ProjectSerializer.decodeCollageProject(entity.documentJson) }.getOrNull()
    }

    suspend fun saveImageProject(
        doc: ImageProjectDocument,
        thumbnailPath: String? = null,
        isAutosave: Boolean = false
    ) {
        require(doc.projectId.isNotBlank()) { "Project ID cannot be blank" }
        require(doc.canvasWidthPx > 0 && doc.canvasHeightPx > 0) { "Canvas dimensions must be positive" }
        val encoded = ProjectSerializer.encodeImageProject(doc)
        require(encoded.isNotBlank()) { "Serialized image project JSON is blank" }
        val existing = projectDao.getProjectById(doc.projectId)
        val now = System.currentTimeMillis()
        projectDao.upsertProject(
            ProjectEntity(
                id = doc.projectId,
                title = doc.title.ifBlank { "Untitled Meme" },
                type = ProjectType.IMAGE.name,
                canvasPresetId = doc.canvasPresetId,
                widthPx = doc.canvasWidthPx,
                heightPx = doc.canvasHeightPx,
                durationMs = 0L,
                thumbnailPath = thumbnailPath ?: existing?.thumbnailPath,
                isFavorite = existing?.isFavorite ?: false,
                isAutosaved = isAutosave,
                schemaVersion = doc.schemaVersion,
                documentJson = encoded,
                createdAtMs = existing?.createdAtMs ?: now,
                updatedAtMs = now
            )
        )
    }

    suspend fun saveVideoProject(
        doc: VideoProjectDocument,
        thumbnailPath: String? = null,
        isAutosave: Boolean = false
    ) {
        require(doc.projectId.isNotBlank()) { "Project ID cannot be blank" }
        require(doc.canvasWidthPx > 0 && doc.canvasHeightPx > 0) { "Canvas dimensions must be positive" }
        val encoded = ProjectSerializer.encodeVideoProject(doc)
        require(encoded.isNotBlank()) { "Serialized video project JSON is blank" }
        val existing = projectDao.getProjectById(doc.projectId)
        val now = System.currentTimeMillis()
        val durationMs = TimelineEngine.computeTotalDurationMs(doc)
        projectDao.upsertProject(
            ProjectEntity(
                id = doc.projectId,
                title = doc.title.ifBlank { "Untitled Video Meme" },
                type = ProjectType.VIDEO.name,
                canvasPresetId = doc.canvasPresetId,
                widthPx = doc.canvasWidthPx,
                heightPx = doc.canvasHeightPx,
                durationMs = durationMs,
                thumbnailPath = thumbnailPath ?: existing?.thumbnailPath,
                isFavorite = existing?.isFavorite ?: false,
                isAutosaved = isAutosave,
                schemaVersion = doc.schemaVersion,
                documentJson = encoded,
                createdAtMs = existing?.createdAtMs ?: now,
                updatedAtMs = now
            )
        )
    }

    suspend fun saveCollageProject(
        doc: CollageProjectDocument,
        thumbnailPath: String? = null,
        isAutosave: Boolean = false
    ) {
        require(doc.projectId.isNotBlank()) { "Project ID cannot be blank" }
        require(doc.canvasWidthPx > 0 && doc.canvasHeightPx > 0) { "Canvas dimensions must be positive" }
        val encoded = ProjectSerializer.encodeCollageProject(doc)
        require(encoded.isNotBlank()) { "Serialized collage project JSON is blank" }
        val existing = projectDao.getProjectById(doc.projectId)
        val now = System.currentTimeMillis()
        projectDao.upsertProject(
            ProjectEntity(
                id = doc.projectId,
                title = doc.title.ifBlank { "Brahmi Collage" },
                type = ProjectType.COLLAGE.name,
                canvasPresetId = doc.canvasPresetId,
                widthPx = doc.canvasWidthPx,
                heightPx = doc.canvasHeightPx,
                durationMs = 0L,
                thumbnailPath = thumbnailPath ?: existing?.thumbnailPath,
                isFavorite = existing?.isFavorite ?: false,
                isAutosaved = isAutosave,
                schemaVersion = doc.schemaVersion,
                documentJson = encoded,
                createdAtMs = existing?.createdAtMs ?: now,
                updatedAtMs = now
            )
        )
    }

    suspend fun renameProject(id: String, newTitle: String) {
        val clean = newTitle.trim().ifBlank { return }
        val existing = projectDao.getProjectById(id) ?: return
        val updatedJson = when (existing.type) {
            ProjectType.IMAGE.name -> runCatching {
                ProjectSerializer.encodeImageProject(
                    ProjectSerializer.decodeImageProject(existing.documentJson).copy(title = clean)
                )
            }.getOrDefault(existing.documentJson)
            ProjectType.COLLAGE.name -> runCatching {
                ProjectSerializer.encodeCollageProject(
                    ProjectSerializer.decodeCollageProject(existing.documentJson).copy(title = clean)
                )
            }.getOrDefault(existing.documentJson)
            else -> runCatching {
                ProjectSerializer.encodeVideoProject(
                    ProjectSerializer.decodeVideoProject(existing.documentJson).copy(title = clean)
                )
            }.getOrDefault(existing.documentJson)
        }
        projectDao.upsertProject(existing.copy(title = clean, documentJson = updatedJson, updatedAtMs = System.currentTimeMillis()))
    }

    suspend fun duplicateProject(id: String): String? {
        val existing = projectDao.getProjectById(id) ?: return null
        val prefix = when (existing.type) {
            ProjectType.IMAGE.name -> "imgproj"
            ProjectType.COLLAGE.name -> "colproj"
            else -> "vidproj"
        }
        val newProjId = newId(prefix)
        val now = System.currentTimeMillis()
        val newTitle = "${existing.title} Copy"
        val newJson = runCatching {
            when (existing.type) {
                ProjectType.IMAGE.name -> ProjectSerializer.encodeImageProject(
                    ProjectSerializer.decodeImageProject(existing.documentJson)
                        .copy(projectId = newProjId, title = newTitle)
                )
                ProjectType.COLLAGE.name -> ProjectSerializer.encodeCollageProject(
                    ProjectSerializer.decodeCollageProject(existing.documentJson)
                        .copy(projectId = newProjId, title = newTitle)
                )
                else -> ProjectSerializer.encodeVideoProject(
                    ProjectSerializer.decodeVideoProject(existing.documentJson)
                        .copy(projectId = newProjId, title = newTitle)
                )
            }
        }.getOrNull() ?: return null
        projectDao.upsertProject(
            existing.copy(
                id = newProjId,
                title = newTitle,
                documentJson = newJson,
                isAutosaved = false,
                createdAtMs = now,
                updatedAtMs = now
            )
        )
        return newProjId
    }

    suspend fun toggleFavorite(id: String, current: Boolean) {
        projectDao.setFavorite(id, !current)
    }

    suspend fun deleteProject(id: String) {
        projectDao.deleteProjectById(id)
    }

    private fun ProjectEntity.toSummary() = ProjectSummary(
        id = id,
        title = title,
        type = runCatching { ProjectType.valueOf(type) }.getOrDefault(ProjectType.IMAGE),
        canvasPresetId = canvasPresetId,
        widthPx = widthPx,
        heightPx = heightPx,
        durationMs = durationMs,
        thumbnailPath = thumbnailPath,
        isFavorite = isFavorite,
        isAutosaved = isAutosaved,
        schemaVersion = schemaVersion,
        createdAtMs = createdAtMs,
        updatedAtMs = updatedAtMs
    )
}

class FontRepository(private val customFontDao: CustomFontDao) {
    fun observeAllFonts(): Flow<List<AppFont>> =
        customFontDao.observeCustomFonts().map { entities ->
            val custom = entities.map { e ->
                val scripts = buildSet {
                    add(FontScript.ENGLISH)
                    if (e.supportsTelugu) add(FontScript.TELUGU)
                    if (e.supportsHindi) add(FontScript.HINDI)
                }
                AppFont(
                    id = e.id,
                    displayName = e.displayName,
                    familyName = e.displayName,
                    category = runCatching { FontCategory.valueOf(e.category) }
                        .getOrDefault(FontCategory.CUSTOM),
                    scripts = scripts,
                    customFilePath = e.filePath,
                    licenseInfo = "User Imported Local Font",
                    isCustom = true
                )
            }
            custom + FontCatalog.bundledFonts
        }

    suspend fun addCustomFont(
        displayName: String,
        filePath: String,
        supportsTelugu: Boolean = false,
        supportsHindi: Boolean = false
    ): AppFont {
        val id = newId("cfont")
        val entity = CustomFontEntity(
            id = id,
            displayName = displayName.substringBeforeLast(".").ifBlank { "Custom Font" },
            filePath = filePath,
            category = FontCategory.CUSTOM.name,
            supportsTelugu = supportsTelugu,
            supportsHindi = supportsHindi,
            addedAtMs = System.currentTimeMillis()
        )
        customFontDao.upsertFont(entity)
        val scripts = buildSet {
            add(FontScript.ENGLISH)
            if (supportsTelugu) add(FontScript.TELUGU)
            if (supportsHindi) add(FontScript.HINDI)
        }
        return AppFont(
            id = entity.id,
            displayName = entity.displayName,
            familyName = entity.displayName,
            category = FontCategory.CUSTOM,
            scripts = scripts,
            customFilePath = entity.filePath,
            licenseInfo = "User Imported Local Font",
            isCustom = true
        )
    }

    suspend fun deleteCustomFont(id: String) {
        customFontDao.deleteFontById(id)
    }
}

class TemplateRepository(private val userTemplateDao: UserTemplateDao) {
    fun observeAllTemplates(): Flow<List<MemeTemplate>> =
        userTemplateDao.observeUserTemplates().map { entities ->
            val custom = entities.mapNotNull { e ->
                val decodedCheck = runCatching { ProjectSerializer.decodeImageProject(e.documentJson) }.getOrNull()
                    ?: return@mapNotNull null
                MemeTemplate(
                    id = e.id,
                    title = e.title,
                    category = runCatching { TemplateCategory.valueOf(e.category) }
                        .getOrDefault(TemplateCategory.SOCIAL_MEDIA),
                    tags = e.tagsCsv.split(",").filter { it.isNotBlank() },
                    languageHint = e.languageHint,
                    canvasPresetId = e.canvasPresetId,
                    primaryBgHex = decodedCheck.backgroundColorHex,
                    secondaryBgHex = decodedCheck.backgroundEndColorHex,
                    accentHex = 0xFF00D2FF,
                    panelColors = decodedCheck.basePanelSplitColors,
                    isUserTemplate = true,
                    customDocumentJson = e.documentJson,
                    buildDocument = {
                        ProjectSerializer.decodeImageProject(e.documentJson)
                            .copy(projectId = newId("imgproj"))
                    }
                )
            }
            custom + TemplateCatalogData.builtInTemplates
        }.onStart {
            emit(TemplateCatalogData.builtInTemplates)
        }

    suspend fun savePersonalTemplate(
        title: String,
        category: TemplateCategory,
        document: ImageProjectDocument
    ) {
        val cleanDoc = document.copy(title = title)
        val json = ProjectSerializer.encodeImageProject(cleanDoc)
        userTemplateDao.upsertTemplate(
            UserTemplateEntity(
                id = newId("utpl"),
                title = title.ifBlank { "My Template" },
                category = category.name,
                tagsCsv = "personal,saved",
                languageHint = "EN",
                canvasPresetId = document.canvasPresetId,
                documentJson = json,
                createdAtMs = System.currentTimeMillis()
            )
        )
    }

    suspend fun deletePersonalTemplate(id: String) {
        userTemplateDao.deleteTemplateById(id)
    }
}

class ExportHistoryRepository(private val dao: ExportHistoryDao) {
    fun observeHistory(): Flow<List<ExportRecord>> =
        dao.observeHistory().map { list ->
            list.map {
                ExportRecord(
                    id = it.id,
                    projectId = it.projectId,
                    projectTitle = it.projectTitle,
                    outputPath = it.outputPath,
                    contentUri = it.contentUri,
                    mimeType = it.mimeType,
                    formatLabel = it.formatLabel,
                    resolutionLabel = it.resolutionLabel,
                    fileSizeBytes = it.fileSizeBytes,
                    exportedAtMs = it.exportedAtMs
                )
            }
        }

    suspend fun recordExport(
        projectId: String?,
        projectTitle: String,
        outputPath: String,
        contentUri: String?,
        mimeType: String,
        formatLabel: String,
        resolutionLabel: String,
        fileSizeBytes: Long
    ) {
        dao.insertRecord(
            ExportHistoryEntity(
                id = newId("exp"),
                projectId = projectId,
                projectTitle = projectTitle,
                outputPath = outputPath,
                contentUri = contentUri,
                mimeType = mimeType,
                formatLabel = formatLabel,
                resolutionLabel = resolutionLabel,
                fileSizeBytes = fileSizeBytes,
                exportedAtMs = System.currentTimeMillis()
            )
        )
    }

    suspend fun deleteRecord(id: String) = dao.deleteRecordById(id)
    suspend fun clearAll() = dao.clearAll()
}
