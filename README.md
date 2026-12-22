# Moonmark Launcher (`v1.4.0`)

A minimalist, retro-futuristic **Android Home Launcher**, **Procedural Live + Static Wallpaper Engine**, and **Bilingual System Keyboard (EN / فارسی)** built with **Kotlin + Jetpack Compose** — engineered to stay ultra-lightweight (`~1.8 MB` R8 release APK) across both flagship phones and low-RAM **8-inch tablets (Android 8.0 / 8.1+)**.

---

## Screenshots

### Launcher Home & Theme Studio

| Lunar Dark (`DIAL` HUD) | Lunar Chalk (`DIAL` HUD) | Obsidian Dot (`Matrix`) | Theme Studio (8 Themes) |
| :---: | :---: | :---: | :---: |
| <img src="docs/screenshots/home-lunar-dark-dial.png" width="205" alt="Moonmark Launcher Lunar Dark Dial" /> | <img src="docs/screenshots/home-lunar-chalk-dial.png" width="205" alt="Moonmark Launcher Lunar Chalk Dial" /> | <img src="docs/screenshots/home-obsidian-matrix.png" width="205" alt="Moonmark Launcher Obsidian Dot Matrix" /> | <img src="docs/screenshots/theme-studio.png" width="205" alt="Moonmark Launcher Theme Studio" /> |

### Procedural Wallpapers (Live + Static)

| Lunar Orbit | Pixel Horizon (1-Bit Bayer) | Glyph Rings | Terminal Grid (Oscilloscope) |
| :---: | :---: | :---: | :---: |
| <img src="docs/screenshots/wallpaper-lunar-orbit.png" width="205" alt="Moonmark Lunar Orbit Wallpaper" /> | <img src="docs/screenshots/wallpaper-pixel-horizon.png" width="205" alt="Moonmark Pixel Horizon Wallpaper" /> | <img src="docs/screenshots/wallpaper-glyph-rings.png" width="205" alt="Moonmark Glyph Rings Wallpaper" /> | <img src="docs/screenshots/wallpaper-terminal-grid.png" width="205" alt="Moonmark Terminal Grid Wallpaper" /> |

### Spotlight Search & Bilingual System Keyboard (`EN` / `فارسی`)

| Spotlight Calc + EN Keyboard | Iranian Standard Persian (`نیم‌فاصله`) | Monochrome `PX` Glyph Drawer |
| :---: | :---: | :---: |
| <img src="docs/screenshots/spotlight-keyboard-en.png" width="260" alt="Moonmark Spotlight Search and English Keyboard" /> | <img src="docs/screenshots/keyboard-persian.png" width="260" alt="Moonmark Persian Keyboard" /> | <img src="docs/screenshots/keyboard-px-drawer.png" width="260" alt="Moonmark Pixel Glyph Drawer" /> |

---

## Highlights

### Visual Engine, Themes & Lunar Dial
- **8 Signature Themes:** `Obsidian Dot`, `Chalk Dot`, `LCD '94`, `Amber CRT`, `Paper E-Ink`, `Terminal`, `Lunar Dark`, and `Lunar Chalk` — with tunable **Display Contrast** (`SOFT`, `STD`, `CRISP+`), procedural **Dot Density** (`SPARSE`, `NORMAL`, `DENSE`), and automatic **Android Dark / Light Mode Sync**.
- **Interactive Lunar Watch Instrument:** Circular aerospace-style watch HUD on Home with **3 tap-to-cycle faces** (`DIAL` analog hands + dual curved `PWR` & `STEP/DAY` telemetry arcs, `ORB` planetary orbital scanner, and `MRK` emblem), **tap-to-cycle right complication** (`WEATHER`, live dot-matrix `MOON PHASE`, `STEPS`, `AGENDA`, `FOCUS`), `LOCAL + UT` flight readouts, and 1-tap switching to classic Digital Matrix Clock.
- **4 Bundled SIL OFL Pixel Fonts:** `Doto`, `Departure Mono`, `Silkscreen`, and `VT323` with independent Display & UI font pickers.
- **Advanced Icon Engine:**
  - Native **Android 13+ Monochrome Adaptive Icons** (`AdaptiveIconDrawable.monochrome`)
  - **16x16 Pixel Pack** (32 handcrafted dot-matrix glyphs with smart auto-matching + per-app picker)
  - **1-Bit Bayer Pixel** (`12px / 16px / 18px / 24px` ordered dithering)
  - **External Android Icon Pack** support (`appfilter.xml`)
  - **Dynamic Calendar & Live Analog Clock Icons** (Calendar day follows Gregorian or Persian Shamsi mode)
