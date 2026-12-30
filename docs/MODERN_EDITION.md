# Xenon Modern Edition — Built for New & Flagship Android Devices

**Package:** `app.xenon.android`  
**Version:** `1.3.0-modern`  
**Supported OS:** Android 7.0 Nougat through Android 15 (`minSdk 24`, `targetSdk 35`) — *tuned specifically for Android 10–15 and high-spec devices*  
**Architectures:** `armeabi-v7a` (32-bit ARM) and `arm64-v8a` (64-bit ARM)  
**APK File:** `Xenon-v1.3.0-Modern-NewDevices.apk`  
**Web App:** [xenon-lemon.vercel.app](https://xenon-lemon.vercel.app/)

---

## Overview

Xenon Modern Edition is the high-fidelity native Android release of **Xenon**, tuned specifically for newer smartphones running **Android 10, 11, 12, 13, 14, or 15** with **4 GB to 16 GB of RAM**, fast **UFS 2.2/3.1/4.0 storage**, high-resolution **1080p/1440p OLED or AMOLED displays**, and **90 Hz / 120 Hz adaptive refresh rates** — while still **installing and running on ALL Android 7.0+ phones (`armeabi-v7a` + `arm64-v8a`), including older devices like the Vivo Y91!**

Because this edition lifts the conservative memory caps used on the Legacy build, it delivers **higher visual fidelity**, **larger instant-load media caches**, **sharper image uploads**, and **faster real-time responsiveness**—while staying 100% feature-identical and protocol-compatible with both Xenon Legacy Edition and the Xenon web app.

---

## What Makes Modern Edition Different

### 1. Universal Compatibility, Tuned for Modern Android (`minSdk 24`, Optimized for Android 10+)
Starting with **v1.0.1**, Modern Edition supports **Android 7.0 through Android 15** with both **`armeabi-v7a` and `arm64-v8a`** native libraries (so it installs cleanly even on older 32-bit/Android 8.1 phones like the Vivo Y91!), while optimizing its runtime pipeline for modern hardware:
- **Adaptive GIF & Image Decoding:** Uses Android's hardware-accelerated `ImageDecoder` automatically on Android 9+ (with seamless `GifDecoder` fallback on Android 7.0–8.1)—producing crisp detail and fluid animated GIF playback inside chat bubbles and the GIPHY picker.
- **Native Scoped Storage & Edge-to-Edge Polish:** Integrates seamlessly with Android 10–15 gesture navigation bars, `enableEdgeToEdge()`, dynamic keyboard resizing (`imePadding()`), and Android 15 system bar handling.
- **R8 Minification & Resource Shrinking:** Just like the Legacy Edition, Modern Edition compiles as a fully minified, resource-shrunk, signed release build—eliminating debug slot-table checks, unused icons, and dead code for instant cold launches.

### 2. High-Fidelity `ARGB_8888` Rendering & Generous Caching
Modern phones have abundant RAM and ultra-fast flash storage, so Modern Edition removes the conservative memory caps used on older phones to prioritize visual crispness and instant media switching:
- **True 32-Bit Color (`ARGB_8888`):** Full 24-bit color plus 8-bit alpha channel eliminates subtle gradient banding on modern OLED displays—especially noticeable on dark-mode shadows, avatar edges, status backgrounds, and compressed photos.
- **25% Heap Memory Cache:** Keeps significantly more decoded avatars, photos, and GIF frames warm in RAM so scrolling rapidly through media-rich conversations stays silky smooth at 90–120 Hz.
- **150 MB Disk Cache:** Stores nearly 4× more cached media than the Legacy Edition, enabling near-instant viewing when reopening older conversations, status photos, or profile pictures without re-downloading over mobile data.
- **Smooth Crossfade Transitions:** Enables Coil's native `crossfade(true)` transition so newly fetched images fade in gracefully instead of popping abruptly.

### 3. Sharper Photo & Avatar Uploads
When you have a high-resolution camera and fast 4G/5G or Wi-Fi, over-compressing images wastes detail:
- **Chat & Status Photos:** Resized to a generous **`1600px` maximum dimension** and encoded at JPEG quality **`85`**—preserving sharp text in screenshots, fine textures in photography, and crisp readability when zoomed inside the fullscreen media viewer.
- **Profile Avatars:** Uploaded at **`512px`** resolution and JPEG quality **`88`**, ensuring profile pictures look crisp inside the Contact Info sheet, Admin Directory, and pulsing Call overlay.
- **Streaming Large File Uploads:** Videos, audio clips, GIFs, and documents still stream directly from `ContentResolver` in **16 KB chunks** via OkHttp `RequestBody`—never loading a 50–100 MB video file completely into memory, keeping RAM usage flat and predictable even while uploading large clips.

### 4. Snappier Real-Time Feel & Cached UI Rendering
Modern Edition pairs responsive real-time polling intervals with clean Compose drawing optimizations:
- **Faster Typing Sweeper (`1500 ms`):** Typing indicators vanish more promptly the moment a contact stops typing, matching the web app's exact responsiveness.
- **Tighter WebSocket Reconnect Ceiling (`25s` max):** Uses smart exponential backoff (`2s → 4s → 8s → 16s → 25s`) to recover quickly from elevator/Wi-Fi handoffs without hammering the Supabase Realtime server.
- **Cached Wallpaper Grid (`drawWithCache`):** Precomputes the classic Xenon `24dp` radial dot pattern once per layout size so message lists maintain locked high-refresh scrolling even during rapid flings.
- **Hoisted Regex Link Detection:** Compiles URL parsing once globally across the entire app instead of per chat bubble.

---

## Full Feature List (100% Parity with Legacy Edition)

Both editions share the exact same Jetpack Compose screens, Supabase Realtime protocol, and data schema so you can message seamlessly between new phones, old phones, desktop, and web:

- **Username + Password Login (No Google Required)** — Pick any username (`3–20` chars) and password (`6+` chars) to log in right away. New usernames are created automatically and password-locked; wrong passwords are always blocked.
- **Global Chat & Private Direct Messages** — Real-time sync powered by Supabase (`messages`, `profiles`), live online indicators, last-seen timestamps, and `typing...` broadcasts.
- **Complete Message Actions** — Quoted replies, searchable message forwarding (Global Chat or any contact), copy to clipboard, star/unstar, edit own text messages (`(edited)`), delete for everyone, clickable web links, double-check ticks, and smart date chips (`TODAY`, `YESTERDAY`, date).
- **Power Chat Management** — Pin/unpin chats, mute/unmute notifications, archive/unarchive, block/unblock contacts, clear chat locally, global chat search, `All / Unread / Online` filters, and in-chat message search.
- **Interactive Polls** — Create live polls with multiple options, animated percentage fill bars, and real-time synchronized voting.
- **Rich Media, Camera, GIFs & Voice Notes** — Photos, videos, audio clips, documents, native camera capture (`FileProvider`), searchable/trending GIPHY GIFs, and hold-to-record AAC voice messages with inline `MediaPlayer` controls and progress tracking.
- **Status Updates & Story Viewer** — Create text statuses across all five Xenon background themes or upload high-resolution photo statuses, and view updates with a smooth 6-second progress bar.
- **Profile, Privacy & Theme Switching** — Update display name, about/bio, and profile photo; toggle online status visibility; switch instantly between Dark Mode and Light Mode; and access the Admin Directory (for admin accounts).
- **Pulsing Call Overlay** — Encrypted Voice and Video call UI matching the web app.
- **v1.1.0–v1.3.0 Highlights:** Built-in **In-App Updater** (`Profile & Settings → App Updates`) with live progress bar, edition filtering, and native APK installer; Google Sign-In completely removed (instant native Username + Password auth, zero browser dependency); swipe-to-reply with haptics; double-tap ❤️ quick reactions; pin messages to chat header; tap quoted reply to jump & highlight; rich text formatting (`*bold*`, `_italic_`, `~strike~`, `` `code` ``); voice playback speed (`1x` / `1.5x` / `2x`); 5 custom chat wallpapers; adjustable text size (`Small` / `Normal` / `Large`); per-chat saved drafts; native incoming message notifications; Android Share Target (`ACTION_SEND` text & images); chat transcript export; searchable Starred messages; message info timestamps/reaction count; and live Realtime connection indicator dot.

---

## Installation Instructions

1. Download **`Xenon-v1.3.0-Modern-NewDevices.apk`** on any Android 7.0–15 phone (optimized for Android 10+ / 4 GB+ RAM).
2. Open the APK from your notifications or file manager. If prompted, allow **Install unknown apps** for your browser/Downloads app.
3. Tap **Install**, launch **Xenon**, pick a **username + password**, and tap **Continue**.
4. **Future updates:** Open **Profile & Settings → App Updates** inside Xenon whenever a dot appears on your avatar to download and install bug fixes directly—no need to visit GitHub again!

Both `Legacy` and `Modern` APKs share the exact same package name (`app.xenon.android`), universal Android 7.0–15 support, and release signing key, so switching between them works cleanly on any phone.

---

## Who Should Choose Modern vs. Legacy?

Both editions now run on **every Android 7.0–15 phone** (`armeabi-v7a` + `arm64-v8a`), including the **Vivo Y91**. Pick **Modern Edition** for sharper `ARGB_8888` visuals, higher-resolution photo uploads, and larger media caches (best on **Android 10+ / 4 GB+ RAM**). Pick **Legacy Edition** if you want the lightest possible RAM usage, smaller cache footprint, and snappiest frame pacing on older **2–3 GB RAM** phones (like the **Vivo Y91/Y91i**).

---

## Use Xenon on the Web & Stay Tuned for Updates

Want to message from your laptop or desktop too? Open the **Xenon Web App** at [xenon-lemon.vercel.app](https://xenon-lemon.vercel.app/) — your messages, profiles, polls, statuses, and media stay synced in real time with Android.

**Updates will keep rolling out regularly** with new features, refinements, and performance upgrades. Starting with `v1.3.0`, grab them straight inside **Xenon → Profile & Settings → App Updates** (or on the [Releases page](https://github.com/azasticmaxxer/xenon-android/releases)).
