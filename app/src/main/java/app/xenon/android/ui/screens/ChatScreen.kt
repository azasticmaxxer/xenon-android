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
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import app.xenon.android.BuildConfig
import app.xenon.android.XenonUiState
import app.xenon.android.data.*
import app.xenon.android.ui.components.*
import app.xenon.android.ui.theme.LocalXenonColors
import coil.compose.AsyncImage
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File
import java.util.Locale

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
    onToggleSearch: () -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onTogglePin: () -> Unit,
    onToggleMute: () -> Unit,
    onSetMuteDuration: (MuteDuration) -> Unit,
    onSetDisappearingTimer: (DisappearingTimer) -> Unit,
    onToggleArchive: () -> Unit,
    onToggleBlock: () -> Unit,
    onReportUser: () -> Unit,
    onClearChat: () -> Unit,
    onExportChat: (Boolean) -> Unit,
    onUnpinMessage: () -> Unit,
    onSetReply: (MessageItem) -> Unit,
    onClearReply: () -> Unit,
    onMessageLongPress: (MessageItem) -> Unit,
    onToggleReaction: (String, String) -> Unit,
    onOpenPollDialog: () -> Unit,
    onOpenMediaViewer: (MediaViewerPayload) -> Unit,
    onUploadUri: (Uri, String, String?, String?, Int) -> Unit,
    onUploadVoiceBytes: (ByteArray) -> Unit,
    onLoadGifs: (String) -> Unit,
    onSendGif: (GiphyItem) -> Unit,
    onLoadDraft: (String) -> String,
    onSaveDraft: (String, String) -> Unit,
    onRetrySync: () -> Unit,
    onShowHiddenMessages: () -> Unit,
    onToast: (String) -> Unit
) {
    val c = LocalXenonColors.current
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val me = state.currentUser
    val isAiChat = chatId == XenonAiConstants.CHAT_ID
    val isGlobal = chatId == "global"
    val dmUser = remember(state.profiles, chatId) {
        if (isGlobal || isAiChat) null else state.profiles.find { it.id == chatId }
    }
    val isOnline = isAiChat || (dmUser != null && dmUser.id in state.onlineUserIds && !dmUser.hideStatus)
    val isBlocked = !isGlobal && !isAiChat && chatId in state.chatPrefs.blocked
    val isMuted = state.chatPrefs.isChatMuted(chatId)
    val disappearingMs = state.chatPrefs.disappearingMs[chatId] ?: 0L
    val isPinned = isAiChat || chatId in state.chatPrefs.pinned
    val isArchived = chatId in state.chatPrefs.archived
    val isTyping = when {
        isAiChat -> state.isAiThinking
        isGlobal -> state.typingMap.values.any { it.target == "global" }
        else -> state.typingMap[chatId]?.target == me?.id || state.isAiThinking
    }

    val allChatMessages = remember(state.messages, state.aiMessages, chatId, me?.id) {
        if (isAiChat) {
            state.aiMessages
        } else {
            state.messages.filter { m ->
                if (isGlobal) m.receiverId == null
                else (m.senderId == chatId && m.receiverId == me?.id) || (m.senderId == me?.id && m.receiverId == chatId)
            }
        }
    }

    val filteredMessages = remember(allChatMessages, state.chatPrefs, disappearingMs) {
        val cleared = state.chatPrefs.clearedAt[chatId] ?: 0L
        val now = System.currentTimeMillis()
        allChatMessages.filter { m ->
            if (m.createdAtMs <= cleared) return@filter false
            if (disappearingMs > 0L && now - m.createdAtMs > disappearingMs) return@filter false
            if (m.senderId in state.chatPrefs.blocked) return@filter false
            true
        }
    }

    val searchMatches = remember(filteredMessages, state.inChatSearchOpen, state.inChatSearchQuery) {
        val q = if (state.inChatSearchOpen) state.inChatSearchQuery.trim().lowercase() else ""
        if (q.isEmpty()) emptyList()
        else filteredMessages.mapIndexedNotNull { idx, m -> if (m.content.lowercase().contains(q)) idx to m.id else null }
    }
    var searchMatchPos by remember(state.inChatSearchQuery, state.inChatSearchOpen) { mutableIntStateOf(0) }

    val hasHiddenByClear = filteredMessages.isEmpty() && allChatMessages.isNotEmpty() && !state.inChatSearchOpen && !isBlocked

    val messageById = remember(state.messages) { state.messages.associateBy { it.id } }
    val pinnedMessage = remember(state.chatPrefs.pinnedMessages, chatId, messageById) {
        state.chatPrefs.pinnedMessages[chatId]?.let { messageById[it] }
    }
    var highlightedMsgId by remember { mutableStateOf<String?>(null) }
    var pendingMediaPreview by remember { mutableStateOf<Pair<Uri, String>?>(null) }
    var showMuteDialog by remember { mutableStateOf(false) }
    var showDisappearingDialog by remember { mutableStateOf(false) }

    val listState = rememberLazyListState()
    val showScrollBottom by remember {
        derivedStateOf {
            val total = listState.layoutInfo.totalItemsCount
            val lastVisible = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            total > 0 && lastVisible < total - 2
        }
    }

    var hasInitialScrolled by remember(chatId) { mutableStateOf(false) }
    LaunchedEffect(filteredMessages.size, isTyping, chatId) {
        val count = filteredMessages.size + if (isTyping) 1 else 0
        if (count > 0) {
            if (!hasInitialScrolled) {
                hasInitialScrolled = true
                listState.scrollToItem(count - 1)
            } else {
                listState.animateScrollToItem(count - 1)
            }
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
    var recordSeconds by remember { mutableIntStateOf(0) }
    var recorderRef by remember { mutableStateOf<MediaRecorder?>(null) }
    var voiceFileRef by remember { mutableStateOf<File?>(null) }
    var cameraUriRef by remember { mutableStateOf<Uri?>(null) }

    LaunchedEffect(isRecording) {
        if (isRecording) {
            recordSeconds = 0
            while (isRecording) {
                delay(1000)
                recordSeconds += 1
            }
        }
    }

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
            pendingMediaPreview != null -> pendingMediaPreview = null
            showGifPicker -> showGifPicker = false
            showEmojiPicker -> showEmojiPicker = false
            showAttachMenu -> showAttachMenu = false
            state.inChatSearchOpen -> onToggleSearch()
            else -> onBack()
        }
    }

    // Activity result launchers
    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) pendingMediaPreview = uri to "image"
    }
    val videoPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) pendingMediaPreview = uri to "video"
    }
    val audioPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) onUploadUri(uri, "audio", null, null, 0)
    }
    val docPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            val name = uri.lastPathSegment?.substringAfterLast("/") ?: "document"
            onUploadUri(uri, "document", name, null, 0)
        }
    }
    val cameraLauncher = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        val u = cameraUriRef
        if (ok && u != null) pendingMediaPreview = u to "image"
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

    val title = when {
        isAiChat -> XenonAiConstants.DISPLAY_NAME
        isGlobal -> "Global Chat"
        else -> dmUser?.realName ?: "Chat"
    }
    val subtitle = when {
        isAiChat -> if (state.isAiThinking) "thinking..." else "AI assistant · text only"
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
                            .clickable(enabled = !isAiChat, onClick = onOpenInfo)
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        UserAvatar(
                            avatarUrl = dmUser?.avatarUrl,
                            size = 38.dp,
                            showOnlineDot = isOnline,
                            isGlobal = isGlobal,
                            isAi = isAiChat
                        )
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = title.take(80),
                                color = c.textPrimary,
                                fontSize = 15.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                            Crossfade(
                                targetState = subtitle,
                                animationSpec = tween(180),
                                label = "chatSubtitle"
                            ) { sub ->
                                Text(
                                    text = sub,
                                    color = if (isTyping || isOnline && sub == "online") c.accent else c.textMuted,
                                    fontSize = 12.sp,
                                    fontWeight = if (isTyping) FontWeight.Medium else FontWeight.Normal,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                    IconButton(onClick = onToggleSearch) {
                        Icon(Icons.Filled.Search, contentDescription = "Search in chat", tint = c.textPrimary, modifier = Modifier.size(22.dp))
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
                                text = { Text(if (isMuted) "Unmute notifications" else "Mute notifications...", color = c.textPrimary) },
                                onClick = {
                                    menuExpanded = false
                                    if (isMuted) onToggleMute() else showMuteDialog = true
                                }
                            )
                            DropdownMenuItem(
                                text = {
                                    val timerLabel = DisappearingTimer.fromMs(disappearingMs).label
                                    Text("Disappearing messages ($timerLabel)", color = c.textPrimary)
                                },
                                onClick = { menuExpanded = false; showDisappearingDialog = true }
                            )
                            DropdownMenuItem(
                                text = { Text(if (isArchived) "Unarchive chat" else "Archive chat", color = c.textPrimary) },
                                onClick = { menuExpanded = false; onToggleArchive() }
                            )
                            DropdownMenuItem(
                                text = { Text("Export chat (.txt)", color = c.textPrimary) },
                                onClick = { menuExpanded = false; onExportChat(false) }
                            )
                            DropdownMenuItem(
                                text = { Text("Export chat (.json)", color = c.textPrimary) },
                                onClick = { menuExpanded = false; onExportChat(true) }
                            )
                            if (!isGlobal) {
                                DropdownMenuItem(
                                    text = { Text("Report & block", color = c.danger) },
                                    onClick = { menuExpanded = false; onReportUser() }
                                )
                            }
                            HorizontalDivider(color = c.border, thickness = 0.5.dp)
                            DropdownMenuItem(
                                text = { Text("Clear chat", color = c.danger) },
                                onClick = { menuExpanded = false; onClearChat() }
                            )
                        }
                    }
                }

                AnimatedVisibility(
                    visible = state.inChatSearchOpen,
                    enter = expandVertically(tween(180)) + fadeIn(tween(180)),
                    exit = shrinkVertically(tween(160)) + fadeOut(tween(140))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                            .clip(RoundedCornerShape(20.dp))
                            .background(c.bgInput)
                            .padding(horizontal = 14.dp, vertical = 6.dp),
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
                        if (state.inChatSearchQuery.isNotBlank()) {
                            Text(
                                text = if (searchMatches.isEmpty()) "0/0" else "${(searchMatchPos % searchMatches.size) + 1}/${searchMatches.size}",
                                color = c.textMuted,
                                fontSize = 11.5.sp,
                                modifier = Modifier.padding(horizontal = 6.dp)
                            )
                            Icon(
                                Icons.Filled.KeyboardArrowUp,
                                contentDescription = "Previous match",
                                tint = if (searchMatches.isNotEmpty()) c.accent else c.textMuted,
                                modifier = Modifier.size(22.dp).clickable(enabled = searchMatches.isNotEmpty()) {
                                    searchMatchPos = (searchMatchPos - 1 + searchMatches.size) % searchMatches.size
                                    jumpToMessage(searchMatches[searchMatchPos].second)
                                }
                            )
                            Icon(
                                Icons.Filled.KeyboardArrowDown,
                                contentDescription = "Next match",
                                tint = if (searchMatches.isNotEmpty()) c.accent else c.textMuted,
                                modifier = Modifier.size(22.dp).clickable(enabled = searchMatches.isNotEmpty()) {
                                    searchMatchPos = (searchMatchPos + 1) % searchMatches.size
                                    jumpToMessage(searchMatches[searchMatchPos].second)
                                }
                            )
                            Spacer(Modifier.width(4.dp))
                        }
                        Icon(
                            Icons.Filled.Close,
                            contentDescription = "Close search",
                            tint = c.textMuted,
                            modifier = Modifier.size(18.dp).clickable(onClick = onToggleSearch)
                        )
                    }
                }

                AnimatedVisibility(
                    visible = pinnedMessage != null,
                    enter = expandVertically(tween(180)) + fadeIn(tween(180)),
                    exit = shrinkVertically(tween(160)) + fadeOut(tween(140))
                ) {
                    pinnedMessage?.let { pm ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(c.bgInput.copy(alpha = 0.85f))
                                .clickable { jumpToMessage(pm.id) }
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(3.dp)
                                    .height(22.dp)
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(c.accent)
                            )
                            Spacer(Modifier.width(8.dp))
                            Icon(Icons.Filled.PushPin, contentDescription = null, tint = c.accent, modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = pm.parsePoll()?.let { "Poll: ${it.question}" } ?: pm.content,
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
                }

                if (state.isUploading) {
                    LinearProgressIndicator(
                        color = c.accent,
                        trackColor = c.bgHeader,
                        modifier = Modifier.fillMaxWidth().height(2.5.dp)
                    )
                }
                HorizontalDivider(color = c.headerDivider, thickness = 0.75.dp)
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
            if (state.wallpaper == ChatWallpaper.CUSTOM_PHOTO && !state.customWallpaperPath.isNullOrBlank()) {
                AsyncImage(
                    model = File(state.customWallpaperPath),
                    contentDescription = "Custom chat wallpaper",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = state.wallpaperDim))
                )
            } else if (state.wallpaper.showDots) {
                // Authentic WhatsApp-style vector doodle wallpaper
                WhatsAppDoodleWallpaper(
                    color = c.chatPattern,
                    modifier = Modifier.fillMaxSize()
                )
            }

            Column(modifier = Modifier.fillMaxSize()) {
                if (!state.messageSyncError.isNullOrBlank()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(c.danger.copy(alpha = 0.14f))
                            .clickable(onClick = onRetrySync)
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Sync issue: ${state.messageSyncError}",
                            color = c.danger,
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Retry",
                            color = c.accent,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
                if (hasHiddenByClear) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(c.bgHeader)
                                .border(1.dp, c.accent.copy(alpha = 0.55f), RoundedCornerShape(999.dp))
                                .clickable(onClick = onShowHiddenMessages)
                                .padding(horizontal = 16.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Filled.Visibility, contentDescription = null, tint = c.accent, modifier = Modifier.size(16.dp))
                            Text(
                                text = "Show ${allChatMessages.size} hidden messages",
                                color = c.textPrimary,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
                Box(modifier = Modifier.weight(1f)) {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp)
                    ) {
                        itemsIndexed(filteredMessages, key = { _, m -> m.id }) { index, msg ->
                            val prev = if (index > 0) filteredMessages[index - 1] else null
                            val prevChip = prev?.let { formatDateChip(it.createdAtMs) }
                            val chip = formatDateChip(msg.createdAtMs)
                            val showChip = chip != prevChip
                            val isFirstInGroup = prev == null || showChip || prev.senderId != msg.senderId
                            val isMine = msg.senderId == me?.id
                            val isStarred = msg.id in state.chatPrefs.starred
                            val quoted = msg.replyToId?.let { messageById[it] }
                            val poll = remember(msg.content) { msg.parsePoll() }
                            val tickState = when {
                                !state.isRealtimeConnected -> TickState.SENT
                                state.readReceiptsEnabled && (
                                    msg.id in state.chatPrefs.seenMessages ||
                                        isOnline ||
                                        (isGlobal && state.onlineUserIds.any { it != me?.id }) ||
                                        msg.reactions.isNotEmpty()
                                    ) -> TickState.READ
                                else -> TickState.DELIVERED
                            }

                            val isHighlighted = highlightedMsgId == msg.id
                            val highlightBg by animateColorAsState(
                                targetValue = if (isHighlighted) c.accent.copy(alpha = 0.24f) else Color.Transparent,
                                animationSpec = tween(durationMillis = if (isHighlighted) 180 else 450),
                                label = "msgHighlight"
                            )
                            var swipeOffsetX by remember(msg.id) { mutableFloatStateOf(0f) }
                            val animSwipeX by animateFloatAsState(
                                targetValue = swipeOffsetX,
                                animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMediumLow),
                                label = "swipe"
                            )

                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .animateItem(
                                        fadeInSpec = tween(180),
                                        fadeOutSpec = tween(120),
                                        placementSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium)
                                    )
                                    .padding(top = if (isFirstInGroup && index > 0 && !showChip) 7.dp else 2.dp)
                                    .background(highlightBg)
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
                                                swipeOffsetX = (swipeOffsetX + dragAmount).coerceIn(0f, 130f)
                                            }
                                        )
                                    }
                            ) {
                                if (animSwipeX > 18f) {
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.CenterStart)
                                            .padding(start = 12.dp)
                                            .size(28.dp)
                                            .graphicsLayer {
                                                val progress = (animSwipeX / 90f).coerceIn(0.3f, 1.05f)
                                                scaleX = progress
                                                scaleY = progress
                                            }
                                            .clip(CircleShape)
                                            .background(c.bgHeader.copy(alpha = (animSwipeX / 90f).coerceIn(0.25f, 1f))),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            Icons.AutoMirrored.Filled.Reply,
                                            contentDescription = "Reply",
                                            tint = if (animSwipeX > 90f) c.accent else c.textSecondary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }

                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .offset { IntOffset(animSwipeX.toInt(), 0) }
                                ) {
                                    if (showChip) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(vertical = 10.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .shadow(1.dp, RoundedCornerShape(8.dp), ambientColor = c.bubbleShadow, spotColor = c.bubbleShadow)
                                                    .clip(RoundedCornerShape(8.dp))
                                                    .background(c.dateChipBg)
                                                    .padding(horizontal = 12.dp, vertical = 4.5.dp)
                                            ) {
                                                Text(
                                                    chip,
                                                    color = c.textMuted,
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.Medium,
                                                    letterSpacing = 0.4.sp
                                                )
                                            }
                                        }
                                    }

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = if (isMine) Arrangement.End else Arrangement.Start,
                                        verticalAlignment = Alignment.Top
                                    ) {
                                        if (!isMine && isGlobal) {
                                            if (isFirstInGroup) {
                                                UserAvatar(avatarUrl = msg.senderProfile?.avatarUrl, size = 28.dp)
                                            } else {
                                                Spacer(Modifier.width(28.dp))
                                            }
                                            Spacer(Modifier.width(4.dp))
                                        }

                                        val bubbleShape = remember(isMine, isFirstInGroup) {
                                            if (isFirstInGroup) {
                                                RoundedCornerShape(
                                                    topStart = if (!isMine) 2.dp else 16.dp,
                                                    topEnd = if (isMine) 2.dp else 16.dp,
                                                    bottomStart = 16.dp,
                                                    bottomEnd = 16.dp
                                                )
                                            } else {
                                                RoundedCornerShape(16.dp)
                                            }
                                        }
                                        val bubbleColor = if (isMine) c.bubbleOut else c.bubbleIn
                                        val mediaUrl = msg.mediaUrl
                                        val mt = msg.mediaType.orEmpty()
                                        val hasMedia = !mediaUrl.isNullOrBlank()
                                        val showCaption = msg.content.isNotBlank() && !(hasMedia && (msg.content == "Sent image" || msg.content == "GIF" || msg.content == "Voice message"))
                                        val isShortSingleLine = !hasMedia && poll == null && quoted == null &&
                                            (!isGlobal || isMine) && !msg.content.contains('\n') && msg.content.length <= 26
                                        val isPureVisualMedia = hasMedia && !showCaption && (mt.startsWith("image/") || mt.startsWith("video/"))
                                        val metaColor = if (isMine) c.msgMetaOut else c.msgMeta

                                        Column(
                                            horizontalAlignment = if (isMine) Alignment.End else Alignment.Start,
                                            modifier = Modifier.widthIn(max = 304.dp)
                                        ) {
                                            Row(verticalAlignment = Alignment.Top) {
                                                if (!isMine) {
                                                    if (isFirstInGroup) {
                                                        WhatsAppBubbleTail(isMine = false, color = bubbleColor)
                                                    } else {
                                                        Spacer(Modifier.width(7.dp))
                                                    }
                                                }
                                                Box(
                                                    modifier = Modifier
                                                        .shadow(
                                                            elevation = 0.8.dp,
                                                            shape = bubbleShape,
                                                            clip = false,
                                                            ambientColor = c.bubbleShadow,
                                                            spotColor = c.bubbleShadow
                                                        )
                                                        .clip(bubbleShape)
                                                        .background(bubbleColor)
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
                                                ) {
                                                    val padHoriz = if (isPureVisualMedia) 3.dp else 9.dp
                                                    val padVert = if (isPureVisualMedia) 3.dp else 6.dp

                                                    Column(
                                                        modifier = Modifier.padding(
                                                            horizontal = padHoriz,
                                                            vertical = padVert
                                                        )
                                                    ) {
                                                    if (!isMine && isGlobal && isFirstInGroup) {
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

                                                    if (quoted != null) {
                                                        Row(
                                                            modifier = Modifier
                                                                .padding(bottom = 5.dp)
                                                                .clip(RoundedCornerShape(7.dp))
                                                                .background(c.quoteBg)
                                                                .clickable { jumpToMessage(quoted.id) }
                                                                .height(IntrinsicSize.Min)
                                                        ) {
                                                            Box(
                                                                modifier = Modifier
                                                                    .width(3.5.dp)
                                                                    .fillMaxHeight()
                                                                    .background(c.accent)
                                                            )
                                                            Column(
                                                                modifier = Modifier
                                                                    .weight(1f, fill = false)
                                                                    .padding(horizontal = 9.dp, vertical = 5.dp)
                                                            ) {
                                                                Text(
                                                                    text = quoted.senderProfile?.realName ?: "User",
                                                                    color = c.accent,
                                                                    fontSize = 11.5.sp,
                                                                    fontWeight = FontWeight.SemiBold,
                                                                    maxLines = 1,
                                                                    overflow = TextOverflow.Ellipsis
                                                                )
                                                                Text(
                                                                    text = quoted.parsePoll()?.let { "Poll: ${it.question}" } ?: quoted.content,
                                                                    color = c.textSecondary,
                                                                    fontSize = 12.sp,
                                                                    maxLines = 1,
                                                                    overflow = TextOverflow.Ellipsis
                                                                )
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
                                                    } else if (isShortSingleLine) {
                                                        // Exact WhatsApp inline layout: text + timestamp + ticks on one line
                                                        Row(
                                                            verticalAlignment = Alignment.Bottom,
                                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                                        ) {
                                                            Box(modifier = Modifier.padding(bottom = 1.dp)) {
                                                                LinkifiedMessageText(
                                                                    text = msg.content,
                                                                    color = c.textPrimary,
                                                                    linkColor = c.tickRead,
                                                                    fontSizeSp = state.fontScale.sp
                                                                )
                                                            }
                                                            MessageMetaRow(
                                                                timeText = formatTimeShort(msg.createdAtMs),
                                                                isStarred = isStarred,
                                                                isMine = isMine,
                                                                tickState = tickState,
                                                                metaColor = metaColor
                                                            )
                                                        }
                                                    } else {
                                                        if (showCaption) {
                                                            LinkifiedMessageText(
                                                                text = msg.content,
                                                                color = c.textPrimary,
                                                                linkColor = c.tickRead,
                                                                fontSizeSp = state.fontScale.sp
                                                            )
                                                        }
                                                        if (hasMedia && mediaUrl != null) {
                                                            when {
                                                                mt.startsWith("image/") -> {
                                                                    Box(modifier = Modifier.padding(top = if (showCaption) 4.dp else 0.dp)) {
                                                                        AsyncImage(
                                                                            model = mediaUrl,
                                                                            contentDescription = "Image attachment",
                                                                            contentScale = ContentScale.Crop,
                                                                            modifier = Modifier
                                                                                .widthIn(min = 170.dp, max = 258.dp)
                                                                                .heightIn(max = 270.dp)
                                                                                .clip(RoundedCornerShape(8.dp))
                                                                                .clickable { onOpenMediaViewer(MediaViewerPayload(mediaUrl, isVideo = false)) }
                                                                        )
                                                                        if (isPureVisualMedia) {
                                                                            Box(
                                                                                modifier = Modifier
                                                                                    .align(Alignment.BottomEnd)
                                                                                    .padding(6.dp)
                                                                                    .clip(RoundedCornerShape(999.dp))
                                                                                    .background(Color(0x88000000))
                                                                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                                                                            ) {
                                                                                MessageMetaRow(
                                                                                    timeText = formatTimeShort(msg.createdAtMs),
                                                                                    isStarred = isStarred,
                                                                                    isMine = isMine,
                                                                                    tickState = tickState,
                                                                                    metaColor = Color(0xE6FFFFFF),
                                                                                    tickDefaultOverride = Color(0xCCFFFFFF)
                                                                                )
                                                                            }
                                                                        }
                                                                    }
                                                                }
                                                                mt.startsWith("video/") -> {
                                                                    Box(
                                                                        modifier = Modifier
                                                                            .padding(top = if (showCaption) 4.dp else 0.dp)
                                                                            .width(232.dp)
                                                                            .height(136.dp)
                                                                            .clip(RoundedCornerShape(8.dp))
                                                                            .background(Color(0xFF101820))
                                                                            .clickable { onOpenMediaViewer(MediaViewerPayload(mediaUrl, isVideo = true)) },
                                                                        contentAlignment = Alignment.Center
                                                                    ) {
                                                                        Icon(
                                                                            Icons.Filled.PlayCircle,
                                                                            contentDescription = "Play video",
                                                                            tint = Color.White.copy(alpha = 0.92f),
                                                                            modifier = Modifier.size(50.dp)
                                                                        )
                                                                        if (isPureVisualMedia) {
                                                                            Box(
                                                                                modifier = Modifier
                                                                                    .align(Alignment.BottomEnd)
                                                                                    .padding(6.dp)
                                                                                    .clip(RoundedCornerShape(999.dp))
                                                                                    .background(Color(0x88000000))
                                                                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                                                                            ) {
                                                                                MessageMetaRow(
                                                                                    timeText = formatTimeShort(msg.createdAtMs),
                                                                                    isStarred = isStarred,
                                                                                    isMine = isMine,
                                                                                    tickState = tickState,
                                                                                    metaColor = Color(0xE6FFFFFF),
                                                                                    tickDefaultOverride = Color(0xCCFFFFFF)
                                                                                )
                                                                            }
                                                                        }
                                                                    }
                                                                }
                                                                mt.startsWith("audio/") -> {
                                                                    VoicePlayerBubble(url = mediaUrl)
                                                                }
                                                                else -> {
                                                                    Row(
                                                                        modifier = Modifier
                                                                            .padding(top = if (showCaption) 4.dp else 0.dp)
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
                                                                        Text("Download Document", color = c.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                                                                    }
                                                                }
                                                            }
                                                        }
                                                    }

                                                    // Bottom-right metadata inside the bubble (non-inline, non-pure-visual)
                                                    if (!isShortSingleLine && !isPureVisualMedia) {
                                                        Spacer(Modifier.height(2.dp))
                                                        Box(modifier = Modifier.align(Alignment.End)) {
                                                            MessageMetaRow(
                                                                timeText = formatTimeShort(msg.createdAtMs),
                                                                isStarred = isStarred,
                                                                isMine = isMine,
                                                                tickState = tickState,
                                                                metaColor = metaColor
                                                            )
                                                        }
                                                    }
                                                    }
                                                }
                                                if (isMine) {
                                                    if (isFirstInGroup) {
                                                        WhatsAppBubbleTail(isMine = true, color = bubbleColor)
                                                    } else {
                                                        Spacer(Modifier.width(7.dp))
                                                    }
                                                }
                                            }

                                            // Overlapping WhatsApp-style reaction pills tucked below the bubble edge
                                            AnimatedVisibility(
                                                visible = poll == null && msg.reactions.isNotEmpty(),
                                                enter = scaleIn(spring(dampingRatio = Spring.DampingRatioMediumBouncy)) + fadeIn(tween(150)),
                                                exit = scaleOut(tween(120)) + fadeOut(tween(120))
                                            ) {
                                                Row(
                                                    modifier = Modifier
                                                        .offset(y = (-6).dp)
                                                        .padding(
                                                            start = if (!isMine) 12.dp else 6.dp,
                                                            end = if (isMine) 12.dp else 6.dp
                                                        ),
                                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                                ) {
                                                    msg.reactions.forEach { (emoji, users) ->
                                                        val reactedByMe = me?.id in users
                                                        val pillBg by animateColorAsState(
                                                            targetValue = if (reactedByMe) c.accent else c.bgHeader,
                                                            animationSpec = tween(180),
                                                            label = "reactBg"
                                                        )
                                                        Box(
                                                            modifier = Modifier
                                                                .shadow(1.5.dp, RoundedCornerShape(999.dp), ambientColor = c.bubbleShadow, spotColor = c.bubbleShadow)
                                                                .clip(RoundedCornerShape(999.dp))
                                                                .background(pillBg)
                                                                .border(
                                                                    width = 1.dp,
                                                                    color = if (reactedByMe) c.bgChat else c.border,
                                                                    shape = RoundedCornerShape(999.dp)
                                                                )
                                                                .clickable {
                                                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                                    onToggleReaction(msg.id, emoji)
                                                                }
                                                                .padding(horizontal = 7.dp, vertical = 2.dp)
                                                        ) {
                                                            AnimatedContent(
                                                                targetState = if (users.size > 1) "$emoji ${users.size}" else emoji,
                                                                transitionSpec = {
                                                                    (scaleIn(spring(dampingRatio = Spring.DampingRatioMediumBouncy)) + fadeIn(tween(120))) togetherWith
                                                                        (scaleOut(tween(90)) + fadeOut(tween(90)))
                                                                },
                                                                label = "reactCount"
                                                            ) { labelText ->
                                                                Text(
                                                                    text = labelText,
                                                                    color = if (reactedByMe) Color.White else c.textPrimary,
                                                                    fontSize = 11.5.sp,
                                                                    fontWeight = FontWeight.Medium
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

                        // Live animated typing bubble at bottom of feed
                        if (isTyping) {
                            item(key = "typing_indicator") {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .animateItem(
                                            fadeInSpec = tween(220),
                                            fadeOutSpec = tween(160),
                                            placementSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy)
                                        )
                                        .padding(top = 6.dp, bottom = 2.dp),
                                    horizontalArrangement = Arrangement.Start,
                                    verticalAlignment = Alignment.Top
                                ) {
                                    if (isGlobal) Spacer(Modifier.width(32.dp))
                                    val typingShape = remember {
                                        RoundedCornerShape(topStart = 2.dp, topEnd = 16.dp, bottomStart = 16.dp, bottomEnd = 16.dp)
                                    }
                                    WhatsAppBubbleTail(isMine = false, color = c.bubbleIn)
                                    Box(
                                        modifier = Modifier
                                            .shadow(0.8.dp, typingShape, ambientColor = c.bubbleShadow, spotColor = c.bubbleShadow)
                                            .clip(typingShape)
                                            .background(c.bubbleIn)
                                            .padding(horizontal = 12.dp, vertical = 8.dp)
                                    ) {
                                        TypingDotsIndicator(color = c.textMuted)
                                    }
                                }
                            }
                        }
                    }

                    androidx.compose.animation.AnimatedVisibility(
                        visible = showScrollBottom,
                        enter = scaleIn(spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMediumLow)) + fadeIn(tween(180)),
                        exit = scaleOut(tween(140)) + fadeOut(tween(140)),
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(14.dp)
                    ) {
                        SmallFloatingActionButton(
                            onClick = {
                                scope.launch {
                                    if (filteredMessages.isNotEmpty()) listState.animateScrollToItem(filteredMessages.lastIndex)
                                }
                            },
                            containerColor = c.bgHeader,
                            contentColor = c.textSecondary,
                            shape = CircleShape,
                            elevation = FloatingActionButtonDefaults.elevation(defaultElevation = 3.dp)
                        ) {
                            Icon(Icons.Filled.KeyboardArrowDown, contentDescription = "Scroll to bottom")
                        }
                    }
                }

                // Composer area
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(if (c.isDark) c.bgChat else wallpaperBg)
                        .navigationBarsPadding()
                ) {
                    if (isBlocked) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(c.bgHeader)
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
                        // Animated Reply bar
                        AnimatedVisibility(
                            visible = state.replyToMessage != null,
                            enter = expandVertically(tween(180)) + fadeIn(tween(180)),
                            exit = shrinkVertically(tween(150)) + fadeOut(tween(120))
                        ) {
                            state.replyToMessage?.let { reply ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 8.dp, vertical = 4.dp)
                                        .shadow(2.dp, RoundedCornerShape(12.dp), ambientColor = c.bubbleShadow, spotColor = c.bubbleShadow)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(c.bgHeader)
                                        .padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(modifier = Modifier.width(3.5.dp).height(30.dp).clip(RoundedCornerShape(2.dp)).background(c.accent))
                                    Spacer(Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(reply.senderProfile?.realName ?: "User", color = c.accent, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                        Text(reply.parsePoll()?.let { "Poll: ${it.question}" } ?: reply.content, color = c.textMuted, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                    Icon(Icons.Filled.Close, contentDescription = "Cancel reply", tint = c.textMuted, modifier = Modifier.size(18.dp).clickable(onClick = onClearReply))
                                }
                            }
                        }

                        // Animated Emoji & Stickers panel
                        AnimatedVisibility(
                            visible = showEmojiPicker,
                            enter = expandVertically(tween(200)) + fadeIn(tween(180)),
                            exit = shrinkVertically(tween(160)) + fadeOut(tween(140))
                        ) {
                            var emojiTab by remember { mutableIntStateOf(0) }
                            val stickerPacks = remember {
                                listOf(
                                    "😎👍", "🔥💯", "🎉🥳", "❤️✨",
                                    "😂🤣", "🙌⚡", "🤝🙏", "🚀🌟",
                                    "💀👀", "🥺💖", "😴💤", "🫶🌸"
                                )
                            }
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(205.dp)
                                    .background(c.bgPanel)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 4.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    listOf("Emoji", "Stickers").forEachIndexed { idx, label ->
                                        val selected = emojiTab == idx
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(999.dp))
                                                .background(if (selected) c.accent.copy(alpha = 0.2f) else Color.Transparent)
                                                .clickable { emojiTab = idx }
                                                .padding(horizontal = 12.dp, vertical = 5.dp)
                                        ) {
                                            Text(
                                                label,
                                                color = if (selected) c.accent else c.textMuted,
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                        }
                                    }
                                }
                                if (emojiTab == 0) {
                                    LazyVerticalGrid(
                                        columns = GridCells.Fixed(8),
                                        modifier = Modifier.fillMaxSize().padding(horizontal = 6.dp)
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
                                } else {
                                    LazyVerticalGrid(
                                        columns = GridCells.Fixed(4),
                                        modifier = Modifier.fillMaxSize().padding(horizontal = 10.dp, vertical = 4.dp),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        items(stickerPacks.size) { i ->
                                            val st = stickerPacks[i]
                                            Box(
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(14.dp))
                                                    .background(c.bgInput)
                                                    .clickable {
                                                        showEmojiPicker = false
                                                        onSendMessage(st)
                                                    }
                                                    .padding(vertical = 12.dp),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text(st, fontSize = 24.sp)
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // Animated GIPHY panel
                        AnimatedVisibility(
                            visible = showGifPicker,
                            enter = expandVertically(tween(200)) + fadeIn(tween(180)),
                            exit = shrinkVertically(tween(160)) + fadeOut(tween(140))
                        ) {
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
                                        .clip(RoundedCornerShape(20.dp))
                                        .background(c.bgInput)
                                        .padding(horizontal = 14.dp, vertical = 8.dp)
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

                        // @Xenon mention autocomplete chip (works for @x, @X, @xe, etc.)
                        val showXenonMentionChip = !isAiChat && Regex("""(?:^|\s)@x[a-z]*$""", RegexOption.IGNORE_CASE).containsMatchIn(draft)
                        AnimatedVisibility(
                            visible = showXenonMentionChip,
                            enter = expandVertically(tween(140)) + fadeIn(tween(140)),
                            exit = shrinkVertically(tween(120)) + fadeOut(tween(100))
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 4.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(if (c.isDark) Color(0xFF1F272A) else Color.White)
                                    .border(1.dp, c.accent.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
                                    .clickable {
                                        draft = draft.replace(Regex("""@x[a-z]*$""", RegexOption.IGNORE_CASE), "@Xenon ")
                                        onSaveDraft(chatId, draft)
                                    }
                                    .padding(horizontal = 12.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                UserAvatar(avatarUrl = null, size = 30.dp, isAi = true)
                                Spacer(Modifier.width(10.dp))
                                Column {
                                    Text("@Xenon", color = c.textPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                                    Text("Ask Xenon AI in this chat", color = c.textMuted, fontSize = 11.5.sp)
                                }
                            }
                        }

                        // Slim WhatsApp-style floating pill composer bar
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 6.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.Bottom,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 42.dp)
                                    .shadow(1.dp, RoundedCornerShape(26.dp), ambientColor = c.bubbleShadow, spotColor = c.bubbleShadow)
                                    .clip(RoundedCornerShape(26.dp))
                                    .background(if (c.isDark) c.bgHeader else Color.White)
                                    .padding(horizontal = 4.dp, vertical = 2.dp),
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
                                    Icon(
                                        Icons.Filled.EmojiEmotions,
                                        contentDescription = "Emoji",
                                        tint = if (showEmojiPicker) c.accent else c.textSecondary,
                                        modifier = Modifier.size(21.dp)
                                    )
                                }
                                Box(modifier = Modifier.weight(1f).padding(vertical = 4.dp)) {
                                    if (draft.isEmpty()) {
                                        Text(
                                            text = if (isAiChat) "Ask Xenon AI..." else "Message",
                                            color = c.textMuted,
                                            fontSize = 15.sp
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
                                if (!isAiChat) {
                                    Text(
                                        text = "GIF",
                                        color = if (showGifPicker) c.accent else c.textMuted,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(6.dp))
                                            .clickable {
                                                showGifPicker = !showGifPicker
                                                showEmojiPicker = false
                                                showAttachMenu = false
                                            }
                                            .padding(horizontal = 5.dp, vertical = 4.dp)
                                    )
                                    val attachRot by animateFloatAsState(
                                        targetValue = if (showAttachMenu) 45f else 0f,
                                        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
                                        label = "attachRot"
                                    )
                                    IconButton(
                                        onClick = {
                                            showAttachMenu = !showAttachMenu
                                            showEmojiPicker = false
                                            showGifPicker = false
                                        },
                                        modifier = Modifier.size(34.dp)
                                    ) {
                                        Icon(
                                            Icons.Filled.AttachFile,
                                            contentDescription = "Attach",
                                            tint = if (showAttachMenu) c.accent else c.textSecondary,
                                            modifier = Modifier
                                                .size(20.dp)
                                                .graphicsLayer { rotationZ = attachRot }
                                        )
                                    }
                                }
                            }

                            val hasText = draft.isNotBlank()
                            val sendBg by animateColorAsState(
                                targetValue = if (hasText) c.accent else c.bgInput,
                                animationSpec = tween(160),
                                label = "sendBtnBg"
                            )
                            val sendTint by animateColorAsState(
                                targetValue = if (hasText) (if (c.isDark) Color(0xFF0B1014) else Color.White) else c.textMuted,
                                animationSpec = tween(160),
                                label = "sendBtnTint"
                            )
                            val sendScale by animateFloatAsState(
                                targetValue = if (hasText) 1.04f else 0.96f,
                                animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
                                label = "sendBtnScale"
                            )

                            Box(
                                modifier = Modifier
                                    .size(42.dp)
                                    .graphicsLayer {
                                        scaleX = sendScale
                                        scaleY = sendScale
                                    }
                                    .shadow(if (hasText) 2.5.dp else 0.dp, CircleShape, ambientColor = c.bubbleShadow, spotColor = c.bubbleShadow)
                                    .clip(CircleShape)
                                    .background(sendBg)
                                    .clickable(enabled = hasText) {
                                        val text = draft
                                        draft = ""
                                        onSaveDraft(chatId, "")
                                        showEmojiPicker = false
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onSendMessage(text)
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    Icons.AutoMirrored.Filled.Send,
                                    contentDescription = "Send message",
                                    tint = sendTint,
                                    modifier = Modifier
                                        .size(18.dp)
                                        .graphicsLayer { translationX = if (hasText) 1.5f else 0f }
                                )
                            }
                        }

                        // Modern WhatsApp-style attachment drawer BELOW composer bar
                        AnimatedVisibility(
                            visible = showAttachMenu,
                            enter = expandVertically(tween(220)) + fadeIn(tween(180)),
                            exit = shrinkVertically(tween(170)) + fadeOut(tween(140))
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(if (c.isDark) Color(0xFF0B141A) else Color(0xFFF7F8FA))
                                    .padding(top = 8.dp, bottom = 14.dp, start = 14.dp, end = 14.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                // Subtle centered drag handle
                                Box(
                                    modifier = Modifier
                                        .width(36.dp)
                                        .height(4.dp)
                                        .clip(RoundedCornerShape(2.dp))
                                        .background(c.textMuted.copy(alpha = 0.45f))
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceEvenly
                                ) {
                                    AttachChip("Gallery", Icons.Filled.Image, Color(0xFF007BFC)) {
                                        showAttachMenu = false
                                        imagePicker.launch("image/*")
                                    }
                                    AttachChip("Camera", Icons.Filled.PhotoCamera, Color(0xFFFE2E74)) {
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
                                    AttachChip("Videos", Icons.Filled.Videocam, Color(0xFF10B981)) {
                                        showAttachMenu = false
                                        videoPicker.launch("video/*")
                                    }
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceEvenly
                                ) {
                                    AttachChip("Document", Icons.AutoMirrored.Filled.InsertDriveFile, Color(0xFF7F66FF)) {
                                        showAttachMenu = false
                                        docPicker.launch(arrayOf("*/*"))
                                    }
                                    AttachChip("Poll", Icons.Filled.Poll, Color(0xFFFFBC38)) {
                                        showAttachMenu = false
                                        onOpenPollDialog()
                                    }
                                    AttachChip("Audio", Icons.Filled.Headphones, Color(0xFFF97316)) {
                                        showAttachMenu = false
                                        audioPicker.launch("audio/*")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showMuteDialog) {
        AlertDialog(
            onDismissRequest = { showMuteDialog = false },
            containerColor = c.bgHeader,
            title = { Text("Mute notifications", color = c.textPrimary, fontWeight = FontWeight.SemiBold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    MuteDuration.values().forEach { dur ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable {
                                    onSetMuteDuration(dur)
                                    showMuteDialog = false
                                }
                                .padding(horizontal = 12.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(dur.label, color = c.textPrimary, fontSize = 15.sp)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showMuteDialog = false }) {
                    Text("Cancel", color = c.textMuted)
                }
            }
        )
    }

    if (showDisappearingDialog) {
        val currentTimer = DisappearingTimer.fromMs(disappearingMs)
        AlertDialog(
            onDismissRequest = { showDisappearingDialog = false },
            containerColor = c.bgHeader,
            title = { Text("Disappearing messages", color = c.textPrimary, fontWeight = FontWeight.SemiBold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        "Messages older than the selected timer are automatically hidden in this chat.",
                        color = c.textMuted,
                        fontSize = 12.5.sp
                    )
                    Spacer(Modifier.height(4.dp))
                    DisappearingTimer.values().forEach { timer ->
                        val selected = timer == currentTimer
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (selected) c.accent.copy(alpha = 0.14f) else Color.Transparent)
                                .clickable {
                                    onSetDisappearingTimer(timer)
                                    showDisappearingDialog = false
                                }
                                .padding(horizontal = 12.dp, vertical = 11.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(timer.label, color = if (selected) c.accent else c.textPrimary, fontSize = 15.sp)
                            if (selected) Icon(Icons.Filled.Check, contentDescription = null, tint = c.accent, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showDisappearingDialog = false }) {
                    Text("Done", color = c.accent)
                }
            }
        )
    }

    pendingMediaPreview?.let { (uri, kind) ->
        var caption by remember(uri) { mutableStateOf("") }
        var rotation by remember(uri) { mutableIntStateOf(0) }
        AlertDialog(
            onDismissRequest = { pendingMediaPreview = null },
            containerColor = c.bgHeader,
            title = {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(if (kind == "video") "Send video" else "Send photo", color = c.textPrimary, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                    if (kind == "image") {
                        IconButton(onClick = { rotation = (rotation + 90) % 360 }) {
                            Icon(Icons.Filled.RotateRight, contentDescription = "Rotate 90°", tint = c.accent)
                        }
                    }
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(210.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color.Black),
                        contentAlignment = Alignment.Center
                    ) {
                        if (kind == "image") {
                            AsyncImage(
                                model = uri,
                                contentDescription = "Preview",
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .graphicsLayer { rotationZ = rotation.toFloat() }
                            )
                        } else {
                            Icon(Icons.Filled.Videocam, contentDescription = null, tint = Color.White, modifier = Modifier.size(48.dp))
                        }
                    }
                    OutlinedTextField(
                        value = caption,
                        onValueChange = { caption = it },
                        placeholder = { Text("Add a caption...", color = c.textMuted) },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = c.textPrimary,
                            unfocusedTextColor = c.textPrimary,
                            focusedBorderColor = c.accent,
                            unfocusedBorderColor = c.border
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingMediaPreview = null }) {
                    Text("Cancel", color = c.textMuted)
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        pendingMediaPreview = null
                        onUploadUri(uri, kind, null, caption.takeIf { it.isNotBlank() }, rotation)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = c.accent)
                ) {
                    Text("Send", color = Color.White)
                }
            }
        )
    }
}

@Composable
private fun MessageMetaRow(
    timeText: String,
    isStarred: Boolean,
    isMine: Boolean,
    tickState: TickState,
    metaColor: Color,
    tickDefaultOverride: Color? = null
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        if (isStarred) {
            Icon(Icons.Filled.Star, contentDescription = null, tint = metaColor, modifier = Modifier.size(10.5.dp))
        }
        Text(
            text = timeText,
            color = metaColor,
            fontSize = 10.5.sp,
            lineHeight = 12.sp
        )
        if (isMine) {
            WhatsAppTicks(
                state = tickState,
                sizeDp = 15.dp,
                overrideDefaultColor = tickDefaultOverride
            )
        }
    }
}

@Composable
private fun AttachChip(label: String, icon: androidx.compose.ui.graphics.vector.ImageVector, tint: Color, onClick: () -> Unit) {
    val c = LocalXenonColors.current
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .width(86.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 2.dp)
    ) {
        Box(
            modifier = Modifier
                .width(74.dp)
                .height(42.dp)
                .clip(RoundedCornerShape(21.dp))
                .background(if (c.isDark) Color(0xFF151E24) else Color.White)
                .border(1.dp, if (c.isDark) Color(0xFF28343C) else Color(0xFFDADFE4), RoundedCornerShape(21.dp)),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(22.dp))
        }
        Spacer(Modifier.height(5.dp))
        Text(label, color = c.textSecondary, fontSize = 12.sp, fontWeight = FontWeight.Normal)
    }
}