- **Tactile Hardware Audio & Haptics:** Low-latency synthesized key click, confirm chime, and error beep via lazy `SoundPool`.

### Moonmark Wallpaper Studio (Live + Static)
- **7 Theme-Synced Procedural Styles:** `DOT MATRIX`, `GLYPH RINGS`, `PIXEL HORIZON` (1-bit Bayer dither + perspective grid), `MATRIX RAIN`, `TERMINAL GRID` (CRT scanlines + live oscilloscope), `LUNAR ORBIT` (parallax stars + orbital chart), and **`LUNAR PHASE`** (live offline astronomical dot-matrix moon phase & terminator telemetry).
- **Interactive Live Wallpaper (`WallpaperService`):** Touch ripples, gentle horizontal parallax, zero CPU when hidden, and battery-smart frame pacing in Lite Mode.
- **Zero-Battery Static Export (`WallpaperManager`):** Exact-resolution bitmap generator for `LOCK`, `HOME`, or `BOTH` screens with optional auto-sync on theme change.
- **Home Launcher Backdrop Modes:** Choose `CLASSIC DOTS`, `WALLPAPER STYLE` (in-app procedural backdrop), or transparent `LIVE WALLPAPER` — with tunable **`0%–60%` Home Wallpaper Dim Scrim**.

### Moonmark Bilingual System Keyboard (`InputMethodService`)
- **Automatic System-Wide Theme & Font Sync:** Hardware-accelerated Canvas keyboard that mirrors your active Moonmark theme, pixel font, orbital flight-deck stripe, dot-matrix backdrop, customizable haptic strength (`OFF / TICK / CLICK / STRONG`), long-press delay (`250 / 360 / 500 ms`), and retro key SFX across every app.
- **Offline EN/FA Word Suggestions & Personal Dictionary:** Local 3-chip suggestion bar with built-in English & Persian lexicons, 1-edit typo fix, Iranian Persian ZWNJ rescue (`میخوام` → `می‌خوام`), and a local learned-word dictionary (strictly skipping password fields, clearable anytime in Settings).
- **Daily-Driver Autofill, Emoji & Private Clipboard:** Android 11+ **Inline Autofill & SMS OTP chips**, paged categorized **Emoji / Pixel / Kaomoji drawer** with persistent **Recents** & `Paint.hasGlyph()` tofu filtering, and a **5-item in-memory private Clipboard drawer** (never written to disk, strictly skipping sensitive & password fields).
- **English (QWERTY) + Iranian Standard Persian (فارسی):** Standard 12-key or **Compact 11-key Persian row**, dedicated 1-tap **ZWNJ (`نیم‌فاصله`)**, `آ`/`ژ`/harakat shifted & long-press layers, slim persistent number row (`1–0` / `۱–۰`), symbols (`?123` / `=\<`), and automatic numeric pad.
- **Pro Typing Gestures & Ergonomics:** Spacebar horizontal drag cursor trackpad, **Shift + Space drag text selection**, swipe-left on Backspace to delete whole word (EN + FA with ZWNJ), long-press alternate popups, Android 15/16 edge-to-edge safe bottom clearance, and centered `740dp` tablet ergonomics.

