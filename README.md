# Xenon for Android

**Xenon for Android** is a native Kotlin and Jetpack Compose messaging client built for speed, reliability, and parity with the Xenon web experience (`xenon-lemon.vercel.app`). It connects directly to the live Supabase backend—sharing the exact same user profiles, Global Chat room, private direct messages, interactive polls, status updates, attachments, online presence, and real-time typing indicators across Android, desktop, and web.

To give every phone the best possible experience without sacrificing features, Xenon ships in **two separate, purpose-tuned release editions** compiled from the same unified codebase:

## Direct APK Downloads (v1.9.0)

**Both editions install and run on Android 7.0 through Android 15 (`minSdk 24`, `armeabi-v7a` + `arm64-v8a`)** — including the **Vivo Y91**! Both builds have **100% identical features and animations**; Legacy only tunes memory/image/cache limits for older devices:

- **Legacy Edition (Optimized for Old / Low-RAM Devices like Vivo Y91):** [Download `Xenon-v1.9.0-Legacy-OldDevices.apk`](https://raw.githubusercontent.com/azasticmaxxer/xenon-android/main/releases/Xenon-v1.9.0-Legacy-OldDevices.apk) · [Full Description](docs/LEGACY_EDITION.md)
- **Modern Edition (Optimized for New / High-Spec Devices, still runs on Android 7.0+):** [Download `Xenon-v1.9.0-Modern-NewDevices.apk`](https://raw.githubusercontent.com/azasticmaxxer/xenon-android/main/releases/Xenon-v1.9.0-Modern-NewDevices.apk) · [Full Description](docs/MODERN_EDITION.md)

> **Already on `v1.5.0–v1.8.0`?** Open the **Updates** tab inside Xenon and tap **Check for updates** to install `v1.9.0` right from the app!

### What's New in v1.9.0 (Media/PFP Upload Fix & Account Credentials)
- **Change Username & Password (`Profile & Settings → Username & Password`):** Update your username, your password, or both at once. Syncs directly to Supabase Auth (`PUT /auth/v1/user`) and `profiles` so your new credentials work immediately on any other device.
- **Fixed Image, Video, Status Photo & Profile Photo Uploads:** Uses a single-pass temporary file copy (`copyUriToTempFile`) so Android `content://` URIs never fail on double-open, sends exact `Content-Length` to Supabase Storage instead of chunked transfers, falls back from `RGB_565` → `ARGB_8888` → raw file upload if compression fails, and retries once with a fresh JWT on `401`.
- **Avatar Upload Spinner & Error Toasts:** Shows a progress spinner directly on the profile avatar inside Settings during PFP uploads and surfaces any `insertMessage` failure as a toast.

### What's New in v1.8.0 (Critical Visual Fix)
- **Fixed Invisible Sent & Received Message Bubbles:** Replaced the non-convex `Outline.Generic` bubble shape (which caused Android 8.1 / Vivo Y91 HWUI to silently drop every first-in-group bubble!) with a convex `RoundedCornerShape` + crisp sibling `Canvas` speech-bubble tail—same exact WhatsApp look, 100% visible on every Android version.
- **Fixed Zalgo / Excessive Unicode Names Overflowing:** Added `sanitizeDisplayName()` to strip stacked Unicode combining marks & zero-width/bidi abuse characters from display names, usernames, and bios so names stay crisp, single-line, and contained inside chat rows, headers, stories, and quoted replies.
- **Fixed Typing Indicator Bubble:** Updated the 3-dot animated typing bubble to use the same convex-safe shape + tail.

### What's New in v1.7.0 (Deep-Scan Blank Chat Fix)
- **Race-Free Message Merging:** `refreshData()` merges server messages with realtime messages by ID instead of overwriting in-flight messages.
- **Forced JWT Refresh on 401 + Fallback Query:** Retries with a fresh token on expired JWT instead of failing silently, and falls back to plain `select=*` if the embedded `profiles(...)` join fails.
- **Auto-Healing `clearedAt` + Unhide Button:** Automatically clears already-saved future `clearedAt` timestamps from older builds and shows a **"Show hidden messages"** button if a chat filter ever hides real messages.
- **15-Second Background Catch-Up Sync:** Periodically syncs while authenticated so dropped cellular/Wi-Fi WebSocket frames on phones like the Vivo Y91 never leave chats missing messages.
- **Instant Scroll & Sync Error Banner:** Scrolls straight to the bottom on chat open, displays a retry bar on network errors, and guards against huge Zalgo display names.

### What's New in v1.6.0 (Bug Fix Release)
- **Fixed Incoming Messages Missing Inside Chats:** Realtime messages are now inserted into state **immediately** before fetching unknown sender profiles (no more silent drops on slow/failed profile fetches).
- **Fixed PostgREST 1000-Row Cutoff:** Now fetches the latest 500 messages descending (`order=created_at.desc&limit=500`) and reverses, so newest messages never get cut off.
- **Fixed `clearChat` Clock Skew:** Stores the latest server message timestamp instead of the phone's local clock so future messages are never hidden when a phone clock runs ahead.
- **Automatic Resync & Sorting:** Keeps messages strictly sorted by `createdAtMs`, hardens Postgres/ISO timestamp parsing, and automatically resyncs missed messages on WebSocket reconnect, app resume, and chat open.

### What's New in v1.5.0
- **1:1 WhatsApp-Style UI Mask:** Exact WhatsApp Android header, bottom tabs, rounded pill search bar, filter chips (`All` / `Unread` / `Online`), chat row proportions, **vector doodle wallpaper**, speech-bubble tails, inline timestamps, vector double ticks (`SENT` / `DELIVERED` / `READ`), and floating pill composer bar.
- **Floating Green Action Button (FAB):** Tap the rounded-square green button on Chats to pick any contact or jump into Global Chat; tap the camera FAB on Status to post a story.
- **Instagram-Style Status Tab:** Horizontal scrollable Stories strip with vibrant gradient rings, `Your story` `+` badge, story preview cards, and a full-screen Story Viewer with gradient header scrim and `@username`.
- **Dedicated Updates Tab:** Top **Check for updates** card (with live download progress bar & one-tap install) plus complete **Version History** (`v1.5.0` → `v1.0.0`) showing **Added**, **Removed**, and **Fixed** for every release.
- **Calls Removed for Now:** Removed voice & video call buttons and call overlay from chats.
- **Identical Animations on Legacy & Modern:** Enabled crossfade and full animation parity on both editions.

### What's New in v1.4.0
- **Exact WhatsApp-Style Double Ticks (`SENT` / `DELIVERED` / `READ`):** Custom vector-drawn overlapping checkmarks inside every outgoing bubble **and** inline in the chat list—with smooth animated transition to WhatsApp blue (`#53BDEB` dark / `#34B7F1` light).
- **WhatsApp Speech-Bubble Tails & Inline Timestamps:** Authentic corner tails on grouped messages, subtle elevation shadows, inline bottom-right timestamps + ticks inside bubbles, and translucent dark pill badges on captionless photos/videos.
- **Formal, Executive Redesign:** Refined dark/light surface hierarchy, elevated Login card with gradient backdrop, rounded pill search bars, hairline dividers, formal empty states, overlapping reaction pills, clean quoted-reply accent bars, animated poll progress bars with checkmarks, and mini waveform voice players.
- **Smooth Animations Throughout:** Slide transitions between chat list and conversations, `Crossfade` tab switching, animated filter pills, animated 3-dot typing bubble, morphing Mic ↔ Send button with pulsing record halo & live timer, smooth expanding reply/attach/emoji/GIF drawers, spring reaction pop-ins, and animated jump-to-message highlights.

### What's New in v1.3.0
- **Built-In In-App Updater (`Settings → App Updates`):** Check for new bug fixes and updates directly inside Xenon without ever opening GitHub.
- **Edition-Aware Update Detection:** Legacy builds only offer Legacy updates; Modern builds only offer Modern updates—no accidental switches.
- **Live Notification Dot:** A subtle accent dot appears on your top-right avatar whenever a newer build is ready to install.
- **Streaming Download & Verification:** Downloads updates in 16 KB chunks with a live progress bar (`%` + MB), verifies the APK header before installing, and cleans up stale files automatically.
- **Native In-Place Upgrades:** Opens the Android package installer directly via `FileProvider` (with a one-time **"Install unknown apps"** guide on Android 8.0+). Your login, chats, and settings stay intact.

### What's New in v1.2.0
- **Google Sign-In Completely Removed — Username + Password Only:** Enter any username (`3–20` letters, numbers, or `_`) and a password (`6+` chars) to jump straight in. New usernames are created automatically and locked to that password; logging out and trying the same username with a different password is blocked securely by Supabase Auth bcrypt hashing.
- **No Browser Redirects or `androidx.browser` Dependency:** Even leaner native APK with instant in-app sign-in, show/hide password toggle, and saved last username.

### What's New in v1.1.0
- **Swipe-to-Reply & Haptic Feedback** — Swipe right on any bubble to reply instantly with subtle haptics on reply, send, and voice record.
- **Double-Tap to ❤️ React** — Double-tap any message to toggle a quick heart reaction.
- **Pin Messages to Chat** — Pin important messages to a clickable top banner that jumps straight to the message and highlights it.
- **Jump-to-Quote** — Tap any quoted reply preview inside a bubble to scroll directly to the original message with a flash highlight.
- **Rich Text Formatting** — Supports `*bold*`, `_italic_`, `~strikethrough~`, and `` `code` `` alongside clickable links.
- **Voice Note Speed Toggle** — Play voice messages at **`1x` / `1.5x` / `2x`** speed.
- **Custom Chat Wallpapers** — 5 built-in themes (Classic Dots, Solid Clean, Emerald Night, Midnight Indigo, Sunset Slate).
- **Adjustable Text Size** — Choose `Small`, `Normal`, or `Large` message text in Settings.
- **Per-Chat Draft Persistence** — Unsent drafts are saved automatically per conversation.
- **Native Message Notifications** — Incoming message alerts (with Android 13+ permission handling and mute/active-chat suppression) that open the exact chat when tapped.
- **Android Share Target** — Share text, links, or images from other apps straight into any Xenon chat.
- **Chat Export** — Export any conversation transcript as text via the Android Share Sheet.
- **Search Starred Messages** & **Message Info** (exact date/time + reaction count inside the action sheet).
- **Live Realtime Status Dot** — Green when connected, amber while reconnecting, plus edition & version badge in Settings.

## Web App

You can also use Xenon instantly on desktop or mobile in any browser — with all your chats, profiles, polls, statuses, and media synced in real time with Android:

- **Xenon Web App:** [xenon-lemon.vercel.app](https://xenon-lemon.vercel.app/)

## Ongoing Updates

Active development is underway! **New updates, performance improvements, and features will keep rolling out** for both the **Legacy** and **Modern** Android editions as well as the web app. Star or **Watch** this repository and check the [Releases page](https://github.com/azasticmaxxer/xenon-android/releases) regularly so you don't miss new builds.

| Feature / Spec | Legacy Edition (`legacy`) | Modern Edition (`modern`) |
| --- | --- | --- |
| **Supported Android Versions** | Android **7.0–15** (`minSdk 24`, `targetSdk 35`) | Android **7.0–15** (`minSdk 24`, `targetSdk 35`) |
| **CPU Architectures** | `armeabi-v7a` (32-bit) + `arm64-v8a` (64-bit) | `armeabi-v7a` (32-bit) + `arm64-v8a` (64-bit) |
| **Optimized For** | Older & budget phones (e.g., Vivo Y91/Y91i, Redmi 7A/8A, 2–3 GB RAM, eMMC 5.1) | Mid-range & flagship phones (Android 10+, 4–16 GB RAM, UFS storage, 90/120 Hz OLED) |
| **Image Decoding** | `RGB_565` (half bitmap RAM), no fade jank | Full `ARGB_8888`, smooth crossfade |
| **Image Upload Cap** | `1024px`, JPEG quality `74` (avatars `320px`) | `1600px`, JPEG quality `85` (avatars `512px`) |
| **Coil Memory / Disk Cache** | `12%` heap / `40 MB` disk | `25%` heap / `150 MB` disk |
| **WebSocket Backoff** | Exponential `2s → 30s` (battery-friendly) | Exponential `2s → 25s` |
| **Typing Sweeper Interval** | `2500 ms` | `1500 ms` |
| **Feature Parity** | **100% identical features** | **100% identical features** |

See the dedicated release descriptions for full details:
- [**Xenon Legacy Edition (Old Devices)**](docs/LEGACY_EDITION.md)
- [**Xenon Modern Edition (New Devices)**](docs/MODERN_EDITION.md)

---

## Core Features (Included in Both Editions)

- **Username + Password Auth (No Google or Email Required)** — Pick any username and password to jump in. New usernames are created automatically using Supabase Auth (real bcrypt hashing & JWT sessions), and returning usernames strictly reject wrong passwords.
- **Real-Time Messaging (Supabase Phoenix v1 WebSocket)** — Instant delivery for Global Chat and 1-on-1 direct messages, with live `INSERT`, `UPDATE`, and `DELETE` postgres change streams, online presence (`online_users`), last-seen timestamps, and throttled typing broadcasts (`typing_room`).
- **Complete Chat Controls** — Replies/quotes, message forwarding with searchable contact picker, copy to clipboard, star/unstar, edit for own text messages (`(edited)`), delete for everyone, pin/unpin chats, mute/unmute, archive/unarchive, block/unblock, and local clear chat.
- **Interactive Polls** — Create multi-option polls (`[POLL]{q, opts}`) with animated percentage bars, vote totals, and toggleable single-choice voting synchronized in real time via `reactions`.
- **Rich Media & Voice Notes** — Photos, videos, audio files, documents (streamed directly without loading huge files into RAM), live camera capture via `FileProvider`, animated **GIFs via GIPHY** search & trending, and hold-to-record **AAC voice messages** with inline `MediaPlayer` playback.
- **Status Updates** — Publish text status updates using the five Xenon color themes or upload photo statuses, and view contact updates inside a fullscreen 6-second progress-bar story viewer.
- **Dark & Light Themes** — Exact color parity with the Xenon web CSS palette (`#111B21`, `#202C33`, `#0B141A`, `#005C4B`, `#00A884`, `#53BDEB`, `#F15C6D`), switchable instantly from the top bar or settings.
- **Admin Directory** — Admins can inspect total registered users, live online counts, and user availability in real time.

---

## Tech Stack & Architecture

- **Language & UI:** Kotlin 1.9.24, Jetpack Compose, Material 3, Compose BOM `2024.09.00`
- **Networking & Realtime:** OkHttp 4.12.0 (REST + Phoenix v1 WebSocket + streaming `RequestBody` uploads)
- **Media Loading:** Coil 2.7.0 (`coil-compose` + `coil-gif` with `ImageDecoder` on API 28+ and `GifDecoder` fallback on API 24–27)
- **Authentication:** Native Supabase GoTrue password grant & auto-signup (zero browser redirects)
- **Build & Shrinking:** Gradle 8.8, AGP 8.5.2, R8 code minification, resource shrinking, `coreLibraryDesugaring` for `java.time` on Android 7.0–7.1

### Project Structure

```text
app/src/main/java/app/xenon/android/
├── XenonApp.kt                 # Edition-aware Coil ImageLoader configuration
├── MainActivity.kt             # Edge-to-edge host, share target, modals
├── XenonViewModel.kt           # Unified state, auth, messaging, uploads, realtime
├── data/
│   ├── AppUpdater.kt           # Native GitHub Releases self-updater & installer
│   ├── Models.kt               # Domain models matching Supabase schema
│   ├── PrefsStore.kt           # Session, last username, theme, and chat prefs
│   ├── SupabaseClient.kt       # Auth, PostgREST, streaming Storage, GIPHY client
│   └── SupabaseRealtime.kt     # Phoenix v1 WebSocket with exponential backoff
└── ui/
    ├── theme/XenonTheme.kt     # Dark & Light Xenon color palettes
    ├── components/
    │   ├── CommonComponents.kt # Avatars, formatted/linkified text, polls, voice player
    │   └── Overlays.kt         # Action sheets, dialogs, status & media viewers, call UI
    └── screens/
        ├── LoginScreen.kt      # Splash & Username + Password login screen
        ├── MainScreen.kt       # Chats, Status, Starred, Archived tabs
        └── ChatScreen.kt       # Message feed, wallpaper cache, composer, pickers
```

---

## Building from Source

1. Copy `xenon.properties.example` to `xenon.properties` and fill in your Supabase URL, publishable key, and optional GIPHY key:
   ```properties
   SUPABASE_URL=https://your-project-ref.supabase.co
   SUPABASE_PUBLISHABLE_KEY=sb_publishable_your_key_here
   GIPHY_API_KEY=your_giphy_api_key_here
   ```
2. In **Supabase Dashboard → Authentication → Sign In / Providers → Email**, make sure **Enable Email provider** is ON and **Confirm email** is turned **OFF** so new usernames log in instantly.
3. Build either or both R8-shrunk release APKs:
   ```bash
   gradle assembleLegacyRelease assembleModernRelease
   ```
   *(Provide your own keystore via `xenon-release.jks` or `XENON_STORE_PASS` / `XENON_KEY_ALIAS` / `XENON_KEY_PASS` environment variables.)*

---

## License

Copyright © 2026 Xenon. All rights reserved.
