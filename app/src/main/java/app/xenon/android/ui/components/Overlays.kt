package app.xenon.android.ui.components

import android.net.Uri
import android.widget.MediaController
import android.widget.VideoView
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Forward
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.automirrored.filled.Reply
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import app.xenon.android.BuildConfig
import app.xenon.android.data.*
import app.xenon.android.ui.theme.LocalXenonColors
import coil.compose.AsyncImage
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MessageActionsSheet(
    message: MessageItem,
    isMine: Boolean,
    isStarred: Boolean,
    isPinnedInChat: Boolean,
    onReact: (String) -> Unit,
    onReply: () -> Unit,
    onForward: () -> Unit,
    onToggleStar: () -> Unit,
    onTogglePinInChat: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onCopied: () -> Unit,
    onDismiss: () -> Unit
) {
    val c = LocalXenonColors.current
    val clipboard = LocalClipboardManager.current
    val isPoll = message.parsePoll() != null
    val sentTimeLabel = remember(message.createdAtMs) {
        SimpleDateFormat("MMM d, yyyy · HH:mm", Locale.getDefault()).format(Date(message.createdAtMs))
    }
    val reactionCount = remember(message.reactions) { message.reactions.values.sumOf { it.size } }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = c.bgHeader,
        contentColor = c.textPrimary,
        shape = RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp),
        dragHandle = null
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(top = 14.dp, bottom = 22.dp)) {
            if (!isPoll) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 4.dp)
                        .shadow(4.dp, RoundedCornerShape(999.dp))
                        .clip(RoundedCornerShape(999.dp))
                        .background(if (c.isDark) Color(0xFF1F272A) else Color.White)
                        .border(0.5.dp, c.border, RoundedCornerShape(999.dp))
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    listOf("👍", "❤️", "😂", "😮", "😢", "🙏", "🎉").forEach { emoji ->
                        Text(
                            text = emoji,
                            fontSize = 23.sp,
                            modifier = Modifier
                                .clip(CircleShape)
                                .clickable { onReact(emoji); onDismiss() }
                                .padding(horizontal = 5.dp, vertical = 3.dp)
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(CircleShape)
                            .background(c.border)
                            .clickable { onReact("🔥"); onDismiss() },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = "More", tint = c.textPrimary, modifier = Modifier.size(18.dp))
                    }
                }
            }

            // WhatsApp Screenshot 4 horizontal quick-action toolbar
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                QuickActionIcon(Icons.AutoMirrored.Filled.Reply, "Reply", c.textPrimary) { onReply(); onDismiss() }
                QuickActionIcon(Icons.AutoMirrored.Filled.Forward, "Forward", c.textPrimary) { onForward(); onDismiss() }
                QuickActionIcon(Icons.Filled.ContentCopy, "Copy", c.textPrimary) {
                    clipboard.setText(AnnotatedString(message.content))
                    onCopied()
                    onDismiss()
                }
                QuickActionIcon(Icons.Filled.PushPin, if (isPinnedInChat) "Unpin" else "Pin", if (isPinnedInChat) c.accent else c.textPrimary) {
                    onTogglePinInChat(); onDismiss()
                }
                QuickActionIcon(Icons.Filled.Star, if (isStarred) "Unstar" else "Star", if (isStarred) c.accent else c.textPrimary) {
                    onToggleStar(); onDismiss()
                }
                if (isMine && !isPoll && message.mediaUrl.isNullOrBlank()) {
                    QuickActionIcon(Icons.Filled.Edit, "Edit", c.textPrimary) { onEdit(); onDismiss() }
                }
                if (isMine) {
                    QuickActionIcon(Icons.Filled.Delete, "Delete", c.danger) { onDelete(); onDismiss() }
                }
            }

            Spacer(Modifier.height(8.dp))
            Text(
                text = "Sent $sentTimeLabel" + if (reactionCount > 0) " · $reactionCount reaction(s)" else "",
                color = c.textMuted,
                fontSize = 11.5.sp,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp)
            )
        }
    }
}

@Composable
private fun QuickActionIcon(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    tint: Color,
    onClick: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 6.dp)
    ) {
        Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(21.dp))
        Spacer(Modifier.height(3.dp))
        Text(label, color = tint, fontSize = 10.sp)
    }
}

@Composable
private fun SheetRow(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    tint: Color = LocalXenonColors.current.textPrimary,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(14.dp))
        Text(label, color = tint, fontSize = 15.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
fun EditMessageDialog(
    message: MessageItem,
    onSave: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val c = LocalXenonColors.current
    var text by remember(message.id) { mutableStateOf(message.content.removeSuffix(" (edited)")) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = c.bgHeader,
        title = { Text("Edit message", color = c.textPrimary, fontWeight = FontWeight.Bold) },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                singleLine = false,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = c.accent,
                    unfocusedBorderColor = c.border,
                    focusedTextColor = c.textPrimary,
                    unfocusedTextColor = c.textPrimary
                ),
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            Button(
                onClick = { if (text.isNotBlank()) { onSave(text); onDismiss() } },
                colors = ButtonDefaults.buttonColors(containerColor = c.accent)
            ) { Text("Save", color = Color.White) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = c.textMuted) }
        }
    )
}

@Composable
fun ForwardDialog(
    profiles: List<UserProfile>,
    currentUserId: String,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val c = LocalXenonColors.current
    var q by remember { mutableStateOf("") }
    val targets = remember(profiles, currentUserId, q) {
        val lower = q.trim().lowercase()
        val list = listOf(UserProfile("global", "Global Chat", "public")) + profiles.filter { it.id != currentUserId }
        if (lower.isEmpty()) list else list.filter {
            it.realName.lowercase().contains(lower) || it.username.lowercase().contains(lower)
        }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = c.bgHeader,
        title = { Text("Forward message", color = c.textPrimary, fontWeight = FontWeight.Bold) },
        text = {
            Column(modifier = Modifier.fillMaxWidth().heightIn(max = 360.dp)) {
                OutlinedTextField(
                    value = q,
                    onValueChange = { q = it },
                    placeholder = { Text("Search contacts...", color = c.textMuted) },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = c.accent,
                        unfocusedBorderColor = c.border,
                        focusedTextColor = c.textPrimary,
                        unfocusedTextColor = c.textPrimary
                    ),
                    modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp)
                )
                LazyColumn {
                    items(targets, key = { it.id }) { target ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSelect(target.id); onDismiss() }
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            UserAvatar(avatarUrl = target.avatarUrl, size = 36.dp, isGlobal = target.id == "global")
                            Spacer(Modifier.width(10.dp))
                            Column {
                                Text(target.realName, color = c.textPrimary, fontSize = 14.5.sp, fontWeight = FontWeight.Medium)
                                Text("@${target.username}", color = c.textMuted, fontSize = 12.sp)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = c.textMuted) }
        }
    )
}

