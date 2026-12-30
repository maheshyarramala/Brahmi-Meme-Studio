package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.annotation.OptIn
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.FontDownload
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.media3.common.util.UnstableApi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.example.core.common.CanvasPresets
import com.example.core.storage.ProjectBackupManager
import com.example.core.storage.UserSettings
import com.example.data.local.TemplateCatalogData
import com.example.domain.model.ImageExportFormat
import com.example.domain.model.ImageProjectDocument
import com.example.domain.model.ProjectSummary
import com.example.domain.model.ProjectType
import com.example.domain.model.VideoResolutionPreset
import com.example.feature.collage.CollageScreen
import com.example.feature.collage.CollageViewModel
import com.example.feature.cutout.CutoutStudioScreen
import com.example.feature.fonts.FontStudioScreen
import com.example.feature.formats.MemeFormatStudioScreen
import com.example.feature.home.HomeScreen
import com.example.feature.imageeditor.ImageEditorScreen
import com.example.feature.imageeditor.ImageEditorViewModel
import com.example.feature.projects.ProjectsScreen
import com.example.feature.settings.SettingsScreen
import com.example.feature.templates.TemplatesScreen
import com.example.feature.videoeditor.VideoEditorScreen
import com.example.feature.videoeditor.VideoEditorViewModel
import com.example.navigation.AppRoutes
import com.example.ui.theme.MemeStudioTheme
import kotlinx.coroutines.launch

private data class NavTab(val route: String, val label: String, val icon: ImageVector)

private val primaryTabs = listOf(
    NavTab(AppRoutes.HOME, "Home", Icons.Rounded.Home),
    NavTab(AppRoutes.TEMPLATES, "Templates", Icons.Rounded.GridView),
    NavTab(AppRoutes.PROJECTS, "Projects", Icons.Rounded.Folder),
    NavTab(AppRoutes.FONT_STUDIO, "Fonts", Icons.Rounded.FontDownload),
    NavTab(AppRoutes.SETTINGS, "Settings", Icons.Rounded.Settings)
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val container = (application as MemeStudioApp).container
        setContent {
            val settings by container.preferences.settingsFlow.collectAsStateWithLifecycle(initialValue = UserSettings())
            var showSplash by rememberSaveable { mutableStateOf(true) }
            MemeStudioTheme(themeMode = settings.themeMode) {
                if (showSplash) {
                    com.example.feature.splash.SplashScreen(onFinished = { showSplash = false })
                } else {
                    MemeStudioRoot(container = container, settings = settings)
                }
            }
        }
    }
}

