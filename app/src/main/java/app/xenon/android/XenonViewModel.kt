package app.xenon.android

import android.app.Application
import android.content.Context
import android.media.AudioManager
import android.media.ToneGenerator
import android.net.Uri
import android.webkit.MimeTypeMap
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import app.xenon.android.data.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class TypingEntry(val target: String, val timestampMs: Long)

data class XenonUiState(
    val isLoading: Boolean = true,
    val isAuthenticating: Boolean = false,
    val isAuthenticated: Boolean = false,
    val authError: String? = null,
    val lastUsername: String = "",
    val isDarkMode: Boolean = true,
    val currentUser: UserProfile? = null,
    val profiles: List<UserProfile> = emptyList(),
    val messages: List<MessageItem> = emptyList(),
    val activeTab: MainTab = MainTab.CHATS,
    val chatFilter: ChatFilter = ChatFilter.ALL,
    val searchQuery: String = "",
    val activeChatId: String? = null, // null = on main list screen
    val unreadCounts: Map<String, Int> = emptyMap(),
    val onlineUserIds: Set<String> = emptySet(),
    val lastSeenMap: Map<String, String> = emptyMap(),
    val typingMap: Map<String, TypingEntry> = emptyMap(),
    val chatPrefs: ChatPrefs = ChatPrefs(),
    val replyToMessage: MessageItem? = null,
    val inChatSearchOpen: Boolean = false,
    val inChatSearchQuery: String = "",
    val toastMessage: String? = null,
    val isUploading: Boolean = false,
    val activeCall: ActiveCall? = null,
    val mediaViewer: MediaViewerPayload? = null,
    val gifs: List<GiphyItem> = emptyList(),
    val isLoadingGifs: Boolean = false,
    val wallpaper: ChatWallpaper = ChatWallpaper.CLASSIC_DOTS,
    val customWallpaperPath: String? = null,
    val wallpaperDim: Float = 0.35f,
    val bubbleTheme: BubbleTheme = BubbleTheme.WHATSAPP,
    val uploadQuality: UploadQuality = UploadQuality.STANDARD,
    val readReceiptsEnabled: Boolean = true,
    val onlineStatusEnabled: Boolean = true,
    val appLockPin: String? = null,
    val isAppLocked: Boolean = false,
    val statusPrivacy: StatusPrivacy = StatusPrivacy.EVERYONE,
    val statusHiddenFrom: Set<String> = emptySet(),
    val fontScale: FontScale = FontScale.NORMAL,
    val notificationsEnabled: Boolean = true,
    val isRealtimeConnected: Boolean = false,
    val pendingShare: PendingShare? = null,
    val updateState: UpdateState = UpdateState.Idle,
    val messageSyncError: String? = null,
    val aiMessages: List<MessageItem> = emptyList(),
    val isAiThinking: Boolean = false
)

class XenonViewModel(app: Application) : AndroidViewModel(app), RealtimeCallbacks {
    private val store = PrefsStore(app)
    private val client = SupabaseClient()
    private val aiClient = XenonAiClient(client.http)
    private val realtime = SupabaseRealtime(client.http, client.baseUrl, client.apiKey, this)
    private val updater = AppUpdater(client.http)

    private val _state = MutableStateFlow(
        XenonUiState(
            isDarkMode = store.loadDarkMode(),
            wallpaper = store.loadWallpaper(),
            customWallpaperPath = store.loadCustomWallpaperPath(),
            wallpaperDim = store.loadWallpaperDim(),
            bubbleTheme = store.loadBubbleTheme(),
            uploadQuality = store.loadUploadQuality(),
            readReceiptsEnabled = store.loadReadReceiptsEnabled(),
            onlineStatusEnabled = store.loadOnlineStatusEnabled(),
            appLockPin = store.loadAppLockPin(),
            isAppLocked = store.loadAppLockPin() != null,
            statusPrivacy = store.loadStatusPrivacy(),
            statusHiddenFrom = store.loadStatusHiddenFrom(),
            fontScale = store.loadFontScale(),
            notificationsEnabled = store.loadNotificationsEnabled(),
            lastUsername = store.loadLastUsername(),
            aiMessages = store.loadAiMessages()
        )
    )
    val state: StateFlow<XenonUiState> = _state.asStateFlow()

    private var session: AuthSession? = null
    private var lastTypingSentMs = 0L
    private var realtimeStarted = false

    init {
        NotificationHelper.ensureChannel(app)
        restoreSession()
        startTypingSweeper()
        startPeriodicSync()
        checkForUpdates(manual = false)
    }

    private fun startPeriodicSync() {
        viewModelScope.launch {
            while (true) {
                delay(15_000L)
                if (_state.value.isAuthenticated) {
                    refreshData()
                }
            }
        }
    }

    private fun startTypingSweeper() {
        viewModelScope.launch {
            while (true) {
                delay(BuildConfig.TYPING_SWEEP_MS)
                val now = System.currentTimeMillis()
                _state.update { s ->
                    if (s.typingMap.isEmpty()) return@update s
                    val filtered = s.typingMap.filterValues { now - it.timestampMs < 3500L }
                    if (filtered.size == s.typingMap.size) s else s.copy(typingMap = filtered)
                }
            }
        }
    }

    private fun restoreSession() {
        viewModelScope.launch {
            val saved = store.loadSession()
            if (saved == null) {
                _state.update { it.copy(isLoading = false, isAuthenticated = false) }
                return@launch
            }
            val nowSec = System.currentTimeMillis() / 1000L
            val active = if (saved.expiresAtEpochSec - nowSec < 120) {
                client.refreshSession(saved.refreshToken).getOrNull()
            } else {
                saved
            }
            if (active == null) {
                store.clearSession()
                _state.update { it.copy(isLoading = false, isAuthenticated = false) }
                return@launch
            }
            store.saveSession(active)
            session = active
            bootstrapSignedIn(active)
        }
    }

    private suspend fun ensureFreshToken(forceRefresh: Boolean = false): String? {
        val current = session ?: return null
        val nowSec = System.currentTimeMillis() / 1000L
        if (forceRefresh || current.expiresAtEpochSec - nowSec < 90) {
            val refreshed = client.refreshSession(current.refreshToken).getOrNull()
            if (refreshed != null) {
                session = refreshed
                store.saveSession(refreshed)
                realtime.updateAccessToken(refreshed.accessToken)
                return refreshed.accessToken
            }
            return if (forceRefresh) null else current.accessToken
        }
        return current.accessToken
    }

    fun clearAuthError() {
        _state.update { it.copy(authError = null) }
    }

    fun signInOrCreate(username: String, password: String) {
        val clean = username.trim().removePrefix("@").trim()
        _state.update { it.copy(isAuthenticating = true, authError = null) }
        viewModelScope.launch {
            val result = client.signInOrCreateWithUsername(clean, password)
            result.onSuccess { auth ->
                store.saveLastUsername(clean)
                session = auth
                store.saveSession(auth)
                _state.update { it.copy(lastUsername = clean, isAuthenticating = false) }
                bootstrapSignedIn(auth)
            }.onFailure { err ->
                _state.update {
                    it.copy(
                        isAuthenticating = false,
                        isLoading = false,
                        authError = err.message ?: "Sign-in failed"
                    )
                }
            }
        }
    }

    private suspend fun bootstrapSignedIn(auth: AuthSession) {
        val profileResult = client.getOrCreateProfile(auth)
        profileResult.onSuccess { me ->
            val prefs = store.loadChatPrefs(me.id)
            _state.update {
                it.copy(
                    currentUser = me,
                    chatPrefs = prefs,
                    isAuthenticated = true,
                    isLoading = false,
                    authError = null,
                    messageSyncError = null
                )
            }
            refreshData()
            if (!realtimeStarted) {
                realtimeStarted = true
                realtime.start(auth.accessToken, me.id, me.hideStatus)
            } else {
                realtime.updateAccessToken(auth.accessToken)
            }
        }.onFailure { err ->
            _state.update { it.copy(isLoading = false, authError = err.message ?: "Failed loading profile") }
        }
    }

