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
    val mutedUntil: Map<String, Long> = emptyMap(),
    val archived: Set<String> = emptySet(),
    val blocked: Set<String> = emptySet(),
    val reported: Set<String> = emptySet(),
    val noSoundChats: Set<String> = emptySet(),
    val noVibrateChats: Set<String> = emptySet(),
    val disappearingMs: Map<String, Long> = emptyMap(),
    val clearedAt: Map<String, Long> = emptyMap(),
    val pinnedMessages: Map<String, String> = emptyMap(),
    val seenMessages: Set<String> = emptySet()
) {
    fun isChatMuted(chatId: String, nowMs: Long = System.currentTimeMillis()): Boolean {
        val until = mutedUntil[chatId]
        if (until != null) {
            return until == Long.MAX_VALUE || until > nowMs
        }
        return chatId in muted
    }
}

enum class BubbleTheme(val label: String, val darkOut: Long, val lightOut: Long, val darkAccent: Long, val lightAccent: Long) {
    WHATSAPP("WhatsApp Green", 0xFF144D37L, 0xFFD9FDD3L, 0xFF21C063L, 0xFF1DAB61L),
    OCEAN("Ocean Blue", 0xFF0B4F6CL, 0xFFD4ECFDL, 0xFF38BDF8L, 0xFF0284C7L),
    VIOLET("Royal Violet", 0xFF3B1F6EL, 0xFFE9DDFEL, 0xFFA78BFAL, 0xFF7C3AEDL),
    AMBER("Sunset Amber", 0xFF6B3A0AL, 0xFFFEECC8L, 0xFFFBBF24L, 0xFFD97706L)
}

enum class DisappearingTimer(val label: String, val durationMs: Long) {
    OFF("Off", 0L),
    H24("24 hours", 24L * 60 * 60 * 1000),
    D7("7 days", 7L * 24 * 60 * 60 * 1000),
    D90("90 days", 90L * 24 * 60 * 60 * 1000);

    companion object {
        fun fromMs(ms: Long): DisappearingTimer = values().find { it.durationMs == ms } ?: OFF
    }
}

enum class MuteDuration(val label: String, val durationMs: Long) {
    H8("8 hours", 8L * 60 * 60 * 1000),
    W1("1 week", 7L * 24 * 60 * 60 * 1000),
    ALWAYS("Always", -1L)
}

enum class UploadQuality(val label: String, val maxDim: Int, val quality: Int) {
    DATA_SAVER("Data Saver", 720, 62),
    STANDARD("Standard", 1280, 78),
    HD("HD Quality", 2048, 92)
}

enum class StatusPrivacy(val label: String) {
    EVERYONE("Everyone"),
    CONTACTS_EXCEPT("Hide from selected")
}

