# Xenon Modern Edition — Built for New & Flagship Android Devices

**Package:** `app.xenon.android`  
**Version:** `1.0.0-modern`  
**Target OS:** Android 10 through Android 15 (`minSdk 29`, `targetSdk 35`)  
**Architecture:** `arm64-v8a` (pure 64-bit ARM)  
**APK File:** `Xenon-v1.0.0-Modern-NewDevices.apk`  
**Web App:** [xenon-lemon.vercel.app](https://xenon-lemon.vercel.app/)

---

## Overview

Xenon Modern Edition is the flagship, pure 64-bit native Android release of **Xenon**, crafted specifically for modern smartphones running **Android 10, 11, 12, 13, 14, or 15** with **4 GB to 16 GB of RAM**, fast **UFS 2.2/3.1/4.0 storage**, high-resolution **1080p/1440p OLED or AMOLED displays**, and **90 Hz / 120 Hz adaptive refresh rates**.

Because this edition does not have to compromise for 32-bit ARM compatibility, 2 GB memory ceilings, or legacy Android 7.0 image decoders, it delivers **higher visual fidelity**, **larger instant-load media caches**, **sharper image uploads**, **faster real-time responsiveness**, and a clean **pure `arm64-v8a` package**—while staying 100% feature-identical and protocol-compatible with both Xenon Legacy Edition and the Xenon web app.

---

## What Makes Modern Edition Different

### 1. Pure 64-Bit `arm64-v8a` & Modern OS Baseline (`minSdk 29`)
By targeting **Android 10 (API 29)** and above exclusively, Modern Edition takes full advantage of modern Android platform capabilities:
- **64-Bit Only (`arm64-v8a`):** Strips all legacy 32-bit (`armeabi-v7a`) and emulator (`x86`/`x86_64`) native libraries for a leaner, cleaner installation tuned exclusively for modern ARMv8/ARMv9 SoCs (Snapdragon 6/7/8 series, MediaTek Dimensity/Helio G-series, Google Tensor, Samsung Exynos).
- **Native `ImageDecoder` Pipeline:** Every image, animated GIF, and avatar renders through Android's hardware-accelerated `ImageDecoder` rather than software fallback decoders—producing crisp detail and fluid animated GIF playback inside chat bubbles and the GIPHY picker.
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

- **Google Sign-In via Chrome Custom Tabs (PKCE)** — Native browser-backed OAuth flow returning to `xenon://login-callback`, with encrypted/local session persistence and automatic token refresh.
- **Global Chat & Private Direct Messages** — Real-time sync powered by Supabase (`messages`, `profiles`), live online indicators, last-seen timestamps, and `typing...` broadcasts.
- **Complete Message Actions** — Quoted replies, searchable message forwarding (Global Chat or any contact), copy to clipboard, star/unstar, edit own text messages (`(edited)`), delete for everyone, clickable web links, double-check ticks, and smart date chips (`TODAY`, `YESTERDAY`, date).
- **Power Chat Management** — Pin/unpin chats, mute/unmute notifications, archive/unarchive, block/unblock contacts, clear chat locally, global chat search, `All / Unread / Online` filters, and in-chat message search.
- **Interactive Polls** — Create live polls with multiple options, animated percentage fill bars, and real-time synchronized voting.
- **Rich Media, Camera, GIFs & Voice Notes** — Photos, videos, audio clips, documents, native camera capture (`FileProvider`), searchable/trending GIPHY GIFs, and hold-to-record AAC voice messages with inline `MediaPlayer` controls and progress tracking.
- **Status Updates & Story Viewer** — Create text statuses across all five Xenon background themes or upload high-resolution photo statuses, and view updates with a smooth 6-second progress bar.
- **Profile, Privacy & Theme Switching** — Update display name, about/bio, and profile photo; toggle online status visibility; switch instantly between Dark Mode and Light Mode; and access the Admin Directory (for admin accounts).
- **Pulsing Call Overlay** — Encrypted Voice and Video call UI matching the web app.

---

## Installation Instructions

1. Download **`Xenon-v1.0.0-Modern-NewDevices.apk`** on your Android 10+ phone.
2. Open the APK from your notifications or file manager. If prompted, allow **Install unknown apps** for your browser/Downloads app.
3. Tap **Install**, launch **Xenon**, and tap **Continue with Google**.
4. Ensure `xenon://login-callback` is present in your Supabase project's **Authentication → URL Configuration → Redirect URLs**.

Both `Legacy` and `Modern` APKs share the exact same package name (`app.xenon.android`) and release signing key, so switching between them preserves data cleanly.

---

## Who Should Choose Modern vs. Legacy?

Pick **Modern Edition** if your device runs **Android 10 or newer**, has **4 GB+ of RAM**, and uses a **64-bit ARM processor**—you'll get sharper `ARGB_8888` visuals, higher-resolution photo uploads, larger media caches, and a pure `arm64-v8a` build. For older phones (like the **Vivo Y91/Y91i**, **Android 7–9**, or **2–3 GB RAM** devices), install **Xenon Legacy Edition** instead.

---

## Use Xenon on the Web & Stay Tuned for Updates

Want to message from your laptop or desktop too? Open the **Xenon Web App** at [xenon-lemon.vercel.app](https://xenon-lemon.vercel.app/) — your Google account, messages, polls, statuses, and media stay synced in real time with Android.

**Updates will keep rolling out regularly** with new features, refinements, and performance upgrades. Keep an eye on the [Releases page](https://github.com/azasticmaxxer/xenon-android/releases) (or click **Watch** on the repository) so you always have the latest build!
