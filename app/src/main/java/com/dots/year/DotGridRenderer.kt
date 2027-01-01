package com.dots.year

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import java.time.LocalDate
import kotlin.math.hypot
import kotlin.math.min

data class RenderConfig(
    val fillMode: FillMode,
    val layout: GridLayout,
    val dotScale: Float,
    val markDate: LocalDate? = null,
    val showCaption: Boolean = true,
    val captionMode: CaptionMode = CaptionMode.COUNT,
    val topPaddingFraction: Float = 0.08f,
    val bottomPaddingFraction: Float = 0.10f,
    val horizontalPaddingFraction: Float = 0.09f,
    val drawBackground: Boolean = true,
    val selectedIndex: Int = -1,
    val showClockGuide: Boolean = false
)

data class DrawnDot(
    val dayIndex: Int,
    val cx: Float,
    val cy: Float,
    val radius: Float
)

object DotGridRenderer {
    private const val COLOR_BG = Color.WHITE
    private const val COLOR_BLACK = Color.BLACK
    private const val COLOR_PASSED_RING = 0x3A000000 // ~23% pure black outline
    private const val COLOR_REMAINING_GHOST = 0x26000000 // ~15% pure black faint dot
    private const val COLOR_CAPTION = 0x8C000000.toInt() // ~55% black
    private const val COLOR_GUIDE = 0x1F000000 // subtle wireframe clock guide while dragging

