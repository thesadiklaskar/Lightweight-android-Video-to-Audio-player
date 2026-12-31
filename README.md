# أملي (Amali) — Lightweight Android Video & Audio Player

**A 3.43 MB, zero-ad, zero-paywall, Apple Music–inspired local Video & Audio player for Android (11+), featuring an interactive Dynamic Island, Lock Screen media controls, background playback, and hardware-accelerated Media3 performance.**

---

## UI & Demo Showcase

### 1. Library, Interactive Dynamic Island & Two-Tab Navigation
![Library and Dynamic Island UI](docs/images/ui-library-dynamic-island.jpg)

### 2. Apple Music–Style Now Playing & Android Lock Screen Controls
![Now Playing and Lock Screen UI](docs/images/ui-now-playing-lockscreen.jpg)

---

## Why **أملي (Amali)** Was Built — And Why It Is Better

Most smartphones come pre-loaded with bloated system gallery, video, and music apps that are either **split into separate apps**, **filled with ads and online feeds**, **locked behind paid subscriptions**, or **heavy on RAM, CPU, and battery**.

**أملي (Amali)** was built with one simple goal: **give you a fast, zero-effort, distraction-free local player for both Videos and Audio in a single ~3.4 MB app** — no account sign-in, no internet permissions, no ads, no paywalls, and no configuration hassle.

### Key Advantages
- **Zero Effort & Plug-and-Play**: Automatically scans your device storage on launch in a background thread and organizes all readable **Videos** and **Audio** into two clean tabs — ready to play immediately.
- **100% Free, Zero Ads, Zero Paywalls**: No banner ads, no video pre-roll ads, no "Pro" unlock popups, and no online store clutter.
- **Ultra-Lightweight (3.43 MB Release APK)**: Built cleanly in Java with AndroidX Media3 and R8 shrinking, keeping installation footprint and memory usage minimal.
- **Unified Video & Audio Controls**: Both Video and Audio share the exact same full-featured player controls — Play/Pause, Previous/Next, Rewind/Forward 10s, Loop (`Off` / `All` / `One`), Shuffle, Playback Speed (`0.75x`–`2.0x`), live scrubber, and in-player playlist search.
- **Interactive Dynamic Island + Lock Screen Parity**: Features both an expandable in-app Dynamic Island capsule and enriched `MediaSession` + `VISIBILITY_PUBLIC` media notifications with embedded/extracted artwork so Android's Lock Screen and Dynamic Island widgets show rich controls seamlessly.
- **Battery, CPU & RAM Friendly**: Uses `SurfaceView` hardware overlays, a bounded 4 MB `LruCache` for thumbnails, lifecycle-aware animations that pause off-screen, audio-focus & noisy-disconnect handling, and clean service teardown when paused and swiped from recents.

---

## Comparison Against Default & Popular Players

| Feature / Metric | **أملي (Amali)** | **Google** *(Files / Photos / YT Music)* | **Xiaomi / HyperOS** *(Mi Video / Mi Music)* | **Samsung** *(Gallery / Music)* | **OPPO / Realme / OnePlus** *(Default Video & Music)* | **VideoLAN / J2** *(VLC / MX Player)* |
| :--- | :---: | :---: | :---: | :---: | :---: | :---: |
| **Release APK Size** | **~3.4 MB** | 30–90+ MB *(combined)* | 50–120+ MB *(combined)* | 40–100+ MB *(combined)* | 45–110+ MB *(combined)* | 35–65 MB *(VLC / MX)* |
| **Ads & Sponsored Feeds** | **None (0%)** | Upsells & online feeds | Frequent ads & push promos | Clean on Galaxy, store tabs | Online feeds / ads in regions | None (VLC) / Heavy ads (MX Free) |
| **Paid Tiers / Paywalls** | **100% Free** | YT Music Premium for bg play | VIP / online content prompts | Free | VIP / streaming prompts | Free (VLC) / Pro paid (MX) |
| **Unified Video + Audio Tabs** | **Yes (1 App)** | Split across 2–3 apps | Split into 2 separate apps | Split into 2 separate apps | Split into 2 separate apps | Mixed folders / separate tabs |
| **Zero-Effort Local Setup** | **Instant scan** | Mixed with cloud/online tabs | Cluttered with online tabs | Good local scan | Mixed with online tabs | Requires folder indexing |
| **Dynamic Island + Lock Screen** | **Full controls + art** | Lock screen only | System-dependent | Now Bar / Lock screen | Live Alerts / Lock screen | Basic notification |
| **Shared Player Controls** | **Identical for Video & Audio** | Different UIs per app | Different UIs per app | Different UIs per app | Different UIs per app | Audio lacks unified UX |
| **Privacy & Offline-Only** | **100% Offline (No Net Perm)** | Telemetry + cloud sync | Heavy telemetry & network | Device-tied | Telemetry & online services | Offline (VLC) / Ad SDKs (MX) |
| **Device Compatibility** | **Any Android 11+** | Any Android | Best on Xiaomi only | Samsung Galaxy only | ColorOS / OxygenOS only | Any Android |