enum class ChatWallpaper(val label: String, val darkBg: Long, val lightBg: Long, val showDots: Boolean) {
    CLASSIC_DOTS("Classic Doodle", 0xFF0B141AL, 0xFFEFEAE2L, true),
    SOLID("Solid Clean", 0xFF0E161CL, 0xFFF3F0E9L, false),
    EMERALD("Emerald Night", 0xFF061B18L, 0xFFE1F3EEL, true),
    INDIGO("Midnight Indigo", 0xFF0C1224L, 0xFFE6EAF7L, true),
    SLATE("Sunset Slate", 0xFF1A1423L, 0xFFF4EBF0L, true),
    CUSTOM_PHOTO("Custom Photo", 0xFF0B141AL, 0xFFEFEAE2L, false)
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

enum class MainTab { CHATS, STATUS, STARRED, UPDATES, ARCHIVED, SETTINGS }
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
        version = "1.14.2",
        date = "Jan 2, 2027",
        title = "Sticky Blue Read-Receipt Ticks Fix",
        fixed = listOf(
            "Fixed blue double ticks turning back to grey when the other person goes offline — seen message IDs are now saved permanently per account in PrefsStore"
        )
    ),
    VersionChangelogEntry(
        version = "1.14.1",
        date = "Jan 2, 2027",
        title = "Xenon AI Improvements & Username Fixes",
        added = listOf(
            "Improved Xenon AI conversational tone and custom character/roleplay support",
            "Built-in content moderation and safety filters for Xenon AI"
        ),
        fixed = listOf(
            "Moved Xenon AI strictly to position #1 at the very top of Chats for everyone (even above the Archived row)",
            "Added fallback when Supabase returns HTTP 429 email rate limit on username changes (updates auth metadata + profiles.username directly)",
            "Allowed fullstop/period (.) inside usernames (letters, numbers, . or _)"
        )
    ),
    VersionChangelogEntry(
        version = "1.14.0",
        date = "Dec 31, 2026",
        title = "Xenon AI, @Xenon Mentions, Clear Ticks & Username Bug Fix",
        added = listOf(
            "Dedicated Xenon AI text-only chat pinned at the top (powered by Gemini 3.1 Flash Lite, saved locally)",
            "Type @x or @X in any chat to pop up @Xenon autocomplete and get live AI replies right inside the conversation",
            "New delivery states: 2 blue ticks (seen), 2 grey ticks (reached, not seen), and 'not reached' label when offline/undelivered"
        ),
        removed = listOf(
            "Global Chat row removed from the Chats list",
            "All external web-app links and references removed from the repository"
        ),
        fixed = listOf(
            "Fixed HTTP 400 invalid-email error when renaming usernames on legacy accounts by falling back to updating auth metadata and profiles.username"
        )
    ),
    VersionChangelogEntry(
        version = "1.13.0",
        date = "Dec 31, 2026",
        title = "Exact Modern WhatsApp UI Match",
        added = listOf(
            "Updated dark palette to exact modern WhatsApp tones (#0B1014 background, #1F272A cards/bubbles, #144D37 outgoing green, #21C063 accent)",
            "Floating WhatsApp-style emoji reaction pill bar with '+' button + horizontal quick-action icon toolbar on long-press",
            "Outlined filter chips (All / Unread with live count / Online) and dark high-contrast icon on the bright green FAB & Send button",
            "Centered 104dp Contact Info avatar with horizontal rounded-pill action row (Mute / Clear / Block)"
        )
    ),
    VersionChangelogEntry(
        version = "1.12.1",
        date = "Dec 31, 2026",
        title = "Curvier WhatsApp Bubbles & Restored App Icon",
        fixed = listOf(
            "Restored the original v1.11.0 app icon without the extra adaptive border resize",
            "Made message bubbles and typing indicator noticeably curvier (16dp corners) and rounded the composer pill box (26dp) for a smoother WhatsApp feel",
            "Cleaned up repository descriptions, docs, and release notes"
        )
    ),
    VersionChangelogEntry(
        version = "1.12.0",
        date = "Dec 31, 2026",
        title = "Full WhatsApp Animation Pack & Motion Polish",
        added = listOf(
            "Spring morphing FAB transitions between Chats, Status, Updates, and Settings",
            "Bouncy filter chips (All / Unread / Online) and animated search clear button",
            "Subtle breathing pulse animation on online indicator dots",
            "45° rotating attachment paperclip icon when toggling the WhatsApp attachment drawer",
            "Spring-scaling Send button with animated color & gentle arrow nudge when typing",
            "Animated reaction count & color transitions with haptic tap feedback",
            "Smooth slide/fade typing indicator bubble and bouncy scroll-to-bottom FAB",
            "Upgraded full-width parallax push/pop screen transitions (FastOutSlowInEasing)"
        )
    ),
    VersionChangelogEntry(
        version = "1.11.1",
        date = "Dec 31, 2026",
        title = "Screenshot Polish: Full-Bleed Icon, Slim Composer & WhatsApp Attachment Sheet",
        removed = listOf(
            "Duplicate Settings and Check updates entries from the top-right 3-dot overflow menu"
        ),
        fixed = listOf(
            "Launcher icon now fills the entire circle/squircle edge-to-edge with full-bleed mipmaps and Android adaptive icon XMLs (#0A101E background)",
            "Slimmed down the message composer bar height and bottom padding to match WhatsApp proportions",
            "Moved the attachment drawer below the composer bar with a drag handle and modern WhatsApp 2-row rounded-pill outline chips"
        )
    ),
    VersionChangelogEntry(
        version = "1.11.0",
        date = "Dec 31, 2026",
        title = "New App Icon, Formal Google Chat Experience & Settings Tab",
        added = listOf(
            "New official Xenon app icon across all launcher sizes and branding",
            "Classic WhatsApp-style silhouette default profile picture",
            "Dedicated Settings tab in the bottom navigation bar (cleanly separated from Updates)",
            "Refined formal typography and Google Chat-style messaging composer and spacing",
            "Upgraded floating long-press emoji reaction bar and formal message action sheet"
        ),
        removed = listOf(
            "Voice message recording button and audio hold-to-record UI",
            "Duplicate App Updates row inside Settings (now solely in the Updates tab)"
        )
    ),
    VersionChangelogEntry(
        version = "1.10.0",
        date = "Dec 31, 2026",
        title = "Custom WhatsApp Wallpapers, Animations, App Lock & Power Pack",
        added = listOf(
            "Custom WhatsApp chat background picker (choose any gallery photo) with adjustable wallpaper dim slider",
            "4 Bubble Themes (WhatsApp Green, Ocean Blue, Royal Violet, Sunset Amber)",
            "Upgraded WhatsApp animations: message pop-in/slide-up, spring swipe-to-reply bounce, animated reaction chips, smooth tab/filter transitions, and jump-to-quote pulse",
            "Image & video preview before sending with caption box and 90° rotate button",
            "HD / Standard / Data Saver upload quality toggle",
            "Status Story Replies (DM quoting the story) and Status Audience Privacy (Everyone / Hide from selected)",
            "Built-in Stickers tab inside the composer alongside GIFs",
            "Disappearing Messages per chat (Off / 24h / 7d / 90d) and Mute Duration options (8h / 1w / Always)",
            "App Lock (4-digit PIN with optional lock on reopen) inside Profile & Settings",
            "Privacy toggles: Read Receipts (blue ticks) & Online Status visibility",
            "Report User action, Delete Account option, and per-chat Sound & Vibration toggles",
            "Inline Notification Reply straight from the Android notification shade",
            "In-chat search match counter with ▲ / ▼ jump buttons",
            "Chat export in both .txt and .json formats, plus clickable Link Preview cards in messages",
            "WhatsApp-style max 3 pinned chats limit"
        )
    ),
    VersionChangelogEntry(
        version = "1.9.0",
        date = "Dec 31, 2026",
        title = "Images, Videos & Profile Photo Upload Fix",
        added = listOf(
            "Change Username & Password (either one or both) under Profile & Settings → Username & Password — syncs directly with Supabase Auth so the new credentials work on other devices",
            "Loading spinner on profile avatar inside Settings while uploading a new profile photo"
        ),
        fixed = listOf(
            "Single-pass local temp file copy for picked images, videos, documents, and PFPs (fixes double-open URI failures on Android 7–9 devices)",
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
            "Fixed first-in-group messages (both sent and received) rendering invisible on Android 7–9 devices by replacing non-convex Outline.Generic bubble clip/shadow with convex RoundedCornerShape + sibling Canvas tail",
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
            "Fixed Modern Edition install failure on older Android 8.1 devices"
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