@Composable
fun NewChatDialog(
    profiles: List<UserProfile>,
    currentUserId: String,
    onlineUserIds: Set<String>,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val c = LocalXenonColors.current
    var q by remember { mutableStateOf("") }
    val targets = remember(profiles, currentUserId, q) {
        val lower = q.trim().lowercase()
        val list = listOf(UserProfile("global", "Global Chat", "public")) + profiles.filter { it.id != currentUserId }
        if (lower.isEmpty()) list else list.filter {
            it.realName.lowercase().contains(lower) || it.username.lowercase().contains(lower)
        }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(18.dp),
        containerColor = if (c.isDark) Color(0xFF1F2C34) else Color.White,
        title = { Text("Select contact", color = c.textPrimary, fontWeight = FontWeight.SemiBold, fontSize = 18.sp) },
        text = {
            Column(modifier = Modifier.fillMaxWidth().heightIn(max = 380.dp)) {
                OutlinedTextField(
                    value = q,
                    onValueChange = { q = it },
                    placeholder = { Text("Search name or @username...", color = c.textMuted) },
                    singleLine = true,
                    shape = RoundedCornerShape(24.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = c.accent,
                        unfocusedBorderColor = c.border,
                        focusedTextColor = c.textPrimary,
                        unfocusedTextColor = c.textPrimary
                    ),
                    modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp)
                )
                LazyColumn {
                    items(targets, key = { it.id }) { target ->
                        val isOnline = target.id in onlineUserIds && !target.hideStatus
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { onSelect(target.id); onDismiss() }
                                .padding(horizontal = 6.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            UserAvatar(
                                avatarUrl = target.avatarUrl,
                                size = 40.dp,
                                showOnlineDot = isOnline,
                                isGlobal = target.id == "global"
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(target.realName, color = c.textPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                                Text(
                                    if (target.id == "global") "Public room for everyone"
                                    else if (isOnline) "online · @${target.username}"
                                    else "@${target.username}",
                                    color = if (isOnline) c.accent else c.textMuted,
                                    fontSize = 12.sp
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Close", color = c.textMuted) }
        }
    )
}

@Composable
fun CreatePollDialog(
    onCreate: (String, List<String>) -> Unit,
    onDismiss: () -> Unit
) {
    val c = LocalXenonColors.current
    var question by remember { mutableStateOf("") }
    var options by remember { mutableStateOf(listOf("", "")) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = c.bgHeader,
        title = { Text("Create Poll", color = c.textPrimary, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = question,
                    onValueChange = { question = it },
                    label = { Text("Question", color = c.textMuted) },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = c.accent,
                        unfocusedBorderColor = c.border,
                        focusedTextColor = c.textPrimary,
                        unfocusedTextColor = c.textPrimary
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
                options.forEachIndexed { idx, value ->
                    OutlinedTextField(
                        value = value,
                        onValueChange = { next -> options = options.toMutableList().also { it[idx] = next } },
                        label = { Text("Option ${idx + 1}", color = c.textMuted) },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = c.accent,
                            unfocusedBorderColor = c.border,
                            focusedTextColor = c.textPrimary,
                            unfocusedTextColor = c.textPrimary
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                if (options.size < 5) {
                    TextButton(onClick = { options = options + "" }) {
                        Icon(Icons.Filled.Add, contentDescription = null, tint = c.accent, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Add option", color = c.accent)
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val cleanOpts = options.map { it.trim() }.filter { it.isNotBlank() }
                    if (question.isNotBlank() && cleanOpts.size >= 2) {
                        onCreate(question, cleanOpts)
                        onDismiss()
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = c.accent)
            ) { Text("Send Poll", color = Color.White) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = c.textMuted) }
        }
    )
}

@Composable
fun ProfileSettingsDialog(
    user: UserProfile,
    isDarkMode: Boolean,
    wallpaper: ChatWallpaper,
    customWallpaperPath: String?,
    wallpaperDim: Float,
    bubbleTheme: BubbleTheme,
    uploadQuality: UploadQuality,
    readReceiptsEnabled: Boolean,
    onlineStatusEnabled: Boolean,
    appLockEnabled: Boolean,
    statusPrivacy: StatusPrivacy,
    fontScale: FontScale,
    notificationsEnabled: Boolean,
    isRealtimeConnected: Boolean,
    isUploading: Boolean,
    updateState: UpdateState,
    onSetDarkMode: (Boolean) -> Unit,
    onSetWallpaper: (ChatWallpaper) -> Unit,
    onPickCustomWallpaper: (Uri) -> Unit,
    onClearCustomWallpaper: () -> Unit,
    onSetWallpaperDim: (Float) -> Unit,
    onSetBubbleTheme: (BubbleTheme) -> Unit,
    onSetUploadQuality: (UploadQuality) -> Unit,
    onSetReadReceipts: (Boolean) -> Unit,
    onSetOnlineStatus: (Boolean) -> Unit,
    onSetAppLockPin: (String?) -> Unit,
    onSetStatusPrivacy: (StatusPrivacy) -> Unit,
    onSetFontScale: (FontScale) -> Unit,
    onSetNotifications: (Boolean) -> Unit,
    onOpenUpdates: () -> Unit,
    onOpenAccount: () -> Unit,
    onDeleteAccount: () -> Unit,
    onSave: (String, String) -> Unit,
    onPickPhoto: (Uri) -> Unit,
    onLogout: () -> Unit,
    onDismiss: () -> Unit
) {
    val c = LocalXenonColors.current
    var name by remember(user.id) { mutableStateOf(user.realName) }
    var bio by remember(user.id) { mutableStateOf(user.bio) }
    var showPinDialog by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    val pfpLauncher = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) onPickPhoto(uri)
    }
    val customWpLauncher = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) onPickCustomWallpaper(uri)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(18.dp),
        containerColor = c.bgHeader,
        title = { Text("Profile & Settings", color = c.textPrimary, fontWeight = FontWeight.SemiBold, fontSize = 18.sp) },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 460.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(modifier = Modifier.clickable(enabled = !isUploading) { pfpLauncher.launch("image/*") }) {
                        UserAvatar(avatarUrl = user.avatarUrl, size = 56.dp)
                        if (isUploading) {
                            Box(
                                modifier = Modifier
                                    .size(56.dp)
                                    .clip(CircleShape)
                                    .background(Color(0x99000000)),
                                contentAlignment = Alignment.Center
                            ) {
                                CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(22.dp))
                            }
                        }
                        Box(
                            modifier = Modifier
                                .size(22.dp)
                                .align(Alignment.BottomEnd)
                                .clip(CircleShape)
                                .background(c.accent),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Filled.PhotoCamera, contentDescription = null, tint = Color.White, modifier = Modifier.size(13.dp))
                        }
                    }
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text(user.realName, color = c.textPrimary, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                        Text("@${user.username}", color = c.textMuted, fontSize = 12.5.sp)
                        Text(
                            text = if (isRealtimeConnected) "Realtime: Connected" else "Realtime: Reconnecting...",
                            color = if (isRealtimeConnected) c.accent else Color(0xFFF59E0B),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                Text("APPEARANCE", color = c.textMuted, fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.8.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    listOf(true to "Dark Mode", false to "Light Mode").forEach { (dark, label) ->
                        val active = isDarkMode == dark
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (active) Color(0x2800A884) else c.bgInput)
                                .border(1.5.dp, if (active) c.accent else c.border, RoundedCornerShape(10.dp))
                                .clickable { onSetDarkMode(dark) }
                                .padding(vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(label, color = c.textPrimary, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }

                Text("CHAT WALLPAPER", color = c.textMuted, fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.8.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    ChatWallpaper.entries.filter { it != ChatWallpaper.CUSTOM_PHOTO }.forEach { wp ->
                        val active = wp == wallpaper
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(34.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(Color(if (isDarkMode) wp.darkBg else wp.lightBg))
                                .border(if (active) 2.dp else 1.dp, if (active) c.accent else c.border, RoundedCornerShape(8.dp))
                                .clickable { onSetWallpaper(wp) }
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { customWpLauncher.launch("image/*") },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Filled.Wallpaper, contentDescription = null, tint = c.accent, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (customWallpaperPath != null) "Change photo" else "Pick photo", color = c.textPrimary, fontSize = 12.sp)
                    }
                    if (customWallpaperPath != null) {
                        TextButton(onClick = onClearCustomWallpaper) {
                            Text("Reset", color = c.danger, fontSize = 12.sp)
                        }
                    }
                }
                if (wallpaper == ChatWallpaper.CUSTOM_PHOTO && customWallpaperPath != null) {
                    Text("Wallpaper dim: ${(wallpaperDim * 100).toInt()}%", color = c.textMuted, fontSize = 11.sp)
                    Slider(
                        value = wallpaperDim,
                        onValueChange = onSetWallpaperDim,
                        valueRange = 0f..0.85f,
                        colors = SliderDefaults.colors(thumbColor = c.accent, activeTrackColor = c.accent)
                    )
                }

                Text("BUBBLE THEME", color = c.textMuted, fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.8.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    BubbleTheme.entries.forEach { bt ->
                        val active = bt == bubbleTheme
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(30.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(Color(if (isDarkMode) bt.darkOut else bt.lightOut))
                                .border(if (active) 2.dp else 1.dp, if (active) c.accent else c.border, RoundedCornerShape(8.dp))
                                .clickable { onSetBubbleTheme(bt) }
                        )
                    }
                }
                Text(bubbleTheme.label, color = c.textMuted, fontSize = 11.sp)

                Text("MEDIA UPLOAD QUALITY", color = c.textMuted, fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.8.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    UploadQuality.entries.forEach { uq ->
                        val active = uq == uploadQuality
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (active) Color(0x2800A884) else c.bgInput)
                                .border(1.5.dp, if (active) c.accent else c.border, RoundedCornerShape(10.dp))
                                .clickable { onSetUploadQuality(uq) }
                                .padding(vertical = 7.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(uq.label.substringBefore(" "), color = c.textPrimary, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }

                Text("MESSAGE TEXT SIZE", color = c.textMuted, fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.8.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    FontScale.entries.forEach { fs ->
                        val active = fs == fontScale
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (active) Color(0x2800A884) else c.bgInput)
                                .border(1.5.dp, if (active) c.accent else c.border, RoundedCornerShape(10.dp))
                                .clickable { onSetFontScale(fs) }
                                .padding(vertical = 7.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(fs.label, color = c.textPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }

                Text("PRIVACY & SECURITY", color = c.textMuted, fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.8.sp)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Message Notifications", color = c.textPrimary, fontSize = 13.5.sp, fontWeight = FontWeight.Medium)
                        Text("Alert on new incoming messages", color = c.textMuted, fontSize = 11.sp)
                    }
                    Switch(
                        checked = notificationsEnabled,
                        onCheckedChange = onSetNotifications,
                        colors = SwitchDefaults.colors(checkedTrackColor = c.accent)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Read Receipts (Blue Ticks)", color = c.textPrimary, fontSize = 13.5.sp, fontWeight = FontWeight.Medium)
                        Text("Show blue double ticks inside chats", color = c.textMuted, fontSize = 11.sp)
                    }
                    Switch(
                        checked = readReceiptsEnabled,
                        onCheckedChange = onSetReadReceipts,
                        colors = SwitchDefaults.colors(checkedTrackColor = c.accent)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Show Online Status", color = c.textPrimary, fontSize = 13.5.sp, fontWeight = FontWeight.Medium)
                        Text("Let others see when you're online", color = c.textMuted, fontSize = 11.sp)
                    }
                    Switch(
                        checked = onlineStatusEnabled,
                        onCheckedChange = onSetOnlineStatus,
                        colors = SwitchDefaults.colors(checkedTrackColor = c.accent)
                    )
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(c.bgInput)
                        .clickable { showPinDialog = true }
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Lock, contentDescription = null, tint = c.accent, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text("App Lock (PIN)", color = c.textPrimary, fontSize = 13.5.sp, fontWeight = FontWeight.Medium)
                            Text(if (appLockEnabled) "Enabled · Tap to change or turn off" else "Off · Lock Xenon on reopen", color = c.textMuted, fontSize = 11.sp)
                        }
                    }
                    Text(if (appLockEnabled) "ON" else "OFF", color = if (appLockEnabled) c.accent else c.textMuted, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    StatusPrivacy.entries.forEach { sp ->
                        val active = sp == statusPrivacy
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (active) Color(0x2800A884) else c.bgInput)
                                .border(1.5.dp, if (active) c.accent else c.border, RoundedCornerShape(10.dp))
                                .clickable { onSetStatusPrivacy(sp) }
                                .padding(vertical = 7.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("Status: ${sp.label}", color = c.textPrimary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
                TextButton(onClick = { showDeleteConfirm = true }) {
                    Icon(Icons.Filled.DeleteForever, contentDescription = null, tint = c.danger, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Delete account & clear local data", color = c.danger, fontSize = 12.5.sp)
                }

                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Display Name", color = c.textMuted) },
                    singleLine = true,
                    shape = RoundedCornerShape(10.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = c.accent,
                        unfocusedBorderColor = c.border,
                        focusedTextColor = c.textPrimary,
                        unfocusedTextColor = c.textPrimary
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = bio,
                    onValueChange = { bio = it.take(140) },
                    label = { Text("About", color = c.textMuted) },
                    placeholder = { Text("Hey there! I am using Xenon.", color = c.textMuted) },
                    maxLines = 3,
                    shape = RoundedCornerShape(10.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = c.accent,
                        unfocusedBorderColor = c.border,
                        focusedTextColor = c.textPrimary,
                        unfocusedTextColor = c.textPrimary
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(c.bgInput)
                        .border(1.dp, c.border, RoundedCornerShape(10.dp))
                        .clickable { onOpenAccount() }
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Icon(
                            imageVector = Icons.Filled.ManageAccounts,
                            contentDescription = null,
                            tint = c.accent,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "Username & Password",
                                color = c.textPrimary,
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "Change username, password, or both",
                                color = c.textMuted,
                                fontSize = 11.sp
                            )
                        }
                    }
                    Icon(
                        imageVector = Icons.Filled.ChevronRight,
                        contentDescription = null,
                        tint = c.textMuted,
                        modifier = Modifier.size(18.dp)
                    )
                }

                Text(
                    text = "Xenon v${BuildConfig.VERSION_NAME} · ${BuildConfig.DEVICE_EDITION}",
                    color = c.textMuted,
                    fontSize = 11.sp
                )

                TextButton(onClick = { onDismiss(); onLogout() }) {
                    Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, tint = c.danger, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Log out", color = c.danger, fontWeight = FontWeight.SemiBold)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(name, bio); onDismiss() },
                colors = ButtonDefaults.buttonColors(containerColor = c.accent)
            ) { Text("Save", color = Color.White) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = c.textMuted) }
        }
    )

    if (showPinDialog) {
        var newPin by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showPinDialog = false },
            containerColor = c.bgHeader,
            title = { Text("App Lock PIN", color = c.textPrimary, fontWeight = FontWeight.SemiBold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Set a 4–6 digit PIN to lock Xenon when reopened.", color = c.textMuted, fontSize = 12.5.sp)
                    OutlinedTextField(
                        value = newPin,
                        onValueChange = { newPin = it.filter { ch -> ch.isDigit() }.take(6) },
                        placeholder = { Text("Enter 4–6 digits", color = c.textMuted) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (appLockEnabled) {
                        TextButton(onClick = { onSetAppLockPin(null); showPinDialog = false }) {
                            Text("Disable App Lock", color = c.danger)
                        }
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = { showPinDialog = false }) { Text("Cancel", color = c.textMuted) }
            },
            confirmButton = {
                Button(
                    enabled = newPin.length >= 4,
                    onClick = { onSetAppLockPin(newPin); showPinDialog = false },
                    colors = ButtonDefaults.buttonColors(containerColor = c.accent)
                ) { Text("Save PIN", color = Color.White) }
            }
        )
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            containerColor = c.bgHeader,
            title = { Text("Delete account?", color = c.danger, fontWeight = FontWeight.SemiBold) },
            text = { Text("This hides your status/bio, clears your local App Lock PIN, and signs you out of Xenon.", color = c.textSecondary, fontSize = 13.sp) },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) { Text("Cancel", color = c.textMuted) }
            },
            confirmButton = {
                Button(
                    onClick = { showDeleteConfirm = false; onDismiss(); onDeleteAccount() },
                    colors = ButtonDefaults.buttonColors(containerColor = c.danger)
                ) { Text("Delete & Sign Out", color = Color.White) }
            }
        )
    }
}

@Composable
fun ShareTargetDialog(
    profiles: List<UserProfile>,
    currentUserId: String,
    share: PendingShare,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val c = LocalXenonColors.current
    val targets = remember(profiles, currentUserId) {
        listOf(UserProfile("global", "Global Chat", "public")) + profiles.filter { it.id != currentUserId }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = c.bgHeader,
        title = { Text("Share to Xenon", color = c.textPrimary, fontWeight = FontWeight.Bold) },
        text = {
            Column(modifier = Modifier.fillMaxWidth().heightIn(max = 360.dp)) {
                Text(
                    text = if (share.imageUri != null) "Shared image" else share.text.orEmpty(),
                    color = c.textMuted,
                    fontSize = 12.5.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(bottom = 10.dp)
                )
                LazyColumn {
                    items(targets, key = { it.id }) { target ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSelect(target.id); onDismiss() }
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            UserAvatar(avatarUrl = target.avatarUrl, size = 36.dp, isGlobal = target.id == "global")
                            Spacer(Modifier.width(10.dp))
                            Column {
                                Text(target.realName, color = c.textPrimary, fontSize = 14.5.sp, fontWeight = FontWeight.Medium)
                                Text("@${target.username}", color = c.textMuted, fontSize = 12.sp)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = c.textMuted) }
        }
    )
}

@Composable
fun AdminDirectoryDialog(
    profiles: List<UserProfile>,
    onlineUserIds: Set<String>,
    onDismiss: () -> Unit
) {
    val c = LocalXenonColors.current
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = c.bgHeader,
        title = { Text("Admin Directory", color = c.textPrimary, fontWeight = FontWeight.Bold) },
        text = {
            Column(modifier = Modifier.fillMaxWidth().heightIn(max = 380.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp)) {
                    Column(
                        modifier = Modifier.weight(1f).clip(RoundedCornerShape(8.dp)).background(c.bgInput).padding(12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(profiles.size.toString(), color = c.textPrimary, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                        Text("REGISTERED", color = c.textMuted, fontSize = 10.sp)
                    }
                    Column(
                        modifier = Modifier.weight(1f).clip(RoundedCornerShape(8.dp)).background(c.bgInput).padding(12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(onlineUserIds.size.toString(), color = c.accent, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                        Text("ONLINE", color = c.textMuted, fontSize = 10.sp)
                    }
                }
                LazyColumn {
                    items(profiles, key = { it.id }) { p ->
                        val online = p.id in onlineUserIds
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            UserAvatar(avatarUrl = p.avatarUrl, size = 34.dp, showOnlineDot = online)
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(p.realName, color = c.textPrimary, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold)
                                Text("@${p.username}", color = c.textMuted, fontSize = 11.5.sp)
                            }
                            Text(if (online) "Online" else "Offline", color = if (online) c.accent else c.textMuted, fontSize = 11.5.sp)
                        }
                        HorizontalDivider(color = c.border, thickness = 0.5.dp)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close", color = c.accent) }
        }
    )
}

@Composable
private fun ContactInfoPill(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    tint: Color,
    onClick: () -> Unit
) {
    val c = LocalXenonColors.current
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .width(82.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(if (c.isDark) Color(0xFF1F272A) else c.bgInput)
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp)
    ) {
        Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(22.dp))
        Spacer(Modifier.height(6.dp))
        Text(label, color = c.textPrimary, fontSize = 12.sp, fontWeight = FontWeight.Medium)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatInfoSheet(
    chatId: String,
    dmUser: UserProfile?,
    isOnline: Boolean,
    lastSeenText: String?,
    messages: List<MessageItem>,
    isMuted: Boolean,
    isBlocked: Boolean,
    starredCount: Int,
    onToggleMute: () -> Unit,
    onToggleBlock: () -> Unit,
    onClearChat: () -> Unit,
    onOpenMedia: (MediaViewerPayload) -> Unit,
    onDismiss: () -> Unit
) {
    val c = LocalXenonColors.current
    val isGlobal = chatId == "global"
    val recentMedia = remember(messages) {
        messages.filter { !it.mediaUrl.isNullOrBlank() && (it.mediaType?.startsWith("image/") == true || it.mediaType?.startsWith("video/") == true) }
            .takeLast(9)
            .reversed()
    }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = c.bgHeader,
        contentColor = c.textPrimary
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(bottom = 24.dp)) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                UserAvatar(avatarUrl = dmUser?.avatarUrl, size = 104.dp, showOnlineDot = isOnline, isGlobal = isGlobal)
                Spacer(Modifier.height(12.dp))
                Text(if (isGlobal) "Global Chat" else (dmUser?.realName ?: "User"), color = c.textPrimary, fontSize = 21.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(2.dp))
                Text(
                    text = when {
                        isGlobal -> "Public room for all Xenon users"
                        isOnline -> "online"
                        !lastSeenText.isNullOrBlank() -> lastSeenText
                        else -> "@${dmUser?.username.orEmpty()}"
                    },
                    color = if (isOnline) c.accent else c.textMuted,
                    fontSize = 14.sp
                )
                if (!isGlobal && !dmUser?.bio.isNullOrBlank()) {
                    Spacer(Modifier.height(8.dp))
                    Text(dmUser?.bio.orEmpty(), color = c.textSecondary, fontSize = 13.sp)
                }
                Spacer(Modifier.height(16.dp))
                // WhatsApp Screenshot 3 horizontal rounded-pill quick actions
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally)
                ) {
                    ContactInfoPill(
                        icon = if (isMuted) Icons.Filled.NotificationsOff else Icons.Filled.Notifications,
                        label = if (isMuted) "Unmute" else "Mute",
                        tint = if (isMuted) c.accent else c.accent,
                        onClick = { onToggleMute() }
                    )
                    ContactInfoPill(
                        icon = Icons.Filled.DeleteSweep,
                        label = "Clear",
                        tint = c.accent,
                        onClick = { onClearChat(); onDismiss() }
                    )
                    if (!isGlobal) {
                        ContactInfoPill(
                            icon = Icons.Filled.Block,
                            label = if (isBlocked) "Unblock" else "Block",
                            tint = c.danger,
                            onClick = { onToggleBlock() }
                        )
                    }
                }
            }
            if (recentMedia.isNotEmpty()) {
                Text(
                    "RECENT MEDIA (${recentMedia.size})",
                    color = c.textMuted,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp)
                )
                LazyVerticalGrid(
                    columns = GridCells.Fixed(3),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.fillMaxWidth().heightIn(max = 180.dp).padding(horizontal = 20.dp)
                ) {
                    items(recentMedia, key = { it.id }) { m ->
                        val url = m.mediaUrl.orEmpty()
                        val isVid = m.mediaType?.startsWith("video/") == true
                        AsyncImage(
                            model = url,
                            contentDescription = "Media",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .height(72.dp)
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(6.dp))
                                .background(c.bgInput)
                                .clickable { onOpenMedia(MediaViewerPayload(url, isVid)) }
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
            }
            HorizontalDivider(color = c.border, thickness = 1.dp)
            SheetRow("Starred messages ($starredCount)", Icons.Filled.Star) { onDismiss() }
            SheetRow(if (isMuted) "Unmute notifications" else "Mute notifications", Icons.AutoMirrored.Filled.VolumeOff) { onToggleMute(); onDismiss() }
            if (!isGlobal) {
                SheetRow(if (isBlocked) "Unblock contact" else "Block contact", Icons.Filled.Block, tint = c.danger) { onToggleBlock(); onDismiss() }
            }
            SheetRow("Clear chat", Icons.Filled.DeleteSweep, tint = c.danger) { onClearChat(); onDismiss() }
        }
    }
}

@Composable
fun CreateStatusDialog(
    onPublishText: (String, String) -> Unit,
    onPickPhoto: (Uri, String) -> Unit,
    onDismiss: () -> Unit
) {
    val c = LocalXenonColors.current
    var text by remember { mutableStateOf("") }
    var selectedColorIdx by remember { mutableIntStateOf(0) }
    val photoLauncher = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            onPickPhoto(uri, text)
            onDismiss()
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = c.bgHeader,
        title = { Text("New Status Update", color = c.textPrimary, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(110.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(StatusThemeColors[selectedColorIdx]))
                        .padding(14.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = text.ifBlank { "Type your status..." },
                        color = Color.White.copy(alpha = if (text.isBlank()) 0.7f else 1f),
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 4,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it.take(180) },
                    placeholder = { Text("What's on your mind?", color = c.textMuted) },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = c.accent,
                        unfocusedBorderColor = c.border,
                        focusedTextColor = c.textPrimary,
                        unfocusedTextColor = c.textPrimary
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    StatusThemeColors.forEachIndexed { idx, col ->
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(Color(col))
                                .border(
                                    width = if (idx == selectedColorIdx) 2.5.dp else 1.dp,
                                    color = if (idx == selectedColorIdx) Color.White else c.border,
                                    shape = CircleShape
                                )
                                .clickable { selectedColorIdx = idx }
                        )
                    }
                }
                TextButton(onClick = { photoLauncher.launch("image/*") }) {
                    Icon(Icons.Filled.Image, contentDescription = null, tint = c.accent, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Or upload a photo status", color = c.accent)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (text.isNotBlank()) {
                        val hex = String.format("#%06X", (0xFFFFFF and StatusThemeColors[selectedColorIdx].toInt()))
                        onPublishText(text, hex)
                        onDismiss()
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = c.accent)
            ) { Text("Publish", color = Color.White) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = c.textMuted) }
        }
    )
}

@Composable
fun StatusViewerDialog(
    profile: UserProfile,
    onReply: ((String) -> Unit)? = null,
    onDismiss: () -> Unit
) {
    var progress by remember { mutableFloatStateOf(0f) }
    var replyText by remember { mutableStateOf("") }
    var paused by remember { mutableStateOf(false) }
    LaunchedEffect(profile.id, paused) {
        if (paused) return@LaunchedEffect
        val start = System.currentTimeMillis() - (progress * 6000f).toLong()
        while (progress < 1f) {
            progress = ((System.currentTimeMillis() - start) / 6000f).coerceIn(0f, 1f)
            delay(40)
        }
        onDismiss()
    }
    val bgColor = remember(profile.noteSongTitle) {
        try {
            if (!profile.noteSongTitle.isNullOrBlank() && profile.noteSongTitle.startsWith("#")) {
                Color(android.graphics.Color.parseColor(profile.noteSongTitle))
            } else {
                Color(0xFF005C4B)
            }
        } catch (_: Exception) {
            Color(0xFF005C4B)
        }
    }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(if (profile.noteSongTitle == "STATUS_IMAGE") Color.Black else bgColor)
                .clickable { paused = !paused }
        ) {
            if (profile.noteSongTitle == "STATUS_IMAGE" && !profile.noteSongUrl.isNullOrBlank()) {
                AsyncImage(
                    model = profile.noteSongUrl,
                    contentDescription = "Status photo",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize()
                )
            }
            if (!profile.noteText.isNullOrBlank()) {
                Box(
                    modifier = Modifier
                        .align(if (profile.noteSongTitle == "STATUS_IMAGE") Alignment.BottomCenter else Alignment.Center)
                        .padding(horizontal = 28.dp, vertical = 88.dp)
                ) {
                    Text(
                        text = profile.noteText,
                        color = Color.White,
                        fontSize = if (profile.noteSongTitle == "STATUS_IMAGE") 16.sp else 24.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(110.dp)
                    .background(
                        androidx.compose.ui.graphics.Brush.verticalGradient(
                            colors = listOf(Color(0xAA000000), Color.Transparent)
                        )
                    )
            )
            Column(modifier = Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 12.dp, vertical = 10.dp)) {
                LinearProgressIndicator(
                    progress = { progress },
                    color = Color.White,
                    trackColor = Color.White.copy(alpha = 0.35f),
                    modifier = Modifier.fillMaxWidth().height(2.5.dp).clip(RoundedCornerShape(2.dp))
                )
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    UserAvatar(avatarUrl = profile.avatarUrl, size = 36.dp)
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(profile.realName, color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                        Text(if (paused) "Paused · Tap to resume" else "@${profile.username}", color = Color.White.copy(alpha = 0.78f), fontSize = 11.5.sp)
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Filled.Close, contentDescription = "Close", tint = Color.White)
                    }
                }
            }
            if (onReply != null) {
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .imePadding()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = replyText,
                        onValueChange = {
                            replyText = it
                            if (!paused) paused = true
                        },
                        placeholder = { Text("Reply to status...", color = Color.White.copy(alpha = 0.7f), fontSize = 13.5.sp) },
                        singleLine = true,
                        shape = RoundedCornerShape(999.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            focusedBorderColor = Color.White.copy(alpha = 0.85f),
                            unfocusedBorderColor = Color.White.copy(alpha = 0.45f),
                            focusedContainerColor = Color(0x55000000),
                            unfocusedContainerColor = Color(0x44000000)
                        ),
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        onClick = {
                            if (replyText.isNotBlank()) {
                                onReply(replyText.trim())
                                onDismiss()
                            }
                        },
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF21C063))
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send reply", tint = Color.White, modifier = Modifier.size(18.dp))
                    }
                }
            }
        }
    }
}

