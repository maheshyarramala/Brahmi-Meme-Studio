package com.example.feature.imageeditor

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.FormatAlignLeft
import androidx.compose.material.icons.automirrored.rounded.FormatAlignRight
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.AlternateEmail
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.CenterFocusStrong
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Colorize
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.Crop
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Flip
import androidx.compose.material.icons.rounded.FormatAlignCenter
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.RotateRight
import androidx.compose.material.icons.rounded.Texture
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.common.CanvasPresets
import com.example.core.cutout.CutoutItem
import com.example.data.local.DialoguePresetCatalog
import com.example.domain.model.AppFont
import com.example.domain.model.BackgroundStyle
import com.example.domain.model.BlendModeOption
import com.example.domain.model.BrushStyle
import com.example.domain.model.BubbleTailDir
import com.example.domain.model.CropMaskShape
import com.example.domain.model.DrawingLayer
import com.example.domain.model.ImageFilterPreset
import com.example.domain.model.ShapeKind
import com.example.domain.model.TextAlignMode
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.ElectricViolet
import com.example.ui.theme.StudioCoral

internal val memeColorPalette = listOf(
    0xFFFFFFFFL, 0xFF000000L, 0xFFFFD43BL, 0xFF00D2FFL,
    0xFF7B61FFL, 0xFFFF5E7EL, 0xFF00D6A0L, 0xFFFF6B35L,
    0xFF131826L, 0xFF281F4AL
)

