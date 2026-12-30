package com.example.feature.formats

import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FormatQuote
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.Newspaper
import androidx.compose.material.icons.rounded.Poll
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Tag
import androidx.compose.material.icons.rounded.ViewAgenda
import androidx.compose.material3.AlertDialog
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
import androidx.compose.material3.TextButton
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import com.example.ui.components.horizontalScrollFade
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.rounded.CropFree
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Today
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.IntOffset
import androidx.compose.foundation.border
import com.example.core.generator.BreakingNewsConfig
import com.example.core.generator.ChatMessageItem
import com.example.core.generator.ChatMessageKind
import com.example.core.generator.ChatReadStatus
import com.example.core.generator.ChatTheme
import com.example.core.generator.FakeChatConfig
import com.example.core.generator.FormatAspectRatio
import com.example.core.generator.FormatDraftStore
import com.example.core.generator.MemeFormatDraftBundle
import com.example.core.generator.MemeFormatEngine
import com.example.core.generator.MemeFormatKind
import com.example.core.generator.NewsTheme
import com.example.core.generator.PollCardConfig
import com.example.core.generator.PollTheme
import com.example.core.generator.PostTheme
import com.example.core.generator.QuoteCardConfig
import com.example.core.generator.QuoteTheme
import com.example.core.generator.SocialPostConfig
import com.example.core.generator.SplitCardConfig
import com.example.core.generator.SplitLabelPlacement
import com.example.core.generator.SplitOrientation
import com.example.core.storage.MediaFileManager
import com.example.domain.model.AppFont
import com.example.ui.components.ResettableSliderRow
import com.example.ui.components.StudioHaptics
import com.example.ui.components.StudioStatusPill
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.ElectricViolet
import com.example.ui.theme.StudioCoral
import com.example.ui.theme.StudioEmerald
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