### Pro Android Launcher Capabilities
- **Android App Shortcuts & Pinned Shortcuts (`LauncherApps`):** Long-press any app to launch its dynamic/manifest shortcuts; pin web shortcuts and chats straight to Home via `ACTION_CONFIRM_PIN_SHORTCUT`.
- **Universal Spotlight 3.0 Search:** Instant math calculator (`450 * 1.15`, `15% of 800`, Persian digits), **offline unit converter** (`100 km to mi`, `72 f to c`, `2.5 gb to mb`), **bidirectional Shamsi ↔ Gregorian date converter** (`1405/01/01`, `2026-12-19`), **Raycast-style slash commands** (`/torch`, `/lock`, `/focus 25`, `/timer 15`, `/theme lunar`, `/vault`, `/mute`, `/dial`, `/update`, `/wifi`, `/bt`), **internal search across Checklist tasks, Habits, and Pinned Shortcuts** with 1-tap actions, fuzzy & acronym matching, accidental Persian-layout typo rescue (`لخخلث` → `Google`), optional Contacts (`CALL`/`SMS`), `RECENT` apps strip, `[NEW]` install tags, auto-categories, and 1-tap `WEB / MAPS / PLAY` fallbacks.
- **Full English & Persian (فارسی) UI + Live RTL:** Instant `SYSTEM / ENGLISH / فارسی` interface language switcher in Settings and Setup Wizard with automatic RTL mirroring and zero-break cursive typography.
- **Work Profile & Private Space Support:** Multi-profile `LauncherApps` integration with `[W]` badges and a 1-tap pause/resume Work toggle.
- **Persian Solar Hijri (Shamsi) Calendar:** Switch effortlessly between `GREGORIAN`, `SHAMSI`, and `DUAL` modes across Home, Lunar Dial, Dynamic Calendar icon, and the **Monthly Shamsi/Gregorian Pixel Calendar Widget** with month navigation and Android Calendar event dots.
- **Swipeable Widget Bay (12 Modular Widgets):** Weather & World Clock, AI Quota Tracker, 7-Day Habits Matrix, Calendar Agenda & D-Day Countdown, **Monthly Shamsi/Gregorian Calendar**, Dot-Matrix Pedometer & Screen Time (with 7-day detox strip), Hardware Controls, Pomodoro Focus Timer, Magnetic Compass, Media Transport Deck, Quick Checklist, and **Multi-Slot Native Android Widgets** (up to 5 third-party widgets with `S / M / L` heights).
- **Drag & Drop Essentials, Smart Frecency, Top Anchors & Flexible Dock:** Home apps & Smart Folders automatically surface your most used apps (`REC` / `FRQ` smart frecency / `ALL` / `PIN` 1-tap toggle, with optional Android UsageStats sync), lock up to **4 Top Anchors** permanently in slots 1–4, drag icons in `ORD` mode, compact `1×1` & enlarged `2×2` Smart Folders, `HARDWARE BAR` or `4-APP QUICK DOCK`, full-screen gestures, Home-button action, and a **30-Second Quick Setup Wizard**.
- **Built-In GitHub Auto-Updater & Offline Diagnostics:** Checks `fl0wsam/moonmark-launcher` Releases automatically (every 6 hours or on demand / `/update`), verifies APK **SHA-256** checksum & package identity over HTTPS-only GitHub hosts, installs via Android `PackageInstaller`, ships an ART startup **Baseline Profile**, and includes an offline **Local Crash Log Viewer** in Settings.

### Intentional Focus, Detox & Privacy
- **Friction Keypad Gate, Per-App Daily Limits & 7-Day Detox History:** Random `4 / 6 / 8`-digit challenge + breathing pause + `2M / 5M / 15M / FREE` reminders, per-app `15M / 30M / 60M` daily screen-time limits (auto-escalating to >=6 digits + >=5s pause when exceeded), and a 7-day **Resisted Impulses & Screen Time** pixel bar chart.
- **Scheduled Auto-Profiles:** Automatic `Work Profile` and overnight `Night Detox` overlays without overwriting base settings.
- **Private App Vault, Quiet Digest & Double-Tap Lock:** Biometric + fallback PIN vault, zero-content-reading `AccessibilityService` lock, **Quiet Notification Digest** with per-app dismiss, Clear All, and per-app Mute/Unmute, and dependency-free JSON Backup & Restore.

### Tablet Adaptive Layout & Lite Performance Engine
- **Phone & 8-Inch Tablet Ready (Android 8.0+):** 2-Pane Split Dashboard in landscape, spacious portrait grid, and 2/3-column A–Z Drawer.
- **Lite Performance Mode (Auto-Detected on <= 3.5 GB RAM):** Minute-only `ACTION_TIME_TICK` clock, zero-animation instant overlays, compact `64px` icon decode target, single-pass `BitmapShader` backdrop, and KB-bounded LRU icon cache with `onTrimMemory` eviction.

---

## Build & Test

Requires **JDK 17 or JDK 21** and Android SDK (`compileSdk = 36`, `minSdk = 26`).

```bash
# Run all JVM unit tests
./gradlew testDebugUnitTest

# Build R8-minified Release APK
./gradlew assembleRelease

# Build Debug APK
./gradlew assembleDebug

# Install Release APK on connected device
adb install -r app/build/outputs/apk/release/app-release.apk
```

---

## Open-Source Font Licenses
All bundled pixel fonts are licensed under the **SIL Open Font License 1.1**:
- [Departure Mono](https://departuremono.com/) by Helena Zhang
- [Doto](https://fonts.google.com/specimen/Doto)
- [Silkscreen](https://fonts.google.com/specimen/Silkscreen)
- [VT323](https://fonts.google.com/specimen/VT323)

---

## Privacy & Open-Source Notices
- See [PRIVACY.md](PRIVACY.md) for Moonmark's offline-first privacy policy and permission disclosures.
- See [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md) for bundled font and audio attributions.

## License
Moonmark Launcher is licensed under the [MIT License](LICENSE).
