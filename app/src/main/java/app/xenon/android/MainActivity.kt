package app.xenon.android

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import app.xenon.android.data.MessageItem
import app.xenon.android.data.NotificationHelper
import app.xenon.android.data.PendingShare
import app.xenon.android.data.UserProfile
import app.xenon.android.ui.components.*
import app.xenon.android.ui.screens.ChatScreen
import app.xenon.android.ui.screens.LoginScreen
import app.xenon.android.ui.screens.MainScreen
import app.xenon.android.ui.theme.XenonTheme

class MainActivity : ComponentActivity() {
    private val viewModel: XenonViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handleIntent(intent)
        setContent {
            val state by viewModel.state.collectAsState()
            val context = LocalContext.current

            val notifPermLauncher = rememberLauncherForActivityResult(
                ActivityResultContracts.RequestPermission()
            ) { }

            LaunchedEffect(state.isAuthenticated) {
                if (state.isAuthenticated && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    val granted = ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.POST_NOTIFICATIONS
                    ) == PackageManager.PERMISSION_GRANTED
                    if (!granted && state.notificationsEnabled) {
                        notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }
                }
            }

            var actionTargetMsg by remember { mutableStateOf<MessageItem?>(null) }
            var editingMsg by remember { mutableStateOf<MessageItem?>(null) }
            var forwardingMsg by remember { mutableStateOf<MessageItem?>(null) }
            var showPollDialog by remember { mutableStateOf(false) }
            var showSettingsDialog by remember { mutableStateOf(false) }
            var showUpdatesDialog by remember { mutableStateOf(false) }
            var showAccountDialog by remember { mutableStateOf(false) }
            var showNewChatDialog by remember { mutableStateOf(false) }
            var showAdminDialog by remember { mutableStateOf(false) }
            var showInfoSheet by remember { mutableStateOf(false) }
            var showCreateStatusDialog by remember { mutableStateOf(false) }
            var viewingStatusProfile by remember { mutableStateOf<UserProfile?>(null) }

