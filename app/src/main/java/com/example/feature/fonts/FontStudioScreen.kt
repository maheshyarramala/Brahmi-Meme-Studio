package com.example.feature.fonts

import android.graphics.Typeface
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.typography.FontCatalog
import com.example.domain.model.AppFont
import com.example.domain.model.FontCategory
import com.example.domain.model.FontScript
import com.example.ui.components.AnimatedFavoriteIcon
import com.example.ui.components.StudioHaptics
import com.example.ui.components.horizontalScrollFade
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.ElectricViolet
import com.example.ui.theme.StudioCoral
import java.io.File

@Composable
fun FontStudioScreen(
    fonts: List<AppFont>,
    favoriteFontIds: Set<String>,
    recentFontIds: List<String>,
    onToggleFavorite: (String) -> Unit,
    onSelectFont: (AppFont) -> Unit,
    onImportCustomFontUri: (android.net.Uri) -> Unit,
    onDeleteCustomFont: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var search by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf<FontCategory?>(null) }
    var previewScript by remember { mutableStateOf(FontScript.ENGLISH) }
    var previewText by remember { mutableStateOf(FontScript.ENGLISH.sampleText) }
    var filterTab by remember { mutableStateOf("ALL") } // ALL, FAV, RECENT
    var previewBold by remember { mutableStateOf(true) }
    var previewItalic by remember { mutableStateOf(false) }
    var previewStroke by remember { mutableStateOf(false) }
    var previewShadow by remember { mutableStateOf(false) }

    val fontPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) onImportCustomFontUri(uri)
    }

    val filtered = remember(fonts, search, selectedCategory, filterTab, favoriteFontIds, recentFontIds) {
        fonts.filter { f ->
            val tabOk = when (filterTab) {
                "FAV" -> f.id in favoriteFontIds
                "RECENT" -> f.id in recentFontIds
                else -> true
            }
            val catOk = selectedCategory == null || f.category == selectedCategory
            val q = search.trim().lowercase()
            val qOk = q.isEmpty() ||
                f.displayName.lowercase().contains(q) ||
                f.category.label.lowercase().contains(q) ||
                f.scripts.any { it.label.lowercase().contains(q) }
            tabOk && catOk && qOk
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(modifier = Modifier.fillMaxWidth().widthIn(max = 760.dp).weight(1f)) {
        Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Font Studio", style = MaterialTheme.typography.headlineMedium)
                    Text(
                        "${fonts.size} fonts • English, Telugu & Hindi ready",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Button(
                    onClick = { fontPicker.launch(arrayOf("*/*")) },
                    colors = ButtonDefaults.buttonColors(containerColor = ElectricViolet),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.testTag("font_import_ttf_btn")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("TTF/OTF")
                }
            }

            // Live Preview Script Switcher & Editable Preview Box
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FontScript.entries.forEach { script ->
                    FilterChip(
                        selected = previewScript == script,
                        onClick = {
                            previewScript = script
                            previewText = script.sampleText
                        },
                        label = { Text(script.label) }
                    )
                }
            }

            OutlinedTextField(
                value = previewText,
                onValueChange = { previewText = it },
                label = { Text("Live comparison punchline (applies to every font)") },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth().testTag("font_preview_input")
            )

            val toggleScroll = rememberScrollState()
            val bgFade = MaterialTheme.colorScheme.background
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScrollFade(toggleScroll, bgFade)
                    .horizontalScroll(toggleScroll),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val hapticView = LocalView.current
                FilterChip(
                    selected = previewBold,
                    onClick = { StudioHaptics.tick(hapticView); previewBold = !previewBold },
                    label = { Text("Bold", fontWeight = FontWeight.Bold) },
                    modifier = Modifier.testTag("font_toggle_bold")
                )
                FilterChip(
                    selected = previewItalic,
                    onClick = { StudioHaptics.tick(hapticView); previewItalic = !previewItalic },
                    label = { Text("Italic", fontStyle = FontStyle.Italic) },
                    modifier = Modifier.testTag("font_toggle_italic")
                )
                FilterChip(
                    selected = previewStroke,
                    onClick = { StudioHaptics.tick(hapticView); previewStroke = !previewStroke },
                    label = { Text("Stroke") },
                    modifier = Modifier.testTag("font_toggle_stroke")
                )
                FilterChip(
                    selected = previewShadow,
                    onClick = { StudioHaptics.tick(hapticView); previewShadow = !previewShadow },
                    label = { Text("Shadow") },
                    modifier = Modifier.testTag("font_toggle_shadow")
                )
            }

            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                placeholder = { Text("Search Anton, Telugu, Hindi, Serif...") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                trailingIcon = if (search.isNotEmpty()) {
                    {
                        IconButton(onClick = { search = "" }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Clear search")
                        }
                    }
                } else null,
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth().testTag("font_search_input")
            )
        }

        val catScroll = rememberScrollState()
        val catBgFade = MaterialTheme.colorScheme.background
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScrollFade(catScroll, catBgFade)
                .horizontalScroll(catScroll)
                .padding(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChip(selected = filterTab == "ALL" && selectedCategory == null, onClick = { filterTab = "ALL"; selectedCategory = null }, label = { Text("All") })
            FilterChip(selected = filterTab == "FAV", onClick = { filterTab = "FAV" }, label = { Text("Favorites") })
            FilterChip(selected = filterTab == "RECENT", onClick = { filterTab = "RECENT" }, label = { Text("Recent") })
            FontCategory.entries.forEach { cat ->
                FilterChip(
                    selected = selectedCategory == cat,
                    onClick = { filterTab = "ALL"; selectedCategory = if (selectedCategory == cat) null else cat },
                    label = { Text(cat.label) }
                )
            }
        }

        LazyColumn(
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            items(filtered, key = { it.id }) { font ->
                FontCatalogCard(
                    font = font,
                    previewText = previewText.ifBlank { previewScript.sampleText },
                    previewBold = previewBold,
                    previewItalic = previewItalic,
                    previewStroke = previewStroke,
                    previewShadow = previewShadow,
                    isFavorite = font.id in favoriteFontIds,
                    onToggleFavorite = { onToggleFavorite(font.id) },
                    onUse = { onSelectFont(font) },
                    onDelete = if (font.isCustom) { { onDeleteCustomFont(font.id) } } else null
                )
            }
        }
        }
    }
}