@Composable
fun MediaViewerDialog(payload: MediaViewerPayload, onDismiss: () -> Unit) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xE8000000))
                .clickable(onClick = onDismiss),
            contentAlignment = Alignment.Center
        ) {
            if (payload.isVideo) {
                AndroidView(
                    factory = { ctx ->
                        VideoView(ctx).apply {
                            setVideoURI(Uri.parse(payload.url))
                            setMediaController(MediaController(ctx).also { it.setAnchorView(this) })
                            setOnPreparedListener { start() }
                        }
                    },
                    modifier = Modifier.fillMaxWidth().heightIn(max = 520.dp)
                )
            } else {
                AsyncImage(
                    model = payload.url,
                    contentDescription = "Full media",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize().padding(12.dp)
                )
            }
            IconButton(
                onClick = onDismiss,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .statusBarsPadding()
                    .padding(14.dp)
                    .clip(CircleShape)
                    .background(Color(0xAA202C33))
            ) {
                Icon(Icons.Filled.Close, contentDescription = "Close viewer", tint = Color.White)
            }
        }
    }
}

@Composable
fun CallOverlayDialog(call: ActiveCall, onEnd: () -> Unit) {
    val c = LocalXenonColors.current
    val pulse by rememberInfiniteTransition(label = "call_pulse").animateFloat(
        initialValue = 1f,
        targetValue = 1.07f,
        animationSpec = infiniteRepeatable(tween(750), RepeatMode.Reverse),
        label = "scale"
    )
    Dialog(onDismissRequest = onEnd, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(
            modifier = Modifier.fillMaxSize().background(Color(0xF50B141A)),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "End-to-end encrypted · ${if (call.isVideo) "Video Call" else "Voice Call"}",
                    color = c.accent,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(Modifier.height(8.dp))
                Text(call.displayName, color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(6.dp))
                Text("Calling...", color = c.textMuted, fontSize = 14.sp)
                Spacer(Modifier.height(36.dp))
                Box(
                    modifier = Modifier
                        .size(136.dp)
                        .scale(pulse)
                        .border(2.5.dp, c.accent, CircleShape)
                        .padding(4.dp)
                ) {
                    UserAvatar(avatarUrl = call.avatarUrl, size = 128.dp, isGlobal = call.chatId == "global")
                }
                Spacer(Modifier.height(48.dp))
                IconButton(
                    onClick = onEnd,
                    modifier = Modifier
                        .size(62.dp)
                        .clip(CircleShape)
                        .background(c.danger)
                ) {
                    Icon(Icons.Filled.CallEnd, contentDescription = "End call", tint = Color.White, modifier = Modifier.size(28.dp))
                }
            }
        }
    }
}