@OptIn(UnstableApi::class)
@Composable
private fun MemeStudioRoot(
    container: com.example.app.AppContainer,
    settings: UserSettings
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var currentRoute by rememberSaveable { mutableStateOf(AppRoutes.HOME) }
    var previousRoute by rememberSaveable { mutableStateOf(AppRoutes.HOME) }

    val projects by container.projectRepository.observeAllProjects().collectAsStateWithLifecycle(initialValue = emptyList())
    val templates by container.templateRepository.observeAllTemplates()
        .collectAsStateWithLifecycle(initialValue = TemplateCatalogData.builtInTemplates)
    val fonts by container.fontRepository.observeAllFonts().collectAsStateWithLifecycle(initialValue = emptyList())
    val exportHistory by container.exportHistoryRepository.observeHistory().collectAsStateWithLifecycle(initialValue = emptyList())
    var autosavedProject by remember { mutableStateOf<ProjectSummary?>(null) }
    var storageBreakdown by remember { mutableStateOf(com.example.core.storage.MediaFileManager.StorageBreakdown()) }
    var storageUsageBytes by remember { mutableLongStateOf(0L) }
    var backupStatusMessage by remember { mutableStateOf<String?>(null) }
    var cutoutInitialImagePath by rememberSaveable { mutableStateOf<String?>(null) }
    var cutoutReturnRoute by rememberSaveable { mutableStateOf(AppRoutes.HOME) }

    LaunchedEffect(currentRoute) {
        autosavedProject = container.projectRepository.getLatestAutosaved()
        val breakdown = withContext(Dispatchers.IO) {
            container.mediaFileManager.getStorageBreakdown()
        }
        storageBreakdown = breakdown
        storageUsageBytes = breakdown.totalBytes
    }

    val vmFactory = remember(container) {
        object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return when {
                    modelClass.isAssignableFrom(ImageEditorViewModel::class.java) -> ImageEditorViewModel(
                        projectRepository = container.projectRepository,
                        templateRepository = container.templateRepository,
                        exportHistoryRepository = container.exportHistoryRepository,
                        renderEngine = container.imageRenderEngine,
                        mediaFileManager = container.mediaFileManager,
                        preferences = container.preferences
                    ) as T
                    modelClass.isAssignableFrom(VideoEditorViewModel::class.java) -> VideoEditorViewModel(
                        projectRepository = container.projectRepository,
                        exportHistoryRepository = container.exportHistoryRepository,
                        mediaFileManager = container.mediaFileManager,
                        mediaImportManager = container.mediaImportManager,
                        preferences = container.preferences,
                        exportEngine = container.exportEngine
                    ) as T
                    modelClass.isAssignableFrom(CollageViewModel::class.java) -> CollageViewModel(
                        projectRepository = container.projectRepository,
                        exportHistoryRepository = container.exportHistoryRepository,
                        renderEngine = container.collageRenderEngine,
                        mediaFileManager = container.mediaFileManager,
                        preferences = container.preferences
                    ) as T
                    else -> error("Unknown ViewModel class: ${modelClass.name}")
                }
            }
        }
    }
    val imageEditorVm: ImageEditorViewModel = viewModel(factory = vmFactory)
    val videoEditorVm: VideoEditorViewModel = viewModel(factory = vmFactory)
    val collageVm: CollageViewModel = viewModel(factory = vmFactory)
    val imageEditorState by imageEditorVm.uiState.collectAsStateWithLifecycle()
    val videoEditorState by videoEditorVm.uiState.collectAsStateWithLifecycle()
    val collageState by collageVm.uiState.collectAsStateWithLifecycle()

    val favoriteTemplates = remember(templates, settings.favoriteTemplateIds) {
        templates.filter { it.id in settings.favoriteTemplateIds }
    }

    val showChrome = currentRoute != AppRoutes.IMAGE_EDITOR &&
        currentRoute != AppRoutes.VIDEO_EDITOR &&
        currentRoute != AppRoutes.COLLAGE &&
        currentRoute != AppRoutes.CUTOUT_STUDIO &&
        currentRoute != AppRoutes.MEME_FORMATS

    fun navigateTo(route: String) {
        if (route != currentRoute) {
            previousRoute = currentRoute
            currentRoute = route
        }
    }

    // Placed before contentBlock so child BackHandlers (e.g. Projects multi-select) take priority
    BackHandler(
        enabled = currentRoute == AppRoutes.TEMPLATES ||
            currentRoute == AppRoutes.PROJECTS ||
            currentRoute == AppRoutes.FONT_STUDIO ||
            currentRoute == AppRoutes.SETTINGS
    ) {
        navigateTo(AppRoutes.HOME)
    }

    val contentBlock: @Composable (Modifier) -> Unit = { mod ->
        Crossfade(
            targetState = currentRoute,
            animationSpec = tween(160),
            label = "app_route_crossfade",
            modifier = mod
        ) { route ->
        when (route) {
            AppRoutes.HOME -> HomeScreen(
                recentProjects = projects,
                favoriteTemplates = favoriteTemplates,
                autosavedProject = autosavedProject,
                templateCount = templates.size,
                renderEngine = container.imageRenderEngine,
                fonts = fonts,
                onCreateImageMeme = { preset ->
                    imageEditorVm.newBlankProject(preset, settings.showSafeAreaByDefault)
                    navigateTo(AppRoutes.IMAGE_EDITOR)
                },
                onCreateVideoMeme = { preset ->
                    videoEditorVm.newBlankProject(preset, settings.showSafeAreaByDefault)
                    navigateTo(AppRoutes.VIDEO_EDITOR)
                },
                onOpenCollageMaker = {
                    collageVm.newProject(CanvasPresets.INSTAGRAM_SQUARE)
                    navigateTo(AppRoutes.COLLAGE)
                },
                onOpenCutoutStudio = {
                    cutoutInitialImagePath = null
                    cutoutReturnRoute = AppRoutes.HOME
                    navigateTo(AppRoutes.CUTOUT_STUDIO)
                },
                onOpenMemeFormats = { navigateTo(AppRoutes.MEME_FORMATS) },
                onOpenTemplates = { navigateTo(AppRoutes.TEMPLATES) },
                onOpenTemplate = { tpl ->
                    scope.launch { container.preferences.recordRecentTemplate(tpl.id) }
                    imageEditorVm.loadDocument(tpl.buildDocument())
                    navigateTo(AppRoutes.IMAGE_EDITOR)
                },
                onOpenProject = { proj ->
                    scope.launch {
                        when (proj.type) {
                            ProjectType.IMAGE -> container.projectRepository.loadImageProject(proj.id)?.let {
                                imageEditorVm.loadDocument(it)
                                navigateTo(AppRoutes.IMAGE_EDITOR)
                            }
                            ProjectType.COLLAGE -> container.projectRepository.loadCollageProject(proj.id)?.let {
                                collageVm.loadProject(it)
                                navigateTo(AppRoutes.COLLAGE)
                            }
                            ProjectType.VIDEO -> container.projectRepository.loadVideoProject(proj.id)?.let {
                                videoEditorVm.loadProject(it)
                                navigateTo(AppRoutes.VIDEO_EDITOR)
                            }
                        }
                    }
                },
                onOpenProjects = { navigateTo(AppRoutes.PROJECTS) },
                onOpenFontStudio = { navigateTo(AppRoutes.FONT_STUDIO) },
                onOpenSettings = { navigateTo(AppRoutes.SETTINGS) },
                modifier = Modifier.fillMaxSize()
            )
            AppRoutes.TEMPLATES -> TemplatesScreen(
                templates = templates,
                favoriteIds = settings.favoriteTemplateIds,
                recentIds = settings.recentTemplateIds,
                renderEngine = container.imageRenderEngine,
                fonts = fonts,
                onToggleFavorite = { id -> scope.launch { container.preferences.toggleFavoriteTemplate(id) } },
                onSelectTemplate = { tpl ->
                    scope.launch { container.preferences.recordRecentTemplate(tpl.id) }
                    imageEditorVm.loadDocument(tpl.buildDocument())
                    navigateTo(AppRoutes.IMAGE_EDITOR)
                },
                onDeleteUserTemplate = { id -> scope.launch { container.templateRepository.deletePersonalTemplate(id) } },
                modifier = Modifier.fillMaxSize()
            )
            AppRoutes.PROJECTS -> ProjectsScreen(
                projects = projects,
                exportHistory = exportHistory,
                projectTags = settings.projectTags,
                onOpenProject = { proj ->
                    scope.launch {
                        when (proj.type) {
                            ProjectType.IMAGE -> container.projectRepository.loadImageProject(proj.id)?.let {
                                imageEditorVm.loadDocument(it)
                                navigateTo(AppRoutes.IMAGE_EDITOR)
                            }
                            ProjectType.COLLAGE -> container.projectRepository.loadCollageProject(proj.id)?.let {
                                collageVm.loadProject(it)
                                navigateTo(AppRoutes.COLLAGE)
                            }
                            ProjectType.VIDEO -> container.projectRepository.loadVideoProject(proj.id)?.let {
                                videoEditorVm.loadProject(it)
                                navigateTo(AppRoutes.VIDEO_EDITOR)
                            }
                        }
                    }
                },
                onRenameProject = { id, title -> scope.launch { container.projectRepository.renameProject(id, title) } },
                onUpdateProjectTags = { id, tags -> scope.launch { container.preferences.setProjectTags(id, tags) } },
                onDuplicateProject = { id -> scope.launch { container.projectRepository.duplicateProject(id) } },
                onToggleFavorite = { id, cur -> scope.launch { container.projectRepository.toggleFavorite(id, cur) } },
                onDeleteProject = { id ->
                    scope.launch {
                        container.projectRepository.deleteProject(id)
                        container.preferences.removeProjectTags(setOf(id))
                    }
                },
                onBatchDeleteProjects = { ids ->
                    scope.launch {
                        ids.forEach { container.projectRepository.deleteProject(it) }
                        container.preferences.removeProjectTags(ids)
                        backupStatusMessage = "Deleted ${ids.size} project(s)."
                    }
                },
                onBatchFavoriteProjects = { ids, targetFav ->
                    scope.launch {
                        ids.forEach { container.projectRepository.toggleFavorite(it, !targetFav) }
                        backupStatusMessage = if (targetFav) "Starred ${ids.size} project(s)." else "Unstarred ${ids.size} project(s)."
                    }
                },
                onShareExport = { rec -> container.mediaFileManager.shareExportedFile(rec.outputPath, rec.mimeType) },
                onDeleteExportRecord = { id -> scope.launch { container.exportHistoryRepository.deleteRecord(id) } },
                backupStatusMessage = backupStatusMessage,
                onBackupToUri = { uri ->
                    scope.launch {
                        runCatching {
                            ProjectBackupManager.exportBackupToUri(context, uri, container.database)
                        }.onSuccess { s ->
                            val skippedNote = if (s.skippedLargeFilesCount > 0) {
                                " (${s.skippedLargeFilesCount} oversized file(s) skipped)"
                            } else ""
                            backupStatusMessage = "Backed up ${s.projectsCount} projects, ${s.templatesCount} templates & ${s.mediaFilesCount} assets$skippedNote."
                        }.onFailure { err ->
                            backupStatusMessage = "Backup failed: ${err.localizedMessage ?: "unknown error"}"
                        }
                    }
                },
                onBackupSelectedToUri = { uri, ids ->
                    scope.launch {
                        runCatching {
                            ProjectBackupManager.exportBackupToUri(context, uri, container.database, projectIds = ids)
                        }.onSuccess { s ->
                            backupStatusMessage = "Backed up ${s.projectsCount} selected project(s) & ${s.mediaFilesCount} assets."
                        }.onFailure { err ->
                            backupStatusMessage = "Selected backup failed: ${err.localizedMessage ?: "unknown error"}"
                        }
                    }
                },
                onRestoreFromUri = { uri ->
                    scope.launch {
                        runCatching {
                            ProjectBackupManager.importBackupFromUri(context, uri, container.database)
                        }.onSuccess { s ->
                            backupStatusMessage = "Restored ${s.projectsCount} projects, ${s.templatesCount} templates & ${s.mediaFilesCount} assets."
                        }.onFailure { err ->
                            backupStatusMessage = "Restore failed: ${err.localizedMessage ?: "invalid zip"}"
                        }
                    }
                },
                onClearBackupStatus = { backupStatusMessage = null },
                modifier = Modifier.fillMaxSize()
            )
            AppRoutes.FONT_STUDIO -> FontStudioScreen(
                fonts = fonts,
                favoriteFontIds = settings.favoriteFontIds,
                recentFontIds = settings.recentFontIds,
                onToggleFavorite = { id -> scope.launch { container.preferences.toggleFavoriteFont(id) } },
                onSelectFont = { font ->
                    scope.launch { container.preferences.recordRecentFont(font.id) }
                    imageEditorVm.applyFontToSelectedText(font.id)
                    if (imageEditorState.document.layers.isEmpty()) {
                        imageEditorVm.newBlankProject(CanvasPresets.INSTAGRAM_SQUARE)
                        imageEditorVm.addTextLayer("Sample Text", fontId = font.id)
                    }
                    navigateTo(AppRoutes.IMAGE_EDITOR)
                },
                onImportCustomFontUri = { uri ->
                    scope.launch {
                        val result = withContext(Dispatchers.IO) {
                            runCatching {
                                val (file, name) = container.mediaFileManager.copyUriToPrivateStorage(
                                    uri, container.mediaFileManager.fontsDir, "ttf"
                                )
                                val validFont = com.example.core.typography.FontCatalog.isValidFontFile(file)
                                if (!validFont) {
                                    file.delete()
                                    error("Invalid or corrupted TTF/OTF font file")
                                }
                                container.fontRepository.addCustomFont(name, file.absolutePath)
                            }
                        }
                        result.onSuccess { font ->
                            android.widget.Toast.makeText(
                                context,
                                "Imported font \"${font.displayName}\"",
                                android.widget.Toast.LENGTH_SHORT
                            ).show()
                        }.onFailure { err ->
                            android.widget.Toast.makeText(
                                context,
                                err.message ?: "Could not import font file",
                                android.widget.Toast.LENGTH_LONG
                            ).show()
                        }
                    }
                },
                onDeleteCustomFont = { id -> scope.launch { container.fontRepository.deleteCustomFont(id) } },
                modifier = Modifier.fillMaxSize()
            )
            AppRoutes.SETTINGS -> SettingsScreen(
                settings = settings,
                storageUsageBytes = storageUsageBytes,
                onThemeModeChange = { scope.launch { container.preferences.setThemeMode(it) } },
                onAutosaveChange = { scope.launch { container.preferences.setAutosaveEnabled(it) } },
                onSafeAreaDefaultChange = { scope.launch { container.preferences.setShowSafeAreaByDefault(it) } },
                onImageFormatChange = { scope.launch { container.preferences.setDefaultImageFormat(it) } },
                onImageQualityChange = { scope.launch { container.preferences.setDefaultImageQuality(it) } },
                onVideoResolutionChange = { scope.launch { container.preferences.setDefaultVideoResolution(it) } },
                onVideoFpsChange = { scope.launch { container.preferences.setDefaultVideoFps(it) } },
                onSaveToGalleryChange = { scope.launch { container.preferences.setSaveExportsToGallery(it) } },
                onCreatorHandleChange = { scope.launch { container.preferences.setCreatorHandle(it) } },
                storageBreakdown = storageBreakdown,
                onClearCache = {
                    scope.launch {
                        val updated = withContext(Dispatchers.IO) {
                            container.mediaFileManager.clearExportCache()
                            container.mediaFileManager.getStorageBreakdown()
                        }
                        storageBreakdown = updated
                        storageUsageBytes = updated.totalBytes
                    }
                },
                onClearExports = {
                    scope.launch {
                        val updated = withContext(Dispatchers.IO) {
                            container.mediaFileManager.clearExports()
                            container.mediaFileManager.getStorageBreakdown()
                        }
                        storageBreakdown = updated
                        storageUsageBytes = updated.totalBytes
                    }
                },
                onClearThumbnails = {
                    scope.launch {
                        val updated = withContext(Dispatchers.IO) {
                            container.mediaFileManager.clearThumbnails()
                            container.mediaFileManager.getStorageBreakdown()
                        }
                        storageBreakdown = updated
                        storageUsageBytes = updated.totalBytes
                    }
                },
                modifier = Modifier.fillMaxSize()
            )
            AppRoutes.IMAGE_EDITOR -> ImageEditorScreen(
                state = imageEditorState,
                viewModel = imageEditorVm,
                fonts = fonts,
                renderEngine = container.imageRenderEngine,
                mediaFileManager = container.mediaFileManager,
                defaultFormat = runCatching { ImageExportFormat.valueOf(settings.defaultImageFormat) }
                    .getOrDefault(ImageExportFormat.PNG),
                defaultQuality = settings.defaultImageQuality,
                defaultSaveToGallery = settings.saveExportsToGallery,
                creatorHandle = settings.creatorHandle,
                onOpenCutoutStudio = { imgPath ->
                    cutoutInitialImagePath = imgPath
                    cutoutReturnRoute = AppRoutes.IMAGE_EDITOR
                    navigateTo(AppRoutes.CUTOUT_STUDIO)
                },
                onBack = { navigateTo(if (previousRoute == AppRoutes.IMAGE_EDITOR) AppRoutes.HOME else previousRoute) },
                onShareFile = { path, mime -> container.mediaFileManager.shareExportedFile(path, mime) },
                modifier = Modifier.fillMaxSize()
            )
            AppRoutes.VIDEO_EDITOR -> VideoEditorScreen(
                state = videoEditorState,
                viewModel = videoEditorVm,
                fonts = fonts,
                defaultResolution = runCatching { VideoResolutionPreset.valueOf(settings.defaultVideoResolution) }
                    .getOrDefault(VideoResolutionPreset.FHD_1080P),
                defaultFps = settings.defaultVideoFps,
                defaultSaveToGallery = settings.saveExportsToGallery,
                onOpenCutoutStudio = {
                    cutoutInitialImagePath = null
                    cutoutReturnRoute = AppRoutes.VIDEO_EDITOR
                    navigateTo(AppRoutes.CUTOUT_STUDIO)
                },
                onBack = { navigateTo(if (previousRoute == AppRoutes.VIDEO_EDITOR) AppRoutes.HOME else previousRoute) },
                onShareFile = { path, mime -> container.mediaFileManager.shareExportedFile(path, mime) },
                thumbnailGenerator = container.thumbnailGenerator,
                modifier = Modifier.fillMaxSize()
            )
            AppRoutes.CUTOUT_STUDIO -> CutoutStudioScreen(
                mediaFileManager = container.mediaFileManager,
                initialImagePath = cutoutInitialImagePath,
                insertActionLabel = when (cutoutReturnRoute) {
                    AppRoutes.IMAGE_EDITOR -> "Insert"
                    AppRoutes.VIDEO_EDITOR -> "Add PiP"
                    else -> null
                },
                onCutoutSavedAndInsert = if (cutoutReturnRoute == AppRoutes.IMAGE_EDITOR || cutoutReturnRoute == AppRoutes.VIDEO_EDITOR) {
                    { path, name ->
                        when (cutoutReturnRoute) {
                            AppRoutes.IMAGE_EDITOR -> imageEditorVm.addImageOverlayFromPath(path, name)
                            AppRoutes.VIDEO_EDITOR -> videoEditorVm.addImageClipFromPath(path, name, asOverlay = true)
                        }
                        navigateTo(cutoutReturnRoute)
                    }
                } else null,
                onBack = { navigateTo(if (cutoutReturnRoute == AppRoutes.CUTOUT_STUDIO) AppRoutes.HOME else cutoutReturnRoute) },
                modifier = Modifier.fillMaxSize()
            )
            AppRoutes.MEME_FORMATS -> MemeFormatStudioScreen(
                mediaFileManager = container.mediaFileManager,
                fonts = fonts,
                defaultSaveToGallery = settings.saveExportsToGallery,
                onOpenInImageEditor = { pngPath, w, h ->
                    val newDoc = ImageProjectDocument(
                        title = "Format Meme Edit",
                        canvasPresetId = CanvasPresets.INSTAGRAM_SQUARE.id,
                        canvasWidthPx = w,
                        canvasHeightPx = h,
                        baseImagePath = pngPath
                    )
                    imageEditorVm.loadDocument(newDoc)
                    navigateTo(AppRoutes.IMAGE_EDITOR)
                },
                onShareFile = { path, mime -> container.mediaFileManager.shareExportedFile(path, mime) },
                onBack = { navigateTo(AppRoutes.HOME) },
                modifier = Modifier.fillMaxSize()
            )
            AppRoutes.COLLAGE -> CollageScreen(
                state = collageState,
                viewModel = collageVm,
                fonts = fonts,
                renderEngine = container.collageRenderEngine,
                defaultFormat = runCatching { ImageExportFormat.valueOf(settings.defaultImageFormat) }
                    .getOrDefault(ImageExportFormat.PNG),
                defaultQuality = settings.defaultImageQuality,
                defaultSaveToGallery = settings.saveExportsToGallery,
                onBack = { navigateTo(if (previousRoute == AppRoutes.COLLAGE) AppRoutes.HOME else previousRoute) },
                onShareFile = { path, mime -> container.mediaFileManager.shareExportedFile(path, mime) },
                onOpenInImageEditor = { pngPath, w, h ->
                    val newDoc = ImageProjectDocument(
                        title = "${collageState.document.title} Edit",
                        canvasPresetId = collageState.document.canvasPresetId,
                        canvasWidthPx = w,
                        canvasHeightPx = h,
                        baseImagePath = pngPath
                    )
                    imageEditorVm.loadDocument(newDoc)
                    navigateTo(AppRoutes.IMAGE_EDITOR)
                },
                cutoutsDir = container.mediaFileManager.cutoutsDir,
                modifier = Modifier.fillMaxSize()
            )
        }
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp && showChrome
        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            bottomBar = {
                if (showChrome && !useRail) {
                    NavigationBar(windowInsets = WindowInsets.navigationBars) {
                        primaryTabs.forEach { tab ->
                            NavigationBarItem(
                                selected = currentRoute == tab.route,
                                onClick = { navigateTo(tab.route) },
                                icon = { Icon(tab.icon, contentDescription = tab.label) },
                                label = { Text(tab.label) },
                                modifier = Modifier.testTag("nav_${tab.route}")
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            if (useRail) {
                Row(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
                    NavigationRail {
                        primaryTabs.forEach { tab ->
                            NavigationRailItem(
                                selected = currentRoute == tab.route,
                                onClick = { navigateTo(tab.route) },
                                icon = { Icon(tab.icon, contentDescription = tab.label) },
                                label = { Text(tab.label) }
                            )
                        }
                    }
                    contentBlock(Modifier.weight(1f))
                }
            } else {
                contentBlock(Modifier.fillMaxSize().padding(innerPadding))
            }
        }
    }
}
