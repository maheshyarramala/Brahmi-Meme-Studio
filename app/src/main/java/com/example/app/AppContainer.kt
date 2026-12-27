package com.example.app

import android.content.Context
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import com.example.core.rendering.CollageRenderEngine
import com.example.core.rendering.ImageRenderEngine
import com.example.core.storage.AppPreferences
import com.example.core.storage.MediaFileManager
import com.example.core.video.ExportEngine
import com.example.core.video.MediaImportManager
import com.example.core.video.ThumbnailGenerator
import com.example.data.local.AppDatabase
import com.example.domain.repository.ExportHistoryRepository
import com.example.domain.repository.FontRepository
import com.example.domain.repository.ProjectRepository
import com.example.domain.repository.TemplateRepository

/**
 * Manual dependency injection container for Brahmi Meme Studio.
 * Keeps everything strictly offline-first, fast, and easy to test.
 */
@OptIn(UnstableApi::class)
class AppContainer(context: Context) {
    val appContext: Context = context.applicationContext
    val database: AppDatabase by lazy { AppDatabase.getInstance(appContext) }
    val preferences: AppPreferences by lazy { AppPreferences(appContext) }
    val mediaFileManager: MediaFileManager by lazy { MediaFileManager(appContext) }
    val imageRenderEngine: ImageRenderEngine by lazy { ImageRenderEngine(appContext) }
    val collageRenderEngine: CollageRenderEngine by lazy { CollageRenderEngine(appContext) }
    val mediaImportManager: MediaImportManager by lazy { MediaImportManager(appContext) }
    val thumbnailGenerator: ThumbnailGenerator by lazy { ThumbnailGenerator() }
    val exportEngine: ExportEngine by lazy { ExportEngine(appContext, mediaFileManager) }

    val projectRepository: ProjectRepository by lazy { ProjectRepository(database.projectDao()) }
    val fontRepository: FontRepository by lazy { FontRepository(database.customFontDao()) }
    val templateRepository: TemplateRepository by lazy { TemplateRepository(database.userTemplateDao()) }
    val exportHistoryRepository: ExportHistoryRepository by lazy { ExportHistoryRepository(database.exportHistoryDao()) }
}
