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

    fun savePkceVerifier(verifier: String) {
        prefs.edit().putString("pkce_verifier", verifier).apply()
    }

    fun consumePkceVerifier(): String? {
        val v = prefs.getString("pkce_verifier", null)
        prefs.edit().remove("pkce_verifier").apply()
        return v
    }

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
            ChatPrefs(
                starred = strSet("starred"),
                pinned = strSet("pinned"),
                muted = strSet("muted"),
                archived = strSet("archived"),
                blocked = strSet("blocked"),
                clearedAt = clearedMap,
                pinnedMessages = pinnedMsgMap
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
            put("archived", JSONArray(chatPrefs.archived.toList()))
            put("blocked", JSONArray(chatPrefs.blocked.toList()))
            put("clearedAt", JSONObject().apply {
                chatPrefs.clearedAt.forEach { (k, v) -> put(k, v) }
            })
            put("pinnedMessages", JSONObject().apply {
                chatPrefs.pinnedMessages.forEach { (k, v) -> put(k, v) }
            })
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
}
