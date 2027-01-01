package com.dots.year

import android.content.Context
import android.graphics.Canvas
import android.util.AttributeSet
import android.view.GestureDetector
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import java.time.LocalDate

class DotsView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : View(context, attrs) {

    interface Listener {
        fun onDotInspected(dayIndex: Int, stats: YearStats)
        fun onDotLongPressed(dayIndex: Int, date: LocalDate)
        fun onSelectionCleared()
    }

    var listener: Listener? = null

    private var stats: YearStats = YearStats.today()
    private var config: RenderConfig = RenderConfig(
        fillMode = FillMode.REMAINING,
        layout = GridLayout.BLOCK,
        dotScale = 0.34f,
        showCaption = false,
        topPaddingFraction = 0.04f,
        bottomPaddingFraction = 0.04f,
        horizontalPaddingFraction = 0.09f
    )
    private val drawnDots = ArrayList<DrawnDot>(366)
    private var lastHapticIndex = -1

    private val clearSelectionRunnable = Runnable {
        if (config.selectedIndex != -1) {
            config = config.copy(selectedIndex = -1)
            lastHapticIndex = -1
            listener?.onSelectionCleared()
            invalidate()
        }
    }

    private val gestureDetector = GestureDetector(
        context,
        object : GestureDetector.SimpleOnGestureListener() {
            override fun onDown(e: MotionEvent): Boolean = true

            override fun onSingleTapUp(e: MotionEvent): Boolean {
                val hit = hitTest(e.x, e.y)
                if (hit != null) {
                    selectDot(hit.dayIndex, autoClearMs = 3000L)
                } else {
                    clearSelectionNow()
                }
                return true
            }

            override fun onLongPress(e: MotionEvent) {
                val hit = hitTest(e.x, e.y) ?: return
                performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                selectDot(hit.dayIndex, autoClearMs = 3500L)
                listener?.onDotLongPressed(hit.dayIndex, stats.dateForIndex(hit.dayIndex))
            }
        }
    )

    fun updateState(newStats: YearStats, newConfig: RenderConfig) {
        stats = newStats
        config = newConfig.copy(selectedIndex = config.selectedIndex)
        invalidate()
    }

    fun clearSelectionNow() {
        removeCallbacks(clearSelectionRunnable)
        if (config.selectedIndex != -1) {
            config = config.copy(selectedIndex = -1)
            lastHapticIndex = -1
            listener?.onSelectionCleared()
            invalidate()
        }
    }

    private fun selectDot(dayIndex: Int, autoClearMs: Long) {
        removeCallbacks(clearSelectionRunnable)
        if (dayIndex != lastHapticIndex) {
            performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
            lastHapticIndex = dayIndex
        }
        config = config.copy(selectedIndex = dayIndex)
        listener?.onDotInspected(dayIndex, stats)
        invalidate()
        postDelayed(clearSelectionRunnable, autoClearMs)
    }

    private fun hitTest(x: Float, y: Float): DrawnDot? {
        val threshold = (resources.displayMetrics.density * 24f).coerceAtLeast(36f)
        return DotGridRenderer.findNearestDot(drawnDots, x, y, threshold)
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        val handled = gestureDetector.onTouchEvent(event)
        if (event.actionMasked == MotionEvent.ACTION_MOVE && config.selectedIndex != -1) {
            val hit = hitTest(event.x, event.y)
            if (hit != null && hit.dayIndex != config.selectedIndex) {
                selectDot(hit.dayIndex, autoClearMs = 3000L)
            }
        }
        return handled || super.onTouchEvent(event)
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        DotGridRenderer.draw(
            canvas = canvas,
            width = width.toFloat(),
            height = height.toFloat(),
            stats = stats,
            config = config,
            outDots = drawnDots
        )
    }

    override fun onDetachedFromWindow() {
        removeCallbacks(clearSelectionRunnable)
        super.onDetachedFromWindow()
    }
}