    fun refreshData() {
        viewModelScope.launch {
            var token = ensureFreshToken() ?: return@launch
            var msgRes = client.fetchRecentMessages(token)

            // Retry once with a forced token refresh on HTTP 401 (expired JWT)
            val errMsg = msgRes.exceptionOrNull()?.message.orEmpty()
            if (msgRes.isFailure && errMsg.contains("401")) {
                val fresh = ensureFreshToken(forceRefresh = true)
                if (fresh != null) {
                    token = fresh
                    msgRes = client.fetchRecentMessages(token)
                }
            }

            // Safety-net fallback without embedded profiles(...) join
            if (msgRes.isFailure) {
                val fallback = client.fetchRecentMessagesFallback(token)
                if (fallback.isSuccess) {
                    msgRes = fallback
                }
            }

            val profs = client.fetchAllProfiles(token).getOrNull()
            val fetchedMsgs = msgRes.getOrNull()
            val loadError = if (msgRes.isFailure) {
                msgRes.exceptionOrNull()?.message ?: "Could not load messages"
            } else null

            _state.update { s ->
                val activeProfiles = profs ?: s.profiles
                val profileMap = activeProfiles.associateBy { it.id }
                val updatedMe = profileMap[s.currentUser?.id] ?: s.currentUser

                // Merge server messages with existing realtime messages by ID so nothing gets wiped out
                val mergedMessages = if (fetchedMsgs != null) {
                    val byId = LinkedHashMap<String, MessageItem>()
                    s.messages.forEach { byId[it.id] = it }
                    fetchedMsgs.forEach { incoming ->
                        val enriched = if (incoming.senderProfile == null) {
                            profileMap[incoming.senderId]?.let { p ->
                                incoming.copy(senderProfile = EmbeddedProfile(p.realName, p.username, p.avatarUrl, p.isAdmin, p.bio))
                            } ?: incoming
                        } else incoming
                        byId[enriched.id] = enriched
                    }
                    byId.values.sortedBy { it.createdAtMs }
                } else {
                    s.messages
                }

                // Auto-heal any stale clearedAt timestamps saved in the future from earlier builds
                val maxServerMs = mergedMessages.maxOfOrNull { it.createdAtMs } ?: System.currentTimeMillis()
                val rawCleared = s.chatPrefs.clearedAt
                val healedCleared = rawCleared.mapValues { (_, ts) ->
                    if (ts > maxServerMs + 60_000L) 0L else ts
                }
                val updatedPrefs = if (healedCleared != rawCleared) {
                    val next = s.chatPrefs.copy(clearedAt = healedCleared.filterValues { it > 0L })
                    store.saveChatPrefs(updatedMe?.id, next)
                    next
                } else s.chatPrefs

                s.copy(
                    messages = mergedMessages,
                    profiles = activeProfiles,
                    currentUser = updatedMe,
                    chatPrefs = updatedPrefs,
                    messageSyncError = loadError
                )
            }
        }
    }

    fun signOut() {
        viewModelScope.launch {
            val token = session?.accessToken
            realtime.stop()
            realtimeStarted = false
            if (token != null) client.signOut(token)
            store.clearSession()
            session = null
            _state.value = XenonUiState(
                isLoading = false,
                isAuthenticated = false,
                isDarkMode = store.loadDarkMode(),
                wallpaper = store.loadWallpaper(),
                fontScale = store.loadFontScale(),
                notificationsEnabled = store.loadNotificationsEnabled(),
                lastUsername = store.loadLastUsername(),
                updateState = _state.value.updateState
            )
        }
    }

    // In-app updater
    fun checkForUpdates(manual: Boolean) {
        val current = _state.value.updateState
        if (current is UpdateState.Checking || current is UpdateState.Downloading) return
        if (!manual && (current is UpdateState.ReadyToInstall || current is UpdateState.NeedsInstallPermission)) return
        _state.update { it.copy(updateState = UpdateState.Checking) }
        viewModelScope.launch {
            val result = updater.checkForUpdate(getApplication())
            result.onSuccess { check ->
                when (check) {
                    is UpdateCheckResult.UpdateFound -> {
                        _state.update { it.copy(updateState = UpdateState.Available(check.info)) }
                    }
                    is UpdateCheckResult.AlreadyLatest -> {
                        _state.update { it.copy(updateState = UpdateState.UpToDate(check.checkedAtLabel)) }
                        if (manual) showToast("You're on the latest version!")
                    }
                }
            }.onFailure { err ->
                if (manual) {
                    _state.update {
                        it.copy(updateState = UpdateState.Error(err.message ?: "Failed to check for updates."))
                    }
                } else {
                    _state.update { it.copy(updateState = UpdateState.Idle) }
                }
            }
        }
    }

    fun downloadAndInstallUpdate(context: Context, info: UpdateInfo) {
        val current = _state.value.updateState
        if (current is UpdateState.Downloading) return
        _state.update {
            it.copy(updateState = UpdateState.Downloading(info, null, 0L, info.sizeBytes))
        }
        viewModelScope.launch {
            val result = updater.downloadUpdate(context, info) { progress, downloaded, total ->
                _state.update {
                    it.copy(updateState = UpdateState.Downloading(info, progress, downloaded, total))
                }
            }
            result.onSuccess { apkFile ->
                when (updater.launchInstaller(context, apkFile)) {
                    InstallLaunchResult.LAUNCHED -> {
                        _state.update { it.copy(updateState = UpdateState.ReadyToInstall(info, apkFile)) }
                    }
                    InstallLaunchResult.NEEDS_PERMISSION -> {
                        _state.update { it.copy(updateState = UpdateState.NeedsInstallPermission(info, apkFile)) }
                        showToast("Allow 'Install unknown apps' for Xenon, then tap Install")
                    }
                    InstallLaunchResult.FAILED -> {
                        _state.update {
                            it.copy(updateState = UpdateState.Error("Couldn't open the Android installer.", info))
                        }
                    }
                }
            }.onFailure { err ->
                _state.update {
                    it.copy(updateState = UpdateState.Error(err.message ?: "Update download failed.", info))
                }
            }
        }
    }

    fun installReadyUpdate(context: Context) {
        val (info, file) = when (val s = _state.value.updateState) {
            is UpdateState.ReadyToInstall -> s.info to s.file
            is UpdateState.NeedsInstallPermission -> s.info to s.file
            else -> return
        }
        when (updater.launchInstaller(context, file)) {
            InstallLaunchResult.LAUNCHED -> {
                _state.update { it.copy(updateState = UpdateState.ReadyToInstall(info, file)) }
            }
            InstallLaunchResult.NEEDS_PERMISSION -> {
                _state.update { it.copy(updateState = UpdateState.NeedsInstallPermission(info, file)) }
                showToast("Enable 'Allow from this source' and return to Xenon")
            }
            InstallLaunchResult.FAILED -> {
                _state.update {
                    it.copy(updateState = UpdateState.Error("Installer file missing. Please download again.", info))
                }
            }
        }
    }

    fun refreshInstallPermissionState(context: Context) {
        val s = _state.value.updateState
        if (s is UpdateState.NeedsInstallPermission && updater.canInstallPackages(context)) {
            _state.update { it.copy(updateState = UpdateState.ReadyToInstall(s.info, s.file)) }
        }
    }

    // Navigation & UI state
    fun toggleDarkMode() {
        val next = !_state.value.isDarkMode
        store.saveDarkMode(next)
        _state.update { it.copy(isDarkMode = next) }
    }

    fun setDarkMode(dark: Boolean) {
        store.saveDarkMode(dark)
        _state.update { it.copy(isDarkMode = dark) }
    }

    fun selectTab(tab: MainTab) = _state.update { it.copy(activeTab = tab) }
    fun selectFilter(filter: ChatFilter) = _state.update { it.copy(chatFilter = filter) }
    fun setSearchQuery(q: String) = _state.update { it.copy(searchQuery = q) }

    fun openChat(chatId: String) {
        _state.update { s ->
            s.copy(
                activeChatId = chatId,
                activeTab = MainTab.CHATS,
                unreadCounts = s.unreadCounts - chatId,
                replyToMessage = null,
                inChatSearchOpen = false,
                inChatSearchQuery = ""
            )
        }
        refreshData()
    }

    fun closeChat() {
        _state.update {
            it.copy(
                activeChatId = null,
                replyToMessage = null,
                inChatSearchOpen = false,
                inChatSearchQuery = ""
            )
        }
    }