@Composable
fun UpdatesDialog(
    updateState: UpdateState,
    onCheckAgain: () -> Unit,
    onDownload: (UpdateInfo) -> Unit,
    onInstall: () -> Unit,
    onDismiss: () -> Unit
) {
    val c = LocalXenonColors.current
    val editionLabel = if (BuildConfig.EDITION_KEY == "legacy") "Legacy Edition" else "Modern Edition"

    AlertDialog(
        onDismissRequest = {
            if (updateState !is UpdateState.Downloading) onDismiss()
        },
        shape = RoundedCornerShape(18.dp),
        containerColor = c.bgHeader,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0x2400A884)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Filled.SystemUpdate, contentDescription = null, tint = c.accent, modifier = Modifier.size(20.dp))
                }
                Column {
                    Text("App Updates", color = c.textPrimary, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                    Text("v${BuildConfig.VERSION_NAME} · $editionLabel", color = c.textMuted, fontSize = 11.5.sp)
                }
            }
        },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 380.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                when (updateState) {
                    UpdateState.Idle -> {
                        Text(
                            "Check for the latest bug fixes and improvements for $editionLabel directly inside Xenon.",
                            color = c.textSecondary,
                            fontSize = 13.5.sp
                        )
                    }
                    UpdateState.Checking -> {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.padding(vertical = 8.dp)
                        ) {
                            CircularProgressIndicator(color = c.accent, modifier = Modifier.size(22.dp), strokeWidth = 2.5.dp)
                            Text("Checking for updates...", color = c.textPrimary, fontSize = 14.sp)
                        }
                    }
                    is UpdateState.UpToDate -> {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color(0x1E00A884))
                                .border(1.dp, c.accent.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
                                .padding(12.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = c.accent, modifier = Modifier.size(22.dp))
                                Column {
                                    Text("You're up to date!", color = c.textPrimary, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                                    Text("Last checked at ${updateState.checkedAtLabel}", color = c.textMuted, fontSize = 11.5.sp)
                                }
                            }
                        }
                    }
                    is UpdateState.Available -> {
                        UpdateChangelogCard(info = updateState.info)
                    }
                    is UpdateState.Downloading -> {
                        UpdateChangelogCard(info = updateState.info)
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            val pct = updateState.progress?.let { (it * 100).toInt() }
                            val downloadedStr = AppUpdater.formatBytes(updateState.downloadedBytes).ifBlank { "0 KB" }
                            val totalStr = AppUpdater.formatBytes(updateState.totalBytes)
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(
                                    text = if (pct != null) "Downloading update... $pct%" else "Downloading update...",
                                    color = c.textPrimary,
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.Medium
                                )
                                Text(
                                    text = if (totalStr.isNotBlank()) "$downloadedStr / $totalStr" else downloadedStr,
                                    color = c.textMuted,
                                    fontSize = 11.5.sp
                                )
                            }
                            if (updateState.progress != null) {
                                LinearProgressIndicator(
                                    progress = { updateState.progress },
                                    color = c.accent,
                                    trackColor = c.bgInput,
                                    modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp))
                                )
                            } else {
                                LinearProgressIndicator(
                                    color = c.accent,
                                    trackColor = c.bgInput,
                                    modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp))
                                )
                            }
                        }
                    }
                    is UpdateState.ReadyToInstall -> {
                        UpdateChangelogCard(info = updateState.info)
                        Text(
                            "Update downloaded and verified. Tap Install Update to finish.",
                            color = c.accent,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                    is UpdateState.NeedsInstallPermission -> {
                        UpdateChangelogCard(info = updateState.info)
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color(0x22F59E0B))
                                .border(1.dp, Color(0x66F59E0B), RoundedCornerShape(10.dp))
                                .padding(10.dp)
                        ) {
                            Text(
                                "One-time setup: allow \"Install unknown apps\" for Xenon in Settings, then return here and tap Install Update.",
                                color = c.textPrimary,
                                fontSize = 12.sp
                            )
                        }
                    }
                    is UpdateState.Error -> {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color(0x22EF4444))
                                .border(1.dp, c.danger.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
                                .padding(10.dp)
                        ) {
                            Text(updateState.message, color = c.danger, fontSize = 12.5.sp)
                        }
                    }
                }

                Text(
                    "Updating keeps your login, chats, and settings intact.",
                    color = c.textMuted,
                    fontSize = 11.sp
                )
            }
        },
        confirmButton = {
            when (updateState) {
                is UpdateState.Available -> {
                    Button(
                        onClick = { onDownload(updateState.info) },
                        colors = ButtonDefaults.buttonColors(containerColor = c.accent)
                    ) { Text("Update Now", color = Color.White) }
                }
                is UpdateState.ReadyToInstall -> {
                    Button(
                        onClick = onInstall,
                        colors = ButtonDefaults.buttonColors(containerColor = c.accent)
                    ) { Text("Install Update", color = Color.White) }
                }
                is UpdateState.NeedsInstallPermission -> {
                    Button(
                        onClick = onInstall,
                        colors = ButtonDefaults.buttonColors(containerColor = c.accent)
                    ) { Text("Allow & Install", color = Color.White) }
                }
                is UpdateState.Error -> {
                    if (updateState.retryInfo != null) {
                        Button(
                            onClick = { onDownload(updateState.retryInfo) },
                            colors = ButtonDefaults.buttonColors(containerColor = c.accent)
                        ) { Text("Retry Download", color = Color.White) }
                    } else {
                        Button(
                            onClick = onCheckAgain,
                            colors = ButtonDefaults.buttonColors(containerColor = c.accent)
                        ) { Text("Try Again", color = Color.White) }
                    }
                }
                UpdateState.Checking, is UpdateState.Downloading -> {}
                UpdateState.Idle, is UpdateState.UpToDate -> {
                    Button(
                        onClick = onCheckAgain,
                        colors = ButtonDefaults.buttonColors(containerColor = c.accent)
                    ) { Text("Check Again", color = Color.White) }
                }
            }
        },
        dismissButton = {
            if (updateState !is UpdateState.Downloading) {
                TextButton(onClick = onDismiss) {
                    Text(if (updateState.hasActionableUpdate) "Later" else "Close", color = c.textMuted)
                }
            }
        }
    )
}

