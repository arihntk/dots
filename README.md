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

Download [Dots-v1.0.0.apk](https://github.com/arihntk/dots/raw/main/releases/Dots-v1.0.0.apk) and open it on the phone. Android asks for permission to install from your browser or file manager the first time, since the APK does not come from Play. Android 8.0 and up.

## The screen

Under the grid, the count. Tap it to cycle between days left, the percentage, weeks left and no caption at all.

Tap a dot to read its date, or drag across the grid to scrub through them. Long press a dot to put a diamond mark on it, and the caption starts counting down to that date.

Customize sets four things: what the solid dots mean (days left or days passed), the layout (one grid, or twelve month blocks), the caption (count, percentage, weeks or none), and dot weight, from thin to bold.

<img src="docs/assets/modes.png" width="100%" alt="Grid with days left, grid with days passed, month blocks, and dots with a diamond mark" />

## Widgets

Both are added from the Widget button in the app. Dots Grid is 4x3 by default and redraws the year at whatever shape you resize it to. Dots Count is 2x2, with the number large and a strip of twelve dots for the months. The grid takes an optional caption, both take a hairline border, and both are declared for the keyguard, so they show on lock screens where the launcher supports that.

<img src="docs/assets/widgets.png" width="100%" alt="Wide month layout, standard dot matrix and the compact count widget" />

## Lock screen

Android has no standard lock screen widget, so there are three routes. Set lock screen only writes a white wallpaper with the dots to the lock screen and leaves the home screen wallpaper alone; a slider moves the dots down to clear your clock, and the grid behind the sheet shows where the clock will sit while you drag. Set lock and home screen puts the same image on both. Live wallpaper draws to the wallpaper surface instead of a bitmap, and redraws on date, time and timezone changes and when the screen comes on.

Once set, the wallpaper is redrawn each day while auto update is on.

## Keeping up with the date

An alarm fires at 00:00:05 for the next day, exactly where the system allows it and inexactly where it does not. Boot, a date change, a time or timezone change and an app update all trigger the same refresh, and a two hour job catches drift as a backup. If midnight passes while the app is open, it syncs on resume.

## What's inside

Kotlin and the Android framework, nothing else. JUnit is the only dependency and only for the tests. No internet permission, no analytics, no accounts.

app/src/main/java/com/dots/year

- YearStats.kt: date maths, captions, grid geometry
- DotGridRenderer.kt: the canvas drawing shared by the app, the widgets and the wallpaper
- DotsView.kt: the grid you can tap and drag
- MainActivity.kt: the screen and its three sheets
- WallpaperHelper.kt, DotsWallpaperService.kt: the bitmap wallpaper and the live one
- YearDotsWidgetProvider.kt, CompactCountWidgetProvider.kt: the two widgets
- DailyUpdateScheduler.kt, DailyUpdateReceiver.kt, DailyCheckJobService.kt, WidgetUpdater.kt: the daily refresh
- Prefs.kt: settings

app/src/test/java/com/dots/year/YearStatsTest.kt holds the tests for the date maths and geometry.

## Build

Needs JDK 17, Gradle 8.8 or newer and Android SDK platform 35. The repo has no wrapper, so Gradle has to be on your PATH.

```bash
git clone https://github.com/arihntk/dots.git
cd dots
gradle testDebugUnitTest
gradle assembleDebug
```

assembleDebug produces an installable APK. assembleRelease runs R8 and shrinks resources, and needs a signing config before the APK will install.

## License

MIT, see [LICENSE](LICENSE).
