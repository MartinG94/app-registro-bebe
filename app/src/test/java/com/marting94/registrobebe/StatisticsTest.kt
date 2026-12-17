package com.marting94.registrobebe

import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import org.junit.Assert.*
import org.junit.Test

class StatisticsTest {
    private val date = LocalDate.of(2026, 1, 3)
    private val zone = ZoneId.of("America/Argentina/Buenos_Aires")
    private val empty = Journal(0)
    private fun at(day: Long, h: Int = 0, m: Int = 0) =
        date.plusDays(day).atTime(h, m).atZone(zone).toInstant().toEpochMilli()
    private fun bottle(start: Long, end: Long = start, amount: Int = 50) =
        Care(Kind.BOTTLE, start, end, "Materna", amount)
    private fun Journal.stats(length: Int = 7) = statistics(date, length, zone)

    @Test fun consecutivePeriodsUseLocalDaysAndExcludeFutureAndOlderRecords() {
        for (length in periodLengths) {
            val n = length.toLong()
            val data = empty.copy(events = listOf(-2*n, 1-2*n, -n, 1-n, 0L, 1L).map { bottle(at(it)) })
            val stats = data.stats(length)
            assertEquals(length, stats.current.days.size)
            assertEquals(length, stats.previous.days.size)
            assertEquals(date, stats.current.end)
            assertEquals(stats.previous.end.plusDays(1), stats.current.start)
            assertEquals(date.minusDays(2*n-1), stats.previous.start)
            assertEquals(2, stats.current.recordedDays)
            assertEquals(2, stats.previous.recordedDays)
            assertEquals(2, stats.previous.totals.feeds)
            assertEquals(2, stats.current.totals.feeds)
        }
    }

    @Test fun emptyDaysAndUnfinishedOrSkippedCareAreNotMeasuredZeros() {
        val slot = nearest(at(0, 8))
        val data = empty.skip(slot, false).copy(timer = NursingTimer(at(0, 9), "Derecho"))
        val period = data.stats().current
        assertEquals(0, period.recordedDays)
        assertTrue(period.days.all { !it.totals.hasRecords })
        Metric.entries.forEach { assertNull(period.totals[it]) }
        val measured = data.record(Care(Kind.PUMP, at(0, 8), detail = "Ambos", ml = 0)).stats().current
        assertEquals(1, measured.recordedDays)
        assertEquals(0L, measured.totals[Metric.EXPRESSED])
        assertEquals(1L, measured.totals[Metric.PUMPS])
        assertNull(measured.totals[Metric.FEEDS])
    }

    @Test fun breastAndBottleCountSeparatelyAndOnlyBottleMilkIsConsumedVolume() {
        val breast = NursingTimer(at(0, 8), "Derecho").change(at(0, 8, 10)).finish(at(0, 8, 25))
        val result = empty.record(breast).record(bottle(at(0, 8, 25), amount = 60))
            .record(Care(Kind.PUMP, at(0, 10), detail = "Ambos", ml = 40))
            .record(Care(Kind.PUMP, at(0, 12), detail = "Derecho", ml = 30)).stats().current.totals
        assertEquals(2L, result[Metric.FEEDS])
        assertEquals(1L, result[Metric.BREAST])
        assertEquals(1L, result[Metric.BOTTLES])
        assertEquals(60L, result[Metric.DRUNK])
        assertEquals(2L, result[Metric.PUMPS])
        assertEquals(70L, result[Metric.EXPRESSED])
        assertEquals(0L, result[Metric.GAP])
    }

    @Test fun bothDiaperContributesOnceToTotalAndToEachDetail() {
        val data = empty.copy(events = Kind.DIAPER.options.map { Care(Kind.DIAPER, at(0, 9), detail = it) })
        val result = data.stats().current.totals
        assertEquals(3L, result[Metric.DIAPERS])
        assertEquals(2L, result[Metric.WET])
        assertEquals(2L, result[Metric.DIRTY])
        assertNull(result[Metric.GAP])
    }

    @Test fun dayUsesStartAndFirstGapCanCrossThePeriodBoundary() {
        val data = empty.record(bottle(at(-7, 23, 50), at(-6, 0, 10))).record(bottle(at(-6, 2, 40)))
        val stats = data.stats()
        assertEquals(1, stats.previous.totals.feeds)
        assertEquals(1, stats.current.totals.feeds)
        assertNull(stats.previous.totals[Metric.GAP])
        assertEquals(150 * MINUTE, stats.current.days.first().totals[Metric.GAP])
        assertEquals(2, data.statistics(date, 7, ZoneOffset.UTC).current.totals.feeds)
    }

    @Test fun actualEndAndIndividualIntervalsDetermineMeanNotTheMeanOfDailyMeans() {
        val data = empty.record(bottle(at(-1, 17), at(-1, 17, 30))).record(bottle(at(-1, 20), at(-1, 21)))
            .record(bottle(at(0, 1))).record(bottle(at(0, 3)))
        val period = data.stats().current
        assertEquals(150 * MINUTE, period.days[5].totals[Metric.GAP])
        assertEquals(180 * MINUTE, period.days[6].totals[Metric.GAP])
        assertEquals(170 * MINUTE, period.totals[Metric.GAP])
        assertEquals(3, period.totals.gaps)
    }

    @Test fun overlappingEntriesDoNotProduceNegativeOrDoubleCountedTime() {
        val data = empty.record(bottle(at(0, 7), at(0, 8, 30))).record(bottle(at(0, 8), at(0, 8, 15)))
            .record(bottle(at(0, 9, 30)))
        assertEquals(1, data.stats().current.totals.gaps)
        assertEquals(60 * MINUTE, data.stats().current.totals[Metric.GAP])
    }

    @Test fun correctionsAndDeletionMoveTotalsAndCoverage() {
        val feed = bottle(at(0, 9))
        val diaper = Care(Kind.DIAPER, at(-2, 12), detail = "Ambos")
        val data = empty.record(feed).record(diaper)
        assertEquals(2, data.stats().current.recordedDays)
        val moved = data.record(feed.copy(start = at(-8, 9), end = at(-8, 10), ml = 80))
        assertNull(moved.stats().current.totals[Metric.DRUNK])
        assertEquals(80L, moved.stats().previous.totals[Metric.DRUNK])
        assertEquals(0, moved.copy(events = moved.events - diaper).stats().current.recordedDays)
    }

    @Test fun comparisonsDoNotInventMissingValuesAndRespectDisplayedPrecision() {
        assertEquals("Sin datos del período anterior", Metric.FEEDS.comparison(4, null))
        assertEquals("Período anterior · 40 ml", Metric.DRUNK.comparison(null, 40))
        assertTrue(Metric.EXPRESSED.comparison(20, 0).endsWith("+20 ml"))
        assertTrue(Metric.GAP.comparison(184 * MINUTE + 24000, 240 * MINUTE + 36000).endsWith("−57 min"))
        assertTrue(Metric.DIAPERS.comparison(7, 7).endsWith("Sin cambios"))
    }

    @Test fun crossingLeapDayKeepsAllThirtyDatesAndLargeMilkTotals() {
        val end = LocalDate.of(2024, 3, 1)
        val midnight = end.minusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
        val current = empty.record(bottle(midnight, amount = Int.MAX_VALUE))
            .record(bottle(midnight + 10 * MINUTE, amount = 10)).statistics(end, 30, zone).current
        assertEquals(30, current.days.size)
        assertEquals(29, current.days[28].date.dayOfMonth)
        assertEquals(Int.MAX_VALUE.toLong() + 10L, current.totals[Metric.DRUNK])
    }
}
