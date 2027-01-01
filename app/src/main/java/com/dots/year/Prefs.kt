package com.dots.year

import android.content.Context
import android.content.SharedPreferences
import java.time.LocalDate

object Prefs {
    private const val PREF_NAME = "dots_year_prefs"

    private const val KEY_FILL_MODE = "fill_mode"
    private const val KEY_LAYOUT = "layout"
    private const val KEY_CAPTION_MODE = "caption_mode"
    private const val KEY_WIDGET_CAPTION = "widget_caption"
    private const val KEY_LOCK_CAPTION = "lock_caption"
    private const val KEY_DOT_SCALE = "dot_scale"
    private const val KEY_LOCK_OFFSET = "lock_offset"
    private const val KEY_WIDGET_BORDER = "widget_border"
    private const val KEY_AUTO_LOCK_WALLPAPER = "auto_lock_wallpaper"
    private const val KEY_AUTO_HOME_WALLPAPER = "auto_home_wallpaper"
    private const val KEY_MARK_DATE = "mark_date"
    private const val KEY_LAST_UPDATED = "last_updated"
    private const val KEY_LAST_WALLPAPER_UPDATE = "last_wallpaper_update"

    private fun sp(ctx: Context): SharedPreferences =
        ctx.applicationContext.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)

    fun fillMode(ctx: Context): FillMode =
        FillMode.fromKey(sp(ctx).getString(KEY_FILL_MODE, FillMode.REMAINING.key))

    fun setFillMode(ctx: Context, mode: FillMode) {
        sp(ctx).edit().putString(KEY_FILL_MODE, mode.key).apply()
    }

    fun layout(ctx: Context): GridLayout =
        GridLayout.fromKey(sp(ctx).getString(KEY_LAYOUT, GridLayout.BLOCK.key))

    fun setLayout(ctx: Context, layout: GridLayout) {
        sp(ctx).edit().putString(KEY_LAYOUT, layout.key).apply()
    }

    fun captionMode(ctx: Context): CaptionMode =
        CaptionMode.fromKey(sp(ctx).getString(KEY_CAPTION_MODE, CaptionMode.COUNT.key))

    fun setCaptionMode(ctx: Context, mode: CaptionMode) {
        sp(ctx).edit().putString(KEY_CAPTION_MODE, mode.key).apply()
    }

    fun widgetShowCaption(ctx: Context): Boolean =
        sp(ctx).getBoolean(KEY_WIDGET_CAPTION, true)

    fun setWidgetShowCaption(ctx: Context, show: Boolean) {
        sp(ctx).edit().putBoolean(KEY_WIDGET_CAPTION, show).apply()
    }

    fun lockShowCaption(ctx: Context): Boolean =
        sp(ctx).getBoolean(KEY_LOCK_CAPTION, true)

    fun setLockShowCaption(ctx: Context, show: Boolean) {
        sp(ctx).edit().putBoolean(KEY_LOCK_CAPTION, show).apply()
    }

    /** 0.22f (fine) to 0.42f (bold) fraction of dot pitch used as radius. */
    fun dotScale(ctx: Context): Float =
        sp(ctx).getFloat(KEY_DOT_SCALE, 0.34f).coerceIn(0.22f, 0.42f)

    fun setDotScale(ctx: Context, scale: Float) {
        sp(ctx).edit().putFloat(KEY_DOT_SCALE, scale.coerceIn(0.22f, 0.42f)).apply()
    }

    /** Top clearance ratio for lock screen clock (0.18f to 0.44f of height). */
    fun lockTopFraction(ctx: Context): Float =
        sp(ctx).getFloat(KEY_LOCK_OFFSET, 0.30f).coerceIn(0.18f, 0.44f)

    fun setLockTopFraction(ctx: Context, fraction: Float) {
        sp(ctx).edit().putFloat(KEY_LOCK_OFFSET, fraction.coerceIn(0.18f, 0.44f)).apply()
    }

    fun widgetBorder(ctx: Context): Boolean =
        sp(ctx).getBoolean(KEY_WIDGET_BORDER, true)

    fun setWidgetBorder(ctx: Context, enabled: Boolean) {
        sp(ctx).edit().putBoolean(KEY_WIDGET_BORDER, enabled).apply()
    }

    fun autoUpdateLockWallpaper(ctx: Context): Boolean =
        sp(ctx).getBoolean(KEY_AUTO_LOCK_WALLPAPER, false)

    fun setAutoUpdateLockWallpaper(ctx: Context, enabled: Boolean) {
        sp(ctx).edit().putBoolean(KEY_AUTO_LOCK_WALLPAPER, enabled).apply()
    }

    fun autoUpdateHomeWallpaper(ctx: Context): Boolean =
        sp(ctx).getBoolean(KEY_AUTO_HOME_WALLPAPER, false)

    fun setAutoUpdateHomeWallpaper(ctx: Context, enabled: Boolean) {
        sp(ctx).edit().putBoolean(KEY_AUTO_HOME_WALLPAPER, enabled).apply()
    }

    fun markDate(ctx: Context): LocalDate? {
        val raw = sp(ctx).getString(KEY_MARK_DATE, null) ?: return null
        return runCatching { LocalDate.parse(raw) }.getOrNull()
    }

    fun setMarkDate(ctx: Context, date: LocalDate?) {
        val ed = sp(ctx).edit()
        if (date == null) ed.remove(KEY_MARK_DATE) else ed.putString(KEY_MARK_DATE, date.toString())
        ed.apply()
    }

    fun lastUpdatedDate(ctx: Context): String? =
        sp(ctx).getString(KEY_LAST_UPDATED, null)

    fun setLastUpdatedDate(ctx: Context, isoDate: String) {
        sp(ctx).edit().putString(KEY_LAST_UPDATED, isoDate).apply()
    }

    fun lastWallpaperDate(ctx: Context): String? =
        sp(ctx).getString(KEY_LAST_WALLPAPER_UPDATE, null)

    fun setLastWallpaperDate(ctx: Context, isoDate: String) {
        sp(ctx).edit().putString(KEY_LAST_WALLPAPER_UPDATE, isoDate).apply()
    }
}
