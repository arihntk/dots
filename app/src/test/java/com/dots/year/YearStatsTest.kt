package com.dots.year

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class YearStatsTest {

    @Test
    fun nonLeapYear_janFirst2027() {
        val stats = YearStats(LocalDate.of(2027, 1, 1))
        assertEquals(365, stats.totalDays)
        assertEquals(1, stats.dayOfYear)
        assertEquals(0, stats.daysPassed)
        assertEquals(364, stats.daysLeft)
        assertEquals(52, stats.weeksLeft)
        assertEquals(0, stats.remainderDays)
        assertEquals(1, stats.quarter)
        assertEquals("364 days left · 2027", stats.captionText(CaptionMode.COUNT, FillMode.REMAINING))
        assertEquals("1/365 · 0.0%", stats.captionText(CaptionMode.PERCENT, FillMode.REMAINING))
    }

    @Test
    fun nonLeapYear_dec31() {
        val stats = YearStats(LocalDate.of(2027, 12, 31))
        assertEquals(365, stats.dayOfYear)
        assertEquals(0, stats.daysLeft)
        assertEquals(4, stats.quarter)
        assertEquals("last day · 2027", stats.captionText(CaptionMode.COUNT, FillMode.REMAINING))
    }

    @Test
    fun leapYear_2028_has366Days() {
        val feb29 = YearStats(LocalDate.of(2028, 2, 29))
        assertEquals(366, feb29.totalDays)
        assertEquals(60, feb29.dayOfYear)
        assertEquals(306, feb29.daysLeft)
        assertEquals(29, feb29.monthLengths()[1])
    }

    @Test
    fun dec30_singularDayLeft() {
        val stats = YearStats(LocalDate.of(2027, 12, 30))
        assertEquals(1, stats.daysLeft)
        assertEquals("1 day left · 2027", stats.captionText(CaptionMode.COUNT, FillMode.REMAINING))
        assertEquals("day left", stats.compactLabel(FillMode.REMAINING))
    }

    @Test
    fun dotsOnly_returnsEmptyCaption() {
        val stats = YearStats(LocalDate.of(2027, 5, 10))
        assertEquals("", stats.captionText(CaptionMode.DOTS_ONLY, FillMode.REMAINING))
        assertEquals(CaptionMode.COUNT, CaptionMode.DOTS_ONLY.next())
    }

    @Test
    fun markDate_calculatesOffsetWithinSameYear() {
        val stats = YearStats(LocalDate.of(2027, 1, 1))
        val mark = LocalDate.of(2027, 1, 11)
        assertEquals(10L, stats.daysUntilMark(mark))
        assertTrue(stats.captionText(CaptionMode.COUNT, FillMode.REMAINING, mark).contains("10d to mark"))
        assertEquals(null, stats.daysUntilMark(LocalDate.of(2028, 1, 11)))
    }

    @Test
    fun blockGeometry_coversAllDaysExactlyOnce() {
        val stats2027 = YearStats(LocalDate.of(2027, 1, 1))
        for (aspect in listOf(0.55f, 0.72f, 1.0f, 1.6f, 2.3f)) {
            val plan = GridGeometry.plan(stats2027, GridLayout.BLOCK, aspect)
            assertEquals(365, plan.cells.size)
            assertEquals(365, plan.cells.map { it.dayIndex }.toSet().size)
            val lastRow = 365 - (plan.rows - 1) * plan.cols
            assertTrue("Expected balanced rows for aspect $aspect, got lastRow=$lastRow", lastRow >= 1)
        }
    }

    @Test
    fun monthsGeometry_coversLeapAndNonLeapYears() {
        val plan2027 = GridGeometry.plan(YearStats(LocalDate.of(2027, 6, 1)), GridLayout.MONTHS, 0.65f)
        assertEquals(365, plan2027.cells.size)
        val plan2028 = GridGeometry.plan(YearStats(LocalDate.of(2028, 6, 1)), GridLayout.MONTHS, 2.0f)
        assertEquals(366, plan2028.cells.size)
    }
}
