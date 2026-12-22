# Moonmark Launcher — Privacy Policy

**Moonmark Launcher** is an offline-first, open-source Android home launcher, live wallpaper engine, and bilingual (English/Persian) system keyboard. It contains **zero analytics, zero ad SDKs, zero tracking, and zero developer servers**.

## Data Stored on Your Device

All launcher configuration (theme, widgets, folders, habits, checklist items, shortcuts, per-app daily limits, 7-day detox stats, keyboard preferences, optional local personal word-frequency dictionary, and salted PBKDF2-HMAC-SHA256 Private Vault PIN hashes) is stored locally in Jetpack DataStore inside the app's private storage directory. DataStore files are explicitly excluded from Android cloud backup and device-to-device transfer (`backup_rules.xml` and `data_extraction_rules.xml`).

If an unexpected crash occurs, an offline local crash handler records only the latest stacktrace (bounded to 16 KB, zero personal data) in private app storage (`filesDir/last_crash.txt`) so you can inspect, copy, or clear it inside Settings (`10 // UPDATES, BACKUP & DIAGNOSTICS`). It is never uploaded automatically.

## Optional Network Requests

Moonmark makes outbound **HTTPS-only** requests strictly for three user-controllable features:

1. **GitHub Releases Auto-Update (`INTERNET`):** Periodically checks `https://api.github.com/repos/fl0wsam/moonmark-launcher/releases/latest` for newer versions, verifies the downloaded APK's SHA-256 checksum and package identity against `github.com` / `githubusercontent.com`, and installs via Android's `PackageInstaller`. Can be toggled off in Settings (`10 // UPDATES, BACKUP & ABOUT`).
2. **Weather Widget (`INTERNET`):** Queries [Open-Meteo](https://open-meteo.com/) for forecast and city-search results using only the city/coordinates you select. No device identifiers or GPS coordinates are collected.
3. **AI Quota Sync (optional user URL):** Only fetches a JSON document if you manually configure a custom `https://` sync URL inside the AI Quota widget.

## Android Permissions & Local-Only Use

| Permission / Service | Why It Is Requested | Leaves Device? |
|---|---|---|
| `QUERY_ALL_PACKAGES` | Required by Android home launchers to list, search, categorize, and launch installed apps (including Work Profile apps). | Never |
| `REQUEST_DELETE_PACKAGES` | Lets you uninstall apps from the long-press context menu. | Never |
| `REQUEST_INSTALL_PACKAGES` / `UPDATE_PACKAGES_WITHOUT_USER_ACTION` | Lets Moonmark install verified APK updates fetched directly from its official GitHub Releases. | Never |
| `BIND_NOTIFICATION_LISTENER_SERVICE` (opt-in) | Powers unread notification dots, the Quiet Notification Digest, and Media Deck playback controls locally on-device. Vaulted apps and `VISIBILITY_SECRET` notifications are filtered out. | Never |
| `BIND_ACCESSIBILITY_SERVICE` (opt-in) | Used solely for double-tap Lock Screen (`GLOBAL_ACTION_LOCK_SCREEN`) and Notification Shade expansion (`GLOBAL_ACTION_NOTIFICATIONS`). `canRetrieveWindowContent` is `false` — screen contents are never read. | Never |
| `PACKAGE_USAGE_STATS` (opt-in) | Computes local daily screen time and optional AI app rolling-window estimates via Android's `UsageEvents` API. | Never |
| `READ_CALENDAR` (opt-in) | Displays your next 3 upcoming calendar events in the Agenda & Countdown widget. | Never |
| `READ_CONTACTS` (opt-in) | Matches contacts directly inside Spotlight search for quick dial/SMS actions. | Never |
| `ACTIVITY_RECOGNITION` (opt-in) | Reads the hardware step counter sensor for the Pedometer widget and Lunar Dial step arc. | Never |
| `POST_NOTIFICATIONS` (opt-in) | Delivers local Mindful Nudge reminders when an intentional app-budget timer ends. | Never |
| `USE_BIOMETRIC` | Unlocks the Private Vault via Android's system `BiometricPrompt` / device lock screen. | Never |
| `SET_WALLPAPER` / `BIND_WALLPAPER` | Renders the procedural live wallpaper and exports static wallpapers locally. | Never |
| `BIND_INPUT_METHOD` | Provides the offline bilingual EN/FA Moonmark Keyboard with offline word suggestions & optional local personal dictionary (can be disabled or cleared anytime in Settings). Password/sensitive input fields and `EXTRA_IS_SENSITIVE` clipboard entries are never learned or persisted. | Never |

## Contact

Questions or security reports can be filed via GitHub Issues at https://github.com/fl0wsam/moonmark-launcher.
