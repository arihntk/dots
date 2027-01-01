package com.dots.year

import java.time.LocalDate
import java.time.Month
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.ln

enum class FillMode(val key: String) {
    REMAINING("remaining"),
    ELAPSED("elapsed");

    companion object {
        fun fromKey(key: String?): FillMode =
            entries.firstOrNull { it.key == key } ?: REMAINING
    }
}

enum class GridLayout(val key: String) {
    BLOCK("block"),
    MONTHS("months");

    companion object {
        fun fromKey(key: String?): GridLayout =
            entries.firstOrNull { it.key == key } ?: BLOCK
    }
}

enum class CaptionMode(val key: String) {
    COUNT("count"),
    PERCENT("percent"),
    WEEKS("weeks"),
    DOTS_ONLY("dots_only");

    fun next(): CaptionMode {
        val values = entries
        return values[(ordinal + 1) % values.size]
    }

    companion object {
        fun fromKey(key: String?): CaptionMode =
            entries.firstOrNull { it.key == key } ?: COUNT
    }
}

data class YearStats(
    val date: LocalDate
) {
    val year: Int = date.year
    val totalDays: Int = date.lengthOfYear()
    val dayOfYear: Int = date.dayOfYear
    val daysPassed: Int = dayOfYear - 1
    val daysLeft: Int = totalDays - dayOfYear
    val daysLeftInclusive: Int = totalDays - dayOfYear + 1
    val percentElapsed: Double = (daysPassed.toDouble() / totalDays.toDouble()) * 100.0
    val weeksLeft: Int = daysLeft / 7
    val remainderDays: Int = daysLeft % 7
    val quarter: Int = ((date.monthValue - 1) / 3) + 1

    fun dateForIndex(index: Int): LocalDate {
        require(index in 0 until totalDays) { "Index $index out of range 0..${totalDays - 1}" }
        return LocalDate.ofYearDay(year, index + 1)
    }

    fun daysUntilMark(markDate: LocalDate?): Long? {
        if (markDate == null || markDate.year != year) return null
        return ChronoUnit.DAYS.between(date, markDate)
    }

    fun primaryNumber(fillMode: FillMode): String = when (fillMode) {
        FillMode.REMAINING -> daysLeft.toString()
        FillMode.ELAPSED -> dayOfYear.toString()
    }

    fun captionText(
        captionMode: CaptionMode,
        fillMode: FillMode,
        markDate: LocalDate? = null,
        includeYear: Boolean = true
    ): String {
        if (captionMode == CaptionMode.DOTS_ONLY) return ""
        val yearSuffix = if (includeYear) " · $year" else ""
        val markOffset = daysUntilMark(markDate)
        val base = when (captionMode) {
            CaptionMode.COUNT -> when {
                fillMode == FillMode.ELAPSED -> "day $dayOfYear of $totalDays$yearSuffix"
                daysLeft == 0 -> "last day$yearSuffix"
                daysLeft == 1 -> "1 day left$yearSuffix"
                else -> "$daysLeft days left$yearSuffix"
            }
            CaptionMode.PERCENT -> {
                val pct = String.format(Locale.US, "%.1f", percentElapsed)
                "$dayOfYear/$totalDays · $pct%"
            }
            CaptionMode.WEEKS -> {
                if (daysLeft == 0) "last day · Q$quarter"
                else "${weeksLeft}w ${remainderDays}d left · Q$quarter"
            }
            CaptionMode.DOTS_ONLY -> ""
        }
        return if (markOffset != null && captionMode == CaptionMode.COUNT && markOffset >= 0) {
            if (markOffset == 0L) "$base · marked today" else "$base · ${markOffset}d to mark"
        } else {
            base
        }
    }

    fun compactLabel(fillMode: FillMode): String = when {
        fillMode == FillMode.ELAPSED -> "of $totalDays"
        daysLeft == 0 -> "last day"
        daysLeft == 1 -> "day left"
        else -> "days left"
    }

    fun formatInspect(index: Int, markDate: LocalDate?): String {
        val d = dateForIndex(index)
        val dayNum = d.dayOfYear
        val leftFromDot = totalDays - dayNum
        val dateStr = d.format(SHORT_DATE_FMT)
        val status = when {
            d == date -> "today"
            d.isBefore(date) -> "passed"
            else -> "${leftFromDot} left"
        }
        val marked = if (markDate == d) " · marked" else ""
        return "$dateStr · Day $dayNum · $status$marked"
    }

    fun monthLengths(): IntArray = IntArray(12) { idx ->
        Month.of(idx + 1).length(date.isLeapYear)
    }

    companion object {
        private val SHORT_DATE_FMT: DateTimeFormatter =
            DateTimeFormatter.ofPattern("MMM d", Locale.US)

        fun today(): YearStats = YearStats(LocalDate.now())
    }
}

