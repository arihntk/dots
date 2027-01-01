package com.dots.year

import android.app.job.JobParameters
import android.app.job.JobService
import java.time.LocalDate
import java.util.concurrent.Executors

class DailyCheckJobService : JobService() {
    override fun onStartJob(params: JobParameters?): Boolean {
        val appCtx = applicationContext
        executor.execute {
            try {
                val today = LocalDate.now().toString()
                val staleWidgets = Prefs.lastUpdatedDate(appCtx) != today
                val staleWallpaper = (Prefs.autoUpdateLockWallpaper(appCtx) ||
                    Prefs.autoUpdateHomeWallpaper(appCtx)) &&
                    Prefs.lastWallpaperDate(appCtx) != today

                if (staleWidgets || staleWallpaper) {
                    WidgetUpdater.updateAll(appCtx, forceWallpaper = staleWallpaper)
                }
                DailyUpdateScheduler.ensureScheduled(appCtx)
            } finally {
                jobFinished(params, false)
            }
        }
        return true
    }

    override fun onStopJob(params: JobParameters?): Boolean = true

    companion object {
        private val executor = Executors.newSingleThreadExecutor()
    }
}
