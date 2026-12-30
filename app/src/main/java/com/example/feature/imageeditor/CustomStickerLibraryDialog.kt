package com.example.feature.imageeditor

import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.storage.CustomStickerAsset
import com.example.core.storage.CustomStickerStore
import com.example.core.storage.MediaFileManager
import com.example.ui.theme.StudioCoral
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

/**
 * Dedicated offline Custom Sticker Asset Library dialog.
 * Supports importing transparent PNG/WebP from storage via zero-permission Photo Picker,
 * organizing into collections, searching, favoriting, deleting, storage readout, and
 * inserting directly into the Image Editor or Video Editor.
 */
@Composable
fun CustomStickerLibraryDialog(
    onDismiss: () -> Unit,
    onSelectSticker: (CustomStickerAsset) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val mediaFileManager = remember(context) { MediaFileManager(context) }

    var allStickers by remember { mutableStateOf(CustomStickerStore.loadAll(context.filesDir)) }
    var searchQuery by remember { mutableStateOf("") }
    var activeCollection by remember { mutableStateOf("All") }
    var importCollectionDraft by remember { mutableStateOf(CustomStickerStore.DEFAULT_COLLECTION) }
    var importStatus by remember { mutableStateOf<String?>(null) }

    val collections = remember(allStickers) { CustomStickerStore.collections(allStickers) }
    val filtered = remember(allStickers, searchQuery, activeCollection) {
        CustomStickerStore.filter(allStickers, searchQuery, activeCollection)
    }
    val totalKb = remember(allStickers) {
        CustomStickerStore.totalStorageBytes(context.filesDir) / 1024f
    }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch(Dispatchers.IO) {
            val imported = runCatching {
                val (tmpFile, displayName) = mediaFileManager.copyUriToPrivateStorage(
                    uri = uri,
                    targetDir = context.cacheDir,
                    defaultExtension = "png"
                )
                val baseName = displayName.substringBeforeLast('.').ifBlank { "Sticker" }
                val asset = CustomStickerStore.importFromFile(
                    filesDir = context.filesDir,
                    sourceFile = tmpFile,
                    name = baseName,
                    collection = importCollectionDraft
                )
                runCatching { tmpFile.delete() }
                asset
            }.getOrNull()
            withContext(Dispatchers.Main) {
                if (imported != null) {
                    allStickers = CustomStickerStore.loadAll(context.filesDir)
                    importStatus = "Imported \"${imported.name}\" (${imported.widthPx}×${imported.heightPx})"
                } else {
                    importStatus = "Could not import image as sticker"
                }
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Custom Sticker Library")
                    Text(
                        String.format(Locale.US, "%d stickers • %.1f KB offline", allStickers.size, totalKb),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close sticker library")
                }
            }
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth().heightIn(max = 460.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = importCollectionDraft,
                        onValueChange = { importCollectionDraft = it.take(24) },
                        label = { Text("Collection") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = {
                            picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        },
                        modifier = Modifier.testTag("sticker_library_import_btn")
                    ) {
                        Icon(Icons.Rounded.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Import", maxLines = 1, softWrap = false)
                    }
                }

                if (importStatus != null) {
                    Text(
                        importStatus ?: "",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }

                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Search stickers…") },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, modifier = Modifier.size(18.dp)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("sticker_library_search")
                )

                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    collections.forEach { col ->
                        FilterChip(
                            selected = activeCollection == col,
                            onClick = { activeCollection = col },
                            label = { Text(col, maxLines = 1, softWrap = false) },
                            modifier = Modifier.testTag("sticker_col_${col.lowercase().replace(" ", "_")}")
                        )
                    }
                }

                if (filtered.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(140.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            if (allStickers.isEmpty()) "Import transparent PNG or WebP stickers to reuse across memes & videos."
                            else "No stickers match your filter.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                } else {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(3),
                        contentPadding = PaddingValues(vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.fillMaxWidth().heightIn(max = 250.dp)
                    ) {
                        items(filtered, key = { it.id }) { sticker ->
                            var thumb by remember(sticker.filePath) { mutableStateOf<android.graphics.Bitmap?>(null) }
                            LaunchedEffect(sticker.filePath) {
                                thumb = withContext(Dispatchers.IO) {
                                    runCatching {
                                        val opts = BitmapFactory.Options().apply { inSampleSize = 2 }
                                        BitmapFactory.decodeFile(sticker.filePath, opts)
                                    }.getOrNull()
                                }
                            }
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = Color(0xFF1F2430),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        onSelectSticker(sticker)
                                        onDismiss()
                                    }
                                    .testTag("custom_sticker_item_${sticker.id}")
                            ) {
                                Column(
                                    modifier = Modifier.padding(4.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .aspectRatio(1f)
                                            .clip(RoundedCornerShape(7.dp))
                                            .background(Color(0x22FFFFFF)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        val bmp = thumb
                                        if (bmp != null) {
                                            Image(
                                                bitmap = bmp.asImageBitmap(),
                                                contentDescription = sticker.name,
                                                contentScale = ContentScale.Fit,
                                                modifier = Modifier.fillMaxSize().padding(4.dp)
                                            )
                                        }
                                    }
                                    Text(
                                        sticker.name,
                                        style = MaterialTheme.typography.labelSmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        IconButton(
                                            onClick = {
                                                allStickers = CustomStickerStore.toggleFavorite(context.filesDir, sticker.id)
                                            }
                                        ) {
                                            Icon(
                                                if (sticker.isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                                                contentDescription = "Toggle favorite",
                                                tint = if (sticker.isFavorite) StudioCoral else MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                        IconButton(
                                            onClick = {
                                                allStickers = CustomStickerStore.delete(context.filesDir, sticker.id)
                                            }
                                        ) {
                                            Icon(
                                                Icons.Rounded.Delete,
                                                contentDescription = "Delete sticker",
                                                tint = StudioCoral,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Done") }
        }
    )
}
