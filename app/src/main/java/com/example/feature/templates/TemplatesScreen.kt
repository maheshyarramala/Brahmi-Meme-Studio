package com.example.feature.templates

import android.graphics.Bitmap
import android.util.LruCache
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import com.example.ui.components.AnimatedFavoriteIcon
import com.example.ui.components.StudioHaptics
import com.example.ui.components.horizontalScrollFade
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.common.CanvasPresets
import com.example.core.rendering.ImageRenderEngine
import com.example.domain.model.AppFont
import com.example.domain.model.MemeTemplate
import com.example.domain.model.TemplateCategory
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.StudioCoral
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Byte-sized LRU cache (16 MB max) so scrolling through all 71 templates stays fast without risking OOM. */
internal object TemplatePreviewCache {
    private const val MAX_CACHE_BYTES = 16 * 1024 * 1024
    val bitmaps = object : LruCache<String, Bitmap>(MAX_CACHE_BYTES) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount.coerceAtLeast(1)
    }
}

/** Shared miniature preview renderer for both TemplatesScreen and HomeScreen Favorite Templates. */
@Composable
fun TemplatePreviewSurface(
    template: MemeTemplate,
    renderEngine: ImageRenderEngine?,
    fonts: List<AppFont>,
    modifier: Modifier = Modifier,
    targetWidthPx: Int = 320,
    targetHeightPx: Int = 240
) {
    val preset = remember(template.canvasPresetId) { CanvasPresets.byId(template.canvasPresetId) }
    val renderSize = remember(preset.id, targetWidthPx, targetHeightPx) {
        val maxSide = maxOf(targetWidthPx, targetHeightPx).coerceIn(160, 480)
        if (preset.widthPx >= preset.heightPx) {
            val h = (maxSide * preset.heightPx.toFloat() / preset.widthPx.coerceAtLeast(1)).toInt().coerceAtLeast(96)
            maxSide to h
        } else {
            val w = (maxSide * preset.widthPx.toFloat() / preset.heightPx.coerceAtLeast(1)).toInt().coerceAtLeast(96)
            w to maxSide
        }
    }
    val renderW = renderSize.first
    val renderH = renderSize.second
    val fontsKey = remember(fonts) { fonts.joinToString(",") { it.id }.hashCode() }
    val cacheKey = "${template.id}_${template.customDocumentJson?.hashCode() ?: 0}_${fontsKey}_${renderW}x$renderH"
    var previewBmp by remember(cacheKey) { mutableStateOf(TemplatePreviewCache.bitmaps.get(cacheKey)) }
    LaunchedEffect(cacheKey, renderEngine) {
        if (previewBmp == null && renderEngine != null) {
            val rendered = withContext(Dispatchers.Default) {
                runCatching {
                    val doc = template.buildDocument()
                    renderEngine.renderDocumentToBitmap(
                        document = doc,
                        targetWidthPx = renderW,
                        targetHeightPx = renderH,
                        customFonts = fonts,
                        selectedLayerId = null,
                        drawSafeArea = false
                    )
                }.getOrNull()
            }
            if (rendered != null) {
                TemplatePreviewCache.bitmaps.put(cacheKey, rendered)
                previewBmp = rendered
            }
        }
    }

    val isNonSquare = preset.widthPx != preset.heightPx
    val fallbackBgColor = MaterialTheme.colorScheme.surfaceContainer
    val fallbackBgColorHigh = MaterialTheme.colorScheme.surfaceContainerHigh
    Box(
        modifier = modifier.background(
            if (isNonSquare) {
                Brush.linearGradient(listOf(fallbackBgColor, fallbackBgColorHigh))
            } else {
                Brush.linearGradient(listOf(Color(template.primaryBgHex), Color(template.secondaryBgHex)))
            }
        ),
        contentAlignment = Alignment.Center
    ) {
        val bmp = previewBmp
        if (bmp != null && !bmp.isRecycled) {
            Image(
                bitmap = bmp.asImageBitmap(),
                contentDescription = template.title,
                contentScale = if (isNonSquare) ContentScale.Fit else ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            val hasPanelColors = template.panelColors.size >= 2
            if (hasPanelColors) {
                Column(modifier = Modifier.fillMaxSize()) {
                    template.panelColors.forEach { hex ->
                        Box(modifier = Modifier.weight(1f).fillMaxWidth().background(Color(hex)))
                    }
                }
            }
            val labelColor = if (isNonSquare && !hasPanelColors) {
                MaterialTheme.colorScheme.onSurface
            } else {
                val sampleHex = if (hasPanelColors) template.panelColors.first().toInt() else template.primaryBgHex.toInt()
                val lum = 0.299 * ((sampleHex shr 16) and 0xFF) +
                    0.587 * ((sampleHex shr 8) and 0xFF) +
                    0.114 * (sampleHex and 0xFF)
                if (lum > 150.0) Color(0xFF111520) else Color.White
            }
            Box(modifier = Modifier.fillMaxSize().padding(10.dp), contentAlignment = Alignment.Center) {
                Text(
                    text = template.title.uppercase(),
                    style = MaterialTheme.typography.labelMedium,
                    color = labelColor,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun TemplatesScreen(
    templates: List<MemeTemplate>,
    favoriteIds: Set<String>,
    recentIds: List<String> = emptyList(),
    renderEngine: ImageRenderEngine? = null,
    fonts: List<AppFont> = emptyList(),
    onToggleFavorite: (String) -> Unit,
    onSelectTemplate: (MemeTemplate) -> Unit,
    onDeleteUserTemplate: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    androidx.compose.runtime.DisposableEffect(context) {
        val callback = object : android.content.ComponentCallbacks2 {
            override fun onConfigurationChanged(newConfig: android.content.res.Configuration) {}
            @Deprecated("Deprecated in Java")
            override fun onLowMemory() {
                TemplatePreviewCache.bitmaps.evictAll()
            }
            override fun onTrimMemory(level: Int) {
                if (level >= android.content.ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN) {
                    TemplatePreviewCache.bitmaps.evictAll()
                }
            }
        }
        context.applicationContext.registerComponentCallbacks(callback)
        onDispose { context.applicationContext.unregisterComponentCallbacks(callback) }
    }

    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf<TemplateCategory?>(null) }
    var filterMode by remember { mutableStateOf("ALL") } // ALL, FAV, RECENT, CUSTOM
    var languageFilter by remember { mutableStateOf("ALL") } // ALL, EN, TE, HI
    var aspectFilter by remember { mutableStateOf("ALL") } // ALL, 1:1, 4:5, 9:16, 16:9
    val hapticView = LocalView.current

    val filtered = remember(templates, searchQuery, selectedCategory, filterMode, languageFilter, aspectFilter, favoriteIds, recentIds) {
        val base = when (filterMode) {
            "FAV" -> templates.filter { it.id in favoriteIds }
            "RECENT" -> recentIds.mapNotNull { id -> templates.find { it.id == id } }
            "CUSTOM" -> templates.filter { it.isUserTemplate }
            else -> templates
        }
        base.filter { tpl ->
            val matchCat = selectedCategory == null || tpl.category == selectedCategory
            val matchLang = languageFilter == "ALL" ||
                tpl.languageHint.equals(languageFilter, ignoreCase = true) ||
                tpl.tags.any { it.equals(languageFilter, ignoreCase = true) }
            val preset = CanvasPresets.byId(tpl.canvasPresetId)
            val ratio = preset.widthPx.toFloat() / preset.heightPx.coerceAtLeast(1)
            val matchAspect = when (aspectFilter) {
                "1:1" -> ratio in 0.92f..1.08f
                "4:5" -> ratio in 0.72f..0.88f
                "9:16" -> ratio < 0.68f
                "16:9" -> ratio > 1.45f
                else -> true
            }
            val q = searchQuery.trim().lowercase()
            val matchQ = q.isEmpty() ||
                tpl.title.lowercase().contains(q) ||
                tpl.category.label.lowercase().contains(q) ||
                tpl.tags.any { it.lowercase().contains(q) } ||
                tpl.languageHint.lowercase().contains(q)
            matchCat && matchLang && matchAspect && matchQ
        }
    }

    val customCount = remember(templates) { templates.count { it.isUserTemplate } }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp)) {
            Text(
                text = "Template Library",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground
            )
            Text(
                text = "${filtered.size} of ${templates.size} editable multi-layer templates",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search creator styles, Telugu, grid, header...") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = "Search") },
                trailingIcon = if (searchQuery.isNotEmpty()) {
                    {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Clear search")
                        }
                    }
                } else null,
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().testTag("templates_search_input")
            )
        }

        // Row 1: Collections, Quick Actions & Aspect Ratios
        val bgFade = MaterialTheme.colorScheme.background
        val viewsScroll = rememberScrollState()
        val facetsScroll = rememberScrollState()
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScrollFade(viewsScroll, bgFade)
                .horizontalScroll(viewsScroll)
                .padding(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChip(
                selected = filterMode == "ALL" && selectedCategory == null && languageFilter == "ALL" && aspectFilter == "ALL",
                onClick = { filterMode = "ALL"; selectedCategory = null; languageFilter = "ALL"; aspectFilter = "ALL" },
                label = { Text("All (${templates.size})") }
            )
            FilterChip(
                selected = false,
                onClick = {
                    val pool = if (filtered.isNotEmpty()) filtered else templates
                    if (pool.isNotEmpty()) {
                        StudioHaptics.tick(hapticView)
                        onSelectTemplate(pool.random())
                    }
                },
                leadingIcon = { Icon(Icons.Rounded.Shuffle, contentDescription = null, modifier = Modifier.size(16.dp)) },
                label = { Text("Surprise Me") },
                modifier = Modifier.testTag("templates_surprise_btn")
            )
            FilterChip(
                selected = filterMode == "FAV",
                onClick = { filterMode = if (filterMode == "FAV") "ALL" else "FAV" },
                leadingIcon = { Icon(Icons.Rounded.Favorite, contentDescription = null, modifier = Modifier.size(16.dp)) },
                label = { Text("Favorites (${favoriteIds.size})") }
            )
            FilterChip(
                selected = filterMode == "RECENT",
                onClick = { filterMode = if (filterMode == "RECENT") "ALL" else "RECENT" },
                leadingIcon = { Icon(Icons.Rounded.History, contentDescription = null, modifier = Modifier.size(16.dp)) },
                label = { Text("Recent (${recentIds.size})") }
            )
            FilterChip(
                selected = filterMode == "CUSTOM",
                onClick = { filterMode = if (filterMode == "CUSTOM") "ALL" else "CUSTOM" },
                leadingIcon = { Icon(Icons.Rounded.Bookmark, contentDescription = null, modifier = Modifier.size(16.dp)) },
                label = { Text("My Saved ($customCount)") }
            )
            listOf("1:1", "4:5", "9:16", "16:9").forEach { aspect ->
                FilterChip(
                    selected = aspectFilter == aspect,
                    onClick = {
                        StudioHaptics.tick(hapticView)
                        aspectFilter = if (aspectFilter == aspect) "ALL" else aspect
                    },
                    label = { Text(aspect) },
                    modifier = Modifier.testTag("templates_aspect_${aspect.replace(":", "x")}")
                )
            }
        }

        // Row 2: Languages & Categories
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScrollFade(facetsScroll, bgFade)
                .horizontalScroll(facetsScroll)
                .padding(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf("EN" to "EN", "TE" to "TE (తెలుగు)", "HI" to "HI (हिंदी)").forEach { (code, label) ->
                FilterChip(
                    selected = languageFilter == code,
                    onClick = { languageFilter = if (languageFilter == code) "ALL" else code },
                    label = { Text(label) },
                    modifier = Modifier.testTag("templates_lang_$code")
                )
            }
            TemplateCategory.entries.forEach { cat ->
                FilterChip(
                    selected = selectedCategory == cat,
                    onClick = {
                        filterMode = "ALL"
                        selectedCategory = if (selectedCategory == cat) null else cat
                    },
                    label = { Text(cat.label) },
                    modifier = Modifier.testTag("templates_category_${cat.name}")
                )
            }
        }

        Spacer(Modifier.height(6.dp))

        if (filtered.isEmpty()) {
            Box(
                modifier = Modifier.fillMaxSize().padding(32.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Icon(Icons.Rounded.SearchOff, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(44.dp))
                    Text("No templates match this filter", style = MaterialTheme.typography.titleMedium)
                    Text(
                        if (filterMode == "CUSTOM") "Save any layout from the Image Meme Editor to see it here."
                        else if (filterMode == "RECENT") "Open a template to add it to your recently used list."
                        else if (filterMode == "FAV") "Tap the heart icon on any template to favorite it."
                        else "Try clearing your search, language, or category filter.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                    Button(onClick = { searchQuery = ""; selectedCategory = null; filterMode = "ALL"; languageFilter = "ALL"; aspectFilter = "ALL" }) {
                        Text("Show All Templates")
                    }
                }
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 158.dp),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(filtered, key = { it.id }) { tpl ->
                    val isFav = tpl.id in favoriteIds
                    TemplateGridCard(
                        template = tpl,
                        isFavorite = isFav,
                        renderEngine = renderEngine,
                        fonts = fonts,
                        onToggleFavorite = { onToggleFavorite(tpl.id) },
                        onClick = { onSelectTemplate(tpl) },
                        onDelete = if (tpl.isUserTemplate) { { onDeleteUserTemplate(tpl.id) } } else null
                    )
                }
            }
        }
    }
}

