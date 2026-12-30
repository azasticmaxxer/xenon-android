package app.xenon.android.ui.screens

import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.xenon.android.XenonUiState
import app.xenon.android.data.*
import app.xenon.android.ui.components.UserAvatar
import app.xenon.android.ui.components.WhatsAppTicks
import app.xenon.android.ui.components.formatTimeShort
import app.xenon.android.ui.theme.LocalXenonColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun MainScreen(
    state: XenonUiState,
    onSelectTab: (MainTab) -> Unit,
    onSelectFilter: (ChatFilter) -> Unit,
    onSearchChange: (String) -> Unit,
    onOpenChat: (String) -> Unit,
    onToggleTheme: () -> Unit,
    onToggleHideStatus: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenAdmin: () -> Unit,
    onOpenCreateStatus: () -> Unit,
    onViewStatus: (UserProfile) -> Unit,
    onClearStatus: () -> Unit
) {
    val c = LocalXenonColors.current
    val me = state.currentUser
    val totalUnread = remember(state.unreadCounts) { state.unreadCounts.values.sum() }

    val globalLastMsg = remember(state.messages, state.chatPrefs.clearedAt) {
        val cleared = state.chatPrefs.clearedAt["global"] ?: 0L
        state.messages.lastOrNull { it.receiverId == null && it.createdAtMs > cleared }
    }
    val globalTyping = remember(state.typingMap) {
        state.typingMap.values.any { it.target == "global" }
    }
    val globalTick = remember(state.isRealtimeConnected, state.onlineUserIds, me?.id, globalLastMsg) {
        when {
            !state.isRealtimeConnected -> TickState.SENT
            globalLastMsg != null && (globalLastMsg.reactions.isNotEmpty() || state.onlineUserIds.any { it != me?.id }) -> TickState.READ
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
                    last != null && (isOnline || last.reactions.isNotEmpty()) -> TickState.READ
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
                        .height(60.dp)
                        .padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Crossfade(
                            targetState = when (state.activeTab) {
                                MainTab.CHATS -> "Xenon"
                                MainTab.STATUS -> "Updates"
                                MainTab.STARRED -> "Starred"
                                MainTab.ARCHIVED -> "Archived"
                            },
                            animationSpec = tween(180),
                            label = "headerTitle"
                        ) { title ->
                            Text(
                                text = title,
                                color = if (state.activeTab == MainTab.CHATS && !c.isDark) c.accent else c.textPrimary,
                                fontSize = 22.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = (-0.3).sp
                            )
                        }
                        val statusColor by animateColorAsState(
                            targetValue = if (state.isRealtimeConnected) c.accent else Color(0xFFF59E0B),
                            animationSpec = tween(280),
                            label = "connDot"
                        )
                        Box(
                            modifier = Modifier
                                .size(7.5.dp)
                                .clip(CircleShape)
                                .background(statusColor)
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        IconButton(onClick = onToggleHideStatus) {
                            Icon(
                                imageVector = if (me?.hideStatus == true) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                contentDescription = "Toggle online visibility",
                                tint = if (me?.hideStatus == true) c.textMuted else c.accent,
                                modifier = Modifier.size(21.dp)
                            )
                        }
                        IconButton(onClick = onToggleTheme) {
                            Icon(
                                imageVector = if (c.isDark) Icons.Filled.LightMode else Icons.Filled.DarkMode,
                                contentDescription = "Toggle theme",
                                tint = c.textSecondary,
                                modifier = Modifier.size(21.dp)
                            )
                        }
                        if (me?.isAdmin == true) {
                            IconButton(onClick = onOpenAdmin) {
                                Icon(
                                    imageVector = Icons.Filled.Shield,
                                    contentDescription = "Admin directory",
                                    tint = c.textSecondary,
                                    modifier = Modifier.size(21.dp)
                                )
                            }
                        }
                        Spacer(Modifier.width(4.dp))
                        Box(modifier = Modifier.clickable(onClick = onOpenSettings)) {
                            UserAvatar(
                                avatarUrl = me?.avatarUrl,
                                size = 34.dp,
                                modifier = Modifier.border(1.5.dp, c.border, CircleShape)
                            )
                            if (state.updateState.hasActionableUpdate) {
                                Box(
                                    modifier = Modifier
                                        .size(10.dp)
                                        .align(Alignment.TopEnd)
                                        .clip(CircleShape)
                                        .background(c.accent)
                                        .border(1.5.dp, c.bgHeader, CircleShape)
                                )
                            }
                        }
                    }
                }
                HorizontalDivider(color = c.headerDivider, thickness = 0.75.dp)
            }
        },
        bottomBar = {
            Column {
                HorizontalDivider(color = c.headerDivider, thickness = 0.75.dp)
                NavigationBar(
                    containerColor = c.bgRail,
                    contentColor = c.textSecondary,
                    tonalElevation = 0.dp
                ) {
                    NavigationBarItem(
                        selected = state.activeTab == MainTab.CHATS,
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
                                    if (state.activeTab == MainTab.CHATS) Icons.AutoMirrored.Filled.Chat else Icons.AutoMirrored.Outlined.Chat,
                                    contentDescription = "Chats"
                                )
                            }
                        },
                        label = { Text("Chats", fontSize = 11.sp, fontWeight = FontWeight.Medium) },
                        colors = navItemColors()
                    )
                    NavigationBarItem(
                        selected = state.activeTab == MainTab.STATUS,
                        onClick = { onSelectTab(MainTab.STATUS) },
                        icon = {
                            Icon(
                                if (state.activeTab == MainTab.STATUS) Icons.Filled.DonutLarge else Icons.Outlined.DonutLarge,
                                contentDescription = "Updates"
                            )
                        },
                        label = { Text("Updates", fontSize = 11.sp, fontWeight = FontWeight.Medium) },
                        colors = navItemColors()
                    )
                    NavigationBarItem(
                        selected = state.activeTab == MainTab.STARRED,
                        onClick = { onSelectTab(MainTab.STARRED) },
                        icon = {
                            Icon(
                                if (state.activeTab == MainTab.STARRED) Icons.Filled.Star else Icons.Outlined.StarOutline,
                                contentDescription = "Starred"
                            )
                        },
                        label = { Text("Starred", fontSize = 11.sp, fontWeight = FontWeight.Medium) },
                        colors = navItemColors()
                    )
                    NavigationBarItem(
                        selected = state.activeTab == MainTab.ARCHIVED,
                        onClick = { onSelectTab(MainTab.ARCHIVED) },
                        icon = {
                            Icon(
                                if (state.activeTab == MainTab.ARCHIVED) Icons.Filled.Archive else Icons.Outlined.Archive,
                                contentDescription = "Archived"
                            )
                        },
                        label = { Text("Archived", fontSize = 11.sp, fontWeight = FontWeight.Medium) },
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
                        // Formal Search Bar
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 9.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(22.dp))
                                    .background(if (c.isDark) c.bgHeader else Color(0xFFF0F2F5))
                                    .padding(horizontal = 14.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Filled.Search, contentDescription = null, tint = c.textMuted, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(10.dp))
                                Box(modifier = Modifier.weight(1f)) {
                                    if (state.searchQuery.isEmpty()) {
                                        Text("Search conversations...", color = c.textMuted, fontSize = 14.sp)
                                    }
                                    BasicTextField(
                                        value = state.searchQuery,
                                        onValueChange = onSearchChange,
                                        singleLine = true,
                                        textStyle = TextStyle(color = c.textPrimary, fontSize = 14.sp),
                                        cursorBrush = SolidColor(c.accent),
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                                if (state.searchQuery.isNotEmpty()) {
                                    Icon(
                                        Icons.Filled.Close,
                                        contentDescription = "Clear search",
                                        tint = c.textMuted,
                                        modifier = Modifier.size(18.dp).clickable { onSearchChange("") }
                                    )
                                }
                            }
                        }

                        // Filter Pills (Chats tab only)
                        if (tab == MainTab.CHATS) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 12.dp, end = 12.dp, bottom = 10.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                listOf(
                                    ChatFilter.ALL to "All",
                                    ChatFilter.UNREAD to "Unread",
                                    ChatFilter.ONLINE to "Online"
                                ).forEach { (filter, label) ->
                                    val selected = state.chatFilter == filter
                                    val pillBg by animateColorAsState(
                                        targetValue = if (selected) c.accent.copy(alpha = if (c.isDark) 0.24f else 0.16f) else c.bgHeader,
                                        animationSpec = tween(180),
                                        label = "pillBg"
                                    )
                                    val pillText by animateColorAsState(
                                        targetValue = if (selected) c.accent else c.textMuted,
                                        animationSpec = tween(180),
                                        label = "pillTxt"
                                    )
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(999.dp))
                                            .background(pillBg)
                                            .border(
                                                width = 1.dp,
                                                color = if (selected) c.accent.copy(alpha = 0.35f) else c.border.copy(alpha = 0.55f),
                                                shape = RoundedCornerShape(999.dp)
                                            )
                                            .clickable { onSelectFilter(filter) }
                                            .padding(horizontal = 15.dp, vertical = 6.dp)
                                    ) {
                                        Text(
                                            text = label,
                                            color = pillText,
                                            fontSize = 12.5.sp,
                                            fontWeight = FontWeight.Medium
                                        )
                                    }
                                }
                            }
                            HorizontalDivider(color = c.headerDivider, thickness = 0.5.dp)
                        }

                        LazyColumn(modifier = Modifier.fillMaxSize()) {
                            // Archived shortcut row
                            if (tab == MainTab.CHATS && state.chatPrefs.archived.isNotEmpty()) {
                                item(key = "archived_shortcut") {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable { onSelectTab(MainTab.ARCHIVED) }
                                            .padding(horizontal = 16.dp, vertical = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(48.dp)
                                                .clip(CircleShape)
                                                .background(c.bgInput),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(Icons.Filled.Archive, contentDescription = null, tint = c.accent, modifier = Modifier.size(22.dp))
                                        }
                                        Spacer(Modifier.width(12.dp))
                                        Text("Archived", color = c.textPrimary, fontSize = 15.5.sp, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
                                        Text(
                                            state.chatPrefs.archived.size.toString(),
                                            color = c.accent,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            modifier = Modifier.padding(end = 4.dp)
                                        )
                                    }
                                    HorizontalDivider(color = c.border.copy(alpha = 0.4f), thickness = 0.5.dp, modifier = Modifier.padding(start = 76.dp))
                                }
                            }

                            // Global Chat row
                            val showGlobal = (tab == MainTab.CHATS && "global" !in state.chatPrefs.archived) ||
                                (tab == MainTab.ARCHIVED && "global" in state.chatPrefs.archived)
                            if (showGlobal && (state.searchQuery.isBlank() || "global chat".contains(state.searchQuery.lowercase()))) {
                                item(key = "global") {
                                    ChatRowItem(
                                        row = ChatListRow(
                                            id = "global",
                                            name = "Global Chat",
                                            subtitle = if (globalTyping) "typing..." else messagePreview(globalLastMsg),
                                            avatarUrl = null,
                                            lastTimeMs = globalLastMsg?.createdAtMs ?: 0L,
                                            unreadCount = state.unreadCounts["global"] ?: 0,
                                            isOnline = false,
                                            isTyping = globalTyping,
                                            isPinned = "global" in state.chatPrefs.pinned,
                                            isMuted = "global" in state.chatPrefs.muted,
                                            isGlobal = true,
                                            lastMsgIsMine = globalLastMsg != null && globalLastMsg.senderId == me?.id,
                                            lastMsgTick = globalTick
                                        ),
                                        onClick = { onOpenChat("global") }
                                    )
                                }
                            }

                            items(dmRows, key = { it.id }) { row ->
                                ChatRowItem(row = row, onClick = { onOpenChat(row.id) })
                            }

                            if (dmRows.isEmpty() && !showGlobal) {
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
                                subtitle = "Long-press any message in a chat and choose Star to bookmark it here."
                            )
                        } else {
                            Box(modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 9.dp)) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(22.dp))
                                        .background(if (c.isDark) c.bgHeader else Color(0xFFF0F2F5))
                                        .padding(horizontal = 14.dp, vertical = 9.dp),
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
                        StatusTabContent(
                            me = me,
                            profiles = state.profiles,
                            onOpenCreateStatus = onOpenCreateStatus,
                            onViewStatus = onViewStatus,
                            onClearStatus = onClearStatus
                        )
                    }
                }
            }
        }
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
                .size(56.dp)
                .clip(CircleShape)
                .background(c.bgHeader),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = c.textMuted, modifier = Modifier.size(26.dp))
        }
        Spacer(Modifier.height(4.dp))
        Text(title, color = c.textPrimary, fontSize = 15.5.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
        Text(subtitle, color = c.textMuted, fontSize = 13.sp, lineHeight = 19.sp, textAlign = TextAlign.Center)
    }
}

