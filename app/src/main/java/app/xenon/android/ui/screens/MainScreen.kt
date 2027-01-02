package app.xenon.android.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.outlined.Chat
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.xenon.android.BuildConfig
import app.xenon.android.XenonUiState
import app.xenon.android.data.*
import app.xenon.android.ui.components.UserAvatar
import app.xenon.android.ui.components.WhatsAppTicks
import app.xenon.android.ui.components.formatTimeShort
import app.xenon.android.ui.theme.LocalXenonColors
import coil.compose.AsyncImage
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val InstagramRingBrush = Brush.linearGradient(
    colors = listOf(
        Color(0xFFF58529),
        Color(0xFFDD2A7B),
        Color(0xFF8134AF),
        Color(0xFF515BD4)
    )
)

@Composable
fun MainScreen(
    state: XenonUiState,
    onSelectTab: (MainTab) -> Unit,
    onSelectFilter: (ChatFilter) -> Unit,
    onSearchChange: (String) -> Unit,
    onOpenChat: (String) -> Unit,
    onOpenNewChat: () -> Unit,
    onToggleTheme: () -> Unit,
    onToggleHideStatus: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenAdmin: () -> Unit,
    onOpenCreateStatus: () -> Unit,
    onViewStatus: (UserProfile) -> Unit,
    onClearStatus: () -> Unit,
    onCheckUpdates: () -> Unit,
    onDownloadUpdate: (UpdateInfo) -> Unit,
    onInstallUpdate: () -> Unit
) {
    val c = LocalXenonColors.current
    val me = state.currentUser
    val totalUnread = remember(state.unreadCounts) { state.unreadCounts.values.sum() }
    var menuExpanded by remember { mutableStateOf(false) }

    val globalLastMsg = remember(state.messages, state.chatPrefs.clearedAt) {
        val cleared = state.chatPrefs.clearedAt["global"] ?: 0L
        state.messages.lastOrNull { it.receiverId == null && it.createdAtMs > cleared }
    }
    val globalTyping = remember(state.typingMap) {
        state.typingMap.values.any { it.target == "global" }
    }
    val globalTick = remember(state.isRealtimeConnected, state.onlineUserIds, me?.id, globalLastMsg, state.chatPrefs.seenMessages) {
        when {
            !state.isRealtimeConnected -> TickState.SENT
            globalLastMsg != null && (globalLastMsg.id in state.chatPrefs.seenMessages || globalLastMsg.reactions.isNotEmpty() || state.onlineUserIds.any { it != me?.id }) -> TickState.READ
            else -> TickState.DELIVERED
        }
    }

    val dmRows = remember(
        state.profiles, state.messages, me?.id, state.searchQuery, state.chatFilter,
        state.onlineUserIds, state.unreadCounts, state.chatPrefs, state.activeTab, state.typingMap,
        state.isRealtimeConnected
    ) {
        val q = state.searchQuery.trim().lowercase()
        state.profiles
            .filter { it.id != me?.id }
            .map { user ->
                val cleared = state.chatPrefs.clearedAt[user.id] ?: 0L
                val last = state.messages.lastOrNull { m ->
                    m.createdAtMs > cleared && (
                        (m.senderId == user.id && m.receiverId == me?.id) ||
                            (m.senderId == me?.id && m.receiverId == user.id)
                        )
                }
                val isOnline = user.id in state.onlineUserIds && !user.hideStatus
                val isTyping = state.typingMap[user.id]?.target == me?.id
                val isLastMine = last != null && last.senderId == me?.id
                val tick = when {
                    !state.isRealtimeConnected -> TickState.SENT
                    last != null && (last.id in state.chatPrefs.seenMessages || isOnline || last.reactions.isNotEmpty()) -> TickState.READ
                    else -> TickState.DELIVERED
                }
                ChatListRow(
                    id = user.id,
                    name = user.realName,
                    subtitle = if (isTyping) "typing..." else messagePreview(last),
                    avatarUrl = user.avatarUrl,
                    lastTimeMs = last?.createdAtMs ?: 0L,
                    unreadCount = state.unreadCounts[user.id] ?: 0,
                    isOnline = isOnline,
                    isTyping = isTyping,
                    isPinned = user.id in state.chatPrefs.pinned,
                    isMuted = user.id in state.chatPrefs.muted,
                    isGlobal = false,
                    lastMsgIsMine = isLastMine,
                    lastMsgTick = tick
                )
            }
            .filter { row ->
                val archived = row.id in state.chatPrefs.archived
                when (state.activeTab) {
                    MainTab.ARCHIVED -> archived
                    MainTab.CHATS -> {
                        if (archived) return@filter false
                        val matchesQuery = q.isEmpty() || row.name.lowercase().contains(q)
                        if (!matchesQuery) return@filter false
                        when (state.chatFilter) {
                            ChatFilter.ALL -> true
                            ChatFilter.ONLINE -> row.isOnline
                            ChatFilter.UNREAD -> row.unreadCount > 0
                        }
                    }
                    else -> false
                }
            }
            .sortedWith(compareByDescending<ChatListRow> { it.isPinned }.thenByDescending { it.lastTimeMs })
    }

    val starredMessages = remember(state.messages, state.chatPrefs.starred) {
        state.messages.filter { it.id in state.chatPrefs.starred }.reversed()
    }

    Scaffold(
        containerColor = c.bgPanel,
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
                        .height(58.dp)
                        .padding(start = if (state.activeTab == MainTab.ARCHIVED) 4.dp else 16.dp, end = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (state.activeTab == MainTab.ARCHIVED) {
                            IconButton(onClick = { onSelectTab(MainTab.CHATS) }) {
                                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = c.textPrimary)
                            }
                        }
                        Crossfade(
                            targetState = when (state.activeTab) {
                                MainTab.CHATS -> "Xenon"
                                MainTab.STATUS -> "Status"
                                MainTab.STARRED -> "Starred Messages"
                                MainTab.UPDATES -> "Updates"
                                MainTab.ARCHIVED -> "Archived"
                                MainTab.SETTINGS -> "Settings"
                            },
                            animationSpec = tween(180),
                            label = "headerTitle"
                        ) { title ->
                            Text(
                                text = title,
                                color = if (state.activeTab == MainTab.CHATS && !c.isDark) c.accent else c.textPrimary,
                                fontSize = 22.5.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = (-0.3).sp
                            )
                        }
                        if (state.activeTab == MainTab.CHATS) {
                            val statusColor by animateColorAsState(
                                targetValue = if (state.isRealtimeConnected) c.accent else Color(0xFFF59E0B),
                                animationSpec = tween(280),
                                label = "connDot"
                            )
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(statusColor)
                            )
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = onOpenCreateStatus) {
                            Icon(
                                imageVector = Icons.Outlined.PhotoCamera,
                                contentDescription = "New status",
                                tint = c.textPrimary,
                                modifier = Modifier.size(23.dp)
                            )
                        }
                        IconButton(onClick = onToggleTheme) {
                            Icon(
                                imageVector = if (c.isDark) Icons.Outlined.LightMode else Icons.Outlined.DarkMode,
                                contentDescription = "Toggle theme",
                                tint = c.textPrimary,
                                modifier = Modifier.size(21.dp)
                            )
                        }
                        Box {
                            IconButton(onClick = { menuExpanded = true }) {
                                Icon(
                                    imageVector = Icons.Filled.MoreVert,
                                    contentDescription = "Menu",
                                    tint = c.textPrimary,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                            DropdownMenu(
                                expanded = menuExpanded,
                                onDismissRequest = { menuExpanded = false },
                                containerColor = if (c.isDark) Color(0xFF1F2C34) else Color.White
                            ) {
                                DropdownMenuItem(
                                    text = { Text("New chat", color = c.textPrimary) },
                                    onClick = { menuExpanded = false; onOpenNewChat() }
                                )
                                DropdownMenuItem(
                                    text = { Text("Starred messages", color = c.textPrimary) },
                                    onClick = { menuExpanded = false; onSelectTab(MainTab.STARRED) }
                                )
                                DropdownMenuItem(
                                    text = { Text("Archived chats", color = c.textPrimary) },
                                    onClick = { menuExpanded = false; onSelectTab(MainTab.ARCHIVED) }
                                )
                                DropdownMenuItem(
                                    text = { Text(if (me?.hideStatus == true) "Show online status" else "Hide online status", color = c.textPrimary) },
                                    onClick = { menuExpanded = false; onToggleHideStatus() }
                                )
                                if (me?.isAdmin == true) {
                                    DropdownMenuItem(
                                        text = { Text("Admin directory", color = c.textPrimary) },
                                        onClick = { menuExpanded = false; onOpenAdmin() }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        floatingActionButton = {
            AnimatedContent(
                targetState = state.activeTab,
                transitionSpec = {
                    (scaleIn(spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMediumLow)) + fadeIn(tween(180))) togetherWith
                        (scaleOut(tween(130)) + fadeOut(tween(110)))
                },
                label = "fabMorph"
            ) { tab ->
                when (tab) {
                    MainTab.CHATS -> {
                        FloatingActionButton(
                            onClick = onOpenNewChat,
                            containerColor = c.accent,
                            contentColor = if (c.isDark) Color(0xFF0B1014) else Color.White,
                            shape = RoundedCornerShape(16.dp),
                            elevation = FloatingActionButtonDefaults.elevation(defaultElevation = 4.dp),
                            modifier = Modifier.size(56.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.AddComment,
                                contentDescription = "New chat",
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }
                    MainTab.STATUS -> {
                        FloatingActionButton(
                            onClick = onOpenCreateStatus,
                            containerColor = c.accent,
                            contentColor = if (c.isDark) Color(0xFF0B1014) else Color.White,
                            shape = RoundedCornerShape(16.dp),
                            elevation = FloatingActionButtonDefaults.elevation(defaultElevation = 4.dp),
                            modifier = Modifier.size(56.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.PhotoCamera,
                                contentDescription = "Add story",
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }
                    else -> Spacer(Modifier.size(0.dp))
                }
            }
        },
        bottomBar = {
            Column {
                HorizontalDivider(color = c.headerDivider, thickness = 0.75.dp)
                NavigationBar(
                    containerColor = c.bgRail,
                    contentColor = c.textPrimary,
                    tonalElevation = 0.dp
                ) {
                    NavigationBarItem(
                        selected = state.activeTab == MainTab.CHATS || state.activeTab == MainTab.ARCHIVED,
                        onClick = { onSelectTab(MainTab.CHATS) },
                        icon = {
                            BadgedBox(badge = {
                                if (totalUnread > 0) {
                                    Badge(containerColor = c.accent, contentColor = Color.White) {
                                        Text(totalUnread.toString(), fontSize = 10.sp)
                                    }
                                }
                            }) {
                                Icon(
                                    if (state.activeTab == MainTab.CHATS || state.activeTab == MainTab.ARCHIVED) {
                                        Icons.AutoMirrored.Filled.Chat
                                    } else {
                                        Icons.AutoMirrored.Outlined.Chat
                                    },
                                    contentDescription = "Chats"
                                )
                            }
                        },
                        label = { Text("Chats", fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold) },
                        colors = navItemColors()
                    )
                    NavigationBarItem(
                        selected = state.activeTab == MainTab.STATUS,
                        onClick = { onSelectTab(MainTab.STATUS) },
                        icon = {
                            Icon(
                                if (state.activeTab == MainTab.STATUS) Icons.Filled.DonutLarge else Icons.Outlined.DonutLarge,
                                contentDescription = "Status"
                            )
                        },
                        label = { Text("Status", fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold) },
                        colors = navItemColors()
                    )
                    NavigationBarItem(
                        selected = state.activeTab == MainTab.UPDATES,
                        onClick = { onSelectTab(MainTab.UPDATES) },
                        icon = {
                            BadgedBox(badge = {
                                if (state.updateState.hasActionableUpdate) {
                                    Badge(containerColor = c.accent, modifier = Modifier.size(8.dp))
                                }
                            }) {
                                Icon(
                                    if (state.activeTab == MainTab.UPDATES) Icons.Filled.SystemUpdate else Icons.Outlined.SystemUpdate,
                                    contentDescription = "Updates"
                                )
                            }
                        },
                        label = { Text("Updates", fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold) },
                        colors = navItemColors()
                    )
                    NavigationBarItem(
                        selected = state.activeTab == MainTab.SETTINGS,
                        onClick = { onSelectTab(MainTab.SETTINGS) },
                        icon = {
                            Icon(
                                if (state.activeTab == MainTab.SETTINGS) Icons.Filled.Settings else Icons.Outlined.Settings,
                                contentDescription = "Settings"
                            )
                        },
                        label = { Text("Settings", fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold) },
                        colors = navItemColors()
                    )
                }
            }
        }
    ) { padding ->
        Crossfade(
            targetState = state.activeTab,
            animationSpec = tween(180),
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .background(c.bgPanel),
            label = "mainTab"
        ) { tab ->
            Column(modifier = Modifier.fillMaxSize()) {
                when (tab) {
                    MainTab.CHATS, MainTab.ARCHIVED -> {
                        // Exact WhatsApp rounded pill search bar
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 6.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(26.dp))
                                    .background(c.bgInput)
                                    .padding(horizontal = 16.dp, vertical = 11.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Filled.Search, contentDescription = null, tint = c.textMuted, modifier = Modifier.size(20.dp))
                                Spacer(Modifier.width(10.dp))
                                Box(modifier = Modifier.weight(1f)) {
                                    if (state.searchQuery.isEmpty()) {
                                        Text("Search Xenon...", color = c.textMuted, fontSize = 15.sp)
                                    }
                                    BasicTextField(
                                        value = state.searchQuery,
                                        onValueChange = onSearchChange,
                                        singleLine = true,
                                        textStyle = TextStyle(color = c.textPrimary, fontSize = 15.sp),
                                        cursorBrush = SolidColor(c.accent),
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                                AnimatedVisibility(
                                    visible = state.searchQuery.isNotEmpty(),
                                    enter = scaleIn(spring(dampingRatio = Spring.DampingRatioMediumBouncy)) + fadeIn(tween(140)),
                                    exit = scaleOut(tween(120)) + fadeOut(tween(100))
                                ) {
                                    Icon(
                                        Icons.Filled.Close,
                                        contentDescription = "Clear search",
                                        tint = c.textMuted,
                                        modifier = Modifier.size(18.dp).clickable { onSearchChange("") }
                                    )
                                }
                            }
                        }

                        // WhatsApp Filter Chips (Chats tab)
                        if (tab == MainTab.CHATS) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 14.dp, end = 14.dp, top = 6.dp, bottom = 10.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                listOf(
                                    ChatFilter.ALL to "All",
                                    ChatFilter.UNREAD to (if (totalUnread > 0) "Unread  $totalUnread" else "Unread"),
                                    ChatFilter.ONLINE to "Online"
                                ).forEach { (filter, label) ->
                                    val selected = state.chatFilter == filter
                                    val pillBg by animateColorAsState(
                                        targetValue = if (selected) (if (c.isDark) Color(0xFF103629) else Color(0xFFD8FDD2)) else Color.Transparent,
                                        animationSpec = tween(180),
                                        label = "pillBg"
                                    )
                                    val pillBorder by animateColorAsState(
                                        targetValue = if (selected) Color.Transparent else c.border,
                                        animationSpec = tween(180),
                                        label = "pillBorder"
                                    )
                                    val pillText by animateColorAsState(
                                        targetValue = if (selected) (if (c.isDark) Color(0xFFD9FDD3) else Color(0xFF0A5C36)) else c.textMuted,
                                        animationSpec = tween(180),
                                        label = "pillTxt"
                                    )
                                    val pillScale by animateFloatAsState(
                                        targetValue = if (selected) 1.04f else 1f,
                                        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
                                        label = "pillScale"
                                    )
                                    Box(
                                        modifier = Modifier
                                            .graphicsLayer {
                                                scaleX = pillScale
                                                scaleY = pillScale
                                            }
                                            .clip(RoundedCornerShape(999.dp))
                                            .background(pillBg)
                                            .border(1.dp, pillBorder, RoundedCornerShape(999.dp))
                                            .clickable { onSelectFilter(filter) }
                                            .padding(horizontal = 15.dp, vertical = 6.dp)
                                    ) {
                                        Text(
                                            text = label,
                                            color = pillText,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Medium
                                        )
                                    }
                                }
                            }
                        }

                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(bottom = 84.dp)
                        ) {
                            val showAi = tab == MainTab.CHATS &&
                                (state.searchQuery.isBlank() || "xenon ai".contains(state.searchQuery.lowercase()))
                            if (showAi) {
                                val lastAi = state.aiMessages.lastOrNull()
                                item(key = XenonAiConstants.CHAT_ID) {
                                    ChatRowItem(
                                        row = ChatListRow(
                                            id = XenonAiConstants.CHAT_ID,
                                            name = XenonAiConstants.DISPLAY_NAME,
                                            subtitle = if (state.isAiThinking) "thinking..." else (lastAi?.content?.take(60) ?: "Ask anything or mention @Xenon in any chat"),
                                            avatarUrl = null,
                                            lastTimeMs = lastAi?.createdAtMs ?: 0L,
                                            unreadCount = 0,
                                            isOnline = true,
                                            isTyping = state.isAiThinking,
                                            isPinned = true,
                                            isMuted = false,
                                            isGlobal = false,
                                            lastMsgIsMine = false,
                                            lastMsgTick = TickState.READ
                                        ),
                                        onClick = { onOpenChat(XenonAiConstants.CHAT_ID) }
                                    )
                                }
                            }

                            // Archived row directly below Xenon AI
                            if (tab == MainTab.CHATS && state.chatPrefs.archived.isNotEmpty()) {
                                item(key = "archived_shortcut") {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable { onSelectTab(MainTab.ARCHIVED) }
                                            .padding(horizontal = 18.dp, vertical = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            Icons.Outlined.Archive,
                                            contentDescription = null,
                                            tint = c.textMuted,
                                            modifier = Modifier.size(22.dp)
                                        )
                                        Spacer(Modifier.width(24.dp))
                                        Text(
                                            "Archived",
                                            color = c.textPrimary,
                                            fontSize = 16.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Text(
                                            state.chatPrefs.archived.size.toString(),
                                            color = c.accent,
                                            fontSize = 12.5.sp,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                }
                            }

                            items(dmRows, key = { it.id }) { row ->
                                ChatRowItem(row = row, onClick = { onOpenChat(row.id) })
                            }

                            if (dmRows.isEmpty() && !showAi) {
                                item {
                                    EmptyStatePanel(
                                        icon = if (tab == MainTab.ARCHIVED) Icons.Outlined.Archive else Icons.Outlined.SearchOff,
                                        title = if (tab == MainTab.ARCHIVED) "No archived chats" else "No matching chats",
                                        subtitle = if (tab == MainTab.ARCHIVED) "Chats you archive will appear here." else "Try a different name or filter."
                                    )
                                }
                            }
                        }
                    }

                    MainTab.STARRED -> {
                        var starredQuery by remember { mutableStateOf("") }
                        val filteredStarred = remember(starredMessages, starredQuery) {
                            val q = starredQuery.trim().lowercase()
                            if (q.isEmpty()) starredMessages else starredMessages.filter {
                                it.content.lowercase().contains(q) || (it.senderProfile?.realName?.lowercase()?.contains(q) == true)
                            }
                        }
                        if (starredMessages.isEmpty()) {
                            EmptyStatePanel(
                                icon = Icons.Outlined.StarOutline,
                                title = "No starred messages",
                                subtitle = "Long-press any message in a chat and choose Star to save it here."
                            )
                        } else {
                            Box(modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp)) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(26.dp))
                                        .background(c.bgInput)
                                        .padding(horizontal = 16.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Filled.Search, contentDescription = null, tint = c.textMuted, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(10.dp))
                                    Box(modifier = Modifier.weight(1f)) {
                                        if (starredQuery.isEmpty()) {
                                            Text("Search starred messages...", color = c.textMuted, fontSize = 14.sp)
                                        }
                                        BasicTextField(
                                            value = starredQuery,
                                            onValueChange = { starredQuery = it },
                                            singleLine = true,
                                            textStyle = TextStyle(color = c.textPrimary, fontSize = 14.sp),
                                            cursorBrush = SolidColor(c.accent),
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                    }
                                    if (starredQuery.isNotEmpty()) {
                                        Icon(
                                            Icons.Filled.Close,
                                            contentDescription = "Clear",
                                            tint = c.textMuted,
                                            modifier = Modifier.size(18.dp).clickable { starredQuery = "" }
                                        )
                                    }
                                }
                            }
                            LazyColumn(modifier = Modifier.fillMaxSize()) {
                                items(filteredStarred, key = { it.id }) { msg ->
                                    val targetChat = if (msg.receiverId == null) "global"
                                    else if (msg.senderId == me?.id) msg.receiverId
                                    else msg.senderId
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable { onOpenChat(targetChat) }
                                            .padding(horizontal = 16.dp, vertical = 12.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = msg.senderProfile?.realName ?: "User",
                                                color = c.accent,
                                                fontSize = 13.5.sp,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                            Text(
                                                text = SimpleDateFormat("MMM d", Locale.getDefault()).format(Date(msg.createdAtMs)),
                                                color = c.textMuted,
                                                fontSize = 11.5.sp
                                            )
                                        }
                                        Spacer(Modifier.height(4.dp))
                                        Text(
                                            text = msg.content,
                                            color = c.textPrimary,
                                            fontSize = 14.sp,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    HorizontalDivider(color = c.border.copy(alpha = 0.5f), thickness = 0.5.dp)
                                }
                            }
                        }
                    }

                    MainTab.STATUS -> {
                        InstagramStatusTabContent(
                            me = me,
                            profiles = state.profiles,
                            onOpenCreateStatus = onOpenCreateStatus,
                            onViewStatus = onViewStatus,
                            onClearStatus = onClearStatus
                        )
                    }

                    MainTab.UPDATES -> {
                        UpdatesTabContent(
                            updateState = state.updateState,
                            onCheckUpdates = onCheckUpdates,
                            onDownloadUpdate = onDownloadUpdate,
                            onInstallUpdate = onInstallUpdate
                        )
                    }

                    MainTab.SETTINGS -> {
                        val me = state.currentUser
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            if (me != null) {
                                item {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(16.dp))
                                            .background(c.bgHeader)
                                            .border(1.dp, c.border, RoundedCornerShape(16.dp))
                                            .clickable { onOpenSettings() }
                                            .padding(14.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        UserAvatar(avatarUrl = me.avatarUrl, size = 56.dp, showOnlineDot = !me.hideStatus)
                                        Spacer(Modifier.width(14.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(me.realName, color = c.textPrimary, fontSize = 16.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            Text("@${me.username}", color = c.textMuted, fontSize = 13.sp)
                                            Text(
                                                me.bio.ifBlank { "Tap to edit profile, photo, and about" },
                                                color = c.textSecondary,
                                                fontSize = 12.sp,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        Icon(Icons.Filled.ChevronRight, contentDescription = null, tint = c.textMuted)
                                    }
                                }
                            }
                            item {
                                Text("PREFERENCES", color = c.textMuted, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.8.sp, modifier = Modifier.padding(top = 6.dp, start = 4.dp))
                            }
                            item {
                                SettingsRowCard(
                                    icon = Icons.Outlined.Palette,
                                    title = "Appearance & Chat Wallpaper",
                                    subtitle = "${if (state.isDarkMode) "Dark" else "Light"} mode · ${state.wallpaper.label} · ${state.bubbleTheme.label}",
                                    onClick = onOpenSettings
                                )
                            }
                            item {
                                SettingsRowCard(
                                    icon = Icons.Outlined.Lock,
                                    title = "Privacy & Security",
                                    subtitle = "Read receipts, online status, and App Lock PIN (${if (state.appLockPin != null) "Enabled" else "Off"})",
                                    onClick = onOpenSettings
                                )
                            }
                            item {
                                SettingsRowCard(
                                    icon = Icons.Outlined.Notifications,
                                    title = "Notifications & Media",
                                    subtitle = "Notifications ${if (state.notificationsEnabled) "enabled" else "paused"} · Upload quality: ${state.uploadQuality.label}",
                                    onClick = onOpenSettings
                                )
                            }
                            item {
                                SettingsRowCard(
                                    icon = Icons.Outlined.StarOutline,
                                    title = "Starred Messages",
                                    subtitle = "${state.chatPrefs.starred.size} saved messages",
                                    onClick = { onSelectTab(MainTab.STARRED) }
                                )
                            }
                            item {
                                SettingsRowCard(
                                    icon = Icons.Outlined.Archive,
                                    title = "Archived Conversations",
                                    subtitle = "${state.chatPrefs.archived.size} archived",
                                    onClick = { onSelectTab(MainTab.ARCHIVED) }
                                )
                            }
                            item {
                                SettingsRowCard(
                                    icon = if (state.isDarkMode) Icons.Outlined.LightMode else Icons.Outlined.DarkMode,
                                    title = if (state.isDarkMode) "Switch to Light Mode" else "Switch to Dark Mode",
                                    subtitle = "Quick theme toggle",
                                    onClick = onToggleTheme
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsRowCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    val c = LocalXenonColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(c.bgHeader)
            .border(0.75.dp, c.border, RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = c.accent, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, color = c.textPrimary, fontSize = 14.5.sp, fontWeight = FontWeight.Medium)
            Text(subtitle, color = c.textMuted, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Icon(Icons.Filled.ChevronRight, contentDescription = null, tint = c.textMuted, modifier = Modifier.size(18.dp))
    }
}

@Composable
private fun EmptyStatePanel(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String
) {
    val c = LocalXenonColors.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 36.dp, vertical = 64.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier
                .size(58.dp)
                .clip(CircleShape)
                .background(c.bgInput),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = c.textMuted, modifier = Modifier.size(26.dp))
        }
        Spacer(Modifier.height(4.dp))
        Text(title, color = c.textPrimary, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
        Text(subtitle, color = c.textMuted, fontSize = 13.5.sp, lineHeight = 19.sp, textAlign = TextAlign.Center)
    }
}

@Composable
private fun navItemColors() = NavigationBarItemDefaults.colors(
    selectedIconColor = if (LocalXenonColors.current.isDark) Color(0xFFD9FDD3) else Color(0xFF0A5C36),
    selectedTextColor = LocalXenonColors.current.textPrimary,
    indicatorColor = LocalXenonColors.current.accent.copy(alpha = if (LocalXenonColors.current.isDark) 0.28f else 0.2f),
    unselectedIconColor = LocalXenonColors.current.textPrimary.copy(alpha = 0.78f),
    unselectedTextColor = LocalXenonColors.current.textMuted
)

@Composable
private fun ChatRowItem(row: ChatListRow, onClick: () -> Unit) {
    val c = LocalXenonColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        UserAvatar(
            avatarUrl = row.avatarUrl,
            size = 52.dp,
            showOnlineDot = row.isOnline,
            isGlobal = row.isGlobal,
            isAi = row.id == XenonAiConstants.CHAT_ID
        )
        Spacer(Modifier.width(13.dp))
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = row.name,
                    color = c.textPrimary,
                    fontSize = 16.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (row.lastTimeMs > 0L) {
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = formatTimeShort(row.lastTimeMs),
                        color = if (row.unreadCount > 0) c.accent else c.textMuted,
                        fontSize = 12.sp,
                        fontWeight = if (row.unreadCount > 0) FontWeight.SemiBold else FontWeight.Normal
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (row.lastMsgIsMine && !row.isTyping && row.lastTimeMs > 0L) {
                        WhatsAppTicks(
                            state = row.lastMsgTick,
                            sizeDp = 16.5.dp,
                            overrideDefaultColor = c.textMuted
                        )
                    }
                    Text(
                        text = row.subtitle,
                        color = if (row.isTyping) c.accent else c.textMuted,
                        fontSize = 14.sp,
                        fontWeight = if (row.isTyping) FontWeight.Medium else FontWeight.Normal,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (row.isMuted) {
                        Icon(Icons.AutoMirrored.Filled.VolumeOff, contentDescription = null, tint = c.textMuted, modifier = Modifier.size(16.dp))
                    }
                    if (row.isPinned) {
                        Icon(Icons.Filled.PushPin, contentDescription = null, tint = c.textMuted, modifier = Modifier.size(15.dp))
                    }
                    if (row.unreadCount > 0) {
                        Box(
                            modifier = Modifier
                                .widthIn(min = 21.dp)
                                .height(21.dp)
                                .clip(CircleShape)
                                .background(c.accent)
                                .padding(horizontal = 6.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(row.unreadCount.toString(), color = if (c.isDark) Color(0xFF0B141A) else Color.White, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun InstagramStatusTabContent(
    me: UserProfile?,
    profiles: List<UserProfile>,
    onOpenCreateStatus: () -> Unit,
    onViewStatus: (UserProfile) -> Unit,
    onClearStatus: () -> Unit
) {
    val c = LocalXenonColors.current
    val othersWithStatus = remember(profiles, me?.id) {
        profiles.filter { it.id != me?.id && it.hasStatus }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 84.dp)
    ) {
        // Instagram horizontal Stories ring strip
        item {
            LazyRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp, bottom = 14.dp),
                contentPadding = PaddingValues(horizontal = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Your Story bubble
                item(key = "my_story") {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .width(74.dp)
                            .clickable {
                                if (me?.hasStatus == true) onViewStatus(me) else onOpenCreateStatus()
                            }
                    ) {
                        Box(modifier = Modifier.size(72.dp), contentAlignment = Alignment.Center) {
                            if (me?.hasStatus == true) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .border(2.8.dp, InstagramRingBrush, CircleShape)
                                        .padding(4.dp)
                                        .clip(CircleShape)
                                        .background(c.bgPanel)
                                        .padding(2.dp)
                                ) {
                                    UserAvatar(avatarUrl = me.avatarUrl, size = 60.dp)
                                }
                            } else {
                                UserAvatar(avatarUrl = me?.avatarUrl, size = 64.dp)
                            }
                            Box(
                                modifier = Modifier
                                    .size(22.dp)
                                    .align(Alignment.BottomEnd)
                                    .clip(CircleShape)
                                    .background(Color(0xFF0095F6))
                                    .border(2.dp, c.bgPanel, CircleShape)
                                    .clickable { onOpenCreateStatus() },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Filled.Add, contentDescription = "Add story", tint = Color.White, modifier = Modifier.size(14.dp))
                            }
                        }
                        Spacer(Modifier.height(5.dp))
                        Text(
                            text = "Your story",
                            color = c.textPrimary,
                            fontSize = 11.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                // Contacts' Stories with Instagram gradient rings
                items(othersWithStatus, key = { it.id }) { profile ->
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .width(74.dp)
                            .clickable { onViewStatus(profile) }
                    ) {
                        Box(
                            modifier = Modifier
                                .size(72.dp)
                                .border(2.8.dp, InstagramRingBrush, CircleShape)
                                .padding(4.dp)
                                .clip(CircleShape)
                                .background(c.bgPanel)
                                .padding(2.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            UserAvatar(avatarUrl = profile.avatarUrl, size = 60.dp)
                        }
                        Spacer(Modifier.height(5.dp))
                        Text(
                            text = profile.realName.substringBefore(' '),
                            color = c.textPrimary,
                            fontSize = 11.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
            HorizontalDivider(color = c.headerDivider, thickness = 0.75.dp)
        }

        // My active story management strip
        if (me?.hasStatus == true) {
            item(key = "my_story_card") {
                StoryFeedCard(
                    profile = me,
                    isMine = true,
                    onClick = { onViewStatus(me) },
                    onDelete = onClearStatus
                )
            }
        }

        item {
            Text(
                text = "RECENT STORIES",
                color = c.textMuted,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.8.sp,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
            )
        }

        if (othersWithStatus.isEmpty()) {
            item {
                EmptyStatePanel(
                    icon = Icons.Outlined.AutoAwesome,
                    title = "No stories yet",
                    subtitle = "Tap + on Your story to share a photo or text update with everyone."
                )
            }
        } else {
            items(othersWithStatus, key = { "card_${it.id}" }) { profile ->
                StoryFeedCard(
                    profile = profile,
                    isMine = false,
                    onClick = { onViewStatus(profile) },
                    onDelete = null
                )
            }
        }
    }
}

@Composable
private fun StoryFeedCard(
    profile: UserProfile,
    isMine: Boolean,
    onClick: () -> Unit,
    onDelete: (() -> Unit)?
) {
    val c = LocalXenonColors.current
    val isImage = profile.noteSongTitle == "STATUS_IMAGE" && !profile.noteSongUrl.isNullOrBlank()
    val cardBg = remember(profile.noteSongTitle) {
        try {
            if (!profile.noteSongTitle.isNullOrBlank() && profile.noteSongTitle.startsWith("#")) {
                Color(android.graphics.Color.parseColor(profile.noteSongTitle))
            } else Color(0xFF005C4B)
        } catch (_: Exception) {
            Color(0xFF005C4B)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 6.dp)
            .shadow(1.dp, RoundedCornerShape(16.dp), ambientColor = c.bubbleShadow, spotColor = c.bubbleShadow)
            .clip(RoundedCornerShape(16.dp))
            .background(c.bgInput)
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .border(2.dp, InstagramRingBrush, CircleShape)
                    .padding(3.dp),
                contentAlignment = Alignment.Center
            ) {
                UserAvatar(avatarUrl = profile.avatarUrl, size = 32.dp)
            }
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(if (isMine) "Your story" else profile.realName, color = c.textPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                Text("@${profile.username}", color = c.textMuted, fontSize = 11.5.sp)
            }
            if (isMine && onDelete != null) {
                IconButton(onClick = onDelete) {
                    Icon(Icons.Outlined.Delete, contentDescription = "Delete story", tint = c.danger, modifier = Modifier.size(20.dp))
                }
            }
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(175.dp)
                .background(if (isImage) Color.Black else cardBg),
            contentAlignment = Alignment.Center
        ) {
            if (isImage) {
                AsyncImage(
                    model = profile.noteSongUrl,
                    contentDescription = "Story image",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
            if (!profile.noteText.isNullOrBlank()) {
                Text(
                    text = profile.noteText,
                    color = Color.White,
                    fontSize = if (isImage) 15.sp else 20.sp,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center,
                    maxLines = 4,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .align(if (isImage) Alignment.BottomCenter else Alignment.Center)
                        .padding(16.dp)
                        .then(
                            if (isImage) Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(Color(0x99000000))
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                            else Modifier
                        )
                )
            }
        }
    }
}

@Composable
private fun UpdatesTabContent(
    updateState: UpdateState,
    onCheckUpdates: () -> Unit,
    onDownloadUpdate: (UpdateInfo) -> Unit,
    onInstallUpdate: () -> Unit
) {
    val c = LocalXenonColors.current
    val editionLabel = if (BuildConfig.EDITION_KEY == "legacy") "Legacy Edition" else "Modern Edition"

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Top "Check for updates" card
        item(key = "check_card") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(c.bgInput)
                    .border(
                        width = 1.dp,
                        color = if (updateState.hasActionableUpdate) c.accent.copy(alpha = 0.6f) else c.border,
                        shape = RoundedCornerShape(16.dp)
                    )
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(c.accent.copy(alpha = 0.18f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Filled.SystemUpdate,
                            contentDescription = null,
                            tint = c.accent,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Xenon v${BuildConfig.VERSION_NAME}",
                            color = c.textPrimary,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = editionLabel,
                            color = c.textMuted,
                            fontSize = 12.5.sp
                        )
                    }
                }

                when (updateState) {
                    UpdateState.Idle -> {
                        Text(
                            "Tap Check Updates to look for new releases, fixes, and features.",
                            color = c.textSecondary,
                            fontSize = 13.sp
                        )
                    }
                    UpdateState.Checking -> {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            CircularProgressIndicator(color = c.accent, modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                            Text("Checking GitHub releases...", color = c.textPrimary, fontSize = 13.sp)
                        }
                    }
                    is UpdateState.UpToDate -> {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = c.accent, modifier = Modifier.size(18.dp))
                            Text(
                                "You're on the latest version (checked ${updateState.checkedAtLabel}).",
                                color = c.accent,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                    is UpdateState.Available -> {
                        Text(
                            "Update available: v${updateState.info.versionName}",
                            color = c.accent,
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            updateState.info.notes,
                            color = c.textPrimary,
                            fontSize = 12.5.sp,
                            lineHeight = 18.sp
                        )
                    }
                    is UpdateState.Downloading -> {
                        val pct = updateState.progress?.let { (it * 100).toInt() }
                        val downStr = AppUpdater.formatBytes(updateState.downloadedBytes).ifBlank { "0 KB" }
                        val totStr = AppUpdater.formatBytes(updateState.totalBytes)
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(if (pct != null) "Downloading... $pct%" else "Downloading...", color = c.textPrimary, fontSize = 12.5.sp)
                            Text(if (totStr.isNotBlank()) "$downStr / $totStr" else downStr, color = c.textMuted, fontSize = 11.5.sp)
                        }
                        if (updateState.progress != null) {
                            LinearProgressIndicator(
                                progress = { updateState.progress },
                                color = c.accent,
                                trackColor = c.border,
                                modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp))
                            )
                        } else {
                            LinearProgressIndicator(
                                color = c.accent,
                                trackColor = c.border,
                                modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp))
                            )
                        }
                    }
                    is UpdateState.ReadyToInstall -> {
                        Text(
                            "v${updateState.info.versionName} downloaded and verified. Tap Install Update to finish.",
                            color = c.accent,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                    is UpdateState.NeedsInstallPermission -> {
                        Text(
                            "Enable \"Install unknown apps\" for Xenon, then return and tap Allow & Install.",
                            color = Color(0xFFF59E0B),
                            fontSize = 12.5.sp
                        )
                    }
                    is UpdateState.Error -> {
                        Text(updateState.message, color = c.danger, fontSize = 12.5.sp)
                    }
                }

                when (updateState) {
                    is UpdateState.Available -> {
                        Button(
                            onClick = { onDownloadUpdate(updateState.info) },
                            colors = ButtonDefaults.buttonColors(containerColor = c.accent),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) { Text("Update to v${updateState.info.versionName}", color = Color.White, fontWeight = FontWeight.SemiBold) }
                    }
                    is UpdateState.ReadyToInstall -> {
                        Button(
                            onClick = onInstallUpdate,
                            colors = ButtonDefaults.buttonColors(containerColor = c.accent),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) { Text("Install Update", color = Color.White, fontWeight = FontWeight.SemiBold) }
                    }
                    is UpdateState.NeedsInstallPermission -> {
                        Button(
                            onClick = onInstallUpdate,
                            colors = ButtonDefaults.buttonColors(containerColor = c.accent),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) { Text("Allow & Install", color = Color.White, fontWeight = FontWeight.SemiBold) }
                    }
                    UpdateState.Checking, is UpdateState.Downloading -> {}
                    else -> {
                        Button(
                            onClick = onCheckUpdates,
                            colors = ButtonDefaults.buttonColors(containerColor = c.accent),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) { Text("Check for updates", color = Color.White, fontWeight = FontWeight.SemiBold) }
                    }
                }
            }
        }

        item(key = "history_header") {
            Text(
                text = "VERSION HISTORY",
                color = c.textMuted,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.9.sp,
                modifier = Modifier.padding(top = 6.dp, start = 4.dp)
            )
        }

        items(XenonVersionHistory, key = { it.version }) { entry ->
            val isCurrent = BuildConfig.VERSION_NAME.startsWith(entry.version)
            VersionHistoryCard(entry = entry, isCurrent = isCurrent)
        }
    }
}

@Composable
private fun VersionHistoryCard(entry: VersionChangelogEntry, isCurrent: Boolean) {
    val c = LocalXenonColors.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(c.bgInput)
            .border(
                width = 1.dp,
                color = if (isCurrent) c.accent.copy(alpha = 0.55f) else c.border,
                shape = RoundedCornerShape(14.dp)
            )
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "v${entry.version}",
                    color = c.accent,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold
                )
                if (isCurrent) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(c.accent.copy(alpha = 0.2f))
                            .padding(horizontal = 8.dp, vertical = 2.dp)
                    ) {
                        Text("CURRENT", color = c.accent, fontSize = 9.5.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.5.sp)
                    }
                }
            }
            Text(entry.date, color = c.textMuted, fontSize = 11.5.sp)
        }

        Text(entry.title, color = c.textPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)

        if (entry.added.isNotEmpty()) {
            ChangelogSection(label = "ADDED", color = c.accent, items = entry.added)
        }
        if (entry.removed.isNotEmpty()) {
            ChangelogSection(label = "REMOVED", color = c.danger, items = entry.removed)
        }
        if (entry.fixed.isNotEmpty()) {
            ChangelogSection(label = "FIXED", color = Color(0xFF34B7F1), items = entry.fixed)
        }
    }
}

@Composable
private fun ChangelogSection(label: String, color: Color, items: List<String>) {
    val c = LocalXenonColors.current
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(
            text = label,
            color = color,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.7.sp
        )
        items.forEach { line ->
            Text(
                text = "• $line",
                color = c.textSecondary,
                fontSize = 12.5.sp,
                lineHeight = 17.5.sp
            )
        }
    }
}

private fun messagePreview(msg: MessageItem?): String {
    if (msg == null) return "No messages yet"
    msg.parsePoll()?.let { return "Poll: ${it.question}" }
    val mt = msg.mediaType.orEmpty()
    return when {
        mt.startsWith("image/") -> "Photo"
        mt.startsWith("video/") -> "Video"
        mt.startsWith("audio/") -> "Voice message"
        else -> msg.content
    }
}