@Composable
fun MemeFormatStudioScreen(
    mediaFileManager: MediaFileManager,
    fonts: List<AppFont> = emptyList(),
    defaultSaveToGallery: Boolean = true,
    onOpenInImageEditor: (String, Int, Int) -> Unit,
    onShareFile: (String, String) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler { onBack() }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val engine = remember(context) { MemeFormatEngine(context) }

    val draftFile = remember(context) { FormatDraftStore.draftFile(context.filesDir) }
    val initialDraft = remember(draftFile) { FormatDraftStore.loadDraft(draftFile) }

    val hapticView = LocalView.current
    var activeFormat by remember { mutableStateOf(initialDraft?.activeFormat ?: MemeFormatKind.CHAT) }
    var aspectRatio by remember { mutableStateOf(initialDraft?.aspectRatio ?: FormatAspectRatio.SQUARE) }
    var chatConfig by remember { mutableStateOf(initialDraft?.chatConfig ?: FakeChatConfig()) }
    var newsConfig by remember { mutableStateOf(initialDraft?.newsConfig ?: BreakingNewsConfig()) }
    var postConfig by remember { mutableStateOf(initialDraft?.postConfig ?: SocialPostConfig()) }
    var quoteConfig by remember { mutableStateOf(initialDraft?.quoteConfig ?: QuoteCardConfig()) }
    var pollConfig by remember { mutableStateOf(initialDraft?.pollConfig ?: PollCardConfig()) }
    var splitConfig by remember { mutableStateOf(initialDraft?.splitConfig ?: SplitCardConfig()) }
    val latestSplitConfig by rememberUpdatedState(splitConfig)
    var newMessageText by remember { mutableStateOf("") }
    var newMessageOutgoing by remember { mutableStateOf(true) }
    var statusMessage by remember { mutableStateOf<String?>(if (initialDraft != null) "Draft restored" else null) }
    var isExporting by remember { mutableStateOf(false) }
    var showFullPreview by remember { mutableStateOf(false) }

    var previewBitmap by remember { mutableStateOf<ImageBitmap?>(null) }

    // Auto-save draft changes cleanly after a short debounce
    LaunchedEffect(activeFormat, aspectRatio, chatConfig, newsConfig, postConfig, quoteConfig, pollConfig, splitConfig) {
        delay(400L)
        withContext(Dispatchers.IO) {
            FormatDraftStore.saveDraft(
                draftFile,
                MemeFormatDraftBundle(
                    activeFormat = activeFormat,
                    aspectRatio = aspectRatio,
                    chatConfig = chatConfig,
                    newsConfig = newsConfig,
                    postConfig = postConfig,
                    quoteConfig = quoteConfig,
                    pollConfig = pollConfig,
                    splitConfig = splitConfig
                )
            )
        }
    }

    // Media pickers (zero-permission Android Photo Picker)
    val chatAvatarPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) scope.launch {
            runCatching { mediaFileManager.copyUriToPrivateStorage(uri, defaultExtension = "jpg").first.absolutePath }
                .onSuccess { path -> chatConfig = chatConfig.copy(avatarPath = path) }
        }
    }
    val newsBgPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) scope.launch {
            runCatching { mediaFileManager.copyUriToPrivateStorage(uri, defaultExtension = "jpg").first.absolutePath }
                .onSuccess { path -> newsConfig = newsConfig.copy(backgroundImagePath = path) }
        }
    }
    val postAvatarPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) scope.launch {
            runCatching { mediaFileManager.copyUriToPrivateStorage(uri, defaultExtension = "jpg").first.absolutePath }
                .onSuccess { path -> postConfig = postConfig.copy(avatarPath = path) }
        }
    }
    val postAttachPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) scope.launch {
            runCatching { mediaFileManager.copyUriToPrivateStorage(uri, defaultExtension = "jpg").first.absolutePath }
                .onSuccess { path -> postConfig = postConfig.copy(attachedImagePath = path) }
        }
    }
    val quoteBgPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) scope.launch {
            runCatching { mediaFileManager.copyUriToPrivateStorage(uri, defaultExtension = "jpg").first.absolutePath }
                .onSuccess { path -> quoteConfig = quoteConfig.copy(backgroundImagePath = path) }
        }
    }
    val chatPhotoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) scope.launch {
            runCatching { mediaFileManager.copyUriToPrivateStorage(uri, defaultExtension = "jpg").first.absolutePath }
                .onSuccess { path ->
                    chatConfig = chatConfig.copy(
                        messages = chatConfig.messages + ChatMessageItem(
                            text = newMessageText.trim(),
                            isOutgoing = newMessageOutgoing,
                            timeLabel = "10:${(43 + chatConfig.messages.size).coerceAtMost(59)} PM",
                            kind = ChatMessageKind.PHOTO,
                            imagePath = path
                        )
                    )
                    newMessageText = ""
                }
        }
    }
    val pollAvatarPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) scope.launch {
            runCatching { mediaFileManager.copyUriToPrivateStorage(uri, defaultExtension = "jpg").first.absolutePath }
                .onSuccess { path -> pollConfig = pollConfig.copy(authorAvatarPath = path) }
        }
    }
    val splitLeftPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) scope.launch {
            runCatching { mediaFileManager.copyUriToPrivateStorage(uri, defaultExtension = "jpg").first.absolutePath }
                .onSuccess { path -> splitConfig = splitConfig.copy(leftImagePath = path, leftZoom = 1f, leftPanX = 0f, leftPanY = 0f) }
        }
    }
    val splitRightPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) scope.launch {
            runCatching { mediaFileManager.copyUriToPrivateStorage(uri, defaultExtension = "jpg").first.absolutePath }
                .onSuccess { path -> splitConfig = splitConfig.copy(rightImagePath = path, rightZoom = 1f, rightPanX = 0f, rightPanY = 0f) }
        }
    }

    LaunchedEffect(activeFormat, aspectRatio, chatConfig, newsConfig, postConfig, quoteConfig, pollConfig, splitConfig, fonts) {
        val rendered = withContext(Dispatchers.Default) {
            when (activeFormat) {
                MemeFormatKind.CHAT -> engine.renderChat(chatConfig, widthPx = aspectRatio.previewW, heightPx = aspectRatio.previewH, customFonts = fonts)
                MemeFormatKind.NEWS -> engine.renderBreakingNews(newsConfig, widthPx = aspectRatio.previewW, heightPx = aspectRatio.previewH, customFonts = fonts)
                MemeFormatKind.POST -> engine.renderSocialPost(postConfig, widthPx = aspectRatio.previewW, heightPx = aspectRatio.previewH, customFonts = fonts)
                MemeFormatKind.QUOTE -> engine.renderQuoteCard(quoteConfig, widthPx = aspectRatio.previewW, heightPx = aspectRatio.previewH, customFonts = fonts)
                MemeFormatKind.POLL -> engine.renderPollCard(pollConfig, widthPx = aspectRatio.previewW, heightPx = aspectRatio.previewH, customFonts = fonts)
                MemeFormatKind.SPLIT -> engine.renderSplitCard(splitConfig, widthPx = aspectRatio.previewW, heightPx = aspectRatio.previewH, customFonts = fonts)
            }
        }
        previewBitmap = rendered.asImageBitmap()
    }

    fun renderFullResToFile(targetDir: File, isExport: Boolean, afterRender: (File, Int, Int) -> Unit) {
        if (isExporting) return
        isExporting = true
        statusMessage = if (isExport) "Saving PNG..." else "Opening in Image Editor..."
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val bmp = when (activeFormat) {
                        MemeFormatKind.CHAT -> engine.renderChat(chatConfig, widthPx = aspectRatio.exportW, heightPx = aspectRatio.exportH, customFonts = fonts)
                        MemeFormatKind.NEWS -> engine.renderBreakingNews(newsConfig, widthPx = aspectRatio.exportW, heightPx = aspectRatio.exportH, customFonts = fonts)
                        MemeFormatKind.POST -> engine.renderSocialPost(postConfig, widthPx = aspectRatio.exportW, heightPx = aspectRatio.exportH, customFonts = fonts)
                        MemeFormatKind.QUOTE -> engine.renderQuoteCard(quoteConfig, widthPx = aspectRatio.exportW, heightPx = aspectRatio.exportH, customFonts = fonts)
                        MemeFormatKind.POLL -> engine.renderPollCard(pollConfig, widthPx = aspectRatio.exportW, heightPx = aspectRatio.exportH, customFonts = fonts)
                        MemeFormatKind.SPLIT -> engine.renderSplitCard(splitConfig, widthPx = aspectRatio.exportW, heightPx = aspectRatio.exportH, customFonts = fonts)
                    }
                    val bw = bmp.width
                    val bh = bmp.height
                    val file = if (isExport) {
                        mediaFileManager.createExportFile(activeFormat.label.replace(" ", "_"), "png")
                    } else {
                        targetDir.mkdirs()
                        File(targetDir, "format_${System.currentTimeMillis()}.png")
                    }
                    try {
                        FileOutputStream(file).use { out ->
                            bmp.compress(Bitmap.CompressFormat.PNG, 100, out)
                        }
                    } finally {
                        bmp.recycle()
                    }
                    if (isExport && defaultSaveToGallery) {
                        mediaFileManager.saveFileToGallery(file, "image/png", file.name)
                    }
                    Triple(file, bw, bh)
                }
            }
            isExporting = false
            result.onSuccess { (file, bw, bh) ->
                statusMessage = if (isExport) "Saved ${file.name}" else null
                afterRender(file, bw, bh)
            }.onFailure { err ->
                statusMessage = "Failed: ${err.localizedMessage ?: "unknown error"}"
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // Top Toolbar
        Surface(color = MaterialTheme.colorScheme.surface, tonalElevation = 2.dp) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("format_back_btn")) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                }
                Text(
                    "Meme Format Makers",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f).padding(horizontal = 4.dp)
                )
                IconButton(
                    onClick = {
                        renderFullResToFile(mediaFileManager.importsDir, isExport = false) { f, w, h ->
                            onOpenInImageEditor(f.absolutePath, w, h)
                        }
                    },
                    enabled = !isExporting,
                    modifier = Modifier.testTag("format_open_editor_btn")
                ) {
                    Icon(Icons.Rounded.AutoFixHigh, contentDescription = "Open in Image Editor", tint = StudioCoral)
                }
                Button(
                    onClick = {
                        renderFullResToFile(mediaFileManager.exportsDir, isExport = true) { f, _, _ ->
                            onShareFile(f.absolutePath, "image/png")
                        }
                    },
                    enabled = !isExporting,
                    colors = ButtonDefaults.buttonColors(containerColor = ElectricViolet),
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                    modifier = Modifier.padding(end = 6.dp).testTag("format_export_share_btn")
                ) {
                    Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Share", style = MaterialTheme.typography.labelLarge, maxLines = 1, softWrap = false)
                }
            }
        }

        // Format Selector Tabs
        val formatBarColor = MaterialTheme.colorScheme.surfaceContainerLow
        val formatTabsScroll = rememberScrollState()
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(formatBarColor)
                .horizontalScrollFade(formatTabsScroll, formatBarColor)
                .horizontalScroll(formatTabsScroll)
                .padding(horizontal = 12.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            MemeFormatKind.entries.forEach { kind ->
                val icon = when (kind) {
                    MemeFormatKind.CHAT -> Icons.AutoMirrored.Rounded.Chat
                    MemeFormatKind.NEWS -> Icons.Rounded.Newspaper
                    MemeFormatKind.POST -> Icons.Rounded.Tag
                    MemeFormatKind.QUOTE -> Icons.Rounded.FormatQuote
                    MemeFormatKind.POLL -> Icons.Rounded.Poll
                    MemeFormatKind.SPLIT -> Icons.Rounded.ViewAgenda
                }
                FilterChip(
                    selected = activeFormat == kind,
                    onClick = { activeFormat = kind },
                    leadingIcon = { Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    label = { Text(kind.label, maxLines = 1, softWrap = false) },
                    modifier = Modifier.testTag("format_tab_${kind.name}")
                )
            }
        }

        // Aspect Ratio Selector Bar (1:1 Feed / 4:5 Portrait / 9:16 Story)
        val ratioScroll = rememberScrollState()
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(formatBarColor)
                .horizontalScrollFade(ratioScroll, formatBarColor)
                .horizontalScroll(ratioScroll)
                .padding(horizontal = 12.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text("Ratio:", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            FormatAspectRatio.entries.forEach { ratio ->
                FilterChip(
                    selected = aspectRatio == ratio,
                    onClick = {
                        StudioHaptics.tick(hapticView)
                        aspectRatio = ratio
                    },
                    label = { Text(ratio.label, maxLines = 1, softWrap = false) },
                    modifier = Modifier.testTag("format_ratio_${ratio.name}")
                )
            }
            Text(
                "${aspectRatio.exportW}×${aspectRatio.exportH}",
                style = MaterialTheme.typography.labelSmall,
                color = ElectricCyan.copy(alpha = 0.85f)
            )
        }

        // Live Preview Canvas (with direct touch pan/zoom halves for Before/After Split!)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(0.95f)
                .background(Color(0xFF06080E))
                .padding(14.dp),
            contentAlignment = Alignment.Center
        ) {
            val bmp = previewBitmap
            if (bmp != null) {
                val bmpAspect = (bmp.width.toFloat() / bmp.height.coerceAtLeast(1)).coerceIn(0.4f, 2.5f)
                Box(
                    modifier = Modifier
                        .aspectRatio(bmpAspect)
                        .clip(RoundedCornerShape(12.dp))
                        .testTag("format_preview_stage")
                ) {
                    Image(
                        bitmap = bmp,
                        contentDescription = "${activeFormat.label} live preview, tap for full screen",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxSize()
                            .clickable(enabled = activeFormat != MemeFormatKind.SPLIT) { showFullPreview = true }
                            .testTag("format_preview_image")
                    )
                    if (activeFormat == MemeFormatKind.SPLIT) {
                        if (splitConfig.orientation == SplitOrientation.SIDE_BY_SIDE) {
                            Row(modifier = Modifier.fillMaxSize()) {
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxSize()
                                        .pointerInput(splitConfig.orientation) {
                                            detectTransformGestures { _, pan, zoom, _ ->
                                                val cur = latestSplitConfig
                                                if (cur.leftImagePath == null) return@detectTransformGestures
                                                val w = size.width.coerceAtLeast(1).toFloat()
                                                val h = size.height.coerceAtLeast(1).toFloat()
                                                splitConfig = cur.copy(
                                                    leftZoom = (cur.leftZoom * zoom).coerceIn(1f, 4f),
                                                    leftPanX = (cur.leftPanX + pan.x / (w * 0.5f)).coerceIn(-1f, 1f),
                                                    leftPanY = (cur.leftPanY + pan.y / (h * 0.5f)).coerceIn(-1f, 1f)
                                                )
                                            }
                                        }
                                        .testTag("split_touch_left")
                                )
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxSize()
                                        .pointerInput(splitConfig.orientation) {
                                            detectTransformGestures { _, pan, zoom, _ ->
                                                val cur = latestSplitConfig
                                                if (cur.rightImagePath == null) return@detectTransformGestures
                                                val w = size.width.coerceAtLeast(1).toFloat()
                                                val h = size.height.coerceAtLeast(1).toFloat()
                                                splitConfig = cur.copy(
                                                    rightZoom = (cur.rightZoom * zoom).coerceIn(1f, 4f),
                                                    rightPanX = (cur.rightPanX + pan.x / (w * 0.5f)).coerceIn(-1f, 1f),
                                                    rightPanY = (cur.rightPanY + pan.y / (h * 0.5f)).coerceIn(-1f, 1f)
                                                )
                                            }
                                        }
                                        .testTag("split_touch_right")
                                )
                            }
                        } else {
                            Column(modifier = Modifier.fillMaxSize()) {
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxSize()
                                        .pointerInput(splitConfig.orientation) {
                                            detectTransformGestures { _, pan, zoom, _ ->
                                                val cur = latestSplitConfig
                                                if (cur.leftImagePath == null) return@detectTransformGestures
                                                val w = size.width.coerceAtLeast(1).toFloat()
                                                val h = size.height.coerceAtLeast(1).toFloat()
                                                splitConfig = cur.copy(
                                                    leftZoom = (cur.leftZoom * zoom).coerceIn(1f, 4f),
                                                    leftPanX = (cur.leftPanX + pan.x / (w * 0.5f)).coerceIn(-1f, 1f),
                                                    leftPanY = (cur.leftPanY + pan.y / (h * 0.5f)).coerceIn(-1f, 1f)
                                                )
                                            }
                                        }
                                        .testTag("split_touch_top")
                                )
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxSize()
                                        .pointerInput(splitConfig.orientation) {
                                            detectTransformGestures { _, pan, zoom, _ ->
                                                val cur = latestSplitConfig
                                                if (cur.rightImagePath == null) return@detectTransformGestures
                                                val w = size.width.coerceAtLeast(1).toFloat()
                                                val h = size.height.coerceAtLeast(1).toFloat()
                                                splitConfig = cur.copy(
                                                    rightZoom = (cur.rightZoom * zoom).coerceIn(1f, 4f),
                                                    rightPanX = (cur.rightPanX + pan.x / (w * 0.5f)).coerceIn(-1f, 1f),
                                                    rightPanY = (cur.rightPanY + pan.y / (h * 0.5f)).coerceIn(-1f, 1f)
                                                )
                                            }
                                        }
                                        .testTag("split_touch_bottom")
                                )
                            }
                        }
                    }
                }
                Surface(
                    onClick = { showFullPreview = true },
                    color = Color(0xAA0B0E17),
                    shape = RoundedCornerShape(50),
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .minimumInteractiveComponentSize()
                        .padding(4.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(Icons.Rounded.Fullscreen, contentDescription = "Full screen preview", tint = Color.White, modifier = Modifier.size(14.dp))
                        Text(
                            if (activeFormat == MemeFormatKind.SPLIT) "Drag halves • Zoom" else "Tap to zoom",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White
                        )
                    }
                }
            }
            StudioStatusPill(
                message = statusMessage,
                onDismiss = { statusMessage = null },
                compact = true,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 52.dp)
            )
        }

        // Contextual Controls Sheet
        Surface(
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 4.dp,
            modifier = Modifier.fillMaxWidth().weight(1.05f)
        ) {
            when (activeFormat) {
                MemeFormatKind.CHAT -> FakeChatControls(
                    config = chatConfig,
                    newMessageText = newMessageText,
                    newMessageOutgoing = newMessageOutgoing,
                    onConfigChange = { chatConfig = it },
                    onNewMessageTextChange = { newMessageText = it },
                    onNewMessageOutgoingChange = { newMessageOutgoing = it },
                    onPickAvatar = { chatAvatarPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                    onPickMessagePhoto = { chatPhotoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
                )
                MemeFormatKind.NEWS -> BreakingNewsControls(
                    config = newsConfig,
                    onConfigChange = { newsConfig = it },
                    onPickBackground = { newsBgPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
                )
                MemeFormatKind.POST -> SocialPostControls(
                    config = postConfig,
                    onConfigChange = { postConfig = it },
                    onPickAvatar = { postAvatarPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                    onPickAttachment = { postAttachPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
                )
                MemeFormatKind.QUOTE -> QuoteCardControls(
                    config = quoteConfig,
                    onConfigChange = { quoteConfig = it },
                    onPickBackground = { quoteBgPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
                )
                MemeFormatKind.POLL -> PollCardControls(
                    config = pollConfig,
                    onConfigChange = { pollConfig = it },
                    onPickAvatar = { pollAvatarPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
                )
                MemeFormatKind.SPLIT -> SplitCardControls(
                    config = splitConfig,
                    onConfigChange = { splitConfig = it },
                    onPickLeft = { splitLeftPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                    onPickRight = { splitRightPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
                )
            }
        }
    }

    if (showFullPreview && previewBitmap != null) {
        Dialog(
            onDismissRequest = { showFullPreview = false },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xF005070D))
                    .padding(16.dp)
            ) {
                val fullBmp = previewBitmap
                if (fullBmp != null) {
                    Image(
                        bitmap = fullBmp,
                        contentDescription = "Full screen ${activeFormat.label} preview",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { showFullPreview = false }
                    )
                }
                Surface(
                    onClick = { showFullPreview = false },
                    color = Color(0xCC1B2235),
                    shape = RoundedCornerShape(50),
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = 12.dp)
                        .testTag("format_close_full_preview")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close preview", tint = Color.White, modifier = Modifier.size(18.dp))
                        Text("Close", color = Color.White, style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }
    }
}

@Composable
private fun FakeChatControls(
    config: FakeChatConfig,
    newMessageText: String,
    newMessageOutgoing: Boolean,
    onConfigChange: (FakeChatConfig) -> Unit,
    onNewMessageTextChange: (String) -> Unit,
    onNewMessageOutgoingChange: (Boolean) -> Unit,
    onPickAvatar: () -> Unit,
    onPickMessagePhoto: () -> Unit
) {
    val hapticView = LocalView.current
    var editingMessage by remember { mutableStateOf<ChatMessageItem?>(null) }
    var editMessageText by remember { mutableStateOf("") }
    var editMessageTime by remember { mutableStateOf("") }

    LazyColumn(
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Text("Quick Starters", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
            val chatPresetScroll = rememberScrollState()
            val bgFade = MaterialTheme.colorScheme.background
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScrollFade(chatPresetScroll, bgFade)
                    .horizontalScroll(chatPresetScroll)
            ) {
                FormatDraftStore.chatPresets().forEach { preset ->
                    FilterChip(
                        selected = false,
                        onClick = { onConfigChange(preset.config) },
                        label = { Text("${preset.lang} • ${preset.label}") },
                        modifier = Modifier.testTag("chat_preset_${preset.id}")
                    )
                }
            }
        }
        item {
            val chatThemeScroll = rememberScrollState()
            val bgFade = MaterialTheme.colorScheme.background
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScrollFade(chatThemeScroll, bgFade)
                    .horizontalScroll(chatThemeScroll)
            ) {
                ChatTheme.entries.forEach { theme ->
                    FilterChip(
                        selected = config.theme == theme,
                        onClick = { onConfigChange(config.copy(theme = theme)) },
                        label = { Text(theme.label) }
                    )
                }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = config.contactName,
                    onValueChange = { onConfigChange(config.copy(contactName = it)) },
                    label = { Text("Contact Name") },
                    singleLine = true,
                    modifier = Modifier.weight(1f).testTag("chat_contact_input")
                )
                OutlinedTextField(
                    value = config.statusText,
                    onValueChange = { onConfigChange(config.copy(statusText = it)) },
                    label = { Text("Status") },
                    singleLine = true,
                    modifier = Modifier.weight(0.7f)
                )
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = onPickAvatar, modifier = Modifier.testTag("chat_avatar_btn")) {
                    Icon(Icons.Rounded.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (config.avatarPath != null) "Change Avatar" else "Pick Avatar")
                }
                if (config.avatarPath != null) {
                    FilterChip(selected = false, onClick = { onConfigChange(config.copy(avatarPath = null)) }, label = { Text("Clear") })
                }
            }
        }
        item {
            Text("Add Message", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary)
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = newMessageText,
                    onValueChange = onNewMessageTextChange,
                    label = { Text("Type TE / HI / EN punchline") },
                    singleLine = true,
                    modifier = Modifier.weight(1f).testTag("chat_new_msg_input")
                )
                FilterChip(
                    selected = newMessageOutgoing,
                    onClick = { onNewMessageOutgoingChange(!newMessageOutgoing) },
                    label = { Text(if (newMessageOutgoing) "Me" else "Them") }
                )
                Button(
                    onClick = {
                        if (newMessageText.isNotBlank()) {
                            StudioHaptics.tick(hapticView)
                            onConfigChange(
                                config.copy(
                                    messages = config.messages + ChatMessageItem(
                                        text = newMessageText.trim(),
                                        isOutgoing = newMessageOutgoing,
                                        timeLabel = "10:${(43 + config.messages.size).coerceAtMost(59)} PM"
                                    )
                                )
                            )
                            onNewMessageTextChange("")
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = StudioEmerald, contentColor = Color(0xFF061611)),
                    modifier = Modifier.testTag("chat_add_msg_btn")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = "Add message")
                }
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.horizontalScroll(rememberScrollState()).padding(top = 6.dp)
            ) {
                FilterChip(
                    selected = false,
                    onClick = {
                        StudioHaptics.tick(hapticView)
                        onConfigChange(
                            config.copy(
                                messages = config.messages + ChatMessageItem(
                                    text = "TODAY",
                                    isOutgoing = false,
                                    timeLabel = "",
                                    kind = ChatMessageKind.DATE_DIVIDER
                                )
                            )
                        )
                    },
                    leadingIcon = { Icon(Icons.Rounded.Today, contentDescription = null, modifier = Modifier.size(15.dp)) },
                    label = { Text("+ Today", maxLines = 1, softWrap = false) },
                    modifier = Modifier.testTag("chat_add_today_chip")
                )
                FilterChip(
                    selected = false,
                    onClick = {
                        StudioHaptics.tick(hapticView)
                        onConfigChange(
                            config.copy(
                                messages = config.messages + ChatMessageItem(
                                    text = "YESTERDAY",
                                    isOutgoing = false,
                                    timeLabel = "",
                                    kind = ChatMessageKind.DATE_DIVIDER
                                )
                            )
                        )
                    },
                    leadingIcon = { Icon(Icons.Rounded.Today, contentDescription = null, modifier = Modifier.size(15.dp)) },
                    label = { Text("+ Yesterday", maxLines = 1, softWrap = false) },
                    modifier = Modifier.testTag("chat_add_yesterday_chip")
                )
                FilterChip(
                    selected = false,
                    onClick = {
                        StudioHaptics.tick(hapticView)
                        onConfigChange(
                            config.copy(
                                messages = config.messages + ChatMessageItem(
                                    text = "typing…",
                                    isOutgoing = false,
                                    timeLabel = "",
                                    kind = ChatMessageKind.TYPING
                                )
                            )
                        )
                    },
                    leadingIcon = { Icon(Icons.Rounded.MoreHoriz, contentDescription = null, modifier = Modifier.size(15.dp)) },
                    label = { Text("+ Typing…", maxLines = 1, softWrap = false) },
                    modifier = Modifier.testTag("chat_add_typing_chip")
                )
                FilterChip(
                    selected = false,
                    onClick = {
                        StudioHaptics.tick(hapticView)
                        onPickMessagePhoto()
                    },
                    leadingIcon = { Icon(Icons.Rounded.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(15.dp)) },
                    label = { Text("+ Photo", maxLines = 1, softWrap = false) },
                    modifier = Modifier.testTag("chat_add_photo_chip")
                )
            }
        }
        item {
            Text("Messages (${config.messages.size})", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary)
        }
        items(config.messages.size, key = { config.messages[it].id }) { idx ->
            val msg = config.messages[idx]
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        editingMessage = msg
                        editMessageText = msg.text
                        editMessageTime = msg.timeLabel
                    }
                    .testTag("chat_msg_card_$idx")
            ) {
                Column(modifier = Modifier.fillMaxWidth().padding(start = 10.dp, end = 4.dp, top = 6.dp, bottom = 2.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            val headerLabel = when (msg.kind) {
                                ChatMessageKind.DATE_DIVIDER -> "Date Divider"
                                ChatMessageKind.TYPING -> "${config.contactName} • Typing…"
                                ChatMessageKind.PHOTO -> "${if (msg.isOutgoing) "Me" else config.contactName} • Photo • ${msg.timeLabel}"
                                ChatMessageKind.TEXT -> if (msg.isOutgoing) "Me • ${msg.timeLabel}" else "${config.contactName} • ${msg.timeLabel}"
                            }
                            Text(
                                text = headerLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (msg.kind == ChatMessageKind.DATE_DIVIDER) Color(0xFFFFD43B) else if (msg.isOutgoing) StudioEmerald else ElectricCyan
                            )
                            Text(
                                msg.text.ifBlank { if (msg.kind == ChatMessageKind.PHOTO) "(photo message)" else "" },
                                style = MaterialTheme.typography.bodySmall,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        IconButton(onClick = {
                            editingMessage = msg
                            editMessageText = msg.text
                            editMessageTime = msg.timeLabel
                        }) {
                            Icon(Icons.Rounded.Edit, contentDescription = "Edit message", tint = Color.White.copy(alpha = 0.85f))
                        }
                        IconButton(onClick = {
                            val updated = config.messages.toMutableList()
                            updated[idx] = msg.copy(isOutgoing = !msg.isOutgoing)
                            onConfigChange(config.copy(messages = updated))
                        }) {
                            Icon(Icons.Rounded.SwapHoriz, contentDescription = "Toggle sender", tint = ElectricCyan)
                        }
                        IconButton(onClick = {
                            onConfigChange(config.copy(messages = config.messages.filterNot { it.id == msg.id }))
                        }) {
                            Icon(Icons.Rounded.Delete, contentDescription = "Delete message", tint = StudioCoral)
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = {
                                    if (idx > 0) {
                                        val updated = config.messages.toMutableList()
                                        val item = updated.removeAt(idx)
                                        updated.add(idx - 1, item)
                                        onConfigChange(config.copy(messages = updated))
                                    }
                                },
                                enabled = idx > 0
                            ) {
                                Icon(Icons.Rounded.ArrowUpward, contentDescription = "Move message up", modifier = Modifier.size(18.dp))
                            }
                            IconButton(
                                onClick = {
                                    if (idx < config.messages.lastIndex) {
                                        val updated = config.messages.toMutableList()
                                        val item = updated.removeAt(idx)
                                        updated.add(idx + 1, item)
                                        onConfigChange(config.copy(messages = updated))
                                    }
                                },
                                enabled = idx < config.messages.lastIndex
                            ) {
                                Icon(Icons.Rounded.ArrowDownward, contentDescription = "Move message down", modifier = Modifier.size(18.dp))
                            }
                        }
                        if (msg.isOutgoing) {
                            FilterChip(
                                selected = msg.readStatus == ChatReadStatus.READ,
                                onClick = {
                                    val next = when (msg.readStatus) {
                                        ChatReadStatus.SENT -> ChatReadStatus.DELIVERED
                                        ChatReadStatus.DELIVERED -> ChatReadStatus.READ
                                        ChatReadStatus.READ -> ChatReadStatus.SENT
                                    }
                                    val updated = config.messages.toMutableList()
                                    updated[idx] = msg.copy(readStatus = next)
                                    onConfigChange(config.copy(messages = updated))
                                },
                                label = { Text(msg.readStatus.label) }
                            )
                        }
                    }
                }
            }
        }
    }

    val editing = editingMessage
    if (editing != null) {
        AlertDialog(
            onDismissRequest = { editingMessage = null },
            title = { Text("Edit Message") },
            text = {
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.verticalScroll(rememberScrollState()).imePadding()
                ) {
                    OutlinedTextField(
                        value = editMessageText,
                        onValueChange = { editMessageText = it },
                        label = { Text("Message text") },
                        minLines = 2,
                        maxLines = 4,
                        modifier = Modifier.fillMaxWidth().testTag("chat_edit_msg_input")
                    )
                    OutlinedTextField(
                        value = editMessageTime,
                        onValueChange = { editMessageTime = it },
                        label = { Text("Timestamp") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val trimmed = editMessageText.trim()
                        if (trimmed.isNotEmpty()) {
                            onConfigChange(
                                config.copy(
                                    messages = config.messages.map {
                                        if (it.id == editing.id) it.copy(text = trimmed, timeLabel = editMessageTime.trim().ifBlank { it.timeLabel })
                                        else it
                                    }
                                )
                            )
                        }
                        editingMessage = null
                    },
                    modifier = Modifier.testTag("chat_edit_msg_save")
                ) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { editingMessage = null }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun BreakingNewsControls(
    config: BreakingNewsConfig,
    onConfigChange: (BreakingNewsConfig) -> Unit,
    onPickBackground: () -> Unit
) {
    LazyColumn(
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Text("Quick Starters", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
            val newsPresetScroll = rememberScrollState()
            val bgFade = MaterialTheme.colorScheme.background
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScrollFade(newsPresetScroll, bgFade)
                    .horizontalScroll(newsPresetScroll)
            ) {
                FormatDraftStore.newsPresets().forEach { preset ->
                    FilterChip(
                        selected = false,
                        onClick = { onConfigChange(preset.config.copy(backgroundImagePath = config.backgroundImagePath)) },
                        label = { Text("${preset.lang} • ${preset.label}") },
                        modifier = Modifier.testTag("news_preset_${preset.id}")
                    )
                }
            }
        }
        item {
            val newsThemeScroll = rememberScrollState()
            val bgFade = MaterialTheme.colorScheme.background
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScrollFade(newsThemeScroll, bgFade)
                    .horizontalScroll(newsThemeScroll)
            ) {
                NewsTheme.entries.forEach { theme ->
                    FilterChip(
                        selected = config.theme == theme,
                        onClick = { onConfigChange(config.copy(theme = theme)) },
                        label = { Text(theme.label) }
                    )
                }
                Spacer(Modifier.width(4.dp))
                Text("LIVE", style = MaterialTheme.typography.labelSmall)
                Switch(
                    checked = config.showLiveBadge,
                    onCheckedChange = { onConfigChange(config.copy(showLiveBadge = it)) }
                )
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = onPickBackground, modifier = Modifier.testTag("news_bg_btn")) {
                    Icon(Icons.Rounded.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (config.backgroundImagePath != null) "Change Photo" else "Pick News Photo")
                }
                if (config.backgroundImagePath != null) {
                    FilterChip(selected = false, onClick = { onConfigChange(config.copy(backgroundImagePath = null)) }, label = { Text("Remove") })
                }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = config.channelName,
                    onValueChange = { onConfigChange(config.copy(channelName = it)) },
                    label = { Text("Channel Bug") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = config.locationTag,
                    onValueChange = { onConfigChange(config.copy(locationTag = it)) },
                    label = { Text("City / Tag") },
                    singleLine = true,
                    modifier = Modifier.weight(0.8f)
                )
            }
        }
        item {
            OutlinedTextField(
                value = config.headline,
                onValueChange = { onConfigChange(config.copy(headline = it)) },
                label = { Text("Breaking Headline") },
                maxLines = 2,
                modifier = Modifier.fillMaxWidth().testTag("news_headline_input")
            )
        }
        item {
            OutlinedTextField(
                value = config.subHeadline,
                onValueChange = { onConfigChange(config.copy(subHeadline = it)) },
                label = { Text("Sub-headline") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        }
        item {
            OutlinedTextField(
                value = config.tickerText,
                onValueChange = { onConfigChange(config.copy(tickerText = it)) },
                label = { Text("Bottom Ticker Strip") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun SocialPostControls(
    config: SocialPostConfig,
    onConfigChange: (SocialPostConfig) -> Unit,
    onPickAvatar: () -> Unit,
    onPickAttachment: () -> Unit
) {
    LazyColumn(
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Text("Quick Starters", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
            val postPresetScroll = rememberScrollState()
            val bgFade = MaterialTheme.colorScheme.background
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScrollFade(postPresetScroll, bgFade)
                    .horizontalScroll(postPresetScroll)
            ) {
                FormatDraftStore.postPresets().forEach { preset ->
                    FilterChip(
                        selected = false,
                        onClick = { onConfigChange(preset.config.copy(avatarPath = config.avatarPath, attachedImagePath = config.attachedImagePath)) },
                        label = { Text("${preset.lang} • ${preset.label}") },
                        modifier = Modifier.testTag("post_preset_${preset.id}")
                    )
                }
            }
        }
        item {
            val postThemeScroll = rememberScrollState()
            val bgFade = MaterialTheme.colorScheme.background
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScrollFade(postThemeScroll, bgFade)
                    .horizontalScroll(postThemeScroll)
            ) {
                PostTheme.entries.forEach { theme ->
                    FilterChip(
                        selected = config.theme == theme,
                        onClick = { onConfigChange(config.copy(theme = theme)) },
                        label = { Text(theme.label) }
                    )
                }
                Spacer(Modifier.width(4.dp))
                Text("Verified", style = MaterialTheme.typography.labelSmall)
                Switch(
                    checked = config.isVerified,
                    onCheckedChange = { onConfigChange(config.copy(isVerified = it)) }
                )
            }
        }
        item {
            val postActionsScroll = rememberScrollState()
            val bgFade = MaterialTheme.colorScheme.background
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScrollFade(postActionsScroll, bgFade)
                    .horizontalScroll(postActionsScroll)
            ) {
                OutlinedButton(onClick = onPickAvatar, modifier = Modifier.testTag("post_avatar_btn")) {
                    Icon(Icons.Rounded.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (config.avatarPath != null) "Change Avatar" else "Avatar")
                }
                OutlinedButton(onClick = onPickAttachment, modifier = Modifier.testTag("post_attach_btn")) {
                    Icon(Icons.Rounded.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (config.attachedImagePath != null) "Change Image" else "Attach Photo")
                }
                if (config.attachedImagePath != null) {
                    FilterChip(selected = false, onClick = { onConfigChange(config.copy(attachedImagePath = null)) }, label = { Text("Remove Img") })
                }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = config.displayName,
                    onValueChange = { onConfigChange(config.copy(displayName = it)) },
                    label = { Text("Display Name") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = config.handle,
                    onValueChange = { onConfigChange(config.copy(handle = it)) },
                    label = { Text("@handle") },
                    singleLine = true,
                    modifier = Modifier.weight(0.9f)
                )
            }
        }
        item {
            OutlinedTextField(
                value = config.body,
                onValueChange = { onConfigChange(config.copy(body = it)) },
                label = { Text("Post text (TE / HI / EN)") },
                minLines = 2,
                maxLines = 4,
                modifier = Modifier.fillMaxWidth().testTag("post_body_input")
            )
        }
        item {
            OutlinedTextField(
                value = config.timestampLabel,
                onValueChange = { onConfigChange(config.copy(timestampLabel = it)) },
                label = { Text("Timestamp") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = config.repliesCount,
                    onValueChange = { onConfigChange(config.copy(repliesCount = it)) },
                    label = { Text("Replies") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = config.repostsCount,
                    onValueChange = { onConfigChange(config.copy(repostsCount = it)) },
                    label = { Text("Reposts") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = config.likesCount,
                    onValueChange = { onConfigChange(config.copy(likesCount = it)) },
                    label = { Text("Likes") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun QuoteCardControls(
    config: QuoteCardConfig,
    onConfigChange: (QuoteCardConfig) -> Unit,
    onPickBackground: () -> Unit
) {
    val presets = remember { FormatDraftStore.quotePresets() }
    LazyColumn(contentPadding = PaddingValues(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Text("Quick Starters", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary)
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.horizontalScroll(rememberScrollState()).padding(top = 4.dp)
            ) {
                presets.forEach { preset ->
                    FilterChip(
                        selected = false,
                        onClick = { onConfigChange(preset.config.copy(backgroundImagePath = config.backgroundImagePath)) },
                        label = { Text("${preset.lang} • ${preset.label}", maxLines = 1, softWrap = false) },
                        modifier = Modifier.testTag("quote_preset_${preset.id}")
                    )
                }
            }
        }
        item {
            Text("Card Theme", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary)
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.horizontalScroll(rememberScrollState()).padding(top = 4.dp)
            ) {
                QuoteTheme.entries.forEach { theme ->
                    FilterChip(
                        selected = config.theme == theme,
                        onClick = { onConfigChange(config.copy(theme = theme)) },
                        label = { Text(theme.label, maxLines = 1, softWrap = false) },
                        modifier = Modifier.testTag("quote_theme_${theme.name}")
                    )
                }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedButton(
                    onClick = onPickBackground,
                    modifier = Modifier.weight(1f).testTag("quote_pick_bg_btn")
                ) {
                    Icon(Icons.Rounded.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (config.backgroundImagePath != null) "Change Photo" else "Bg Photo", maxLines = 1, softWrap = false)
                }
                if (config.backgroundImagePath != null) {
                    IconButton(onClick = { onConfigChange(config.copy(backgroundImagePath = null)) }) {
                        Icon(Icons.Rounded.Close, contentDescription = "Remove background photo", tint = StudioCoral)
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("“ ”", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.secondary)
                    Spacer(Modifier.width(4.dp))
                    Switch(
                        checked = config.showQuoteMark,
                        onCheckedChange = { onConfigChange(config.copy(showQuoteMark = it)) },
                        modifier = Modifier.testTag("quote_mark_switch")
                    )
                }
            }
        }
        item {
            OutlinedTextField(
                value = config.badgeText,
                onValueChange = { onConfigChange(config.copy(badgeText = it)) },
                label = { Text("Top Badge (e.g. PUBLIC NOTICE)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("quote_badge_input")
            )
        }
        item {
            OutlinedTextField(
                value = config.quoteText,
                onValueChange = { onConfigChange(config.copy(quoteText = it)) },
                label = { Text("Quote / Notice (TE / HI / EN)") },
                minLines = 2,
                maxLines = 5,
                modifier = Modifier.fillMaxWidth().testTag("quote_body_input")
            )
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = config.authorText,
                    onValueChange = { onConfigChange(config.copy(authorText = it)) },
                    label = { Text("Author / Role") },
                    singleLine = true,
                    modifier = Modifier.weight(1f).testTag("quote_author_input")
                )
                OutlinedTextField(
                    value = config.footerTag,
                    onValueChange = { onConfigChange(config.copy(footerTag = it)) },
                    label = { Text("Footer @handle") },
                    singleLine = true,
                    modifier = Modifier.weight(0.9f).testTag("quote_footer_input")
                )
            }
        }
    }
}

@Composable
private fun PollCardControls(
    config: PollCardConfig,
    onConfigChange: (PollCardConfig) -> Unit,
    onPickAvatar: () -> Unit
) {
    val hapticView = LocalView.current
    val presets = remember { FormatDraftStore.pollPresets() }
    val pcts = config.normalizedPercents()
    LazyColumn(contentPadding = PaddingValues(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Text("Quick Starters", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary)
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.horizontalScroll(rememberScrollState()).padding(top = 4.dp)
            ) {
                presets.forEach { preset ->
                    FilterChip(
                        selected = false,
                        onClick = {
                            StudioHaptics.tick(hapticView)
                            onConfigChange(preset.config)
                        },
                        label = { Text("${preset.lang} • ${preset.label}", maxLines = 1, softWrap = false) },
                        modifier = Modifier.testTag("poll_preset_${preset.id}")
                    )
                }
            }
        }
        item {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.horizontalScroll(rememberScrollState())
            ) {
                PollTheme.entries.forEach { theme ->
                    FilterChip(
                        selected = config.theme == theme,
                        onClick = {
                            StudioHaptics.tick(hapticView)
                            onConfigChange(config.copy(theme = theme))
                        },
                        label = { Text(theme.label, maxLines = 1, softWrap = false) },
                        modifier = Modifier.testTag("poll_theme_${theme.name}")
                    )
                }
                Text("Options:", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                listOf(2, 3, 4).forEach { count ->
                    FilterChip(
                        selected = config.optionCount == count,
                        onClick = {
                            StudioHaptics.tick(hapticView)
                            val updated = when (count) {
                                2 -> config.copy(optionCount = 2, optionBPercent = 100 - config.optionAPercent.coerceIn(0, 100))
                                3 -> config.copy(
                                    optionCount = 3,
                                    optionCPercent = if (config.optionCPercent == 0) 20 else config.optionCPercent
                                )
                                else -> config.copy(
                                    optionCount = 4,
                                    optionCPercent = if (config.optionCPercent == 0) 18 else config.optionCPercent,
                                    optionDPercent = if (config.optionDPercent == 0) 12 else config.optionDPercent
                                )
                            }
                            onConfigChange(updated)
                        },
                        label = { Text("$count", maxLines = 1, softWrap = false) },
                        modifier = Modifier.testTag("poll_option_count_$count")
                    )
                }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = config.authorName,
                    onValueChange = { onConfigChange(config.copy(authorName = it)) },
                    label = { Text("Profile Name (optional)") },
                    singleLine = true,
                    modifier = Modifier.weight(1f).testTag("poll_author_input")
                )
                OutlinedButton(onClick = onPickAvatar, modifier = Modifier.testTag("poll_avatar_btn")) {
                    Icon(Icons.Rounded.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(if (config.authorAvatarPath != null) "Avatar ✓" else "Avatar", maxLines = 1, softWrap = false)
                }
                if (config.authorAvatarPath != null) {
                    IconButton(onClick = { onConfigChange(config.copy(authorAvatarPath = null)) }) {
                        Icon(Icons.Rounded.Close, contentDescription = "Clear avatar", tint = StudioCoral)
                    }
                }
            }
        }
        item {
            OutlinedTextField(
                value = config.questionText,
                onValueChange = { onConfigChange(config.copy(questionText = it)) },
                label = { Text("Poll Question (TE / HI / EN)") },
                minLines = 2,
                maxLines = 3,
                modifier = Modifier.fillMaxWidth().testTag("poll_question_input")
            )
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = config.optionAText,
                        onValueChange = { onConfigChange(config.copy(optionAText = it)) },
                        label = { Text("Option A (${pcts.getOrElse(0) { 0 }}%)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("poll_option_a_input")
                    )
                    OutlinedTextField(
                        value = config.optionBText,
                        onValueChange = { onConfigChange(config.copy(optionBText = it)) },
                        label = { Text("Option B (${pcts.getOrElse(1) { 0 }}%)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("poll_option_b_input")
                    )
                }
                if (config.optionCount >= 3) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = config.optionCText,
                            onValueChange = { onConfigChange(config.copy(optionCText = it)) },
                            label = { Text("Option C (${pcts.getOrElse(2) { 0 }}%)") },
                            singleLine = true,
                            modifier = Modifier.weight(1f).testTag("poll_option_c_input")
                        )
                        if (config.optionCount >= 4) {
                            OutlinedTextField(
                                value = config.optionDText,
                                onValueChange = { onConfigChange(config.copy(optionDText = it)) },
                                label = { Text("Option D (${pcts.getOrElse(3) { 0 }}%)") },
                                singleLine = true,
                                modifier = Modifier.weight(1f).testTag("poll_option_d_input")
                            )
                        }
                    }
                }
            }
        }
        item {
            if (config.optionCount == 2) {
                ResettableSliderRow(
                    label = "Vote Split (A vs B)",
                    valueText = "${config.optionAPercent}% / ${100 - config.optionAPercent}%",
                    value = config.optionAPercent.toFloat(),
                    defaultValue = 50f,
                    onValueChange = { v ->
                        val a = v.toInt().coerceIn(0, 100)
                        onConfigChange(config.copy(optionAPercent = a, optionBPercent = 100 - a))
                    },
                    valueRange = 0f..100f,
                    resetEpsilon = 1f,
                    sliderTestTag = "poll_split_slider",
                    resetTestTag = "poll_split_reset"
                )
            } else {
                ResettableSliderRow(
                    label = "Option A Weight",
                    valueText = "${pcts.getOrElse(0) { 0 }}%",
                    value = config.optionAPercent.toFloat(),
                    defaultValue = 40f,
                    onValueChange = { onConfigChange(config.copy(optionAPercent = it.toInt())) },
                    valueRange = 0f..100f,
                    resetEpsilon = 1f,
                    sliderTestTag = "poll_a_weight_slider",
                    resetTestTag = "poll_a_weight_reset"
                )
                ResettableSliderRow(
                    label = "Option B Weight",
                    valueText = "${pcts.getOrElse(1) { 0 }}%",
                    value = config.optionBPercent.toFloat(),
                    defaultValue = 30f,
                    onValueChange = { onConfigChange(config.copy(optionBPercent = it.toInt())) },
                    valueRange = 0f..100f,
                    resetEpsilon = 1f,
                    sliderTestTag = "poll_b_weight_slider",
                    resetTestTag = "poll_b_weight_reset"
                )
                ResettableSliderRow(
                    label = "Option C Weight",
                    valueText = "${pcts.getOrElse(2) { 0 }}%",
                    value = config.optionCPercent.toFloat(),
                    defaultValue = 20f,
                    onValueChange = { onConfigChange(config.copy(optionCPercent = it.toInt())) },
                    valueRange = 0f..100f,
                    resetEpsilon = 1f,
                    sliderTestTag = "poll_c_weight_slider",
                    resetTestTag = "poll_c_weight_reset"
                )
                if (config.optionCount >= 4) {
                    ResettableSliderRow(
                        label = "Option D Weight",
                        valueText = "${pcts.getOrElse(3) { 0 }}%",
                        value = config.optionDPercent.toFloat(),
                        defaultValue = 10f,
                        onValueChange = { onConfigChange(config.copy(optionDPercent = it.toInt())) },
                        valueRange = 0f..100f,
                        resetEpsilon = 1f,
                        sliderTestTag = "poll_d_weight_slider",
                        resetTestTag = "poll_d_weight_reset"
                    )
                }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = config.badgeText,
                    onValueChange = { onConfigChange(config.copy(badgeText = it)) },
                    label = { Text("Badge") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = config.totalVotesLabel,
                    onValueChange = { onConfigChange(config.copy(totalVotesLabel = it)) },
                    label = { Text("Votes Label") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = config.footerTag,
                    onValueChange = { onConfigChange(config.copy(footerTag = it)) },
                    label = { Text("@handle") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun SplitCardControls(
    config: SplitCardConfig,
    onConfigChange: (SplitCardConfig) -> Unit,
    onPickLeft: () -> Unit,
    onPickRight: () -> Unit
) {
    val hapticView = LocalView.current
    val presets = remember { FormatDraftStore.splitPresets() }
    val accents = remember {
        listOf(
            "Gold" to 0xFFFFD43BL.toInt(),
            "Cyan" to 0xFF00E5FFL.toInt(),
            "Mint" to 0xFF00E676L.toInt(),
            "Coral" to 0xFFFF7043L.toInt()
        )
    }
    val dividerColors = remember {
        listOf(
            0xFF0A0D14L.toInt(),
            0xFFFFFFFFL.toInt(),
            0xFFFFD43BL.toInt(),
            0xFF00E5FFL.toInt()
        )
    }
    val hasCropShift = config.leftZoom > 1.02f || config.rightZoom > 1.02f ||
        kotlin.math.abs(config.leftPanX) > 0.02f || kotlin.math.abs(config.leftPanY) > 0.02f ||
        kotlin.math.abs(config.rightPanX) > 0.02f || kotlin.math.abs(config.rightPanY) > 0.02f

    LazyColumn(contentPadding = PaddingValues(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Text("Quick Starters", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary)
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.horizontalScroll(rememberScrollState()).padding(top = 4.dp)
            ) {
                presets.forEach { preset ->
                    FilterChip(
                        selected = false,
                        onClick = {
                            StudioHaptics.tick(hapticView)
                            onConfigChange(
                                preset.config.copy(
                                    leftImagePath = config.leftImagePath,
                                    rightImagePath = config.rightImagePath,
                                    leftZoom = config.leftZoom,
                                    leftPanX = config.leftPanX,
                                    leftPanY = config.leftPanY,
                                    rightZoom = config.rightZoom,
                                    rightPanX = config.rightPanX,
                                    rightPanY = config.rightPanY,
                                    dividerWidthDp = config.dividerWidthDp,
                                    dividerColorHex = config.dividerColorHex,
                                    labelPlacement = config.labelPlacement
                                )
                            )
                        },
                        label = { Text("${preset.lang} • ${preset.label}", maxLines = 1, softWrap = false) },
                        modifier = Modifier.testTag("split_preset_${preset.id}")
                    )
                }
            }
        }
        item {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.horizontalScroll(rememberScrollState())
            ) {
                SplitOrientation.entries.forEach { orientation ->
                    FilterChip(
                        selected = config.orientation == orientation,
                        onClick = {
                            StudioHaptics.tick(hapticView)
                            onConfigChange(config.copy(orientation = orientation))
                        },
                        label = { Text(orientation.label, maxLines = 1, softWrap = false) },
                        modifier = Modifier.testTag("split_orientation_${orientation.name}")
                    )
                }
                SplitLabelPlacement.entries.forEach { placement ->
                    FilterChip(
                        selected = config.labelPlacement == placement,
                        onClick = {
                            StudioHaptics.tick(hapticView)
                            onConfigChange(config.copy(labelPlacement = placement))
                        },
                        label = { Text("Label: ${placement.label}", maxLines = 1, softWrap = false) },
                        modifier = Modifier.testTag("split_label_place_${placement.name}")
                    )
                }
            }
        }
        item {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.horizontalScroll(rememberScrollState())
            ) {
                accents.forEach { (name, hex) ->
                    FilterChip(
                        selected = config.accentHex == hex,
                        onClick = {
                            StudioHaptics.tick(hapticView)
                            onConfigChange(config.copy(accentHex = hex))
                        },
                        label = { Text(name, maxLines = 1, softWrap = false) }
                    )
                }
                if (hasCropShift) {
                    FilterChip(
                        selected = false,
                        onClick = {
                            StudioHaptics.tick(hapticView)
                            onConfigChange(
                                config.copy(
                                    leftZoom = 1f, leftPanX = 0f, leftPanY = 0f,
                                    rightZoom = 1f, rightPanX = 0f, rightPanY = 0f
                                )
                            )
                        },
                        leadingIcon = { Icon(Icons.Rounded.RestartAlt, contentDescription = null, modifier = Modifier.size(15.dp)) },
                        label = { Text("Reset Pan/Zoom", maxLines = 1, softWrap = false) },
                        modifier = Modifier.testTag("split_reset_pan_zoom_chip")
                    )
                }
            }
        }
        item {
            ResettableSliderRow(
                label = "Divider Width",
                valueText = "${config.dividerWidthDp.toInt()}dp",
                value = config.dividerWidthDp,
                defaultValue = 14f,
                onValueChange = { onConfigChange(config.copy(dividerWidthDp = it)) },
                valueRange = 0f..44f,
                resetEpsilon = 0.5f,
                sliderTestTag = "split_divider_width_slider",
                resetTestTag = "split_divider_width_reset"
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Divider Color:", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                dividerColors.forEach { hex ->
                    val selected = config.dividerColorHex == hex
                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(Color(hex))
                            .border(
                                width = if (selected) 2.5.dp else 1.dp,
                                color = if (selected) ElectricCyan else Color.White.copy(alpha = 0.35f),
                                shape = CircleShape
                            )
                            .clickable {
                                StudioHaptics.tick(hapticView)
                                onConfigChange(config.copy(dividerColorHex = hex))
                            }
                    )
                }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = onPickLeft,
                    modifier = Modifier.weight(1f).testTag("split_pick_left_btn")
                ) {
                    Icon(Icons.Rounded.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (config.leftImagePath != null) "Change #1" else "Photo #1", maxLines = 1, softWrap = false)
                }
                OutlinedButton(
                    onClick = onPickRight,
                    modifier = Modifier.weight(1f).testTag("split_pick_right_btn")
                ) {
                    Icon(Icons.Rounded.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (config.rightImagePath != null) "Change #2" else "Photo #2", maxLines = 1, softWrap = false)
                }
                IconButton(
                    onClick = {
                        StudioHaptics.tick(hapticView)
                        onConfigChange(
                            config.copy(
                                leftImagePath = config.rightImagePath,
                                rightImagePath = config.leftImagePath,
                                leftLabel = config.rightLabel,
                                rightLabel = config.leftLabel,
                                leftZoom = config.rightZoom,
                                leftPanX = config.rightPanX,
                                leftPanY = config.rightPanY,
                                rightZoom = config.leftZoom,
                                rightPanX = config.leftPanX,
                                rightPanY = config.leftPanY
                            )
                        )
                    },
                    modifier = Modifier.testTag("split_swap_btn")
                ) {
                    Icon(Icons.Rounded.SwapHoriz, contentDescription = "Swap panels", tint = ElectricCyan)
                }
            }
        }
        item {
            OutlinedTextField(
                value = config.headerText,
                onValueChange = { onConfigChange(config.copy(headerText = it)) },
                label = { Text("Top Title (e.g. EXPECTATION vs REALITY)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("split_header_input")
            )
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = config.leftLabel,
                    onValueChange = { onConfigChange(config.copy(leftLabel = it)) },
                    label = { Text("First Label") },
                    singleLine = true,
                    modifier = Modifier.weight(1f).testTag("split_left_label_input")
                )
                OutlinedTextField(
                    value = config.rightLabel,
                    onValueChange = { onConfigChange(config.copy(rightLabel = it)) },
                    label = { Text("Second Label") },
                    singleLine = true,
                    modifier = Modifier.weight(1f).testTag("split_right_label_input")
                )
            }
        }
        item {
            OutlinedTextField(
                value = config.footerTag,
                onValueChange = { onConfigChange(config.copy(footerTag = it)) },
                label = { Text("Footer @handle") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}