@Composable
private fun navItemColors() = NavigationBarItemDefaults.colors(
    selectedIconColor = LocalXenonColors.current.accent,
    selectedTextColor = LocalXenonColors.current.accent,
    indicatorColor = LocalXenonColors.current.accent.copy(alpha = 0.16f),
    unselectedIconColor = LocalXenonColors.current.textSecondary,
    unselectedTextColor = LocalXenonColors.current.textMuted
)

@Composable
private fun ChatRowItem(row: ChatListRow, onClick: () -> Unit) {
    val c = LocalXenonColors.current
    Column {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            UserAvatar(
                avatarUrl = row.avatarUrl,
                size = 50.dp,
                showOnlineDot = row.isOnline,
                isGlobal = row.isGlobal
            )
            Spacer(Modifier.width(13.dp))
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Text(
                            text = row.name,
                            color = c.textPrimary,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (row.lastTimeMs > 0L) {
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = formatTimeShort(row.lastTimeMs),
                            color = if (row.unreadCount > 0) c.accent else c.textMuted,
                            fontSize = 11.5.sp,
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
                                sizeDp = 16.dp,
                                overrideDefaultColor = c.textMuted
                            )
                        }
                        Text(
                            text = row.subtitle,
                            color = if (row.isTyping) c.accent else c.textMuted,
                            fontSize = 13.5.sp,
                            fontWeight = if (row.isTyping) FontWeight.Medium else FontWeight.Normal,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        if (row.isMuted) {
                            Icon(Icons.AutoMirrored.Filled.VolumeOff, contentDescription = null, tint = c.textMuted, modifier = Modifier.size(15.dp))
                        }
                        if (row.isPinned) {
                            Icon(Icons.Filled.PushPin, contentDescription = null, tint = c.textMuted, modifier = Modifier.size(14.dp))
                        }
                        if (row.unreadCount > 0) {
                            Box(
                                modifier = Modifier
                                    .widthIn(min = 20.dp)
                                    .height(20.dp)
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(c.accent)
                                    .padding(horizontal = 6.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(row.unreadCount.toString(), color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
        HorizontalDivider(color = c.border.copy(alpha = 0.35f), thickness = 0.5.dp, modifier = Modifier.padding(start = 77.dp))
    }
}

@Composable
private fun StatusTabContent(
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

    LazyColumn(modifier = Modifier.fillMaxSize()) {
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        if (me?.hasStatus == true) onViewStatus(me) else onOpenCreateStatus()
                    }
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(modifier = Modifier.size(54.dp)) {
                    UserAvatar(
                        avatarUrl = me?.avatarUrl,
                        size = 54.dp,
                        modifier = if (me?.hasStatus == true) Modifier.border(2.5.dp, c.accent, CircleShape).padding(2.dp) else Modifier
                    )
                    if (me?.hasStatus != true) {
                        Box(
                            modifier = Modifier
                                .size(20.dp)
                                .align(Alignment.BottomEnd)
                                .clip(CircleShape)
                                .background(c.accent)
                                .border(2.dp, c.bgPanel, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = null, tint = Color.White, modifier = Modifier.size(14.dp))
                        }
                    }
                }
                Spacer(Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text("My status", color = c.textPrimary, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                    Text(
                        text = if (me?.hasStatus == true) (me.noteText ?: "Photo update") else "Tap to add status update",
                        color = c.textMuted,
                        fontSize = 13.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(onClick = onOpenCreateStatus) {
                    Icon(Icons.Filled.Edit, contentDescription = "New status", tint = c.accent)
                }
                if (me?.hasStatus == true) {
                    IconButton(onClick = onClearStatus) {
                        Icon(Icons.Filled.DeleteOutline, contentDescription = "Delete status", tint = c.danger)
                    }
                }
            }
            HorizontalDivider(color = c.headerDivider, thickness = 0.75.dp)
            Text(
                text = "RECENT UPDATES",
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
                    icon = Icons.Outlined.DonutLarge,
                    title = "No recent updates",
                    subtitle = "Status updates shared by your contacts will appear here."
                )
            }
        } else {
            items(othersWithStatus, key = { it.id }) { profile ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onViewStatus(profile) }
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    UserAvatar(
                        avatarUrl = profile.avatarUrl,
                        size = 50.dp,
                        modifier = Modifier.border(2.5.dp, c.accent, CircleShape).padding(2.dp)
                    )
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text(profile.realName, color = c.textPrimary, fontSize = 15.5.sp, fontWeight = FontWeight.Medium)
                        Text(
                            text = if (profile.noteSongTitle == "STATUS_IMAGE") (profile.noteText ?: "Photo") else profile.noteText.orEmpty(),
                            color = c.textMuted,
                            fontSize = 13.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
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
