package app.xenon.android

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import app.xenon.android.data.MessageItem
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

            var actionTargetMsg by remember { mutableStateOf<MessageItem?>(null) }
            var editingMsg by remember { mutableStateOf<MessageItem?>(null) }
            var forwardingMsg by remember { mutableStateOf<MessageItem?>(null) }
            var showPollDialog by remember { mutableStateOf(false) }
            var showSettingsDialog by remember { mutableStateOf(false) }
            var showAdminDialog by remember { mutableStateOf(false) }
            var showInfoSheet by remember { mutableStateOf(false) }
            var showCreateStatusDialog by remember { mutableStateOf(false) }
            var viewingStatusProfile by remember { mutableStateOf<UserProfile?>(null) }

            XenonTheme(darkTheme = state.isDarkMode) {
                Box(modifier = Modifier.fillMaxSize()) {
                    if (!state.isAuthenticated) {
                        LoginScreen(
                            isLoading = state.isLoading,
                            errorMessage = state.authError,
                            onGoogleSignIn = { viewModel.startGoogleSignIn(context) }
                        )
                    } else {
                        val activeChatId = state.activeChatId
                        if (activeChatId == null) {
                            MainScreen(
                                state = state,
                                onSelectTab = viewModel::selectTab,
                                onSelectFilter = viewModel::selectFilter,
                                onSearchChange = viewModel::setSearchQuery,
                                onOpenChat = viewModel::openChat,
                                onToggleTheme = viewModel::toggleDarkMode,
                                onToggleHideStatus = viewModel::toggleHideStatus,
                                onOpenSettings = { showSettingsDialog = true },
                                onOpenAdmin = { showAdminDialog = true },
                                onOpenCreateStatus = { showCreateStatusDialog = true },
                                onViewStatus = { viewingStatusProfile = it },
                                onClearStatus = viewModel::clearStatus
                            )
                        } else {
                            ChatScreen(
                                state = state,
                                chatId = activeChatId,
                                onBack = viewModel::closeChat,
                                onSendMessage = viewModel::sendTextMessage,
                                onTyping = viewModel::notifyTyping,
                                onOpenInfo = { showInfoSheet = true },
                                onStartCall = viewModel::startCall,
                                onToggleSearch = viewModel::toggleInChatSearch,
                                onSearchQueryChange = viewModel::setInChatSearchQuery,
                                onTogglePin = { viewModel.togglePinned(activeChatId) },
                                onToggleMute = { viewModel.toggleMuted(activeChatId) },
                                onToggleArchive = { viewModel.toggleArchived(activeChatId) },
                                onToggleBlock = { viewModel.toggleBlocked(activeChatId) },
                                onClearChat = { viewModel.clearChat(activeChatId) },
                                onClearReply = { viewModel.setReplyTo(null) },
                                onMessageLongPress = { actionTargetMsg = it },
                                onToggleReaction = viewModel::toggleReaction,
                                onOpenPollDialog = { showPollDialog = true },
                                onOpenMediaViewer = { viewModel.setMediaViewer(it) },
                                onUploadUri = { uri, kind, name -> viewModel.uploadAndSendUri(context, uri, kind, name) },
                                onUploadVoiceBytes = { bytes -> viewModel.uploadAndSendBytes(bytes, "audio/mp4", "m4a", "Voice message") },
                                onLoadGifs = viewModel::loadGifs,
                                onSendGif = viewModel::sendGif,
                                onToast = viewModel::showToast
                            )
                        }

                        // Active overlays & dialogs
                        actionTargetMsg?.let { msg ->
                            MessageActionsSheet(
                                message = msg,
                                isMine = msg.senderId == state.currentUser?.id,
                                isStarred = msg.id in state.chatPrefs.starred,
                                onReact = { emoji -> viewModel.toggleReaction(msg.id, emoji) },
                                onReply = { viewModel.setReplyTo(msg) },
                                onForward = { forwardingMsg = msg },
                                onToggleStar = { viewModel.toggleStarred(msg.id) },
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
                                onSetDarkMode = viewModel::setDarkMode,
                                onSave = viewModel::updateProfileInfo,
                                onPickPhoto = { uri -> viewModel.updateProfilePhoto(context, uri) },
                                onLogout = viewModel::signOut,
                                onDismiss = { showSettingsDialog = false }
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
                            StatusViewerDialog(profile = prof, onDismiss = { viewingStatusProfile = null })
                        }

                        state.mediaViewer?.let { payload ->
                            MediaViewerDialog(payload = payload, onDismiss = { viewModel.setMediaViewer(null) })
                        }

                        state.activeCall?.let { call ->
                            CallOverlayDialog(call = call, onEnd = viewModel::endCall)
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

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIntent(intent)
    }

    private fun handleIntent(intent: Intent?) {
        val uri = intent?.data ?: return
        viewModel.handleOAuthRedirect(uri)
    }
}
