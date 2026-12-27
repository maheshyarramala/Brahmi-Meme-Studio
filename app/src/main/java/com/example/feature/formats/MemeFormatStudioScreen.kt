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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.Chat
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.Newspaper
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Tag
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.generator.BreakingNewsConfig
import com.example.core.generator.ChatMessageItem
import com.example.core.generator.ChatReadStatus
import com.example.core.generator.ChatTheme
import com.example.core.generator.FakeChatConfig
import com.example.core.generator.FormatDraftStore
import com.example.core.generator.MemeFormatDraftBundle
import com.example.core.generator.MemeFormatEngine
import com.example.core.generator.MemeFormatKind
import com.example.core.generator.NewsTheme
import com.example.core.generator.PostTheme
import com.example.core.generator.SocialPostConfig
import com.example.core.storage.MediaFileManager
import com.example.domain.model.AppFont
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

    var activeFormat by remember { mutableStateOf(initialDraft?.activeFormat ?: MemeFormatKind.CHAT) }
    var chatConfig by remember { mutableStateOf(initialDraft?.chatConfig ?: FakeChatConfig()) }
    var newsConfig by remember { mutableStateOf(initialDraft?.newsConfig ?: BreakingNewsConfig()) }
    var postConfig by remember { mutableStateOf(initialDraft?.postConfig ?: SocialPostConfig()) }
    var newMessageText by remember { mutableStateOf("") }
    var newMessageOutgoing by remember { mutableStateOf(true) }
    var statusMessage by remember { mutableStateOf<String?>(if (initialDraft != null) "Draft restored" else null) }
    var isExporting by remember { mutableStateOf(false) }
    var showFullPreview by remember { mutableStateOf(false) }

    var previewBitmap by remember { mutableStateOf<ImageBitmap?>(null) }

    // Auto-save draft changes cleanly after a short debounce
    LaunchedEffect(activeFormat, chatConfig, newsConfig, postConfig) {
        delay(400L)
        withContext(Dispatchers.IO) {
            FormatDraftStore.saveDraft(
                draftFile,
                MemeFormatDraftBundle(activeFormat, chatConfig, newsConfig, postConfig)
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

    LaunchedEffect(activeFormat, chatConfig, newsConfig, postConfig, fonts) {
        val rendered = withContext(Dispatchers.Default) {
            when (activeFormat) {
                MemeFormatKind.CHAT -> engine.renderChat(chatConfig, widthPx = 720, customFonts = fonts)
                MemeFormatKind.NEWS -> engine.renderBreakingNews(newsConfig, widthPx = 720, heightPx = 720, customFonts = fonts)
                MemeFormatKind.POST -> engine.renderSocialPost(postConfig, widthPx = 720, customFonts = fonts)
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
                        MemeFormatKind.CHAT -> engine.renderChat(chatConfig, widthPx = 1080, customFonts = fonts)
                        MemeFormatKind.NEWS -> engine.renderBreakingNews(newsConfig, widthPx = 1080, heightPx = 1080, customFonts = fonts)
                        MemeFormatKind.POST -> engine.renderSocialPost(postConfig, widthPx = 1080, customFonts = fonts)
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
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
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
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier.padding(end = 6.dp).testTag("format_export_share_btn")
                ) {
                    Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Share", style = MaterialTheme.typography.labelLarge)
                }
            }
        }

        // Format Selector Tabs
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surfaceContainerLow)
                .padding(horizontal = 12.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            MemeFormatKind.entries.forEach { kind ->
                val icon = when (kind) {
                    MemeFormatKind.CHAT -> Icons.Rounded.Chat
                    MemeFormatKind.NEWS -> Icons.Rounded.Newspaper
                    MemeFormatKind.POST -> Icons.Rounded.Tag
                }
                FilterChip(
                    selected = activeFormat == kind,
                    onClick = { activeFormat = kind },
                    leadingIcon = { Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    label = { Text(kind.label, maxLines = 1) },
                    modifier = Modifier.testTag("format_tab_${kind.name}")
                )
            }
        }

        // Live Preview Canvas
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
                Image(
                    bitmap = bmp,
                    contentDescription = "${activeFormat.label} live preview, tap for full screen",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { showFullPreview = true }
                        .testTag("format_preview_image")
                )
                Surface(
                    color = Color(0xAA0B0E17),
                    shape = RoundedCornerShape(50),
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(4.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Icon(Icons.Rounded.Fullscreen, contentDescription = null, tint = Color.White, modifier = Modifier.size(14.dp))
                        Text("Tap to zoom", style = MaterialTheme.typography.labelSmall, color = Color.White)
                    }
                }
            }
            if (statusMessage != null) {
                Surface(
                    color = Color(0xDD121726),
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.6f)),
                    modifier = Modifier.align(Alignment.BottomCenter).padding(6.dp)
                ) {
                    Text(
                        statusMessage ?: "",
                        style = MaterialTheme.typography.labelSmall,
                        color = ElectricCyan,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                    )
                }
            }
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
                    onPickAvatar = { chatAvatarPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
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
                Image(
                    bitmap = previewBitmap!!,
                    contentDescription = "Full screen ${activeFormat.label} preview",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { showFullPreview = false }
                )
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
    onPickAvatar: () -> Unit
) {
    var editingMessage by remember { mutableStateOf<ChatMessageItem?>(null) }
    var editMessageText by remember { mutableStateOf("") }
    var editMessageTime by remember { mutableStateOf("") }

    LazyColumn(
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Text("Quick Starters", style = MaterialTheme.typography.labelSmall, color = ElectricCyan)
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.horizontalScroll(rememberScrollState())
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
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.horizontalScroll(rememberScrollState())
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
            Text("Add Message", style = MaterialTheme.typography.labelMedium, color = ElectricCyan)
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
        }
        item {
            Text("Messages (${config.messages.size})", style = MaterialTheme.typography.labelMedium, color = ElectricCyan)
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
                            Text(
                                text = if (msg.isOutgoing) "Me • ${msg.timeLabel}" else "${config.contactName} • ${msg.timeLabel}",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (msg.isOutgoing) StudioEmerald else ElectricCyan
                            )
                            Text(msg.text, style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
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
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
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
            Text("Quick Starters", style = MaterialTheme.typography.labelSmall, color = ElectricCyan)
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.horizontalScroll(rememberScrollState())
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
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.horizontalScroll(rememberScrollState())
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
            Text("Quick Starters", style = MaterialTheme.typography.labelSmall, color = ElectricCyan)
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.horizontalScroll(rememberScrollState())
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
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.horizontalScroll(rememberScrollState())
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
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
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
