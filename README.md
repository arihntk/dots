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

## The screen

Under the grid, the count. Tap it to cycle between days left, the percentage, weeks left and no caption at all.

Tap a dot to read its date, or drag across the grid to scrub through them. Long press a dot to put a diamond mark on it, and the caption starts counting down to that date.

Customize sets four things: what the solid dots mean (days left or days passed), the layout (one grid, or twelve month blocks), the caption (count, percentage, weeks or none), and dot weight, from thin to bold.

<img src="docs/assets/modes.png" width="100%" alt="Grid with days left, grid with days passed, month blocks, and dots with a diamond mark" />

## Widgets

Both are added from the Widget button in the app. Dots Grid is 4x3 by default and redraws the year at whatever shape you resize it to. Dots Count is 2x2, with the number large and a strip of twelve dots for the months. Each takes an optional caption and hairline border, and both are declared for the keyguard, so they show on lock screens where the launcher supports that.

<img src="docs/assets/widgets.png" width="100%" alt="Wide month layout, standard dot matrix and the compact count widget" />

## Lock screen

Android has no standard lock screen widget, so there are three routes. Set lock screen only writes a white wallpaper with the dots to the lock screen and leaves the home screen wallpaper alone; a slider moves the dots down to clear your clock, and the grid behind the sheet shows where the clock will sit while you drag. Set lock and home screen puts the same image on both. Live wallpaper draws to the wallpaper surface instead of a bitmap, and redraws on date, time and timezone changes and when the screen comes on.

Once set, the wallpaper is redrawn each day while auto update is on.

## Keeping up with the date

An alarm fires at 00:00:05 for the next day, exactly where the system allows it and inexactly where it does not. Boot, a date change, a time or timezone change and an app update all trigger the same refresh, and a two hour job catches drift as a backup. If midnight passes while the app is open, it syncs on resume.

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
