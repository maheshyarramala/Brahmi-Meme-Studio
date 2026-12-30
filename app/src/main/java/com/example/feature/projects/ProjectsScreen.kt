package com.example.feature.projects

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Label
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.GridOn
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SelectAll
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Unarchive
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.core.common.formatFileSize
import com.example.ui.components.horizontalScrollFade
import com.example.core.common.formatRelativeTime
import com.example.core.common.formatTimeMs
import com.example.domain.model.ExportRecord
import com.example.domain.model.ProjectSummary
import com.example.domain.model.ProjectType
import com.example.ui.components.AnimatedFavoriteIcon
import com.example.ui.components.StudioHaptics
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.ElectricViolet
import com.example.ui.theme.StudioCoral
import java.io.File

private val suggestedProjectTags = listOf("Telugu", "Reels", "Templates", "Reaction")

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ProjectsScreen(
    projects: List<ProjectSummary>,
    exportHistory: List<ExportRecord>,
    projectTags: Map<String, Set<String>> = emptyMap(),
    onOpenProject: (ProjectSummary) -> Unit,
    onRenameProject: (String, String) -> Unit,
    onUpdateProjectTags: (String, Set<String>) -> Unit = { _, _ -> },
    onDuplicateProject: (String) -> Unit,
    onToggleFavorite: (String, Boolean) -> Unit,
    onDeleteProject: (String) -> Unit,
    onBatchDeleteProjects: (Set<String>) -> Unit = {},
    onBatchFavoriteProjects: (Set<String>, Boolean) -> Unit = { _, _ -> },
    onShareExport: (ExportRecord) -> Unit,
    onDeleteExportRecord: (String) -> Unit,
    backupStatusMessage: String? = null,
    onBackupToUri: (Uri) -> Unit = {},
    onBackupSelectedToUri: (Uri, Set<String>) -> Unit = { _, _ -> },
    onRestoreFromUri: (Uri) -> Unit = {},
    onClearBackupStatus: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val hapticView = LocalView.current
    var filterTab by remember { mutableStateOf("ALL") } // ALL, FAV, IMAGE, VIDEO, COLLAGE, EXPORTS
    var selectedTagFilter by remember { mutableStateOf<String?>(null) }
    var searchQuery by remember { mutableStateOf("") }
    var sortFavoritesFirst by remember { mutableStateOf(false) }
    var selectedIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var showBatchDeleteConfirm by remember { mutableStateOf(false) }
    var deleteTarget by remember { mutableStateOf<ProjectSummary?>(null) }
    var renameTarget by remember { mutableStateOf<ProjectSummary?>(null) }
    var renameText by remember { mutableStateOf("") }
    var draftTags by remember { mutableStateOf<Set<String>>(emptySet()) }
    var newTagInput by remember { mutableStateOf("") }
    var previewExportTarget by remember { mutableStateOf<ExportRecord?>(null) }

    BackHandler(enabled = selectedIds.isNotEmpty()) {
        selectedIds = emptySet()
    }

    val backupLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/zip")
    ) { uri -> if (uri != null) onBackupToUri(uri) }

    val batchBackupLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/zip")
    ) { uri ->
        if (uri != null && selectedIds.isNotEmpty()) {
            val ids = selectedIds
            onBackupSelectedToUri(uri, ids)
            selectedIds = emptySet()
        }
    }

    val restoreLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri -> if (uri != null) onRestoreFromUri(uri) }

    val allTags = remember(projectTags) {
        val used = projectTags.values.flatten().distinctBy { it.lowercase() }
        (suggestedProjectTags + used).distinctBy { it.lowercase() }
    }

    val filteredProjects = remember(projects, projectTags, filterTab, selectedTagFilter, searchQuery, sortFavoritesFirst) {
        val q = searchQuery.trim().lowercase()
        val tagFilter = selectedTagFilter?.lowercase()
        val base = when (filterTab) {
            "FAV" -> projects.filter { it.isFavorite }
            "IMAGE" -> projects.filter { it.type == ProjectType.IMAGE }
            "VIDEO" -> projects.filter { it.type == ProjectType.VIDEO }
            "COLLAGE" -> projects.filter { it.type == ProjectType.COLLAGE }
            else -> projects
        }.filter { proj ->
            val tags = projectTags[proj.id].orEmpty()
            val matchesTag = tagFilter == null || tags.any { it.equals(tagFilter, ignoreCase = true) }
            val matchesQuery = q.isEmpty() ||
                proj.title.lowercase().contains(q) ||
                proj.type.label.lowercase().contains(q) ||
                tags.any { it.lowercase().contains(q) }
            matchesTag && matchesQuery
        }
        if (sortFavoritesFirst) {
            base.sortedWith(compareByDescending<ProjectSummary> { it.isFavorite }.thenByDescending { it.updatedAtMs })
        } else {
            base.sortedByDescending { it.updatedAtMs }
        }
    }

    val filteredExports = remember(exportHistory, searchQuery) {
        val q = searchQuery.trim().lowercase()
        if (q.isEmpty()) exportHistory
        else exportHistory.filter {
            it.projectTitle.lowercase().contains(q) ||
                it.formatLabel.lowercase().contains(q)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp)) {
            Text(
                text = "My Projects",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground
            )
            Text(
                text = "${projects.size} local projects • ${exportHistory.size} exports",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(8.dp))
            if (selectedIds.isNotEmpty()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = ElectricViolet.copy(alpha = 0.22f),
                    border = BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.65f)),
                    modifier = Modifier.fillMaxWidth().testTag("projects_selection_bar")
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        IconButton(onClick = { selectedIds = emptySet() }, modifier = Modifier.testTag("projects_sel_cancel_btn")) {
                            Icon(Icons.Rounded.Close, contentDescription = "Cancel selection", tint = Color.White)
                        }
                        Text(
                            "${selectedIds.size} selected",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = {
                                StudioHaptics.tick(hapticView)
                                val allVisible = filteredProjects.map { it.id }.toSet()
                                selectedIds = if (selectedIds.containsAll(allVisible)) emptySet() else allVisible
                            },
                            modifier = Modifier.testTag("projects_sel_all_btn")
                        ) {
                            Icon(Icons.Rounded.SelectAll, contentDescription = "Select all visible", tint = Color.White)
                        }
                        IconButton(
                            onClick = {
                                StudioHaptics.confirm(hapticView)
                                val allFav = selectedIds.all { id -> projects.firstOrNull { it.id == id }?.isFavorite == true }
                                onBatchFavoriteProjects(selectedIds, !allFav)
                                selectedIds = emptySet()
                            },
                            modifier = Modifier.testTag("projects_sel_fav_btn")
                        ) {
                            Icon(Icons.Rounded.Favorite, contentDescription = "Toggle favorite for selected", tint = StudioCoral)
                        }
                        IconButton(
                            onClick = {
                                StudioHaptics.tick(hapticView)
                                batchBackupLauncher.launch("brahmi_selected_${selectedIds.size}.zip")
                            },
                            modifier = Modifier.testTag("projects_sel_zip_btn")
                        ) {
                            Icon(Icons.Rounded.Archive, contentDescription = "Backup selected as ZIP", tint = ElectricCyan)
                        }
                        IconButton(
                            onClick = {
                                StudioHaptics.snap(hapticView)
                                showBatchDeleteConfirm = true
                            },
                            modifier = Modifier.testTag("projects_sel_delete_btn")
                        ) {
                            Icon(Icons.Rounded.Delete, contentDescription = "Delete selected projects", tint = StudioCoral)
                        }
                    }
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { backupLauncher.launch("brahmi_meme_backup.zip") },
                        border = BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.6f)),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier.weight(1f).testTag("projects_backup_zip_btn")
                    ) {
                        Icon(Icons.Rounded.Archive, contentDescription = null, tint = ElectricCyan, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Backup .zip", maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = { restoreLauncher.launch(arrayOf("application/zip", "application/octet-stream")) },
                        border = BorderStroke(1.dp, ElectricViolet.copy(alpha = 0.7f)),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier.weight(1f).testTag("projects_restore_zip_btn")
                    ) {
                        Icon(Icons.Rounded.Unarchive, contentDescription = null, tint = ElectricViolet, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Restore .zip", maxLines = 1)
                    }
                }
            }
            if (!backupStatusMessage.isNullOrBlank()) {
                Spacer(Modifier.height(6.dp))
                Surface(
                    onClick = onClearBackupStatus,
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.secondary.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = backupStatusMessage,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search projects or exports...") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = "Search projects") },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }, modifier = Modifier.testTag("projects_search_clear_btn")) {
                            Icon(Icons.Rounded.Close, contentDescription = "Clear search")
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth().testTag("projects_search_input")
            )
            Spacer(Modifier.height(8.dp))
            val favCount = remember(projects) { projects.count { it.isFavorite } }
            val imgCount = remember(projects) { projects.count { it.type == ProjectType.IMAGE } }
            val colCount = remember(projects) { projects.count { it.type == ProjectType.COLLAGE } }
            val vidCount = remember(projects) { projects.count { it.type == ProjectType.VIDEO } }
            val bgFade = MaterialTheme.colorScheme.background
            val filterScroll = rememberScrollState()
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScrollFade(filterScroll, bgFade)
                    .horizontalScroll(filterScroll),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(selected = filterTab == "ALL", onClick = { filterTab = "ALL" }, label = { Text("All (${projects.size})") })
                FilterChip(selected = filterTab == "FAV", onClick = { filterTab = "FAV" }, label = { Text("Favs ($favCount)") })
                FilterChip(selected = filterTab == "IMAGE", onClick = { filterTab = "IMAGE" }, label = { Text("Image ($imgCount)") })
                FilterChip(selected = filterTab == "COLLAGE", onClick = { filterTab = "COLLAGE" }, label = { Text("Collage ($colCount)") })
                FilterChip(selected = filterTab == "VIDEO", onClick = { filterTab = "VIDEO" }, label = { Text("Video ($vidCount)") })
                FilterChip(selected = filterTab == "EXPORTS", onClick = { filterTab = "EXPORTS" }, label = { Text("Exports (${exportHistory.size})") })
                if (filterTab != "EXPORTS") {
                    FilterChip(
                        selected = sortFavoritesFirst,
                        onClick = { sortFavoritesFirst = !sortFavoritesFirst },
                        leadingIcon = { Icon(Icons.AutoMirrored.Rounded.Sort, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        label = { Text(if (sortFavoritesFirst) "Sort: Favorites" else "Sort: Newest") },
                        modifier = Modifier.testTag("projects_sort_chip")
                    )
                }
            }
            if (filterTab != "EXPORTS") {
                val tagScroll = rememberScrollState()
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScrollFade(tagScroll, bgFade)
                        .horizontalScroll(tagScroll),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.AutoMirrored.Rounded.Label, contentDescription = null, tint = ElectricCyan, modifier = Modifier.size(15.dp))
                    allTags.forEach { tag ->
                        val count = projects.count { p -> projectTags[p.id]?.any { it.equals(tag, ignoreCase = true) } == true }
                        val isActive = selectedTagFilter.equals(tag, ignoreCase = true)
                        FilterChip(
                            selected = isActive,
                            onClick = {
                                StudioHaptics.tick(hapticView)
                                selectedTagFilter = if (isActive) null else tag
                            },
                            label = { Text(if (count > 0) "$tag ($count)" else tag, maxLines = 1, softWrap = false) },
                            modifier = Modifier.testTag("projects_tag_filter_${tag.lowercase()}")
                        )
                    }
                }
            }
        }

        if (filterTab == "EXPORTS") {
            if (filteredExports.isEmpty()) {
                EmptyProjectsPlaceholder(
                    title = if (searchQuery.isBlank()) "No exports yet" else "No matching exports",
                    subtitle = if (searchQuery.isBlank()) "Exported PNG, JPG, WebP, and MP4 files will appear here for quick sharing."
                    else "Try a different search term.",
                    actionLabel = if (searchQuery.isNotBlank()) "Clear Search" else null,
                    onAction = if (searchQuery.isNotBlank()) ({ searchQuery = "" }) else null
                )
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(filteredExports, key = { it.id }) { rec ->
                        Card(
                            onClick = { previewExportTarget = rec },
                            shape = RoundedCornerShape(14.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.testTag("export_card_${rec.id}")
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (!rec.mimeType.startsWith("video/") && File(rec.outputPath).exists()) {
                                        AsyncImage(
                                            model = File(rec.outputPath),
                                            contentDescription = rec.projectTitle,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    } else {
                                        Icon(
                                            imageVector = if (rec.mimeType.startsWith("video/")) Icons.Rounded.Movie else Icons.Rounded.Image,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.secondary
                                        )
                                    }
                                }
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(rec.projectTitle, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(
                                        "${rec.formatLabel} • ${rec.resolutionLabel} • ${formatFileSize(rec.fileSizeBytes)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(formatRelativeTime(rec.exportedAtMs), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                                }
                                IconButton(onClick = { onShareExport(rec) }) {
                                    Icon(Icons.Rounded.Share, contentDescription = "Share export", tint = ElectricViolet)
                                }
                                IconButton(onClick = { onDeleteExportRecord(rec.id) }) {
                                    Icon(Icons.Rounded.Delete, contentDescription = "Remove record", tint = StudioCoral)
                                }
                            }
                        }
                    }
                }
            }
        } else {
            if (filteredProjects.isEmpty()) {
                val hasActiveFilters = searchQuery.isNotBlank() || selectedTagFilter != null || filterTab != "ALL"
                EmptyProjectsPlaceholder(
                    title = if (searchQuery.isBlank()) "No projects here yet" else "No matching projects",
                    subtitle = if (searchQuery.isBlank()) "Create a meme or open a template to save projects locally with Room."
                    else "Try clearing your search or changing the filter.",
                    actionLabel = if (hasActiveFilters) (if (searchQuery.isNotBlank()) "Clear Search" else "Show All Projects") else null,
                    onAction = if (hasActiveFilters) ({
                        searchQuery = ""
                        selectedTagFilter = null
                        filterTab = "ALL"
                    }) else null
                )
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(filteredProjects, key = { it.id }) { proj ->
                        val isSelected = proj.id in selectedIds
                        val inMultiSelect = selectedIds.isNotEmpty()
                        val tagsForProj = projectTags[proj.id].orEmpty()
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = if (isSelected) ElectricViolet.copy(alpha = 0.22f)
                                else MaterialTheme.colorScheme.surfaceContainer
                            ),
                            border = BorderStroke(
                                width = if (isSelected) 2.dp else 1.dp,
                                color = if (isSelected) ElectricCyan else MaterialTheme.colorScheme.outlineVariant
                            ),
                            modifier = Modifier
                                .clip(RoundedCornerShape(16.dp))
                                .combinedClickable(
                                    onClick = {
                                        if (inMultiSelect) {
                                            StudioHaptics.tick(hapticView)
                                            selectedIds = if (isSelected) selectedIds - proj.id else selectedIds + proj.id
                                        } else {
                                            onOpenProject(proj)
                                        }
                                    },
                                    onLongClick = {
                                        StudioHaptics.snap(hapticView)
                                        selectedIds = if (isSelected) selectedIds - proj.id else selectedIds + proj.id
                                    }
                                )
                                .testTag("project_card_${proj.id}")
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(64.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (!proj.thumbnailPath.isNullOrBlank() && File(proj.thumbnailPath).exists()) {
                                        AsyncImage(
                                            model = File(proj.thumbnailPath),
                                            contentDescription = proj.title,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    } else {
                                        val icon = when (proj.type) {
                                            ProjectType.VIDEO -> Icons.Rounded.Movie
                                            ProjectType.COLLAGE -> Icons.Rounded.GridOn
                                            ProjectType.IMAGE -> Icons.Rounded.Image
                                        }
                                        val tint = when (proj.type) {
                                            ProjectType.VIDEO -> ElectricCyan
                                            ProjectType.COLLAGE -> StudioCoral
                                            ProjectType.IMAGE -> ElectricViolet
                                        }
                                        Icon(
                                            imageVector = icon,
                                            contentDescription = null,
                                            tint = tint
                                        )
                                    }
                                    if (isSelected) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .background(Color(0x99081224)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                Icons.Rounded.CheckCircle,
                                                contentDescription = "Selected",
                                                tint = MaterialTheme.colorScheme.secondary,
                                                modifier = Modifier.size(28.dp).clip(CircleShape)
                                            )
                                        }
                                    }
                                }
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Text(
                                            text = proj.title,
                                            style = MaterialTheme.typography.titleSmall,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f, fill = false)
                                        )
                                        if (proj.isAutosaved) {
                                            Surface(color = MaterialTheme.colorScheme.secondary.copy(alpha = 0.2f), shape = RoundedCornerShape(4.dp)) {
                                                Text("AUTO", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary, modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp))
                                            }
                                        }
                                    }
                                    Text(
                                        text = "${proj.type.label} • ${proj.widthPx}×${proj.heightPx}" +
                                            if (proj.type == ProjectType.VIDEO) " • ${formatTimeMs(proj.durationMs, false)}" else "",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = "Updated ${formatRelativeTime(proj.updatedAtMs)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    if (tagsForProj.isNotEmpty()) {
                                        Spacer(Modifier.height(4.dp))
                                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                                            tagsForProj.forEach { t ->
                                                Surface(
                                                    color = MaterialTheme.colorScheme.secondary.copy(alpha = 0.16f),
                                                    shape = RoundedCornerShape(6.dp)
                                                ) {
                                                    Text(
                                                        "#$t",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.secondary,
                                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                                if (!inMultiSelect) {
                                    IconButton(onClick = {
                                        StudioHaptics.tick(hapticView)
                                        onToggleFavorite(proj.id, proj.isFavorite)
                                    }) {
                                        AnimatedFavoriteIcon(
                                            isFavorite = proj.isFavorite,
                                            contentDescription = "Favorite",
                                            iconSize = 22.dp
                                        )
                                    }
                                    var showProjectMenu by remember(proj.id) { mutableStateOf(false) }
                                    Box {
                                        IconButton(
                                            onClick = {
                                                StudioHaptics.tick(hapticView)
                                                showProjectMenu = true
                                            },
                                            modifier = Modifier.testTag("project_more_btn_${proj.id}")
                                        ) {
                                            Icon(
                                                Icons.Rounded.MoreVert,
                                                contentDescription = "Project options",
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        DropdownMenu(
                                            expanded = showProjectMenu,
                                            onDismissRequest = { showProjectMenu = false }
                                        ) {
                                            DropdownMenuItem(
                                                text = { Text("Rename & Tags") },
                                                leadingIcon = { Icon(Icons.Rounded.Edit, contentDescription = null) },
                                                onClick = {
                                                    showProjectMenu = false
                                                    renameTarget = proj
                                                    renameText = proj.title
                                                    draftTags = projectTags[proj.id].orEmpty()
                                                    newTagInput = ""
                                                }
                                            )
                                            DropdownMenuItem(
                                                text = { Text("Duplicate") },
                                                leadingIcon = { Icon(Icons.Rounded.ContentCopy, contentDescription = null) },
                                                onClick = {
                                                    showProjectMenu = false
                                                    onDuplicateProject(proj.id)
                                                }
                                            )
                                            DropdownMenuItem(
                                                text = { Text("Delete", color = StudioCoral) },
                                                leadingIcon = { Icon(Icons.Rounded.Delete, contentDescription = null, tint = StudioCoral) },
                                                onClick = {
                                                    showProjectMenu = false
                                                    deleteTarget = proj
                                                }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (renameTarget != null) {
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            title = { Text("Rename & Tags") },
            text = {
                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.verticalScroll(rememberScrollState()).imePadding()
                ) {
                    OutlinedTextField(
                        value = renameText,
                        onValueChange = { renameText = it },
                        singleLine = true,
                        label = { Text("Project name") },
                        modifier = Modifier.fillMaxWidth().testTag("project_rename_input")
                    )
                    Text("Tags", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary)
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.horizontalScroll(rememberScrollState())
                    ) {
                        val combinedTags = (suggestedProjectTags + draftTags).distinctBy { it.lowercase() }
                        combinedTags.forEach { tag ->
                            val active = draftTags.any { it.equals(tag, ignoreCase = true) }
                            FilterChip(
                                selected = active,
                                onClick = {
                                    StudioHaptics.tick(hapticView)
                                    draftTags = if (active) {
                                        draftTags.filterNot { it.equals(tag, ignoreCase = true) }.toSet()
                                    } else {
                                        draftTags + tag
                                    }
                                },
                                label = { Text(tag, maxLines = 1, softWrap = false) }
                            )
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedTextField(
                            value = newTagInput,
                            onValueChange = { newTagInput = it.take(20) },
                            singleLine = true,
                            label = { Text("Add custom tag") },
                            modifier = Modifier.weight(1f).testTag("project_custom_tag_input")
                        )
                        IconButton(
                            onClick = {
                                val cleaned = newTagInput.trim()
                                if (cleaned.isNotEmpty() && draftTags.none { it.equals(cleaned, ignoreCase = true) }) {
                                    StudioHaptics.tick(hapticView)
                                    draftTags = draftTags + cleaned
                                    newTagInput = ""
                                }
                            },
                            modifier = Modifier.testTag("project_custom_tag_add_btn")
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = "Add tag", tint = ElectricCyan)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val target = renameTarget
                    if (target != null) {
                        StudioHaptics.confirm(hapticView)
                        val pendingTag = newTagInput.trim()
                        val finalTags = if (pendingTag.isNotEmpty() && draftTags.none { it.equals(pendingTag, ignoreCase = true) }) {
                            draftTags + pendingTag
                        } else draftTags
                        if (renameText.isNotBlank()) onRenameProject(target.id, renameText.trim())
                        onUpdateProjectTags(target.id, finalTags)
                    }
                    renameTarget = null
                }) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { renameTarget = null }) { Text("Cancel") }
            }
        )
    }

    if (showBatchDeleteConfirm && selectedIds.isNotEmpty()) {
        AlertDialog(
            onDismissRequest = { showBatchDeleteConfirm = false },
            title = { Text("Delete ${selectedIds.size} project(s)?") },
            text = { Text("This removes the selected local projects from your device.") },
            confirmButton = {
                TextButton(onClick = {
                    StudioHaptics.confirm(hapticView)
                    onBatchDeleteProjects(selectedIds)
                    selectedIds = emptySet()
                    showBatchDeleteConfirm = false
                }) { Text("Delete", color = StudioCoral) }
            },
            dismissButton = {
                TextButton(onClick = { showBatchDeleteConfirm = false }) { Text("Cancel") }
            }
        )
    }

    val pendingDelete = deleteTarget
    if (pendingDelete != null) {
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text("Delete \"${pendingDelete.title}\"?") },
            text = { Text("This permanently removes the local project from your device.") },
            confirmButton = {
                TextButton(onClick = {
                    StudioHaptics.confirm(hapticView)
                    onDeleteProject(pendingDelete.id)
                    deleteTarget = null
                }) { Text("Delete", color = StudioCoral) }
            },
            dismissButton = {
                TextButton(onClick = { deleteTarget = null }) { Text("Cancel") }
            }
        )
    }

    val expTarget = previewExportTarget
    if (expTarget != null) {
        val fileExists = File(expTarget.outputPath).exists()
        AlertDialog(
            onDismissRequest = { previewExportTarget = null },
            title = { Text(expTarget.projectTitle, maxLines = 1, overflow = TextOverflow.Ellipsis) },
            text = {
                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.verticalScroll(rememberScrollState())
                ) {
                    if (fileExists && !expTarget.mimeType.startsWith("video/")) {
                        AsyncImage(
                            model = File(expTarget.outputPath),
                            contentDescription = "Preview of ${expTarget.projectTitle}",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(260.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.surfaceContainerLowest)
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(160.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.surfaceContainerLowest),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(
                                    imageVector = if (expTarget.mimeType.startsWith("video/")) Icons.Rounded.Movie else Icons.Rounded.Image,
                                    contentDescription = null,
                                    tint = ElectricCyan,
                                    modifier = Modifier.size(44.dp)
                                )
                                Text(
                                    if (fileExists) "Tap Share to play or send" else "File was moved or removed",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                    Text(
                        "${expTarget.formatLabel} • ${expTarget.resolutionLabel} • ${formatFileSize(expTarget.fileSizeBytes)}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onShareExport(expTarget)
                        previewExportTarget = null
                    },
                    enabled = fileExists
                ) { Text("Share") }
            },
            dismissButton = {
                TextButton(onClick = { previewExportTarget = null }) { Text("Close") }
            }
        )
    }
}

@Composable
private fun EmptyProjectsPlaceholder(
    title: String,
    subtitle: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(32.dp)
        ) {
            Icon(Icons.Rounded.FolderOpen, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(48.dp))
            Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
            Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (actionLabel != null && onAction != null) {
                Spacer(Modifier.height(4.dp))
                OutlinedButton(onClick = onAction) {
                    Text(actionLabel)
                }
            }
        }
    }
}
