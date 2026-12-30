# Xenon Legacy Edition — Built for Old & Budget Android Devices

**Package:** `app.xenon.android`  
**Version:** `1.3.0-legacy`  
**Supported OS:** Android 7.0 Nougat through Android 15 (`minSdk 24`, `targetSdk 35`) — *tuned specifically for Android 7–9 and low-RAM devices*  
**Architectures:** `armeabi-v7a` (32-bit ARM) and `arm64-v8a` (64-bit ARM)  
**APK File:** `Xenon-v1.3.0-Legacy-OldDevices.apk`  
**Web App:** [xenon-lemon.vercel.app](https://xenon-lemon.vercel.app/)

---

## Overview

Xenon Legacy Edition is a dedicated, memory-conscious, R8-shrunk native Android build of **Xenon** tuned specifically for older and entry-level smartphones—such as the **Vivo Y91 / Y91i**, **Vivo Y90**, **Redmi 7A / 8A**, **Realme C2 / C3**, **Samsung Galaxy J-series / M01**, and similar devices powered by **2 GB to 3 GB of LPDDR3/LPDDR4 RAM**, **16 GB to 32 GB of eMMC 5.1 flash storage**, and **entry-level octa-core Cortex-A53 chipsets** (MediaTek Helio P22/A22, Qualcomm Snapdragon 425/439, etc.). Both **Legacy** and **Modern** editions install and run on **all Android 7.0–15 devices** (`armeabi-v7a` + `arm64-v8a`); this build simply prioritizes low RAM, small storage footprint, and smooth frame pacing on older hardware.

Many modern chat apps either refuse to install on older Android versions or quickly become sluggish, drain battery, and crash with `OutOfMemoryError` when loading photos, animated GIFs, or video attachments. Rather than stripping down features or serving a degraded web wrapper, **Xenon Legacy Edition keeps 100% of Xenon's full native feature set** while tuning every layer of memory management, image decoding, rendering, storage footprint, and network reconnection specifically for constrained hardware.

---

## What Makes Legacy Edition Different

### 1. Universal Compatibility (`minSdk 24` + Core Library Desugaring)
Both Legacy and Modern editions share a universal **Android 7.0 (API 24)** baseline with **Android Core Library Desugaring (`desugar_jdk_libs`)** so modern `java.time` timestamp parsing for Supabase ISO-8601 dates runs natively and reliably on Android 7.0, 7.1, 8.0, 8.1 (like the Vivo Y91 on Funtouch OS 4.5), 9.0, and up through Android 15. Both `armeabi-v7a` and `arm64-v8a` native libraries are packaged while emulator-only `x86` and `x86_64` binaries are stripped to conserve precious internal storage.

### 2. Half-RAM Image Decoding (`RGB_565` & Tight Cache Caps)
On a 2 GB RAM phone where the operating system, Funtouch/MIUI launcher, and Google Play Services already occupy over half the available memory, default image caching can quickly starve an app. Legacy Edition tunes Coil's `ImageLoader` specifically for small heaps:
- **Bitmap Format:** Uses `Bitmap.Config.RGB_565` (`allowRgb565 = true`) for opaque photos and avatars—consuming **2 bytes per pixel instead of 4 bytes**, cutting photo RAM usage roughly in half.
- **Memory Cache Cap:** Capped at **12% of the app heap** instead of the default 25%, leaving generous headroom for Compose layout, WebSockets, and audio/video codecs.
- **Disk Cache Cap:** Limited to **40 MB** so the app never quietly bloats a 16 GB or 32 GB eMMC storage chip.
- **Zero Fade Overhead:** Crossfade animations are disabled (`crossfade(false)`) so images snap into view immediately without triggering multi-frame alpha blending on older PowerVR GE8320 or Adreno 505 GPUs.
- **Safe GIF Decoding:** Uses `ImageDecoder` on Android 9+ and automatically falls back to Coil's compatible `GifDecoder` on Android 7.0–8.1 so animated GIFs play reliably on every supported device.

### 3. Streaming Uploads (No More Video `OutOfMemoryError` Crashes)
A common cause of instant crashes on 2–3 GB RAM devices is loading an entire picked video, audio clip, or PDF into a byte array in memory before uploading it. Xenon Legacy Edition **never calls `readBytes()` on large attachments**:
- Videos, audio files, GIFs, and documents are **streamed directly from Android's `ContentResolver` in 16 KB chunks** through a custom OkHttp `RequestBody` straight to Supabase Storage.
- Photos are first inspected using `inJustDecodeBounds = true` directly on an `InputStream`, subsampled during decode (`inSampleSize`), resized to **`1024px` max dimension** (avatars **`320px`**), and compressed to JPEG quality **`74`** (`78` for avatars). This keeps upload times snappy on 3G/4G connections, avoids memory spikes when capturing from a 13 MP rear camera, and ensures fast rendering on both sender and receiver phones.

### 4. Smooth 60 FPS Scrolling on Entry-Level GPUs
Scrolling through long message histories in Jetpack Compose can stutter on Cortex-A53 cores if expensive drawing work runs on every frame. Legacy Edition minimizes per-frame CPU/GPU overhead through:
- **R8 Code Minification & Resource Shrinking:** Removes unused Material icons, debug assertions, slot-table checks, and dead bytecode, dramatically shrinking `.dex` size so cold startup from eMMC 5.1 flash storage is fast and lean.
- **Cached Wallpaper Pattern (`drawWithCache`):** The subtle dotted chat background computes its coordinates once per size change with a relaxed `30dp` grid step instead of recalculating hundreds of `drawCircle` calls on every frame.
- **Hoisted Regex Parsing:** URL detection inside message bubbles uses a single shared `Regex` instance instead of compiling a new pattern per visible message.
- **Lighter Background Timers:** The typing indicator sweeper skips work whenever no one is typing and ticks every `2500 ms` instead of `1500 ms`.

### 5. Battery-Friendly Realtime Reconnection
Older phones often experience spotty cellular signal handoffs between 4G, 3G, and Wi-Fi. Instead of aggressively reconnecting every few seconds and draining battery, Legacy Edition uses **exponential WebSocket backoff (`2s → 4s → 8s → 16s → 30s` max)** with a 25-second Phoenix heartbeat. Once connectivity returns, it resets immediately and seamlessly re-subscribes to messages, profiles, online presence, and typing broadcasts.

---

## Full Feature List (100% Parity with Modern Edition)

Every single feature from the Xenon web app and Modern Edition is included without compromise:

- **Username + Password Login (No Google Required)** — Pick any username (`3–20` chars) and password (`6+` chars) to log in right away. New usernames are created automatically and password-locked; wrong passwords are always blocked.
- **Global Chat & Private Direct Messages** — Real-time sync via Supabase (`messages`, `profiles`), live online dots, last-seen timestamps, and `typing...` indicators.
- **Rich Message Tools** — Replies/quotes, forwarding to Global Chat or any contact, copy, star/unstar, edit own messages, delete for everyone, clickable URLs, double-check ticks, and date separators (`TODAY`, `YESTERDAY`, date).
- **Chat Management** — Pin/unpin chats, mute/unmute notifications, archive/unarchive chats, block/unblock contacts, local clear chat, global search, `All / Unread / Online` filter pills, and in-chat message search.
- **Interactive Polls** — Create multi-option polls and vote in real time with visual progress bars and percentage counters.
- **Media, Camera, GIFs & Voice** — Send photos, videos, audio, documents, live camera captures, trending/searchable GIPHY GIFs, and hold-to-record AAC voice messages with inline playback.
- **Status Updates** — Publish text statuses in five Xenon colors or upload photo statuses, with a 6-second fullscreen story viewer.
- **Profile, Privacy & Themes** — Edit display name, bio, and profile photo; toggle online status visibility; switch between Dark and Light modes; and view the Admin Directory (for admin accounts).
- **Pulsing Call Overlay** — Encrypted Voice/Video call UI matching the web experience.
- **v1.1.0–v1.3.0 Highlights:** Built-in **In-App Updater** (`Profile & Settings → App Updates`) with live progress bar, edition filtering, and native APK installer; Google Sign-In completely removed (instant native Username + Password auth, zero browser dependency); swipe-to-reply with haptics; double-tap ❤️ quick reactions; pin messages to chat header; tap quoted reply to jump & highlight; rich text formatting (`*bold*`, `_italic_`, `~strike~`, `` `code` ``); voice playback speed (`1x` / `1.5x` / `2x`); 5 custom chat wallpapers; adjustable text size (`Small` / `Normal` / `Large`); per-chat saved drafts; native incoming message notifications; Android Share Target (`ACTION_SEND` text & images); chat transcript export; searchable Starred messages; message info timestamps/reaction count; and live Realtime connection indicator dot.

---

## Installation Instructions

1. Download **`Xenon-v1.3.0-Legacy-OldDevices.apk`** on your Android device.
2. Tap the downloaded APK file to open the installer. If prompted, enable **Install unknown apps** for your browser or file manager.
3. Tap **Install**, launch **Xenon**, pick a **username + password**, and tap **Continue**.
4. **Future updates:** Open **Profile & Settings → App Updates** inside Xenon whenever a dot appears on your avatar to download and install bug fixes directly—no need to visit GitHub again!

If you are installing on a **Vivo / Funtouch OS** device and want uninterrupted real-time messages while Xenon is open or recently switched away, check **Settings → Battery → High background power consumption** and allow Xenon if needed.

---

## Who Should Choose Legacy vs. Modern?

Pick **Legacy Edition** if your phone runs **Android 7, 8, or 9**, uses a **32-bit ARM OS**, has **2–3 GB of RAM**, has limited **16–32 GB storage**, or you notice lag in heavier modern messaging apps. If you have a newer 64-bit phone on **Android 10 or above** with 4 GB+ RAM, install **Xenon Modern Edition** for sharper image fidelity and larger media caches.

---

## Use Xenon on the Web & Stay Tuned for Updates

Want to message from your laptop or desktop too? Open the **Xenon Web App** at [xenon-lemon.vercel.app](https://xenon-lemon.vercel.app/) — your messages, profiles, polls, statuses, and media stay synced in real time with Android.

**Updates will keep rolling out regularly** with fixes, further speed optimizations for older phones, and new features. Starting with `v1.3.0`, grab them straight inside **Xenon → Profile & Settings → App Updates** (or on the [Releases page](https://github.com/azasticmaxxer/xenon-android/releases)).