data class DotCell(
    val dayIndex: Int,
    val gridX: Float,
    val gridY: Float
)

data class GridPlan(
    val cells: List<DotCell>,
    val unitsWide: Float,
    val unitsHigh: Float,
    val cols: Int,
    val rows: Int
)

object GridGeometry {
    /**
     * Computes dot positions in normalized grid units (pitch = 1.0 between adjacent dots)
     * optimized for the target box aspect ratio (width / height).
     */
    fun plan(
        stats: YearStats,
        layout: GridLayout,
        targetAspect: Float
    ): GridPlan {
        val safeAspect = targetAspect.coerceIn(0.35f, 4.0f)
        return when (layout) {
            GridLayout.BLOCK -> planBlock(stats.totalDays, safeAspect)
            GridLayout.MONTHS -> planMonths(stats.monthLengths(), safeAspect)
        }
    }

    internal fun chooseBlockColumns(totalDays: Int, targetAspect: Float): Int {
        var bestCols = 16
        var bestScore = Double.MAX_VALUE
        for (cols in 7..37) {
            val rows = ceil(totalDays.toDouble() / cols.toDouble()).toInt()
            val gridAspect = cols.toDouble() / rows.toDouble()
            val aspectError = abs(ln(gridAspect / targetAspect.toDouble()))
            val lastRowCount = totalDays - (rows - 1) * cols
            // Penalize lonely orphan dots on the final row so the monolith feels intentional.
            val orphanPenalty = when {
                lastRowCount == cols -> -0.02
                lastRowCount <= 2 -> 0.22
                lastRowCount <= 4 -> 0.08
                else -> 0.0
            }
            val score = aspectError + orphanPenalty
            if (score < bestScore) {
                bestScore = score
                bestCols = cols
            }
        }
        return bestCols
    }

    private fun planBlock(totalDays: Int, targetAspect: Float): GridPlan {
        val cols = chooseBlockColumns(totalDays, targetAspect)
        val rows = ceil(totalDays.toDouble() / cols.toDouble()).toInt()
        val cells = ArrayList<DotCell>(totalDays)
        for (i in 0 until totalDays) {
            val c = i % cols
            val r = i / cols
            cells.add(DotCell(i, c.toFloat(), r.toFloat()))
        }
        return GridPlan(
            cells = cells,
            unitsWide = (cols - 1).coerceAtLeast(1).toFloat(),
            unitsHigh = (rows - 1).coerceAtLeast(1).toFloat(),
            cols = cols,
            rows = rows
        )
    }

    private fun planMonths(monthLengths: IntArray, targetAspect: Float): GridPlan {
        val cells = ArrayList<DotCell>(366)
        if (targetAspect >= 1.6f) {
            // Wide horizontal layout: 12 crisp month rows of up to 31 dots.
            var idx = 0
            var maxLen = 31
            for (m in 0 until 12) {
                val len = monthLengths[m]
                if (len > maxLen) maxLen = len
                for (d in 0 until len) {
                    cells.add(DotCell(idx++, d.toFloat(), m.toFloat()))
                }
            }
            return GridPlan(
                cells = cells,
                unitsWide = (maxLen - 1).toFloat(),
                unitsHigh = 11f,
                cols = maxLen,
                rows = 12
            )
        }

        // Grouped mini-calendar blocks (each month is 7 dots wide x up to 5 rows tall).
        val monthCols: Int
        val monthRows: Int
        val gapX: Float
        val gapY: Float
        when {
            targetAspect < 0.72f -> {
                monthCols = 2; monthRows = 6; gapX = 2.0f; gapY = 1.6f
            }
            targetAspect < 1.28f -> {
                monthCols = 3; monthRows = 4; gapX = 1.9f; gapY = 1.5f
            }
            else -> {
                monthCols = 4; monthRows = 3; gapX = 1.8f; gapY = 1.4f
            }
        }

        val blockW = 6f // 7 dots: 0..6
        val blockH = 4f // 5 rows: 0..4
        var idx = 0
        for (m in 0 until 12) {
            val mc = m % monthCols
            val mr = m / monthCols
            val ox = mc * (blockW + gapX)
            val oy = mr * (blockH + gapY)
            val len = monthLengths[m]
            for (d in 0 until len) {
                val c = d % 7
                val r = d / 7
                cells.add(DotCell(idx++, ox + c, oy + r))
            }
        }
        val unitsW = monthCols * blockW + (monthCols - 1) * gapX
        val unitsH = monthRows * blockH + (monthRows - 1) * gapY
        return GridPlan(
            cells = cells,
            unitsWide = unitsW,
            unitsHigh = unitsH,
            cols = monthCols * 7,
            rows = monthRows * 5
        )
    }
}
