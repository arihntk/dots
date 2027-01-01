package com.dots.year

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import java.time.LocalDate

object WidgetUpdater {
    fun updateAll(context: Context, forceWallpaper: Boolean) {
        val appCtx = context.applicationContext
        val awm = AppWidgetManager.getInstance(appCtx)

        val gridIds = awm.getAppWidgetIds(ComponentName(appCtx, YearDotsWidgetProvider::class.java))
        for (id in gridIds) {
            YearDotsWidgetProvider.updateWidget(appCtx, awm, id)
        }

        val compactIds = awm.getAppWidgetIds(ComponentName(appCtx, CompactCountWidgetProvider::class.java))
        for (id in compactIds) {
            CompactCountWidgetProvider.updateWidget(appCtx, awm, id)
        }

        Prefs.setLastUpdatedDate(appCtx, LocalDate.now().toString())
        WallpaperHelper.notifyLiveWallpaper(appCtx)

        if (forceWallpaper) {
            WallpaperHelper.refreshAutoWallpapers(appCtx)
        }
    }
}
