package com.example.feature.imageeditor

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AlternateEmail
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.core.common.newId
import com.example.core.watermark.SocialBadgeIcon
import com.example.core.watermark.WatermarkAnchor
import com.example.core.watermark.WatermarkBadgeConfig
import com.example.core.watermark.WatermarkBadgeRenderer
import com.example.core.watermark.WatermarkBadgeStore
import com.example.core.watermark.WatermarkStyle
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.ElectricViolet
import com.example.ui.theme.StudioCoral

private val badgeAccentSwatches = listOf(
    0xFFCC2020L,
    0xFF00D2FFL,
    0xFF7C4DFFL,
    0xFFFFE02AL,
    0xFF10B981L,
    0xFFE1306CL,
    0xFFFFFFFFL
)

private val badgeBgSwatches = listOf(
    0xE60B0E17L,
    0xF01F2937L,
    0xCC000000L,
    0x99111827L,
    0xE6FFFFFFL,
    0xE67F1D1DL
)

@Composable
internal fun WatermarkBadgeBuilderDialog(
    initialHandle: String,
    onDismiss: () -> Unit,
    onStampBadge: (WatermarkBadgeConfig) -> Unit
) {
    val context = LocalContext.current
    val configFile = remember(context) { WatermarkBadgeStore.configFile(context.filesDir) }
    val presetsFile = remember(context) { WatermarkBadgeStore.presetsFile(context.filesDir) }

    var draft by remember {
        mutableStateOf(WatermarkBadgeStore.loadDefault(configFile, fallbackHandle = initialHandle))
    }
    var userPresets by remember {
        mutableStateOf(WatermarkBadgeStore.loadPresets(presetsFile))
    }

    val previewBitmap = remember(
        draft.handle,
        draft.style,
        draft.icons,
        draft.bgColorHex,
        draft.accentColorHex,
        draft.textColorHex,
        draft.borderEnabled
    ) {
        WatermarkBadgeRenderer.renderToBitmap(draft, targetHeightPx = 96).asImageBitmap()
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .navigationBarsPadding()
                .imePadding()
                .heightIn(max = 680.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Rounded.Verified, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                        Text(
                            "Creator Badge Builder",
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close badge builder")
                    }
                }

                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Live Preview Box
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(104.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color(0xFF232A3B))
                            .border(1.dp, ElectricCyan.copy(alpha = 0.35f), RoundedCornerShape(14.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Image(
                            bitmap = previewBitmap,
                            contentDescription = "Watermark badge live preview",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .height(68.dp)
                                .padding(horizontal = 12.dp)
                                .graphicsLayer {
                                    rotationZ = draft.tiltDeg
                                    alpha = draft.opacity
                                }
                        )
                    }

                    // Handle input
                    OutlinedTextField(
                        value = draft.handle,
                        onValueChange = { draft = draft.copy(handle = it.take(28)) },
                        label = { Text("Creator Handle") },
                        leadingIcon = { Icon(Icons.Rounded.AlternateEmail, contentDescription = null, tint = MaterialTheme.colorScheme.secondary) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("badge_handle_input")
                    )

                    // Presets strip
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Presets", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                        FilterChip(
                            selected = false,
                            onClick = {
                                val saved = draft.copy(
                                    id = newId("wm"),
                                    name = draft.formattedHandle.take(14)
                                )
                                val updated = (listOf(saved) + userPresets).take(8)
                                userPresets = updated
                                WatermarkBadgeStore.savePresets(presetsFile, updated)
                            },
                            leadingIcon = { Icon(Icons.Rounded.BookmarkAdd, contentDescription = null, modifier = Modifier.size(16.dp)) },
                            label = { Text("Save Preset", maxLines = 1, softWrap = false) },
                            modifier = Modifier.testTag("badge_save_preset_btn")
                        )
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.horizontalScroll(rememberScrollState())
                    ) {
                        WatermarkBadgeStore.builtInPresets.forEach { preset ->
                            FilterChip(
                                selected = draft.style == preset.style && draft.accentColorHex == preset.accentColorHex,
                                onClick = {
                                    draft = preset.copy(handle = draft.handle, anchor = draft.anchor, scale = draft.scale)
                                },
                                label = { Text(preset.name, maxLines = 1, softWrap = false) }
                            )
                        }
                        userPresets.forEach { preset ->
                            FilterChip(
                                selected = draft.id == preset.id,
                                onClick = { draft = preset },
                                trailingIcon = {
                                    Icon(
                                        Icons.Rounded.Delete,
                                        contentDescription = "Delete preset ${preset.name}",
                                        tint = StudioCoral,
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .size(16.dp)
                                            .clickable {
                                                val updated = userPresets.filterNot { it.id == preset.id }
                                                userPresets = updated
                                                WatermarkBadgeStore.savePresets(presetsFile, updated)
                                            }
                                    )
                                },
                                label = { Text(preset.name, maxLines = 1, softWrap = false) }
                            )
                        }
                    }

                    // Badge Style selector
                    Text("Badge Style", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.horizontalScroll(rememberScrollState())
                    ) {
                        WatermarkStyle.entries.forEach { style ->
                            FilterChip(
                                selected = draft.style == style,
                                onClick = {
                                    val autoTilt = when (style) {
                                        WatermarkStyle.ANGLED_RIBBON -> if (draft.tiltDeg == 0f) -7f else draft.tiltDeg
                                        else -> draft.tiltDeg
                                    }
                                    draft = draft.copy(style = style, tiltDeg = autoTilt)
                                },
                                label = { Text(style.label, maxLines = 1, softWrap = false) },
                                modifier = Modifier.testTag("badge_style_${style.name.lowercase()}")
                            )
                        }
                    }

                    // Social Icons toggle (up to 3)
                    if (draft.style != WatermarkStyle.MINIMAL_TAG) {
                        Text("Social Badges (up to 3)", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.horizontalScroll(rememberScrollState())
                        ) {
                            SocialBadgeIcon.entries.forEach { icon ->
                                val selected = icon in draft.icons
                                FilterChip(
                                    selected = selected,
                                    onClick = {
                                        val next = if (selected) {
                                            draft.icons - icon
                                        } else {
                                            (draft.icons + icon).takeLast(3)
                                        }
                                        draft = draft.copy(icons = next)
                                    },
                                    label = { Text(icon.label, maxLines = 1, softWrap = false) },
                                    modifier = Modifier.testTag("badge_icon_${icon.name.lowercase()}")
                                )
                            }
                        }
                    }

                    // Accent & Background swatches
                    Text("Accent Color", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.horizontalScroll(rememberScrollState())
                    ) {
                        badgeAccentSwatches.forEach { hex ->
                            val isSelected = draft.accentColorHex == hex
                            Box(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .size(30.dp)
                                    .clip(CircleShape)
                                    .background(Color(hex.toInt()))
                                    .border(
                                        width = if (isSelected) 2.5.dp else 1.dp,
                                        color = if (isSelected) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.outline,
                                        shape = CircleShape
                                    )
                                    .clickable { draft = draft.copy(accentColorHex = hex) }
                            )
                        }
                    }

                    Text("Background & Text", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.horizontalScroll(rememberScrollState())
                    ) {
                        badgeBgSwatches.forEach { hex ->
                            val isSelected = draft.bgColorHex == hex
                            val autoText = if (hex == 0xE6FFFFFFL) 0xFF111520L else 0xFFFFFFFFL
                            Box(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .size(30.dp)
                                    .clip(CircleShape)
                                    .background(Color(hex.toInt()))
                                    .border(
                                        width = if (isSelected) 2.5.dp else 1.dp,
                                        color = if (isSelected) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.outline,
                                        shape = CircleShape
                                    )
                                    .clickable { draft = draft.copy(bgColorHex = hex, textColorHex = autoText) }
                            )
                        }
                        Spacer(Modifier.width(4.dp))
                        Switch(
                            checked = draft.borderEnabled,
                            onCheckedChange = { draft = draft.copy(borderEnabled = it) }
                        )
                        Text("Border", style = MaterialTheme.typography.labelSmall)
                    }

                    // Anchor position picker
                    Text("Default Position", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.horizontalScroll(rememberScrollState())
                    ) {
                        WatermarkAnchor.entries.forEach { anchor ->
                            FilterChip(
                                selected = draft.anchor == anchor,
                                onClick = { draft = draft.copy(anchor = anchor) },
                                label = { Text(anchor.label, maxLines = 1, softWrap = false) }
                            )
                        }
                    }

                    // Size, Tilt, Opacity sliders
                    BadgeSliderRow("Size", draft.scale, 0.5f..1.8f, "${(draft.scale * 100).toInt()}%") {
                        draft = draft.copy(scale = it)
                    }
                    BadgeSliderRow("Tilt", draft.tiltDeg, -16f..16f, "${draft.tiltDeg.toInt()}°") {
                        draft = draft.copy(tiltDeg = it)
                    }
                    BadgeSliderRow("Opacity", draft.opacity, 0.25f..1f, "${(draft.opacity * 100).toInt()}%") {
                        draft = draft.copy(opacity = it)
                    }
                }

                Spacer(Modifier.height(10.dp))

                // Footer actions
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            WatermarkBadgeStore.saveDefault(configFile, draft)
                            onDismiss()
                        },
                        modifier = Modifier.weight(1f).testTag("badge_save_default_btn")
                    ) {
                        Text("Save Default", maxLines = 1, softWrap = false)
                    }
                    Button(
                        onClick = {
                            WatermarkBadgeStore.saveDefault(configFile, draft)
                            onStampBadge(draft)
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = ElectricViolet),
                        modifier = Modifier.weight(1.2f).testTag("badge_stamp_btn")
                    ) {
                        Text("Stamp on Meme", maxLines = 1, softWrap = false)
                    }
                }
            }
        }
    }
}

@Composable
private fun BadgeSliderRow(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    readout: String,
    onValueChange: (Float) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(0.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(label, style = MaterialTheme.typography.labelSmall)
            Text(readout, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
        }
        Slider(value = value, onValueChange = onValueChange, valueRange = range)
    }
}
