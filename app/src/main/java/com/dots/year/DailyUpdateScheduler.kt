package com.dots.year

import android.app.AlarmManager
import android.app.PendingIntent
import android.app.job.JobInfo
import android.app.job.JobScheduler
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

object DailyUpdateScheduler {
    const val ACTION_DAILY_UPDATE = "com.dots.year.ACTION_DAILY_UPDATE"
    private const val ALARM_REQUEST_CODE = 1001
    private const val JOB_ID = 2027
    private const val JOB_PERIOD_MS = 2L * 60L * 60L * 1000L // 2-hour drift safeguard

    fun ensureScheduled(context: Context) {
        runCatching { scheduleNextMidnightAlarm(context) }
        runCatching { schedulePeriodicCheckJob(context) }
    }

    fun canScheduleExact(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return true
        val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return false
        return runCatching { am.canScheduleExactAlarms() }.getOrDefault(false)
    }

    fun nextMidnightMillis(): Long {
        val tomorrow = LocalDate.now().plusDays(1)
        val zdt = tomorrow.atStartOfDay(ZoneId.systemDefault())
        return zdt.toInstant().toEpochMilli() + 5_000L
    }

    fun nextUpdateLabel(): String {
        val tomorrow = LocalDate.now().plusDays(1)
        return tomorrow.format(DateTimeFormatter.ofPattern("MMM d", Locale.US))
    }

    private fun scheduleNextMidnightAlarm(context: Context) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val intent = Intent(context, DailyUpdateReceiver::class.java).apply {
            action = ACTION_DAILY_UPDATE
        }
        val pi = PendingIntent.getBroadcast(
            context,
            ALARM_REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val triggerAt = nextMidnightMillis()
        try {
            if (canScheduleExact(context)) {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC, triggerAt, pi)
            } else {
                am.setAndAllowWhileIdle(AlarmManager.RTC, triggerAt, pi)
            }
        } catch (_: SecurityException) {
            am.setAndAllowWhileIdle(AlarmManager.RTC, triggerAt, pi)
        }
    }

    private fun schedulePeriodicCheckJob(context: Context) {
        val js = context.getSystemService(Context.JOB_SCHEDULER_SERVICE) as? JobScheduler ?: return
        if (js.getPendingJob(JOB_ID) != null) return
        val component = ComponentName(context, DailyCheckJobService::class.java)
        val job = JobInfo.Builder(JOB_ID, component)
            .setPeriodic(JOB_PERIOD_MS)
            .setPersisted(true)
            .setRequiredNetworkType(JobInfo.NETWORK_TYPE_NONE)
            .setRequiresBatteryNotLow(false)
            .build()
        js.schedule(job)
    }
}