@Composable
internal fun TextToolPanel(
    state: ImageEditorUiState,
    viewModel: ImageEditorViewModel,
    fonts: List<AppFont>,
    creatorHandle: String,
    onPickTextTexture: () -> Unit = {}
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val presetFile = remember(context) { com.example.core.typography.TextStylePresetStore.presetFile(context.filesDir) }
    var userPresets by remember(presetFile) { mutableStateOf(com.example.core.typography.TextStylePresetStore.loadUserPresets(presetFile)) }
    var showSaveStyleDialog by remember { mutableStateOf(false) }
    var newStyleName by remember { mutableStateOf("") }
    var showAdvancedFx by remember { mutableStateOf(false) }

    val textLayer = state.selectedTextLayer
    var dialogueLang by remember { mutableStateOf("TE") }
    LazyColumn(contentPadding = PaddingValues(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                FilterChip(selected = false, onClick = { viewModel.addTextLayer("TOP TEXT", y = 0.14f) }, label = { Text("+ Top") })
                FilterChip(selected = false, onClick = { viewModel.addTextLayer("BOTTOM TEXT", y = 0.86f) }, label = { Text("+ Bottom") })
                FilterChip(selected = false, onClick = { viewModel.addTextLayer("Caption", y = 0.5f) }, label = { Text("+ Free Text") })
                if (creatorHandle.isNotBlank()) {
                    FilterChip(
                        selected = false,
                        onClick = { viewModel.stampCreatorHandle(creatorHandle) },
                        leadingIcon = { Icon(Icons.Rounded.AlternateEmail, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        label = { Text("Stamp ${if (creatorHandle.startsWith("@")) creatorHandle else "@$creatorHandle"}") }
                    )
                }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically, modifier = Modifier.horizontalScroll(rememberScrollState())) {
                Text("Dialogue:", style = MaterialTheme.typography.labelSmall, color = ElectricCyan)
                FilterChip(selected = dialogueLang == "TE", onClick = { dialogueLang = "TE" }, label = { Text("TE") })
                FilterChip(selected = dialogueLang == "HI", onClick = { dialogueLang = "HI" }, label = { Text("HI") })
                FilterChip(selected = dialogueLang == "EN", onClick = { dialogueLang = "EN" }, label = { Text("EN") })
                DialoguePresetCatalog.byLanguage(dialogueLang).forEach { preset ->
                    FilterChip(
                        selected = false,
                        onClick = { viewModel.addDialoguePreset(preset) },
                        label = { Text(preset.text.take(20), maxLines = 1) }
                    )
                }
            }
        }
        if (textLayer != null) {
            item {
                OutlinedTextField(
                    value = textLayer.text,
                    onValueChange = { txt -> viewModel.updateSelectedText { it.copy(text = txt, name = txt.take(16).ifBlank { "Text" }) } },
                    label = { Text("Caption text (double-tap canvas to quick edit)") },
                    singleLine = false,
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth().testTag("img_text_input")
                )
            }
            // Saved Text Style Presets Strip
            item {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.horizontalScroll(rememberScrollState())
                ) {
                    Text("Styles:", style = MaterialTheme.typography.labelSmall, color = ElectricCyan)
                    FilterChip(
                        selected = false,
                        onClick = {
                            newStyleName = ""
                            showSaveStyleDialog = true
                        },
                        label = { Text("+ Save Style") },
                        modifier = Modifier.testTag("text_save_style_btn")
                    )
                    (userPresets + com.example.core.typography.TextStylePresetStore.builtInPresets).forEach { preset ->
                        FilterChip(
                            selected = false,
                            onClick = {
                                viewModel.beginGestureUndo()
                                viewModel.updateSelectedText { preset.applyTo(it) }
                            },
                            trailingIcon = if (!preset.isBuiltIn) {
                                {
                                    Icon(
                                        Icons.Rounded.Close,
                                        contentDescription = "Delete style ${preset.name}",
                                        modifier = Modifier
                                            .size(16.dp)
                                            .clickable {
                                                val updated = userPresets.filterNot { it.id == preset.id }
                                                userPresets = updated
                                                com.example.core.typography.TextStylePresetStore.saveUserPresets(presetFile, updated)
                                            }
                                    )
                                }
                            } else null,
                            label = { Text(preset.name, maxLines = 1) },
                            modifier = Modifier.testTag("text_style_preset_${preset.id}")
                        )
                    }
                }
            }
            // Clean Basic vs 3D & FX Mode Toggle
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = !showAdvancedFx,
                        onClick = { showAdvancedFx = false },
                        label = { Text("Basic") },
                        modifier = Modifier.testTag("text_mode_basic")
                    )
                    FilterChip(
                        selected = showAdvancedFx,
                        onClick = { showAdvancedFx = true },
                        label = { Text("3D & FX") },
                        modifier = Modifier.testTag("text_mode_advanced_fx")
                    )
                }
            }

            if (!showAdvancedFx) {
                item {
                    Text("Font Family", style = MaterialTheme.typography.labelMedium, color = ElectricCyan)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                        fonts.forEach { f ->
                            FilterChip(
                                selected = textLayer.fontId == f.id,
                                onClick = { viewModel.applyFontToSelectedText(f.id) },
                                label = { Text(f.displayName) }
                            )
                        }
                    }
                }
                item {
                    Text("Text Color", style = MaterialTheme.typography.labelMedium, color = ElectricCyan)
                    ColorSwatchRow(
                        selectedHex = textLayer.textColorHex,
                        onSelect = { hex -> viewModel.updateSelectedText { it.copy(textColorHex = hex) } }
                    )
                }
                item {
                    Text("Size: ${textLayer.fontSizePx.toInt()}px • Outline: ${textLayer.strokeWidthPx.toInt()}px", style = MaterialTheme.typography.labelMedium)
                    UndoableSlider(
                        value = textLayer.fontSizePx,
                        onValueChange = { s -> viewModel.updateSelectedText { it.copy(fontSizePx = s) } },
                        onGestureStart = { viewModel.beginGestureUndo() },
                        valueRange = 28f..130f
                    )
                    UndoableSlider(
                        value = textLayer.strokeWidthPx,
                        onValueChange = { s -> viewModel.updateSelectedText { it.copy(strokeWidthPx = s) } },
                        onGestureStart = { viewModel.beginGestureUndo() },
                        valueRange = 0f..22f
                    )
                }
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically, modifier = Modifier.horizontalScroll(rememberScrollState())) {
                        FilterChip(selected = textLayer.isAllCaps, onClick = { viewModel.beginGestureUndo(); viewModel.updateSelectedText { it.copy(isAllCaps = !it.isAllCaps) } }, label = { Text("CAPS") })
                        FilterChip(selected = textLayer.isItalic, onClick = { viewModel.beginGestureUndo(); viewModel.updateSelectedText { it.copy(isItalic = !it.isItalic) } }, label = { Text("Italic") })
                        FilterChip(selected = textLayer.gradientEnabled, onClick = { viewModel.beginGestureUndo(); viewModel.updateSelectedText { it.copy(gradientEnabled = !it.gradientEnabled) } }, label = { Text("Gradient") })
                        FilterChip(selected = textLayer.shadowEnabled, onClick = { viewModel.beginGestureUndo(); viewModel.updateSelectedText { it.copy(shadowEnabled = !it.shadowEnabled) } }, label = { Text("Shadow") })
                        FilterChip(
                            selected = android.graphics.Color.alpha(textLayer.backgroundColorHex.toInt()) > 0,
                            onClick = {
                                viewModel.beginGestureUndo()
                                viewModel.updateSelectedText {
                                    val hasBg = android.graphics.Color.alpha(it.backgroundColorHex.toInt()) > 0
                                    it.copy(backgroundColorHex = if (hasBg) 0x00000000L else 0xCC0A0D16L)
                                }
                            },
                            label = { Text("BG Box") }
                        )
                        IconButton(onClick = { viewModel.beginGestureUndo(); viewModel.setLayerAlignment(TextAlignMode.LEFT) }) { Icon(Icons.AutoMirrored.Rounded.FormatAlignLeft, contentDescription = "Left") }
                        IconButton(onClick = { viewModel.beginGestureUndo(); viewModel.setLayerAlignment(TextAlignMode.CENTER) }) { Icon(Icons.Rounded.FormatAlignCenter, contentDescription = "Center") }
                        IconButton(onClick = { viewModel.beginGestureUndo(); viewModel.setLayerAlignment(TextAlignMode.RIGHT) }) { Icon(Icons.AutoMirrored.Rounded.FormatAlignRight, contentDescription = "Right") }
                    }
                }
                if (textLayer.strokeWidthPx > 0f) {
                    item {
                        Text("Stroke Outline Color", style = MaterialTheme.typography.labelMedium, color = ElectricCyan)
                        ColorSwatchRow(
                            selectedHex = textLayer.strokeColorHex,
                            onSelect = { hex -> viewModel.updateSelectedText { it.copy(strokeColorHex = hex) } },
                            dotSize = 28
                        )
                    }
                }
                if (textLayer.gradientEnabled) {
                    item {
                        Text("Gradient End Color", style = MaterialTheme.typography.labelMedium, color = ElectricCyan)
                        ColorSwatchRow(
                            selectedHex = textLayer.gradientEndColorHex,
                            onSelect = { hex -> viewModel.updateSelectedText { it.copy(gradientEndColorHex = hex) } },
                            dotSize = 28
                        )
                    }
                }
                if (android.graphics.Color.alpha(textLayer.backgroundColorHex.toInt()) > 0) {
                    item {
                        Text("Background Box Color", style = MaterialTheme.typography.labelMedium, color = ElectricCyan)
                        ColorSwatchRow(
                            selectedHex = textLayer.backgroundColorHex and 0x00FFFFFFL,
                            onSelect = { hex ->
                                val semiBg = (0xCCL shl 24) or (hex and 0x00FFFFFFL)
                                viewModel.updateSelectedText { it.copy(backgroundColorHex = semiBg) }
                            },
                            dotSize = 28
                        )
                    }
                }
                item {
                    Text("Opacity • Rotation (${textLayer.rotationDeg.toInt()}°)", style = MaterialTheme.typography.labelMedium)
                    UndoableSlider(value = textLayer.opacity, onValueChange = { v -> viewModel.transformSelectedLayer(opacity = v) }, onGestureStart = { viewModel.beginGestureUndo() }, valueRange = 0.1f..1f)
                    UndoableSlider(
                        value = textLayer.rotationDeg.coerceIn(-180f, 180f),
                        onValueChange = { target ->
                            viewModel.transformSelectedLayer(rotationDelta = target - textLayer.rotationDeg)
                        },
                        onGestureStart = { viewModel.beginGestureUndo() },
                        valueRange = -180f..180f
                    )
                }
            } else {
                // Advanced 3D & FX (PixelLab-Style Typography + Spacing + Nudge)
                item {
                    Text("PixelLab Effects", style = MaterialTheme.typography.labelMedium, color = ElectricCyan)
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.horizontalScroll(rememberScrollState())
                    ) {
                        FilterChip(
                            selected = textLayer.depth3dPx > 0.5f,
                            onClick = {
                                viewModel.beginGestureUndo()
                                viewModel.updateSelectedText { it.copy(depth3dPx = if (it.depth3dPx > 0.5f) 0f else 10f) }
                            },
                            label = { Text("3D Depth") },
                            modifier = Modifier.testTag("text_fx_3d")
                        )
                        FilterChip(
                            selected = kotlin.math.abs(textLayer.curveDeg) >= 4f,
                            onClick = {
                                viewModel.beginGestureUndo()
                                viewModel.updateSelectedText { it.copy(curveDeg = if (kotlin.math.abs(it.curveDeg) >= 4f) 0f else 65f) }
                            },
                            label = { Text("Arc Curve") },
                            modifier = Modifier.testTag("text_fx_curve")
                        )
                        FilterChip(
                            selected = textLayer.reflectionEnabled,
                            onClick = {
                                viewModel.beginGestureUndo()
                                viewModel.updateSelectedText { it.copy(reflectionEnabled = !it.reflectionEnabled) }
                            },
                            label = { Text("Reflect") },
                            modifier = Modifier.testTag("text_fx_reflect")
                        )
                        FilterChip(
                            selected = textLayer.innerShadowEnabled,
                            onClick = {
                                viewModel.beginGestureUndo()
                                viewModel.updateSelectedText { it.copy(innerShadowEnabled = !it.innerShadowEnabled) }
                            },
                            label = { Text("Inner Shadow") },
                            modifier = Modifier.testTag("text_fx_inner_shadow")
                        )
                        FilterChip(
                            selected = !textLayer.textureImagePath.isNullOrBlank(),
                            onClick = onPickTextTexture,
                            leadingIcon = { Icon(Icons.Rounded.Texture, contentDescription = null, modifier = Modifier.size(16.dp)) },
                            label = { Text(if (textLayer.textureImagePath.isNullOrBlank()) "Photo Fill" else "Change Fill") },
                            modifier = Modifier.testTag("text_fx_texture")
                        )
                        if (!textLayer.textureImagePath.isNullOrBlank()) {
                            FilterChip(
                                selected = false,
                                onClick = { viewModel.clearTextTexture() },
                                label = { Text("Clear Fill") }
                            )
                        }
                    }
                }
                if (textLayer.depth3dPx > 0.5f) {
                    item {
                        Text("3D Depth: ${textLayer.depth3dPx.toInt()}px", style = MaterialTheme.typography.labelSmall)
                        UndoableSlider(
                            value = textLayer.depth3dPx,
                            onValueChange = { d -> viewModel.updateSelectedText { it.copy(depth3dPx = d) } },
                            onGestureStart = { viewModel.beginGestureUndo() },
                            valueRange = 0f..22f
                        )
                        Text("3D Extrude Color", style = MaterialTheme.typography.labelSmall, color = ElectricCyan)
                        ColorSwatchRow(
                            selectedHex = textLayer.depth3dColorHex,
                            onSelect = { hex -> viewModel.updateSelectedText { it.copy(depth3dColorHex = hex) } },
                            dotSize = 26
                        )
                    }
                }
                if (kotlin.math.abs(textLayer.curveDeg) >= 1f) {
                    item {
                        Text("Arc Curve: ${textLayer.curveDeg.toInt()}°", style = MaterialTheme.typography.labelSmall)
                        UndoableSlider(
                            value = textLayer.curveDeg,
                            onValueChange = { c -> viewModel.updateSelectedText { it.copy(curveDeg = c) } },
                            onGestureStart = { viewModel.beginGestureUndo() },
                            valueRange = -180f..180f
                        )
                    }
                }
                if (textLayer.reflectionEnabled) {
                    item {
                        Text("Reflection Opacity: ${(textLayer.reflectionOpacity * 100).toInt()}%", style = MaterialTheme.typography.labelSmall)
                        UndoableSlider(
                            value = textLayer.reflectionOpacity,
                            onValueChange = { r -> viewModel.updateSelectedText { it.copy(reflectionOpacity = r) } },
                            onGestureStart = { viewModel.beginGestureUndo() },
                            valueRange = 0.1f..0.85f
                        )
                    }
                }
                if (textLayer.innerShadowEnabled) {
                    item {
                        Text("Inner Shadow Blur: ${textLayer.innerShadowRadiusPx.toInt()}px", style = MaterialTheme.typography.labelSmall)
                        UndoableSlider(
                            value = textLayer.innerShadowRadiusPx,
                            onValueChange = { r -> viewModel.updateSelectedText { it.copy(innerShadowRadiusPx = r) } },
                            onGestureStart = { viewModel.beginGestureUndo() },
                            valueRange = 1f..16f
                        )
                    }
                }
                item {
                    Text("Letter Spacing • Line Height", style = MaterialTheme.typography.labelSmall)
                    UndoableSlider(value = textLayer.letterSpacingEm, onValueChange = { v -> viewModel.updateSelectedText { it.copy(letterSpacingEm = v) } }, onGestureStart = { viewModel.beginGestureUndo() }, valueRange = -0.05f..0.4f)
                    UndoableSlider(value = textLayer.lineHeightMultiplier, onValueChange = { v -> viewModel.updateSelectedText { it.copy(lineHeightMultiplier = v) } }, onGestureStart = { viewModel.beginGestureUndo() }, valueRange = 0.8f..2.2f)
                }
                item {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Perspective Skew (X: ${"%.2f".format(textLayer.skewX)}, Y: ${"%.2f".format(textLayer.skewY)})", style = MaterialTheme.typography.labelSmall)
                        if (textLayer.skewX != 0f || textLayer.skewY != 0f) {
                            FilterChip(selected = false, onClick = { viewModel.beginGestureUndo(); viewModel.updateSelectedText { it.copy(skewX = 0f, skewY = 0f) } }, label = { Text("Reset") })
                        }
                    }
                    UndoableSlider(value = textLayer.skewX, onValueChange = { v -> viewModel.updateSelectedText { it.copy(skewX = v) } }, onGestureStart = { viewModel.beginGestureUndo() }, valueRange = -0.6f..0.6f)
                    UndoableSlider(value = textLayer.skewY, onValueChange = { v -> viewModel.updateSelectedText { it.copy(skewY = v) } }, onGestureStart = { viewModel.beginGestureUndo() }, valueRange = -0.4f..0.4f)
                }
                item {
                    NudgeControlRow(viewModel = viewModel)
                }
            }
        }
    }

    if (showSaveStyleDialog && textLayer != null) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { showSaveStyleDialog = false },
            title = { Text("Save Text Style") },
            text = {
                OutlinedTextField(
                    value = newStyleName,
                    onValueChange = { newStyleName = it },
                    label = { Text("Preset name (e.g. Brahmi Gold)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("text_style_name_input")
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val preset = com.example.core.typography.TextStylePreset.fromLayer(newStyleName, textLayer)
                        val updated = listOf(preset) + userPresets
                        userPresets = updated
                        com.example.core.typography.TextStylePresetStore.saveUserPresets(presetFile, updated)
                        showSaveStyleDialog = false
                    },
                    modifier = Modifier.testTag("text_style_save_confirm")
                ) {
                    Text("Save")
                }
            },
            dismissButton = {
                androidx.compose.material3.TextButton(onClick = { showSaveStyleDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
internal fun DrawToolPanel(state: ImageEditorUiState, viewModel: ImageEditorViewModel) {
    val strokeCount = state.document.layers.filterIsInstance<DrawingLayer>().sumOf { it.strokes.size }
    val showColors = state.activeBrushStyle != BrushStyle.ERASER && state.activeBrushStyle != BrushStyle.CENSOR_MOSAIC
    LazyColumn(contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    if (state.isEyedropperActive) "Eyedropper: Tap canvas to sample color"
                    else "Draw on canvas • $strokeCount ${if (strokeCount == 1) "stroke" else "strokes"}",
                    style = MaterialTheme.typography.labelMedium,
                    color = ElectricCyan
                )
                val previewSize = (state.activeBrushWidth * 420f).coerceIn(8f, 34f).dp
                Box(
                    modifier = Modifier.size(38.dp),
                    contentAlignment = Alignment.Center
                ) {
                    val dotColor = when (state.activeBrushStyle) {
                        BrushStyle.ERASER -> Color.White.copy(alpha = 0.25f)
                        BrushStyle.CENSOR_MOSAIC -> Color(0xFF7B87A8)
                        BrushStyle.HIGHLIGHTER -> Color(state.activeBrushColorHex).copy(alpha = 0.45f * state.activeBrushOpacity)
                        else -> Color(state.activeBrushColorHex).copy(alpha = state.activeBrushOpacity)
                    }
                    Box(
                        modifier = Modifier
                            .size(previewSize)
                            .clip(CircleShape)
                            .background(dotColor)
                            .then(
                                if (state.activeBrushStyle == BrushStyle.ERASER) {
                                    Modifier.border(1.5.dp, Color.White, CircleShape)
                                } else Modifier
                            )
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                BrushStyle.entries.forEach { style ->
                    FilterChip(
                        selected = !state.isEyedropperActive && state.activeBrushStyle == style,
                        onClick = { viewModel.setBrushStyle(style) },
                        leadingIcon = if (style == BrushStyle.ERASER) {
                            { Icon(Icons.Rounded.AutoFixHigh, contentDescription = null, modifier = Modifier.size(16.dp)) }
                        } else null,
                        label = { Text(style.label) },
                        modifier = Modifier.testTag("draw_brush_${style.name.lowercase()}")
                    )
                }
                FilterChip(
                    selected = state.isEyedropperActive,
                    onClick = { viewModel.setEyedropperActive(!state.isEyedropperActive) },
                    leadingIcon = { Icon(Icons.Rounded.Colorize, contentDescription = "Eyedropper", modifier = Modifier.size(16.dp)) },
                    label = { Text("Pick") },
                    modifier = Modifier.testTag("draw_eyedropper_btn")
                )
                FilterChip(
                    selected = false,
                    enabled = strokeCount > 0,
                    onClick = { viewModel.undoLastStroke() },
                    label = { Text("Undo") },
                    modifier = Modifier.testTag("draw_undo_btn")
                )
                FilterChip(
                    selected = false,
                    enabled = state.canRedo,
                    onClick = { viewModel.redo() },
                    label = { Text("Redo") },
                    modifier = Modifier.testTag("draw_redo_btn")
                )
                FilterChip(
                    selected = false,
                    enabled = strokeCount > 0,
                    onClick = { viewModel.clearDrawing() },
                    label = { Text("Clear") },
                    modifier = Modifier.testTag("draw_clear_btn")
                )
            }
        }
        if (showColors) {
            item {
                ColorSwatchRow(
                    selectedHex = state.activeBrushColorHex,
                    onSelect = { viewModel.setBrushColor(it) }
                )
            }
        }
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        when (state.activeBrushStyle) {
                            BrushStyle.CENSOR_MOSAIC -> "Mosaic Block: ${(state.activeBrushWidth * 1000).toInt()}"
                            BrushStyle.ERASER -> "Eraser Size: ${(state.activeBrushWidth * 1000).toInt()}"
                            else -> "Size: ${(state.activeBrushWidth * 1000).toInt()}"
                        },
                        style = MaterialTheme.typography.labelSmall
                    )
                    Slider(
                        value = state.activeBrushWidth,
                        onValueChange = { viewModel.setBrushWidth(it) },
                        valueRange = 0.008f..0.08f
                    )
                }
                if (showColors) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Opacity: ${(state.activeBrushOpacity * 100).toInt()}%", style = MaterialTheme.typography.labelSmall)
                        Slider(
                            value = state.activeBrushOpacity,
                            onValueChange = { viewModel.setBrushOpacity(it) },
                            valueRange = 0.15f..1f
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun ShapeToolPanel(state: ImageEditorUiState, viewModel: ImageEditorViewModel) {
    val selShape = state.selectedShapeLayer
    LazyColumn(contentPadding = PaddingValues(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item {
            Text("Add Speech Bubbles, Arrows & Callout Shapes", style = MaterialTheme.typography.labelMedium, color = ElectricCyan)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                ShapeKind.entries.forEach { kind ->
                    FilterChip(
                        selected = selShape?.kind == kind,
                        onClick = {
                            if (selShape != null) viewModel.updateSelectedShape(recordUndo = true) { it.copy(kind = kind, name = kind.label) }
                            else viewModel.addShapeLayer(kind)
                        },
                        label = { Text(kind.label) }
                    )
                }
            }
        }
        if (selShape != null) {
            item {
                OutlinedTextField(
                    value = selShape.labelText,
                    onValueChange = { txt -> viewModel.updateSelectedShape { it.copy(labelText = txt) } },
                    label = { Text("Bubble / Shape Text") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth().testTag("shape_label_input")
                )
            }
            if (selShape.kind == ShapeKind.SPEECH_ROUND || selShape.kind == ShapeKind.SPEECH_THOUGHT) {
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("Tail:", style = MaterialTheme.typography.labelSmall, color = ElectricCyan)
                        BubbleTailDir.entries.forEach { dir ->
                            FilterChip(
                                selected = selShape.tailDir == dir,
                                onClick = { viewModel.updateSelectedShape(recordUndo = true) { it.copy(tailDir = dir) } },
                                label = { Text(dir.label) }
                            )
                        }
                    }
                }
            }
            item {
                Text("Fill Color", style = MaterialTheme.typography.labelSmall, color = ElectricCyan)
                ColorSwatchRow(
                    selectedHex = selShape.fillColorHex,
                    onSelect = { hex -> viewModel.updateSelectedShape(recordUndo = true) { it.copy(fillColorHex = hex) } },
                    dotSize = 26
                )
                Text("Outline & Text Color", style = MaterialTheme.typography.labelSmall, color = ElectricCyan)
                ColorSwatchRow(
                    selectedHex = selShape.strokeColorHex,
                    onSelect = { hex -> viewModel.updateSelectedShape(recordUndo = true) { it.copy(strokeColorHex = hex) } },
                    dotSize = 26
                )
                Text("Outline Width: ${selShape.strokeWidthPx.toInt()}px", style = MaterialTheme.typography.labelSmall)
                UndoableSlider(
                    value = selShape.strokeWidthPx,
                    onValueChange = { v -> viewModel.updateSelectedShape { it.copy(strokeWidthPx = v) } },
                    onGestureStart = { viewModel.beginGestureUndo() },
                    valueRange = 0f..18f
                )
            }
        } else {
            item {
                Text("Tap a shape above to place it, then tap it on canvas to edit its text, colors & tail.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
internal fun PhotoToolPanel(
    state: ImageEditorUiState,
    viewModel: ImageEditorViewModel,
    cutouts: List<CutoutItem> = emptyList(),
    onPickBasePhoto: () -> Unit,
    onPickOverlayPhoto: () -> Unit,
    onCameraCapture: () -> Unit,
    onOpenCutoutStudio: (String?) -> Unit = {},
    onInsertCutout: (CutoutItem) -> Unit = {}
) {
    val adj = state.document.baseAdjustments
    LazyColumn(contentPadding = PaddingValues(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                Button(onClick = onPickBasePhoto, modifier = Modifier.weight(1f), colors = ButtonDefaults.buttonColors(containerColor = ElectricViolet)) {
                    Icon(Icons.Rounded.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Base Photo")
                }
                Button(onClick = onCameraCapture, modifier = Modifier.weight(1f), colors = ButtonDefaults.buttonColors(containerColor = ElectricCyan, contentColor = Color(0xFF06161F))) {
                    Icon(Icons.Rounded.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Camera")
                }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                Button(
                    onClick = onPickOverlayPhoto,
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh)
                ) {
                    Text("Overlay Photo", color = MaterialTheme.colorScheme.onSurface, maxLines = 1)
                }
                Button(
                    onClick = {
                        val candidate = state.selectedImageOverlayLayer?.imageUriOrPath ?: state.document.baseImagePath
                        onOpenCutoutStudio(candidate)
                    },
                    modifier = Modifier.weight(1f).testTag("photo_open_cutout_studio_btn"),
                    colors = ButtonDefaults.buttonColors(containerColor = ElectricViolet.copy(alpha = 0.25f))
                ) {
                    Icon(Icons.Rounded.ContentCut, contentDescription = null, tint = ElectricCyan, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(5.dp))
                    Text("Cutout / BG", color = ElectricCyan, maxLines = 1)
                }
            }
        }
        if (cutouts.isNotEmpty()) {
            item {
                Text("My Cutouts (tap to insert)", style = MaterialTheme.typography.labelSmall, color = ElectricCyan)
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState())
                ) {
                    cutouts.forEach { item ->
                        Surface(
                            onClick = { onInsertCutout(item) },
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                coil.compose.AsyncImage(
                                    model = item.file,
                                    contentDescription = item.name,
                                    contentScale = androidx.compose.ui.layout.ContentScale.Fit,
                                    modifier = Modifier.size(34.dp).clip(RoundedCornerShape(6.dp)).background(Color(0xFF1F2533))
                                )
                                Text(item.name, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                FilterChip(
                    selected = state.isCropModeActive,
                    onClick = { viewModel.setCropModeActive(!state.isCropModeActive) },
                    leadingIcon = { Icon(Icons.Rounded.Crop, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    label = { Text(if (state.isCropModeActive) "Crop Frame ON" else "Crop Frame") },
                    modifier = Modifier.testTag("photo_crop_frame_btn")
                )
                FilterChip(selected = false, onClick = { viewModel.rotateBase90() }, leadingIcon = { Icon(Icons.Rounded.RotateRight, contentDescription = null, modifier = Modifier.size(16.dp)) }, label = { Text("Rotate 90°") })
                FilterChip(selected = false, onClick = { viewModel.flipBaseHorizontal() }, leadingIcon = { Icon(Icons.Rounded.Flip, contentDescription = null, modifier = Modifier.size(16.dp)) }, label = { Text("Flip H") })
                FilterChip(selected = false, onClick = { viewModel.flipBaseVertical() }, label = { Text("Flip V") })
                FilterChip(selected = false, onClick = { viewModel.resetCrop(); viewModel.setCropModeActive(false) }, label = { Text("Reset Crop") })
            }
        }
        item {
            Text("Quick Crop & Shape Cutout", style = MaterialTheme.typography.labelSmall, color = ElectricCyan)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                CropMaskShape.entries.forEach { shape ->
                    FilterChip(
                        selected = adj.cropMaskShape == shape,
                        onClick = { viewModel.applyCropPreset(shape) },
                        label = { Text(shape.label) },
                        modifier = Modifier.testTag("crop_preset_${shape.name.lowercase()}")
                    )
                }
            }
        }
        val selOverlay = state.selectedImageOverlayLayer
        if (selOverlay != null) {
            item {
                Text("Selected Overlay: Blend Mode", style = MaterialTheme.typography.labelSmall, color = ElectricCyan)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                    BlendModeOption.entries.forEach { mode ->
                        FilterChip(
                            selected = selOverlay.blendMode == mode,
                            onClick = { viewModel.updateSelectedImageOverlay(recordUndo = true) { it.copy(blendMode = mode) } },
                            label = { Text(mode.label) },
                            modifier = Modifier.testTag("overlay_blend_${mode.name.lowercase()}")
                        )
                    }
                }
            }
            item {
                Text("Overlay Brightness • Contrast • Corner Radius", style = MaterialTheme.typography.labelSmall)
                UndoableSlider(value = selOverlay.brightness, onValueChange = { v -> viewModel.updateSelectedImageOverlay { it.copy(brightness = v) } }, onGestureStart = { viewModel.beginGestureUndo() }, valueRange = -0.6f..0.6f)
                UndoableSlider(value = selOverlay.contrast, onValueChange = { v -> viewModel.updateSelectedImageOverlay { it.copy(contrast = v) } }, onGestureStart = { viewModel.beginGestureUndo() }, valueRange = 0.4f..2.0f)
                UndoableSlider(value = selOverlay.cornerRadiusPx, onValueChange = { v -> viewModel.updateSelectedImageOverlay { it.copy(cornerRadiusPx = v) } }, onGestureStart = { viewModel.beginGestureUndo() }, valueRange = 0f..90f)
            }
            item {
                Text("Overlay Perspective Skew (X / Y)", style = MaterialTheme.typography.labelSmall)
                UndoableSlider(value = selOverlay.skewX, onValueChange = { v -> viewModel.updateSelectedImageOverlay { it.copy(skewX = v) } }, onGestureStart = { viewModel.beginGestureUndo() }, valueRange = -0.6f..0.6f)
                UndoableSlider(value = selOverlay.skewY, onValueChange = { v -> viewModel.updateSelectedImageOverlay { it.copy(skewY = v) } }, onGestureStart = { viewModel.beginGestureUndo() }, valueRange = -0.4f..0.4f)
            }
            item {
                NudgeControlRow(viewModel = viewModel)
            }
        }
    }
}

@Composable
private fun NudgeControlRow(viewModel: ImageEditorViewModel) {
    val step = 0.008f
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text("Nudge:", style = MaterialTheme.typography.labelSmall, color = ElectricCyan)
        IconButton(onClick = { viewModel.nudgeSelectedLayer(-step, 0f) }) {
            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Nudge left", modifier = Modifier.size(18.dp))
        }
        IconButton(onClick = { viewModel.nudgeSelectedLayer(0f, -step) }) {
            Icon(Icons.Rounded.ArrowUpward, contentDescription = "Nudge up", modifier = Modifier.size(18.dp))
        }
        IconButton(onClick = { viewModel.nudgeSelectedLayer(0f, step) }) {
            Icon(Icons.Rounded.ArrowDownward, contentDescription = "Nudge down", modifier = Modifier.size(18.dp))
        }
        IconButton(onClick = { viewModel.nudgeSelectedLayer(step, 0f) }) {
            Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = "Nudge right", modifier = Modifier.size(18.dp))
        }
        FilterChip(
            selected = false,
            onClick = {
                val cur = viewModel.uiState.value.selectedLayer ?: return@FilterChip
                viewModel.nudgeSelectedLayer(0.5f - cur.x, 0.5f - cur.y)
            },
            leadingIcon = { Icon(Icons.Rounded.CenterFocusStrong, contentDescription = null, modifier = Modifier.size(16.dp)) },
            label = { Text("Center") },
            modifier = Modifier.testTag("layer_nudge_center_btn")
        )
    }
}

@Composable
internal fun AdjustToolPanel(state: ImageEditorUiState, viewModel: ImageEditorViewModel) {
    val adj = state.document.baseAdjustments
    LazyColumn(contentPadding = PaddingValues(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                ImageFilterPreset.entries.forEach { preset ->
                    FilterChip(selected = adj.filterPreset == preset, onClick = { viewModel.setFilterPreset(preset) }, label = { Text(preset.label) })
                }
            }
        }
        item {
            Text("Brightness", style = MaterialTheme.typography.labelSmall)
            UndoableSlider(value = adj.brightness, onValueChange = { v -> viewModel.updateAdjustments { it.copy(brightness = v) } }, onGestureStart = { viewModel.beginGestureUndo() }, valueRange = -0.6f..0.6f)
            Text("Contrast", style = MaterialTheme.typography.labelSmall)
            UndoableSlider(value = adj.contrast, onValueChange = { v -> viewModel.updateAdjustments { it.copy(contrast = v) } }, onGestureStart = { viewModel.beginGestureUndo() }, valueRange = 0.4f..2.0f)
            Text("Saturation", style = MaterialTheme.typography.labelSmall)
            UndoableSlider(value = adj.saturation, onValueChange = { v -> viewModel.updateAdjustments { it.copy(saturation = v) } }, onGestureStart = { viewModel.beginGestureUndo() }, valueRange = 0f..2.0f)
            Text("Blur", style = MaterialTheme.typography.labelSmall)
            UndoableSlider(value = adj.blurRadius, onValueChange = { v -> viewModel.updateAdjustments { it.copy(blurRadius = v) } }, onGestureStart = { viewModel.beginGestureUndo() }, valueRange = 0f..20f)
        }
    }
}

@Composable
private fun UndoableSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    onGestureStart: () -> Unit,
    valueRange: ClosedFloatingPointRange<Float>
) {
    var started by remember { mutableStateOf(false) }
    Slider(
        value = value,
        onValueChange = { next ->
            if (!started) {
                started = true
                onGestureStart()
            }
            onValueChange(next)
        },
        onValueChangeFinished = { started = false },
        valueRange = valueRange
    )
}

@Composable
internal fun CanvasToolPanel(
    state: ImageEditorUiState,
    viewModel: ImageEditorViewModel,
    onRequestSaveTemplate: () -> Unit
) {
    LazyColumn(contentPadding = PaddingValues(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Text("Canvas Aspect Ratio", style = MaterialTheme.typography.labelMedium, color = ElectricCyan)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                CanvasPresets.all.forEach { preset ->
                    FilterChip(
                        selected = state.document.canvasPresetId == preset.id,
                        onClick = { viewModel.setCanvasPreset(preset) },
                        label = { Text("${preset.shortLabel} ${preset.platform}") }
                    )
                }
            }
        }
        item {
            Text("Background Style & Color", style = MaterialTheme.typography.labelMedium, color = ElectricCyan)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                BackgroundStyle.entries.forEach { style ->
                    FilterChip(
                        selected = state.document.backgroundStyle == style,
                        onClick = { viewModel.setBackground(style, state.document.backgroundColorHex, state.document.backgroundEndColorHex) },
                        label = { Text(style.name.take(5)) }
                    )
                }
            }
            Spacer(Modifier.height(6.dp))
            ColorSwatchRow(
                selectedHex = state.document.backgroundColorHex,
                onSelect = { hex -> viewModel.setBackground(state.document.backgroundStyle, hex, state.document.backgroundEndColorHex) },
                dotSize = 32
            )
        }
        item {
            Button(
                onClick = onRequestSaveTemplate,
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Rounded.BookmarkAdd, contentDescription = null, tint = ElectricCyan, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Save Current Layout as Personal Template", color = MaterialTheme.colorScheme.onSurface)
            }
        }
    }
}

@Composable
internal fun LayersToolPanel(state: ImageEditorUiState, viewModel: ImageEditorViewModel) {
    val layers = state.document.layers.reversed()
    if (layers.isEmpty()) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("No layers yet. Add text, draw, or place shapes.", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        return
    }
    LazyColumn(contentPadding = PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        itemsIndexed(layers, key = { _, l -> l.id }) { _, layer ->
            val selected = layer.id == state.selectedLayerId
            Surface(
                onClick = { viewModel.selectLayer(layer.id) },
                shape = RoundedCornerShape(12.dp),
                color = if (selected) ElectricViolet.copy(alpha = 0.22f) else MaterialTheme.colorScheme.surfaceContainerHigh,
                border = if (selected) BorderStroke(1.dp, ElectricCyan) else null
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        layer.name,
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = { viewModel.moveLayerOrder(layer.id, +1) }) { Icon(Icons.Rounded.ArrowUpward, contentDescription = "Move up", modifier = Modifier.size(18.dp)) }
                    IconButton(onClick = { viewModel.moveLayerOrder(layer.id, -1) }) { Icon(Icons.Rounded.ArrowDownward, contentDescription = "Move down", modifier = Modifier.size(18.dp)) }
                    IconButton(onClick = { viewModel.toggleLayerVisibility(layer.id) }) {
                        Icon(if (layer.isVisible) Icons.Rounded.Visibility else Icons.Rounded.VisibilityOff, contentDescription = "Toggle visibility", modifier = Modifier.size(18.dp))
                    }
                    IconButton(onClick = { viewModel.toggleLayerLock(layer.id) }) {
                        Icon(if (layer.isLocked) Icons.Rounded.Lock else Icons.Rounded.LockOpen, contentDescription = "Toggle lock", modifier = Modifier.size(18.dp))
                    }
                    IconButton(onClick = { viewModel.duplicateLayer(layer.id) }) { Icon(Icons.Rounded.ContentCopy, contentDescription = "Duplicate", modifier = Modifier.size(18.dp)) }
                    IconButton(onClick = { viewModel.deleteLayer(layer.id) }) { Icon(Icons.Rounded.Delete, contentDescription = "Delete", tint = StudioCoral, modifier = Modifier.size(18.dp)) }
                }
            }
        }
    }
}

@Composable
private fun ColorSwatchRow(
    selectedHex: Long,
    onSelect: (Long) -> Unit,
    dotSize: Int = 30
) {
    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
        memeColorPalette.forEach { hex ->
            val isSelected = (selectedHex and 0x00FFFFFFL) == (hex and 0x00FFFFFFL)
            Box(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clickable { onSelect(hex) },
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(dotSize.dp)
                        .clip(CircleShape)
                        .background(Color(hex))
                        .then(
                            if (isSelected) Modifier.border(2.5.dp, ElectricCyan, CircleShape)
                            else Modifier.border(1.dp, Color.White.copy(alpha = 0.25f), CircleShape)
                        )
                )
            }
        }
    }
}
