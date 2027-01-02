package app.xenon.android.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

class PrefsStore(context: Context) {
    private val prefs = context.getSharedPreferences("xenon_android_store", Context.MODE_PRIVATE)

    fun saveSession(session: AuthSession) {
        prefs.edit()
            .putString("access_token", session.accessToken)
            .putString("refresh_token", session.refreshToken)
            .putLong("expires_at", session.expiresAtEpochSec)
            .putString("user_id", session.userId)
            .putString("email", session.email)
            .putString("full_name", session.fullName)
            .putString("avatar_url", session.avatarUrl)
            .apply()
    }

    fun loadSession(): AuthSession? {
        val access = prefs.getString("access_token", null) ?: return null
        val refresh = prefs.getString("refresh_token", null) ?: return null
        val userId = prefs.getString("user_id", null) ?: return null
        return AuthSession(
            accessToken = access,
            refreshToken = refresh,
            expiresAtEpochSec = prefs.getLong("expires_at", 0L),
            userId = userId,
            email = prefs.getString("email", null),
            fullName = prefs.getString("full_name", null),
            avatarUrl = prefs.getString("avatar_url", null)
        )
    }

    fun clearSession() {
        prefs.edit()
            .remove("access_token")
            .remove("refresh_token")
            .remove("expires_at")
            .remove("user_id")
            .remove("email")
            .remove("full_name")
            .remove("avatar_url")
            .apply()
    }

    fun saveLastUsername(username: String) {
        prefs.edit().putString("last_username", username).apply()
    }

    fun loadLastUsername(): String = prefs.getString("last_username", "") ?: ""

    fun loadDarkMode(): Boolean = prefs.getString("theme_mode", "dark") != "light"

    fun saveDarkMode(isDark: Boolean) {
        prefs.edit().putString("theme_mode", if (isDark) "dark" else "light").apply()
    }

