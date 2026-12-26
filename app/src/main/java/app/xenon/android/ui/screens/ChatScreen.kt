package app.xenon.android.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.media.MediaRecorder
import android.net.Uri
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.InsertDriveFile
import androidx.compose.material.icons.automirrored.filled.Reply
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import app.xenon.android.XenonUiState
import app.xenon.android.data.*
import app.xenon.android.ui.components.*
import app.xenon.android.ui.theme.LocalXenonColors
import coil.compose.AsyncImage
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File

private val QuickEmojiGrid = listOf(
    "😀", "😂", "🤣", "😊", "😍", "😘", "😎", "🤩", "🥳", "🤔",
    "😅", "😢", "😭", "😡", "🤯", "🥺", "🙏", "👍", "👎", "🔥",
    "❤️", "💜", "💙", "💚", "💯", "✨", "🎉", "👏", "🤝", "⚡",
    "👀", "💀", "🫶", "🙌", "😴", "🤗", "🤭", "😌", "😬", "🫡"
)

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ChatScreen(
    state: XenonUiState,
    chatId: String,
    onBack: () -> Unit,
    onSendMessage: (String) -> Unit,
    onTyping: () -> Unit,
    onOpenInfo: () -> Unit,
    onStartCall: (String, String, String?, Boolean) -> Unit,
    onToggleSearch: () -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onTogglePin: () -> Unit,
    onToggleMute: () -> Unit,
    onToggleArchive: () -> Unit,
    onToggleBlock: () -> Unit,
    onClearChat: () -> Unit,
    onExportChat: () -> Unit,
    onUnpinMessage: () -> Unit,
    onSetReply: (MessageItem) -> Unit,
    onClearReply: () -> Unit,
    onMessageLongPress: (MessageItem) -> Unit,
    onToggleReaction: (String, String) -> Unit,
    onOpenPollDialog: () -> Unit,
    onOpenMediaViewer: (MediaViewerPayload) -> Unit,
    onUploadUri: (Uri, String, String?) -> Unit,
    onUploadVoiceBytes: (ByteArray) -> Unit,
    onLoadGifs: (String) -> Unit,
    onSendGif: (GiphyItem) -> Unit,
    onLoadDraft: (String) -> String,
    onSaveDraft: (String, String) -> Unit,
    onToast: (String) -> Unit
) {
    val c = LocalXenonColors.current
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val me = state.currentUser
    val isGlobal = chatId == "global"
    val dmUser = remember(state.profiles, chatId) {
        if (isGlobal) null else state.profiles.find { it.id == chatId }
    }
    val isOnline = dmUser != null && dmUser.id in state.onlineUserIds && !dmUser.hideStatus
    val isBlocked = !isGlobal && chatId in state.chatPrefs.blocked
    val isMuted = chatId in state.chatPrefs.muted
    val isPinned = chatId in state.chatPrefs.pinned
    val isArchived = chatId in state.chatPrefs.archived
    val isTyping = if (isGlobal) {
        state.typingMap.values.any { it.target == "global" }
    } else {
        state.typingMap[chatId]?.target == me?.id
    }

    val filteredMessages = remember(state.messages, chatId, me?.id, state.chatPrefs, state.inChatSearchOpen, state.inChatSearchQuery) {
        val cleared = state.chatPrefs.clearedAt[chatId] ?: 0L
        val q = if (state.inChatSearchOpen) state.inChatSearchQuery.trim().lowercase() else ""
        state.messages.filter { m ->
            if (m.createdAtMs <= cleared) return@filter false
            if (m.senderId in state.chatPrefs.blocked) return@filter false
            val inChat = if (isGlobal) m.receiverId == null
            else (m.senderId == chatId && m.receiverId == me?.id) || (m.senderId == me?.id && m.receiverId == chatId)
            if (!inChat) return@filter false
            q.isEmpty() || m.content.lowercase().contains(q)
        }
    }

    val messageById = remember(state.messages) { state.messages.associateBy { it.id } }
    val pinnedMessage = remember(state.chatPrefs.pinnedMessages, chatId, messageById) {
        state.chatPrefs.pinnedMessages[chatId]?.let { messageById[it] }
    }
    var highlightedMsgId by remember { mutableStateOf<String?>(null) }

    val listState = rememberLazyListState()
    val showScrollBottom by remember {
        derivedStateOf {
            val total = listState.layoutInfo.totalItemsCount
            val lastVisible = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            total > 0 && lastVisible < total - 2
        }
    }

    LaunchedEffect(filteredMessages.size, chatId) {
        if (filteredMessages.isNotEmpty()) {
            listState.animateScrollToItem(filteredMessages.lastIndex)
        }
    }

    LaunchedEffect(highlightedMsgId) {
        if (highlightedMsgId != null) {
            delay(1400)
            highlightedMsgId = null
        }
    }

    var draft by remember(chatId) { mutableStateOf(onLoadDraft(chatId)) }
    var menuExpanded by remember { mutableStateOf(false) }
    var showAttachMenu by remember { mutableStateOf(false) }
    var showEmojiPicker by remember { mutableStateOf(false) }
    var showGifPicker by remember { mutableStateOf(false) }
    var gifQuery by remember { mutableStateOf("") }
    var isRecording by remember { mutableStateOf(false) }
    var recorderRef by remember { mutableStateOf<MediaRecorder?>(null) }
    var voiceFileRef by remember { mutableStateOf<File?>(null) }
    var cameraUriRef by remember { mutableStateOf<Uri?>(null) }

    fun jumpToMessage(targetId: String) {
        val idx = filteredMessages.indexOfFirst { it.id == targetId }
        if (idx >= 0) {
            scope.launch {
                listState.animateScrollToItem(idx)
                highlightedMsgId = targetId
            }
        }
    }

    LaunchedEffect(showGifPicker, gifQuery) {
        if (showGifPicker) {
            delay(280)
            onLoadGifs(gifQuery)
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            runCatching {
                recorderRef?.stop()
                recorderRef?.release()
            }
        }
    }

    BackHandler {
        when {
            showGifPicker -> showGifPicker = false
            showEmojiPicker -> showEmojiPicker = false
            showAttachMenu -> showAttachMenu = false
            state.inChatSearchOpen -> onToggleSearch()
            else -> onBack()
        }
    }

    // Activity result launchers
    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) onUploadUri(uri, "image", null)
    }
    val videoPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) onUploadUri(uri, "video", null)
    }
    val audioPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) onUploadUri(uri, "audio", null)
    }
    val docPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            val name = uri.lastPathSegment?.substringAfterLast("/") ?: "document"
            onUploadUri(uri, "document", name)
        }
    }
    val cameraLauncher = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        val u = cameraUriRef
        if (ok && u != null) onUploadUri(u, "image", null)
    }
    val cameraPermLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            val dir = File(context.cacheDir, "camera").apply { mkdirs() }
            val file = File(dir, "camera_${System.currentTimeMillis()}.jpg")
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            cameraUriRef = uri
            cameraLauncher.launch(uri)
        } else {
            onToast("Camera permission denied")
        }
    }
    val micPermLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (!granted) onToast("Microphone permission denied")
    }

    fun startRecording() {
        val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        if (!granted) {
            micPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
            return
        }
        runCatching {
            val dir = File(context.cacheDir, "voice").apply { mkdirs() }
            val file = File(dir, "voice_${System.currentTimeMillis()}.m4a")
            voiceFileRef = file
            @Suppress("DEPRECATION")
            val rec = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) MediaRecorder(context) else MediaRecorder()
            rec.apply {
                setAudioSource(MediaRecorder.AudioSource.MIC)
                setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                setOutputFile(file.absolutePath)
                prepare()
                start()
            }
            recorderRef = rec
            isRecording = true
        }.onFailure {
            onToast("Could not start recording")
        }
    }

    fun stopRecordingAndSend() {
        if (!isRecording) return
        isRecording = false
        val rec = recorderRef
        val file = voiceFileRef
        recorderRef = null
        voiceFileRef = null
        runCatching {
            rec?.stop()
            rec?.release()
            if (file != null && file.exists() && file.length() > 800) {
                onUploadVoiceBytes(file.readBytes())
                file.delete()
            }
        }
    }

    val title = if (isGlobal) "Global Chat" else (dmUser?.realName ?: "Chat")
    val subtitle = when {
        isTyping -> "typing..."
        isGlobal -> "${state.profiles.size} participants · ${state.onlineUserIds.size} online"
        isOnline -> "online"
        else -> state.lastSeenMap[chatId] ?: "@${dmUser?.username ?: "offline"}"
    }

    Scaffold(
        containerColor = c.bgChat,
        topBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(c.bgHeader)
                    .statusBarsPadding()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(60.dp)
                        .padding(horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = c.textSecondary)
                    }
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .clickable(onClick = onOpenInfo)
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        UserAvatar(
                            avatarUrl = dmUser?.avatarUrl,
                            size = 38.dp,
                            showOnlineDot = isOnline,
                            isGlobal = isGlobal
                        )
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = title,
                                color = c.textPrimary,
                                fontSize = 15.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = subtitle,
                                color = if (isTyping) c.accent else c.textMuted,
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    IconButton(onClick = onToggleSearch) {
                        Icon(Icons.Filled.Search, contentDescription = "Search in chat", tint = c.textSecondary, modifier = Modifier.size(21.dp))
                    }
                    IconButton(onClick = { onStartCall(chatId, title, dmUser?.avatarUrl, false) }) {
                        Icon(Icons.Filled.Call, contentDescription = "Voice call", tint = c.textSecondary, modifier = Modifier.size(20.dp))
                    }
                    IconButton(onClick = { onStartCall(chatId, title, dmUser?.avatarUrl, true) }) {
                        Icon(Icons.Filled.Videocam, contentDescription = "Video call", tint = c.textSecondary, modifier = Modifier.size(22.dp))
                    }
                    Box {
                        IconButton(onClick = { menuExpanded = true }) {
                            Icon(Icons.Filled.MoreVert, contentDescription = "More options", tint = c.textSecondary)
                        }
                        DropdownMenu(
                            expanded = menuExpanded,
                            onDismissRequest = { menuExpanded = false },
                            containerColor = c.bgHeader
                        ) {
                            DropdownMenuItem(
                                text = { Text(if (isGlobal) "Group info" else "Contact info", color = c.textPrimary) },
                                onClick = { menuExpanded = false; onOpenInfo() }
                            )
                            DropdownMenuItem(
                                text = { Text(if (isPinned) "Unpin chat" else "Pin chat", color = c.textPrimary) },
                                onClick = { menuExpanded = false; onTogglePin() }
                            )
                            DropdownMenuItem(
                                text = { Text(if (isMuted) "Unmute notifications" else "Mute notifications", color = c.textPrimary) },
                                onClick = { menuExpanded = false; onToggleMute() }
                            )
                            DropdownMenuItem(
                                text = { Text(if (isArchived) "Unarchive chat" else "Archive chat", color = c.textPrimary) },
                                onClick = { menuExpanded = false; onToggleArchive() }
                            )
                            DropdownMenuItem(
                                text = { Text("Export chat", color = c.textPrimary) },
                                onClick = { menuExpanded = false; onExportChat() }
                            )
                            DropdownMenuItem(
                                text = { Text("Clear chat", color = c.danger) },
                                onClick = { menuExpanded = false; onClearChat() }
                            )
                        }
                    }
                }

                if (state.inChatSearchOpen) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(c.bgInput)
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(modifier = Modifier.weight(1f)) {
                            if (state.inChatSearchQuery.isEmpty()) {
                                Text("Search messages...", color = c.textMuted, fontSize = 13.5.sp)
                            }
                            BasicTextField(
                                value = state.inChatSearchQuery,
                                onValueChange = onSearchQueryChange,
                                singleLine = true,
                                textStyle = TextStyle(color = c.textPrimary, fontSize = 13.5.sp),
                                cursorBrush = SolidColor(c.accent),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        Icon(
                            Icons.Filled.Close,
                            contentDescription = "Close search",
                            tint = c.textMuted,
                            modifier = Modifier.size(18.dp).clickable(onClick = onToggleSearch)
                        )
                    }
                }
                if (pinnedMessage != null) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(c.bgInput.copy(alpha = 0.88f))
                            .clickable { jumpToMessage(pinnedMessage.id) }
                            .padding(horizontal = 12.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Filled.PushPin, contentDescription = null, tint = c.accent, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = pinnedMessage.parsePoll()?.let { "Poll: ${it.question}" } ?: pinnedMessage.content,
                            color = c.textPrimary,
                            fontSize = 12.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Icon(
                            Icons.Filled.Close,
                            contentDescription = "Unpin message",
                            tint = c.textMuted,
                            modifier = Modifier.size(16.dp).clickable(onClick = onUnpinMessage)
                        )
                    }
                }
                if (state.isUploading) {
                    LinearProgressIndicator(
                        color = c.accent,
                        trackColor = c.bgHeader,
                        modifier = Modifier.fillMaxWidth().height(2.5.dp)
                    )
                }
                HorizontalDivider(color = c.border, thickness = 1.dp)
            }
        }
    ) { padding ->
        val wallpaperBg = Color(if (c.isDark) state.wallpaper.darkBg else state.wallpaper.lightBg)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .imePadding()
                .background(wallpaperBg)
        ) {
            // Cached dot wallpaper pattern (respects selected wallpaper preset)
            if (state.wallpaper.showDots) {
                val dotColor = c.chatPattern
                Spacer(
                    modifier = Modifier
                        .fillMaxSize()
                        .drawWithCache {
                            val step = app.xenon.android.BuildConfig.WALLPAPER_STEP_DP.dp.toPx()
                            val radius = 1.2.dp.toPx()
                            val points = mutableListOf<Offset>()
                            var y = step / 2f
                            while (y < size.height) {
                                var x = step / 2f
                                while (x < size.width) {
                                    points.add(Offset(x, y))
                                    x += step
                                }
                                y += step
                            }
                            onDrawBehind {
                                for (p in points) {
                                    drawCircle(dotColor, radius = radius, center = p)
                                }
                            }
                        }
                )
            }

            Column(modifier = Modifier.fillMaxSize()) {
                Box(modifier = Modifier.weight(1f)) {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        itemsIndexed(filteredMessages, key = { _, m -> m.id }) { index, msg ->
                            val prevChip = if (index > 0) formatDateChip(filteredMessages[index - 1].createdAtMs) else null
                            val chip = formatDateChip(msg.createdAtMs)
                            val showChip = chip != prevChip
                            val isMine = msg.senderId == me?.id
                            val isStarred = msg.id in state.chatPrefs.starred
                            val quoted = msg.replyToId?.let { messageById[it] }
                            val poll = remember(msg.content) { msg.parsePoll() }

                            val isHighlighted = highlightedMsgId == msg.id
                            var swipeOffsetX by remember(msg.id) { mutableFloatStateOf(0f) }

                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(if (isHighlighted) c.accent.copy(alpha = 0.22f) else Color.Transparent)
                                    .pointerInput(msg.id) {
                                        detectHorizontalDragGestures(
                                            onDragEnd = {
                                                if (swipeOffsetX > 90f) {
                                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                                    onSetReply(msg)
                                                }
                                                swipeOffsetX = 0f
                                            },
                                            onDragCancel = { swipeOffsetX = 0f },
                                            onHorizontalDrag = { _, dragAmount ->
                                                val next = (swipeOffsetX + dragAmount).coerceIn(0f, 130f)
                                                swipeOffsetX = next
                                            }
                                        )
                                    }
                            ) {
                                if (swipeOffsetX > 18f) {
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.CenterStart)
                                            .padding(start = 12.dp)
                                            .size(28.dp)
                                            .clip(CircleShape)
                                            .background(c.bgHeader.copy(alpha = (swipeOffsetX / 90f).coerceIn(0.2f, 1f))),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            Icons.AutoMirrored.Filled.Reply,
                                            contentDescription = "Reply",
                                            tint = if (swipeOffsetX > 90f) c.accent else c.textSecondary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }

                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .offset { IntOffset(swipeOffsetX.toInt(), 0) }
                                ) {
                                    if (showChip) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(vertical = 8.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(8.dp))
                                                    .background(c.dateChipBg)
                                                    .padding(horizontal = 12.dp, vertical = 4.dp)
                                            ) {
                                                Text(chip, color = c.textMuted, fontSize = 11.sp, fontWeight = FontWeight.Medium)
                                            }
                                        }
                                    }

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = if (isMine) Arrangement.End else Arrangement.Start,
                                        verticalAlignment = Alignment.Bottom
                                    ) {
                                        if (!isMine && isGlobal) {
                                            UserAvatar(avatarUrl = msg.senderProfile?.avatarUrl, size = 28.dp)
                                            Spacer(Modifier.width(6.dp))
                                        }

                                        Column(
                                            horizontalAlignment = if (isMine) Alignment.End else Alignment.Start,
                                            modifier = Modifier.widthIn(max = 300.dp)
                                        ) {
                                            val bubbleShape = RoundedCornerShape(
                                                topStart = if (!isMine) 2.dp else 10.dp,
                                                topEnd = if (isMine) 2.dp else 10.dp,
                                                bottomStart = 10.dp,
                                                bottomEnd = 10.dp
                                            )
                                            Column(
                                                modifier = Modifier
                                                    .clip(bubbleShape)
                                                    .background(if (isMine) c.bubbleOut else c.bubbleIn)
                                                    .combinedClickable(
                                                        onClick = {},
                                                        onDoubleClick = {
                                                            if (poll == null) {
                                                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                                onToggleReaction(msg.id, "❤️")
                                                            }
                                                        },
                                                        onLongClick = { onMessageLongPress(msg) }
                                                    )
                                                    .padding(horizontal = 10.dp, vertical = 7.dp)
                                            ) {
                                                if (quoted != null) {
                                                    Column(
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .padding(bottom = 5.dp)
                                                            .clip(RoundedCornerShape(6.dp))
                                                            .background(c.quoteBg)
                                                            .clickable { jumpToMessage(quoted.id) }
                                                            .padding(start = 3.dp)
                                                            .background(c.accent)
                                                            .padding(start = 3.dp)
                                                            .background(c.quoteBg)
                                                            .padding(horizontal = 8.dp, vertical = 5.dp)
                                                    ) {
                                                        Text(
                                                            text = quoted.senderProfile?.realName ?: "User",
                                                            color = c.accent,
                                                            fontSize = 11.sp,
                                                            fontWeight = FontWeight.Bold
                                                        )
                                                        Text(
                                                            text = quoted.content,
                                                            color = c.textSecondary,
                                                            fontSize = 12.sp,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                    }
                                                }

                                                if (!isMine && isGlobal) {
                                                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(bottom = 2.dp)) {
                                                        Text(
                                                            text = msg.senderProfile?.realName ?: "User",
                                                            color = c.accent,
                                                            fontSize = 12.sp,
                                                            fontWeight = FontWeight.SemiBold
                                                        )
                                                        if (msg.senderProfile?.isAdmin == true) {
                                                            Spacer(Modifier.width(6.dp))
                                                            Text("Admin", color = c.accent.copy(alpha = 0.78f), fontSize = 10.sp)
                                                        }
                                                    }
                                                }

                                                if (poll != null && me != null) {
                                                    PollBubbleContent(
                                                        poll = poll,
                                                        reactions = msg.reactions,
                                                        currentUserId = me.id,
                                                        onVote = { idx -> onToggleReaction(msg.id, "opt_$idx") }
                                                    )
                                                } else {
                                                    val mediaUrl = msg.mediaUrl
                                                    val mt = msg.mediaType.orEmpty()
                                                    if (msg.content.isNotBlank() && !(mediaUrl != null && (msg.content == "Sent image" || msg.content == "GIF" || msg.content == "Voice message"))) {
                                                        LinkifiedMessageText(
                                                            text = msg.content,
                                                            color = c.textPrimary,
                                                            linkColor = c.checkColor,
                                                            fontSizeSp = state.fontScale.sp
                                                        )
                                                }
                                                if (!mediaUrl.isNullOrBlank()) {
                                                    when {
                                                        mt.startsWith("image/") -> {
                                                            AsyncImage(
                                                                model = mediaUrl,
                                                                contentDescription = "Image attachment",
                                                                contentScale = ContentScale.Crop,
                                                                modifier = Modifier
                                                                    .padding(top = 4.dp)
                                                                    .widthIn(min = 160.dp, max = 250.dp)
                                                                    .heightIn(max = 260.dp)
                                                                    .clip(RoundedCornerShape(8.dp))
                                                                    .clickable { onOpenMediaViewer(MediaViewerPayload(mediaUrl, isVideo = false)) }
                                                            )
                                                        }
                                                        mt.startsWith("video/") -> {
                                                            Box(
                                                                modifier = Modifier
                                                                    .padding(top = 4.dp)
                                                                    .width(220.dp)
                                                                    .height(130.dp)
                                                                    .clip(RoundedCornerShape(8.dp))
                                                                    .background(Color(0xFF101820))
                                                                    .clickable { onOpenMediaViewer(MediaViewerPayload(mediaUrl, isVideo = true)) },
                                                                contentAlignment = Alignment.Center
                                                            ) {
                                                                Icon(
                                                                    Icons.Filled.PlayCircle,
                                                                    contentDescription = "Play video",
                                                                    tint = Color.White,
                                                                    modifier = Modifier.size(48.dp)
                                                                )
                                                            }
                                                        }
                                                        mt.startsWith("audio/") -> {
                                                            VoicePlayerBubble(url = mediaUrl)
                                                        }
                                                        else -> {
                                                            Row(
                                                                modifier = Modifier
                                                                    .padding(top = 4.dp)
                                                                    .clip(RoundedCornerShape(8.dp))
                                                                    .background(c.quoteBg)
                                                                    .clickable {
                                                                        runCatching {
                                                                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(mediaUrl)))
                                                                        }
                                                                    }
                                                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                                                verticalAlignment = Alignment.CenterVertically
                                                            ) {
                                                                Icon(Icons.AutoMirrored.Filled.InsertDriveFile, contentDescription = null, tint = c.accent, modifier = Modifier.size(20.dp))
                                                                Spacer(Modifier.width(8.dp))
                                                                Text("Download Document", color = c.textPrimary, fontSize = 13.sp)
                                                            }
                                                        }
                                                    }
                                                }
                                            }

                                            Spacer(Modifier.height(2.dp))
                                            Row(
                                                modifier = Modifier.align(Alignment.End),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                if (isStarred) {
                                                    Icon(Icons.Filled.Star, contentDescription = null, tint = c.msgMeta, modifier = Modifier.size(11.dp))
                                                }
                                                Text(formatTimeShort(msg.createdAtMs), color = c.msgMeta, fontSize = 10.5.sp)
                                                if (isMine) {
                                                    Text("✓✓", color = c.checkColor, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                                }
                                            }
                                        }

                                        // Reaction pills (non-poll)
                                        if (poll == null && msg.reactions.isNotEmpty()) {
                                            Row(
                                                modifier = Modifier.padding(top = 3.dp),
                                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                msg.reactions.forEach { (emoji, users) ->
                                                    val mine = me?.id in users
                                                    Box(
                                                        modifier = Modifier
                                                            .clip(RoundedCornerShape(999.dp))
                                                            .background(if (mine) c.accent else c.bgHeader)
                                                            .border(1.dp, c.border, RoundedCornerShape(999.dp))
                                                            .clickable { onToggleReaction(msg.id, emoji) }
                                                            .padding(horizontal = 7.dp, vertical = 2.dp)
                                                    ) {
                                                        Text(
                                                            text = if (users.size > 1) "$emoji ${users.size}" else emoji,
                                                            color = if (mine) Color(0xFF111B21) else c.textPrimary,
                                                            fontSize = 12.sp
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                            }
                        }
                    }

                    if (showScrollBottom) {
                        SmallFloatingActionButton(
                            onClick = {
                                scope.launch {
                                    if (filteredMessages.isNotEmpty()) listState.animateScrollToItem(filteredMessages.lastIndex)
                                }
                            },
                            containerColor = c.bgHeader,
                            contentColor = c.textSecondary,
                            shape = CircleShape,
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(14.dp)
                        ) {
                            Icon(Icons.Filled.KeyboardArrowDown, contentDescription = "Scroll to bottom")
                        }
                    }
                }

                // Composer area
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(c.bgHeader)
                        .navigationBarsPadding()
                ) {
                    HorizontalDivider(color = c.border, thickness = 1.dp)

                    if (isBlocked) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("You blocked this contact. ", color = c.textMuted, fontSize = 13.sp)
                            Text(
                                text = "Unblock",
                                color = c.accent,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.clickable(onClick = onToggleBlock)
                            )
                        }
                    } else {
                        // Reply bar
                        state.replyToMessage?.let { reply ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 6.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(c.bgInput)
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(modifier = Modifier.width(3.dp).height(30.dp).background(c.accent, RoundedCornerShape(2.dp)))
                                Spacer(Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(reply.senderProfile?.realName ?: "User", color = c.accent, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                    Text(reply.content, color = c.textMuted, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                Icon(Icons.Filled.Close, contentDescription = "Cancel reply", tint = c.textMuted, modifier = Modifier.size(18.dp).clickable(onClick = onClearReply))
                            }
                        }

                        // Attach panel
                        if (showAttachMenu) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(c.bgHeader)
                                    .padding(horizontal = 10.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceEvenly
                            ) {
                                AttachChip("Photos", Icons.Filled.Image, Color(0xFF8B5CF6)) {
                                    showAttachMenu = false
                                    imagePicker.launch("image/*")
                                }
                                AttachChip("Videos", Icons.Filled.Videocam, Color(0xFFEC4899)) {
                                    showAttachMenu = false
                                    videoPicker.launch("video/*")
                                }
                                AttachChip("Camera", Icons.Filled.PhotoCamera, Color(0xFFF43F5E)) {
                                    showAttachMenu = false
                                    val ok = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
                                    if (ok) {
                                        val dir = File(context.cacheDir, "camera").apply { mkdirs() }
                                        val file = File(dir, "camera_${System.currentTimeMillis()}.jpg")
                                        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                                        cameraUriRef = uri
                                        cameraLauncher.launch(uri)
                                    } else {
                                        cameraPermLauncher.launch(Manifest.permission.CAMERA)
                                    }
                                }
                                AttachChip("Audio", Icons.Filled.Headphones, Color(0xFFF59E0B)) {
                                    showAttachMenu = false
                                    audioPicker.launch("audio/*")
                                }
                                AttachChip("Doc", Icons.AutoMirrored.Filled.InsertDriveFile, Color(0xFF3B82F6)) {
                                    showAttachMenu = false
                                    docPicker.launch(arrayOf("*/*"))
                                }
                                AttachChip("Poll", Icons.Filled.Poll, Color(0xFF00A884)) {
                                    showAttachMenu = false
                                    onOpenPollDialog()
                                }
                            }
                        }

                        // Emoji panel
                        if (showEmojiPicker) {
                            LazyVerticalGrid(
                                columns = GridCells.Fixed(8),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(175.dp)
                                    .background(c.bgPanel)
                                    .padding(6.dp)
                            ) {
                                items(QuickEmojiGrid.size) { i ->
                                    val em = QuickEmojiGrid[i]
                                    Box(
                                        modifier = Modifier
                                            .clickable { draft += em }
                                            .padding(vertical = 7.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(em, fontSize = 22.sp)
                                    }
                                }
                            }
                        }

                        // GIPHY panel
                        if (showGifPicker) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(230.dp)
                                    .background(c.bgPanel)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(8.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(c.bgInput)
                                        .padding(horizontal = 12.dp, vertical = 8.dp)
                                ) {
                                    if (gifQuery.isEmpty()) Text("Search GIPHY...", color = c.textMuted, fontSize = 13.5.sp)
                                    BasicTextField(
                                        value = gifQuery,
                                        onValueChange = { gifQuery = it },
                                        singleLine = true,
                                        textStyle = TextStyle(color = c.textPrimary, fontSize = 13.5.sp),
                                        cursorBrush = SolidColor(c.accent),
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                                if (state.isLoadingGifs) {
                                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                        CircularProgressIndicator(color = c.accent, modifier = Modifier.size(24.dp))
                                    }
                                } else {
                                    LazyVerticalGrid(
                                        columns = GridCells.Fixed(3),
                                        contentPadding = PaddingValues(4.dp),
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp),
                                        modifier = Modifier.fillMaxSize()
                                    ) {
                                        items(state.gifs, key = { it.id }) { gif ->
                                            AsyncImage(
                                                model = gif.previewUrl,
                                                contentDescription = "GIF",
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier
                                                    .height(82.dp)
                                                    .fillMaxWidth()
                                                    .clip(RoundedCornerShape(6.dp))
                                                    .clickable {
                                                        showGifPicker = false
                                                        gifQuery = ""
                                                        onSendGif(gif)
                                                    }
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Input bar
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(24.dp))
                                    .background(c.bgInput)
                                    .padding(horizontal = 6.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                IconButton(
                                    onClick = {
                                        showEmojiPicker = !showEmojiPicker
                                        showAttachMenu = false
                                        showGifPicker = false
                                    },
                                    modifier = Modifier.size(34.dp)
                                ) {
                                    Icon(Icons.Filled.EmojiEmotions, contentDescription = "Emoji", tint = c.textSecondary, modifier = Modifier.size(21.dp))
                                }
                                Box(modifier = Modifier.weight(1f).padding(vertical = 6.dp)) {
                                    if (draft.isEmpty()) {
                                        Text(
                                            text = if (isRecording) "Recording... release to send" else "Type a message",
                                            color = if (isRecording) c.danger else c.textMuted,
                                            fontSize = 14.5.sp
                                        )
                                    }
                                    BasicTextField(
                                        value = draft,
                                        onValueChange = {
                                            draft = it
                                            onSaveDraft(chatId, it)
                                            onTyping()
                                        },
                                        maxLines = 4,
                                        textStyle = TextStyle(color = c.textPrimary, fontSize = state.fontScale.sp.sp),
                                        cursorBrush = SolidColor(c.accent),
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                                Text(
                                    text = "GIF",
                                    color = if (showGifPicker) c.accent else c.textMuted,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .clickable {
                                            showGifPicker = !showGifPicker
                                            showEmojiPicker = false
                                            showAttachMenu = false
                                        }
                                        .padding(horizontal = 6.dp, vertical = 6.dp)
                                )
                                IconButton(
                                    onClick = {
                                        showAttachMenu = !showAttachMenu
                                        showEmojiPicker = false
                                        showGifPicker = false
                                    },
                                    modifier = Modifier.size(34.dp)
                                ) {
                                    Icon(Icons.Filled.AttachFile, contentDescription = "Attach", tint = c.textSecondary, modifier = Modifier.size(20.dp))
                                }
                            }

                            if (draft.isNotBlank()) {
                                Box(
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(CircleShape)
                                        .background(c.accent)
                                        .clickable {
                                            val text = draft
                                            draft = ""
                                            onSaveDraft(chatId, "")
                                            showEmojiPicker = false
                                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            onSendMessage(text)
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send", tint = Color.White, modifier = Modifier.size(20.dp))
                                }
                            } else {
                                Box(
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(CircleShape)
                                        .background(if (isRecording) c.danger else c.accent)
                                        .pointerInput(Unit) {
                                            detectTapGestures(
                                                onPress = {
                                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                                    startRecording()
                                                    tryAwaitRelease()
                                                    stopRecordingAndSend()
                                                }
                                            )
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Filled.Mic, contentDescription = "Hold to record voice", tint = Color.White, modifier = Modifier.size(21.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AttachChip(label: String, icon: androidx.compose.ui.graphics.vector.ImageVector, tint: Color, onClick: () -> Unit) {
    val c = LocalXenonColors.current
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.clickable(onClick = onClick).padding(horizontal = 2.dp)
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(CircleShape)
                .background(tint.copy(alpha = 0.2f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(21.dp))
        }
        Spacer(Modifier.height(4.dp))
        Text(label, color = c.textSecondary, fontSize = 11.sp)
    }
}