    private val filledPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = COLOR_BLACK
        style = Paint.Style.FILL
    }

    private val ghostPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = COLOR_REMAINING_GHOST
        style = Paint.Style.FILL
    }

    private val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = COLOR_PASSED_RING
        style = Paint.Style.STROKE
    }

    private val todayRingPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = COLOR_BLACK
        style = Paint.Style.STROKE
    }

    private val diamondPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = COLOR_BLACK
        style = Paint.Style.STROKE
    }

    private val guidePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = COLOR_GUIDE
        style = Paint.Style.FILL
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create("sans-serif-thin", Typeface.NORMAL)
        fontFeatureSettings = "tnum"
    }

    private val guideLinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = COLOR_GUIDE
        style = Paint.Style.STROKE
        strokeWidth = 2f
    }

    private val captionPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = COLOR_CAPTION
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create("sans-serif", Typeface.NORMAL)
        fontFeatureSettings = "tnum"
        letterSpacing = 0.04f
    }

    private val countNumberPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = COLOR_BLACK
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create("sans-serif-light", Typeface.NORMAL)
        fontFeatureSettings = "tnum"
    }

    private val diamondPath = Path()

    fun draw(
        canvas: Canvas,
        width: Float,
        height: Float,
        stats: YearStats,
        config: RenderConfig,
        outDots: MutableList<DrawnDot>? = null
    ) {
        outDots?.clear()
        if (config.drawBackground) {
            canvas.drawColor(COLOR_BG)
        }

        if (width <= 0f || height <= 0f) return

        val padX = width * config.horizontalPaddingFraction
        val padTop = height * config.topPaddingFraction
        val captionText = if (config.showCaption) {
            stats.captionText(config.captionMode, config.fillMode, config.markDate)
        } else ""
        val captionReserve = if (captionText.isNotEmpty()) {
            (min(width, height) * 0.07f).coerceIn(18f, 96f)
        } else 0f
        val padBottom = height * config.bottomPaddingFraction + captionReserve

        val boxLeft = padX
        val boxTop = padTop
        val boxWidth = (width - padX * 2f).coerceAtLeast(10f)
        val boxHeight = (height - padTop - padBottom).coerceAtLeast(10f)

        // Optional wireframe clock preview while user adjusts Lock Screen offset slider.
        if (config.showClockGuide && padTop > 40f) {
            val guideY = (padTop * 0.56f)
            guidePaint.textSize = (width * 0.16f).coerceIn(48f, 220f)
            canvas.drawText("09:41", width / 2f, guideY, guidePaint)
            guidePaint.textSize = (width * 0.032f).coerceIn(16f, 44f)
            canvas.drawText("LOCK CLOCK AREA", width / 2f, guideY + width * 0.055f, guidePaint)
            canvas.drawLine(boxLeft, padTop * 0.88f, width - padX, padTop * 0.88f, guideLinePaint)
        }

        val plan = GridGeometry.plan(stats, config.layout, boxWidth / boxHeight)

        // Compute dot pitch so every dot (including its outer stroke) fits cleanly inside the box.
        val pitchX = boxWidth / (plan.unitsWide + 1.0f)
        val pitchY = boxHeight / (plan.unitsHigh + 1.0f)
        val pitch = min(pitchX, pitchY)
        val radius = (pitch * config.dotScale).coerceAtLeast(1.4f)

        val gridPixelW = plan.unitsWide * pitch
        val gridPixelH = plan.unitsHigh * pitch
        val originX = boxLeft + (boxWidth - gridPixelW) / 2f
        val originY = boxTop + (boxHeight - gridPixelH) / 2f

        val todayIndex = stats.dayOfYear - 1
        val markIndex = if (config.markDate != null && config.markDate.year == stats.year) {
            config.markDate.dayOfYear - 1
        } else -1

        ringPaint.strokeWidth = (radius * 0.24f).coerceAtLeast(1.0f)
        todayRingPaint.strokeWidth = (radius * 0.30f).coerceAtLeast(1.3f)
        diamondPaint.strokeWidth = (radius * 0.24f).coerceAtLeast(1.2f)

        for (cell in plan.cells) {
            val cx = originX + cell.gridX * pitch
            val cy = originY + cell.gridY * pitch
            val idx = cell.dayIndex
            val isToday = idx == todayIndex
            val isPassed = idx < todayIndex
            val isMarked = idx == markIndex
            val isSelected = idx == config.selectedIndex

            outDots?.add(DrawnDot(idx, cx, cy, radius))

            val drawR = if (isSelected) radius * 1.28f else radius

            if (isMarked) {
                // Crisp black hollow diamond with centered core dot: unmistakable without adding color.
                val dr = drawR * 1.18f
                diamondPath.reset()
                diamondPath.moveTo(cx, cy - dr)
                diamondPath.lineTo(cx + dr, cy)
                diamondPath.lineTo(cx, cy + dr)
                diamondPath.lineTo(cx - dr, cy)
                diamondPath.close()
                canvas.drawPath(diamondPath, diamondPaint)
                if (isToday) {
                    canvas.drawCircle(cx, cy, drawR * 0.48f, filledPaint)
                } else {
                    val isSolid = when (config.fillMode) {
                        FillMode.REMAINING -> !isPassed
                        FillMode.ELAPSED -> isPassed
                    }
                    if (isSolid) {
                        canvas.drawCircle(cx, cy, drawR * 0.42f, filledPaint)
                    } else {
                        canvas.drawCircle(cx, cy, drawR * 0.28f, ringPaint)
                    }
                }
            } else if (isToday) {
                // Crisp black hollow ring with tiny black core dot: unmistakable today marker.
                canvas.drawCircle(cx, cy, drawR * 0.94f, todayRingPaint)
                canvas.drawCircle(cx, cy, drawR * 0.38f, filledPaint)
            } else {
                when (config.fillMode) {
                    FillMode.REMAINING -> {
                        if (isPassed) {
                            canvas.drawCircle(cx, cy, drawR * 0.72f, ringPaint)
                        } else {
                            canvas.drawCircle(cx, cy, drawR, filledPaint)
                        }
                    }
                    FillMode.ELAPSED -> {
                        if (isPassed) {
                            canvas.drawCircle(cx, cy, drawR, filledPaint)
                        } else {
                            canvas.drawCircle(cx, cy, drawR * 0.74f, ghostPaint)
                        }
                    }
                }
            }
        }

        if (captionText.isNotEmpty()) {
            val textSize = (min(width, height) * 0.032f).coerceIn(14f, 44f)
            captionPaint.textSize = textSize
            val captionY = originY + gridPixelH + radius + captionReserve * 0.76f
            val clampedY = min(captionY, height - height * config.bottomPaddingFraction * 0.55f)
            canvas.drawText(captionText, width / 2f, clampedY, captionPaint)
        }
    }

    /**
     * Compact 2x2 widget renderer: giant pure black tabular count + minimalist single-row/mini dot matrix.
     */
    fun renderCompactWidgetBitmap(
        widthPx: Int,
        heightPx: Int,
        stats: YearStats,
        fillMode: FillMode,
        showBorder: Boolean
    ): Bitmap {
        val w = widthPx.coerceIn(160, 640)
        val h = heightPx.coerceIn(160, 640)
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)

        drawWidgetCard(canvas, w.toFloat(), h.toFloat(), showBorder)

        val numStr = stats.primaryNumber(fillMode)
        val labelStr = stats.compactLabel(fillMode)
        val shortSide = min(w, h).toFloat()

        countNumberPaint.textSize = shortSide * 0.36f
        val numY = h * 0.44f
        canvas.drawText(numStr, w / 2f, numY, countNumberPaint)

        captionPaint.color = COLOR_CAPTION
        captionPaint.textSize = (shortSide * 0.095f).coerceIn(14f, 40f)
        canvas.drawText(labelStr, w / 2f, numY + shortSide * 0.145f, captionPaint)

        // Miniature minimalist progress dots: 12 dots representing the 12 months (or year completion).
        val dotCount = 12
        val dotAreaW = w * 0.62f
        val step = dotAreaW / (dotCount - 1)
        val dotR = (step * 0.25f).coerceIn(2.2f, 8.5f)
        val startX = (w - dotAreaW) / 2f
        val dotY = h * 0.77f
        val currentMonthIdx = stats.date.monthValue - 1

        ringPaint.strokeWidth = (dotR * 0.32f).coerceAtLeast(1.1f)
        todayRingPaint.strokeWidth = (dotR * 0.36f).coerceAtLeast(1.3f)

        for (i in 0 until dotCount) {
            val cx = startX + i * step
            when {
                i == currentMonthIdx -> {
                    canvas.drawCircle(cx, dotY, dotR * 0.98f, todayRingPaint)
                    canvas.drawCircle(cx, dotY, dotR * 0.36f, filledPaint)
                }
                fillMode == FillMode.REMAINING -> {
                    if (i < currentMonthIdx) {
                        canvas.drawCircle(cx, dotY, dotR * 0.74f, ringPaint)
                    } else {
                        canvas.drawCircle(cx, dotY, dotR, filledPaint)
                    }
                }
                else -> {
                    if (i < currentMonthIdx) {
                        canvas.drawCircle(cx, dotY, dotR, filledPaint)
                    } else {
                        canvas.drawCircle(cx, dotY, dotR * 0.74f, ghostPaint)
                    }
                }
            }
        }

        return bmp
    }

    /**
     * Resizable Home Screen / Keyguard dot-matrix widget bitmap.
     */
    fun renderGridWidgetBitmap(
        widthPx: Int,
        heightPx: Int,
        stats: YearStats,
        fillMode: FillMode,
        layout: GridLayout,
        dotScale: Float,
        showCaption: Boolean,
        captionMode: CaptionMode,
        markDate: LocalDate?,
        showBorder: Boolean
    ): Bitmap {
        val w = widthPx.coerceIn(180, 680)
        val h = heightPx.coerceIn(140, 680)
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)

        drawWidgetCard(canvas, w.toFloat(), h.toFloat(), showBorder)

        val effectiveCaption = if (showCaption) {
            if (captionMode == CaptionMode.DOTS_ONLY) CaptionMode.COUNT else captionMode
        } else {
            CaptionMode.DOTS_ONLY
        }

        val config = RenderConfig(
            fillMode = fillMode,
            layout = layout,
            dotScale = dotScale,
            markDate = markDate,
            showCaption = showCaption,
            captionMode = effectiveCaption,
            topPaddingFraction = 0.08f,
            bottomPaddingFraction = if (showCaption) 0.06f else 0.08f,
            horizontalPaddingFraction = 0.07f,
            drawBackground = false
        )
        draw(canvas, w.toFloat(), h.toFloat(), stats, config)
        return bmp
    }

    private fun drawWidgetCard(canvas: Canvas, w: Float, h: Float, showBorder: Boolean) {
        val corner = min(w, h) * 0.11f
        val rect = RectF(1f, 1f, w - 1f, h - 1f)
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_BG
            style = Paint.Style.FILL
        }
        canvas.drawRoundRect(rect, corner, corner, bgPaint)
        if (showBorder) {
            val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = 0x16000000
                style = Paint.Style.STROKE
                strokeWidth = 2f
            }
            canvas.drawRoundRect(rect, corner, corner, borderPaint)
        }
    }

    fun findNearestDot(dots: List<DrawnDot>, x: Float, y: Float, maxDistPx: Float): DrawnDot? {
        var best: DrawnDot? = null
        var bestDist = maxDistPx
        for (dot in dots) {
            val d = hypot(dot.cx - x, dot.cy - y)
            if (d < bestDist) {
                bestDist = d
                best = dot
            }
        }
        return best
    }
}
