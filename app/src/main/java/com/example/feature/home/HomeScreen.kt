package com.example.feature.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.FontDownload
import androidx.compose.material.icons.rounded.GridOn
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.MovieCreation
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.core.common.CanvasPreset
import com.example.core.common.CanvasPresets
import com.example.core.common.formatRelativeTime
import com.example.core.common.formatTimeMs
import com.example.core.rendering.ImageRenderEngine
import com.example.domain.model.AppFont
import com.example.domain.model.MemeTemplate
import com.example.domain.model.ProjectSummary
import com.example.domain.model.ProjectType
import com.example.feature.templates.TemplatePreviewSurface
import com.example.ui.components.StudioHaptics
import com.example.ui.components.horizontalScrollFade
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.ElectricViolet
import com.example.ui.theme.StudioCoral
import com.example.ui.theme.StudioEmerald
import java.io.File

@Composable
fun HomeScreen(
    recentProjects: List<ProjectSummary>,
    favoriteTemplates: List<MemeTemplate>,
    autosavedProject: ProjectSummary?,
    templateCount: Int = 64,
    renderEngine: ImageRenderEngine? = null,
    fonts: List<AppFont> = emptyList(),
    onCreateImageMeme: (CanvasPreset) -> Unit,
    onCreateVideoMeme: (CanvasPreset) -> Unit,
    onOpenCollageMaker: () -> Unit = {},
    onOpenCutoutStudio: () -> Unit = {},
    onOpenMemeFormats: () -> Unit = {},
    onOpenTemplates: () -> Unit,
    onOpenTemplate: (MemeTemplate) -> Unit,
    onOpenProject: (ProjectSummary) -> Unit,
    onOpenProjects: () -> Unit,
    onOpenFontStudio: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.TopCenter
    ) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .widthIn(max = 840.dp),
        contentPadding = PaddingValues(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        // Top Brand Header
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    val logoPreview = if (LocalInspectionMode.current) {
                        painterResource(R.drawable.ic_brahmi_studio_fg)
                    } else null
                    AsyncImage(
                        model = R.drawable.ic_brahmi_studio_fg,
                        contentDescription = "Brahmi Meme Studio Logo",
                        placeholder = logoPreview,
                        error = logoPreview,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(46.dp)
                            .clip(RoundedCornerShape(12.dp))
                    )
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text(
                            text = "Brahmi Meme Studio",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = "100% Offline • No Watermark",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }
                }
                IconButton(
                    onClick = onOpenSettings,
                    modifier = Modifier.testTag("home_settings_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Settings,
                        contentDescription = "Settings",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Hero Banner with Generated Studio Artwork
        item {
            val previewPainter = if (LocalInspectionMode.current) {
                painterResource(R.drawable.img_home_hero)
            } else null

            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .heightIn(min = 190.dp),
                shape = RoundedCornerShape(22.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 190.dp)
                ) {
                    AsyncImage(
                        model = R.drawable.img_home_hero,
                        contentDescription = "Creative editing studio banner",
                        placeholder = previewPainter,
                        error = previewPainter,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.matchParentSize()
                    )
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .background(
                                Brush.horizontalGradient(
                                    colors = listOf(
                                        Color(0xEE080B14),
                                        Color(0xC20B0F1D),
                                        Color(0x330B0F1D)
                                    )
                                )
                            )
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 190.dp)
                            .padding(20.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.fillMaxWidth(0.76f)) {
                            Surface(
                                color = ElectricViolet.copy(alpha = 0.28f),
                                shape = RoundedCornerShape(50),
                                border = BorderStroke(1.dp, ElectricViolet.copy(alpha = 0.6f))
                            ) {
                                Text(
                                    text = "IMAGE + MULTI-TRACK VIDEO",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color(0xFFE7E2FF),
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                            Spacer(Modifier.height(10.dp))
                            Text(
                                text = "Create viral memes\non your device.",
                                style = MaterialTheme.typography.headlineMedium,
                                color = Color.White,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(
                                onClick = { onCreateImageMeme(CanvasPresets.INSTAGRAM_SQUARE) },
                                colors = ButtonDefaults.buttonColors(containerColor = ElectricViolet),
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                                modifier = Modifier.testTag("home_create_image_btn")
                            ) {
                                Icon(Icons.Rounded.Image, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Image Meme", style = MaterialTheme.typography.labelLarge)
                            }
                            Button(
                                onClick = { onCreateVideoMeme(CanvasPresets.INSTAGRAM_REELS) },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = ElectricCyan,
                                    contentColor = Color(0xFF06161F)
                                ),
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                                modifier = Modifier.testTag("home_create_video_btn")
                            ) {
                                Icon(Icons.Rounded.MovieCreation, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Video Meme", style = MaterialTheme.typography.labelLarge)
                            }
                        }
                    }
                }
            }
        }

        // Recovery Banner for Autosaved Project
        if (autosavedProject != null) {
            item {
                Surface(
                    onClick = { onOpenProject(autosavedProject) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                        .testTag("home_recover_autosave_card"),
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    border = BorderStroke(1.dp, StudioEmerald.copy(alpha = 0.5f))
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(StudioEmerald.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Rounded.Restore, contentDescription = null, tint = StudioEmerald)
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Resume autosaved session",
                                style = MaterialTheme.typography.labelLarge,
                                color = StudioEmerald
                            )
                            Text(
                                text = "${autosavedProject.title} • ${formatRelativeTime(autosavedProject.updatedAtMs)}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Icon(
                            Icons.AutoMirrored.Rounded.ArrowForward,
                            contentDescription = "Resume",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // Quick Tools Grid (Templates, Collage Maker, Font Studio, Projects)
        item {
            Column(
                modifier = Modifier.padding(horizontal = 20.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Creative Workspace",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    WorkspaceTile(
                        title = "Templates",
                        subtitle = "$templateCount editable",
                        icon = Icons.Rounded.GridView,
                        accent = ElectricViolet,
                        onClick = onOpenTemplates,
                        modifier = Modifier.weight(1f).testTag("home_templates_tile")
                    )
                    WorkspaceTile(
                        title = "Collage Maker",
                        subtitle = "Grids & Scrapbook",
                        icon = Icons.Rounded.GridOn,
                        accent = StudioCoral,
                        onClick = onOpenCollageMaker,
                        modifier = Modifier.weight(1f).testTag("home_collage_tile")
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    WorkspaceTile(
                        title = "Font Studio",
                        subtitle = "EN • TE • HI",
                        icon = Icons.Rounded.FontDownload,
                        accent = ElectricCyan,
                        onClick = onOpenFontStudio,
                        modifier = Modifier.weight(1f).testTag("home_fonts_tile")
                    )
                    WorkspaceTile(
                        title = "My Projects",
                        subtitle = "${recentProjects.size} saved locally",
                        icon = Icons.Rounded.Folder,
                        accent = StudioEmerald,
                        onClick = onOpenProjects,
                        modifier = Modifier.weight(1f).testTag("home_projects_tile")
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    WorkspaceTile(
                        title = "Cutout Studio",
                        subtitle = "BG Eraser & Stickers",
                        icon = Icons.Rounded.ContentCut,
                        accent = ElectricCyan,
                        onClick = onOpenCutoutStudio,
                        modifier = Modifier.weight(1f).testTag("home_cutout_tile")
                    )
                    WorkspaceTile(
                        title = "Meme Formats",
                        subtitle = "Chat • News • Tweet",
                        icon = Icons.AutoMirrored.Rounded.Chat,
                        accent = StudioCoral,
                        onClick = onOpenMemeFormats,
                        modifier = Modifier.weight(1f).testTag("home_meme_formats_tile")
                    )
                }
                Surface(
                    onClick = onOpenCutoutStudio,
                    shape = RoundedCornerShape(14.dp),
                    color = StudioEmerald.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, StudioEmerald.copy(alpha = 0.55f)),
                    modifier = Modifier.fillMaxWidth().testTag("home_wa_sticker_shortcut")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(Icons.Rounded.ContentCut, contentDescription = null, tint = StudioEmerald, modifier = Modifier.size(20.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("WA Sticker (1-Tap)", style = MaterialTheme.typography.titleSmall, color = StudioEmerald, fontWeight = FontWeight.Bold)
                            Text("Cut out any photo & share 512×512 WebP sticker", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = "Open WA Sticker", tint = StudioEmerald, modifier = Modifier.size(18.dp))
                    }
                }
            }
        }

        // Social Media Canvas Sizes Quick Strip
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Start with Social Canvas",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.padding(horizontal = 20.dp)
                )
                val presetScroll = rememberScrollState()
                val bgFade = MaterialTheme.colorScheme.background
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScrollFade(presetScroll, bgFade)
                        .horizontalScroll(presetScroll)
                        .padding(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    val hapticView = LocalView.current
                    CanvasPresets.all.forEach { preset ->
                        Surface(
                            onClick = {
                                StudioHaptics.tick(hapticView)
                                if (preset.heightPx > preset.widthPx && preset.id != "ig_portrait") {
                                    onCreateVideoMeme(preset)
                                } else {
                                    onCreateImageMeme(preset)
                                }
                            },
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.testTag("home_preset_${preset.id}")
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = preset.shortLabel,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.secondary,
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = preset.platform,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "${preset.widthPx}×${preset.heightPx}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }

        // Favorite Templates Section
        if (favoriteTemplates.isNotEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Favorite, contentDescription = null, tint = StudioCoral, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "Favorite Templates",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                        }
                        Text(
                            text = "See all",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.clickable { onOpenTemplates() }.padding(8.dp)
                        )
                    }
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(favoriteTemplates, key = { it.id }) { tpl ->
                            MiniTemplateCard(
                                template = tpl,
                                renderEngine = renderEngine,
                                fonts = fonts,
                                onClick = { onOpenTemplate(tpl) }
                            )
                        }
                    }
                }
            }
        }

        // Recent Projects
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Recent Projects",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    if (recentProjects.isNotEmpty()) {
                        Text(
                            text = "Manage",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.clickable { onOpenProjects() }.padding(8.dp)
                        )
                    }
                }

                if (recentProjects.isEmpty()) {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Dashboard,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(34.dp)
                            )
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = "Your studio is ready",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "Create an Image, Video, or Collage, or tap any of the $templateCount editable templates to begin.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                } else {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(recentProjects.take(10), key = { it.id }) { proj ->
                            RecentProjectCard(project = proj, onClick = { onOpenProject(proj) })
                        }
                    }
                }
            }
        }
    }
    }
}

