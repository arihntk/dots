package com.dots.year

import android.app.Activity
import android.app.Dialog
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.Window
import android.view.WindowInsetsController
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.concurrent.Executors
import kotlin.math.roundToInt

class MainActivity : Activity(), DotsView.Listener {

    private lateinit var rootLayout: LinearLayout
    private lateinit var dotsView: DotsView
    private lateinit var countText: TextView
    private lateinit var captionText: TextView

    private val bgExecutor = Executors.newSingleThreadExecutor()
    private var currentStats: YearStats = YearStats.today()
    private var isInspecting = false
    private var previewClockGuide = false
    private var activeSheet: Dialog? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        buildUi()
        setupWhiteSystemBars()
        DailyUpdateScheduler.ensureScheduled(this)
    }

    override fun onResume() {
        super.onResume()
        val today = YearStats.today()
        val dateChanged = today.date != currentStats.date ||
            Prefs.lastUpdatedDate(this) != today.date.toString()
        currentStats = today
        refreshCanvasAndLabels()
        if (dateChanged) {
            bgExecutor.execute {
                WidgetUpdater.updateAll(applicationContext, forceWallpaper = true)
            }
        }
    }

    override fun onDestroy() {
        runCatching { activeSheet?.dismiss() }
        activeSheet = null
        bgExecutor.shutdown()
        super.onDestroy()
    }

    private fun setupWhiteSystemBars() {
        window.setBackgroundDrawable(ColorDrawable(Color.WHITE))
        val decor = window.decorView
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.VANILLA_ICE_CREAM) {
                @Suppress("DEPRECATION")
                window.setDecorFitsSystemWindows(false)
                @Suppress("DEPRECATION")
                window.statusBarColor = Color.TRANSPARENT
                @Suppress("DEPRECATION")
                window.navigationBarColor = Color.TRANSPARENT
            }
            val lightBars = WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS or
                WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS
            val applyAppearance = {
                runCatching {
                    (decor.windowInsetsController ?: window.insetsController)
                        ?.setSystemBarsAppearance(lightBars, lightBars)
                }
            }
            applyAppearance()
            decor.post { applyAppearance() }
        } else {
            @Suppress("DEPRECATION")
            window.statusBarColor = Color.WHITE
            @Suppress("DEPRECATION")
            window.navigationBarColor = Color.WHITE
            @Suppress("DEPRECATION")
            var flags = View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
                @Suppress("DEPRECATION")
                flags = flags or View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR
            }
            @Suppress("DEPRECATION")
            decor.systemUiVisibility = flags
        }
    }

    private fun buildUi() {
        rootLayout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.WHITE)
            gravity = Gravity.CENTER_HORIZONTAL
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            rootLayout.setOnApplyWindowInsetsListener { v, insets ->
                val sys = insets.getInsets(
                    android.view.WindowInsets.Type.systemBars() or
                        android.view.WindowInsets.Type.displayCutout()
                )
                v.setPadding(sys.left, sys.top, sys.right, sys.bottom)
                insets
            }
        }

        // Main dot canvas occupying almost the entire white viewport.
        dotsView = DotsView(this).apply {
            listener = this@MainActivity
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                0,
                1f
            )
        }
        rootLayout.addView(dotsView)

        // Quiet centered count block directly beneath the dots.
        val counterContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(24), dp(4), dp(24), dp(14))
            setOnClickListener {
                if (isInspecting) {
                    dotsView.clearSelectionNow()
                    return@setOnClickListener
                }
                val next = Prefs.captionMode(this@MainActivity).next()
                Prefs.setCaptionMode(this@MainActivity, next)
                refreshAll(syncWallpaper = false)
            }
        }

        countText = TextView(this).apply {
            setTextColor(Color.BLACK)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 34f)
            typeface = Typeface.create("sans-serif-light", Typeface.NORMAL)
            fontFeatureSettings = "tnum"
            gravity = Gravity.CENTER
            letterSpacing = -0.02f
        }
        counterContainer.addView(countText)

        captionText = TextView(this).apply {
            setTextColor(0x8C000000.toInt())
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            typeface = Typeface.create("sans-serif", Typeface.NORMAL)
            fontFeatureSettings = "tnum"
            gravity = Gravity.CENTER
            letterSpacing = 0.06f
            setPadding(0, dp(2), 0, 0)
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
        }
        counterContainer.addView(captionText)
        rootLayout.addView(counterContainer)

        // Ultra-subtle single hairline divider.
        val divider = View(this).apply {
            setBackgroundColor(0x10000000)
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                1
            ).apply {
                leftMargin = dp(40)
                rightMargin = dp(40)
            }
        }
        rootLayout.addView(divider)

        // Quiet monochrome bottom navigation links.
        val navRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(dp(16), dp(14), dp(16), dp(18))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }
        navRow.addView(navButton("Lock Screen") { showLockScreenSheet() })
        navRow.addView(dotSep())
        navRow.addView(navButton("Widget") { showWidgetSheet() })
        navRow.addView(dotSep())
        navRow.addView(navButton("Customize") { showCustomizeSheet() })
        rootLayout.addView(navRow)

        setContentView(rootLayout)
        rootLayout.requestApplyInsets()
        refreshCanvasAndLabels()
    }

    private fun refreshCanvasAndLabels() {
        val fillMode = Prefs.fillMode(this)
        val layout = Prefs.layout(this)
        val captionMode = Prefs.captionMode(this)
        val dotScale = Prefs.dotScale(this)
        val markDate = Prefs.markDate(this)
        val topPad = if (previewClockGuide) Prefs.lockTopFraction(this) else 0.07f

        dotsView.updateState(
            currentStats,
            RenderConfig(
                fillMode = fillMode,
                layout = layout,
                dotScale = dotScale,
                markDate = markDate,
                showCaption = false,
                captionMode = captionMode,
                topPaddingFraction = topPad,
                bottomPaddingFraction = 0.03f,
                horizontalPaddingFraction = 0.095f,
                drawBackground = true,
                showClockGuide = previewClockGuide
            )
        )

        if (!isInspecting) {
            if (captionMode == CaptionMode.DOTS_ONLY) {
                countText.visibility = View.GONE
                captionText.text = " "
            } else {
                countText.visibility = View.VISIBLE
                countText.text = currentStats.primaryNumber(fillMode)
                captionText.text = currentStats.captionText(captionMode, fillMode, markDate)
            }
        }
    }

    private fun refreshAll(syncWallpaper: Boolean) {
        refreshCanvasAndLabels()
        bgExecutor.execute {
            WidgetUpdater.updateAll(applicationContext, forceWallpaper = syncWallpaper)
        }
    }

    override fun onDotInspected(dayIndex: Int, stats: YearStats) {
        isInspecting = true
        val markDate = Prefs.markDate(this)
        val fillMode = Prefs.fillMode(this)
        countText.visibility = View.VISIBLE
        val d = stats.dateForIndex(dayIndex)
        countText.text = if (fillMode == FillMode.ELAPSED) "${d.dayOfYear}" else "${stats.totalDays - d.dayOfYear}"
        captionText.text = stats.formatInspect(dayIndex, markDate)
    }

    override fun onDotLongPressed(dayIndex: Int, date: LocalDate) {
        val existing = Prefs.markDate(this)
        if (existing == date) {
            Prefs.setMarkDate(this, null)
            toast("Mark cleared")
        } else {
            Prefs.setMarkDate(this, date)
            val label = date.format(DateTimeFormatter.ofPattern("MMM d", Locale.US))
            toast("Marked $label")
        }
        val fillMode = Prefs.fillMode(this)
        isInspecting = true
        countText.visibility = View.VISIBLE
        countText.text = if (fillMode == FillMode.ELAPSED) "${date.dayOfYear}" else "${currentStats.totalDays - date.dayOfYear}"
        captionText.text = currentStats.formatInspect(dayIndex, Prefs.markDate(this))
        refreshAll(syncWallpaper = true)
    }

    override fun onSelectionCleared() {
        isInspecting = false
        refreshCanvasAndLabels()
    }

    // --- Minimalist Bottom Sheets ---

    private fun createSheet(title: String, onDismiss: (() -> Unit)? = null): Pair<Dialog, LinearLayout> {
        activeSheet?.dismiss()
        val dialog = Dialog(this).apply {
            requestWindowFeature(Window.FEATURE_NO_TITLE)
            setCanceledOnTouchOutside(true)
            setOnDismissListener {
                if (activeSheet === this) activeSheet = null
                onDismiss?.invoke()
            }
        }

        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable().apply {
                setColor(Color.WHITE)
                cornerRadii = floatArrayOf(
                    dp(24).toFloat(), dp(24).toFloat(),
                    dp(24).toFloat(), dp(24).toFloat(),
                    0f, 0f, 0f, 0f
                )
                setStroke(1, 0x14000000)
            }
            setPadding(dp(24), dp(12), dp(24), dp(28))
        }

        // Tiny grabber pill.
        val handle = View(this).apply {
            background = GradientDrawable().apply {
                setColor(0x26000000)
                cornerRadius = dp(2).toFloat()
            }
            layoutParams = LinearLayout.LayoutParams(dp(34), dp(3)).apply {
                gravity = Gravity.CENTER_HORIZONTAL
                bottomMargin = dp(18)
            }
        }
        container.addView(handle)

        val titleView = TextView(this).apply {
            text = title
            setTextColor(Color.BLACK)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            letterSpacing = 0.02f
            setPadding(0, 0, 0, dp(16))
        }
        container.addView(titleView)

        dialog.setContentView(container)
        dialog.window?.apply {
            setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            setGravity(Gravity.BOTTOM)
            setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            setDimAmount(0.14f)
        }
        activeSheet = dialog
        return dialog to container
    }

    private fun showLockScreenSheet() {
        val (dialog, body) = createSheet(
            title = "Lock Screen",
            onDismiss = {
                previewClockGuide = false
                refreshCanvasAndLabels()
            }
        )

        body.addView(primaryButton("Set lock screen only") {
            toast("Updating lock screen…")
            bgExecutor.execute {
                val res = WallpaperHelper.applyWallpaper(applicationContext, applyLock = true, applyHome = false)
                runOnUiThread {
                    if (res.isSuccess) {
                        toast("Lock screen set · auto-updates daily")
                        dialog.dismiss()
                    } else {
                        toast("Couldn't set wallpaper")
                    }
                }
            }
        })

        body.addView(space(10))

        body.addView(secondaryButton("Set lock & home screen") {
            toast("Updating wallpapers…")
            bgExecutor.execute {
                val res = WallpaperHelper.applyWallpaper(applicationContext, applyLock = true, applyHome = true)
                runOnUiThread {
                    if (res.isSuccess) {
                        toast("Lock & home set · auto-updates daily")
                        dialog.dismiss()
                    } else {
                        toast("Couldn't set wallpaper")
                    }
                }
            }
        })

        body.addView(space(10))

        body.addView(secondaryButton("Use live wallpaper") {
            runCatching {
                startActivity(WallpaperHelper.liveWallpaperPickerIntent(this))
                dialog.dismiss()
            }.onFailure {
                toast("Live wallpaper picker unavailable on this device")
            }
        })

        body.addView(hairlineSpacer())

        body.addView(toggleRow("Auto-update daily", Prefs.autoUpdateLockWallpaper(this)) { enabled ->
            Prefs.setAutoUpdateLockWallpaper(this, enabled)
            if (enabled) DailyUpdateScheduler.ensureScheduled(this)
        })

        body.addView(toggleRow("Show count on wallpaper", Prefs.lockShowCaption(this)) { enabled ->
            Prefs.setLockShowCaption(this, enabled)
            if (Prefs.autoUpdateLockWallpaper(this) || Prefs.autoUpdateHomeWallpaper(this)) {
                bgExecutor.execute { WallpaperHelper.refreshAutoWallpapers(applicationContext) }
            }
        })

        // Clock vertical offset slider with live guide preview on the canvas behind.
        val offsetLabel = rowLabel("Clock clearance")
        body.addView(offsetLabel)

        val currentFraction = Prefs.lockTopFraction(this)
        val initialProgress = (((currentFraction - 0.18f) / (0.44f - 0.18f)) * 100f).roundToInt().coerceIn(0, 100)
        val slider = minimalSeekBar(initialProgress) { progress, fromUser, finished ->
            if (fromUser) {
                val frac = 0.18f + (progress / 100f) * (0.44f - 0.18f)
                Prefs.setLockTopFraction(this, frac)
                previewClockGuide = !finished
                refreshCanvasAndLabels()
                if (finished) {
                    WallpaperHelper.notifyLiveWallpaper(this)
                }
            }
        }
        body.addView(slider)

        val nextLabel = DailyUpdateScheduler.nextUpdateLabel()
        val exactOk = DailyUpdateScheduler.canScheduleExact(this)
        val footerText = if (exactOk) {
            "Auto-updates at 00:00 · Next: $nextLabel"
        } else {
            "Auto-updates daily · Next: $nextLabel (tap for exact 00:00)"
        }
        val footer = footnote(footerText)
        if (!exactOk && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            footer.setOnClickListener {
                runCatching {
                    val intent = Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
                        data = Uri.parse("package:$packageName")
                    }
                    startActivity(intent)
                }
            }
        }
        body.addView(footer)

        dialog.show()
    }

    private fun showWidgetSheet() {
        val (dialog, body) = createSheet("Home Screen Widget")

        body.addView(primaryButton("Add dot matrix widget  (4×3)") {
            requestPinWidget(YearDotsWidgetProvider::class.java, "Year Dots")
            dialog.dismiss()
        })

        body.addView(space(10))

        body.addView(secondaryButton("Add minimal count widget  (2×2)") {
            requestPinWidget(CompactCountWidgetProvider::class.java, "Days Left")
            dialog.dismiss()
        })

        body.addView(hairlineSpacer())

        body.addView(toggleRow("Show count in matrix widget", Prefs.widgetShowCaption(this)) { enabled ->
            Prefs.setWidgetShowCaption(this, enabled)
            refreshAll(syncWallpaper = false)
        })

        body.addView(toggleRow("Hairline border", Prefs.widgetBorder(this)) { enabled ->
            Prefs.setWidgetBorder(this, enabled)
            refreshAll(syncWallpaper = false)
        })

        body.addView(
            footnote("Widgets resize freely and update automatically every day. Lock screen (keyguard) widgets are also enabled on supported devices.")
        )

        dialog.show()
    }

    private fun showCustomizeSheet() {
        val (dialog, body) = createSheet("Customize")

        body.addView(rowLabel("Black dots represent"))
        body.addView(
            segmentedRow(
                options = listOf("Days left", "Days passed"),
                selectedIndex = if (Prefs.fillMode(this) == FillMode.REMAINING) 0 else 1
            ) { idx ->
                Prefs.setFillMode(this, if (idx == 0) FillMode.REMAINING else FillMode.ELAPSED)
                refreshAll(syncWallpaper = true)
            }
        )

        body.addView(space(14))
        body.addView(rowLabel("Layout"))
        body.addView(
            segmentedRow(
                options = listOf("Grid", "Months"),
                selectedIndex = if (Prefs.layout(this) == GridLayout.BLOCK) 0 else 1
            ) { idx ->
                Prefs.setLayout(this, if (idx == 0) GridLayout.BLOCK else GridLayout.MONTHS)
                refreshAll(syncWallpaper = true)
            }
        )

        body.addView(space(14))
        body.addView(rowLabel("Caption"))
        val captionOptions = CaptionMode.entries
        body.addView(
            segmentedRow(
                options = listOf("Count", "%", "Weeks", "None"),
                selectedIndex = captionOptions.indexOf(Prefs.captionMode(this)).coerceAtLeast(0)
            ) { idx ->
                Prefs.setCaptionMode(this, captionOptions[idx])
                refreshAll(syncWallpaper = true)
            }
        )

        body.addView(space(14))
        body.addView(rowLabel("Dot weight"))
        val scale = Prefs.dotScale(this)
        val initialProgress = (((scale - 0.22f) / (0.42f - 0.22f)) * 100f).roundToInt().coerceIn(0, 100)
        body.addView(
            minimalSeekBar(initialProgress) { progress, fromUser, finished ->
                if (fromUser) {
                    val newScale = 0.22f + (progress / 100f) * (0.42f - 0.22f)
                    Prefs.setDotScale(this, newScale)
                    refreshCanvasAndLabels()
                    if (finished) {
                        refreshAll(syncWallpaper = true)
                    }
                }
            }
        )

        val mark = Prefs.markDate(this)
        body.addView(hairlineSpacer())
        if (mark != null) {
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(0, dp(4), 0, dp(4))
            }
            val label = TextView(this).apply {
                val formatted = mark.format(DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.US))
                val days = currentStats.daysUntilMark(mark)
                text = if (days != null && days >= 0) "Mark: $formatted (${days}d)" else "Mark: $formatted"
                setTextColor(Color.BLACK)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            }
            val clearBtn = TextView(this).apply {
                text = "Clear"
                setTextColor(0x99000000.toInt())
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
                setPadding(dp(12), dp(6), dp(4), dp(6))
                setOnClickListener {
                    Prefs.setMarkDate(this@MainActivity, null)
                    refreshAll(syncWallpaper = true)
                    dialog.dismiss()
                }
            }
            row.addView(label)
            row.addView(clearBtn)
            body.addView(row)
        } else {
            body.addView(footnote("Tip: tap any dot to inspect its date, or long-press a dot to place a quiet diamond mark."))
        }

        val syncRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(10), 0, 0)
        }
        val statusTxt = TextView(this).apply {
            text = "Next auto-update: ${DailyUpdateScheduler.nextUpdateLabel()} · 00:00"
            setTextColor(0x73000000)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
            fontFeatureSettings = "tnum"
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        val syncNow = TextView(this).apply {
            text = "Sync now"
            setTextColor(Color.BLACK)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            setPadding(dp(12), dp(6), dp(2), dp(6))
            setOnClickListener {
                bgExecutor.execute {
                    WidgetUpdater.updateAll(applicationContext, forceWallpaper = true)
                    DailyUpdateScheduler.ensureScheduled(applicationContext)
                    runOnUiThread { toast("Synced") }
                }
            }
        }
        syncRow.addView(statusTxt)
        syncRow.addView(syncNow)
        body.addView(syncRow)

        dialog.show()
    }

    private fun requestPinWidget(providerClass: Class<*>, label: String) {
        val awm = AppWidgetManager.getInstance(this)
        val provider = ComponentName(this, providerClass)
        if (awm.isRequestPinAppWidgetSupported) {
            val callback = PendingIntent.getBroadcast(
                this,
                0,
                Intent(this, DailyUpdateReceiver::class.java).apply {
                    action = DailyUpdateScheduler.ACTION_DAILY_UPDATE
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val requested = awm.requestPinAppWidget(provider, null, callback)
            if (!requested) {
                toast("Long-press home screen → Widgets → Dots ($label)")
            }
        } else {
            toast("Long-press home screen → Widgets → Dots ($label)")
        }
    }

    // --- Minimalist Pure-Code UI Builders ---

    private fun navButton(label: String, onClick: () -> Unit): TextView =
        TextView(this).apply {
            text = label
            setTextColor(0x99000000.toInt())
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
            typeface = Typeface.create("sans-serif", Typeface.NORMAL)
            letterSpacing = 0.04f
            setPadding(dp(12), dp(8), dp(12), dp(8))
            setOnClickListener { onClick() }
        }

    private fun dotSep(): TextView =
        TextView(this).apply {
            text = "·"
            setTextColor(0x40000000)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            setPadding(dp(2), 0, dp(2), 0)
        }

    private fun primaryButton(label: String, onClick: () -> Unit): TextView =
        TextView(this).apply {
            text = label
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                setColor(Color.BLACK)
                cornerRadius = dp(24).toFloat()
            }
            setPadding(dp(20), dp(14), dp(20), dp(14))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
            setOnClickListener { onClick() }
        }

    private fun secondaryButton(label: String, onClick: () -> Unit): TextView =
        TextView(this).apply {
            text = label
            setTextColor(Color.BLACK)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            typeface = Typeface.create("sans-serif", Typeface.NORMAL)
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                setColor(Color.WHITE)
                cornerRadius = dp(24).toFloat()
                setStroke(dp(1), 0x2E000000)
            }
            setPadding(dp(20), dp(13), dp(20), dp(13))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
            setOnClickListener { onClick() }
        }

    private fun toggleRow(
        title: String,
        initial: Boolean,
        onToggle: (Boolean) -> Unit
    ): View {
        var state = initial
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(10), 0, dp(10))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }
        val label = TextView(this).apply {
            text = title
            setTextColor(Color.BLACK)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }

        val track = FrameLayout(this).apply {
            layoutParams = LinearLayout.LayoutParams(dp(42), dp(24))
        }
        val knob = View(this).apply {
            layoutParams = FrameLayout.LayoutParams(dp(16), dp(16), Gravity.CENTER_VERTICAL)
        }
        track.addView(knob)

        fun renderToggle() {
            track.background = GradientDrawable().apply {
                setColor(if (state) Color.BLACK else Color.WHITE)
                cornerRadius = dp(12).toFloat()
                setStroke(dp(1), if (state) Color.BLACK else 0x3A000000)
            }
            knob.background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(if (state) Color.WHITE else 0x99000000.toInt())
            }
            val lp = knob.layoutParams as FrameLayout.LayoutParams
            lp.leftMargin = if (state) dp(22) else dp(4)
            knob.layoutParams = lp
        }
        renderToggle()

        row.setOnClickListener {
            state = !state
            renderToggle()
            onToggle(state)
        }
        row.addView(label)
        row.addView(track)
        return row
    }

    private fun segmentedRow(
        options: List<String>,
        selectedIndex: Int,
        onSelect: (Int) -> Unit
    ): View {
        var current = selectedIndex
        val container = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            background = GradientDrawable().apply {
                setColor(Color.WHITE)
                cornerRadius = dp(20).toFloat()
                setStroke(dp(1), 0x22000000)
            }
            setPadding(dp(3), dp(3), dp(3), dp(3))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }
        val buttons = ArrayList<TextView>(options.size)

        fun renderSegments() {
            for (i in buttons.indices) {
                val selected = i == current
                buttons[i].setTextColor(if (selected) Color.WHITE else 0xA6000000.toInt())
                buttons[i].background = GradientDrawable().apply {
                    setColor(if (selected) Color.BLACK else Color.TRANSPARENT)
                    cornerRadius = dp(17).toFloat()
                }
            }
        }

        options.forEachIndexed { idx, label ->
            val tv = TextView(this).apply {
                text = label
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                gravity = Gravity.CENTER
                setPadding(dp(8), dp(9), dp(8), dp(9))
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                setOnClickListener {
                    if (current != idx) {
                        current = idx
                        renderSegments()
                        onSelect(idx)
                    }
                }
            }
            buttons.add(tv)
            container.addView(tv)
        }
        renderSegments()
        return container
    }

    private fun minimalSeekBar(
        initialProgress: Int,
        onChange: (progress: Int, fromUser: Boolean, finished: Boolean) -> Unit
    ): SeekBar = SeekBar(this).apply {
        max = 100
        progress = initialProgress
        progressDrawable = resources.getDrawable(R.drawable.seek_track, theme)
        thumb = resources.getDrawable(R.drawable.seek_thumb, theme)
        splitTrack = false
        setPadding(dp(6), dp(10), dp(6), dp(10))
        layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        )
        setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar?, p: Int, fromUser: Boolean) {
                onChange(p, fromUser, false)
            }
            override fun onStartTrackingTouch(seekBar: SeekBar?) {}
            override fun onStopTrackingTouch(seekBar: SeekBar?) {
                onChange(seekBar?.progress ?: initialProgress, true, true)
            }
        })
    }

    private fun rowLabel(text: String): TextView = TextView(this).apply {
        this.text = text
        setTextColor(0x80000000.toInt())
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
        letterSpacing = 0.04f
        setPadding(0, dp(4), 0, dp(6))
    }

    private fun footnote(text: String): TextView = TextView(this).apply {
        this.text = text
        setTextColor(0x73000000)
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
        setLineSpacing(dp(2).toFloat(), 1f)
        setPadding(0, dp(10), 0, 0)
    }

    private fun hairlineSpacer(): View = View(this).apply {
        setBackgroundColor(0x12000000)
        layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            1
        ).apply {
            topMargin = dp(16)
            bottomMargin = dp(10)
        }
    }

    private fun space(dpVal: Int): View = View(this).apply {
        layoutParams = LinearLayout.LayoutParams(1, dp(dpVal))
    }

    private fun toast(msg: String) {
        Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
    }

    private fun dp(value: Int): Int =
        (value * resources.displayMetrics.density).roundToInt()
}
