<div align="center">

<img src="docs/assets/icon.png" width="88" height="88" alt="Dots icon" />

# Dots

A year countdown for Android. One dot for every day, black on white.

[Download the APK](https://github.com/arihntk/dots/raw/main/releases/Dots-v1.0.0.apk)

</div>

<img src="docs/assets/hero.png" width="100%" alt="The app, the lock screen wallpaper and the home screen widgets" />

The grid is the whole year. Days already gone are hollow rings, days still to come are solid, and today sits between them. After midnight one dot changes and the count moves down by one.

<img src="docs/assets/demo.gif" width="320" alt="A year of dots, one day at a time" />

## Install

Download [Dots-v1.0.0.apk](https://github.com/arihntk/dots/raw/main/releases/Dots-v1.0.0.apk) and open it on the phone. Android asks for permission to install from your browser or file manager the first time. The APK is signed with a local key rather than through Play, so the system warns you before installing. Android 8.0 and up.

## Customization Modes

<img src="docs/assets/modes.png" width="100%" alt="Customization modes: Grid Days Left, Grid Days Passed, Months 3x4, and Dots Only with diamond mark" />

- **Fill direction**: `Days left` (solid black dots remaining, hollow rings for passed days) or `Days passed` (solid black dots filling the year).
- **Layouts**: `Grid` (balanced aspect-aware monolith) or `Months` (12 sequential month blocks on portrait/square, 12 crisp horizontal rows when wide).
- **Captions**: Tap the counter to cycle `364 days left · 2027` → `1/365 · 0.0%` → `52w 0d left · Q1` → **pure dots only**.
- **Dot weight**: Fine-to-bold hairline slider.
- **Quiet interactions**: Tap or scrub across any dot to whisper its exact date, day number, and remaining count with clock-tick haptics. Long-press any dot to place a single hollow **diamond target mark**.

---

## Home Screen & Lock Screen Widgets

<img src="docs/assets/widgets.png" width="100%" alt="Resizable home screen widgets: Wide 4x2 Months layout, Standard 4x3 Dot Matrix, and Compact 2x2 Count" />

- **Dots Grid** (`4×3` default, freely resizable): High-DPI Canvas bitmap that dynamically chooses the optimal grid/month geometry for its aspect ratio, with optional count caption and hairline border.
- **Dots Count** (`2×2` default, resizable): Large tabular count paired with a 12-month miniature dot strip.
- One-tap pinning right inside **Widget** in the app (via `AppWidgetManager.requestPinAppWidget`).
- Both widgets declare `widgetCategory="home_screen|keyguard"`, so they appear on lock screens on launchers/devices that support keyguard widgets.

---

## Lock Screen Options

Standard Android does not expose arbitrary third-party lock screen widgets across all OEMs, so Dots provides every native path cleanly:

1. **Lock Screen Only (`FLAG_LOCK`)** — Sets a pure `#FFFFFF` high-DPI wallpaper strictly on your lock screen (leaves your home screen wallpaper untouched). Includes a **Clock clearance** slider with a live wireframe clock guide so dots sit cleanly below your Android clock, plus a **Show count** toggle.
2. **Lock & Home Screen** — Applies matching wallpapers to both screens.
3. **Live Wallpaper (`WallpaperService`)** — Zero-bitmap real-time renderer that refreshes automatically on date/time/timezone changes and screen wake.

---

## How Daily Auto-Update Works

Dots stays accurate across reboots, Doze mode, and timezones without background bloat or network access:

| Mechanism | Role |
|---|---|
| `AlarmManager` | Schedules the next update at local midnight (`00:00:05`). Uses `setExactAndAllowWhileIdle` when permitted on Android 12+, falling back seamlessly to `setAndAllowWhileIdle`. |
| `DailyUpdateReceiver` | Manifest-registered receiver for `ACTION_DAILY_UPDATE`, `BOOT_COMPLETED`, `DATE_CHANGED`, `TIME_SET`, `TIMEZONE_CHANGED`, and `MY_PACKAGE_REPLACED` using `goAsync()`. |
| `DailyCheckJobService` | Persisted 2-hour `JobScheduler` safeguard that detects any date drift and refreshes stale widgets or wallpapers. |
| `DotsWallpaperService` | Runtime receiver inside the live wallpaper engine refreshing on date/time/timezone changes and `ACTION_SCREEN_ON`. |
| `MainActivity.onResume` | Instantly syncs if midnight passed while the app was suspended. |

---

## Architecture

Pure Kotlin + Android Framework APIs — **zero external runtime dependencies** (only `junit:junit:4.13.2` for unit tests):

```text
dots/
├── app/src/main/java/com/dots/year/
│   ├── DotsApp.kt                    # Bootstraps daily scheduler on launch
│   ├── YearStats.kt                  # Pure LocalDate math, captions & GridGeometry
│   ├── Prefs.kt                      # SharedPreferences state & last-update tracking
│   ├── DotGridRenderer.kt            # Canvas renderer for app, wallpapers & widgets
│   ├── DotsView.kt                   # Interactive tap-inspect & long-press mark View
│   ├── MainActivity.kt               # Edge-to-edge white UI & monochrome bottom sheets
│   ├── WallpaperHelper.kt            # FLAG_LOCK / FLAG_SYSTEM generator & live picker intent
│   ├── DotsWallpaperService.kt       # Real-time Live Wallpaper engine
│   ├── YearDotsWidgetProvider.kt     # Resizable 4×3 dot-matrix AppWidgetProvider
│   ├── CompactCountWidgetProvider.kt # Compact 2×2 count + 12-month strip widget
│   ├── DailyUpdateScheduler.kt       # Midnight AlarmManager + 2h JobScheduler
│   ├── DailyUpdateReceiver.kt        # Boot, midnight, date/time & upgrade receiver
│   ├── DailyCheckJobService.kt       # Periodic drift check JobService
│   └── WidgetUpdater.kt              # Centralized widget + wallpaper refresh coordinator
└── app/src/test/java/com/dots/year/
    └── YearStatsTest.kt              # JUnit tests (leap years, edges, marks, geometry)
```

---

## Build from Source

Requirements: **JDK 17+**, **Gradle 8.8+**, and **Android SDK Platform 35** (or open directly in Android Studio).

```bash
git clone https://github.com/arihntk/dots.git
cd dots

# Run unit tests
gradle testDebugUnitTest

# Build debug APK (signed automatically)
gradle assembleDebug

# Build R8-minified release APK (~54 KB unsigned)
gradle assembleRelease
```

---

## Permissions

- `SET_WALLPAPER` — Apply the lock screen / home screen wallpaper.
- `RECEIVE_BOOT_COMPLETED` — Reschedule the midnight update alarm after reboot.
- `SCHEDULE_EXACT_ALARM` — *Optional* on Android 12+ for pinning updates to `00:00:05` (app works without it via inexact alarms + the 2-hour drift check).

No internet permission. No analytics. No ads. No accounts.

---

## License

[MIT](LICENSE)
