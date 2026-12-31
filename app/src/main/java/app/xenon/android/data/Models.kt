package app.xenon.android.data

import org.json.JSONArray
import org.json.JSONObject

data class AuthSession(
    val accessToken: String,
    val refreshToken: String,
    val expiresAtEpochSec: Long,
    val userId: String,
    val email: String?,
    val fullName: String?,
    val avatarUrl: String?
)

private val CombiningMarksRegex = Regex("""[\p{M}\u200B-\u200F\u202A-\u202E\u2060-\u206F\uFEFF]+""")
private val MultiSpaceRegex = Regex("""\s+""")

fun sanitizeDisplayName(raw: String, fallback: String = "Xenon User", maxLen: Int = 36): String {
    val cleaned = raw
        .replace(CombiningMarksRegex, "")
        .replace(MultiSpaceRegex, " ")
        .trim()
        .take(maxLen)
    return cleaned.ifBlank { fallback }
}

data class UserProfile(
    val id: String,
    val realName: String,
    val username: String,
    val avatarUrl: String? = null,
    val isAdmin: Boolean = false,
    val bio: String = "",
    val hideStatus: Boolean = false,
    val noteText: String? = null,
    val noteSongTitle: String? = null,
    val noteSongUrl: String? = null
) {
    val hasStatus: Boolean
        get() = !noteText.isNullOrBlank() || !noteSongUrl.isNullOrBlank()

    companion object {
        fun fromJson(obj: JSONObject): UserProfile = UserProfile(
            id = obj.optString("id"),
            realName = sanitizeDisplayName(obj.optString("real_name"), "Xenon User"),
            username = sanitizeDisplayName(obj.optString("username"), "user", 24),
            avatarUrl = obj.optString("avatar_url").takeIf { it.isNotBlank() && it != "null" },
            isAdmin = obj.optBoolean("is_admin", false),
            bio = obj.optString("bio").takeIf { it != "null" }?.let { it.replace(CombiningMarksRegex, "").take(140) } ?: "",
            hideStatus = obj.optBoolean("hide_status", false),
            noteText = obj.optString("note_text").takeIf { it.isNotBlank() && it != "null" },
            noteSongTitle = obj.optString("note_song_title").takeIf { it.isNotBlank() && it != "null" },
            noteSongUrl = obj.optString("note_song_url").takeIf { it.isNotBlank() && it != "null" }
        )
    }
}

data class EmbeddedProfile(
    val realName: String,
    val username: String,
    val avatarUrl: String? = null,
    val isAdmin: Boolean = false,
    val bio: String = ""
) {
    companion object {
        fun fromJson(obj: JSONObject?): EmbeddedProfile? {
            if (obj == null) return null
            return EmbeddedProfile(
                realName = sanitizeDisplayName(obj.optString("real_name"), "User"),
                username = sanitizeDisplayName(obj.optString("username"), "user", 24),
                avatarUrl = obj.optString("avatar_url").takeIf { it.isNotBlank() && it != "null" },
                isAdmin = obj.optBoolean("is_admin", false),
                bio = obj.optString("bio").takeIf { it != "null" }?.let { it.replace(CombiningMarksRegex, "").take(140) } ?: ""
            )
        }
    }
}

