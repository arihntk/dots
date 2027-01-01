package com.dots.year

import android.app.Application

class DotsApp : Application() {
    override fun onCreate() {
        super.onCreate()
        DailyUpdateScheduler.ensureScheduled(this)
    }
}