@Composable
private fun FontCatalogCard(
    font: AppFont,
    previewText: String,
    previewBold: Boolean,
    previewItalic: Boolean,
    previewStroke: Boolean,
    previewShadow: Boolean,
    isFavorite: Boolean,
    onToggleFavorite: () -> Unit,
    onUse: () -> Unit,
    onDelete: (() -> Unit)?
) {
    val context = LocalContext.current
    val family = remember(font.id, font.customFilePath) {
        if (font.isCustom && font.customFilePath != null && File(font.customFilePath).exists()) {
            runCatching { FontFamily(Typeface.createFromFile(font.customFilePath)) }.getOrDefault(FontFamily.SansSerif)
        } else {
            FontCatalog.composeFontFamily(font.id)
        }
    }

    Card(
        onClick = onUse,
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.testTag("font_card_${font.id}")
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(font.displayName, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.secondary)
                    Surface(color = MaterialTheme.colorScheme.surfaceContainerHigh, shape = RoundedCornerShape(6.dp)) {
                        Text(font.category.label, style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
                    }
                    if (font.supportsTelugu || font.supportsHindi) {
                        Surface(color = ElectricViolet.copy(alpha = 0.2f), shape = RoundedCornerShape(6.dp)) {
                            Text(
                                if (font.supportsTelugu) "TE" else "HI",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    val favHapticView = LocalView.current
                    IconButton(onClick = {
                        StudioHaptics.tick(favHapticView)
                        onToggleFavorite()
                    }) {
                        AnimatedFavoriteIcon(
                            isFavorite = isFavorite,
                            contentDescription = "Favorite font",
                            iconSize = 20.dp
                        )
                    }
                    if (onDelete != null) {
                        IconButton(onClick = onDelete) {
                            Icon(Icons.Rounded.Delete, contentDescription = "Delete custom font", tint = StudioCoral, modifier = Modifier.size(20.dp))
                        }
                    }
                }
            }
            val weight = if (previewBold) FontWeight.Bold else FontWeight.Normal
            val style = if (previewItalic) FontStyle.Italic else FontStyle.Normal
            val shadow = if (previewShadow) Shadow(
                color = Color.Black.copy(alpha = 0.85f),
                offset = Offset(3f, 4f),
                blurRadius = 6f
            ) else null
            Box(modifier = Modifier.fillMaxWidth()) {
                if (previewStroke) {
                    Text(
                        text = previewText,
                        style = TextStyle(
                            fontFamily = family,
                            fontSize = 24.sp,
                            lineHeight = 30.sp,
                            fontWeight = weight,
                            fontStyle = style,
                            color = Color.Black,
                            drawStyle = Stroke(width = 7f, join = StrokeJoin.Round)
                        ),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    text = previewText,
                    style = TextStyle(
                        fontFamily = family,
                        fontSize = 24.sp,
                        lineHeight = 30.sp,
                        fontWeight = weight,
                        fontStyle = style,
                        color = if (previewStroke) Color.White else MaterialTheme.colorScheme.onSurface,
                        shadow = shadow
                    ),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(font.licenseInfo, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(14.dp))
                    Text("Tap to apply", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                }
            }
        }
    }
}