@Composable
private fun WorkspaceTile(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(accent.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(22.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun MiniTemplateCard(
    template: MemeTemplate,
    renderEngine: ImageRenderEngine?,
    fonts: List<AppFont>,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        modifier = Modifier.width(142.dp),
        shape = RoundedCornerShape(14.dp),
        color = Color(template.primaryBgHex),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(92.dp)
            ) {
                TemplatePreviewSurface(
                    template = template,
                    renderEngine = renderEngine,
                    fonts = fonts,
                    targetWidthPx = 284,
                    targetHeightPx = 184,
                    modifier = Modifier.fillMaxSize()
                )
                Surface(
                    color = Color(0xBB0A0D16),
                    shape = RoundedCornerShape(5.dp),
                    modifier = Modifier.align(Alignment.TopStart).padding(6.dp)
                ) {
                    Text(
                        text = template.languageHint,
                        style = MaterialTheme.typography.labelSmall,
                        color = ElectricCyan,
                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                    )
                }
            }
            Text(
                text = template.title,
                style = MaterialTheme.typography.labelLarge,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .background(Color(0xCC0D111D))
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 8.dp)
            )
        }
    }
}

@Composable
private fun RecentProjectCard(project: ProjectSummary, onClick: () -> Unit) {
    Card(
        onClick = onClick,
        modifier = Modifier.width(156.dp),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(4f / 3f)
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                contentAlignment = Alignment.Center
            ) {
                if (!project.thumbnailPath.isNullOrBlank() && File(project.thumbnailPath).exists()) {
                    AsyncImage(
                        model = File(project.thumbnailPath),
                        contentDescription = project.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    val icon = when (project.type) {
                        ProjectType.VIDEO -> Icons.Rounded.PlayArrow
                        ProjectType.COLLAGE -> Icons.Rounded.GridOn
                        ProjectType.IMAGE -> Icons.Rounded.Image
                    }
                    val tint = when (project.type) {
                        ProjectType.VIDEO -> MaterialTheme.colorScheme.secondary
                        ProjectType.COLLAGE -> StudioCoral
                        ProjectType.IMAGE -> ElectricViolet
                    }
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = tint,
                        modifier = Modifier.size(34.dp)
                    )
                }
                Surface(
                    color = Color(0xBB090C14),
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp)
                ) {
                    val badge = when (project.type) {
                        ProjectType.VIDEO -> formatTimeMs(project.durationMs, false)
                        ProjectType.COLLAGE -> "COL"
                        ProjectType.IMAGE -> "IMG"
                    }
                    Text(
                        text = badge,
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }
            Column(modifier = Modifier.padding(10.dp)) {
                Text(
                    text = project.title,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = formatRelativeTime(project.updatedAtMs),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
