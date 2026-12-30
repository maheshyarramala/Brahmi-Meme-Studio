package com.example.feature.imageeditor

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.FormatAlignLeft
import androidx.compose.material.icons.automirrored.rounded.FormatAlignRight
import androidx.compose.material.icons.automirrored.rounded.RotateRight
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.AlternateEmail
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.BlurOn
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.CenterFocusStrong
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Colorize
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.Crop
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DragHandle
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FitScreen
import androidx.compose.material.icons.rounded.Flip
import androidx.compose.material.icons.rounded.FormatAlignCenter
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material.icons.rounded.Texture
import androidx.compose.material.icons.rounded.VerticalAlignBottom
import androidx.compose.material.icons.rounded.VerticalAlignTop
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.ui.platform.LocalView
import com.example.ui.components.StudioHaptics
import com.example.ui.components.horizontalScrollFade
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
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
import com.example.domain.model.GradientScrimMode
import com.example.domain.model.ImageFilterPreset
import com.example.domain.model.OverlayMaskShape
import com.example.domain.model.ShapeKind
import com.example.domain.model.TextAlignMode
import com.example.ui.components.HexColorPickerDialog
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.StudioEmerald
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
    onPickTextTexture: () -> Unit = {},
    onOpenBadgeBuilder: () -> Unit = {}
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val presetFile = remember(context) { com.example.core.typography.TextStylePresetStore.presetFile(context.filesDir) }
    var userPresets by remember(presetFile) { mutableStateOf(com.example.core.typography.TextStylePresetStore.loadUserPresets(presetFile)) }
    var showSaveStyleDialog by remember { mutableStateOf(false) }
    var newStyleName by remember { mutableStateOf("") }
    var showAdvancedFx by remember { mutableStateOf(false) }

    val textLayer = state.selectedTextLayer
    var dialogueLang by remember { mutableStateOf("TE") }
    LazyColumn(contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        item {
            FadingChipRow(spacing = 8.dp) {
                FilterChip(selected = false, onClick = { viewModel.addTextLayer("TOP TEXT", y = 0.14f) }, label = { Text("+ Top") })
                FilterChip(selected = false, onClick = { viewModel.addTextLayer("BOTTOM TEXT", y = 0.86f) }, label = { Text("+ Bottom") })
                FilterChip(selected = false, onClick = { viewModel.addTextLayer("Caption", y = 0.5f) }, label = { Text("+ Free Text") })
                FilterChip(
                    selected = false,
                    onClick = onOpenBadgeBuilder,
                    leadingIcon = { Icon(Icons.Rounded.AlternateEmail, contentDescription = null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(16.dp)) },
                    label = { Text("Badge", maxLines = 1, softWrap = false) },
                    modifier = Modifier.testTag("text_watermark_badge_btn")
                )
                if (textLayer != null) {
                    FilterChip(
                        selected = false,
                        onClick = { viewModel.copySelectedTextStyle() },
                        leadingIcon = { Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(15.dp)) },
                        label = { Text("Copy Style", maxLines = 1, softWrap = false) },
                        modifier = Modifier.testTag("text_copy_style_btn")
                    )
                    if (state.copiedTextStyle != null) {
                        FilterChip(
                            selected = true,
                            onClick = { viewModel.pasteTextStyleToSelected() },
                            leadingIcon = { Icon(Icons.Rounded.ContentPaste, contentDescription = null, modifier = Modifier.size(15.dp)) },
                            label = { Text("Paste Style", maxLines = 1, softWrap = false) },
                            modifier = Modifier.testTag("text_paste_style_btn")
                        )
                    }
                }
                if (creatorHandle.isNotBlank()) {
                    FilterChip(
                        selected = false,
                        onClick = { viewModel.stampCreatorHandle(creatorHandle) },
                        label = { Text("Stamp ${if (creatorHandle.startsWith("@")) creatorHandle else "@$creatorHandle"}", maxLines = 1, softWrap = false) }
                    )
                }
            }
        }
        item {
            val dialogueScroll = rememberScrollState()
            val panelFade = MaterialTheme.colorScheme.surface
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScrollFade(dialogueScroll, panelFade)
                    .horizontalScroll(dialogueScroll)
            ) {
                Text("Dialogue:", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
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
                    label = { Text("Caption (tap words below or wrap *words* to highlight)") },
                    singleLine = false,
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth().testTag("img_text_input")
                )
                Text(
                    "Drag corners to resize • side edges to extend width",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
            // Tap-a-word inline two-tone highlighter strip
            val wordTokens = com.example.core.typography.InlineHighlightParser.tokenizeForToggle(textLayer.text)
            if (wordTokens.size >= 2) {
                item {
                    val hasHighlight = com.example.core.typography.InlineHighlightParser.hasHighlights(textLayer.text)
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.horizontalScroll(rememberScrollState())
                    ) {
                        Text(
                            "Highlight:",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.secondary,
                            maxLines = 1,
                            softWrap = false
                        )
                        wordTokens.forEachIndexed { idx, tok ->
                            FilterChip(
                                selected = tok.isHighlighted,
                                onClick = {
                                    viewModel.beginGestureUndo()
                                    val updated = com.example.core.typography.InlineHighlightParser.toggleToken(textLayer.text, idx)
                                    viewModel.updateSelectedText { it.copy(text = updated) }
                                },
                                label = {
                                    Text(
                                        tok.text,
                                        maxLines = 1,
                                        softWrap = false,
                                        color = if (tok.isHighlighted) Color(textLayer.highlightColorHex.toInt()) else MaterialTheme.colorScheme.onSurface
                                    )
                                },
                                modifier = Modifier.testTag("text_highlight_word_$idx")
                            )
                        }
                        if (hasHighlight) {
                            FilterChip(
                                selected = false,
                                onClick = {
                                    viewModel.beginGestureUndo()
                                    val cleared = com.example.core.typography.InlineHighlightParser.clearHighlights(textLayer.text)
                                    viewModel.updateSelectedText { it.copy(text = cleared) }
                                },
                                label = { Text("Clear", maxLines = 1, softWrap = false) },
                                modifier = Modifier.testTag("text_highlight_clear_btn")
                            )
                        }
                    }
                    if (hasHighlight && !textLayer.gradientEnabled && textLayer.textureImagePath.isNullOrBlank()) {
                        Spacer(Modifier.height(4.dp))
                        Text("Highlight Word Color", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                        ColorSwatchRow(
                            selectedHex = textLayer.highlightColorHex,
                            onSelect = { hex ->
                                viewModel.beginGestureUndo()
                                viewModel.updateSelectedText { it.copy(highlightColorHex = hex) }
                            },
                            dotSize = 26,
                            recentColors = state.recentColors,
                            onRecordRecent = { viewModel.recordRecentColor(it) },
                            onClearRecents = { viewModel.clearRecentColors() },
                            onEyedropper = { viewModel.setEyedropperActive(true, EyedropperTarget.TEXT_HIGHLIGHT) }
                        )
                    }
                }
            }
            // Saved Text Style Presets Strip
            item {
                val stylesScroll = rememberScrollState()
                val panelFade = MaterialTheme.colorScheme.surface
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScrollFade(stylesScroll, panelFade)
                        .horizontalScroll(stylesScroll)
                ) {
                    Text("Styles:", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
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
                                            .minimumInteractiveComponentSize()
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
                    Text("Font Family", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary)
                    FadingChipRow(spacing = 6.dp) {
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
                    Text("Text Color", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary)
                    ColorSwatchRow(
                        selectedHex = textLayer.textColorHex,
                        onSelect = { hex -> viewModel.updateSelectedText { it.copy(textColorHex = hex) } },
                        recentColors = state.recentColors,
                        onRecordRecent = { viewModel.recordRecentColor(it) },
                        onClearRecents = { viewModel.clearRecentColors() },
                        onEyedropper = { viewModel.setEyedropperActive(true, EyedropperTarget.TEXT_FILL) }
                    )
                }
                item {
                    Text("Size: ${textLayer.fontSizePx.toInt()}px • Outline: ${textLayer.strokeWidthPx.toInt()}px", style = MaterialTheme.typography.labelMedium)
                    UndoableSlider(
                        value = textLayer.fontSizePx,
                        onValueChange = { s -> viewModel.updateSelectedText { it.copy(fontSizePx = s) } },
                        onGestureStart = { viewModel.beginGestureUndo() },
                        valueRange = 28f..130f,
                        defaultValue = 68f,
                        resetEpsilon = 1f,
                        resetTestTag = "text_size_reset"
                    )
                    UndoableSlider(
                        value = textLayer.strokeWidthPx,
                        onValueChange = { s -> viewModel.updateSelectedText { it.copy(strokeWidthPx = s) } },
                        onGestureStart = { viewModel.beginGestureUndo() },
                        valueRange = 0f..22f,
                        defaultValue = 4f,
                        resetEpsilon = 0.5f,
                        resetTestTag = "text_outline_reset"
                    )
                }
                item {
                    FadingChipRow(spacing = 8.dp) {
                        FilterChip(selected = textLayer.isAllCaps, onClick = { viewModel.beginGestureUndo(); viewModel.updateSelectedText { it.copy(isAllCaps = !it.isAllCaps) } }, label = { Text("CAPS") })
                        FilterChip(selected = textLayer.isItalic, onClick = { viewModel.beginGestureUndo(); viewModel.updateSelectedText { it.copy(isItalic = !it.isItalic) } }, label = { Text("Italic") })
                        FilterChip(selected = textLayer.isUnderline, onClick = { viewModel.beginGestureUndo(); viewModel.updateSelectedText { it.copy(isUnderline = !it.isUnderline) } }, label = { Text("Underline") })
                        FilterChip(selected = textLayer.isHollow, onClick = { viewModel.beginGestureUndo(); viewModel.updateSelectedText { it.copy(isHollow = !it.isHollow) } }, label = { Text("Hollow") })
                        FilterChip(selected = textLayer.isVertical, onClick = { viewModel.beginGestureUndo(); viewModel.updateSelectedText { it.copy(isVertical = !it.isVertical) } }, label = { Text("Vertical") })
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
                        Text("Stroke Outline Color", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary)
                        ColorSwatchRow(
                            selectedHex = textLayer.strokeColorHex,
                            onSelect = { hex -> viewModel.updateSelectedText { it.copy(strokeColorHex = hex) } },
                            dotSize = 28,
                            recentColors = state.recentColors,
                            onRecordRecent = { viewModel.recordRecentColor(it) },
                            onClearRecents = { viewModel.clearRecentColors() },
                            onEyedropper = { viewModel.setEyedropperActive(true, EyedropperTarget.TEXT_STROKE) }
                        )
                    }
                }
                if (textLayer.gradientEnabled) {
                    item {
                        Text("Gradient End Color", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary)
                        ColorSwatchRow(
                            selectedHex = textLayer.gradientEndColorHex,
                            onSelect = { hex -> viewModel.updateSelectedText { it.copy(gradientEndColorHex = hex) } },
                            dotSize = 28,
                            recentColors = state.recentColors,
                            onRecordRecent = { viewModel.recordRecentColor(it) },
                            onClearRecents = { viewModel.clearRecentColors() },
                            onEyedropper = { viewModel.setEyedropperActive(true, EyedropperTarget.TEXT_GRADIENT) }
                        )
                    }
                }
                if (android.graphics.Color.alpha(textLayer.backgroundColorHex.toInt()) > 0) {
                    item {
                        Text("Background Pill • Roundness: ${textLayer.backgroundCornerPx.toInt()}px • Pad: ${textLayer.backgroundPaddingPx.toInt()}px", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary)
                        ColorSwatchRow(
                            selectedHex = textLayer.backgroundColorHex and 0x00FFFFFFL,
                            onSelect = { hex ->
                                val semiBg = (0xCCL shl 24) or (hex and 0x00FFFFFFL)
                                viewModel.updateSelectedText { it.copy(backgroundColorHex = semiBg) }
                            },
                            dotSize = 28,
                            recentColors = state.recentColors,
                            onRecordRecent = { viewModel.recordRecentColor(it) },
                            onClearRecents = { viewModel.clearRecentColors() },
                            onEyedropper = { viewModel.setEyedropperActive(true, EyedropperTarget.TEXT_BG) }
                        )
                        Text("Corner Roundness", style = MaterialTheme.typography.labelSmall)
                        UndoableSlider(
                            value = textLayer.backgroundCornerPx,
                            onValueChange = { r -> viewModel.updateSelectedText { it.copy(backgroundCornerPx = r) } },
                            onGestureStart = { viewModel.beginGestureUndo() },
                            valueRange = 0f..48f,
                            defaultValue = 14f,
                            resetTestTag = "text_corner_reset"
                        )
                        Text("Pill Padding", style = MaterialTheme.typography.labelSmall)
                        UndoableSlider(
                            value = textLayer.backgroundPaddingPx,
                            onValueChange = { p -> viewModel.updateSelectedText { it.copy(backgroundPaddingPx = p) } },
                            onGestureStart = { viewModel.beginGestureUndo() },
                            valueRange = 4f..48f,
                            defaultValue = 16f,
                            resetTestTag = "text_padding_reset"
                        )
                    }
                }
                item {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Opacity: ${(textLayer.opacity * 100).toInt()}% • Rotation: ${textLayer.rotationDeg.toInt()}°", style = MaterialTheme.typography.labelMedium)
                        if (kotlin.math.abs(textLayer.rotationDeg) >= 1f) {
                            FilterChip(
                                selected = false,
                                onClick = {
                                    viewModel.beginGestureUndo()
                                    viewModel.transformSelectedLayer(rotationDelta = -textLayer.rotationDeg)
                                },
                                label = { Text("Reset 0°") },
                                modifier = Modifier.testTag("text_reset_rotation_btn")
                            )
                        }
                    }
                    UndoableSlider(
                        value = textLayer.opacity,
                        onValueChange = { v -> viewModel.transformSelectedLayer(opacity = v) },
                        onGestureStart = { viewModel.beginGestureUndo() },
                        valueRange = 0.1f..1f,
                        defaultValue = 1f,
                        resetEpsilon = 0.02f,
                        resetTestTag = "text_opacity_reset"
                    )
                    UndoableSlider(
                        value = textLayer.rotationDeg.coerceIn(-180f, 180f),
                        onValueChange = { target ->
                            viewModel.transformSelectedLayer(rotationDelta = target - textLayer.rotationDeg)
                        },
                        onGestureStart = { viewModel.beginGestureUndo() },
                        valueRange = -180f..180f,
                        defaultValue = 0f,
                        resetEpsilon = 0.5f,
                        resetTestTag = "text_rotation_slider_reset"
                    )
                }
            } else {
                // Advanced 3D & FX (PixelLab-Style Typography + Spacing + Nudge)
                item {
                    val hasAnyFx = textLayer.depth3dPx > 0.5f || kotlin.math.abs(textLayer.curveDeg) >= 1f ||
                        textLayer.reflectionEnabled || textLayer.innerShadowEnabled ||
                        !textLayer.textureImagePath.isNullOrBlank() || textLayer.skewX != 0f || textLayer.skewY != 0f
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("PixelLab Effects", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary)
                        if (hasAnyFx) {
                            FilterChip(
                                selected = false,
                                onClick = {
                                    viewModel.beginGestureUndo()
                                    viewModel.updateSelectedText {
                                        it.copy(
                                            depth3dPx = 0f,
                                            curveDeg = 0f,
                                            reflectionEnabled = false,
                                            innerShadowEnabled = false,
                                            textureImagePath = null,
                                            skewX = 0f,
                                            skewY = 0f
                                        )
                                    }
                                },
                                label = { Text("Reset FX") },
                                modifier = Modifier.testTag("text_reset_fx_btn")
                            )
                        }
                    }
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
                        Text("3D Depth: ${textLayer.depth3dPx.toInt()}px • Angle: ${textLayer.depth3dAngleDeg.toInt()}°", style = MaterialTheme.typography.labelSmall)
                        UndoableSlider(
                            value = textLayer.depth3dPx,
                            onValueChange = { d -> viewModel.updateSelectedText { it.copy(depth3dPx = d) } },
                            onGestureStart = { viewModel.beginGestureUndo() },
                            valueRange = 0f..22f,
                            defaultValue = 0f,
                            resetEpsilon = 0.25f,
                            resetTestTag = "text_3d_depth_reset"
                        )
                        UndoableSlider(
                            value = textLayer.depth3dAngleDeg,
                            onValueChange = { a -> viewModel.updateSelectedText { it.copy(depth3dAngleDeg = a) } },
                            onGestureStart = { viewModel.beginGestureUndo() },
                            valueRange = -180f..180f,
                            defaultValue = 45f,
                            resetEpsilon = 0.5f,
                            resetTestTag = "text_3d_angle_reset"
                        )
                        Text("3D Extrude Color", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                        ColorSwatchRow(
                            selectedHex = textLayer.depth3dColorHex,
                            onSelect = { hex -> viewModel.updateSelectedText { it.copy(depth3dColorHex = hex) } },
                            dotSize = 26,
                            recentColors = state.recentColors,
                            onRecordRecent = { viewModel.recordRecentColor(it) },
                            onClearRecents = { viewModel.clearRecentColors() },
                            onEyedropper = { viewModel.setEyedropperActive(true, EyedropperTarget.TEXT_3D) }
                        )
                    }
                }
                if (textLayer.shadowEnabled) {
                    item {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                "Shadow / Glow: ${textLayer.shadowRadiusPx.toInt()}px (X:${textLayer.shadowOffsetX.toInt()}, Y:${textLayer.shadowOffsetY.toInt()})",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.secondary
                            )
                            FilterChip(
                                selected = textLayer.shadowOffsetX == 0f && textLayer.shadowOffsetY == 0f && textLayer.shadowRadiusPx >= 12f,
                                onClick = {
                                    viewModel.beginGestureUndo()
                                    viewModel.updateSelectedText {
                                        it.copy(
                                            shadowOffsetX = 0f,
                                            shadowOffsetY = 0f,
                                            shadowRadiusPx = 18f,
                                            shadowColorHex = 0xFF00D2FFL
                                        )
                                    }
                                },
                                label = { Text("Neon Glow") },
                                modifier = Modifier.testTag("text_shadow_glow_btn")
                            )
                        }
                        ColorSwatchRow(
                            selectedHex = textLayer.shadowColorHex,
                            onSelect = { hex ->
                                val opaque = (0xDDL shl 24) or (hex and 0x00FFFFFFL)
                                viewModel.beginGestureUndo()
                                viewModel.updateSelectedText { it.copy(shadowColorHex = opaque) }
                            },
                            dotSize = 24,
                            recentColors = state.recentColors,
                            onRecordRecent = { viewModel.recordRecentColor(it) },
                            onClearRecents = { viewModel.clearRecentColors() },
                            onEyedropper = { viewModel.setEyedropperActive(true, EyedropperTarget.TEXT_SHADOW) }
                        )
                        UndoableSlider(
                            value = textLayer.shadowRadiusPx,
                            onValueChange = { r -> viewModel.updateSelectedText { it.copy(shadowRadiusPx = r) } },
                            onGestureStart = { viewModel.beginGestureUndo() },
                            valueRange = 0f..28f,
                            defaultValue = 8f,
                            resetEpsilon = 0.5f,
                            resetTestTag = "text_shadow_radius_reset"
                        )
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Offset X: ${textLayer.shadowOffsetX.toInt()}", style = MaterialTheme.typography.labelSmall)
                                UndoableSlider(
                                    value = textLayer.shadowOffsetX,
                                    onValueChange = { x -> viewModel.updateSelectedText { it.copy(shadowOffsetX = x) } },
                                    onGestureStart = { viewModel.beginGestureUndo() },
                                    valueRange = -20f..20f,
                                    defaultValue = 2f,
                                    resetEpsilon = 0.5f
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Offset Y: ${textLayer.shadowOffsetY.toInt()}", style = MaterialTheme.typography.labelSmall)
                                UndoableSlider(
                                    value = textLayer.shadowOffsetY,
                                    onValueChange = { y -> viewModel.updateSelectedText { it.copy(shadowOffsetY = y) } },
                                    onGestureStart = { viewModel.beginGestureUndo() },
                                    valueRange = -20f..20f,
                                    defaultValue = 2f,
                                    resetEpsilon = 0.5f
                                )
                            }
                        }
                    }
                }
                if (kotlin.math.abs(textLayer.curveDeg) >= 1f) {
                    item {
                        Text("Arc Curve: ${textLayer.curveDeg.toInt()}°", style = MaterialTheme.typography.labelSmall)
                        UndoableSlider(
                            value = textLayer.curveDeg,
                            onValueChange = { c -> viewModel.updateSelectedText { it.copy(curveDeg = c) } },
                            onGestureStart = { viewModel.beginGestureUndo() },
                            valueRange = -180f..180f,
                            defaultValue = 0f,
                            resetEpsilon = 0.5f,
                            resetTestTag = "text_curve_reset"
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
                            valueRange = 0.1f..0.85f,
                            defaultValue = 0.35f,
                            resetEpsilon = 0.02f,
                            resetTestTag = "text_reflection_reset"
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
                            valueRange = 1f..16f,
                            defaultValue = 6f,
                            resetEpsilon = 0.25f,
                            resetTestTag = "text_inner_shadow_reset"
                        )
                    }
                }
                item {
                    Text(
                        "Letter Spacing: ${"%.2f".format(textLayer.letterSpacingEm)}em",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    UndoableSlider(
                        value = textLayer.letterSpacingEm,
                        onValueChange = { v -> viewModel.updateSelectedText { it.copy(letterSpacingEm = v) } },
                        onGestureStart = { viewModel.beginGestureUndo() },
                        valueRange = -0.05f..0.4f,
                        defaultValue = 0.02f,
                        resetEpsilon = 0.005f,
                        resetTestTag = "text_letter_spacing_reset"
                    )
                    Text(
                        "Line Height: ${"%.2f".format(textLayer.lineHeightMultiplier)}×",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    UndoableSlider(
                        value = textLayer.lineHeightMultiplier,
                        onValueChange = { v -> viewModel.updateSelectedText { it.copy(lineHeightMultiplier = v) } },
                        onGestureStart = { viewModel.beginGestureUndo() },
                        valueRange = 0.8f..2.2f,
                        defaultValue = 1.12f,
                        resetEpsilon = 0.02f,
                        resetTestTag = "text_line_height_reset"
                    )
                }
                item {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Perspective Skew (X: ${"%.2f".format(textLayer.skewX)}, Y: ${"%.2f".format(textLayer.skewY)})", style = MaterialTheme.typography.labelSmall)
                        if (textLayer.skewX != 0f || textLayer.skewY != 0f) {
                            FilterChip(selected = false, onClick = { viewModel.beginGestureUndo(); viewModel.updateSelectedText { it.copy(skewX = 0f, skewY = 0f) } }, label = { Text("Reset") })
                        }
                    }
                    UndoableSlider(
                        value = textLayer.skewX,
                        onValueChange = { v -> viewModel.updateSelectedText { it.copy(skewX = v) } },
                        onGestureStart = { viewModel.beginGestureUndo() },
                        valueRange = -0.6f..0.6f,
                        defaultValue = 0f,
                        resetEpsilon = 0.01f
                    )
                    UndoableSlider(
                        value = textLayer.skewY,
                        onValueChange = { v -> viewModel.updateSelectedText { it.copy(skewY = v) } },
                        onGestureStart = { viewModel.beginGestureUndo() },
                        valueRange = -0.4f..0.4f,
                        defaultValue = 0f,
                        resetEpsilon = 0.01f
                    )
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
                Column(
                    modifier = Modifier
                        .verticalScroll(rememberScrollState())
                        .imePadding()
                ) {
                    OutlinedTextField(
                        value = newStyleName,
                        onValueChange = { newStyleName = it },
                        label = { Text("Preset name (e.g. Brahmi Gold)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("text_style_name_input")
                    )
                }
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
    val showColors = state.activeBrushStyle != BrushStyle.ERASER &&
        state.activeBrushStyle != BrushStyle.CENSOR_MOSAIC &&
        state.activeBrushStyle != BrushStyle.CENSOR_BLUR &&
        state.activeBrushStyle != BrushStyle.CENSOR_REDACT &&
        state.activeBrushStyle != BrushStyle.SPOT_HEAL
    LazyColumn(contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
        item {
            val isEraserActive = !state.isEyedropperActive && state.activeBrushStyle == BrushStyle.ERASER
            val isHealActive = !state.isEyedropperActive && state.activeBrushStyle == BrushStyle.SPOT_HEAL
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    when {
                        state.isEyedropperActive -> "Eyedropper: Tap canvas to sample color"
                        isEraserActive && strokeCount == 0 -> "No ink strokes yet • Use Cutout/BG for photos"
                        isEraserActive -> "Eraser active • Rub over ink to erase ($strokeCount)"
                        isHealActive -> "Spot Heal • Paint over dots or logos"
                        else -> "Draw on canvas • 2 fingers zoom ($strokeCount)"
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = when {
                        isEraserActive -> StudioCoral
                        isHealActive -> ElectricCyan
                        else -> MaterialTheme.colorScheme.secondary
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                val previewSize = (state.activeBrushWidth * 420f).coerceIn(8f, 34f).dp
                Box(
                    modifier = Modifier.size(38.dp),
                    contentAlignment = Alignment.Center
                ) {
                    val dotColor = when (state.activeBrushStyle) {
                        BrushStyle.ERASER -> Color.White.copy(alpha = 0.25f)
                        BrushStyle.SPOT_HEAL -> ElectricCyan.copy(alpha = 0.35f)
                        BrushStyle.CENSOR_MOSAIC -> Color(0xFF7B87A8)
                        BrushStyle.CENSOR_BLUR -> Color(0xFF9FB8D6).copy(alpha = 0.65f)
                        BrushStyle.CENSOR_REDACT -> Color(0xFF0C0E14)
                        BrushStyle.HIGHLIGHTER -> Color(state.activeBrushColorHex).copy(alpha = 0.45f * state.activeBrushOpacity)
                        BrushStyle.NEON_GLOW -> Color.White.copy(alpha = 0.95f)
                        BrushStyle.RECTANGLE -> Color.Transparent
                        else -> Color(state.activeBrushColorHex).copy(alpha = state.activeBrushOpacity)
                    }
                    val previewShape = if (state.activeBrushStyle == BrushStyle.RECTANGLE || state.activeBrushStyle == BrushStyle.CENSOR_REDACT) RoundedCornerShape(4.dp) else CircleShape
                    Box(
                        modifier = Modifier
                            .size(previewSize)
                            .clip(previewShape)
                            .background(dotColor)
                            .then(
                                when (state.activeBrushStyle) {
                                    BrushStyle.ERASER -> Modifier.border(1.5.dp, StudioCoral, CircleShape)
                                    BrushStyle.SPOT_HEAL -> Modifier.border(1.5.dp, ElectricCyan, CircleShape)
                                    BrushStyle.NEON_GLOW -> Modifier.border(3.dp, Color(state.activeBrushColorHex).copy(alpha = 0.85f), CircleShape)
                                    BrushStyle.RECTANGLE -> Modifier.border(2.dp, Color(state.activeBrushColorHex).copy(alpha = state.activeBrushOpacity), previewShape)
                                    else -> Modifier
                                }
                            )
                    )
                }
            }
            // Pinned always-visible action row so Eraser, Pick, Undo, Redo, and Clear never hide off-screen
            val pinnedActionScroll = rememberScrollState()
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScrollFade(pinnedActionScroll, MaterialTheme.colorScheme.surface)
                    .horizontalScroll(pinnedActionScroll)
            ) {
                FilterChip(
                    selected = isEraserActive,
                    onClick = {
                        viewModel.setBrushStyle(if (isEraserActive) BrushStyle.PEN else BrushStyle.ERASER)
                    },
                    leadingIcon = {
                        Icon(
                            Icons.Rounded.AutoFixHigh,
                            contentDescription = "Erase ink strokes",
                            tint = if (isEraserActive) StudioCoral else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    label = { Text("Eraser", maxLines = 1, softWrap = false) },
                    modifier = Modifier.testTag("draw_brush_eraser")
                )
                FilterChip(
                    selected = state.isEyedropperActive,
                    onClick = { viewModel.setEyedropperActive(!state.isEyedropperActive) },
                    leadingIcon = { Icon(Icons.Rounded.Colorize, contentDescription = "Eyedropper", modifier = Modifier.size(16.dp)) },
                    label = { Text("Pick", maxLines = 1, softWrap = false) },
                    modifier = Modifier.testTag("draw_eyedropper_btn")
                )
                FilterChip(
                    selected = state.isCloneStampMode,
                    onClick = { viewModel.setCloneStampMode(!state.isCloneStampMode) },
                    leadingIcon = { Icon(Icons.Rounded.ContentCopy, contentDescription = "Clone Stamp", modifier = Modifier.size(16.dp)) },
                    label = { Text("Clone", maxLines = 1, softWrap = false) },
                    modifier = Modifier.testTag("draw_clone_stamp_btn")
                )
                FilterChip(
                    selected = false,
                    enabled = strokeCount > 0,
                    onClick = { viewModel.undoLastStroke() },
                    label = { Text("Undo", maxLines = 1, softWrap = false) },
                    modifier = Modifier.testTag("draw_undo_btn")
                )
                FilterChip(
                    selected = false,
                    enabled = state.canRedo,
                    onClick = { viewModel.redo() },
                    label = { Text("Redo", maxLines = 1, softWrap = false) },
                    modifier = Modifier.testTag("draw_redo_btn")
                )
                FilterChip(
                    selected = false,
                    enabled = strokeCount > 0,
                    onClick = { viewModel.clearDrawing() },
                    label = { Text("Clear", maxLines = 1, softWrap = false) },
                    modifier = Modifier.testTag("draw_clear_btn")
                )
            }
            if (state.isCloneStampMode) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
                ) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                if (state.cloneSourceXNorm == null) "Clone Stamp: Tap photo to set source"
                                else "Clone Stamp: Drag photo to paint",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.secondary
                            )
                            if (state.cloneSourceXNorm != null) {
                                TextButton(onClick = { viewModel.setCloneStampMode(true); viewModel.setCloneSourcePoint(0.5f, 0.5f) }) {
                                    Text("Center Src", maxLines = 1)
                                }
                            }
                        }
                        Text("Size: ${(state.cloneRadiusFraction * 100).toInt()}%", style = MaterialTheme.typography.labelSmall)
                        Slider(
                            value = state.cloneRadiusFraction,
                            onValueChange = { viewModel.setCloneParams(radiusFraction = it) },
                            valueRange = 0.02f..0.22f
                        )
                        Text("Hardness: ${(state.cloneHardness * 100).toInt()}%  •  Opacity: ${(state.cloneOpacity * 100).toInt()}%", style = MaterialTheme.typography.labelSmall)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Slider(
                                value = state.cloneHardness,
                                onValueChange = { viewModel.setCloneParams(hardness = it) },
                                valueRange = 0f..1f,
                                modifier = Modifier.weight(1f)
                            )
                            Slider(
                                value = state.cloneOpacity,
                                onValueChange = { viewModel.setCloneParams(opacity = it) },
                                valueRange = 0.1f..1f,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
            val brushScroll = rememberScrollState()
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScrollFade(brushScroll, MaterialTheme.colorScheme.surface)
                    .horizontalScroll(brushScroll)
            ) {
                BrushStyle.entries.filter { it != BrushStyle.ERASER }.forEach { style ->
                    FilterChip(
                        selected = !state.isEyedropperActive && state.activeBrushStyle == style,
                        onClick = { viewModel.setBrushStyle(style) },
                        label = { Text(style.label, maxLines = 1, softWrap = false) },
                        modifier = Modifier.testTag("draw_brush_${style.name.lowercase()}")
                    )
                }
            }
        }
        if (showColors) {
            item {
                val activeHexRgb = state.activeBrushColorHex and 0x00FFFFFFL
                val isCustomColor = memeColorPalette.none { (it and 0x00FFFFFFL) == activeHexRgb }
                ColorSwatchRow(
                    selectedHex = state.activeBrushColorHex,
                    onSelect = { viewModel.setBrushColor(it) },
                    extraCustomHex = if (isCustomColor) state.activeBrushColorHex else null,
                    recentColors = state.recentColors,
                    onRecordRecent = { viewModel.recordRecentColor(it) },
                    onClearRecents = { viewModel.clearRecentColors() },
                    onEyedropper = { viewModel.setEyedropperActive(true, EyedropperTarget.BRUSH) }
                )
            }
        }
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        when (state.activeBrushStyle) {
                            BrushStyle.CENSOR_MOSAIC -> "Mosaic Block: ${(state.activeBrushWidth * 1000).toInt()}"
                            BrushStyle.CENSOR_BLUR -> "Blur Width: ${(state.activeBrushWidth * 1000).toInt()}"
                            BrushStyle.CENSOR_REDACT -> "Bar Padding: ${(state.activeBrushWidth * 1000).toInt()}"
                            BrushStyle.ERASER -> "Eraser Size: ${(state.activeBrushWidth * 1000).toInt()}"
                            BrushStyle.SPOT_HEAL -> "Heal Size: ${(state.activeBrushWidth * 1000).toInt()}"
                            else -> "Size: ${(state.activeBrushWidth * 1000).toInt()}"
                        },
                        style = MaterialTheme.typography.labelSmall
                    )
                    UndoableSlider(
                        value = state.activeBrushWidth,
                        onValueChange = { viewModel.setBrushWidth(it) },
                        onGestureStart = {},
                        valueRange = 0.008f..0.08f,
                        defaultValue = 0.018f,
                        resetEpsilon = 0.001f,
                        resetTestTag = "draw_reset_size"
                    )
                }
                if (showColors || state.activeBrushStyle == BrushStyle.CENSOR_MOSAIC || state.activeBrushStyle == BrushStyle.CENSOR_BLUR) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Opacity: ${(state.activeBrushOpacity * 100).toInt()}%", style = MaterialTheme.typography.labelSmall)
                        UndoableSlider(
                            value = state.activeBrushOpacity,
                            onValueChange = { viewModel.setBrushOpacity(it) },
                            onGestureStart = {},
                            valueRange = 0.15f..1f,
                            defaultValue = 1f,
                            resetTestTag = "draw_reset_opacity"
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun ShapeToolPanel(
    state: ImageEditorUiState,
    viewModel: ImageEditorViewModel,
    fonts: List<AppFont> = emptyList()
) {
    val selShape = state.selectedShapeLayer
    val reactionStamps = remember {
        com.example.data.local.StickerCatalogData.allStickers.filter {
            it.category == com.example.domain.model.StickerCategory.REACTIONS
        }
    }
    LazyColumn(contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
        item {
            Text("One-Tap Comic Bubbles", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary)
            Spacer(Modifier.height(4.dp))
            FadingChipRow(spacing = 8.dp) {
                com.example.data.local.BubblePresetCatalog.comicBubbles.forEach { preset ->
                    BubblePresetCard(
                        preset = preset,
                        testTag = "bubble_preset_${preset.id}",
                        onClick = { viewModel.addBubblePreset(preset) }
                    )
                }
            }
        }
        item {
            Text("Quick Callout Badges (1-Tap)", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary)
            Spacer(Modifier.height(4.dp))
            FadingChipRow(spacing = 8.dp) {
                com.example.data.local.BubblePresetCatalog.quickCallouts.forEach { preset ->
                    BubblePresetCard(
                        preset = preset,
                        testTag = "callout_preset_${preset.id}",
                        onClick = { viewModel.addBubblePreset(preset) }
                    )
                }
            }
        }
        item {
            Text("Quick Reaction Stamps", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary)
            Spacer(Modifier.height(4.dp))
            FadingChipRow(spacing = 8.dp) {
                reactionStamps.forEach { stamp ->
                    val bgColor = Color(stamp.primaryColorHex.toInt())
                    val fgColor = Color(stamp.secondaryColorHex.toInt())
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = bgColor,
                        border = BorderStroke(1.5.dp, fgColor.copy(alpha = 0.7f)),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clickable { viewModel.addQuickReactionStamp(stamp.id, stamp.name) }
                            .testTag("quick_reaction_stamp_${stamp.id}")
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                        ) {
                            Text(
                                text = stamp.glyphOrTag,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = androidx.compose.ui.text.font.FontWeight.ExtraBold,
                                color = fgColor,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
        item {
            Text("Add Speech Bubbles, Arrows & Callout Shapes", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary)
            FadingChipRow(spacing = 8.dp) {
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
                Spacer(Modifier.height(4.dp))
                FadingChipRow(spacing = 6.dp) {
                    FilterChip(
                        selected = false,
                        onClick = { viewModel.copySelectedShapeStyle() },
                        leadingIcon = { Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(15.dp)) },
                        label = { Text("Copy Style", maxLines = 1, softWrap = false) },
                        modifier = Modifier.testTag("shape_copy_style_btn")
                    )
                    if (state.copiedShapeStyle != null) {
                        FilterChip(
                            selected = true,
                            onClick = { viewModel.pasteShapeStyleToSelected() },
                            leadingIcon = { Icon(Icons.Rounded.ContentPaste, contentDescription = null, modifier = Modifier.size(15.dp)) },
                            label = { Text("Paste Style", maxLines = 1, softWrap = false) },
                            modifier = Modifier.testTag("shape_paste_style_btn")
                        )
                    }
                }
            }
            item {
                Text("Restyle Selected (keeps text)", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                FadingChipRow(spacing = 6.dp) {
                    com.example.data.local.BubblePresetCatalog.comicBubbles.forEach { preset ->
                        FilterChip(
                            selected = selShape.kind == preset.kind && selShape.fillColorHex == preset.fillColorHex,
                            onClick = { viewModel.applyBubblePresetToSelected(preset) },
                            label = { Text(preset.title) },
                            modifier = Modifier.testTag("bubble_restyle_${preset.id}")
                        )
                    }
                }
            }
            if (selShape.kind == ShapeKind.SPEECH_ROUND || selShape.kind == ShapeKind.SPEECH_THOUGHT) {
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("Tail:", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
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
                Text("Fill Color", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                ColorSwatchRow(
                    selectedHex = selShape.fillColorHex,
                    onSelect = { hex -> viewModel.updateSelectedShape(recordUndo = true) { it.copy(fillColorHex = hex) } },
                    dotSize = 26,
                    recentColors = state.recentColors,
                    onRecordRecent = { viewModel.recordRecentColor(it) },
                    onClearRecents = { viewModel.clearRecentColors() },
                    onEyedropper = { viewModel.setEyedropperActive(true, EyedropperTarget.SHAPE_FILL) }
                )
                Text("Outline Color", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                ColorSwatchRow(
                    selectedHex = selShape.strokeColorHex,
                    onSelect = { hex -> viewModel.updateSelectedShape(recordUndo = true) { it.copy(strokeColorHex = hex) } },
                    dotSize = 26,
                    recentColors = state.recentColors,
                    onRecordRecent = { viewModel.recordRecentColor(it) },
                    onClearRecents = { viewModel.clearRecentColors() },
                    onEyedropper = { viewModel.setEyedropperActive(true, EyedropperTarget.SHAPE_STROKE) }
                )
                if (selShape.labelText.isNotBlank()) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Bubble Text Color", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                        if (android.graphics.Color.alpha(selShape.labelColorHex.toInt()) > 0) {
                            FilterChip(
                                selected = false,
                                onClick = { viewModel.updateSelectedShape(recordUndo = true) { it.copy(labelColorHex = 0L) } },
                                label = { Text("Auto") }
                            )
                        }
                    }
                    ColorSwatchRow(
                        selectedHex = if (android.graphics.Color.alpha(selShape.labelColorHex.toInt()) > 0) selShape.labelColorHex else selShape.strokeColorHex,
                        onSelect = { hex -> viewModel.updateSelectedShape(recordUndo = true) { it.copy(labelColorHex = hex) } },
                        dotSize = 26,
                        recentColors = state.recentColors,
                        onRecordRecent = { viewModel.recordRecentColor(it) },
                        onClearRecents = { viewModel.clearRecentColors() },
                        onEyedropper = { viewModel.setEyedropperActive(true, EyedropperTarget.SHAPE_LABEL) }
                    )
                    if (fonts.isNotEmpty()) {
                        Text("Bubble Font", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                        FadingChipRow(spacing = 6.dp) {
                            fonts.forEach { f ->
                                FilterChip(
                                    selected = selShape.labelFontId == f.id,
                                    onClick = { viewModel.updateSelectedShape(recordUndo = true) { it.copy(labelFontId = f.id) } },
                                    label = { Text(f.displayName) }
                                )
                            }
                        }
                    }
                }
                Text("Width: ${(selShape.widthFraction * 100).toInt()}% • Height: ${(selShape.heightFraction * 100).toInt()}%", style = MaterialTheme.typography.labelSmall)
                UndoableSlider(
                    value = selShape.widthFraction.coerceIn(0.16f, 0.92f),
                    onValueChange = { v -> viewModel.updateSelectedShape { it.copy(widthFraction = v) } },
                    onGestureStart = { viewModel.beginGestureUndo() },
                    valueRange = 0.16f..0.92f,
                    defaultValue = 0.36f,
                    resetEpsilon = 0.01f,
                    resetTestTag = "shape_width_reset"
                )
                UndoableSlider(
                    value = selShape.heightFraction.coerceIn(0.08f, 0.55f),
                    onValueChange = { v -> viewModel.updateSelectedShape { it.copy(heightFraction = v) } },
                    onGestureStart = { viewModel.beginGestureUndo() },
                    valueRange = 0.08f..0.55f,
                    defaultValue = 0.18f,
                    resetEpsilon = 0.01f,
                    resetTestTag = "shape_height_reset"
                )
                Text("Outline Width: ${selShape.strokeWidthPx.toInt()}px", style = MaterialTheme.typography.labelSmall)
                UndoableSlider(
                    value = selShape.strokeWidthPx,
                    onValueChange = { v -> viewModel.updateSelectedShape { it.copy(strokeWidthPx = v) } },
                    onGestureStart = { viewModel.beginGestureUndo() },
                    valueRange = 0f..18f,
                    defaultValue = 6f,
                    resetEpsilon = 0.5f,
                    resetTestTag = "shape_outline_reset"
                )
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Opacity: ${(selShape.opacity * 100).toInt()}% • Rotation: ${selShape.rotationDeg.toInt()}°", style = MaterialTheme.typography.labelSmall)
                    if (kotlin.math.abs(selShape.rotationDeg) >= 1f) {
                        FilterChip(
                            selected = false,
                            onClick = {
                                viewModel.beginGestureUndo()
                                viewModel.transformSelectedLayer(rotationDelta = -selShape.rotationDeg)
                            },
                            label = { Text("Reset 0°") }
                        )
                    }
                }
                UndoableSlider(
                    value = selShape.opacity,
                    onValueChange = { v -> viewModel.transformSelectedLayer(opacity = v) },
                    onGestureStart = { viewModel.beginGestureUndo() },
                    valueRange = 0.15f..1f,
                    defaultValue = 1f,
                    resetEpsilon = 0.02f,
                    resetTestTag = "shape_opacity_reset"
                )
                UndoableSlider(
                    value = selShape.rotationDeg.coerceIn(-180f, 180f),
                    onValueChange = { target -> viewModel.transformSelectedLayer(rotationDelta = target - selShape.rotationDeg) },
                    onGestureStart = { viewModel.beginGestureUndo() },
                    valueRange = -180f..180f,
                    defaultValue = 0f,
                    resetEpsilon = 0.5f,
                    resetTestTag = "shape_rotation_reset"
                )
            }
            item {
                NudgeControlRow(viewModel = viewModel)
            }
        } else {
            item {
                Text("Tap a comic bubble, callout badge, or stamp above to place it instantly, then edit its text, colors, size & tail.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun BubblePresetCard(
    preset: com.example.data.local.BubblePreset,
    testTag: String,
    onClick: () -> Unit
) {
    val fill = Color(preset.fillColorHex.toInt())
    val stroke = Color(preset.strokeColorHex.toInt())
    val textColor = if (android.graphics.Color.alpha(preset.labelColorHex.toInt()) > 0) {
        Color(preset.labelColorHex.toInt())
    } else {
        stroke
    }
    val cornerRadius = when (preset.kind) {
        ShapeKind.RECTANGLE -> 4.dp
        ShapeKind.SPEECH_THOUGHT -> 22.dp
        ShapeKind.SPEECH_ROUND -> 16.dp
        else -> 12.dp
    }
    Surface(
        shape = RoundedCornerShape(cornerRadius),
        color = fill,
        border = BorderStroke(2.dp, stroke),
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
        ) {
            Text(
                text = preset.labelText,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = androidx.compose.ui.text.font.FontWeight.ExtraBold,
                color = textColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = preset.title,
                style = MaterialTheme.typography.labelSmall,
                color = textColor.copy(alpha = 0.72f),
                maxLines = 1
            )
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
    onOpenStickerLibrary: () -> Unit = {},
    onInsertCutout: (CutoutItem) -> Unit = {},
    onPickSlotPhoto: (String) -> Unit = {}
) {
    val adj = state.document.baseAdjustments
    val photoSlots = state.document.photoSlots
    val activeSlot = photoSlots.find { it.id == state.selectedSlotId } ?: photoSlots.firstOrNull()
    val otherFilledSlot = if (activeSlot != null) {
        photoSlots.firstOrNull { it.id != activeSlot.id && !it.imagePath.isNullOrBlank() }
    } else null
    LazyColumn(contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        if (photoSlots.isNotEmpty() && activeSlot != null) {
            item {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                "Template Photo Slots (${photoSlots.count { !it.imagePath.isNullOrBlank() }}/${photoSlots.size})",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.secondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.horizontalScroll(rememberScrollState())
                        ) {
                            photoSlots.forEach { slot ->
                                val isFilled = !slot.imagePath.isNullOrBlank()
                                val isSelected = slot.id == activeSlot.id
                                FilterChip(
                                    selected = isSelected,
                                    onClick = { viewModel.selectPhotoSlot(slot.id) },
                                    leadingIcon = {
                                        Icon(
                                            if (isFilled) Icons.Rounded.CheckCircle else Icons.Rounded.AddPhotoAlternate,
                                            contentDescription = null,
                                            tint = if (isFilled) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    },
                                    label = {
                                        Text(
                                            text = if (isFilled) "${slot.label} •" else slot.label,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    },
                                    modifier = Modifier.testTag("photo_slot_chip_${slot.id}")
                                )
                            }
                        }
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            val isActiveFilled = !activeSlot.imagePath.isNullOrBlank()
                            Button(
                                onClick = { onPickSlotPhoto(activeSlot.id) },
                                modifier = Modifier.weight(1f).testTag("photo_slot_pick_btn"),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = ElectricCyan,
                                    contentColor = Color(0xFF06161F)
                                )
                            ) {
                                Icon(Icons.Rounded.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    if (isActiveFilled) "Replace ${activeSlot.label}" else "Fill ${activeSlot.label}",
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (isActiveFilled && otherFilledSlot != null) {
                                IconButton(
                                    onClick = { viewModel.swapPhotoSlots(activeSlot.id, otherFilledSlot.id) },
                                    modifier = Modifier.testTag("photo_slot_swap_btn")
                                ) {
                                    Icon(
                                        Icons.Rounded.SwapHoriz,
                                        contentDescription = "Swap with ${otherFilledSlot.label}",
                                        tint = MaterialTheme.colorScheme.secondary
                                    )
                                }
                            }
                            if (isActiveFilled) {
                                IconButton(
                                    onClick = { viewModel.clearPhotoSlot(activeSlot.id) },
                                    modifier = Modifier.testTag("photo_slot_clear_btn")
                                ) {
                                    Icon(
                                        Icons.Rounded.Delete,
                                        contentDescription = "Clear ${activeSlot.label}",
                                        tint = StudioCoral
                                    )
                                }
                            }
                        }
                        if (!activeSlot.imagePath.isNullOrBlank()) {
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text("Slot Zoom", style = MaterialTheme.typography.labelSmall)
                                    Text("${"%.2f".format(activeSlot.zoom)}x", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                                }
                                UndoableSlider(
                                    value = activeSlot.zoom,
                                    onValueChange = { viewModel.updatePhotoSlotTransform(activeSlot.id, zoom = it) },
                                    onGestureStart = { viewModel.beginGestureUndo() },
                                    valueRange = 1f..3.5f
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text("Pan X", style = MaterialTheme.typography.labelSmall)
                                    Text("${(activeSlot.panX * 100).toInt()}%", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                                }
                                UndoableSlider(
                                    value = activeSlot.panX,
                                    onValueChange = { viewModel.updatePhotoSlotTransform(activeSlot.id, panX = it) },
                                    onGestureStart = { viewModel.beginGestureUndo() },
                                    valueRange = -1f..1f
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text("Pan Y", style = MaterialTheme.typography.labelSmall)
                                    Text("${(activeSlot.panY * 100).toInt()}%", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                                }
                                UndoableSlider(
                                    value = activeSlot.panY,
                                    onValueChange = { viewModel.updatePhotoSlotTransform(activeSlot.id, panY = it) },
                                    onGestureStart = { viewModel.beginGestureUndo() },
                                    valueRange = -1f..1f
                                )
                            }
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                FilterChip(
                                    selected = false,
                                    onClick = {
                                        viewModel.updatePhotoSlotTransform(
                                            activeSlot.id,
                                            zoom = 1f,
                                            panX = 0f,
                                            panY = 0f,
                                            recordUndo = true
                                        )
                                    },
                                    label = { Text("Reset Fit", maxLines = 1, softWrap = false) }
                                )
                                if (activeSlot.label.contains("Post", ignoreCase = true) ||
                                    activeSlot.label.contains("Screenshot", ignoreCase = true)
                                ) {
                                    Text(
                                        "Tip: Hide sample text in Layers when using a screenshot.",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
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
                    Icon(Icons.Rounded.ContentCut, contentDescription = null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(5.dp))
                    Text("Cutout / BG", color = MaterialTheme.colorScheme.secondary, maxLines = 1)
                }
            }
            Spacer(Modifier.height(6.dp))
            Button(
                onClick = onOpenStickerLibrary,
                modifier = Modifier.fillMaxWidth().testTag("photo_open_sticker_library_btn"),
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh)
            ) {
                Icon(Icons.Rounded.Category, contentDescription = null, tint = ElectricCyan, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("My Custom Stickers (PNG / WebP)", color = MaterialTheme.colorScheme.onSurface, maxLines = 1)
            }
        }
        if (cutouts.isNotEmpty()) {
            item {
                Text("My Cutouts (tap to insert)", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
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
                                    modifier = Modifier.size(34.dp).clip(RoundedCornerShape(6.dp)).background(MaterialTheme.colorScheme.surfaceContainerLowest)
                                )
                                Text(item.name, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            }
        }
        item {
            FadingChipRow(spacing = 8.dp) {
                val hasBasePhoto = !state.document.baseImagePath.isNullOrBlank() || !state.document.baseDrawableName.isNullOrBlank()
                val cropChipLabel = when {
                    state.isCropModeActive -> "Cropping..."
                    !hasBasePhoto && state.selectedImageOverlayLayer != null -> "Crop Overlay"
                    else -> "Crop Frame"
                }
                FilterChip(
                    selected = state.isCropModeActive,
                    onClick = { viewModel.setCropModeActive(!state.isCropModeActive) },
                    leadingIcon = { Icon(Icons.Rounded.Crop, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    label = { Text(cropChipLabel) },
                    modifier = Modifier.testTag("photo_crop_frame_btn")
                )
                if (hasBasePhoto) {
                    FilterChip(
                        selected = adj.blurFillBackground,
                        onClick = {
                            viewModel.beginGestureUndo()
                            viewModel.updateAdjustments { it.copy(blurFillBackground = !it.blurFillBackground) }
                        },
                        leadingIcon = { Icon(Icons.Rounded.BlurOn, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        label = { Text("Blur-Fill", maxLines = 1, softWrap = false) },
                        modifier = Modifier.testTag("photo_blur_fill_btn")
                    )
                    FilterChip(
                        selected = false,
                        onClick = {
                            viewModel.clearBasePhotoToColor(
                                style = state.document.backgroundStyle,
                                startHex = state.document.backgroundColorHex,
                                endHex = state.document.backgroundEndColorHex
                            )
                            viewModel.selectTool("CANVAS")
                        },
                        leadingIcon = { Icon(Icons.Rounded.Delete, contentDescription = null, tint = StudioCoral, modifier = Modifier.size(16.dp)) },
                        label = { Text("Empty Color", maxLines = 1, softWrap = false) },
                        modifier = Modifier.testTag("photo_empty_bg_btn")
                    )
                }
                FilterChip(selected = false, onClick = { viewModel.rotateBase90() }, leadingIcon = { Icon(Icons.AutoMirrored.Rounded.RotateRight, contentDescription = null, modifier = Modifier.size(16.dp)) }, label = { Text("Rotate 90°") })
                FilterChip(selected = false, onClick = { viewModel.flipBaseHorizontal() }, leadingIcon = { Icon(Icons.Rounded.Flip, contentDescription = null, modifier = Modifier.size(16.dp)) }, label = { Text("Flip H") })
                FilterChip(selected = false, onClick = { viewModel.flipBaseVertical() }, label = { Text("Flip V") })
                FilterChip(selected = false, onClick = { viewModel.resetCrop(); viewModel.setCropModeActive(false) }, label = { Text("Reset Crop") })
            }
            if (adj.blurFillBackground) {
                Spacer(Modifier.height(4.dp))
                Text("Blur-Fill Strength: ${(adj.blurFillStrength * 100).toInt()}%", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                UndoableSlider(
                    value = adj.blurFillStrength,
                    onValueChange = { v -> viewModel.updateAdjustments { it.copy(blurFillStrength = v) } },
                    onGestureStart = { viewModel.beginGestureUndo() },
                    valueRange = 0.15f..1f,
                    defaultValue = 0.65f,
                    resetTestTag = "photo_reset_blur_fill"
                )
            }
        }
        item {
            Text("Frame Shape", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
            val frameShapes = remember {
                listOf(
                    CropMaskShape.NONE to "Rect",
                    CropMaskShape.CIRCLE to "Circle",
                    CropMaskShape.ROUNDED to "Rounded"
                )
            }
            FadingChipRow(spacing = 6.dp) {
                frameShapes.forEach { (shape, label) ->
                    val isSel = if (shape == CropMaskShape.NONE) {
                        adj.cropMaskShape != CropMaskShape.CIRCLE && adj.cropMaskShape != CropMaskShape.ROUNDED
                    } else {
                        adj.cropMaskShape == shape
                    }
                    FilterChip(
                        selected = isSel,
                        onClick = { viewModel.applyCropPreset(shape) },
                        label = { Text(label, maxLines = 1, softWrap = false) },
                        modifier = Modifier.testTag("crop_preset_${shape.name.lowercase()}")
                    )
                }
            }
        }
        val selOverlay = state.selectedImageOverlayLayer
        if (selOverlay != null) {
            item {
                val hasOverlayEdits = selOverlay.brightness != 0f || selOverlay.contrast != 1f ||
                    selOverlay.saturation != 1f || selOverlay.warmth != 0f ||
                    selOverlay.blurRadius > 0.2f || selOverlay.filterPreset != ImageFilterPreset.NONE ||
                    selOverlay.flipHorizontal || selOverlay.flipVertical || selOverlay.maskFeatherPx > 0.5f ||
                    selOverlay.skewX != 0f || selOverlay.skewY != 0f ||
                    selOverlay.borderWidthPx > 0.5f || selOverlay.outlineWidthPx > 0.5f ||
                    selOverlay.opacity < 0.99f ||
                    selOverlay.maskShape != OverlayMaskShape.ROUNDED_RECT || selOverlay.shadowEnabled
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Selected Overlay", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                    Text("Drag corners or edges", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                FadingChipRow(spacing = 6.dp) {
                    FilterChip(
                            selected = selOverlay.flipHorizontal,
                            onClick = { viewModel.updateSelectedImageOverlay(recordUndo = true) { it.copy(flipHorizontal = !it.flipHorizontal) } },
                            label = { Text("Flip H", maxLines = 1, softWrap = false) },
                            modifier = Modifier.testTag("photo_overlay_flip_h")
                        )
                        FilterChip(
                            selected = selOverlay.flipVertical,
                            onClick = { viewModel.updateSelectedImageOverlay(recordUndo = true) { it.copy(flipVertical = !it.flipVertical) } },
                            label = { Text("Flip V", maxLines = 1, softWrap = false) },
                            modifier = Modifier.testTag("photo_overlay_flip_v")
                        )
                        FilterChip(
                            selected = state.cropTargetLayerId == selOverlay.id,
                            onClick = { viewModel.startOverlayCrop(selOverlay.id) },
                            leadingIcon = { Icon(Icons.Rounded.Crop, contentDescription = null, modifier = Modifier.size(16.dp)) },
                            label = { Text("Crop", maxLines = 1, softWrap = false) },
                            modifier = Modifier.testTag("photo_crop_overlay_btn")
                        )
                        if (hasOverlayEdits) {
                        FilterChip(
                            selected = false,
                            onClick = {
                                viewModel.updateSelectedImageOverlay(recordUndo = true) {
                                    it.copy(
                                        opacity = 1f,
                                        brightness = 0f,
                                        contrast = 1f,
                                        saturation = 1f,
                                        warmth = 0f,
                                        blurRadius = 0f,
                                        filterPreset = ImageFilterPreset.NONE,
                                        flipHorizontal = false,
                                        flipVertical = false,
                                        maskFeatherPx = 0f,
                                        skewX = 0f,
                                        skewY = 0f,
                                        borderWidthPx = 0f,
                                        borderColorHex = 0x00000000L,
                                        outlineWidthPx = 0f,
                                        outlineColorHex = 0xFFFFFFFFL,
                                        maskShape = OverlayMaskShape.ROUNDED_RECT,
                                        shadowEnabled = false,
                                        shadowColorHex = 0xAA000000L,
                                        shadowRadiusPx = 14f,
                                        shadowOffsetY = 6f,
                                        blendMode = BlendModeOption.NORMAL
                                    )
                                }
                            },
                            label = { Text("Reset") },
                            modifier = Modifier.testTag("overlay_reset_btn")
                        )
                        }
                }
                Spacer(Modifier.height(4.dp))
                FadingChipRow(spacing = 6.dp) {
                    FilterChip(
                        selected = state.isOverlayEraseMode,
                        onClick = { viewModel.setOverlayEraseMode(!state.isOverlayEraseMode) },
                        leadingIcon = { Icon(Icons.Rounded.AutoFixHigh, contentDescription = null, tint = if (state.isOverlayEraseMode) StudioCoral else MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(16.dp)) },
                        label = { Text(if (state.isOverlayEraseMode) "Done Erase" else "Erase Edges", maxLines = 1, softWrap = false) },
                        modifier = Modifier.testTag("photo_overlay_erase_btn")
                    )
                    FilterChip(
                        selected = false,
                        onClick = { viewModel.centerSelectedLayerBoth() },
                        leadingIcon = { Icon(Icons.Rounded.CenterFocusStrong, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        label = { Text("Center", maxLines = 1, softWrap = false) },
                        modifier = Modifier.testTag("photo_overlay_center_btn")
                    )
                    FilterChip(
                        selected = false,
                        onClick = { viewModel.fitSelectedOverlayWidth() },
                        leadingIcon = { Icon(Icons.Rounded.FitScreen, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        label = { Text("Fit W", maxLines = 1, softWrap = false) },
                        modifier = Modifier.testTag("photo_overlay_fit_w_btn")
                    )
                    FilterChip(
                        selected = false,
                        onClick = { viewModel.resetSelectedOverlayTransform() },
                        leadingIcon = { Icon(Icons.Rounded.RestartAlt, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        label = { Text("Reset Pos", maxLines = 1, softWrap = false) },
                        modifier = Modifier.testTag("photo_overlay_reset_pos_btn")
                    )
                }
                if (state.isOverlayEraseMode) {
                    Spacer(Modifier.height(4.dp))
                    FadingChipRow(spacing = 6.dp) {
                        FilterChip(
                            selected = !state.overlayEraseIsRestore,
                            onClick = { viewModel.setOverlayEraseIsRestore(false) },
                            label = { Text("Erase", maxLines = 1, softWrap = false) },
                            modifier = Modifier.testTag("overlay_erase_mode_erase")
                        )
                        FilterChip(
                            selected = state.overlayEraseIsRestore,
                            onClick = { viewModel.setOverlayEraseIsRestore(true) },
                            label = { Text("Restore", maxLines = 1, softWrap = false) },
                            modifier = Modifier.testTag("overlay_erase_mode_restore")
                        )
                        FilterChip(
                            selected = false,
                            enabled = selOverlay.eraseStrokes.isNotEmpty(),
                            onClick = { viewModel.undoOverlayEraseStroke(selOverlay.id) },
                            label = { Text("Undo", maxLines = 1, softWrap = false) },
                            modifier = Modifier.testTag("overlay_erase_undo")
                        )
                        FilterChip(
                            selected = false,
                            enabled = selOverlay.eraseStrokes.isNotEmpty(),
                            onClick = { viewModel.clearOverlayEraseStrokes(selOverlay.id) },
                            label = { Text("Clear", maxLines = 1, softWrap = false) },
                            modifier = Modifier.testTag("overlay_erase_clear")
                        )
                    }
                    Text("Brush Size: ${(state.overlayEraseWidth * 100).toInt()}%", style = MaterialTheme.typography.labelSmall)
                    UndoableSlider(
                        value = state.overlayEraseWidth,
                        onValueChange = { viewModel.setOverlayEraseWidth(it) },
                        onGestureStart = {},
                        valueRange = 0.02f..0.25f,
                        defaultValue = 0.08f
                    )
                }
                FadingChipRow(spacing = 6.dp) {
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
                Text("Shape Mask", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                FadingChipRow(spacing = 6.dp) {
                    OverlayMaskShape.entries.forEach { shape ->
                        FilterChip(
                            selected = selOverlay.maskShape == shape,
                            onClick = { viewModel.updateSelectedImageOverlay(recordUndo = true) { it.copy(maskShape = shape) } },
                            label = { Text(shape.label) },
                            modifier = Modifier.testTag("overlay_mask_${shape.name.lowercase()}")
                        )
                    }
                }
            }
            item {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Overlay Drop Shadow", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                    FilterChip(
                        selected = selOverlay.shadowEnabled,
                        onClick = { viewModel.updateSelectedImageOverlay(recordUndo = true) { it.copy(shadowEnabled = !it.shadowEnabled) } },
                        label = { Text(if (selOverlay.shadowEnabled) "Shadow ON" else "Shadow OFF") },
                        modifier = Modifier.testTag("overlay_shadow_toggle")
                    )
                }
                if (selOverlay.shadowEnabled) {
                    Text("Shadow Blur: ${selOverlay.shadowRadiusPx.toInt()}px • Y Offset: ${selOverlay.shadowOffsetY.toInt()}px", style = MaterialTheme.typography.labelSmall)
                    UndoableSlider(
                        value = selOverlay.shadowRadiusPx,
                        onValueChange = { v -> viewModel.updateSelectedImageOverlay { it.copy(shadowRadiusPx = v) } },
                        onGestureStart = { viewModel.beginGestureUndo() },
                        valueRange = 4f..36f,
                        defaultValue = 14f,
                        resetTestTag = "overlay_reset_shadow_blur"
                    )
                    UndoableSlider(
                        value = selOverlay.shadowOffsetY,
                        onValueChange = { v -> viewModel.updateSelectedImageOverlay { it.copy(shadowOffsetY = v) } },
                        onGestureStart = { viewModel.beginGestureUndo() },
                        valueRange = 0f..24f,
                        defaultValue = 6f,
                        resetTestTag = "overlay_reset_shadow_y"
                    )
                    ColorSwatchRow(
                        selectedHex = selOverlay.shadowColorHex,
                        onSelect = { hex -> viewModel.updateSelectedImageOverlay(recordUndo = true) { it.copy(shadowColorHex = (0xAAL shl 24) or (hex and 0x00FFFFFFL)) } },
                        dotSize = 26,
                        recentColors = state.recentColors,
                        onRecordRecent = { viewModel.recordRecentColor(it) },
                        onClearRecents = { viewModel.clearRecentColors() },
                        onEyedropper = { viewModel.setEyedropperActive(true, EyedropperTarget.OVERLAY_SHADOW) }
                    )
                }
            }
            item {
                Text("Cutout Sticker Outline: ${selOverlay.outlineWidthPx.toInt()}px", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                FadingChipRow(spacing = 6.dp) {
                    FilterChip(
                        selected = selOverlay.outlineWidthPx < 0.5f,
                        onClick = { viewModel.updateSelectedImageOverlay(recordUndo = true) { it.copy(outlineWidthPx = 0f) } },
                        label = { Text("Off", maxLines = 1, softWrap = false) },
                        modifier = Modifier.testTag("overlay_outline_off")
                    )
                    FilterChip(
                        selected = selOverlay.outlineWidthPx > 0.5f && (selOverlay.outlineColorHex and 0x00FFFFFFL) == 0xFFFFFFL,
                        onClick = { viewModel.updateSelectedImageOverlay(recordUndo = true) { it.copy(outlineWidthPx = if (it.outlineWidthPx < 1f) 10f else it.outlineWidthPx, outlineColorHex = 0xFFFFFFFFL) } },
                        label = { Text("White", maxLines = 1, softWrap = false) },
                        modifier = Modifier.testTag("overlay_outline_white")
                    )
                    FilterChip(
                        selected = selOverlay.outlineWidthPx > 0.5f && (selOverlay.outlineColorHex and 0x00FFFFFFL) == 0xFFE02AL,
                        onClick = { viewModel.updateSelectedImageOverlay(recordUndo = true) { it.copy(outlineWidthPx = if (it.outlineWidthPx < 1f) 10f else it.outlineWidthPx, outlineColorHex = 0xFFFFE02AL) } },
                        label = { Text("Gold", maxLines = 1, softWrap = false) },
                        modifier = Modifier.testTag("overlay_outline_gold")
                    )
                    FilterChip(
                        selected = selOverlay.outlineWidthPx > 0.5f && (selOverlay.outlineColorHex and 0x00FFFFFFL) == 0x00D2FFL,
                        onClick = { viewModel.updateSelectedImageOverlay(recordUndo = true) { it.copy(outlineWidthPx = if (it.outlineWidthPx < 1f) 10f else it.outlineWidthPx, outlineColorHex = 0xFF00D2FFL) } },
                        label = { Text("Neon", maxLines = 1, softWrap = false) },
                        modifier = Modifier.testTag("overlay_outline_neon")
                    )
                }
                UndoableSlider(
                    value = selOverlay.outlineWidthPx,
                    onValueChange = { ow ->
                        viewModel.updateSelectedImageOverlay {
                            val nextColor = if (ow > 0.5f && android.graphics.Color.alpha(it.outlineColorHex.toInt()) == 0) 0xFFFFFFFFL else it.outlineColorHex
                            it.copy(outlineWidthPx = ow, outlineColorHex = nextColor)
                        }
                    },
                    onGestureStart = { viewModel.beginGestureUndo() },
                    valueRange = 0f..24f,
                    defaultValue = 0f,
                    resetEpsilon = 0.5f,
                    resetTestTag = "overlay_outline_width_reset"
                )
                if (selOverlay.outlineWidthPx > 0.5f) {
                    ColorSwatchRow(
                        selectedHex = selOverlay.outlineColorHex,
                        onSelect = { hex -> viewModel.updateSelectedImageOverlay(recordUndo = true) { it.copy(outlineColorHex = hex) } },
                        dotSize = 26,
                        recentColors = state.recentColors,
                        onRecordRecent = { viewModel.recordRecentColor(it) },
                        onClearRecents = { viewModel.clearRecentColors() },
                        onEyedropper = { viewModel.setEyedropperActive(true, EyedropperTarget.OVERLAY_OUTLINE) }
                    )
                }
            }
            item {
                Text("Overlay Border Width: ${selOverlay.borderWidthPx.toInt()}px", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                UndoableSlider(
                    value = selOverlay.borderWidthPx,
                    onValueChange = { bw ->
                        viewModel.updateSelectedImageOverlay {
                            val nextColor = if (bw > 0.5f && android.graphics.Color.alpha(it.borderColorHex.toInt()) == 0) 0xFFFFFFFFL else it.borderColorHex
                            it.copy(borderWidthPx = bw, borderColorHex = nextColor)
                        }
                    },
                    onGestureStart = { viewModel.beginGestureUndo() },
                    valueRange = 0f..28f,
                    defaultValue = 0f,
                    resetEpsilon = 0.5f,
                    resetTestTag = "overlay_border_width_reset"
                )
                if (selOverlay.borderWidthPx > 0.5f) {
                    ColorSwatchRow(
                        selectedHex = selOverlay.borderColorHex,
                        onSelect = { hex -> viewModel.updateSelectedImageOverlay(recordUndo = true) { it.copy(borderColorHex = hex) } },
                        dotSize = 26,
                        recentColors = state.recentColors,
                        onRecordRecent = { viewModel.recordRecentColor(it) },
                        onClearRecents = { viewModel.clearRecentColors() },
                        onEyedropper = { viewModel.setEyedropperActive(true, EyedropperTarget.OVERLAY_BORDER) }
                    )
                }
            }
            item {
                Text("Mask Feather: ${selOverlay.maskFeatherPx.toInt()}px", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                UndoableSlider(
                    value = selOverlay.maskFeatherPx,
                    onValueChange = { v -> viewModel.updateSelectedImageOverlay { it.copy(maskFeatherPx = v) } },
                    onGestureStart = { viewModel.beginGestureUndo() },
                    valueRange = 0f..36f,
                    defaultValue = 0f,
                    resetTestTag = "overlay_reset_feather"
                )
            }
            item {
                Text("Overlay Filter Preset", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                FadingChipRow(spacing = 6.dp) {
                    ImageFilterPreset.entries.forEach { preset ->
                        FilterChip(
                            selected = selOverlay.filterPreset == preset,
                            onClick = { viewModel.updateSelectedImageOverlay(recordUndo = true) { it.copy(filterPreset = preset) } },
                            label = { Text(preset.label, maxLines = 1, softWrap = false) },
                            modifier = Modifier.testTag("overlay_filter_${preset.name.lowercase()}")
                        )
                    }
                }
            }
            item {
                Text("Opacity: ${(selOverlay.opacity * 100).toInt()}%", style = MaterialTheme.typography.labelSmall)
                UndoableSlider(value = selOverlay.opacity, onValueChange = { v -> viewModel.transformSelectedLayer(opacity = v) }, onGestureStart = { viewModel.beginGestureUndo() }, valueRange = 0.1f..1f, defaultValue = 1f, resetTestTag = "overlay_reset_opacity")
                Text("Brightness: ${(selOverlay.brightness * 100).toInt()}%", style = MaterialTheme.typography.labelSmall)
                UndoableSlider(value = selOverlay.brightness, onValueChange = { v -> viewModel.updateSelectedImageOverlay { it.copy(brightness = v) } }, onGestureStart = { viewModel.beginGestureUndo() }, valueRange = -0.6f..0.6f, defaultValue = 0f, resetTestTag = "overlay_reset_brightness")
                Text("Contrast: ${"%.2f".format(selOverlay.contrast)}×", style = MaterialTheme.typography.labelSmall)
                UndoableSlider(value = selOverlay.contrast, onValueChange = { v -> viewModel.updateSelectedImageOverlay { it.copy(contrast = v) } }, onGestureStart = { viewModel.beginGestureUndo() }, valueRange = 0.4f..2.0f, defaultValue = 1f, resetTestTag = "overlay_reset_contrast")
                Text("Saturation: ${(selOverlay.saturation * 100).toInt()}%", style = MaterialTheme.typography.labelSmall)
                UndoableSlider(value = selOverlay.saturation, onValueChange = { v -> viewModel.updateSelectedImageOverlay { it.copy(saturation = v) } }, onGestureStart = { viewModel.beginGestureUndo() }, valueRange = 0f..2.0f, defaultValue = 1f, resetTestTag = "overlay_reset_saturation")
                val owPct = (selOverlay.warmth * 100).toInt()
                Text("Warmth: ${if (owPct > 0) "+$owPct" else "$owPct"}", style = MaterialTheme.typography.labelSmall)
                UndoableSlider(value = selOverlay.warmth, onValueChange = { v -> viewModel.updateSelectedImageOverlay { it.copy(warmth = v) } }, onGestureStart = { viewModel.beginGestureUndo() }, valueRange = -1f..1f, defaultValue = 0f, resetTestTag = "overlay_reset_warmth")
                Text("Blur: ${selOverlay.blurRadius.toInt()}px", style = MaterialTheme.typography.labelSmall)
                UndoableSlider(value = selOverlay.blurRadius, onValueChange = { v -> viewModel.updateSelectedImageOverlay { it.copy(blurRadius = v) } }, onGestureStart = { viewModel.beginGestureUndo() }, valueRange = 0f..20f, defaultValue = 0f, resetTestTag = "overlay_reset_blur")
                if (selOverlay.maskShape == OverlayMaskShape.ROUNDED_RECT) {
                    Text("Corner Radius: ${selOverlay.cornerRadiusPx.toInt()}px", style = MaterialTheme.typography.labelSmall)
                    UndoableSlider(value = selOverlay.cornerRadiusPx, onValueChange = { v -> viewModel.updateSelectedImageOverlay { it.copy(cornerRadiusPx = v) } }, onGestureStart = { viewModel.beginGestureUndo() }, valueRange = 0f..90f, defaultValue = 16f, resetTestTag = "overlay_reset_corner")
                }
            }
            item {
                Text("Overlay Perspective Skew (X: ${"%.2f".format(selOverlay.skewX)}, Y: ${"%.2f".format(selOverlay.skewY)})", style = MaterialTheme.typography.labelSmall)
                UndoableSlider(value = selOverlay.skewX, onValueChange = { v -> viewModel.updateSelectedImageOverlay { it.copy(skewX = v) } }, onGestureStart = { viewModel.beginGestureUndo() }, valueRange = -0.6f..0.6f, defaultValue = 0f, resetTestTag = "overlay_reset_skew_x")
                UndoableSlider(value = selOverlay.skewY, onValueChange = { v -> viewModel.updateSelectedImageOverlay { it.copy(skewY = v) } }, onGestureStart = { viewModel.beginGestureUndo() }, valueRange = -0.4f..0.4f, defaultValue = 0f, resetTestTag = "overlay_reset_skew_y")
            }
            item {
                NudgeControlRow(viewModel = viewModel)
            }
        }
    }
}

@Composable
private fun NudgeControlRow(viewModel: ImageEditorViewModel) {
    val hapticView = LocalView.current
    var coarseStep by remember { mutableStateOf(false) }
    val step = if (coarseStep) 0.01f else 0.001f
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text("Nudge:", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
            FilterChip(
                selected = coarseStep,
                onClick = { StudioHaptics.tick(hapticView); coarseStep = !coarseStep },
                label = { Text(if (coarseStep) "10px" else "1px", maxLines = 1, softWrap = false) },
                modifier = Modifier.testTag("layer_nudge_step_toggle")
            )
            IconButton(onClick = { StudioHaptics.tick(hapticView); viewModel.nudgeSelectedLayer(-step, 0f) }) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Nudge left", modifier = Modifier.size(18.dp))
            }
            IconButton(onClick = { StudioHaptics.tick(hapticView); viewModel.nudgeSelectedLayer(0f, -step) }) {
                Icon(Icons.Rounded.ArrowUpward, contentDescription = "Nudge up", modifier = Modifier.size(18.dp))
            }
            IconButton(onClick = { StudioHaptics.tick(hapticView); viewModel.nudgeSelectedLayer(0f, step) }) {
                Icon(Icons.Rounded.ArrowDownward, contentDescription = "Nudge down", modifier = Modifier.size(18.dp))
            }
            IconButton(onClick = { StudioHaptics.tick(hapticView); viewModel.nudgeSelectedLayer(step, 0f) }) {
                Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = "Nudge right", modifier = Modifier.size(18.dp))
            }
            FilterChip(
                selected = false,
                onClick = { StudioHaptics.snap(hapticView); viewModel.alignSelectedLayerToCanvas(targetX = 0.5f, targetY = 0.5f) },
                leadingIcon = { Icon(Icons.Rounded.CenterFocusStrong, contentDescription = null, modifier = Modifier.size(16.dp)) },
                label = { Text("Center") },
                modifier = Modifier.testTag("layer_nudge_center_btn")
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Align:", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
            FilterChip(selected = false, onClick = { viewModel.alignSelectedLayerToCanvas(targetX = 0.16f) }, label = { Text("Left") }, modifier = Modifier.testTag("layer_align_left"))
            FilterChip(selected = false, onClick = { viewModel.alignSelectedLayerToCanvas(targetX = 0.5f) }, label = { Text("Center H") }, modifier = Modifier.testTag("layer_align_ch"))
            FilterChip(selected = false, onClick = { viewModel.alignSelectedLayerToCanvas(targetX = 0.84f) }, label = { Text("Right") }, modifier = Modifier.testTag("layer_align_right"))
            FilterChip(selected = false, onClick = { viewModel.alignSelectedLayerToCanvas(targetY = 0.14f) }, label = { Text("Top") }, modifier = Modifier.testTag("layer_align_top"))
            FilterChip(selected = false, onClick = { viewModel.alignSelectedLayerToCanvas(targetY = 0.5f) }, label = { Text("Center V") }, modifier = Modifier.testTag("layer_align_cv"))
            FilterChip(selected = false, onClick = { viewModel.alignSelectedLayerToCanvas(targetY = 0.86f) }, label = { Text("Bottom") }, modifier = Modifier.testTag("layer_align_bottom"))
        }
    }
}

@Composable
internal fun AdjustToolPanel(
    state: ImageEditorUiState,
    viewModel: ImageEditorViewModel,
    filterThumbnails: Map<ImageFilterPreset, ImageBitmap> = emptyMap()
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val lookFile = remember(context) { com.example.core.rendering.LookPresetStore.presetFile(context.filesDir) }
    var userLooks by remember(lookFile) { mutableStateOf(com.example.core.rendering.LookPresetStore.loadUserPresets(lookFile)) }
    var showSaveLookDialog by remember { mutableStateOf(false) }
    var newLookName by remember { mutableStateOf("") }

    val adj = state.document.baseAdjustments
    val isModified = adj.filterPreset != ImageFilterPreset.NONE ||
        adj.filterStrength < 0.99f ||
        adj.brightness != 0f || adj.contrast != 1f || adj.saturation != 1f ||
        adj.warmth != 0f || adj.tint != 0f || adj.highlights != 0f || adj.shadows != 0f ||
        adj.sharpen > 0.01f || adj.fade > 0.01f ||
        adj.vignette > 0.01f || adj.grain > 0.01f ||
        adj.blurRadius > 0.1f || adj.scrimMode != GradientScrimMode.NONE ||
        kotlin.math.abs(adj.straightenAngleDeg) > 0.1f ||
        adj.duotoneEnabled || adj.colorPopEnabled ||
        com.example.core.rendering.RgbCurvesEngine.hasAnyActiveCurve(adj.curvesMaster, adj.curvesRed, adj.curvesGreen, adj.curvesBlue)
    LazyColumn(contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Live Filters", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    FilterChip(
                        selected = false,
                        onClick = { viewModel.autoEnhanceBasePhoto() },
                        leadingIcon = { Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = ElectricCyan, modifier = Modifier.size(16.dp)) },
                        label = { Text("Auto Enhance", maxLines = 1, softWrap = false) },
                        modifier = Modifier.testTag("adjust_auto_enhance_btn")
                    )
                    if (isModified) {
                        FilterChip(
                            selected = false,
                            onClick = {
                                viewModel.beginGestureUndo()
                                viewModel.updateAdjustments {
                                    it.copy(
                                        filterPreset = ImageFilterPreset.NONE,
                                        filterStrength = 1f,
                                        brightness = 0f,
                                        contrast = 1f,
                                        saturation = 1f,
                                        warmth = 0f,
                                        tint = 0f,
                                        highlights = 0f,
                                        shadows = 0f,
                                        sharpen = 0f,
                                        fade = 0f,
                                        vignette = 0f,
                                        grain = 0f,
                                        blurRadius = 0f,
                                        scrimMode = GradientScrimMode.NONE,
                                        scrimIntensity = 0.65f,
                                        scrimColorHex = 0xFF000000L,
                                        straightenAngleDeg = 0f,
                                        duotoneEnabled = false,
                                        colorPopEnabled = false,
                                        curvesMaster = "",
                                        curvesRed = "",
                                        curvesGreen = "",
                                        curvesBlue = ""
                                    )
                                }
                            },
                            label = { Text("Reset All", maxLines = 1, softWrap = false) },
                            modifier = Modifier.testTag("adjust_reset_all_btn")
                        )
                    }
                }
            }
            Spacer(Modifier.height(4.dp))
            FadingChipRow(spacing = 8.dp) {
                ImageFilterPreset.entries.forEach { preset ->
                    val isSelected = adj.filterPreset == preset
                    val thumb = filterThumbnails[preset]
                    Surface(
                        onClick = { viewModel.setFilterPreset(preset) },
                        shape = RoundedCornerShape(10.dp),
                        color = if (isSelected) ElectricViolet.copy(alpha = 0.25f) else MaterialTheme.colorScheme.surfaceContainerHigh,
                        border = BorderStroke(
                            width = if (isSelected) 2.dp else 1.dp,
                            color = if (isSelected) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.outlineVariant
                        ),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .width(68.dp)
                            .testTag("adjust_filter_${preset.name.lowercase()}")
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.padding(4.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .clip(RoundedCornerShape(7.dp))
                                    .background(MaterialTheme.colorScheme.surfaceContainerLowest),
                                contentAlignment = Alignment.Center
                            ) {
                                if (thumb != null) {
                                    Image(
                                        bitmap = thumb,
                                        contentDescription = "${preset.label} filter preview",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                } else {
                                    val fallbackColor = when (preset) {
                                        ImageFilterPreset.NONE -> Color(0xFF39425A)
                                        ImageFilterPreset.GRAYSCALE -> Color(0xFF6B7280)
                                        ImageFilterPreset.WARM -> Color(0xFFB4693E)
                                        ImageFilterPreset.COOL -> Color(0xFF3B76A8)
                                        ImageFilterPreset.DRAMATIC -> Color(0xFF282038)
                                        ImageFilterPreset.VINTAGE -> Color(0xFF8C7355)
                                        ImageFilterPreset.VIVID -> Color(0xFF7B4DFF)
                                        ImageFilterPreset.NOIR -> Color(0xFF14161D)
                                        ImageFilterPreset.DEEP_FRIED -> Color(0xFFD9531E)
                                        ImageFilterPreset.RED_RAGE -> Color(0xFFB91C1C)
                                        ImageFilterPreset.TEAL_ORANGE -> Color(0xFF0E7490)
                                        ImageFilterPreset.SEPIA_GOLD -> Color(0xFF8B6A3E)
                                        ImageFilterPreset.INVERT -> Color(0xFF4F46E5)
                                    }
                                    Box(modifier = Modifier.fillMaxSize().background(fallbackColor))
                                }
                            }
                            Spacer(Modifier.height(3.dp))
                            Text(
                                text = preset.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isSelected) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
            if (adj.filterPreset != ImageFilterPreset.NONE) {
                Spacer(Modifier.height(6.dp))
                Text("Filter Strength: ${(adj.filterStrength * 100).toInt()}%", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                UndoableSlider(
                    value = adj.filterStrength,
                    onValueChange = { v -> viewModel.updateAdjustments { it.copy(filterStrength = v) } },
                    onGestureStart = { viewModel.beginGestureUndo() },
                    valueRange = 0f..1f,
                    defaultValue = 1f,
                    resetTestTag = "adjust_reset_filter_strength"
                )
            }
        }
        item {
            Text("Quick Meme Looks (1-Tap)", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
            FadingChipRow(spacing = 6.dp) {
                FilterChip(
                    selected = false,
                    onClick = {
                        viewModel.beginGestureUndo()
                        viewModel.updateAdjustments {
                            it.copy(filterPreset = ImageFilterPreset.NONE, filterStrength = 1f, brightness = 0.03f, contrast = 1.14f, saturation = 1.18f, warmth = 0.06f, sharpen = 0.25f)
                        }
                    },
                    label = { Text("Auto Pop", maxLines = 1, softWrap = false) },
                    modifier = Modifier.testTag("adjust_look_auto_pop")
                )
                FilterChip(
                    selected = false,
                    onClick = {
                        viewModel.beginGestureUndo()
                        viewModel.updateAdjustments {
                            it.copy(filterPreset = ImageFilterPreset.TEAL_ORANGE, filterStrength = 0.8f, contrast = 1.12f, fade = 0.22f, vignette = 0.38f, scrimMode = GradientScrimMode.BOTTOM, scrimIntensity = 0.48f)
                        }
                    },
                    label = { Text("Cinema Fade", maxLines = 1, softWrap = false) },
                    modifier = Modifier.testTag("adjust_look_cinema")
                )
                FilterChip(
                    selected = false,
                    onClick = {
                        viewModel.beginGestureUndo()
                        viewModel.updateAdjustments {
                            it.copy(filterPreset = ImageFilterPreset.RED_RAGE, filterStrength = 1f, contrast = 1.28f, vignette = 0.55f, grain = 0.25f)
                        }
                    },
                    label = { Text("Triggered", maxLines = 1, softWrap = false) },
                    modifier = Modifier.testTag("adjust_look_triggered")
                )
                FilterChip(
                    selected = false,
                    onClick = {
                        viewModel.beginGestureUndo()
                        viewModel.updateAdjustments {
                            it.copy(filterPreset = ImageFilterPreset.DEEP_FRIED, filterStrength = 1f, contrast = 1.35f, saturation = 1.55f, sharpen = 0.8f, grain = 0.40f)
                        }
                    },
                    label = { Text("Deep Fried", maxLines = 1, softWrap = false) },
                    modifier = Modifier.testTag("adjust_look_deep_fried")
                )
            }
        }
        item {
            Text("Color & Tone", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary)
            val bPct = (adj.brightness * 100).toInt()
            Text("Brightness: ${if (bPct > 0) "+$bPct" else "$bPct"}%", style = MaterialTheme.typography.labelSmall)
            UndoableSlider(value = adj.brightness, onValueChange = { v -> viewModel.updateAdjustments { it.copy(brightness = v) } }, onGestureStart = { viewModel.beginGestureUndo() }, valueRange = -0.6f..0.6f, defaultValue = 0f, resetTestTag = "adjust_reset_brightness")
            Text("Contrast: ${"%.2f".format(adj.contrast)}×", style = MaterialTheme.typography.labelSmall)
            UndoableSlider(value = adj.contrast, onValueChange = { v -> viewModel.updateAdjustments { it.copy(contrast = v) } }, onGestureStart = { viewModel.beginGestureUndo() }, valueRange = 0.4f..2.0f, defaultValue = 1f, resetTestTag = "adjust_reset_contrast")
            Text("Saturation: ${(adj.saturation * 100).toInt()}%", style = MaterialTheme.typography.labelSmall)
            UndoableSlider(value = adj.saturation, onValueChange = { v -> viewModel.updateAdjustments { it.copy(saturation = v) } }, onGestureStart = { viewModel.beginGestureUndo() }, valueRange = 0f..2.0f, defaultValue = 1f, resetTestTag = "adjust_reset_saturation")
            val hlPct = (adj.highlights * 100).toInt()
            Text("Highlights: ${if (hlPct > 0) "+$hlPct" else "$hlPct"}%", style = MaterialTheme.typography.labelSmall)
            UndoableSlider(value = adj.highlights, onValueChange = { v -> viewModel.updateAdjustments { it.copy(highlights = v) } }, onGestureStart = { viewModel.beginGestureUndo() }, valueRange = -1f..1f, defaultValue = 0f, resetTestTag = "adjust_reset_highlights")
            val shPct = (adj.shadows * 100).toInt()
            Text("Shadows: ${if (shPct > 0) "+$shPct" else "$shPct"}%", style = MaterialTheme.typography.labelSmall)
            UndoableSlider(value = adj.shadows, onValueChange = { v -> viewModel.updateAdjustments { it.copy(shadows = v) } }, onGestureStart = { viewModel.beginGestureUndo() }, valueRange = -1f..1f, defaultValue = 0f, resetTestTag = "adjust_reset_shadows")
            val wVal = (adj.warmth * 100).toInt()
            Text("Warmth: ${if (wVal > 0) "+$wVal" else "$wVal"}", style = MaterialTheme.typography.labelSmall)
            UndoableSlider(value = adj.warmth, onValueChange = { v -> viewModel.updateAdjustments { it.copy(warmth = v) } }, onGestureStart = { viewModel.beginGestureUndo() }, valueRange = -1f..1f, defaultValue = 0f, resetTestTag = "adjust_reset_warmth")
            val tVal = (adj.tint * 100).toInt()
            Text("Tint (Green ↔ Magenta): ${if (tVal > 0) "+$tVal" else "$tVal"}", style = MaterialTheme.typography.labelSmall)
            UndoableSlider(value = adj.tint, onValueChange = { v -> viewModel.updateAdjustments { it.copy(tint = v) } }, onGestureStart = { viewModel.beginGestureUndo() }, valueRange = -1f..1f, defaultValue = 0f, resetTestTag = "adjust_reset_tint")
        }
        item {
            Text("Detail & Finish", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary)
            Text("Sharpen / Clarity: ${(adj.sharpen * 100).toInt()}%", style = MaterialTheme.typography.labelSmall)
            UndoableSlider(value = adj.sharpen, onValueChange = { v -> viewModel.updateAdjustments { it.copy(sharpen = v) } }, onGestureStart = { viewModel.beginGestureUndo() }, valueRange = 0f..1f, defaultValue = 0f, resetTestTag = "adjust_reset_sharpen")
            Text("Fade (Matte Lift): ${(adj.fade * 100).toInt()}%", style = MaterialTheme.typography.labelSmall)
            UndoableSlider(value = adj.fade, onValueChange = { v -> viewModel.updateAdjustments { it.copy(fade = v) } }, onGestureStart = { viewModel.beginGestureUndo() }, valueRange = 0f..1f, defaultValue = 0f, resetTestTag = "adjust_reset_fade")
            Text("Vignette: ${(adj.vignette * 100).toInt()}%", style = MaterialTheme.typography.labelSmall)
            UndoableSlider(value = adj.vignette, onValueChange = { v -> viewModel.updateAdjustments { it.copy(vignette = v) } }, onGestureStart = { viewModel.beginGestureUndo() }, valueRange = 0f..1f, defaultValue = 0f, resetTestTag = "adjust_reset_vignette")
            Text("Film Grain: ${(adj.grain * 100).toInt()}%", style = MaterialTheme.typography.labelSmall)
            UndoableSlider(value = adj.grain, onValueChange = { v -> viewModel.updateAdjustments { it.copy(grain = v) } }, onGestureStart = { viewModel.beginGestureUndo() }, valueRange = 0f..1f, defaultValue = 0f, resetTestTag = "adjust_reset_grain")
            Text("Blur: ${adj.blurRadius.toInt()}px", style = MaterialTheme.typography.labelSmall)
            UndoableSlider(value = adj.blurRadius, onValueChange = { v -> viewModel.updateAdjustments { it.copy(blurRadius = v) } }, onGestureStart = { viewModel.beginGestureUndo() }, valueRange = 0f..20f, defaultValue = 0f, resetTestTag = "adjust_reset_blur")
        }
        item {
            Text("Gradient Fade Scrim (Readability)", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary)
            FadingChipRow(spacing = 6.dp) {
                GradientScrimMode.entries.forEach { mode ->
                    FilterChip(
                        selected = adj.scrimMode == mode,
                        onClick = {
                            viewModel.beginGestureUndo()
                            viewModel.updateAdjustments { it.copy(scrimMode = mode) }
                        },
                        label = { Text(mode.label) },
                        modifier = Modifier.testTag("adjust_scrim_${mode.name.lowercase()}")
                    )
                }
            }
            if (adj.scrimMode != GradientScrimMode.NONE) {
                Text("Scrim Strength: ${(adj.scrimIntensity * 100).toInt()}%", style = MaterialTheme.typography.labelSmall)
                UndoableSlider(
                    value = adj.scrimIntensity,
                    onValueChange = { v -> viewModel.updateAdjustments { it.copy(scrimIntensity = v) } },
                    onGestureStart = { viewModel.beginGestureUndo() },
                    valueRange = 0.1f..1f,
                    defaultValue = 0.65f,
                    resetTestTag = "adjust_reset_scrim_strength"
                )
                Text("Scrim Color", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                ColorSwatchRow(
                    selectedHex = adj.scrimColorHex,
                    onSelect = { hex ->
                        viewModel.beginGestureUndo()
                        viewModel.updateAdjustments { it.copy(scrimColorHex = hex) }
                    },
                    dotSize = 26,
                    recentColors = state.recentColors,
                    onRecordRecent = { viewModel.recordRecentColor(it) },
                    onClearRecents = { viewModel.clearRecentColors() },
                    onEyedropper = { viewModel.setEyedropperActive(true, EyedropperTarget.SCRIM) }
                )
            }
        }
        item {
            Text("Straighten: ${String.format("%.1f", adj.straightenAngleDeg)}°", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
            UndoableSlider(
                value = adj.straightenAngleDeg,
                onValueChange = { v -> viewModel.updateAdjustments { it.copy(straightenAngleDeg = v) } },
                onGestureStart = { viewModel.beginGestureUndo() },
                valueRange = -45f..45f,
                defaultValue = 0f,
                resetEpsilon = 0.1f,
                resetTestTag = "adjust_reset_straighten"
            )
        }
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("My Saved Looks", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                FilterChip(
                    selected = false,
                    onClick = {
                        newLookName = ""
                        showSaveLookDialog = true
                    },
                    leadingIcon = { Icon(Icons.Rounded.BookmarkAdd, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    label = { Text("Save Look", maxLines = 1, softWrap = false) },
                    modifier = Modifier.testTag("adjust_save_look_btn")
                )
            }
            if (userLooks.isNotEmpty()) {
                FadingChipRow(spacing = 6.dp) {
                    userLooks.forEach { look ->
                        FilterChip(
                            selected = false,
                            onClick = { viewModel.applyLookPreset(look) },
                            trailingIcon = {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .clickable {
                                            val next = userLooks.filterNot { it.id == look.id }
                                            userLooks = next
                                            com.example.core.rendering.LookPresetStore.saveUserPresets(lookFile, next)
                                        }
                                ) {
                                    Icon(Icons.Rounded.Close, contentDescription = "Delete look", modifier = Modifier.size(16.dp))
                                }
                            },
                            label = { Text(look.name, maxLines = 1, softWrap = false) },
                            modifier = Modifier.testTag("adjust_my_look_${look.id}")
                        )
                    }
                }
            }
        }
        item {
            Text("Creative Color (Duotone & Color Pop)", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
            FadingChipRow(spacing = 6.dp) {
                FilterChip(
                    selected = adj.duotoneEnabled,
                    onClick = {
                        viewModel.beginGestureUndo()
                        viewModel.updateAdjustments { it.copy(duotoneEnabled = !it.duotoneEnabled) }
                    },
                    label = { Text("Duotone", maxLines = 1, softWrap = false) },
                    modifier = Modifier.testTag("adjust_duotone_toggle")
                )
                FilterChip(
                    selected = adj.colorPopEnabled,
                    onClick = {
                        viewModel.beginGestureUndo()
                        viewModel.updateAdjustments { it.copy(colorPopEnabled = !it.colorPopEnabled) }
                    },
                    label = { Text("Color Pop", maxLines = 1, softWrap = false) },
                    modifier = Modifier.testTag("adjust_color_pop_toggle")
                )
            }
            if (adj.duotoneEnabled) {
                val pairs = remember {
                    listOf(
                        Triple("Gold", 0xFF1A0933L, 0xFFFFD43BL),
                        Triple("Cyber", 0xFF0A1026L, 0xFF00D2FFL),
                        Triple("Crimson", 0xFF14070BL, 0xFFFF3B5CL),
                        Triple("Mint", 0xFF0B252CL, 0xFF00E5A0L),
                        Triple("Sunset", 0xFF2B1055L, 0xFFFF8E53L)
                    )
                }
                FadingChipRow(spacing = 6.dp) {
                    pairs.forEach { (label, darkHex, lightHex) ->
                        val isSel = adj.duotoneDarkHex == darkHex && adj.duotoneLightHex == lightHex
                        FilterChip(
                            selected = isSel,
                            onClick = {
                                viewModel.beginGestureUndo()
                                viewModel.updateAdjustments { it.copy(duotoneEnabled = true, duotoneDarkHex = darkHex, duotoneLightHex = lightHex) }
                            },
                            label = { Text(label, maxLines = 1, softWrap = false) }
                        )
                    }
                }
            }
            if (adj.colorPopEnabled) {
                Text("Keep Hue: ${adj.colorPopHueDeg.toInt()}°", style = MaterialTheme.typography.labelSmall)
                UndoableSlider(
                    value = adj.colorPopHueDeg,
                    onValueChange = { v -> viewModel.updateAdjustments { it.copy(colorPopHueDeg = v) } },
                    onGestureStart = { viewModel.beginGestureUndo() },
                    valueRange = 0f..360f,
                    defaultValue = 0f
                )
                Text("Hue Tolerance: ±${adj.colorPopToleranceDeg.toInt()}°", style = MaterialTheme.typography.labelSmall)
                UndoableSlider(
                    value = adj.colorPopToleranceDeg,
                    onValueChange = { v -> viewModel.updateAdjustments { it.copy(colorPopToleranceDeg = v) } },
                    onGestureStart = { viewModel.beginGestureUndo() },
                    valueRange = 10f..90f,
                    defaultValue = 32f
                )
            }
            Spacer(Modifier.height(6.dp))
            CurvesEditorCard(
                adjustments = adj,
                onBeginUndo = { viewModel.beginGestureUndo() },
                onUpdateCurves = { transform -> viewModel.updateAdjustments(transform) }
            )
        }
    }
    if (showSaveLookDialog) {
        AlertDialog(
            onDismissRequest = { showSaveLookDialog = false },
            title = { Text("Save Custom Look") },
            text = {
                OutlinedTextField(
                    value = newLookName,
                    onValueChange = { newLookName = it.take(20) },
                    label = { Text("Look name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val preset = com.example.core.rendering.LookPreset.fromAdjustments(newLookName, adj)
                        val next = userLooks + preset
                        userLooks = next
                        com.example.core.rendering.LookPresetStore.saveUserPresets(lookFile, next)
                        showSaveLookDialog = false
                    }
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showSaveLookDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun UndoableSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    onGestureStart: () -> Unit,
    valueRange: ClosedFloatingPointRange<Float>,
    defaultValue: Float? = null,
    resetEpsilon: Float = 0.01f,
    resetTestTag: String? = null
) {
    var started by remember { mutableStateOf(false) }
    if (defaultValue == null) {
        Slider(
            value = value.coerceIn(valueRange.start, valueRange.endInclusive),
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
    } else {
        val view = LocalView.current
        val isModified = kotlin.math.abs(value - defaultValue) > resetEpsilon
        val resetTint by animateColorAsState(
            targetValue = if (isModified) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f),
            animationSpec = tween(160),
            label = "undoable_slider_reset_tint"
        )
        val resetScale by animateFloatAsState(
            targetValue = if (isModified) 1f else 0.86f,
            animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
            label = "undoable_slider_reset_scale"
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Slider(
                value = value.coerceIn(valueRange.start, valueRange.endInclusive),
                onValueChange = { next ->
                    if (!started) {
                        started = true
                        onGestureStart()
                    }
                    onValueChange(next)
                },
                onValueChangeFinished = { started = false },
                valueRange = valueRange,
                modifier = Modifier.weight(1f)
            )
            IconButton(
                onClick = {
                    StudioHaptics.tick(view)
                    onGestureStart()
                    onValueChange(defaultValue)
                },
                enabled = isModified,
                modifier = if (resetTestTag != null) Modifier.testTag(resetTestTag) else Modifier
            ) {
                Icon(
                    imageVector = Icons.Rounded.RestartAlt,
                    contentDescription = "Reset value",
                    tint = resetTint,
                    modifier = Modifier
                        .size(18.dp)
                        .graphicsLayer {
                            scaleX = resetScale
                            scaleY = resetScale
                        }
                )
            }
        }
    }
}

@Composable
internal fun CanvasToolPanel(
    state: ImageEditorUiState,
    viewModel: ImageEditorViewModel,
    onRequestSaveTemplate: () -> Unit
) {
    LazyColumn(contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        item {
            Text("Canvas Aspect Ratio", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary)
            FadingChipRow(spacing = 8.dp) {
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
            Text("Composition Grid & Smart Snap", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary)
            FadingChipRow(spacing = 6.dp) {
                com.example.core.rendering.CompositionGridMode.entries.forEach { mode ->
                    FilterChip(
                        selected = state.gridMode == mode,
                        onClick = { viewModel.setGridMode(mode) },
                        label = { Text(if (mode == com.example.core.rendering.CompositionGridMode.OFF) "Grid Off" else mode.label, maxLines = 1, softWrap = false) },
                        modifier = Modifier.testTag("canvas_grid_${mode.name.lowercase()}")
                    )
                }
                FilterChip(
                    selected = state.snapEnabled,
                    onClick = { viewModel.toggleSnapEnabled() },
                    label = { Text(if (state.snapEnabled) "Snap ON" else "Snap OFF", maxLines = 1, softWrap = false) },
                    modifier = Modifier.testTag("canvas_snap_toggle")
                )
            }
        }
        item {
            val hasBasePhoto = !state.document.baseImagePath.isNullOrBlank() ||
                !state.document.baseDrawableName.isNullOrBlank() ||
                state.document.basePanelSplitColors.isNotEmpty()
            val isGradient = state.document.backgroundStyle == BackgroundStyle.GRADIENT_LINEAR ||
                state.document.backgroundStyle == BackgroundStyle.GRADIENT_RADIAL
            Text("Empty Color Background", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary)
            if (hasBasePhoto) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    border = BorderStroke(1.dp, StudioCoral.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            "Photo is covering the background",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(
                            onClick = {
                                viewModel.clearBasePhotoToColor(
                                    style = state.document.backgroundStyle,
                                    startHex = state.document.backgroundColorHex,
                                    endHex = state.document.backgroundEndColorHex
                                )
                            },
                            modifier = Modifier.testTag("canvas_remove_base_photo_btn")
                        ) {
                            Icon(Icons.Rounded.Delete, contentDescription = null, tint = StudioCoral, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Remove", color = StudioCoral, maxLines = 1, softWrap = false)
                        }
                    }
                }
            }
            FadingChipRow(spacing = 8.dp) {
                BackgroundStyle.entries.forEach { style ->
                    val label = when (style) {
                        BackgroundStyle.SOLID -> "Solid Color"
                        BackgroundStyle.GRADIENT_LINEAR -> "Linear"
                        BackgroundStyle.GRADIENT_RADIAL -> "Radial"
                        BackgroundStyle.CHECKERBOARD -> "Transparent"
                    }
                    FilterChip(
                        selected = !hasBasePhoto && state.document.backgroundStyle == style,
                        onClick = {
                            if (hasBasePhoto) {
                                viewModel.clearBasePhotoToColor(style, state.document.backgroundColorHex, state.document.backgroundEndColorHex)
                            } else {
                                viewModel.setBackground(style, state.document.backgroundColorHex, state.document.backgroundEndColorHex)
                            }
                        },
                        label = { Text(label, maxLines = 1, softWrap = false) },
                        modifier = Modifier.testTag("canvas_bg_${style.name.lowercase()}")
                    )
                }
                if (hasBasePhoto) {
                    FilterChip(
                        selected = state.document.baseAdjustments.blurFillBackground,
                        onClick = {
                            viewModel.beginGestureUndo()
                            viewModel.updateAdjustments { it.copy(blurFillBackground = !it.blurFillBackground) }
                        },
                        leadingIcon = { Icon(Icons.Rounded.BlurOn, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        label = { Text("Blur-Fill", maxLines = 1, softWrap = false) },
                        modifier = Modifier.testTag("canvas_bg_blur_fill")
                    )
                }
            }
            if (state.document.backgroundStyle != BackgroundStyle.CHECKERBOARD) {
                Spacer(Modifier.height(4.dp))
                Text(if (isGradient) "Start Color" else "Background Color", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                ColorSwatchRow(
                    selectedHex = state.document.backgroundColorHex,
                    onSelect = { hex ->
                        if (hasBasePhoto) {
                            viewModel.clearBasePhotoToColor(state.document.backgroundStyle, hex, state.document.backgroundEndColorHex)
                        } else {
                            viewModel.setBackground(state.document.backgroundStyle, hex, state.document.backgroundEndColorHex)
                        }
                    },
                    dotSize = 30,
                    recentColors = state.recentColors,
                    onRecordRecent = { viewModel.recordRecentColor(it) },
                    onClearRecents = { viewModel.clearRecentColors() },
                    onEyedropper = { viewModel.setEyedropperActive(true, EyedropperTarget.BG_START) }
                )
            }
            if (isGradient) {
                Spacer(Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Gradient End Color", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    FilterChip(
                        selected = false,
                        onClick = {
                            viewModel.setBackground(
                                state.document.backgroundStyle,
                                state.document.backgroundEndColorHex,
                                state.document.backgroundColorHex
                            )
                        },
                        leadingIcon = { Icon(Icons.Rounded.SwapHoriz, contentDescription = "Swap gradient colors", modifier = Modifier.size(16.dp)) },
                        label = { Text("Swap", maxLines = 1, softWrap = false) },
                        modifier = Modifier.testTag("canvas_bg_swap")
                    )
                }
                ColorSwatchRow(
                    selectedHex = state.document.backgroundEndColorHex,
                    onSelect = { hex ->
                        if (hasBasePhoto) {
                            viewModel.clearBasePhotoToColor(state.document.backgroundStyle, state.document.backgroundColorHex, hex)
                        } else {
                            viewModel.setBackground(state.document.backgroundStyle, state.document.backgroundColorHex, hex)
                        }
                    },
                    dotSize = 30,
                    recentColors = state.recentColors,
                    onRecordRecent = { viewModel.recordRecentColor(it) },
                    onClearRecents = { viewModel.clearRecentColors() },
                    onEyedropper = { viewModel.setEyedropperActive(true, EyedropperTarget.BG_END) }
                )
            }
            Spacer(Modifier.height(6.dp))
            Text("Quick Studio Backgrounds (1-Tap)", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
            Spacer(Modifier.height(4.dp))
            FadingChipRow(spacing = 8.dp) {
                canvasBackgroundPresets.forEach { bg ->
                    val isSelected = !hasBasePhoto &&
                        state.document.backgroundStyle == bg.style &&
                        (state.document.backgroundColorHex and 0x00FFFFFFL) == (bg.startHex and 0x00FFFFFFL) &&
                        (bg.style == BackgroundStyle.SOLID || (state.document.backgroundEndColorHex and 0x00FFFFFFL) == (bg.endHex and 0x00FFFFFFL))
                    val swatchBrush = if (bg.style == BackgroundStyle.SOLID) {
                        androidx.compose.ui.graphics.SolidColor(Color(bg.startHex.toInt()))
                    } else {
                        androidx.compose.ui.graphics.Brush.linearGradient(
                            listOf(Color(bg.startHex.toInt()), Color(bg.endHex.toInt()))
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = Color.Transparent,
                        border = BorderStroke(
                            if (isSelected) 2.5.dp else 1.dp,
                            if (isSelected) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.outlineVariant
                        ),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clickable {
                                if (hasBasePhoto) {
                                    viewModel.clearBasePhotoToColor(bg.style, bg.startHex, bg.endHex)
                                } else {
                                    viewModel.setBackground(bg.style, bg.startHex, bg.endHex)
                                }
                            }
                            .testTag("canvas_bg_preset_${bg.id}")
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .background(swatchBrush)
                                .padding(horizontal = 12.dp, vertical = 10.dp)
                        ) {
                            Text(
                                text = bg.label,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                                color = Color(bg.labelColorHex.toInt()),
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
        item {
            val doc = state.document
            val barActive = doc.headerBarHeightFraction > 0.005f
            Text("Classic Top Caption Bar & Outer Frame", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary)
            FadingChipRow(spacing = 6.dp) {
                FilterChip(
                    selected = !barActive,
                    onClick = { viewModel.applyClassicCaptionBar(null) },
                    label = { Text("No Bar") },
                    modifier = Modifier.testTag("canvas_bar_off")
                )
                FilterChip(
                    selected = barActive && (doc.headerBarColorHex and 0x00FFFFFFL) == 0xFFFFFFL,
                    onClick = { viewModel.applyClassicCaptionBar(0xFFFFFFFFL) },
                    label = { Text("White Bar") },
                    modifier = Modifier.testTag("canvas_bar_white")
                )
                FilterChip(
                    selected = barActive && (doc.headerBarColorHex and 0x00FFFFFFL) == 0x000000L,
                    onClick = { viewModel.applyClassicCaptionBar(0xFF000000L) },
                    label = { Text("Black Bar") },
                    modifier = Modifier.testTag("canvas_bar_black")
                )
                FilterChip(
                    selected = barActive && (doc.headerBarColorHex and 0x00FFFFFFL) == 0xFFD43BL,
                    onClick = { viewModel.applyClassicCaptionBar(0xFFFFD43BL) },
                    label = { Text("Gold Bar") },
                    modifier = Modifier.testTag("canvas_bar_gold")
                )
            }
            if (barActive) {
                Text("Top Bar Height: ${(doc.headerBarHeightFraction * 100).toInt()}%", style = MaterialTheme.typography.labelSmall)
                UndoableSlider(
                    value = doc.headerBarHeightFraction,
                    onValueChange = { v -> viewModel.updateCanvasFrame(headerBarHeightFraction = v) },
                    onGestureStart = { viewModel.beginGestureUndo() },
                    valueRange = 0.08f..0.34f
                )
                ColorSwatchRow(
                    selectedHex = doc.headerBarColorHex,
                    onSelect = { hex -> viewModel.updateCanvasFrame(headerBarColorHex = hex, recordUndo = true) },
                    dotSize = 26,
                    recentColors = state.recentColors,
                    onRecordRecent = { viewModel.recordRecentColor(it) },
                    onClearRecents = { viewModel.clearRecentColors() },
                    onEyedropper = { viewModel.setEyedropperActive(true, EyedropperTarget.HEADER_BAR) }
                )
            }
            Text("Outer Frame Border: ${doc.frameWidthPx.toInt()}px", style = MaterialTheme.typography.labelSmall)
            UndoableSlider(
                value = doc.frameWidthPx,
                onValueChange = { v -> viewModel.updateCanvasFrame(frameWidthPx = v) },
                onGestureStart = { viewModel.beginGestureUndo() },
                valueRange = 0f..48f
            )
            if (doc.frameWidthPx > 0.5f) {
                ColorSwatchRow(
                    selectedHex = doc.frameColorHex,
                    onSelect = { hex -> viewModel.updateCanvasFrame(frameColorHex = hex, recordUndo = true) },
                    dotSize = 26,
                    recentColors = state.recentColors,
                    onRecordRecent = { viewModel.recordRecentColor(it) },
                    onClearRecents = { viewModel.clearRecentColors() },
                    onEyedropper = { viewModel.setEyedropperActive(true, EyedropperTarget.FRAME_COLOR) }
                )
            }
        }
        if (state.document.photoSlots.size >= 2 || state.document.basePanelSplitColors.size >= 2) {
            item {
                Text("Multi-Panel Gap: ${state.document.panelGapPx.toInt()}px", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                UndoableSlider(
                    value = state.document.panelGapPx,
                    onValueChange = { v -> viewModel.updatePanelStyle(gapPx = v) },
                    onGestureStart = { viewModel.beginGestureUndo() },
                    valueRange = 0f..36f,
                    defaultValue = 0f,
                    resetTestTag = "canvas_reset_panel_gap"
                )
                Text("Panel Corners: ${state.document.panelCornerRadiusPx.toInt()}px", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                UndoableSlider(
                    value = state.document.panelCornerRadiusPx,
                    onValueChange = { v -> viewModel.updatePanelStyle(cornerRadiusPx = v) },
                    onGestureStart = { viewModel.beginGestureUndo() },
                    valueRange = 0f..48f,
                    defaultValue = 0f,
                    resetTestTag = "canvas_reset_panel_corners"
                )
            }
        }
        item {
            Button(
                onClick = onRequestSaveTemplate,
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Rounded.BookmarkAdd, contentDescription = null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Save Current Layout as Personal Template", color = MaterialTheme.colorScheme.onSurface)
            }
        }
    }
}

private data class CanvasBgPreset(
    val id: String,
    val label: String,
    val style: BackgroundStyle,
    val startHex: Long,
    val endHex: Long,
    val labelColorHex: Long = 0xFFFFFFFFL
)

private val canvasBackgroundPresets = listOf(
    CanvasBgPreset("studio_white", "White", BackgroundStyle.SOLID, 0xFFFFFFFFL, 0xFFFFFFFFL, 0xFF111520L),
    CanvasBgPreset("pitch_black", "Black", BackgroundStyle.SOLID, 0xFF000000L, 0xFF000000L),
    CanvasBgPreset("comic_yellow", "Yellow", BackgroundStyle.SOLID, 0xFFFFD43BL, 0xFFFFD43BL, 0xFF111520L),
    CanvasBgPreset("cream", "Cream", BackgroundStyle.SOLID, 0xFFFDF6E3L, 0xFFFDF6E3L, 0xFF111520L),
    CanvasBgPreset("solid_red", "Red", BackgroundStyle.SOLID, 0xFFD91E2AL, 0xFFD91E2AL),
    CanvasBgPreset("solid_sky", "Sky", BackgroundStyle.SOLID, 0xFF0EA5E9L, 0xFF0EA5E9L),
    CanvasBgPreset("solid_violet", "Violet", BackgroundStyle.SOLID, 0xFF6C5CE7L, 0xFF6C5CE7L),
    CanvasBgPreset("solid_slate", "Slate", BackgroundStyle.SOLID, 0xFF1E293BL, 0xFF1E293BL),
    CanvasBgPreset("midnight", "Midnight", BackgroundStyle.GRADIENT_LINEAR, 0xFF131826L, 0xFF281F4AL),
    CanvasBgPreset("sunset", "Sunset", BackgroundStyle.GRADIENT_LINEAR, 0xFFFF5E62L, 0xFFFF9966L),
    CanvasBgPreset("cyber", "Cyber", BackgroundStyle.GRADIENT_LINEAR, 0xFF00D2FFL, 0xFF6C5CE7L),
    CanvasBgPreset("gold_fire", "Gold Fire", BackgroundStyle.GRADIENT_RADIAL, 0xFFFFD43BL, 0xFFE53935L, 0xFF111520L),
    CanvasBgPreset("ocean", "Ocean", BackgroundStyle.GRADIENT_LINEAR, 0xFF0F2027L, 0xFF2C5364L),
    CanvasBgPreset("emerald", "Emerald", BackgroundStyle.GRADIENT_LINEAR, 0xFF0B8793L, 0xFF00D2A0L),
    CanvasBgPreset("crimson", "Crimson", BackgroundStyle.GRADIENT_RADIAL, 0xFFFF3B5CL, 0xFF240B36L)
)

@Composable
internal fun LayersToolPanel(
    state: ImageEditorUiState,
    viewModel: ImageEditorViewModel,
    fonts: List<AppFont> = emptyList()
) {
    val hapticView = LocalView.current
    val dragStepPx = with(LocalDensity.current) { 44.dp.toPx() }
    val layers = state.document.layers.reversed()
    val hasHidden = layers.any { !it.isVisible }
    val allLocked = layers.isNotEmpty() && layers.all { it.isLocked }
    val visibleCount = layers.count { it.isVisible }
    val selId = state.selectedLayerId
    val selIsText = state.selectedTextLayer != null
    var renameTarget by remember { mutableStateOf<com.example.domain.model.MemeLayer?>(null) }
    var renameDraft by remember { mutableStateOf("") }
    if (layers.isEmpty()) {
        Box(modifier = Modifier.fillMaxSize().padding(16.dp), contentAlignment = Alignment.Center) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    Icons.Rounded.Layers,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(30.dp)
                )
                Text(
                    "No layers yet",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    "Add text, draw, or place shapes to build your meme.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FilterChip(
                    selected = false,
                    onClick = { viewModel.addTextLayer("CAPTION", y = 0.14f) },
                    leadingIcon = { Icon(Icons.Rounded.TextFields, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    label = { Text("+ Add Text") },
                    modifier = Modifier.testTag("layers_empty_add_text_btn")
                )
            }
        }
        return
    }
    LazyColumn(contentPadding = PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "${layers.size} layers",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.secondary,
                    maxLines = 1,
                    softWrap = false
                )
                FilterChip(
                    selected = allLocked,
                    onClick = {
                        StudioHaptics.tick(hapticView)
                        viewModel.lockAllLayers(!allLocked)
                    },
                    leadingIcon = {
                        Icon(
                            if (allLocked) Icons.Rounded.LockOpen else Icons.Rounded.Lock,
                            contentDescription = null,
                            modifier = Modifier.size(15.dp)
                        )
                    },
                    label = { Text(if (allLocked) "Unlock All" else "Lock All", maxLines = 1, softWrap = false) },
                    modifier = Modifier.testTag("layers_lock_all_btn")
                )
                if (visibleCount >= 2) {
                    FilterChip(
                        selected = false,
                        onClick = { viewModel.flattenVisibleLayers(fonts) },
                        leadingIcon = { Icon(Icons.Rounded.Layers, contentDescription = null, modifier = Modifier.size(15.dp)) },
                        label = { Text("Merge Visible", maxLines = 1, softWrap = false) },
                        modifier = Modifier.testTag("layers_merge_visible_btn")
                    )
                }
                if (state.selectedLayerIds.size >= 2) {
                    FilterChip(
                        selected = true,
                        onClick = { viewModel.groupSelectedLayers() },
                        label = { Text("Group (${state.selectedLayerIds.size})", maxLines = 1, softWrap = false) },
                        modifier = Modifier.testTag("layers_group_btn")
                    )
                }
                if (state.selectedLayer?.groupId != null || layers.any { it.id in state.selectedLayerIds && it.groupId != null }) {
                    FilterChip(
                        selected = false,
                        onClick = { viewModel.ungroupSelectedLayers() },
                        label = { Text("Ungroup", maxLines = 1, softWrap = false) },
                        modifier = Modifier.testTag("layers_ungroup_btn")
                    )
                }
                if (state.selectedLayerIds.isNotEmpty()) {
                    FilterChip(
                        selected = false,
                        onClick = { viewModel.clearMultiSelect() },
                        label = { Text("Clear Sel", maxLines = 1, softWrap = false) },
                        modifier = Modifier.testTag("layers_clear_multiselect_btn")
                    )
                }
                if (selId != null) {
                    FilterChip(
                        selected = false,
                        onClick = { viewModel.bringLayerToFront(selId) },
                        leadingIcon = { Icon(Icons.Rounded.VerticalAlignTop, contentDescription = null, modifier = Modifier.size(15.dp)) },
                        label = { Text("To Front", maxLines = 1, softWrap = false) },
                        modifier = Modifier.testTag("layers_to_front_btn")
                    )
                    FilterChip(
                        selected = false,
                        onClick = { viewModel.sendLayerToBack(selId) },
                        leadingIcon = { Icon(Icons.Rounded.VerticalAlignBottom, contentDescription = null, modifier = Modifier.size(15.dp)) },
                        label = { Text("To Back", maxLines = 1, softWrap = false) },
                        modifier = Modifier.testTag("layers_to_back_btn")
                    )
                    FilterChip(
                        selected = false,
                        onClick = { viewModel.alignSelectedLayer(normX = 0.18f) },
                        label = { Text("Left", maxLines = 1, softWrap = false) },
                        modifier = Modifier.testTag("layers_align_left")
                    )
                    FilterChip(
                        selected = false,
                        onClick = { viewModel.alignSelectedLayer(normX = 0.5f) },
                        label = { Text("Center", maxLines = 1, softWrap = false) },
                        modifier = Modifier.testTag("layers_align_center_h")
                    )
                    FilterChip(
                        selected = false,
                        onClick = { viewModel.alignSelectedLayer(normX = 0.82f) },
                        label = { Text("Right", maxLines = 1, softWrap = false) },
                        modifier = Modifier.testTag("layers_align_right")
                    )
                    FilterChip(
                        selected = false,
                        onClick = { viewModel.alignSelectedLayer(normY = 0.14f) },
                        label = { Text("Top", maxLines = 1, softWrap = false) },
                        modifier = Modifier.testTag("layers_align_top")
                    )
                    FilterChip(
                        selected = false,
                        onClick = { viewModel.alignSelectedLayer(normY = 0.5f) },
                        label = { Text("Middle", maxLines = 1, softWrap = false) },
                        modifier = Modifier.testTag("layers_align_center_v")
                    )
                    FilterChip(
                        selected = false,
                        onClick = { viewModel.alignSelectedLayer(normY = 0.86f) },
                        label = { Text("Bottom", maxLines = 1, softWrap = false) },
                        modifier = Modifier.testTag("layers_align_bottom")
                    )
                }
                if (selIsText) {
                    FilterChip(
                        selected = false,
                        onClick = { viewModel.copySelectedTextStyle() },
                        leadingIcon = { Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(15.dp)) },
                        label = { Text("Copy Style", maxLines = 1, softWrap = false) },
                        modifier = Modifier.testTag("layers_copy_style_btn")
                    )
                    if (state.copiedTextStyle != null) {
                        FilterChip(
                            selected = true,
                            onClick = { viewModel.pasteTextStyleToSelected() },
                            leadingIcon = { Icon(Icons.Rounded.ContentPaste, contentDescription = null, modifier = Modifier.size(15.dp)) },
                            label = { Text("Paste Style", maxLines = 1, softWrap = false) },
                            modifier = Modifier.testTag("layers_paste_style_btn")
                        )
                    }
                }
                if (state.selectedShapeLayer != null) {
                    FilterChip(
                        selected = false,
                        onClick = { viewModel.copySelectedShapeStyle() },
                        leadingIcon = { Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(15.dp)) },
                        label = { Text("Copy Style", maxLines = 1, softWrap = false) },
                        modifier = Modifier.testTag("layers_copy_shape_style_btn")
                    )
                    if (state.copiedShapeStyle != null) {
                        FilterChip(
                            selected = true,
                            onClick = { viewModel.pasteShapeStyleToSelected() },
                            leadingIcon = { Icon(Icons.Rounded.ContentPaste, contentDescription = null, modifier = Modifier.size(15.dp)) },
                            label = { Text("Paste Style", maxLines = 1, softWrap = false) },
                            modifier = Modifier.testTag("layers_paste_shape_style_btn")
                        )
                    }
                }
                if (hasHidden) {
                    FilterChip(
                        selected = false,
                        onClick = { viewModel.showAllLayers() },
                        leadingIcon = { Icon(Icons.Rounded.Visibility, contentDescription = null, modifier = Modifier.size(15.dp)) },
                        label = { Text("Show All", maxLines = 1, softWrap = false) },
                        modifier = Modifier.testTag("layers_show_all_btn")
                    )
                    FilterChip(
                        selected = false,
                        onClick = { viewModel.deleteHiddenLayers() },
                        leadingIcon = { Icon(Icons.Rounded.Delete, contentDescription = null, tint = StudioCoral, modifier = Modifier.size(15.dp)) },
                        label = { Text("Clear Hidden", maxLines = 1, softWrap = false) },
                        modifier = Modifier.testTag("layers_clear_hidden_btn")
                    )
                }
            }
            val selForNudge = state.selectedLayer
            if (selForNudge != null && !selForNudge.isLocked) {
                NudgeControlRow(viewModel = viewModel)
            }
        }
        itemsIndexed(layers, key = { _, l -> l.id }) { _, layer ->
            val selected = layer.id == state.selectedLayerId
            val multiSelected = layer.id in state.selectedLayerIds
            val typeIcon = when (layer) {
                is com.example.domain.model.TextLayer -> Icons.Rounded.TextFields
                is com.example.domain.model.ImageOverlayLayer -> Icons.Rounded.Image
                is com.example.domain.model.ShapeLayer -> Icons.Rounded.Category
                is DrawingLayer -> Icons.Rounded.Brush
                else -> Icons.Rounded.Category
            }
            val typeBadgeColor = when (layer) {
                is com.example.domain.model.TextLayer -> MaterialTheme.colorScheme.secondary
                is com.example.domain.model.ImageOverlayLayer -> StudioEmerald
                is com.example.domain.model.ShapeLayer -> Color(0xFFFFB020)
                is DrawingLayer -> StudioCoral
                else -> MaterialTheme.colorScheme.onSurfaceVariant
            }
            var dragAccum by remember(layer.id) { mutableFloatStateOf(0f) }
            Surface(
                onClick = { viewModel.selectLayer(layer.id) },
                shape = RoundedCornerShape(12.dp),
                color = when {
                    multiSelected -> ElectricCyan.copy(alpha = 0.20f)
                    selected -> ElectricViolet.copy(alpha = 0.22f)
                    else -> MaterialTheme.colorScheme.surfaceContainerHigh
                },
                border = when {
                    multiSelected -> BorderStroke(1.5.dp, ElectricCyan)
                    selected -> BorderStroke(1.dp, MaterialTheme.colorScheme.secondary)
                    else -> null
                }
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(36.dp)
                                .pointerInput(layer.id, dragStepPx) {
                                    detectVerticalDragGestures(
                                        onDragStart = { dragAccum = 0f },
                                        onDragCancel = { dragAccum = 0f },
                                        onDragEnd = { dragAccum = 0f },
                                        onVerticalDrag = { change, dragAmount ->
                                            change.consume()
                                            dragAccum += dragAmount
                                            if (dragAccum >= dragStepPx) {
                                                // Dragging down in reversed list lowers z-order
                                                viewModel.moveLayerOrder(layer.id, -1)
                                                StudioHaptics.tick(hapticView)
                                                dragAccum -= dragStepPx
                                            } else if (dragAccum <= -dragStepPx) {
                                                // Dragging up in reversed list raises z-order
                                                viewModel.moveLayerOrder(layer.id, +1)
                                                StudioHaptics.tick(hapticView)
                                                dragAccum += dragStepPx
                                            }
                                        }
                                    )
                                }
                                .testTag("layers_drag_${layer.id}"),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Rounded.DragHandle,
                                contentDescription = "Drag to reorder layer",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Box(
                            modifier = Modifier
                                .size(24.dp)
                                .clip(RoundedCornerShape(7.dp))
                                .background(
                                    if (layer.isVisible) typeBadgeColor.copy(alpha = 0.18f)
                                    else MaterialTheme.colorScheme.outline.copy(alpha = 0.12f)
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                typeIcon,
                                contentDescription = null,
                                tint = if (layer.isVisible) typeBadgeColor else MaterialTheme.colorScheme.outline,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                        Spacer(Modifier.width(6.dp))
                        Text(
                            if (layer.groupId != null) "⫍ ${layer.name}" else layer.name,
                            style = MaterialTheme.typography.titleSmall,
                            color = if (layer.isVisible) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .weight(1f)
                                .clickable {
                                    renameTarget = layer
                                    renameDraft = layer.name
                                }
                        )
                        IconButton(onClick = { viewModel.toggleMultiSelectLayer(layer.id) }) {
                            Icon(
                                if (multiSelected) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                                contentDescription = "Multi-select layer for grouping",
                                tint = if (multiSelected) ElectricCyan else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        IconButton(onClick = {
                            renameTarget = layer
                            renameDraft = layer.name
                        }) {
                            Icon(Icons.Rounded.Edit, contentDescription = "Rename layer", modifier = Modifier.size(16.dp))
                        }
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
                    if (selected && !layer.isLocked) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 14.dp, end = 6.dp, bottom = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                "Opacity ${(layer.opacity * 100).toInt()}%",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.secondary
                            )
                            Box(modifier = Modifier.weight(1f)) {
                                UndoableSlider(
                                    value = layer.opacity,
                                    onValueChange = { v -> viewModel.transformSelectedLayer(opacity = v) },
                                    onGestureStart = { viewModel.beginGestureUndo() },
                                    valueRange = 0.05f..1f,
                                    defaultValue = 1f,
                                    resetTestTag = "layers_selected_opacity_reset"
                                )
                            }
                        }
                    }
                }
            }
        }
    }
    val target = renameTarget
    if (target != null) {
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            title = { Text("Rename Layer") },
            text = {
                Column(
                    modifier = Modifier
                        .verticalScroll(rememberScrollState())
                        .imePadding()
                ) {
                    OutlinedTextField(
                        value = renameDraft,
                        onValueChange = { renameDraft = it },
                        singleLine = true,
                        label = { Text("Layer name") },
                        modifier = Modifier.fillMaxWidth().testTag("layers_rename_input")
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.renameLayer(target.id, renameDraft)
                        renameTarget = null
                    },
                    modifier = Modifier.testTag("layers_rename_confirm")
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { renameTarget = null }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun ColorSwatchRow(
    selectedHex: Long,
    onSelect: (Long) -> Unit,
    dotSize: Int = 30,
    extraCustomHex: Long? = null,
    recentColors: List<Long> = emptyList(),
    onRecordRecent: ((Long) -> Unit)? = null,
    onClearRecents: (() -> Unit)? = null,
    onEyedropper: (() -> Unit)? = null
) {
    var showHexDialog by remember { mutableStateOf(false) }
    val dedupedRecents = remember(extraCustomHex, recentColors) {
        val baseRgbs = memeColorPalette.map { it and 0x00FFFFFFL }.toSet()
        val customRgb = extraCustomHex?.let { it and 0x00FFFFFFL }
        recentColors
            .map { (0xFFL shl 24) or (it and 0x00FFFFFFL) }
            .filter { c ->
                val rgb = c and 0x00FFFFFFL
                rgb != customRgb && rgb !in baseRgbs
            }
    }
    val swatches = remember(extraCustomHex, dedupedRecents) {
        buildList {
            if (extraCustomHex != null) add(extraCustomHex)
            addAll(dedupedRecents)
            addAll(memeColorPalette)
        }
    }
    val hapticView = LocalView.current
    Row(
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.horizontalScroll(rememberScrollState())
    ) {
        if (onEyedropper != null) {
            Box(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clickable {
                        StudioHaptics.tick(hapticView)
                        onEyedropper()
                    }
                    .testTag("color_swatch_eyedropper"),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(dotSize.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                        .border(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.65f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Rounded.Colorize,
                        contentDescription = "Pick color from canvas",
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size((dotSize * 0.56f).dp)
                    )
                }
            }
        }
        Box(
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .clickable {
                    StudioHaptics.tick(hapticView)
                    showHexDialog = true
                }
                .testTag("color_swatch_hex_picker"),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .size(dotSize.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                    .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Rounded.Add,
                    contentDescription = "Custom Hex or RGB color",
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size((dotSize * 0.6f).dp)
                )
            }
        }
        if (recentColors.isNotEmpty() && onClearRecents != null) {
            FilterChip(
                selected = false,
                onClick = {
                    StudioHaptics.tick(hapticView)
                    onClearRecents()
                },
                leadingIcon = { Icon(Icons.Rounded.Close, contentDescription = null, modifier = Modifier.size(14.dp)) },
                label = { Text("Clear Recents", maxLines = 1, softWrap = false) },
                modifier = Modifier.testTag("color_swatch_clear_recents")
            )
        }
        swatches.forEach { hex ->
            val isSelected = (selectedHex and 0x00FFFFFFL) == (hex and 0x00FFFFFFL)
            Box(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clickable {
                        StudioHaptics.tick(hapticView)
                        onSelect(hex)
                    },
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(dotSize.dp)
                        .clip(CircleShape)
                        .background(Color(hex))
                        .then(
                            if (isSelected) Modifier.border(2.5.dp, MaterialTheme.colorScheme.secondary, CircleShape)
                            else Modifier.border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape)
                        )
                )
            }
        }
    }
    if (showHexDialog) {
        HexColorPickerDialog(
            initialHex = selectedHex,
            onDismiss = { showHexDialog = false },
            onApply = { argb ->
                onRecordRecent?.invoke(argb)
                onSelect(argb)
                showHexDialog = false
            }
        )
    }
}

@Composable
private fun FadingChipRow(
    spacing: androidx.compose.ui.unit.Dp = 6.dp,
    verticalAlignment: Alignment.Vertical = Alignment.CenterVertically,
    content: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit
) {
    val scrollState = rememberScrollState()
    Row(
        horizontalArrangement = Arrangement.spacedBy(spacing),
        verticalAlignment = verticalAlignment,
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScrollFade(scrollState, MaterialTheme.colorScheme.surface)
            .horizontalScroll(scrollState),
        content = content
    )
}