@Composable
private fun UpdateChangelogCard(info: UpdateInfo) {
    val c = LocalXenonColors.current
    val metaParts = buildList {
        if (info.publishedAt.isNotBlank()) add(info.publishedAt)
        val sz = AppUpdater.formatBytes(info.sizeBytes)
        if (sz.isNotBlank()) add(sz)
    }.joinToString(" · ")

    Column(
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(c.bgInput)
            .border(1.dp, c.border, RoundedCornerShape(10.dp))
            .padding(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "New: v${info.versionName}",
                color = c.accent,
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp
            )
            if (metaParts.isNotBlank()) {
                Text(metaParts, color = c.textMuted, fontSize = 11.sp)
            }
        }
        Text(
            text = info.notes,
            color = c.textPrimary,
            fontSize = 12.5.sp,
            lineHeight = 18.sp
        )
    }
}

@Composable
fun AccountCredentialsDialog(
    currentUsername: String,
    onSave: (String, String, (Boolean, String) -> Unit) -> Unit,
    onDismiss: () -> Unit
) {
    val c = LocalXenonColors.current
    var newUsername by remember(currentUsername) { mutableStateOf(currentUsername) }
    var newPassword by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }
    var isSaving by remember { mutableStateOf(false) }
    var errorText by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = { if (!isSaving) onDismiss() },
        shape = RoundedCornerShape(18.dp),
        containerColor = c.bgHeader,
        title = {
            Text(
                "Username & Password",
                color = c.textPrimary,
                fontWeight = FontWeight.SemiBold,
                fontSize = 18.sp
            )
        },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
            ) {
                Text(
                    "Change either your username, your password, or both. Changes sync to your account so you can log in on any other device.",
                    color = c.textMuted,
                    fontSize = 12.sp,
                    lineHeight = 17.sp
                )
                OutlinedTextField(
                    value = newUsername,
                    onValueChange = { raw ->
                        newUsername = raw.filter { it.isLetterOrDigit() || it == '_' || it == '@' }
                            .removePrefix("@")
                            .take(20)
                        errorText = null
                    },
                    label = { Text("Username", color = c.textMuted) },
                    placeholder = { Text(currentUsername, color = c.textMuted) },
                    singleLine = true,
                    enabled = !isSaving,
                    shape = RoundedCornerShape(10.dp),
                    leadingIcon = { Icon(Icons.Filled.AlternateEmail, contentDescription = null, tint = c.accent, modifier = Modifier.size(18.dp)) },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = c.accent,
                        unfocusedBorderColor = c.border,
                        focusedTextColor = c.textPrimary,
                        unfocusedTextColor = c.textPrimary
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = newPassword,
                    onValueChange = { newPassword = it; errorText = null },
                    label = { Text("New Password (optional)", color = c.textMuted) },
                    placeholder = { Text("Leave blank to keep current", color = c.textMuted) },
                    singleLine = true,
                    enabled = !isSaving,
                    shape = RoundedCornerShape(10.dp),
                    leadingIcon = { Icon(Icons.Filled.Lock, contentDescription = null, tint = c.accent, modifier = Modifier.size(18.dp)) },
                    trailingIcon = {
                        IconButton(onClick = { showPassword = !showPassword }) {
                            Icon(
                                if (showPassword) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                contentDescription = "Toggle password visibility",
                                tint = c.textMuted,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    },
                    visualTransformation = if (showPassword) androidx.compose.ui.text.input.VisualTransformation.None else androidx.compose.ui.text.input.PasswordVisualTransformation(),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = c.accent,
                        unfocusedBorderColor = c.border,
                        focusedTextColor = c.textPrimary,
                        unfocusedTextColor = c.textPrimary
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
                if (newPassword.isNotBlank()) {
                    OutlinedTextField(
                        value = confirmPassword,
                        onValueChange = { confirmPassword = it; errorText = null },
                        label = { Text("Confirm New Password", color = c.textMuted) },
                        singleLine = true,
                        enabled = !isSaving,
                        shape = RoundedCornerShape(10.dp),
                        visualTransformation = if (showPassword) androidx.compose.ui.text.input.VisualTransformation.None else androidx.compose.ui.text.input.PasswordVisualTransformation(),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = c.accent,
                            unfocusedBorderColor = c.border,
                            focusedTextColor = c.textPrimary,
                            unfocusedTextColor = c.textPrimary
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                if (!errorText.isNullOrBlank()) {
                    Text(
                        text = errorText.orEmpty(),
                        color = c.danger,
                        fontSize = 12.sp,
                        lineHeight = 16.sp
                    )
                }
            }
        },
        confirmButton = {
            Button(
                enabled = !isSaving,
                onClick = {
                    if (newPassword.isNotBlank() && newPassword != confirmPassword) {
                        errorText = "Passwords do not match."
                        return@Button
                    }
                    isSaving = true
                    errorText = null
                    onSave(newUsername, newPassword) { ok, message ->
                        isSaving = false
                        if (ok) onDismiss() else errorText = message
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = c.accent)
            ) {
                if (isSaving) {
                    CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(16.dp))
                } else {
                    Text("Save Changes", color = Color.White)
                }
            }
        },
        dismissButton = {
            TextButton(enabled = !isSaving, onClick = onDismiss) {
                Text("Cancel", color = c.textMuted)
            }
        }
    )
}

@Composable
fun AppLockScreen(
    onUnlock: (String) -> Boolean
) {
    val c = LocalXenonColors.current
    var pin by remember { mutableStateOf("") }
    var wrong by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(c.bgApp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier.padding(32.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .clip(CircleShape)
                    .background(c.accent.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Filled.Lock, contentDescription = null, tint = c.accent, modifier = Modifier.size(32.dp))
            }
            Text("Xenon Locked", color = c.textPrimary, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            Text("Enter your PIN to continue", color = c.textMuted, fontSize = 13.sp)
            OutlinedTextField(
                value = pin,
                onValueChange = {
                    pin = it.filter { ch -> ch.isDigit() }.take(6)
                    wrong = false
                },
                placeholder = { Text("PIN", color = c.textMuted) },
                singleLine = true,
                isError = wrong,
                visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation(),
                modifier = Modifier.width(200.dp)
            )
            if (wrong) {
                Text("Incorrect PIN. Try again.", color = c.danger, fontSize = 12.sp)
            }
            Button(
                onClick = {
                    if (!onUnlock(pin)) {
                        wrong = true
                        pin = ""
                    }
                },
                enabled = pin.length >= 4,
                colors = ButtonDefaults.buttonColors(containerColor = c.accent),
                shape = RoundedCornerShape(999.dp),
                modifier = Modifier.width(200.dp)
            ) {
                Text("Unlock", color = Color.White, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}