data class MessageItem(
    val id: String,
    val senderId: String,
    val receiverId: String?, // null = Global Chat
    val content: String,
    val createdAt: String,
    val createdAtMs: Long,
    val replyToId: String? = null,
    val mediaUrl: String? = null,
    val mediaType: String? = null,
    val reactions: Map<String, List<String>> = emptyMap(),
    val senderProfile: EmbeddedProfile? = null
) {
    val isGlobal: Boolean get() = receiverId == null

    fun parsePoll(): PollData? {
        if (!content.startsWith("[POLL]")) return null
        return try {
            val j = JSONObject(content.removePrefix("[POLL]"))
            val q = j.optString("q")
            val arr = j.optJSONArray("opts") ?: JSONArray()
            val opts = List(arr.length()) { arr.optString(it) }.filter { it.isNotBlank() }
            if (q.isBlank() || opts.isEmpty()) null else PollData(q, opts)
        } catch (_: Exception) {
            null
        }
    }

    companion object {
        fun fromJson(obj: JSONObject, fallbackProfile: EmbeddedProfile? = null): MessageItem {
            val createdStr = obj.optString("created_at")
            val reactionsMap = mutableMapOf<String, List<String>>()
            val rObj = obj.optJSONObject("reactions")
            if (rObj != null) {
                val keys = rObj.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    val arr = rObj.optJSONArray(k) ?: continue
                    val ids = mutableListOf<String>()
                    for (i in 0 until arr.length()) {
                        val id = arr.optString(i)
                        if (id.isNotBlank()) ids.add(id)
                    }
                    if (ids.isNotEmpty()) reactionsMap[k] = ids
                }
            }
            val nestedProfile = obj.optJSONObject("profiles")?.let { EmbeddedProfile.fromJson(it) }
                ?: fallbackProfile
            return MessageItem(
                id = obj.optString("id"),
                senderId = obj.optString("sender_id"),
                receiverId = obj.optString("receiver_id").takeIf { it.isNotBlank() && it != "null" },
                content = obj.optString("content").takeIf { it != "null" } ?: "",
                createdAt = createdStr,
                createdAtMs = parseIsoTimestamp(createdStr),
                replyToId = obj.optString("reply_to_id").takeIf { it.isNotBlank() && it != "null" },
                mediaUrl = obj.optString("media_url").takeIf { it.isNotBlank() && it != "null" },
                mediaType = obj.optString("media_type").takeIf { it.isNotBlank() && it != "null" },
                reactions = reactionsMap,
                senderProfile = nestedProfile
            )
        }
    }
}

data class PollData(val question: String, val options: List<String>)

data class GiphyItem(
    val id: String,
    val previewUrl: String,
    val fullUrl: String
)

data class ChatPrefs(
    val starred: Set<String> = emptySet(),
    val pinned: Set<String> = emptySet(),
    val muted: Set<String> = emptySet(),
    val archived: Set<String> = emptySet(),
    val blocked: Set<String> = emptySet(),
    val clearedAt: Map<String, Long> = emptyMap(),
    val pinnedMessages: Map<String, String> = emptyMap()
)

enum class ChatWallpaper(val label: String, val darkBg: Long, val lightBg: Long, val showDots: Boolean) {
    CLASSIC_DOTS("Classic Dots", 0xFF0B141AL, 0xFFEFEAE2L, true),
    SOLID("Solid Clean", 0xFF0E161CL, 0xFFF3F0E9L, false),
    EMERALD("Emerald Night", 0xFF061B18L, 0xFFE1F3EEL, true),
    INDIGO("Midnight Indigo", 0xFF0C1224L, 0xFFE6EAF7L, true),
    SLATE("Sunset Slate", 0xFF1A1423L, 0xFFF4EBF0L, true)
}

enum class FontScale(val label: String, val sp: Float) {
    SMALL("Small", 13f),
    NORMAL("Normal", 14.5f),
    LARGE("Large", 16.5f)
}

data class PendingShare(
    val text: String? = null,
    val imageUri: android.net.Uri? = null
)

enum class TickState { SENT, DELIVERED, READ }

data class ChatListRow(
    val id: String, // "global" or peer userId
    val name: String,
    val subtitle: String,
    val avatarUrl: String?,
    val lastTimeMs: Long,
    val unreadCount: Int,
    val isOnline: Boolean,
    val isTyping: Boolean,
    val isPinned: Boolean,
    val isMuted: Boolean,
    val isGlobal: Boolean,
    val lastMsgIsMine: Boolean = false,
    val lastMsgTick: TickState = TickState.DELIVERED
)

data class MediaViewerPayload(
    val url: String,
    val isVideo: Boolean
)

data class ActiveCall(
    val chatId: String,
    val displayName: String,
    val avatarUrl: String?,
    val isVideo: Boolean
)

enum class MainTab { CHATS, STATUS, STARRED, UPDATES, ARCHIVED }
enum class ChatFilter { ALL, UNREAD, ONLINE }

data class VersionChangelogEntry(
    val version: String,
    val date: String,
    val title: String,
    val added: List<String> = emptyList(),
    val removed: List<String> = emptyList(),
    val fixed: List<String> = emptyList()
)