    fun setReplyTo(msg: MessageItem?) = _state.update { it.copy(replyToMessage = msg) }
    fun toggleInChatSearch() = _state.update {
        it.copy(inChatSearchOpen = !it.inChatSearchOpen, inChatSearchQuery = if (it.inChatSearchOpen) "" else it.inChatSearchQuery)
    }
    fun setInChatSearchQuery(q: String) = _state.update { it.copy(inChatSearchQuery = q) }
    fun setMediaViewer(payload: MediaViewerPayload?) = _state.update { it.copy(mediaViewer = payload) }

    fun startCall(chatId: String, name: String, avatarUrl: String?, isVideo: Boolean) {
        _state.update { it.copy(activeCall = ActiveCall(chatId, name, avatarUrl, isVideo)) }
    }

    fun endCall() = _state.update { it.copy(activeCall = null) }

    fun showToast(msg: String) {
        _state.update { it.copy(toastMessage = msg) }
        viewModelScope.launch {
            delay(2300)
            _state.update { s -> if (s.toastMessage == msg) s.copy(toastMessage = null) else s }
        }
    }

    // Chat preferences (starred, pinned, muted, archived, blocked, clearedAt)
    private fun mutatePrefs(transform: (ChatPrefs) -> ChatPrefs) {
        val uid = _state.value.currentUser?.id
        _state.update { s ->
            val updated = transform(s.chatPrefs)
            store.saveChatPrefs(uid, updated)
            s.copy(chatPrefs = updated)
        }
    }

    fun toggleStarred(messageId: String) {
        val added = messageId !in _state.value.chatPrefs.starred
        mutatePrefs { p -> p.copy(starred = if (added) p.starred + messageId else p.starred - messageId) }
        showToast(if (added) "Added to Starred" else "Removed from Starred")
    }

    fun togglePinned(chatId: String) {
        val current = _state.value.chatPrefs.pinned
        val added = chatId !in current
        if (added && current.size >= 3) {
            showToast("You can pin up to 3 chats (WhatsApp limit)")
            return
        }
        mutatePrefs { p -> p.copy(pinned = if (added) p.pinned + chatId else p.pinned - chatId) }
        showToast(if (added) "Chat pinned" else "Chat unpinned")
    }

    fun toggleMuted(chatId: String) {
        val isCurrentlyMuted = _state.value.chatPrefs.isChatMuted(chatId)
        if (isCurrentlyMuted) {
            mutatePrefs { p ->
                p.copy(
                    muted = p.muted - chatId,
                    mutedUntil = p.mutedUntil - chatId
                )
            }
            showToast("Notifications unmuted")
        } else {
            setMuteDuration(chatId, MuteDuration.ALWAYS)
        }
    }

    fun setMuteDuration(chatId: String, duration: MuteDuration) {
        val until = if (duration == MuteDuration.ALWAYS) Long.MAX_VALUE
        else System.currentTimeMillis() + duration.durationMs
        mutatePrefs { p ->
            p.copy(
                muted = p.muted + chatId,
                mutedUntil = p.mutedUntil + (chatId to until)
            )
        }
        showToast("Muted for ${duration.label}")
    }

    fun setDisappearingTimer(chatId: String, timer: DisappearingTimer) {
        mutatePrefs { p ->
            val updated = if (timer == DisappearingTimer.OFF) p.disappearingMs - chatId
            else p.disappearingMs + (chatId to timer.durationMs)
            p.copy(disappearingMs = updated)
        }
        showToast(if (timer == DisappearingTimer.OFF) "Disappearing messages turned off" else "Disappearing messages: ${timer.label}")
    }

    fun toggleChatSound(chatId: String) {
        val turnOff = chatId !in _state.value.chatPrefs.noSoundChats
        mutatePrefs { p -> p.copy(noSoundChats = if (turnOff) p.noSoundChats + chatId else p.noSoundChats - chatId) }
        showToast(if (turnOff) "Chat sound muted" else "Chat sound enabled")
    }

    fun toggleChatVibrate(chatId: String) {
        val turnOff = chatId !in _state.value.chatPrefs.noVibrateChats
        mutatePrefs { p -> p.copy(noVibrateChats = if (turnOff) p.noVibrateChats + chatId else p.noVibrateChats - chatId) }
        showToast(if (turnOff) "Vibration off for this chat" else "Vibration on for this chat")
    }

    fun reportUser(chatId: String) {
        mutatePrefs { p ->
            p.copy(
                reported = p.reported + chatId,
                blocked = p.blocked + chatId
            )
        }
        showToast("User reported & blocked")
    }

    fun toggleArchived(chatId: String) {
        val added = chatId !in _state.value.chatPrefs.archived
        mutatePrefs { p -> p.copy(archived = if (added) p.archived + chatId else p.archived - chatId) }
        showToast(if (added) "Chat archived" else "Chat unarchived")
    }

    fun toggleBlocked(chatId: String) {
        val added = chatId !in _state.value.chatPrefs.blocked
        mutatePrefs { p -> p.copy(blocked = if (added) p.blocked + chatId else p.blocked - chatId) }
        showToast(if (added) "Contact blocked" else "Contact unblocked")
    }

    fun clearChat(chatId: String) {
        val meId = _state.value.currentUser?.id
        val latestServerMs = _state.value.messages
            .filter { m ->
                if (chatId == "global") m.receiverId == null
                else (m.senderId == chatId && m.receiverId == meId) || (m.senderId == meId && m.receiverId == chatId)
            }
            .maxOfOrNull { it.createdAtMs } ?: 0L
        mutatePrefs { p -> p.copy(clearedAt = p.clearedAt + (chatId to latestServerMs)) }
        showToast("Chat cleared")
    }

    fun resetClearedForChat(chatId: String) {
        mutatePrefs { p -> p.copy(clearedAt = p.clearedAt - chatId) }
        showToast("Showing all messages")
    }

    // Messaging
    fun notifyTyping() {
        val me = _state.value.currentUser ?: return
        val target = _state.value.activeChatId ?: return
        val now = System.currentTimeMillis()
        if (now - lastTypingSentMs < 1500L) return
        lastTypingSentMs = now
        realtime.sendTyping(me.id, target)
    }

    fun clearAiChat() {
        store.clearAiMessages()
        _state.update { it.copy(aiMessages = emptyList()) }
        showToast("Xenon AI chat cleared")
    }

    fun sendTextMessage(text: String) {
        val clean = text.trim()
        if (clean.isEmpty()) return
        val me = _state.value.currentUser ?: return
        val target = _state.value.activeChatId ?: return
        val replyId = _state.value.replyToMessage?.id
        _state.update { it.copy(replyToMessage = null) }
        playTone(isIncoming = false)

        // Direct Xenon AI chat (text-only, stored locally)
        if (target == XenonAiConstants.CHAT_ID) {
            val now = System.currentTimeMillis()
            val userMsg = MessageItem(
                id = "ai_u_$now",
                senderId = me.id,
                receiverId = XenonAiConstants.CHAT_ID,
                content = clean,
                createdAt = "",
                createdAtMs = now
            )
            val history = _state.value.aiMessages.takeLast(8).map {
                val role = if (it.senderId == XenonAiConstants.SENDER_ID) "model" else "user"
                role to it.content
            }
            val updatedWithUser = _state.value.aiMessages + userMsg
            store.saveAiMessages(updatedWithUser)
            _state.update { it.copy(aiMessages = updatedWithUser, isAiThinking = true) }

            viewModelScope.launch {
                val res = aiClient.ask(clean, history)
                val replyText = res.getOrElse { err ->
                    "Sorry, I couldn't reply right now: ${err.message ?: "unknown error"}"
                }
                val botNow = System.currentTimeMillis()
                val botMsg = MessageItem(
                    id = "ai_b_$botNow",
                    senderId = XenonAiConstants.SENDER_ID,
                    receiverId = me.id,
                    content = replyText,
                    createdAt = "",
                    createdAtMs = botNow,
                    senderProfile = EmbeddedProfile(XenonAiConstants.DISPLAY_NAME, XenonAiConstants.USERNAME, null, false, "Built-in AI Assistant")
                )
                val updated = _state.value.aiMessages + botMsg
                store.saveAiMessages(updated)
                _state.update { it.copy(aiMessages = updated, isAiThinking = false) }
                playTone(isIncoming = true)
            }
            return
        }

        // Normal DM chat (plus @Xenon mention auto-reply!)
        val mentionsXenon = Regex("""@xenon\b""", RegexOption.IGNORE_CASE).containsMatchIn(clean)
        viewModelScope.launch {
            val token = ensureFreshToken() ?: return@launch
            client.insertMessage(
                token = token,
                senderId = me.id,
                receiverId = if (target == "global") null else target,
                content = clean,
                replyToId = replyId
            ).onSuccess { inserted ->
                if (inserted != null) addOrIgnoreMessage(inserted)
                if (mentionsXenon) {
                    _state.update { it.copy(isAiThinking = true) }
                    val prompt = clean.replace(Regex("""@xenon\b""", RegexOption.IGNORE_CASE), "").trim().ifBlank { "Hello!" }
                    val aiRes = aiClient.ask(prompt)
                    _state.update { it.copy(isAiThinking = false) }
                    aiRes.onSuccess { aiText ->
                        val aiContent = "✦ Xenon AI: $aiText"
                        client.insertMessage(
                            token = token,
                            senderId = me.id,
                            receiverId = if (target == "global") null else target,
                            content = aiContent,
                            replyToId = inserted?.id
                        ).onSuccess { aiInserted ->
                            if (aiInserted != null) addOrIgnoreMessage(aiInserted)
                        }
                    }.onFailure { err ->
                        showToast(err.message ?: "Xenon AI failed to reply")
                    }
                }
            }.onFailure { err ->
                showToast(err.message ?: "Failed to send message")
            }
        }
    }