---

## Core Features

- **Apple Music–Inspired Dark OLED UI**: Pure `#000000` OLED canvas, crisp `#FA243C` crimson accents, floating frosted glass Mini-Player, smooth slide-up Now Playing sheet, dynamic ambient background gradient extracted from artwork, and spring artwork scale animations.
- **Interactive Dynamic Island**:
  - **Compact Pill**: Displays artwork thumbnail, scrolling track title, animated 3-bar crimson equalizer, and quick Play/Pause without overlapping the status bar.
  - **Expanded Card**: Smoothly expands into a Lock-Screen-style capsule with larger artwork, live scrubber, Previous, Rewind 10s, Play/Pause, Forward 10s, Next, and quick launch to the full player.
- **System Lock Screen & Notification Integration**: `PlaybackService` runs `MediaSessionService` with `CacheBitmapLoader` (decoding video thumbnails, audio album art, or the `أملي` emblem fallback), `VISIBILITY_PUBLIC` lock-screen visibility, periodic position updates, and custom `-10s` / `+10s` session actions.
- **Two-Tab Media Library (`Videos` | `Audio`)**:
  - Scans `MediaStore.Video` and `MediaStore.Audio` off the UI thread (`ExecutorService`), validating file descriptors to filter out deleted/ghost files.
  - Live search bar filters the active tab by title or artist; switching tabs preserves background playback uninterrupted.
- **Edge-to-Edge & Native Back Navigation**: Proper `WindowInsetsCompat` padding prevents overlap with status bars, camera cutouts, and gesture navigation bars. `OnBackPressedCallback` cleanly collapses the expanded Dynamic Island, exits fullscreen video, clears active search, or navigates back.

---

## Tech Stack

- **Language**: Java (JDK 17)
- **Media Engine**: AndroidX Media3 `1.2.1` (`media3-exoplayer`, `media3-session`, `media3-ui`)
- **UI & System**: Material Components `1.14.0`, AndroidX AppCompat `1.8.0`, Core SplashScreen `1.0.1`, RecyclerView
- **Minimum SDK**: 30 (Android 11)
- **Target / Compile SDK**: 36 (Android 16)
- **Current Version**: `1.0.11` (`versionCode 2`)

---

## Building from Source

```bash
# Run unit tests and build the R8-optimized release APK (~3.43 MB)
./gradlew test assembleRelease
```

The signed release APK is generated at:
`app/build/outputs/apk/release/app-release.apk`

---

## Project Structure

```text
app/src/main/
├── java/com/opensource/myhope/
│   ├── MainActivity.java       # Two-tab library, Dynamic Island, floating mini-player, search, permissions
│   ├── PlayerActivity.java     # Apple Music Now Playing sheet, ambient gradient, Video/Audio shared controls
│   ├── PlaybackService.java    # MediaSessionService, Lock Screen notification, BitmapLoader, audio focus
│   ├── VideoAdapter.java       # Recycled media list adapter with async thumbnails & active equalizer
│   ├── MediaUtils.java         # Time/size formatting, bounded LruCache thumbnail loader, insets, animations
│   └── EqualizerView.java      # Lifecycle-aware animated 3-bar waveform indicator
└── res/                        # Adaptive icons, vector drawables, dark OLED themes, layouts, animations
```