val XenonVersionHistory: List<VersionChangelogEntry> = listOf(
    VersionChangelogEntry(
        version = "1.9.0",
        date = "Dec 31, 2026",
        title = "Images, Videos & Profile Photo Upload Fix",
        added = listOf(
            "Change Username & Password (either one or both) under Profile & Settings → Username & Password — syncs directly with Supabase Auth so the new credentials work on other devices",
            "Loading spinner on profile avatar inside Settings while uploading a new profile photo"
        ),
        fixed = listOf(
            "Single-pass local temp file copy for picked images, videos, documents, and PFPs (fixes double-open URI failures on Android 7–9 / Vivo Y91)",
            "Exact Content-Length uploads to Supabase Storage (eliminates unknown-length chunked transfer rejections for videos)",
            "ARGB_8888 decode fallback + raw file upload fallback if RGB_565 image compression fails",
            "Automatic JWT refresh & retry on HTTP 401 across all media/PFP uploads, plus visible error toasts on message insert failure"
        )
    ),
    VersionChangelogEntry(
        version = "1.8.0",
        date = "Dec 31, 2026",
        title = "Invisible Message Bubble & Zalgo Name Fix",
        fixed = listOf(
            "Fixed first-in-group messages (both sent and received) rendering invisible on Android 7–9 / Vivo Y91 by replacing non-convex Outline.Generic bubble clip/shadow with convex RoundedCornerShape + sibling Canvas tail",
            "Fixed animated 3-dot typing bubble using the same convex-safe shape + tail",
            "Sanitized Zalgo / excessive Unicode combining marks from display names, usernames, and bios so names stay cleanly inside profile rows, headers, and quoted replies"
        )
    ),
    VersionChangelogEntry(
        version = "1.7.0",
        date = "Dec 31, 2026",
        title = "Deep-Scan Blank Chat & Sync Reliability Fix",
        added = listOf(
            "15-second background catch-up sync so dropped mobile WebSocket frames never leave messages missing",
            "Fallback plain select=* message loader if the embedded profiles join ever fails",
            "One-tap Retry banner on sync errors and 'Show hidden messages' button if Clear Chat ever hides messages"
        ),
        fixed = listOf(
            "Merged server fetches with realtime messages by ID instead of overwriting in-flight messages",
            "Auto-retry with forced JWT refresh on HTTP 401 instead of silently returning expired tokens",
            "Auto-healed already-saved future clearedAt timestamps from earlier builds",
            "Instant scroll-to-bottom on chat open and safe truncation for huge Zalgo display names"
        )
    ),
    VersionChangelogEntry(
        version = "1.6.0",
        date = "Dec 31, 2026",
        title = "Incoming Message Reliability & Sync Fix",
        fixed = listOf(
            "Fixed incoming messages appearing in notifications but missing inside chats (insert immediately before profile lookup)",
            "Fixed PostgREST 1000-row cap cutting off newest messages (now fetches latest 500 descending & reverses)",
            "Fixed clearChat local-clock skew that could hide future incoming messages",
            "Hardened ISO/Postgres timestamp parsing and kept messages sorted chronologically",
            "Added automatic message resync on WebSocket reconnect, app resume, and chat open"
        )
    ),
    VersionChangelogEntry(
        version = "1.5.0",
        date = "Dec 31, 2026",
        title = "WhatsApp UI Mask, Instagram Status & Updates Tab",
        added = listOf(
            "1:1 WhatsApp-style layout, proportions, doodle wallpaper, bubble tails, and ticks",
            "Floating green action button (FAB) to start a new chat or open Global Chat",
            "Instagram-style Status tab with horizontal gradient story rings & story cards",
            "Dedicated Updates tab with Check for Updates at top and full version history below",
            "Full animation parity between Legacy and Modern editions"
        ),
        removed = listOf(
            "Voice & Video Call buttons and call overlay (removed for now)"
        ),
        fixed = listOf(
            "Long-press message menu and selection highlight polish",
            "Consistent crossfade image transitions on Legacy devices",
            "Exact WhatsApp dark/light color balance and inline timestamps"
        )
    ),
    VersionChangelogEntry(
        version = "1.4.0",
        date = "Dec 30, 2026",
        title = "Formal Redesign & Vector Ticks",
        added = listOf(
            "Vector-drawn overlapping double ticks (SENT / DELIVERED / READ blue)",
            "Animated 3-dot typing indicator bubble inside chats",
            "Waveform voice message player and animated poll progress bars",
            "Morphing Mic ↔ Send button with pulsing record timer"
        ),
        fixed = listOf(
            "Formal elevation, dividers, and rounded dialog polish",
            "Smooth slide transitions when opening and closing conversations"
        )
    ),
    VersionChangelogEntry(
        version = "1.3.0",
        date = "Dec 30, 2026",
        title = "Built-In In-App Self-Updater",
        added = listOf(
            "Native GitHub Releases update checker with edition filtering",
            "Streaming APK download with live % and MB progress bar",
            "In-place APK installer via FileProvider with ZIP header validation",
            "Avatar notification dot when a newer version is available"
        )
    ),
    VersionChangelogEntry(
        version = "1.2.0",
        date = "Dec 30, 2026",
        title = "Unified Username + Password Auth",
        added = listOf(
            "Password-locked Username + Password login & auto-signup via Supabase Auth",
            "Show/hide password toggle and remembered last username"
        ),
        removed = listOf(
            "Google Sign-In and androidx.browser OAuth dependency"
        ),
        fixed = listOf(
            "Cleaner error messages for wrong password and Supabase email settings"
        )
    ),
    VersionChangelogEntry(
        version = "1.1.0",
        date = "Dec 29, 2026",
        title = "Power Messaging Update",
        added = listOf(
            "Swipe-to-reply with haptics and double-tap heart reactions",
            "Pinned messages banner, jump-to-quote highlight, and rich text formatting",
            "Voice note playback speed (1x / 1.5x / 2x), 5 wallpapers, and text size setting",
            "Per-chat drafts, local notifications, Share Target, and chat transcript export",
            "Searchable Starred tab, message info timestamps, and live Realtime status dot"
        )
    ),
    VersionChangelogEntry(
        version = "1.0.1",
        date = "Dec 27, 2026",
        title = "Universal Android 7–15 Compatibility",
        fixed = listOf(
            "Enabled minSdk 24 and both armeabi-v7a + arm64-v8a on Modern Edition",
            "Fixed Modern Edition install failure on Vivo Y91 (Android 8.1)"
        )
    ),
    VersionChangelogEntry(
        version = "1.0.0",
        date = "Dec 26, 2026",
        title = "Initial Native Android Release",
        added = listOf(
            "Native Kotlin + Jetpack Compose client connected to live Supabase backend",
            "Global Chat, private DMs, polls, GIFs, media uploads, voice notes, and status updates",
            "Separate Legacy (low-RAM) and Modern (high-spec) tuned editions"
        )
    )
)

val StatusThemeColors = listOf(
    0xFF005C4BL,
    0xFF1D4ED8L,
    0xFF6D28D9L,
    0xFFB45309L,
    0xFF334155L
)

fun parseIsoTimestamp(iso: String): Long {
    val raw = iso.trim()
    if (raw.isBlank() || raw == "null") return System.currentTimeMillis()
    val normalized = raw.replace(' ', 'T').let { s ->
        // Normalize "+00" or "-05" to "+00:00" / "-05:00"
        when {
            Regex("""[+-]\d{2}$""").containsMatchIn(s) -> "$s:00"
            Regex("""[+-]\d{2}:\d{2}$""").containsMatchIn(s) || s.endsWith("Z", ignoreCase = true) -> s
            else -> "${s}Z"
        }
    }
    return try {
        java.time.OffsetDateTime.parse(normalized).toInstant().toEpochMilli()
    } catch (_: Exception) {
        try {
            java.time.Instant.parse(normalized).toEpochMilli()
        } catch (_: Exception) {
            try {
                java.time.LocalDateTime.parse(raw.replace(' ', 'T')).toInstant(java.time.ZoneOffset.UTC).toEpochMilli()
            } catch (_: Exception) {
                System.currentTimeMillis()
            }
        }
    }
}
