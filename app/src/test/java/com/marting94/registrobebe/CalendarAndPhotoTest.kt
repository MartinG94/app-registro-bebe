package com.marting94.registrobebe

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import kotlinx.serialization.json.Json
import org.junit.Assert.*
import org.junit.Test

class CalendarAndPhotoTest {
    private val day = LocalDate.of(2028, 2, 29)
    private val start = day.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
    private val diaper = Care(Kind.DIAPER, start, detail = "Pis", photoId = "foto1")
    private val journal = Journal(0).record(diaper)

    @Test fun photoSamplingKeepsSmallPicturesAndBoundsBothOrientations() {
        assertEquals(1, sampleSize(320, 240, 640))
        assertEquals(2, sampleSize(4032, 3024, 2048))
        assertEquals(8, sampleSize(3024, 4032, 640))
        assertThrows(IllegalArgumentException::class.java) { sampleSize(-1, -1, 640) }
    }

    @Test fun weekStartsOnMondayAndLeapDaysAlwaysFit() {
        for (year in 2024..2032) for (month in 1..12) {
            val value = YearMonth.of(year, month)
            val grid = monthWeeks(value)
            assertTrue(grid.size in 4..6)
            assertTrue(grid.all { it.size == 7 })
            assertEquals((1..value.lengthOfMonth()).map(value::atDay), grid.flatten().filterNotNull())
            grid.forEach { week ->
                week.forEachIndexed { index, date ->
                    if (date != null) assertEquals(DayOfWeek.of(index + 1), date.dayOfWeek)
                }
            }
        }
        assertEquals(4, monthWeeks(YearMonth.of(2027, 2)).size)
        assertEquals(6, monthWeeks(YearMonth.of(2026, 3)).size)
    }

    @Test fun calendarUsesLocalStartAndShowsNewestFirstWithoutPlannedActions() {
        val previous = Care(Kind.BOTTLE, start - MINUTE, start + MINUTE, detail = "Materna", ml = 10)
        val second = Care(Kind.PUMP, start + 2 * MINUTE, detail = "Ambos", ml = 20)
        val data = journal.record(second).record(previous).skip(journal.plan().next, false)
        val dates = data.byDay()
        assertEquals(2, dates.size)
        assertEquals(listOf(previous), dates[day.minusDays(1)])
        assertEquals(listOf(second, diaper), dates[day])
        assertNull(dates[day.plusDays(1)])
    }

    @Test fun changingDateAndDeletingLastRecordUpdateMarkers() {
        val moved = diaper.copy(start = start - MINUTE, end = start - MINUTE)
        val corrected = journal.record(moved)
        assertEquals(setOf(day.minusDays(1)), corrected.byDay().keys)
        assertEquals("foto1", corrected.byDay()[day.minusDays(1)]!!.single().photoId)
        assertTrue(corrected.copy(events = emptyList()).byDay().isEmpty())
    }

    @Test fun legacyEntriesWithoutAttachmentAreReadable() {
        val previous = """{"kind":"DIAPER","start":1234,"detail":"Ambos","id":"legacy"}"""
        val entry = Json.decodeFromString<Care>(previous)
        assertEquals("legacy", entry.id)
        assertNull(entry.photoId)
        assertEquals(diaper, Json.decodeFromString<Care>(Json.encodeToString(diaper)))
    }

    @Test fun discardedPhotoIdsDoNotIncludeRetainedPhotos() {
        assertTrue(journal.detachedPhotos(journal.record(diaper.copy(note = "Nota"))).isEmpty())
        assertEquals(setOf("foto1"), journal.detachedPhotos(journal.record(diaper.copy(photoId = "foto2"))))
        assertEquals(setOf("foto1"), journal.detachedPhotos(journal.record(diaper.copy(photoId = null))))
        assertEquals(setOf("foto1"), journal.detachedPhotos(journal.copy(events = emptyList())))
    }

    @Test fun editingStateRestoresCameraTargetAndPendingRemoval() {
        val editing = Sheet.Entry(Kind.DIAPER, edit = diaper, photoId = null, captureId = "captura")
        val restored = Json.decodeFromString<Sheet.Entry>(Json.encodeToString(editing))
        assertNull(restored.photoId)
        assertEquals("foto1", restored.edit?.photoId)
        assertEquals("captura", restored.captureId)
    }
}
