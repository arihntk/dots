package com.dots.year

import android.app.WallpaperManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Build
import android.util.DisplayMetrics
import android.view.WindowManager
import java.time.LocalDate
import kotlin.math.max
import kotlin.math.roundToInt

object WallpaperHelper {
    const val ACTION_REFRESH_LIVE_WALLPAPER = "com.dots.year.ACTION_REFRESH_LIVE_WALLPAPER"

    fun screenSizePx(context: Context): Pair<Int, Int> {
        val wm = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
        val rawW: Int
        val rawH: Int
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val bounds = wm.maximumWindowMetrics.bounds
            rawW = bounds.width()
            rawH = bounds.height()
        } else {
            val dm = DisplayMetrics()
            @Suppress("DEPRECATION")
            wm.defaultDisplay.getRealMetrics(dm)
            rawW = dm.widthPixels
            rawH = dm.heightPixels
        }
        val w = if (rawW > 0) rawW else 1080
        val h = if (rawH > 0) rawH else 2400
        val maxEdge = max(w, h)
        return if (maxEdge > 2400) {
            val scale = 2400f / maxEdge.toFloat()
            (w * scale).roundToInt().coerceAtLeast(360) to (h * scale).roundToInt().coerceAtLeast(640)
        } else {
            w to h
        }
    }

    fun buildWallpaperBitmap(
        context: Context,
        stats: YearStats,
        forLockScreen: Boolean
    ): Bitmap {
        val (w, h) = screenSizePx(context)
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val showCaption = Prefs.lockShowCaption(context)
        val captionMode = if (showCaption) {
            val saved = Prefs.captionMode(context)
            if (saved == CaptionMode.DOTS_ONLY) CaptionMode.COUNT else saved
        } else {
            CaptionMode.DOTS_ONLY
        }
        val config = RenderConfig(
            fillMode = Prefs.fillMode(context),
            layout = Prefs.layout(context),
            dotScale = Prefs.dotScale(context),
            markDate = Prefs.markDate(context),
            showCaption = showCaption,
            captionMode = captionMode,
            topPaddingFraction = if (forLockScreen) Prefs.lockTopFraction(context) else 0.12f,
            bottomPaddingFraction = if (forLockScreen) 0.14f else 0.12f,
            horizontalPaddingFraction = 0.095f,
            drawBackground = true
        )
        DotGridRenderer.draw(canvas, w.toFloat(), h.toFloat(), stats, config)
        return bmp
    }

    fun applyWallpaper(
        context: Context,
        applyLock: Boolean,
        applyHome: Boolean
    ): Result<Unit> = runCatching {
        val wm = WallpaperManager.getInstance(context)
        val stats = YearStats.today()
        if (applyLock) {
            val lockBmp = buildWallpaperBitmap(context, stats, forLockScreen = true)
            try {
                wm.setBitmap(lockBmp, null, true, WallpaperManager.FLAG_LOCK)
            } finally {
                lockBmp.recycle()
            }
            Prefs.setAutoUpdateLockWallpaper(context, true)
        }
        if (applyHome) {
            val homeBmp = buildWallpaperBitmap(context, stats, forLockScreen = false)
            try {
                wm.setBitmap(homeBmp, null, true, WallpaperManager.FLAG_SYSTEM)
            } finally {
                homeBmp.recycle()
            }
            Prefs.setAutoUpdateHomeWallpaper(context, true)
        }
        Prefs.setLastWallpaperDate(context, LocalDate.now().toString())
        DailyUpdateScheduler.ensureScheduled(context)
    }

    fun refreshAutoWallpapers(context: Context): Boolean {
        val autoLock = Prefs.autoUpdateLockWallpaper(context)
        val autoHome = Prefs.autoUpdateHomeWallpaper(context)
        if (!autoLock && !autoHome) return false
        val wm = WallpaperManager.getInstance(context)
        val stats = YearStats.today()
        var succeeded = true
        if (autoLock) {
            val bmp = buildWallpaperBitmap(context, stats, forLockScreen = true)
            try {
                wm.setBitmap(bmp, null, true, WallpaperManager.FLAG_LOCK)
            } catch (_: Exception) {
                succeeded = false
            } finally {
                bmp.recycle()
            }
        }
        if (autoHome) {
            val bmp = buildWallpaperBitmap(context, stats, forLockScreen = false)
            try {
                wm.setBitmap(bmp, null, true, WallpaperManager.FLAG_SYSTEM)
            } catch (_: Exception) {
                succeeded = false
            } finally {
                bmp.recycle()
            }
        }
        if (succeeded) {
            Prefs.setLastWallpaperDate(context, LocalDate.now().toString())
        }
        return succeeded
    }

    fun notifyLiveWallpaper(context: Context) {
        val intent = Intent(ACTION_REFRESH_LIVE_WALLPAPER).setPackage(context.packageName)
        context.sendBroadcast(intent)
    }

    fun liveWallpaperPickerIntent(context: Context): Intent =
        Intent(WallpaperManager.ACTION_CHANGE_LIVE_WALLPAPER).apply {
            putExtra(
                WallpaperManager.EXTRA_LIVE_WALLPAPER_COMPONENT,
                ComponentName(context, DotsWallpaperService::class.java)
            )
        }
}