            XenonTheme(darkTheme = state.isDarkMode, bubbleTheme = state.bubbleTheme) {
                if (state.isAuthenticated && state.isAppLocked) {
                    AppLockScreen(onUnlock = viewModel::unlockApp)
                    return@XenonTheme
                }
                Box(modifier = Modifier.fillMaxSize()) {
                    androidx.compose.animation.AnimatedContent(
                        targetState = Pair(state.isAuthenticated, state.activeChatId),
                        transitionSpec = {
                            val (fromAuth, fromChat) = initialState
                            val (toAuth, toChat) = targetState
                            when {
                                !fromAuth && toAuth -> {
                                    (androidx.compose.animation.fadeIn(androidx.compose.animation.core.tween(260)) +
                                        androidx.compose.animation.scaleIn(androidx.compose.animation.core.tween(260), initialScale = 0.97f)) togetherWith
                                        androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(180))
                                }
                                fromAuth && toAuth && fromChat == null && toChat != null -> {
                                    (androidx.compose.animation.slideInHorizontally(
                                        androidx.compose.animation.core.tween(260, easing = androidx.compose.animation.core.FastOutSlowInEasing)
                                    ) { it } +
                                        androidx.compose.animation.fadeIn(androidx.compose.animation.core.tween(220))) togetherWith
                                        (androidx.compose.animation.slideOutHorizontally(
                                            androidx.compose.animation.core.tween(260, easing = androidx.compose.animation.core.FastOutSlowInEasing)
                                        ) { -it / 4 } +
                                            androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(190)))
                                }
                                fromAuth && toAuth && fromChat != null && toChat == null -> {
                                    (androidx.compose.animation.slideInHorizontally(
                                        androidx.compose.animation.core.tween(240, easing = androidx.compose.animation.core.FastOutSlowInEasing)
                                    ) { -it / 4 } +
                                        androidx.compose.animation.fadeIn(androidx.compose.animation.core.tween(210))) togetherWith
                                        (androidx.compose.animation.slideOutHorizontally(
                                            androidx.compose.animation.core.tween(240, easing = androidx.compose.animation.core.FastOutSlowInEasing)
                                        ) { it } +
                                            androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(180)))
                                }
                                else -> {
                                    androidx.compose.animation.fadeIn(androidx.compose.animation.core.tween(200)) togetherWith
                                        androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(180))
                                }
                            }
                        },
                        label = "rootNav"
                    ) { (isAuth, activeChatId) ->
                        if (!isAuth) {
                            LoginScreen(
                                isLoading = state.isLoading,
                                isAuthenticating = state.isAuthenticating,
                                initialUsername = state.lastUsername,
                                errorMessage = state.authError,
                                onClearError = viewModel::clearAuthError,
                                onContinue = viewModel::signInOrCreate
                            )
                        } else if (activeChatId == null) {
                            MainScreen(
                                state = state,
                                onSelectTab = viewModel::selectTab,
                                onSelectFilter = viewModel::selectFilter,
                                onSearchChange = viewModel::setSearchQuery,
                                onOpenChat = viewModel::openChat,
                                onOpenNewChat = { showNewChatDialog = true },
                                onToggleTheme = viewModel::toggleDarkMode,
                                onToggleHideStatus = viewModel::toggleHideStatus,
                                onOpenSettings = { showSettingsDialog = true },
                                onOpenAdmin = { showAdminDialog = true },
                                onOpenCreateStatus = { showCreateStatusDialog = true },
                                onViewStatus = { viewingStatusProfile = it },
                                onClearStatus = viewModel::clearStatus,
                                onCheckUpdates = { viewModel.checkForUpdates(manual = true) },
                                onDownloadUpdate = { info -> viewModel.downloadAndInstallUpdate(context, info) },
                                onInstallUpdate = { viewModel.installReadyUpdate(context) }
                            )
                        } else {
                            ChatScreen(
                                state = state,
                                chatId = activeChatId,
                                onBack = viewModel::closeChat,
                                onSendMessage = viewModel::sendTextMessage,
                                onTyping = viewModel::notifyTyping,
                                onOpenInfo = { showInfoSheet = true },
                                onToggleSearch = viewModel::toggleInChatSearch,
                                onSearchQueryChange = viewModel::setInChatSearchQuery,
                                onTogglePin = { viewModel.togglePinned(activeChatId) },
                                onToggleMute = { viewModel.toggleMuted(activeChatId) },
                                onSetMuteDuration = { dur -> viewModel.setMuteDuration(activeChatId, dur) },
                                onSetDisappearingTimer = { timer -> viewModel.setDisappearingTimer(activeChatId, timer) },
                                onToggleArchive = { viewModel.toggleArchived(activeChatId) },
                                onToggleBlock = { viewModel.toggleBlocked(activeChatId) },
                                onReportUser = { viewModel.reportUser(activeChatId) },
                                onClearChat = { viewModel.clearChat(activeChatId) },
                                onExportChat = { asJson -> viewModel.exportChatTranscript(context, activeChatId, asJson) },
                                onUnpinMessage = { viewModel.unpinMessage(activeChatId) },
                                onSetReply = viewModel::setReplyTo,
                                onClearReply = { viewModel.setReplyTo(null) },
                                onMessageLongPress = { actionTargetMsg = it },
                                onToggleReaction = viewModel::toggleReaction,
                                onOpenPollDialog = { showPollDialog = true },
                                onOpenMediaViewer = { viewModel.setMediaViewer(it) },
                                onUploadUri = { uri, kind, name, caption, rot ->
                                    viewModel.uploadAndSendUri(context, uri, kind, name, caption, rot)
                                },
                                onUploadVoiceBytes = { bytes -> viewModel.uploadAndSendBytes(bytes, "audio/mp4", "m4a", "Voice message") },
                                onLoadGifs = viewModel::loadGifs,
                                onSendGif = viewModel::sendGif,
                                onLoadDraft = viewModel::loadDraft,
                                onSaveDraft = viewModel::saveDraft,
                                onRetrySync = viewModel::refreshData,
                                onShowHiddenMessages = { viewModel.resetClearedForChat(activeChatId) },
                                onToast = viewModel::showToast
                            )
                        }
                    }

                    if (state.isAuthenticated) {
                        val activeChatId = state.activeChatId

                        // Share target picker (when sharing text or image into Xenon)
                        state.pendingShare?.let { share ->
                            ShareTargetDialog(
                                profiles = state.profiles,
                                currentUserId = state.currentUser?.id.orEmpty(),
                                share = share,
                                onSelect = { target -> viewModel.consumePendingShareIntoChat(context, target) },
                                onDismiss = { viewModel.setPendingShare(null) }
                            )
                        }

                        actionTargetMsg?.let { msg ->
                            val currentChat = activeChatId ?: "global"
                            MessageActionsSheet(
                                message = msg,
                                isMine = msg.senderId == state.currentUser?.id,
                                isStarred = msg.id in state.chatPrefs.starred,
                                isPinnedInChat = state.chatPrefs.pinnedMessages[currentChat] == msg.id,
                                onReact = { emoji -> viewModel.toggleReaction(msg.id, emoji) },
                                onReply = { viewModel.setReplyTo(msg) },
                                onForward = { forwardingMsg = msg },
                                onToggleStar = { viewModel.toggleStarred(msg.id) },
                                onTogglePinInChat = { viewModel.togglePinnedMessage(currentChat, msg.id) },
                                onEdit = { editingMsg = msg },
                                onDelete = { viewModel.deleteMessage(msg.id) },
                                onCopied = { viewModel.showToast("Copied to clipboard") },
                                onDismiss = { actionTargetMsg = null }
                            )
                        }

                        editingMsg?.let { msg ->
                            EditMessageDialog(
                                message = msg,
                                onSave = { updated -> viewModel.editMessage(msg.id, updated) },
                                onDismiss = { editingMsg = null }
                            )
                        }

                        forwardingMsg?.let { msg ->
                            val meId = state.currentUser?.id.orEmpty()
                            ForwardDialog(
                                profiles = state.profiles,
                                currentUserId = meId,
                                onSelect = { target -> viewModel.forwardMessage(msg, target) },
                                onDismiss = { forwardingMsg = null }
                            )
                        }

                        if (showPollDialog) {
                            CreatePollDialog(
                                onCreate = viewModel::createPoll,
                                onDismiss = { showPollDialog = false }
                            )
                        }

                        if (showSettingsDialog && state.currentUser != null) {
                            ProfileSettingsDialog(
                                user = state.currentUser!!,
                                isDarkMode = state.isDarkMode,
                                wallpaper = state.wallpaper,
                                customWallpaperPath = state.customWallpaperPath,
                                wallpaperDim = state.wallpaperDim,
                                bubbleTheme = state.bubbleTheme,
                                uploadQuality = state.uploadQuality,
                                readReceiptsEnabled = state.readReceiptsEnabled,
                                onlineStatusEnabled = state.onlineStatusEnabled,
                                appLockEnabled = state.appLockPin != null,
                                statusPrivacy = state.statusPrivacy,
                                fontScale = state.fontScale,
                                notificationsEnabled = state.notificationsEnabled,
                                isRealtimeConnected = state.isRealtimeConnected,
                                isUploading = state.isUploading,
                                updateState = state.updateState,
                                onSetDarkMode = viewModel::setDarkMode,
                                onSetWallpaper = viewModel::setWallpaper,
                                onPickCustomWallpaper = { uri -> viewModel.setCustomWallpaper(context, uri) },
                                onClearCustomWallpaper = viewModel::clearCustomWallpaper,
                                onSetWallpaperDim = viewModel::setWallpaperDim,
                                onSetBubbleTheme = viewModel::setBubbleTheme,
                                onSetUploadQuality = viewModel::setUploadQuality,
                                onSetReadReceipts = viewModel::setReadReceiptsEnabled,
                                onSetOnlineStatus = viewModel::setOnlineStatusEnabled,
                                onSetAppLockPin = viewModel::setAppLockPin,
                                onSetStatusPrivacy = viewModel::setStatusPrivacy,
                                onSetFontScale = viewModel::setFontScale,
                                onSetNotifications = viewModel::setNotificationsEnabled,
                                onOpenUpdates = {
                                    showSettingsDialog = false
                                    showUpdatesDialog = true
                                    if (!state.updateState.hasActionableUpdate) {
                                        viewModel.checkForUpdates(manual = true)
                                    }
                                },
                                onOpenAccount = {
                                    showSettingsDialog = false
                                    showAccountDialog = true
                                },
                                onDeleteAccount = viewModel::deleteAccountAndSignOut,
                                onSave = viewModel::updateProfileInfo,
                                onPickPhoto = { uri -> viewModel.updateProfilePhoto(context, uri) },
                                onLogout = viewModel::signOut,
                                onDismiss = { showSettingsDialog = false }
                            )
                        }

                        if (showAccountDialog && state.currentUser != null) {
                            AccountCredentialsDialog(
                                currentUsername = state.currentUser!!.username,
                                onSave = viewModel::updateAccountCredentials,
                                onDismiss = { showAccountDialog = false }
                            )
                        }

                        if (showNewChatDialog) {
                            NewChatDialog(
                                profiles = state.profiles,
                                currentUserId = state.currentUser?.id.orEmpty(),
                                onlineUserIds = state.onlineUserIds,
                                onSelect = { target -> viewModel.openChat(target) },
                                onDismiss = { showNewChatDialog = false }
                            )
                        }

                        if (showUpdatesDialog) {
                            UpdatesDialog(
                                updateState = state.updateState,
                                onCheckAgain = { viewModel.checkForUpdates(manual = true) },
                                onDownload = { info -> viewModel.downloadAndInstallUpdate(context, info) },
                                onInstall = { viewModel.installReadyUpdate(context) },
                                onDismiss = { showUpdatesDialog = false }
                            )
                        }

                        if (showAdminDialog) {
                            AdminDirectoryDialog(
                                profiles = state.profiles,
                                onlineUserIds = state.onlineUserIds,
                                onDismiss = { showAdminDialog = false }
                            )
                        }

                        if (showInfoSheet && activeChatId != null) {
                            val dmUser = if (activeChatId == "global") null else state.profiles.find { it.id == activeChatId }
                            val isOnline = dmUser != null && dmUser.id in state.onlineUserIds && !dmUser.hideStatus
                            val chatMsgs = state.messages.filter {
                                if (activeChatId == "global") it.receiverId == null
                                else (it.senderId == activeChatId && it.receiverId == state.currentUser?.id) ||
                                    (it.senderId == state.currentUser?.id && it.receiverId == activeChatId)
                            }
                            ChatInfoSheet(
                                chatId = activeChatId,
                                dmUser = dmUser,
                                isOnline = isOnline,
                                lastSeenText = state.lastSeenMap[activeChatId],
                                messages = chatMsgs,
                                isMuted = activeChatId in state.chatPrefs.muted,
                                isBlocked = activeChatId in state.chatPrefs.blocked,
                                starredCount = state.chatPrefs.starred.size,
                                onToggleMute = { viewModel.toggleMuted(activeChatId) },
                                onToggleBlock = { viewModel.toggleBlocked(activeChatId) },
                                onClearChat = { viewModel.clearChat(activeChatId) },
                                onOpenMedia = { viewModel.setMediaViewer(it) },
                                onDismiss = { showInfoSheet = false }
                            )
                        }

                        if (showCreateStatusDialog) {
                            CreateStatusDialog(
                                onPublishText = viewModel::publishTextStatus,
                                onPickPhoto = { uri, caption -> viewModel.publishPhotoStatus(context, uri, caption) },
                                onDismiss = { showCreateStatusDialog = false }
                            )
                        }

                        viewingStatusProfile?.let { prof ->
                            StatusViewerDialog(
                                profile = prof,
                                onReply = if (prof.id != state.currentUser?.id) {
                                    { text -> viewModel.replyToStatus(prof, text) }
                                } else null,
                                onDismiss = { viewingStatusProfile = null }
                            )
                        }

                        state.mediaViewer?.let { payload ->
                            MediaViewerDialog(payload = payload, onDismiss = { viewModel.setMediaViewer(null) })
                        }
                    }

                    ToastBanner(
                        message = state.toastMessage,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .navigationBarsPadding()
                            .padding(bottom = 26.dp)
                    )
                }
            }
        }
    }

    override fun onStop() {
        super.onStop()
        viewModel.lockAppIfEnabled()
    }

    override fun onResume() {
        super.onResume()
        viewModel.refreshInstallPermissionState(this)
        if (viewModel.state.value.isAuthenticated) {
            viewModel.refreshData()
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIntent(intent)
    }

    private fun handleIntent(intent: Intent?) {
        if (intent == null) return
        intent.getStringExtra(NotificationHelper.EXTRA_OPEN_CHAT_ID)?.let { chatId ->
            if (chatId.isNotBlank()) viewModel.openChat(chatId)
        }
        if (intent.action == Intent.ACTION_SEND) {
            val type = intent.type.orEmpty()
            if (type.startsWith("text/")) {
                val sharedText = intent.getStringExtra(Intent.EXTRA_TEXT)
                if (!sharedText.isNullOrBlank()) {
                    viewModel.setPendingShare(PendingShare(text = sharedText))
                }
            } else if (type.startsWith("image/")) {
                @Suppress("DEPRECATION")
                val uri: Uri? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
                } else {
                    intent.getParcelableExtra(Intent.EXTRA_STREAM)
                }
                if (uri != null) {
                    viewModel.setPendingShare(PendingShare(imageUri = uri))
                }
            }
        }
    }
}
