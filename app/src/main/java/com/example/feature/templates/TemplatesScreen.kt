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
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SearchOff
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.rendering.ImageRenderEngine
import com.example.domain.model.AppFont
import com.example.domain.model.MemeTemplate
import com.example.domain.model.TemplateCategory
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.StudioCoral
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Byte-sized LRU cache (16 MB max) so scrolling through all 64 templates stays fast without risking OOM. */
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
    val fontsKey = remember(fonts) { fonts.joinToString(",") { it.id }.hashCode() }
    val cacheKey = "${template.id}_${template.customDocumentJson?.hashCode() ?: 0}_${fontsKey}_${targetWidthPx}x$targetHeightPx"
    var previewBmp by remember(cacheKey) { mutableStateOf(TemplatePreviewCache.bitmaps.get(cacheKey)) }
    LaunchedEffect(cacheKey, renderEngine) {
        if (previewBmp == null && renderEngine != null) {
            val rendered = withContext(Dispatchers.Default) {
                runCatching {
                    val doc = template.buildDocument()
                    renderEngine.renderDocumentToBitmap(
                        document = doc,
                        targetWidthPx = targetWidthPx,
                        targetHeightPx = targetHeightPx,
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

    Box(
        modifier = modifier.background(
            Brush.linearGradient(
                listOf(Color(template.primaryBgHex), Color(template.secondaryBgHex))
            )
        )
    ) {
        val bmp = previewBmp
        if (bmp != null && !bmp.isRecycled) {
            Image(
                bitmap = bmp.asImageBitmap(),
                contentDescription = template.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            if (template.panelColors.size >= 2) {
                Column(modifier = Modifier.fillMaxSize()) {
                    template.panelColors.forEach { hex ->
                        Box(modifier = Modifier.weight(1f).fillMaxWidth().background(Color(hex)))
                    }
                }
            }
            Box(modifier = Modifier.fillMaxSize().padding(10.dp), contentAlignment = Alignment.Center) {
                Text(
                    text = template.title.uppercase(),
                    style = MaterialTheme.typography.labelMedium,
                    color = Color.White,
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
                if (level >= android.content.ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN ||
                    level == android.content.ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW
                ) {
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

    val filtered = remember(templates, searchQuery, selectedCategory, filterMode, languageFilter, favoriteIds, recentIds) {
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
            val q = searchQuery.trim().lowercase()
            val matchQ = q.isEmpty() ||
                tpl.title.lowercase().contains(q) ||
                tpl.category.label.lowercase().contains(q) ||
                tpl.tags.any { it.lowercase().contains(q) } ||
                tpl.languageHint.lowercase().contains(q)
            matchCat && matchLang && matchQ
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
                placeholder = { Text("Search Telugu, Hindi, office, cricket...") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = "Search") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().testTag("templates_search_input")
            )
        }

        // Category & Quick Filter Chips
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChip(
                selected = filterMode == "ALL" && selectedCategory == null && languageFilter == "ALL",
                onClick = { filterMode = "ALL"; selectedCategory = null; languageFilter = "ALL" },
                label = { Text("All (${templates.size})") }
            )
            listOf("EN" to "EN", "TE" to "TE (తెలుగు)", "HI" to "HI (हिंदी)").forEach { (code, label) ->
                FilterChip(
                    selected = languageFilter == code,
                    onClick = { languageFilter = if (languageFilter == code) "ALL" else code },
                    label = { Text(label) },
                    modifier = Modifier.testTag("templates_lang_$code")
                )
            }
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
            TemplateCategory.entries.forEach { cat ->
                FilterChip(
                    selected = selectedCategory == cat,
                    onClick = {
                        filterMode = "ALL"
                        selectedCategory = if (selectedCategory == cat) null else cat
                    },
                    label = { Text(cat.label) }
                )
            }
        }

        Spacer(Modifier.height(8.dp))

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
                    Button(onClick = { searchQuery = ""; selectedCategory = null; filterMode = "ALL"; languageFilter = "ALL" }) {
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
                    .aspectRatio(4f / 3f)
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
                        color = ElectricCyan,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }

                IconButton(
                    onClick = onToggleFavorite,
                    modifier = Modifier.align(Alignment.TopEnd)
                ) {
                    Surface(color = Color(0x99000000), shape = CircleShape) {
                        Icon(
                            imageVector = if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                            contentDescription = "Favorite template",
                            tint = if (isFavorite) StudioCoral else Color.White,
                            modifier = Modifier.padding(5.dp).size(18.dp)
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