@Composable
private fun TemplateGridCard(
    template: MemeTemplate,
    isFavorite: Boolean,
    renderEngine: ImageRenderEngine?,
    fonts: List<AppFont>,
    onToggleFavorite: () -> Unit,
    onClick: () -> Unit,
    onDelete: (() -> Unit)?
) {
    Card(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.testTag("template_card_${template.id}")
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1f)
            ) {
                TemplatePreviewSurface(
                    template = template,
                    renderEngine = renderEngine,
                    fonts = fonts,
                    modifier = Modifier.fillMaxSize()
                )

                // Language / Saved badge
                Surface(
                    color = Color(0xBB0A0D16),
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier.align(Alignment.TopStart).padding(8.dp)
                ) {
                    Text(
                        text = if (template.isUserTemplate) "SAVED" else template.languageHint,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }

                val favHapticView = androidx.compose.ui.platform.LocalView.current
                IconButton(
                    onClick = {
                        StudioHaptics.tick(favHapticView)
                        onToggleFavorite()
                    },
                    modifier = Modifier.align(Alignment.TopEnd)
                ) {
                    Surface(color = Color(0x99000000), shape = CircleShape) {
                        AnimatedFavoriteIcon(
                            isFavorite = isFavorite,
                            contentDescription = "Favorite template",
                            inactiveTint = Color.White,
                            iconSize = 18.dp,
                            modifier = Modifier.padding(5.dp)
                        )
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = template.title,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = template.category.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (onDelete != null) {
                    IconButton(onClick = onDelete) {
                        Icon(Icons.Rounded.Delete, contentDescription = "Delete template", tint = StudioCoral, modifier = Modifier.size(18.dp))
                    }
                }
            }
        }
    }
}
