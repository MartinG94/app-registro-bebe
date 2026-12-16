package com.marting94.registrobebe

import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.*
import org.junit.Test

class QuickCareTest {
    private val morning = reference(LocalDate.of(2026, 12, 16).toEpochDay() * 9 + 2)
    private val bottle = Care(Kind.BOTTLE, morning.from, morning.from + 25 * MINUTE, "Materna",
        ml = 60, slot = morning.key)
    private val data = Journal(morning.key).record(bottle)
    private val slot = data.plan().next
    private val later = Wakeup(slot.token, slot.from + 10 * MINUTE)

    @Test fun widgetUsesActualFeedEndAndMostRecentDiaperNotOtherEvents() {
        val day = morning.from.date()
        assertEquals("Última toma · —" to "Último pañal · —", Journal(morning.key).widgetTimes(day))
        val journal = data.record(Care(Kind.DIAPER, bottle.start, detail = "Pis"))
            .record(Care(Kind.DIAPER, bottle.end + MINUTE, detail = "Caca"))
            .record(Care(Kind.PUMP, slot.from, detail = "Ambos", ml = 20))
        assertEquals("Última toma · 08:25" to "Último pañal · 08:26", journal.widgetTimes(day))
        assertEquals("Toma 08:25 · Ayer" to "Pañal 08:26 · Ayer", journal.widgetTimes(day.plusDays(1)))
        assertEquals("Toma 08:25 · 16/12" to "Pañal 08:26 · 16/12", journal.widgetTimes(day.plusDays(2)))
    }

    @Test fun widgetAndHomeUseSameTurnUnlessItAlreadyHasATimer() {
        val plan = data.plan()
        assertEquals(slot, data.slotFor(Kind.BREAST, plan, slot.from))
        assertEquals(slot, data.slotFor(Kind.BOTTLE, plan, slot.from))
        assertNull(data.slotFor(Kind.DIAPER, plan, slot.from))
        val timing = data.copy(timer = NursingTimer(slot.from, "Derecho", slot = slot))
        assertNull(timing.slotFor(Kind.BOTTLE, plan, slot.from))
        assertEquals(Reminder(slot, feed = false, pump = true), timing.reminders().first())
    }

    @Test fun oneCombinedNoticeCanSplitInEitherOrder() {
        assertEquals(Reminder(slot, true, true), data.reminders().first())
        assertEquals(Reminder(slot, false, true), data.skip(slot, false).reminders().first())
        assertEquals(Reminder(slot, true, false), data.skip(slot, true).reminders().first())
    }

    @Test fun snoozeSurvivesRefreshWithoutMovingPlanOrCountingACare() {
        val pending = data.reminders()
        val initial = pending.queue(slot.from - MINUTE, null, null)
        assertEquals(Wakeup(slot.token, slot.from), initial.next)
        val refresh = pending.queue(slot.from + MINUTE, slot.token, later)
        assertNull(refresh.due)
        assertEquals(later, refresh.next)
        val fired = pending.queue(later.at, refresh.next?.token, refresh.snoozed)
        assertEquals(Reminder(slot, true, true), fired.due)
        assertNull(fired.snoozed)
        assertEquals(slot, data.plan().next)
        assertEquals(listOf(bottle), data.events)
    }

    @Test fun changingActualEndOrCompletingBothTasksInvalidatesOldAlarm() {
        val shifted = data.record(bottle.copy(end = bottle.end + 45 * MINUTE))
        val next = shifted.reminders().queue(later.at, slot.token, later)
        assertNull(next.due)
        assertNull(next.snoozed)
        assertEquals(shifted.plan().next.from, next.next?.at)
        assertNotEquals(slot.token, next.next?.token)
        val done = data.skip(slot, false).skip(slot, true).reminders().queue(later.at, slot.token, later)
        assertNull(done.due)
        assertNull(done.snoozed)
    }

    @Test fun snoozedCombinedTurnRetainsOnlyUnfinishedPart() {
        val feed = bottle.copy(id = "second", start = slot.from, end = slot.from + 5 * MINUTE,
            slot = slot.key, plannedFrom = slot.from, plannedTo = slot.to)
        val changed = data.record(feed)
        val due = changed.reminders().queue(later.at, slot.token, later)
        assertEquals(Reminder(slot, false, true), due.due)
        assertEquals(changed.plan().next.token, due.next?.token)
    }

    @Test fun earlierAlarmDoesNotErasePendingSnooze() {
        val second = Slot(slot.key + 1, slot.from + 3 * MINUTE, slot.from + 5 * MINUTE)
        val reminders = listOf(Reminder(slot, true, false), Reminder(second, true, false))
        val queue = reminders.queue(slot.from, null, later)
        assertEquals(second.token, queue.next?.token)
        val next = reminders.queue(second.from, queue.next?.token, queue.snoozed)
        assertEquals(second, next.due?.slot)
        assertEquals(later, next.next)
    }

    @Test fun delayedDeliveryFiresOnlyOnceAndNeverReplaysOlderWindows() {
        val pending = data.reminders()
        val now = slot.from + 2 * MINUTE
        val delayed = pending.queue(now, slot.token, null)
        assertEquals(slot, delayed.due?.slot)
        assertNull(pending.queue(now, delayed.next?.token, null).due)
        assertNull(pending.queue(now, null, null).due)
    }
}
