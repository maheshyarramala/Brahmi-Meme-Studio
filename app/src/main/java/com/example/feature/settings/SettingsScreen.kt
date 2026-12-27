package com.example.feature.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AlternateEmail
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.core.common.formatFileSize
import com.example.core.storage.ThemeMode
import com.example.core.storage.UserSettings
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.StudioEmerald

@Composable
fun SettingsScreen(
    settings: UserSettings,
    storageUsageBytes: Long,
    onThemeModeChange: (ThemeMode) -> Unit,
    onAutosaveChange: (Boolean) -> Unit,
    onSafeAreaDefaultChange: (Boolean) -> Unit,
    onImageFormatChange: (String) -> Unit,
    onImageQualityChange: (Int) -> Unit,
    onVideoResolutionChange: (String) -> Unit,
    onVideoFpsChange: (Int) -> Unit,
    onSaveToGalleryChange: (Boolean) -> Unit,
    onCreatorHandleChange: (String) -> Unit,
    onClearCache: () -> Unit,
    modifier: Modifier = Modifier
) {
    var cacheClearedBanner by remember { mutableStateOf(false) }
    var handleDraft by remember(settings.creatorHandle) { mutableStateOf(settings.creatorHandle) }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text("Settings", style = MaterialTheme.typography.headlineMedium)
            Text(
                "Offline studio preferences & privacy controls",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        // Theme Mode
        item {
            SettingsCard(title = "Appearance") {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ThemeMode.entries.forEach { mode ->
                        FilterChip(
                            selected = settings.themeMode == mode,
                            onClick = { onThemeModeChange(mode) },
                            label = { Text(mode.label) }
                        )
                    }
                }
            }
        }

        // Editor Behavior
        item {
            SettingsCard(title = "Editing Workspace") {
                SettingToggleRow(
                    title = "Autosave Projects",
                    subtitle = "Automatically recover sessions after app closure",
                    checked = settings.autosaveEnabled,
                    onCheckedChange = onAutosaveChange
                )
                SettingToggleRow(
                    title = "Safe-Area Guides by Default",
                    subtitle = "Show Instagram/YouTube/WhatsApp safe margins",
                    checked = settings.showSafeAreaByDefault,
                    onCheckedChange = onSafeAreaDefaultChange
                )
            }
        }

        // Optional Creator Handle Stamp (never forced!)
        item {
            SettingsCard(title = "Optional Creator Watermark Stamp") {
                Text(
                    "Leave blank to keep exports completely clean. When set, you can stamp your @handle with one tap inside the Image Editor.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = handleDraft,
                        onValueChange = { handleDraft = it.take(36) },
                        label = { Text("Creator handle (e.g. @brahmimemes)") },
                        leadingIcon = { Icon(Icons.Rounded.AlternateEmail, contentDescription = null, tint = ElectricCyan) },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedButton(onClick = { onCreatorHandleChange(handleDraft) }) {
                        Text("Save")
                    }
                }
            }
        }

        // Export Defaults
        item {
            SettingsCard(title = "Export Defaults (No Watermark)") {
                Text("Image Format", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("PNG", "JPG", "WEBP").forEach { fmt ->
                        FilterChip(
                            selected = settings.defaultImageFormat == fmt,
                            onClick = { onImageFormatChange(fmt) },
                            label = { Text(fmt) }
                        )
                    }
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    "Default JPG / WebP Quality: ${settings.defaultImageQuality}%",
                    style = MaterialTheme.typography.labelLarge
                )
                Slider(
                    value = settings.defaultImageQuality.toFloat(),
                    onValueChange = { onImageQualityChange(it.toInt()) },
                    valueRange = 40f..100f
                )
                Spacer(Modifier.height(6.dp))
                Text("Default Video Resolution", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("HD_720P" to "720p", "FHD_1080P" to "1080p", "UHD_1440P" to "1440p").forEach { (key, label) ->
                        FilterChip(
                            selected = settings.defaultVideoResolution == key,
                            onClick = { onVideoResolutionChange(key) },
                            label = { Text(label) }
                        )
                    }
                }
                Spacer(Modifier.height(4.dp))
                Text("Default Frame Rate", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(24, 30, 60).forEach { fps ->
                        FilterChip(
                            selected = settings.defaultVideoFps == fps,
                            onClick = { onVideoFpsChange(fps) },
                            label = { Text("$fps FPS") }
                        )
                    }
                }
                SettingToggleRow(
                    title = "Save Copies to Gallery",
                    subtitle = "Save into Pictures/BrahmiMemeStudio & Movies/BrahmiMemeStudio",
                    checked = settings.saveExportsToGallery,
                    onCheckedChange = onSaveToGalleryChange
                )
            }
        }

        // Storage
        item {
            SettingsCard(title = "On-Device Storage") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.Storage, contentDescription = null, tint = ElectricCyan)
                        Column {
                            Text("Private Workspace Usage", style = MaterialTheme.typography.titleSmall)
                            Text(formatFileSize(storageUsageBytes), style = MaterialTheme.typography.bodyMedium, color = ElectricCyan)
                        }
                    }
                    OutlinedButton(
                        onClick = { onClearCache(); cacheClearedBanner = true },
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                    ) {
                        Icon(Icons.Rounded.CleaningServices, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.size(6.dp))
                        Text("Clear Cache")
                    }
                }
                if (cacheClearedBanner) {
                    Text("Temporary capture & share cache cleared.", style = MaterialTheme.typography.labelSmall, color = StudioEmerald)
                }
            }
        }

        // Privacy Guarantee
        item {
            SettingsCard(title = "Privacy & Offline Guarantee") {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Icon(Icons.Rounded.WifiOff, contentDescription = null, tint = StudioEmerald)
                    Text(
                        "Works 100% offline. No internet, account, cloud backend, or AI API keys required.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Icon(Icons.Rounded.Lock, contentDescription = null, tint = StudioEmerald)
                    Text(
                        "Uses Android Photo Picker & Storage Access Framework — zero broad storage permissions requested.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // About Brahmi Meme Studio
        item {
            SettingsCard(title = "About Brahmi Meme Studio") {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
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
                            .size(56.dp)
                            .clip(RoundedCornerShape(14.dp))
                    )
                    Column {
                        Text(
                            text = "BRAHMI MEME STUDIO",
                            style = MaterialTheme.typography.titleSmall,
                            color = ElectricCyan
                        )
                        Text(
                            text = "Version 2.0 (Batch G) • Native Kotlin + Media3",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "Existing projects, Room database & fonts preserved.",
                            style = MaterialTheme.typography.labelSmall,
                            color = StudioEmerald
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsCard(title: String, content: @Composable () -> Unit) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
            content()
        }
    }
}

@Composable
private fun SettingToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
            Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
