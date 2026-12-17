package com.marting94.registrobebe

import java.time.LocalDate
import java.time.ZoneId
import kotlinx.serialization.json.Json
import org.junit.Assert.*
import org.junit.Test

class ConsultationTest {
    private val zone = ZoneId.of("America/Argentina/Buenos_Aires")
    private val last = LocalDate.of(2026, 1, 3)
    private val first = last.minusDays(6)
    private fun at(date: LocalDate, hour: Int) = date.atTime(hour, 0).atZone(zone).toInstant().toEpochMilli()
    private val marked = Care(Kind.DIAPER, at(first, 0), detail = "Ambos", color = "Amarillo",
        consistency = "Blanda", consult = true, note = "Preguntar", photoId = "selected")
    private val plain = Care(Kind.BOTTLE, at(last, 23), detail = "Materna", ml = 80,
        note = "Privado", photoId = "private")
    private val outside = Care(Kind.PUMP, at(last.plusDays(1), 0), detail = "Ambos", ml = 40,
        note = "Fuera de rango", consult = true, photoId = "other")
    private val journal = Journal(10, events = listOf(outside, plain, marked),
        profile = Profile("Nombre", "2025-11-17", reminders = true))
    private val period = journal.carePeriod(first, last, zone)

    @Test fun olderRecordsDefaultToUnmarkedAndNewFlagPersists() {
        val old = Json.decodeFromString<Care>("""{"kind":"DIAPER","start":123,"detail":"Pis"}""")
        assertFalse(old.consult)
        assertEquals(marked, Json.decodeFromString<Care>(Json.encodeToString(marked)))
    }

    @Test fun resolvingAPendingQuestionDoesNotModifyTheJournalOrItsPhotos() {
        val result = journal.unmark(marked)
        assertEquals(marked.copy(consult = false), result.events.last())
        assertEquals(journal.events.size, result.events.size)
        assertEquals(listOf(outside), result.events.filter { it.consult })
        assertTrue(journal.detachedPhotos(result).isEmpty())
        assertEquals(journal.plan(), result.plan())
    }

    @Test fun defaultDetailOnlyContainsMarkedNotesAndDoesNotExposeProfileOrPhotos() {
        val report = period.report(ReportDetail.MARKED, null, emptySet())
        assertEquals(2, report.recordCount)
        assertEquals(7L, report.dayCount)
        assertEquals(2, report.days.size)
        assertEquals("Preguntar", report.entries.single().note)
        assertTrue(report.entries.single().description.contains("Amarillo"))
        assertFalse(report.toString().contains("Privado"))
        assertNull(report.profileLine)
        assertTrue(report.photos.isEmpty())
        assertEquals(80L, report.totals.drunkMl)
        assertEquals(0, report.totals.pumps)
        assertEquals(journal.statistics(last, 7, zone).current.totals, report.totals)
    }

    @Test fun summaryCanIncludeAnApprovedPhotoWithoutSendingPrivateNotes() {
        val report = period.report(ReportDetail.NONE, null, setOf("private", "other", "deleted"))
        assertTrue(report.entries.isEmpty())
        assertEquals("private", report.photos.single().id)
        assertTrue(report.photos.single().caption.contains("23:00"))
        assertFalse(report.toString().contains("Privado"))
        assertFalse(report.toString().contains("Fuera de rango"))
    }

    @Test fun allIncludesOnlyEntriesInTheDatesAndProfileIsOptional() {
        val report = period.report(ReportDetail.ALL, journal.profile, setOf("selected"))
        assertEquals(listOf(first, last), report.entries.map { it.date })
        assertEquals("Nombre   ·   Nacimiento 17/11/2025", report.profileLine)
        assertEquals("selected", report.photos.single().id)
        assertFalse(report.filename.contains("Nombre"))
        assertEquals(1L, journal.carePeriod(last, last, zone).report(ReportDetail.ALL, null, emptySet()).dayCount)
    }

    @Test fun overnightFeedAppearsOnceWithItsRealEndDateAndDuration() {
        val timer = NursingTimer(at(last, 23), "Izquierdo").pause(at(last, 23) + 20 * MINUTE)
            .resume(at(last.plusDays(1), 0)).change(at(last.plusDays(1), 0) + 5 * MINUTE)
        val feed = timer.finish(at(last.plusDays(1), 0) + 10 * MINUTE)
        val report = Journal(1, events = listOf(feed)).carePeriod(last, last, zone)
            .report(ReportDetail.ALL, null, emptySet())
        assertEquals("23:00 - 04/01/2026 00:10", report.entries.single().time)
        assertTrue(report.entries.single().description.contains("30 min"))
        assertEquals(1, report.totals.breast)
    }

    @Test(expected = IllegalArgumentException::class)
    fun noExportFromEmptyPeriod() {
        Journal(1).carePeriod(first, last, zone).report(ReportDetail.NONE, null, emptySet())
    }

    @Test(expected = IllegalArgumentException::class)
    fun invertedDatesAreInvalid() {
        journal.carePeriod(last, first, zone)
    }
}
