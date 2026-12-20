package com.marting94.registrobebe

import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import kotlinx.serialization.json.Json
import org.junit.Assert.*
import org.junit.Test

class SleepTest {
    private val zone = ZoneId.of("America/Argentina/Buenos_Aires")
    private val day = LocalDate.of(2026, 12, 31)
    private val next = day.plusDays(1)
    private val hour = MINUTE * 60
    private fun at(h: Int) = day.midnight(zone) + h * hour
    private fun segment(from: Int, end: Int, type: String = NIGHT) = Care(Kind.SLEEP, at(from), at(end), type)

    @Test fun suggestedTypesUseLocalStartAndAreEditable() {
        assertEquals(NIGHT, sleepSuggestion(at(7) - 1, zone))
        assertEquals(NAP, sleepSuggestion(at(7), zone))
        assertEquals(NAP, sleepSuggestion(at(19) - 1, zone))
        assertEquals(NIGHT, sleepSuggestion(at(19), zone))
        val override = Journal(1).startSleep(at(21), NAP).finishSleep(at(22))
        assertEquals(NAP, override.events.single().detail)
        val corrected = override.record(override.events.single().copy(detail = NIGHT))
        assertEquals(hour, corrected.events.sleepSummary(day, day, zone).days.single().night)
    }

    @Test fun timerSurvivesReopeningWithoutMovingFeedingOrCountingUnfinishedTime() {
        val original = Journal(180002, timer = NursingTimer(at(22), "Izquierdo"))
        val journal = original.startSleep(at(22), NIGHT)
        val loaded = Json.decodeFromString<Journal>(Json.encodeToString(journal))
        assertEquals("03:04:05", loaded.sleep!!.clock(at(25) + 4 * MINUTE + 5000))
        assertNull(loaded.events.sleepSummary(day, next, zone).average)
        assertThrows(IllegalArgumentException::class.java) { loaded.startSleep(at(23)) }
        assertThrows(IllegalArgumentException::class.java) { loaded.finishSleep(at(22)) }
        val done = loaded.finishSleep(at(26))
        assertEquals(original.timer, done.timer)
        assertNull(done.sleep)
        assertEquals(original.plan(), done.plan())
        assertEquals(original.choices, done.choices)
        assertFalse(done.statistics(next, 7, zone).current.totals.hasRecords)
        assertEquals(4 * hour, done.events.single().duration)
        assertThrows(IllegalStateException::class.java) { done.finishSleep(at(27)) }
    }

    @Test fun yearBoundaryDividesHoursButKeepsOneRecordWithBothCalendarDates() {
        val record = segment(22, 26)
        val data = Journal(1).record(record)
        val summary = data.events.sleepSummary(day.minusDays(5), next, zone)
        assertEquals(4 * hour, summary.total)
        assertEquals(2 * hour, summary.average)
        assertEquals(4 * hour, summary.longest)
        assertEquals(1, data.events.size)
        for (date in listOf(day, next)) {
            assertEquals(2 * hour, summary.days.single { it.date == date }.night)
            assertEquals(listOf(record), data.events.sleepGroups(date, zone).single().entries)
            assertEquals(listOf(record), data.calendarMonth(YearMonth.from(date), zone)[date])
            val mark = data.timeline(date, at(30), zone).single()
            assertEquals(2 * hour, mark.end - mark.start)
            assertEquals(2 * hour, data.events.sleepSummary(date, date, zone).longest)
        }
        val midnight = data.record(record.copy(end = at(24)))
        assertTrue(midnight.events.sleepGroups(next, zone).isEmpty())
        assertTrue(midnight.calendarMonth(YearMonth.from(next), zone).isEmpty())
        assertTrue(midnight.timeline(next, at(30), zone).isEmpty())
    }

    @Test fun groupsNightAcrossMidnightExcludingTimeAwakeAndMorningWake() {
        val events = listOf(segment(22, 26), segment(26, 30).copy(start = at(26) + 20 * MINUTE),
            segment(31, 32, NAP), segment(44, 46)).reversed()
        val night = events.sleepGroups(day, zone).single()
        assertEquals(2, night.entries.size)
        assertEquals(1, night.wakes)
        assertEquals(8 * hour - 20 * MINUTE, night.duration)
        assertEquals(night, events.sleepGroups(next, zone).first())
        val stats = events.sleepSummary(day, next, zone)
        assertEquals(1, stats.wakes)
        assertEquals(0, stats.days.first().wakes)
        assertEquals(1, stats.days.last().wakes)
        assertEquals(1, stats.naps)
        assertEquals(11 * hour - 20 * MINUTE, stats.total)
        val interrupted = listOf(segment(21, 22), segment(23, 24, NAP), segment(25, 26))
        assertEquals(0, interrupted.sleepSummary(day, next, zone).wakes)
    }