    fun loadChatPrefs(userId: String?): ChatPrefs {
        if (userId.isNullOrBlank()) return ChatPrefs()
        val raw = prefs.getString("xenon_wa_prefs_$userId", null) ?: return ChatPrefs()
        return try {
            val j = JSONObject(raw)
            fun strSet(key: String): Set<String> {
                val arr = j.optJSONArray(key) ?: return emptySet()
                val s = mutableSetOf<String>()
                for (i in 0 until arr.length()) {
                    val v = arr.optString(i)
                    if (v.isNotBlank()) s.add(v)
                }
                return s
            }
            val clearedMap = mutableMapOf<String, Long>()
            val cObj = j.optJSONObject("clearedAt")
            if (cObj != null) {
                val keys = cObj.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    clearedMap[k] = cObj.optLong(k, 0L)
                }
            }
            val pinnedMsgMap = mutableMapOf<String, String>()
            val pObj = j.optJSONObject("pinnedMessages")
            if (pObj != null) {
                val keys = pObj.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    val v = pObj.optString(k)
                    if (v.isNotBlank()) pinnedMsgMap[k] = v
                }
            }
            val mutedUntilMap = mutableMapOf<String, Long>()
            val mObj = j.optJSONObject("mutedUntil")
            if (mObj != null) {
                val keys = mObj.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    mutedUntilMap[k] = mObj.optLong(k, 0L)
                }
            }
            val disappearingMap = mutableMapOf<String, Long>()
            val dObj = j.optJSONObject("disappearingMs")
            if (dObj != null) {
                val keys = dObj.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    disappearingMap[k] = dObj.optLong(k, 0L)
                }
            }
            ChatPrefs(
                starred = strSet("starred"),
                pinned = strSet("pinned"),
                muted = strSet("muted"),
                mutedUntil = mutedUntilMap,
                archived = strSet("archived"),
                blocked = strSet("blocked"),
                reported = strSet("reported"),
                noSoundChats = strSet("noSoundChats"),
                noVibrateChats = strSet("noVibrateChats"),
                disappearingMs = disappearingMap,
                clearedAt = clearedMap,
                pinnedMessages = pinnedMsgMap,
                seenMessages = strSet("seenMessages")
            )
        } catch (_: Exception) {
            ChatPrefs()
        }
    }

    fun saveChatPrefs(userId: String?, chatPrefs: ChatPrefs) {
        if (userId.isNullOrBlank()) return
        val j = JSONObject().apply {
            put("starred", JSONArray(chatPrefs.starred.toList()))
            put("pinned", JSONArray(chatPrefs.pinned.toList()))
            put("muted", JSONArray(chatPrefs.muted.toList()))
            put("mutedUntil", JSONObject().apply {
                chatPrefs.mutedUntil.forEach { (k, v) -> put(k, v) }
            })
            put("archived", JSONArray(chatPrefs.archived.toList()))
            put("blocked", JSONArray(chatPrefs.blocked.toList()))
            put("reported", JSONArray(chatPrefs.reported.toList()))
            put("noSoundChats", JSONArray(chatPrefs.noSoundChats.toList()))
            put("noVibrateChats", JSONArray(chatPrefs.noVibrateChats.toList()))
            put("disappearingMs", JSONObject().apply {
                chatPrefs.disappearingMs.forEach { (k, v) -> put(k, v) }
            })
            put("clearedAt", JSONObject().apply {
                chatPrefs.clearedAt.forEach { (k, v) -> put(k, v) }
            })
            put("pinnedMessages", JSONObject().apply {
                chatPrefs.pinnedMessages.forEach { (k, v) -> put(k, v) }
            })
            put("seenMessages", JSONArray(chatPrefs.seenMessages.toList()))
        }
        prefs.edit().putString("xenon_wa_prefs_$userId", j.toString()).apply()
    }

    fun loadWallpaper(): ChatWallpaper {
        val raw = prefs.getString("chat_wallpaper", ChatWallpaper.CLASSIC_DOTS.name)
        return runCatching { ChatWallpaper.valueOf(raw ?: "") }.getOrDefault(ChatWallpaper.CLASSIC_DOTS)
    }

    fun saveWallpaper(wallpaper: ChatWallpaper) {
        prefs.edit().putString("chat_wallpaper", wallpaper.name).apply()
    }

    fun loadCustomWallpaperPath(): String? = prefs.getString("custom_wallpaper_path", null)?.takeIf { it.isNotBlank() }

    fun saveCustomWallpaperPath(path: String?) {
        if (path.isNullOrBlank()) prefs.edit().remove("custom_wallpaper_path").apply()
        else prefs.edit().putString("custom_wallpaper_path", path).apply()
    }

    fun loadWallpaperDim(): Float = prefs.getFloat("wallpaper_dim", 0.35f).coerceIn(0f, 0.85f)

    fun saveWallpaperDim(dim: Float) {
        prefs.edit().putFloat("wallpaper_dim", dim.coerceIn(0f, 0.85f)).apply()
    }

    fun loadBubbleTheme(): BubbleTheme {
        val raw = prefs.getString("bubble_theme", BubbleTheme.WHATSAPP.name)
        return runCatching { BubbleTheme.valueOf(raw ?: "") }.getOrDefault(BubbleTheme.WHATSAPP)
    }

    fun saveBubbleTheme(theme: BubbleTheme) {
        prefs.edit().putString("bubble_theme", theme.name).apply()
    }

    fun loadUploadQuality(): UploadQuality {
        val raw = prefs.getString("upload_quality", UploadQuality.STANDARD.name)
        return runCatching { UploadQuality.valueOf(raw ?: "") }.getOrDefault(UploadQuality.STANDARD)
    }

    fun saveUploadQuality(quality: UploadQuality) {
        prefs.edit().putString("upload_quality", quality.name).apply()
    }

    fun loadReadReceiptsEnabled(): Boolean = prefs.getBoolean("read_receipts_enabled", true)

    fun saveReadReceiptsEnabled(enabled: Boolean) {
        prefs.edit().putBoolean("read_receipts_enabled", enabled).apply()
    }

    fun loadOnlineStatusEnabled(): Boolean = prefs.getBoolean("online_status_enabled", true)

    fun saveOnlineStatusEnabled(enabled: Boolean) {
        prefs.edit().putBoolean("online_status_enabled", enabled).apply()
    }

    fun loadAppLockPin(): String? = prefs.getString("app_lock_pin", null)?.takeIf { it.length >= 4 }

    fun saveAppLockPin(pin: String?) {
        if (pin.isNullOrBlank()) prefs.edit().remove("app_lock_pin").apply()
        else prefs.edit().putString("app_lock_pin", pin).apply()
    }

    fun loadStatusPrivacy(): StatusPrivacy {
        val raw = prefs.getString("status_privacy", StatusPrivacy.EVERYONE.name)
        return runCatching { StatusPrivacy.valueOf(raw ?: "") }.getOrDefault(StatusPrivacy.EVERYONE)
    }

    fun saveStatusPrivacy(privacy: StatusPrivacy) {
        prefs.edit().putString("status_privacy", privacy.name).apply()
    }

    fun loadStatusHiddenFrom(): Set<String> = prefs.getStringSet("status_hidden_from", emptySet())?.toSet() ?: emptySet()

    fun saveStatusHiddenFrom(ids: Set<String>) {
        prefs.edit().putStringSet("status_hidden_from", ids).apply()
    }

    fun loadFontScale(): FontScale {
        val raw = prefs.getString("font_scale", FontScale.NORMAL.name)
        return runCatching { FontScale.valueOf(raw ?: "") }.getOrDefault(FontScale.NORMAL)
    }

    fun saveFontScale(scale: FontScale) {
        prefs.edit().putString("font_scale", scale.name).apply()
    }

    fun loadNotificationsEnabled(): Boolean = prefs.getBoolean("notifications_enabled", true)

    fun saveNotificationsEnabled(enabled: Boolean) {
        prefs.edit().putBoolean("notifications_enabled", enabled).apply()
    }

    fun loadDraft(chatId: String): String = prefs.getString("draft_$chatId", "") ?: ""

    fun saveDraft(chatId: String, text: String) {
        if (text.isBlank()) prefs.edit().remove("draft_$chatId").apply()
        else prefs.edit().putString("draft_$chatId", text).apply()
    }

    fun loadAiMessages(): List<MessageItem> {
        val raw = prefs.getString("xenon_ai_history", null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val senderId = o.optString("sender_id")
                    val content = o.optString("content")
                    val createdMs = o.optLong("created_at_ms", System.currentTimeMillis())
                    val id = o.optString("id").ifBlank { "ai_$i" }
                    add(
                        MessageItem(
                            id = id,
                            senderId = senderId,
                            receiverId = if (senderId == XenonAiConstants.SENDER_ID) "me" else XenonAiConstants.CHAT_ID,
                            content = content,
                            createdAt = "",
                            createdAtMs = createdMs,
                            senderProfile = if (senderId == XenonAiConstants.SENDER_ID) {
                                EmbeddedProfile(XenonAiConstants.DISPLAY_NAME, XenonAiConstants.USERNAME, null, false, "Built-in AI Assistant")
                            } else null
                        )
                    )
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun saveAiMessages(list: List<MessageItem>) {
        val arr = JSONArray()
        list.takeLast(80).forEach { m ->
            arr.put(
                JSONObject()
                    .put("id", m.id)
                    .put("sender_id", m.senderId)
                    .put("content", m.content)
                    .put("created_at_ms", m.createdAtMs)
            )
        }
        prefs.edit().putString("xenon_ai_history", arr.toString()).apply()
    }

    fun clearAiMessages() {
        prefs.edit().remove("xenon_ai_history").apply()
    }
}
