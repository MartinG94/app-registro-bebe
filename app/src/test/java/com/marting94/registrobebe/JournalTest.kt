package com.marting94.registrobebe

import java.time.LocalDate
import java.time.ZoneId
import kotlinx.serialization.json.Json
import org.junit.Assert.*
import org.junit.Test

class JournalTest {
    private fun time(h: Int, m: Int = 0, day: Int = 1) = LocalDate.of(2026, 4, day)
        .atTime(h, m).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
    private val morning = nearest(time(8))
    private val diary = Journal(morning.key)
    private fun feed(start: Long, end: Long, slot: Slot? = null) =
        Care(Kind.BOTTLE, start, end, "Materna", ml = 50, slot = slot?.key,
            plannedFrom = slot?.from, plannedTo = slot?.to)

    @Test fun intervalUsesActualEndAndFollowsCorrections() {
        val first = feed(time(8), time(8, 25), morning)
        val data = diary.record(first)
        val plan = data.plan()
        assertEquals(time(10, 55), plan.next.from)
        assertEquals(time(11, 25), plan.next.to)
        assertEquals(plan.next, plan.pumps.first())
        val updated = data.record(first.copy(end = time(8, 50)))
        assertEquals(time(11, 20), updated.plan().next.from)
        assertEquals(time(11, 20), updated.plan().pumps.first().from)
        assertEquals(time(8), updated.events.single().plannedFrom)
        assertEquals(1, updated.events.size)
    }

    @Test fun templateHasNineStepsThreePumpsAndNoMandatoryFeedType() {
        val plan = diary.plan()
        assertEquals(9, plan.feeds.size)
        assertEquals(listOf("10:30", "02:30", "05:00"), plan.pumps.map { it.from.time() })
        assertEquals(time(5, 30, 2), plan.pumps.last().to)
        assertTrue(diary.choices.isEmpty())
    }

    @Test fun crossingMidnightPreservesDate() {
        val data = diary.record(feed(time(23, 30), time(0, 10, 2)))
        assertEquals(time(2, 40, 2), data.plan().next.from)
        assertEquals(time(3, 10, 2), data.plan().next.to)
        assertTrue(data.plan().next.withPump)
        assertEquals(1, data.today(time(23).date()).size)
    }

    @Test fun skippingFeedDoesNotCreateEventOrSkipPump() {
        val data = diary.record(feed(time(8), time(8, 25)))
        val next = data.plan().next
        val changed = data.skip(next, false)
        assertEquals(1, changed.events.size)
        assertEquals(data.lastFeed, changed.lastFeed)
        assertEquals(next.key + 1, changed.plan().next.key)
        assertEquals(next, changed.plan().pumps.first())
        assertEquals(next, changed.skip(next, false, undo = true).plan().next)
    }

    @Test fun pumpingCanBeRecordedBeforeOrAfterFeeding() {
        val slot = nearest(time(10, 30))
        val pump = Care(Kind.PUMP, time(10, 30), time(10, 45), "Ambos", 45, slot = slot.key)
        val feed = feed(time(10, 30), time(10, 50), slot)
        val data = Journal(slot.key)
        assertEquals(slot, data.record(pump).plan().next)
        assertEquals(slot, data.record(feed).plan().pumps.first())
        assertEquals(data.record(feed).record(pump).plan(), data.record(pump).record(feed).plan())
        assertFalse(data.record(pump).plan().pumps.contains(slot))
        assertEquals(slot, data.skip(slot, true).plan().next)
    }

    @Test fun volumeAndTimeAreValidated() {
        val event = feed(time(8), time(8, 25))
        assertNull(event.error(time(9)))
        assertNotNull(event.copy(ml = 0).error(time(9)))
        assertNotNull(event.copy(detail = "").error(time(9)))
        assertNotNull(event.copy(end = time(7)).error(time(9)))
        assertNotNull(event.error(time(8, 12)))
    }

    @Test fun timerCanPauseResumeSwitchSidesAndRestore() {
        val timer = NursingTimer(time(8), "Izquierdo", slot = morning).pause(time(8, 10))
        val restored = Json.decodeFromString<NursingTimer>(Json.encodeToString(timer))
        assertNull(restored.runningSince)
        val event = restored.resume(time(8, 15)).change(time(8, 20)).finish(time(8, 30))
        assertEquals(25 * MINUTE, event.duration)
        assertEquals(3, event.segments.size)
        assertNull(event.error(time(9)))
        val data = diary.record(event).record(feed(time(9), time(9, 5)))
        assertEquals("Derecho", data.lastBreast?.lastSide)
        assertEquals(time(11, 35), data.plan().next.from)
    }

    @Test fun retroactiveRecordsAndDiapersDoNotMoveTheLastFeed() {
        val data = diary.record(feed(time(16), time(16, 20)))
        val next = data.plan().next
        val diaper = Care(Kind.DIAPER, time(17), detail = "Ambos", color = "Amarillo", consistency = "Blanda")
        val updated = data.record(diaper).record(feed(time(13), time(13, 15)))
        assertEquals(next, updated.plan().next)
        assertEquals(3, updated.events.size)
        assertEquals(diaper, updated.events.first())
        assertEquals(time(15, 45), updated.copy(events = updated.events - data.events.single()).plan().next.from)
    }

    @Test fun profileAndOmissionsSurviveRoundTrip() {
        val data = diary.copy(profile = Profile(minMinutes = 120, maxMinutes = 150))
            .record(feed(time(8), time(8, 25)))
        assertEquals(time(10, 25), data.plan().next.from)
        val changed = data.skip(data.plan().next, true)
        assertEquals(changed, Json.decodeFromString<Journal>(Json.encodeToString(changed)))
    }
}