    @Test fun overlapIsRejectedOnAddEditAndTimerButAdjacentSegmentsAndDiapersAreAllowed() {
        val a = segment(20, 22)
        val b = segment(22, 23)
        val data = Journal(1).record(a).record(b).record(Care(Kind.DIAPER, at(21), detail = "Pis"))
        assertNull(data.sleepError(at(23)))
        assertEquals(0, data.events.sleepSummary(day, day, zone).wakes)
        assertNotNull(data.record(segment(19, 24)).sleepError())
        assertNotNull(data.record(b.copy(start = at(21))).sleepError())
        assertNotNull(data.startSleep(at(21)).sleepError())
        assertNull(data.startSleep(at(23)).sleepError())
        assertNotNull(data.startSleep(at(24)).sleepError(at(23)))
        assertNotNull(data.startSleep(at(23)).record(segment(24, 25)).sleepError())
        assertNotNull(segment(23, 23).error(at(25)))
        assertNotNull(segment(22, 24).error(at(23)))
        assertNotNull(segment(21, 22).copy(slot = 4).error(at(25)))
        assertEquals(hour, (data.events - a).sleepSummary(day, day, zone).total)
    }

    @Test fun timelineIncludesPointEventsAndActiveSleepOnlyOnMatchingDate() {
        val data = Journal(1).startSleep(at(23), NIGHT)
            .record(Care(Kind.DIAPER, at(24), detail = "Pis"))
            .record(Care(Kind.BOTTLE, at(25), detail = "Fórmula", ml = 30))
            .record(Care(Kind.PUMP, at(25), detail = "Ambos", ml = 40))
        val marks = data.timeline(next, at(26), zone)
        assertEquals(setOf(Kind.DIAPER, Kind.BOTTLE, Kind.SLEEP), marks.map { it.kind }.toSet())
        assertEquals(at(24), marks.single { it.kind == Kind.SLEEP }.start)
        assertEquals(at(26), marks.single { it.kind == Kind.SLEEP }.end)
        assertEquals(1, data.timeline(day, at(26), zone).size)
    }

    @Test fun localBoundariesRespectShortAndLongDays() {
        val eastern = ZoneId.of("America/New_York")
        for ((date, hours) in listOf(LocalDate.of(2026, 3, 8) to 23, LocalDate.of(2026, 11, 1) to 25)) {
            val start = date.midnight(eastern)
            val end = date.plusDays(1).midnight(eastern)
            val events = listOf(Care(Kind.SLEEP, start - hour, end + hour, NIGHT))
            assertEquals(hours * hour, events.sleepSummary(date, date, eastern).total)
        }
    }

    @Test fun reportRequiresExplicitSleepSelectionAndClipsTotalsToRequestedDates() {
        val data = Journal(1).record(segment(22, 26).copy(note = "Detalle", consult = true))
        val onlySleep = data.carePeriod(next, next, zone)
        assertThrows(IllegalArgumentException::class.java) { onlySleep.report(ReportDetail.ALL, null, emptySet()) }
        val clipped = onlySleep.report(ReportDetail.ALL, null, emptySet(), includeSleep = true)
        assertEquals(2 * hour, clipped.sleep!!.total)
        assertTrue(clipped.entries.isEmpty())
        val period = data.record(Care(Kind.DIAPER, at(21), detail = "Ambos")).carePeriod(day, next, zone)
        val excluded = period.report(ReportDetail.ALL, null, emptySet())
        assertNull(excluded.sleep)
        assertEquals(Kind.DIAPER, excluded.entries.single().kind)
        val report = period.report(ReportDetail.MARKED, null, emptySet(), includeSleep = true)
        assertEquals("Detalle", report.entries.single().note)
        assertEquals(4 * hour, report.sleep!!.longest)
        assertEquals(1, report.totals.diapers)
    }
}
