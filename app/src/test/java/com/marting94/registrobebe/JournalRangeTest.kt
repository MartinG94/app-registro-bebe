package com.marting94.registrobebe

import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import kotlinx.serialization.json.Json
import org.junit.Assert.*
import org.junit.Test

class JournalRangeTest {
    private val zone = ZoneId.of("America/Argentina/Buenos_Aires")
    private val day = LocalDate.of(2026, 2, 1)
    private val start = day.midnight(zone)
    private val hour = MINUTE * 60

    @Test fun dayBoundsMatchLocalDatesOnShortAndLongDays() {
        val newYork = ZoneId.of("America/New_York")
        for (date in listOf(LocalDate.of(2026, 3, 8), LocalDate.of(2026, 11, 1))) {
            val from = date.midnight(newYork)
            val until = date.plusDays(1).midnight(newYork)
            val events = listOf(from - 1, from, until - 1, until).map { Care(Kind.DIAPER, it) }
            val calendar = Journal(1, events)
            assertEquals(events.subList(1, 3), calendar.onDay(date, newYork))
            assertEquals(calendar.byDay(newYork)[date], calendar.onDay(date, newYork))
        }
    }

    @Test fun civilDatesAndOvernightSleepKeepDistinctDiaryAndCalendarRules() {
        val overnight = Care(Kind.SLEEP, start - hour, start + hour, NIGHT)
        val vaccine = Care(Kind.VACCINE, start - 3 * hour, vaccine = Vaccination("Ejemplo", day.toEpochDay()))
        val next = Care(Kind.DIAPER, day.plusMonths(1).midnight(zone))
        val journal = Journal(1, listOf(next, overnight, vaccine))
        assertEquals(listOf(vaccine), journal.onDay(day, zone))
        assertEquals(mapOf(day to listOf(overnight, vaccine)), journal.calendarMonth(YearMonth.from(day), zone))
        assertEquals(journal.onDay(day, zone), DiarySearch(journal, zone).find(DiaryQuery()).days[day])
        assertEquals(hour, journal.events.sleepSummary(day, day, zone).total)
    }

    @Test fun wakingIsCountedOnTheDayItHappenedEvenWhenTheNextSpanIsOutsideThePeriod() {
        val prior = day.minusDays(1)
        val night = Care(Kind.SLEEP, start - 2 * hour, start - MINUTE, NIGHT)
        val after = Care(Kind.SLEEP, start + MINUTE, start + hour, NIGHT)
        val spans = listOf(after, night)
        assertEquals(1, spans.sleepSummary(prior, prior, zone).wakes)
        assertEquals(0, spans.sleepSummary(day, day, zone).wakes)
        assertEquals(1, listOf(after, night.copy(end = start)).sleepSummary(day, day, zone).wakes)
        val original = Journal(1, spans)
        val invalid = original.record(after.copy(start = start - hour))
        assertEquals(invalid.sleepError(), invalid.changeError(original))
        assertNotNull(invalid.changeError(original))
    }

    @Test fun lastFeedFollowsRealEndAfterEditsAndIsNotSavedInTheBackup() {
        val breast = Care(Kind.BREAST, start, start + 30 * MINUTE)
        val bottle = Care(Kind.BOTTLE, start + 10 * MINUTE, start + 15 * MINUTE)
        val original = Journal(1, listOf(bottle, breast))
        val before = Json.encodeToString(original)
        assertEquals(breast, original.lastFeed)
        assertEquals(breast, original.lastBreast)
        assertEquals(before, Json.encodeToString(original))
        assertFalse("lastFeed" in before || "lastBreast" in before)
        val edited = original.record(breast.copy(end = start + 5 * MINUTE))
        assertEquals(bottle, edited.lastFeed)
        assertEquals(breast, original.lastFeed)
        assertNull(edited.copy(events = listOf(bottle)).lastBreast)
        assertEquals(breast, Json.decodeFromString<Journal>(before).lastFeed)
    }

    @Test fun clearingFiltersRestoresAllDaysAndSharedPhotoReferencesInALargeDiary() {
        val events = List(10_000) { index ->
            Care(Kind.DIAPER, start - index * hour, id = "event-$index", note = "Prueba",
                photoId = if (index % 100 == 0) "foto-$index" else null)
        }
        val journal = Journal(1, events, vaccineCard = listOf("foto-0", "carnet"))
        val search = DiarySearch(journal, zone)
        val initial = search.find(DiaryQuery())
        assertEquals(10_000, initial.count)
        assertEquals(100, search.find(DiaryQuery(photos = true, type = Kind.DIAPER.title)).count)
        assertEquals(1, search.find(DiaryQuery().recent(1, day)).count)
        assertEquals(events, search.find(DiaryQuery()).days.values.flatten())
        assertEquals(101, journal.photoIds().size)
        assertTrue(journal.detachedPhotos(journal.copy(events = events.drop(1))).isEmpty())
    }
}
