package com.dots.year

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.widget.RemoteViews
import kotlin.math.max
import kotlin.math.roundToInt

class CompactCountWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        DailyUpdateScheduler.ensureScheduled(context)
        for (id in appWidgetIds) {
            updateWidget(context, appWidgetManager, id)
        }
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle
    ) {
        updateWidget(context, appWidgetManager, appWidgetId)
    }

    companion object {
        fun updateWidget(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetId: Int
        ) {
            val options = appWidgetManager.getAppWidgetOptions(appWidgetId)
            val widthDp = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 140)
                .coerceAtLeast(100)
            val heightDp = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 140)
                .coerceAtLeast(100)

            val density = context.resources.displayMetrics.density.coerceIn(1.5f, 3.0f)
            var targetW = (widthDp * density).roundToInt()
            var targetH = (heightDp * density).roundToInt()
            val maxSide = max(targetW, targetH)
            if (maxSide > 540) {
                val s = 540f / maxSide.toFloat()
                targetW = (targetW * s).roundToInt()
                targetH = (targetH * s).roundToInt()
            }

            val stats = YearStats.today()
            val bmp = DotGridRenderer.renderCompactWidgetBitmap(
                widthPx = targetW,
                heightPx = targetH,
                stats = stats,
                fillMode = Prefs.fillMode(context),
                showBorder = Prefs.widgetBorder(context)
            )

            val launchIntent = Intent(context, MainActivity::class.java)
            val pi = PendingIntent.getActivity(
                context,
                2000 + appWidgetId,
                launchIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val views = RemoteViews(context.packageName, R.layout.widget_compact_count).apply {
                setImageViewBitmap(R.id.widget_image, bmp)
                setContentDescription(
                    R.id.widget_image,
                    "${stats.primaryNumber(Prefs.fillMode(context))} ${stats.compactLabel(Prefs.fillMode(context))}"
                )
                setOnClickPendingIntent(R.id.widget_root, pi)
            }
            appWidgetManager.updateAppWidget(appWidgetId, views)
        }
    }
}