    fun createPoll(question: String, options: List<String>) {
        val q = question.trim()
        val cleanOpts = options.map { it.trim() }.filter { it.isNotBlank() }
        if (q.isEmpty() || cleanOpts.size < 2) return
        val arr = org.json.JSONArray()
        cleanOpts.forEach { arr.put(it) }
        val encoded = "[POLL]" + JSONObject().put("q", q).put("opts", arr).toString()
        sendTextMessage(encoded)
    }

    fun editMessage(messageId: String, newText: String) {
        val clean = newText.trim()
        if (clean.isEmpty()) return
        val finalContent = if (clean.endsWith(" (edited)")) clean else "$clean (edited)"
        viewModelScope.launch {
            val token = ensureFreshToken() ?: return@launch
            client.updateMessageContent(token, messageId, finalContent)
                .onSuccess {
                    _state.update { s ->
                        s.copy(messages = s.messages.map { if (it.id == messageId) it.copy(content = finalContent) else it })
                    }
                    showToast("Message updated")
                }
                .onFailure { showToast(it.message ?: "Edit failed") }
        }
    }

    fun deleteMessage(messageId: String) {
        viewModelScope.launch {
            val token = ensureFreshToken() ?: return@launch
            client.deleteMessage(token, messageId)
                .onSuccess {
                    _state.update { s -> s.copy(messages = s.messages.filterNot { it.id == messageId }) }
                }
                .onFailure { showToast(it.message ?: "Delete failed") }
        }
    }

    fun forwardMessage(message: MessageItem, targetChatId: String) {
        val me = _state.value.currentUser ?: return
        playTone(isIncoming = false)
        viewModelScope.launch {
            val token = ensureFreshToken() ?: return@launch
            client.insertMessage(
                token = token,
                senderId = me.id,
                receiverId = if (targetChatId == "global") null else targetChatId,
                content = message.content.ifBlank { "Forwarded message" },
                mediaUrl = message.mediaUrl,
                mediaType = message.mediaType
            ).onSuccess { inserted ->
                if (inserted != null) addOrIgnoreMessage(inserted)
                showToast("Message forwarded")
            }.onFailure { showToast(it.message ?: "Forward failed") }
        }
    }

    fun toggleReaction(messageId: String, key: String) {
        val me = _state.value.currentUser ?: return
        val msg = _state.value.messages.find { it.id == messageId } ?: return
        val already = msg.reactions[key]?.contains(me.id) == true
        val next = mutableMapOf<String, List<String>>()
        msg.reactions.forEach { (k, ids) ->
            val filtered = ids.filterNot { it == me.id }
            if (filtered.isNotEmpty()) next[k] = filtered
        }
        if (!already) {
            next[key] = (next[key] ?: emptyList()) + me.id
        }
        _state.update { s ->
            s.copy(messages = s.messages.map { if (it.id == messageId) it.copy(reactions = next) else it })
        }
        viewModelScope.launch {
            val token = ensureFreshToken() ?: return@launch
            client.updateMessageReactions(token, messageId, next)
        }
    }

    fun loadGifs(query: String) {
        viewModelScope.launch {
            _state.update { it.copy(isLoadingGifs = true) }
            val results = client.fetchGifs(query)
            _state.update { it.copy(gifs = results, isLoadingGifs = false) }
        }
    }

    fun sendGif(gif: GiphyItem) {
        val me = _state.value.currentUser ?: return
        val target = _state.value.activeChatId ?: return
        val replyId = _state.value.replyToMessage?.id
        _state.update { it.copy(replyToMessage = null) }
        playTone(isIncoming = false)
        viewModelScope.launch {
            val token = ensureFreshToken() ?: return@launch
            client.insertMessage(
                token = token,
                senderId = me.id,
                receiverId = if (target == "global") null else target,
                content = "GIF",
                replyToId = replyId,
                mediaUrl = gif.fullUrl,
                mediaType = "image/gif"
            ).onSuccess { inserted ->
                if (inserted != null) addOrIgnoreMessage(inserted)
            }
        }
    }

    fun uploadAndSendUri(
        context: Context,
        uri: Uri,
        kind: String,
        displayNameOverride: String? = null,
        caption: String? = null,
        rotationDegrees: Int = 0
    ) {
        val me = _state.value.currentUser ?: return
        val target = _state.value.activeChatId ?: return
        val replyId = _state.value.replyToMessage?.id
        val appCtx = context.applicationContext
        val qualityPref = _state.value.uploadQuality
        _state.update { it.copy(isUploading = true, replyToMessage = null) }
        viewModelScope.launch {
            var tempFile: java.io.File? = null
            try {
                var token = ensureFreshToken() ?: error("Not signed in")
                val cr = appCtx.contentResolver
                val rawMime = cr.getType(uri) ?: when (kind) {
                    "image" -> "image/jpeg"
                    "video" -> "video/mp4"
                    "audio" -> "audio/mp4"
                    else -> "application/octet-stream"
                }
                val isGif = rawMime.equals("image/gif", ignoreCase = true)
                val isImage = (kind == "image" || rawMime.startsWith("image/")) && !isGif
                val rawExt = MimeTypeMap.getSingleton().getExtensionFromMimeType(rawMime) ?: when (kind) {
                    "image" -> "jpg"
                    "video" -> "mp4"
                    "audio" -> "m4a"
                    else -> "bin"
                }

                // Single-pass copy into local temp file so URI read permissions & Content-Length always succeed
                tempFile = withContext(Dispatchers.IO) {
                    client.copyUriToTempFile(appCtx.cacheDir, cr, uri, rawExt)
                }

                val targetMaxDim = when (qualityPref) {
                    UploadQuality.DATA_SAVER -> minOf(BuildConfig.IMAGE_MAX_DIM, qualityPref.maxDim)
                    UploadQuality.STANDARD -> BuildConfig.IMAGE_MAX_DIM
                    UploadQuality.HD -> maxOf(BuildConfig.IMAGE_MAX_DIM, qualityPref.maxDim)
                }
                val targetQuality = when (qualityPref) {
                    UploadQuality.DATA_SAVER -> qualityPref.quality
                    UploadQuality.STANDARD -> BuildConfig.IMAGE_QUALITY
                    UploadQuality.HD -> qualityPref.quality
                }

                val compressed = if (isImage) {
                    withContext(Dispatchers.IO) {
                        val rawBytes = client.compressImageFile(
                            file = tempFile!!,
                            maxDim = targetMaxDim,
                            quality = targetQuality,
                            preferRgb565 = BuildConfig.LOW_MEMORY_MODE
                        )
                        if (rawBytes != null && (rotationDegrees % 360 != 0)) {
                            runCatching {
                                val bmp = android.graphics.BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size)
                                val m = android.graphics.Matrix().apply { postRotate(rotationDegrees.toFloat()) }
                                val rotated = android.graphics.Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, m, true)
                                val baos = java.io.ByteArrayOutputStream()
                                rotated.compress(android.graphics.Bitmap.CompressFormat.JPEG, targetQuality, baos)
                                if (rotated !== bmp) bmp.recycle()
                                rotated.recycle()
                                baos.toByteArray()
                            }.getOrDefault(rawBytes)
                        } else {
                            rawBytes
                        }
                    }
                } else null

                val finalMime = if (compressed != null) "image/jpeg" else rawMime
                val finalExt = if (compressed != null) "jpg" else rawExt
                val objectPath = "${me.id}/${System.currentTimeMillis()}_${(1000..9999).random()}.$finalExt"

                var uploadRes = if (compressed != null) {
                    client.uploadAttachment(token, objectPath, compressed, finalMime)
                } else {
                    client.uploadAttachmentFile(token, objectPath, tempFile!!, finalMime)
                }
                if (uploadRes.isFailure && uploadRes.exceptionOrNull()?.message.orEmpty().contains("401")) {
                    val fresh = ensureFreshToken(forceRefresh = true)
                    if (fresh != null) {
                        token = fresh
                        uploadRes = if (compressed != null) {
                            client.uploadAttachment(token, objectPath, compressed, finalMime)
                        } else {
                            client.uploadAttachmentFile(token, objectPath, tempFile!!, finalMime)
                        }
                    }
                }
                val publicUrl = uploadRes.getOrThrow()

                val label = when {
                    !caption.isNullOrBlank() -> caption.trim()
                    kind == "document" -> displayNameOverride ?: "Document.$finalExt"
                    kind == "voice" -> "Voice message"
                    else -> "Sent $kind"
                }
                playTone(isIncoming = false)
                client.insertMessage(
                    token = token,
                    senderId = me.id,
                    receiverId = if (target == "global") null else target,
                    content = label,
                    replyToId = replyId,
                    mediaUrl = publicUrl,
                    mediaType = finalMime
                ).onSuccess { inserted ->
                    if (inserted != null) addOrIgnoreMessage(inserted)
                }.onFailure { err ->
                    showToast(err.message ?: "Failed saving message")
                }
            } catch (e: Exception) {
                showToast(e.message ?: "Upload failed")
            } finally {
                tempFile?.delete()
                _state.update { it.copy(isUploading = false) }
            }
        }
    }

    fun uploadAndSendBytes(bytes: ByteArray, mimeType: String, ext: String, label: String) {
        val me = _state.value.currentUser ?: return
        val target = _state.value.activeChatId ?: return
        val replyId = _state.value.replyToMessage?.id
        _state.update { it.copy(isUploading = true, replyToMessage = null) }
        viewModelScope.launch {
            try {
                var token = ensureFreshToken() ?: error("Not signed in")
                val objectPath = "${me.id}/${System.currentTimeMillis()}_voice.$ext"
                var uploadRes = client.uploadAttachment(token, objectPath, bytes, mimeType)
                if (uploadRes.isFailure && uploadRes.exceptionOrNull()?.message.orEmpty().contains("401")) {
                    val fresh = ensureFreshToken(forceRefresh = true)
                    if (fresh != null) {
                        token = fresh
                        uploadRes = client.uploadAttachment(token, objectPath, bytes, mimeType)
                    }
                }
                val publicUrl = uploadRes.getOrThrow()
                playTone(isIncoming = false)
                client.insertMessage(
                    token = token,
                    senderId = me.id,
                    receiverId = if (target == "global") null else target,
                    content = label,
                    replyToId = replyId,
                    mediaUrl = publicUrl,
                    mediaType = mimeType
                ).onSuccess { inserted ->
                    if (inserted != null) addOrIgnoreMessage(inserted)
                }.onFailure { err ->
                    showToast(err.message ?: "Voice message send failed")
                }
            } catch (e: Exception) {
                showToast(e.message ?: "Voice upload failed")
            } finally {
                _state.update { it.copy(isUploading = false) }
            }
        }
    }

    // Profile & Status
    fun updateProfileInfo(realName: String, bio: String) {
        val me = _state.value.currentUser ?: return
        val finalName = realName.trim().ifBlank { me.realName }
        val finalBio = bio.trim().take(140)
        viewModelScope.launch {
            val token = ensureFreshToken() ?: return@launch
            val patch = JSONObject().put("real_name", finalName).put("bio", finalBio)
            client.updateProfile(token, me.id, patch)
                .onSuccess {
                    val updated = me.copy(realName = finalName, bio = finalBio)
                    _state.update { s ->
                        s.copy(
                            currentUser = updated,
                            profiles = s.profiles.map { if (it.id == me.id) updated else it }
                        )
                    }
                    showToast("Profile saved")
                }
                .onFailure { showToast(it.message ?: "Failed saving profile") }
        }
    }

    fun updateAccountCredentials(
        newUsernameRaw: String,
        newPasswordRaw: String,
        onComplete: (Boolean, String) -> Unit
    ) {
        val me = _state.value.currentUser ?: run {
            onComplete(false, "Not signed in.")
            return
        }
        val cleanUserInput = newUsernameRaw.trim().removePrefix("@").lowercase()
        val changingUser = cleanUserInput.isNotBlank() && cleanUserInput != me.username.lowercase()
        val changingPass = newPasswordRaw.isNotBlank()

        if (!changingUser && !changingPass) {
            onComplete(false, "Change username, password, or both first.")
            return
        }
        if (changingUser && !Regex("^[a-z0-9_.]{3,20}$").matches(cleanUserInput)) {
            onComplete(false, "Username must be 3–20 characters (letters, numbers, . or _).")
            return
        }
        if (changingUser && _state.value.profiles.any { it.id != me.id && it.username.equals(cleanUserInput, ignoreCase = true) }) {
            onComplete(false, "That username is already taken.")
            return
        }
        if (changingPass && newPasswordRaw.length < 6) {
            onComplete(false, "Password must be at least 6 characters.")
            return
        }

        viewModelScope.launch {
            var token = ensureFreshToken() ?: run {
                onComplete(false, "Session expired. Please log in again.")
                return@launch
            }
            var res = client.updateAuthCredentials(
                accessToken = token,
                newUsername = if (changingUser) cleanUserInput else null,
                newPassword = if (changingPass) newPasswordRaw else null
            )
            if (res.isFailure && res.exceptionOrNull()?.message.orEmpty().contains("401")) {
                val fresh = ensureFreshToken(forceRefresh = true)
                if (fresh != null) {
                    token = fresh
                    res = client.updateAuthCredentials(
                        accessToken = token,
                        newUsername = if (changingUser) cleanUserInput else null,
                        newPassword = if (changingPass) newPasswordRaw else null
                    )
                }
            }

            res.onSuccess { authResp ->
                val pendingChange = authResp?.startsWith("pending:") == true
                if (changingUser && !pendingChange) {
                    val patch = JSONObject().put("username", cleanUserInput)
                    client.updateProfile(token, me.id, patch)
                    store.saveLastUsername(cleanUserInput)
                    val updated = me.copy(username = cleanUserInput)
                    _state.update { s ->
                        s.copy(
                            currentUser = updated,
                            lastUsername = cleanUserInput,
                            profiles = s.profiles.map { if (it.id == me.id) updated else it }
                        )
                    }
                }
                // Refresh session token so local auth stays synced with new credentials
                session?.refreshToken?.let { rt ->
                    client.refreshSession(rt).getOrNull()?.let { refreshed ->
                        session = refreshed
                        store.saveSession(refreshed)
                        realtime.updateAccessToken(refreshed.accessToken)
                    }
                }
                val msg = when {
                    pendingChange -> "Password updated, but Supabase requires email-change confirmation to rename username. Turn off 'Secure email change' in Supabase Auth → Email."
                    changingUser && changingPass -> "Username & password updated! Use @$cleanUserInput and your new password on other devices."
                    changingUser -> "Username changed to @$cleanUserInput! Use @$cleanUserInput on other devices."
                    else -> "Password updated! Use your new password on other devices."
                }
                showToast(msg)
                onComplete(!pendingChange, msg)
            }.onFailure { err ->
                val msg = err.message ?: "Could not update credentials."
                onComplete(false, msg)
            }
        }
    }

    fun updateProfilePhoto(context: Context, uri: Uri) {
        val me = _state.value.currentUser ?: return
        val appCtx = context.applicationContext
        _state.update { it.copy(isUploading = true) }
        viewModelScope.launch {
            var tempFile: java.io.File? = null
            try {
                var token = ensureFreshToken() ?: error("Not signed in")
                val cr = appCtx.contentResolver
                val rawMime = cr.getType(uri) ?: "image/jpeg"
                val rawExt = MimeTypeMap.getSingleton().getExtensionFromMimeType(rawMime) ?: "jpg"

                tempFile = withContext(Dispatchers.IO) {
                    client.copyUriToTempFile(appCtx.cacheDir, cr, uri, rawExt)
                }
                val compressed = withContext(Dispatchers.IO) {
                    client.compressImageFile(
                        file = tempFile!!,
                        maxDim = BuildConfig.AVATAR_MAX_DIM,
                        quality = BuildConfig.AVATAR_QUALITY,
                        preferRgb565 = BuildConfig.LOW_MEMORY_MODE
                    )
                }
                val finalMime = if (compressed != null) "image/jpeg" else rawMime
                val finalExt = if (compressed != null) "jpg" else rawExt
                val path = "avatars/${me.id}/pfp_${System.currentTimeMillis()}.$finalExt"

                var uploadRes = if (compressed != null) {
                    client.uploadAttachment(token, path, compressed, finalMime)
                } else {
                    client.uploadAttachmentFile(token, path, tempFile!!, finalMime)
                }
                if (uploadRes.isFailure && uploadRes.exceptionOrNull()?.message.orEmpty().contains("401")) {
                    val fresh = ensureFreshToken(forceRefresh = true)
                    if (fresh != null) {
                        token = fresh
                        uploadRes = if (compressed != null) {
                            client.uploadAttachment(token, path, compressed, finalMime)
                        } else {
                            client.uploadAttachmentFile(token, path, tempFile!!, finalMime)
                        }
                    }
                }
                val url = uploadRes.getOrThrow()
                client.updateProfile(token, me.id, JSONObject().put("avatar_url", url)).getOrThrow()
                val updated = me.copy(avatarUrl = url)
                _state.update { s ->
                    s.copy(
                        currentUser = updated,
                        profiles = s.profiles.map { if (it.id == me.id) updated else it }
                    )
                }
                showToast("Profile photo updated")
            } catch (e: Exception) {
                showToast(e.message ?: "Photo upload failed")
            } finally {
                tempFile?.delete()
                _state.update { it.copy(isUploading = false) }
            }
        }
    }

    fun toggleHideStatus() {
        val me = _state.value.currentUser ?: return
        val next = !me.hideStatus
        viewModelScope.launch {
            val token = ensureFreshToken() ?: return@launch
            client.updateProfile(token, me.id, JSONObject().put("hide_status", next))
                .onSuccess {
                    val updated = me.copy(hideStatus = next)
                    _state.update { s ->
                        s.copy(
                            currentUser = updated,
                            profiles = s.profiles.map { if (it.id == me.id) updated else it }
                        )
                    }
                    realtime.updatePresenceVisibility(next)
                    showToast(if (next) "Online status hidden" else "Online status visible")
                }
        }
    }

    fun publishTextStatus(text: String, hexColor: String) {
        val me = _state.value.currentUser ?: return
        viewModelScope.launch {
            val token = ensureFreshToken() ?: return@launch
            val patch = JSONObject()
                .put("note_text", text.trim())
                .put("note_song_title", hexColor)
                .put("note_song_url", JSONObject.NULL)
            client.updateProfile(token, me.id, patch)
                .onSuccess {
                    val updated = me.copy(noteText = text.trim(), noteSongTitle = hexColor, noteSongUrl = null)
                    _state.update { s ->
                        s.copy(
                            currentUser = updated,
                            profiles = s.profiles.map { if (it.id == me.id) updated else it }
                        )
                    }
                    showToast("Status published")
                }
        }
    }

    fun publishPhotoStatus(context: Context, uri: Uri, caption: String) {
        val me = _state.value.currentUser ?: return
        val appCtx = context.applicationContext
        _state.update { it.copy(isUploading = true) }
        viewModelScope.launch {
            var tempFile: java.io.File? = null
            try {
                var token = ensureFreshToken() ?: error("Not signed in")
                val cr = appCtx.contentResolver
                val rawMime = cr.getType(uri) ?: "image/jpeg"
                val rawExt = MimeTypeMap.getSingleton().getExtensionFromMimeType(rawMime) ?: "jpg"

                tempFile = withContext(Dispatchers.IO) {
                    client.copyUriToTempFile(appCtx.cacheDir, cr, uri, rawExt)
                }
                val compressed = withContext(Dispatchers.IO) {
                    client.compressImageFile(
                        file = tempFile!!,
                        maxDim = BuildConfig.IMAGE_MAX_DIM,
                        quality = BuildConfig.IMAGE_QUALITY,
                        preferRgb565 = BuildConfig.LOW_MEMORY_MODE
                    )
                }
                val finalMime = if (compressed != null) "image/jpeg" else rawMime
                val finalExt = if (compressed != null) "jpg" else rawExt
                val path = "status/${me.id}/${System.currentTimeMillis()}.$finalExt"

                var uploadRes = if (compressed != null) {
                    client.uploadAttachment(token, path, compressed, finalMime)
                } else {
                    client.uploadAttachmentFile(token, path, tempFile!!, finalMime)
                }
                if (uploadRes.isFailure && uploadRes.exceptionOrNull()?.message.orEmpty().contains("401")) {
                    val fresh = ensureFreshToken(forceRefresh = true)
                    if (fresh != null) {
                        token = fresh
                        uploadRes = if (compressed != null) {
                            client.uploadAttachment(token, path, compressed, finalMime)
                        } else {
                            client.uploadAttachmentFile(token, path, tempFile!!, finalMime)
                        }
                    }
                }
                val url = uploadRes.getOrThrow()
                val note = caption.trim().takeIf { it.isNotBlank() }
                val patch = JSONObject()
                    .put("note_text", note ?: JSONObject.NULL)
                    .put("note_song_title", "STATUS_IMAGE")
                    .put("note_song_url", url)
                client.updateProfile(token, me.id, patch).getOrThrow()
                val updated = me.copy(noteText = note, noteSongTitle = "STATUS_IMAGE", noteSongUrl = url)
                _state.update { s ->
                    s.copy(
                        currentUser = updated,
                        profiles = s.profiles.map { if (it.id == me.id) updated else it }
                    )
                }
                showToast("Photo status published")
            } catch (e: Exception) {
                showToast(e.message ?: "Status upload failed")
            } finally {
                tempFile?.delete()
                _state.update { it.copy(isUploading = false) }
            }
        }
    }

    fun clearStatus() {
        val me = _state.value.currentUser ?: return
        viewModelScope.launch {
            val token = ensureFreshToken() ?: return@launch
            val patch = JSONObject()
                .put("note_text", JSONObject.NULL)
                .put("note_song_title", JSONObject.NULL)
                .put("note_song_url", JSONObject.NULL)
            client.updateProfile(token, me.id, patch)
                .onSuccess {
                    val updated = me.copy(noteText = null, noteSongTitle = null, noteSongUrl = null)
                    _state.update { s ->
                        s.copy(
                            currentUser = updated,
                            profiles = s.profiles.map { if (it.id == me.id) updated else it }
                        )
                    }
                    showToast("Status deleted")
                }
        }
    }

    private fun addOrIgnoreMessage(item: MessageItem) {
        _state.update { s ->
            if (s.messages.any { it.id == item.id }) {
                s
            } else {
                val merged = (s.messages + item).sortedBy { it.createdAtMs }
                s.copy(messages = merged)
            }
        }
    }

    private fun playTone(isIncoming: Boolean) {
        try {
            val gen = ToneGenerator(AudioManager.STREAM_NOTIFICATION, 35)
            gen.startTone(if (isIncoming) ToneGenerator.TONE_PROP_BEEP2 else ToneGenerator.TONE_PROP_ACK, 70)
            viewModelScope.launch {
                delay(200)
                gen.release()
            }
        } catch (_: Exception) {
        }
    }

    fun setWallpaper(wallpaper: ChatWallpaper) {
        store.saveWallpaper(wallpaper)
        _state.update { it.copy(wallpaper = wallpaper) }
        showToast("Wallpaper: ${wallpaper.label}")
    }

    fun setCustomWallpaper(context: Context, uri: Uri) {
        viewModelScope.launch {
            try {
                val appCtx = context.applicationContext
                val savedPath = withContext(Dispatchers.IO) {
                    val dir = java.io.File(appCtx.filesDir, "wallpapers").apply { mkdirs() }
                    val outFile = java.io.File(dir, "custom_chat_bg.jpg")
                    appCtx.contentResolver.openInputStream(uri)?.use { input ->
                        outFile.outputStream().use { output -> input.copyTo(output) }
                    } ?: error("Could not read image")
                    outFile.absolutePath
                }
                store.saveCustomWallpaperPath(savedPath)
                store.saveWallpaper(ChatWallpaper.CUSTOM_PHOTO)
                _state.update { it.copy(customWallpaperPath = savedPath, wallpaper = ChatWallpaper.CUSTOM_PHOTO) }
                showToast("Custom chat wallpaper applied")
            } catch (e: Exception) {
                showToast(e.message ?: "Failed to set wallpaper")
            }
        }
    }

    fun clearCustomWallpaper() {
        runCatching { _state.value.customWallpaperPath?.let { java.io.File(it).delete() } }
        store.saveCustomWallpaperPath(null)
        store.saveWallpaper(ChatWallpaper.CLASSIC_DOTS)
        _state.update { it.copy(customWallpaperPath = null, wallpaper = ChatWallpaper.CLASSIC_DOTS) }
        showToast("Reset to Classic Doodle")
    }

    fun setWallpaperDim(dim: Float) {
        val clamped = dim.coerceIn(0f, 0.85f)
        store.saveWallpaperDim(clamped)
        _state.update { it.copy(wallpaperDim = clamped) }
    }

    fun setBubbleTheme(theme: BubbleTheme) {
        store.saveBubbleTheme(theme)
        _state.update { it.copy(bubbleTheme = theme) }
    }

    fun setUploadQuality(quality: UploadQuality) {
        store.saveUploadQuality(quality)
        _state.update { it.copy(uploadQuality = quality) }
        showToast("Upload quality: ${quality.label}")
    }

    fun setReadReceiptsEnabled(enabled: Boolean) {
        store.saveReadReceiptsEnabled(enabled)
        _state.update { it.copy(readReceiptsEnabled = enabled) }
    }

    fun setOnlineStatusEnabled(enabled: Boolean) {
        store.saveOnlineStatusEnabled(enabled)
        _state.update { it.copy(onlineStatusEnabled = enabled) }
        val me = _state.value.currentUser ?: return
        if (me.hideStatus == enabled) {
            toggleHideStatus()
        }
    }

    fun setAppLockPin(pin: String?) {
        val clean = pin?.filter { it.isDigit() }?.take(6)?.takeIf { it.length >= 4 }
        store.saveAppLockPin(clean)
        _state.update { it.copy(appLockPin = clean, isAppLocked = false) }
        showToast(if (clean != null) "App Lock PIN enabled" else "App Lock disabled")
    }

    fun lockAppIfEnabled() {
        if (_state.value.appLockPin != null && _state.value.isAuthenticated) {
            _state.update { it.copy(isAppLocked = true) }
        }
    }

    fun unlockApp(pin: String): Boolean {
        val expected = _state.value.appLockPin
        if (expected == null || pin == expected) {
            _state.update { it.copy(isAppLocked = false) }
            return true
        }
        return false
    }

    fun setStatusPrivacy(privacy: StatusPrivacy) {
        store.saveStatusPrivacy(privacy)
        _state.update { it.copy(statusPrivacy = privacy) }
    }

    fun toggleStatusHiddenFrom(userId: String) {
        val cur = _state.value.statusHiddenFrom
        val next = if (userId in cur) cur - userId else cur + userId
        store.saveStatusHiddenFrom(next)
        _state.update { it.copy(statusHiddenFrom = next) }
    }

    fun replyToStatus(profile: UserProfile, replyText: String) {
        val me = _state.value.currentUser ?: return
        val clean = replyText.trim()
        if (clean.isBlank() || profile.id == me.id) return
        val preview = profile.noteText?.take(48) ?: "Story"
        val body = "Replied to status \"$preview\":\n$clean"
        viewModelScope.launch {
            val token = ensureFreshToken() ?: return@launch
            client.insertMessage(
                token = token,
                senderId = me.id,
                receiverId = profile.id,
                content = body,
                replyToId = null,
                mediaUrl = null,
                mediaType = null
            ).onSuccess { inserted ->
                if (inserted != null) addOrIgnoreMessage(inserted)
                showToast("Sent reply to ${profile.realName}")
            }.onFailure { err ->
                showToast(err.message ?: "Failed to reply")
            }
        }
    }

    fun deleteAccountAndSignOut() {
        val me = _state.value.currentUser ?: return
        viewModelScope.launch {
            runCatching {
                val token = ensureFreshToken()
                if (token != null) {
                    client.updateProfile(token, me.id, JSONObject().put("bio", "[Deleted account]").put("hide_status", true))
                }
            }
            store.saveAppLockPin(null)
            signOut()
            showToast("Signed out and local account data cleared")
        }
    }

    fun setFontScale(scale: FontScale) {
        store.saveFontScale(scale)
        _state.update { it.copy(fontScale = scale) }
    }

    fun setNotificationsEnabled(enabled: Boolean) {
        store.saveNotificationsEnabled(enabled)
        _state.update { it.copy(notificationsEnabled = enabled) }
        showToast(if (enabled) "Notifications enabled" else "Notifications paused")
    }

    fun togglePinnedMessage(chatId: String, messageId: String) {
        val current = _state.value.chatPrefs.pinnedMessages[chatId]
        val unpin = current == messageId
        mutatePrefs { p ->
            val next = if (unpin) p.pinnedMessages - chatId else p.pinnedMessages + (chatId to messageId)
            p.copy(pinnedMessages = next)
        }
        showToast(if (unpin) "Message unpinned" else "Message pinned")
    }

    fun unpinMessage(chatId: String) {
        mutatePrefs { p -> p.copy(pinnedMessages = p.pinnedMessages - chatId) }
        showToast("Message unpinned")
    }

    fun loadDraft(chatId: String): String = store.loadDraft(chatId)

    fun saveDraft(chatId: String, text: String) {
        store.saveDraft(chatId, text)
    }

    fun setPendingShare(share: PendingShare?) {
        _state.update { it.copy(pendingShare = share) }
    }

    fun consumePendingShareIntoChat(context: Context, chatId: String) {
        val share = _state.value.pendingShare ?: return
        _state.update { it.copy(pendingShare = null) }
        openChat(chatId)
        if (!share.text.isNullOrBlank()) {
            sendTextMessage(share.text)
        }
        if (share.imageUri != null) {
            uploadAndSendUri(context, share.imageUri, "image", null)
        }
    }

    fun exportChatTranscript(context: Context, chatId: String, asJson: Boolean = false) {
        val s = _state.value
        val meId = s.currentUser?.id
        val isGlobal = chatId == "global"
        val title = if (isGlobal) "Global Chat" else (s.profiles.find { it.id == chatId }?.realName ?: "Chat")
        val cleared = s.chatPrefs.clearedAt[chatId] ?: 0L
        val msgs = s.messages.filter { m ->
            m.createdAtMs > cleared && (
                if (isGlobal) m.receiverId == null
                else (m.senderId == chatId && m.receiverId == meId) || (m.senderId == meId && m.receiverId == chatId)
            )
        }
        val sdf = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault())
        val payload = if (asJson) {
            val arr = org.json.JSONArray()
            msgs.forEach { m ->
                arr.put(JSONObject().apply {
                    put("id", m.id)
                    put("sender", if (m.senderId == meId) "You" else (m.senderProfile?.realName ?: "User"))
                    put("timestamp", m.createdAt)
                    put("content", m.content)
                    if (!m.mediaUrl.isNullOrBlank()) put("media_url", m.mediaUrl)
                })
            }
            JSONObject().apply {
                put("chat", title)
                put("exported_at", sdf.format(Date()))
                put("count", msgs.size)
                put("messages", arr)
            }.toString(2)
        } else {
            val sb = StringBuilder("Xenon Chat Export — $title\n")
            sb.append("Exported: ${sdf.format(Date())}\n")
            sb.append("Messages: ${msgs.size}\n\n")
            msgs.forEach { m ->
                val who = if (m.senderId == meId) "You" else (m.senderProfile?.realName ?: "User")
                val body = m.parsePoll()?.let { "[Poll] ${it.question}: ${it.options.joinToString(" | ")}" } ?: m.content
                sb.append("[${sdf.format(Date(m.createdAtMs))}] $who: $body\n")
            }
            sb.toString()
        }
        val intent = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
            type = if (asJson) "application/json" else "text/plain"
            putExtra(android.content.Intent.EXTRA_SUBJECT, "Xenon Chat — $title")
            putExtra(android.content.Intent.EXTRA_TEXT, payload)
            addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching {
            context.startActivity(
                android.content.Intent.createChooser(intent, if (asJson) "Export chat (JSON)" else "Export chat").apply {
                    addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            )
        }
    }

    // Realtime callbacks
    override fun onMessageInsert(record: JSONObject) {
        val senderId = record.optString("sender_id")
        val known = _state.value.profiles.find { it.id == senderId }
        val fallback = known?.let {
            EmbeddedProfile(it.realName, it.username, it.avatarUrl, it.isAdmin, it.bio)
        }
        val msg = MessageItem.fromJson(record, fallback)
        if (msg.id.isBlank()) return

        val beforeState = _state.value
        val meId = beforeState.currentUser?.id
        val isNew = beforeState.messages.none { it.id == msg.id }

        // Always add the message to state IMMEDIATELY so it can never be dropped by a network error
        addOrIgnoreMessage(msg)

        // If a brand-new message arrives with createdAtMs <= saved clearedAt, the saved clearedAt was skewed by clock drift; auto-heal it
        val incomingChatKey = if (msg.receiverId == null) "global" else if (msg.senderId == meId) msg.receiverId else msg.senderId
        val savedCleared = beforeState.chatPrefs.clearedAt[incomingChatKey] ?: 0L
        if (savedCleared > 0L && msg.createdAtMs <= savedCleared) {
            mutatePrefs { p -> p.copy(clearedAt = p.clearedAt - incomingChatKey) }
        }

        if (isNew && meId != null && msg.senderId != meId) {
            val chatKey = if (msg.receiverId == null) "global" else msg.senderId
            if (msg.receiverId == null || msg.receiverId == meId) {
                if (msg.senderId !in beforeState.chatPrefs.blocked) {
                    val isMuted = beforeState.chatPrefs.isChatMuted(chatKey)
                    val playSound = chatKey !in beforeState.chatPrefs.noSoundChats
                    val vibrate = chatKey !in beforeState.chatPrefs.noVibrateChats
                    if (!isMuted && playSound) playTone(isIncoming = true)
                    if (beforeState.activeChatId != chatKey) {
                        _state.update { cur ->
                            val prev = cur.unreadCounts[chatKey] ?: 0
                            cur.copy(unreadCounts = cur.unreadCounts + (chatKey to (prev + 1)))
                        }
                        if (!isMuted && beforeState.notificationsEnabled) {
                            val senderName = msg.senderProfile?.realName ?: "Xenon"
                            val title = if (chatKey == "global") "Global Chat · $senderName" else senderName
                            val body = msg.parsePoll()?.let { "Poll: ${it.question}" }
                                ?: when {
                                    msg.mediaType?.startsWith("image/") == true -> "Sent a photo"
                                    msg.mediaType?.startsWith("video/") == true -> "Sent a video"
                                    msg.mediaType?.startsWith("audio/") == true -> "Sent a voice message"
                                    else -> msg.content.ifBlank { "New message" }
                                }
                            NotificationHelper.showIncomingMessage(
                                context = getApplication(),
                                chatId = chatKey,
                                title = title,
                                body = body,
                                playSound = playSound,
                                vibrate = vibrate
                            )
                        }
                    }
                }
            }
        }

        // Backfill unknown sender profile asynchronously without blocking message display
        if (fallback == null && senderId.isNotBlank()) {
            viewModelScope.launch {
                runCatching {
                    val token = ensureFreshToken() ?: return@runCatching
                    val profile = client.fetchProfileById(token, senderId) ?: return@runCatching
                    val embedded = EmbeddedProfile(profile.realName, profile.username, profile.avatarUrl, profile.isAdmin, profile.bio)
                    _state.update { s ->
                        s.copy(
                            profiles = if (s.profiles.any { it.id == profile.id }) s.profiles else s.profiles + profile,
                            messages = s.messages.map { if (it.id == msg.id && it.senderProfile == null) it.copy(senderProfile = embedded) else it }
                        )
                    }
                }
            }
        }
    }

    override fun onMessageUpdate(record: JSONObject) {
        val updated = MessageItem.fromJson(record)
        _state.update { s ->
            s.copy(messages = s.messages.map {
                if (it.id == updated.id) it.copy(content = updated.content, reactions = updated.reactions) else it
            })
        }
    }

    override fun onMessageDelete(oldRecord: JSONObject) {
        val id = oldRecord.optString("id")
        if (id.isNotBlank()) {
            _state.update { s -> s.copy(messages = s.messages.filterNot { it.id == id }) }
        }
    }

    override fun onProfileInsert(record: JSONObject) {
        val profile = UserProfile.fromJson(record)
        _state.update { s ->
            if (s.profiles.any { it.id == profile.id }) s else s.copy(profiles = s.profiles + profile)
        }
    }

    override fun onProfileUpdate(record: JSONObject) {
        val profile = UserProfile.fromJson(record)
        _state.update { s ->
            s.copy(
                profiles = s.profiles.map { if (it.id == profile.id) profile else it },
                currentUser = if (s.currentUser?.id == profile.id) profile else s.currentUser
            )
        }
    }

    private fun markSeenForOnlinePeers(onlineUserIds: Set<String>) {
        val s = _state.value
        val meId = s.currentUser?.id ?: return
        if (onlineUserIds.isEmpty()) return
        val newlySeen = s.messages.asSequence()
            .filter { m ->
                m.senderId == meId &&
                    m.id !in s.chatPrefs.seenMessages &&
                    (m.receiverId != null && m.receiverId in onlineUserIds || m.receiverId == null && onlineUserIds.any { it != meId })
            }
            .map { it.id }
            .toSet()
        if (newlySeen.isNotEmpty()) {
            mutatePrefs { p -> p.copy(seenMessages = p.seenMessages + newlySeen) }
        }
    }

    override fun onPresenceSync(onlineUserIds: Set<String>) {
        _state.update { it.copy(onlineUserIds = onlineUserIds) }
        markSeenForOnlinePeers(onlineUserIds)
    }

    override fun onPresenceLeave(userId: String) {
        // Ensure any messages already sent while this peer was online stay marked seen
        markSeenForOnlinePeers(setOf(userId))
        val time = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())
        _state.update { it.copy(lastSeenMap = it.lastSeenMap + (userId to "last seen today at $time")) }
    }

    override fun onTypingBroadcast(senderId: String, target: String) {
        _state.update {
            it.copy(typingMap = it.typingMap + (senderId to TypingEntry(target, System.currentTimeMillis())))
        }
    }

    override fun onConnectionChanged(connected: Boolean) {
        val wasConnected = _state.value.isRealtimeConnected
        _state.update { it.copy(isRealtimeConnected = connected) }
        if (connected && !wasConnected && _state.value.isAuthenticated) {
            refreshData()
        }
    }

    override fun onCleared() {
        realtime.stop()
        super.onCleared()
    }
}
