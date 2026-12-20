package com.marting94.registrobebe

import java.io.ByteArrayOutputStream
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.util.UUID
import kotlinx.serialization.json.Json
import org.junit.Assert.*
import org.junit.Test

class MedicationTest {
    private val zone = ZoneId.of("America/Argentina/Buenos_Aires")
    private val day = LocalDate.of(2026, 12, 31)
    private val hour = MINUTE * 60
    private fun at(h: Int, m: Int = 0) = day.midnight(zone) + h * hour + m * MINUTE
    private val daily = Treatment("Ejemplo", "Suplemento", "Unidad de prueba", day.toEpochDay(),
        listOf(8 * 60, 20 * 60), zone = zone.id, alerts = true)
    private val fixed = daily.copy(minutes = listOf(8 * 60), everyHours = 8)
    private val rolling = fixed.copy(fromActual = true)
    private fun schedule(plan: Treatment = daily) = Journal(180002, treatments = listOf(plan))
    private fun DoseSlot.recordAt(time: Long, skipped: Boolean = false) =
        Care(Kind.MEDICINE, time, detail = treatment.type, dose = snapshot(treatment.dose, skipped))

    @Test fun delayedDoseKeepsOriginalOrReschedulesFromRealTime() {
        val actual = at(9, 15)
        for ((plan, expected) in listOf(fixed to at(16), rolling to at(17, 15))) {
            val data = schedule(plan)
            val due = data.medicationWindows(actual).single().pending!!
            assertEquals(at(8), due.at)
            val event = due.recordAt(actual)
            assertNull(data.doseError(event, due, actual))
            val saved = data.record(event)
            assertEquals(expected, saved.medicationWindows(actual).single().next!!.at)
            val edited = saved.record(event.copy(start = at(10), end = at(10)))
            val next = edited.medicationWindows(at(10)).single().next!!
            assertEquals(if (plan.fromActual) at(18) else at(16), next.at)
            assertEquals(data.plan(), saved.plan())
            assertEquals(at(8), saved.events.single().dose!!.scheduled)
        }
    }

    @Test fun multipleDailyHoursCrossMidnightAndStopOnInclusiveLastDay() {
        val plan = daily.copy(endDay = day.toEpochDay() + 1)
        assertEquals(at(8), plan.window(at(-3), null).next!!.at)
        val eighth = plan.window(at(8), null).pending!!
        assertEquals(at(20), plan.window(at(10), eighth.recordAt(at(10))).next!!.at)
        val evening = plan.window(at(23), null)
        assertEquals(at(20), evening.pending!!.at)
        assertEquals(at(32), evening.next!!.at)
        assertEquals(at(44), plan.window(at(47), null).pending!!.at)
        assertNull(plan.window(at(48), null).visible)
        assertNull(plan.copy(finished = true).window(at(8), null).visible)
    }

    @Test fun localClockKeepsDailyHourAcrossDaylightSavingChange() {
        val eastern = ZoneId.of("America/New_York")
        val date = LocalDate.of(2026, 3, 7)
        val plan = daily.copy(minutes = listOf(480), startDay = date.toEpochDay(), zone = eastern.id)
        val next = plan.window(plan.first, null).next!!
        assertEquals(23 * hour, next.at - plan.first)
        assertEquals(date.plusDays(1).atTime(8, 0).atZone(eastern).toInstant().toEpochMilli(), next.at)
    }

    @Test fun omittingAnIntervalNeverInventsAnAdministrationOrMovesOtherPlans() {
        val data = schedule(rolling)
        val pending = data.medicationWindows(at(19)).single().pending!!
        assertEquals(at(8), pending.at)
        val omitted = pending.recordAt(at(19), skipped = true)
        assertTrue(omitted.dose!!.skipped)
        assertEquals(at(24), data.record(omitted).medicationWindows(at(19)).single().next!!.at)
        assertEquals(at(8), data.medicationWindows(at(19)).single().pending!!.at)
        assertTrue(data.events.isEmpty())
        assertFalse(data.record(omitted).statistics(day, 7, zone).current.totals.hasRecords)
    }

    @Test fun staleAlertsDuplicateTapsAndChangedPlansCannotOverwriteHistory() {
        val data = schedule()
        val slot = data.medicationWindows(at(8)).single().pending!!
        val event = slot.recordAt(at(8))
        assertNotNull(data.doseError(event, slot, at(20)))
        val changed = daily.copy(dose = "Nueva indicación", revision = 1)
        assertNotNull(data.treatmentChange(changed).doseError(event, slot, at(8)))
        val saved = data.record(event)
        assertNotNull(saved.doseError(slot.recordAt(at(9)), slot, at(9)))
        assertNotNull(saved.record(slot.recordAt(at(9))).medicineError())
        assertEquals(daily.dose, saved.treatmentChange(changed).events.single().dose!!.amount)
        assertNotNull(saved.copy(treatments = emptyList()).medicineError())
        assertNotNull(saved.copy(treatments = listOf(daily, daily)).medicineError())
    }

    @Test fun simultaneousNotificationsPostponeOneWithoutMovingEitherSchedule() {
        val other = daily.copy(id = UUID.randomUUID().toString(), name = "Otro")
        val data = schedule().treatmentChange(other)
        fun windows(t: Long) = data.medicationWindows(t)
        assertEquals(at(8), windows(at(7)).medicationQueue(at(7)).nextAlarm)
        val due = windows(at(8)).medicationQueue(at(8))
        assertEquals(2, due.show.size)
        val first = due.show.first()
        val later = windows(at(8)).medicationQueue(at(8), due.delivered, postpone = first.token)
        assertTrue(later.show.isEmpty())
        assertEquals(at(8, 10), later.nextAlarm)
        assertEquals(1, later.delivered.size)
        val repeated = windows(at(8, 10)).medicationQueue(at(8, 10), later.delivered, later.later)
        assertEquals(listOf(first), repeated.show)
        assertEquals(at(20), repeated.nextAlarm)
        val completed = data.record(first.recordAt(at(8, 1)))
        val updated = completed.medicationWindows(at(8, 12)).medicationQueue(at(8, 12), later.delivered, later.later)
        assertTrue(updated.show.isEmpty())
        assertTrue(updated.later.isEmpty())
        assertEquals(at(20), updated.nextAlarm)
    }

    @Test fun correctionsKeepTimeOrderAndCannotSilentlyDisableTheNextReminder() {
        val early = DoseSlot(rolling, at(8)).recordAt(at(7, 30))
        val data = schedule(rolling).record(early)
        assertEquals(at(15, 30), data.medicationWindows(at(8)).single().next!!.at)
        assertNotNull(data.record(early.copy(start = at(0), end = at(0))).medicineError())
        val second = DoseSlot(rolling, at(15, 30)).recordAt(at(16))
        assertNotNull(data.record(second).record(early.copy(start = at(17), end = at(17))).medicineError())
        val revised = rolling.copy(startDay = day.plusDays(1).toEpochDay())
        assertEquals(at(32), data.treatmentChange(revised).medicationWindows(at(9)).single().next!!.at)
        assertNotNull(data.treatmentChange(rolling.copy(id = UUID.randomUUID().toString())).medicineError())
    }

    @Test fun skippingAndCorrectingTheSameRecordUpdatesThePlanWithoutDuplicatingIt() {
        val due = DoseSlot(rolling, at(8))
        val skipped = due.recordAt(at(9), skipped = true)
        val data = schedule(rolling).record(skipped)
        assertEquals(at(16), data.medicationWindows(at(10)).single().next!!.at)
        val corrected = data.record(skipped.copy(dose = due.snapshot("Otra unidad", false)))
        assertNull(corrected.medicineError(at(10)))
        assertEquals(due.treatment.dose, corrected.events.single().dose!!.indicated)
        assertEquals(at(17), corrected.medicationWindows(at(10)).single().next!!.at)
    }

    @Test fun disabledFinishedAndRestoredPlansNeverNotifyAboutPastDoses() {
        val now = at(12)
        for (plan in listOf(daily.copy(alerts = false), daily.copy(finished = true))) {
            val queue = schedule(plan).medicationWindows(now).medicationQueue(now)
            assertNull(queue.nextAlarm)
            assertTrue(queue.show.isEmpty())
        }
        val restored = schedule().medicationWindows(now).medicationQueue(now, restoredAt = now)
        assertTrue(restored.show.isEmpty())
        assertEquals(at(20), restored.nextAlarm)
        assertTrue(schedule(daily.copy(alertsFrom = now)).medicationWindows(now).medicationQueue(now).show.isEmpty())
    }

    @Test fun pointDosesAreIndependentAndValidationRejectsInvalidTimesOrAssociations() {
        val event = Care(Kind.MEDICINE, at(9), detail = "Medicamento", dose = Dose("Ejemplo", "Unidad de prueba"))
        val data = schedule(rolling)
        assertNull(data.doseError(event, null, at(9)))
        assertEquals(data.medicationWindows(at(10)), data.record(event).medicationWindows(at(10)))
        assertNotNull(data.record(event).doseError(event.copy(id = "otro"), null, at(9)))
        assertNotNull(event.error(at(8)))
        assertNotNull(event.copy(dose = null).error(at(10)))
        assertNotNull(event.copy(slot = 2L).error(at(10)))
        assertNotNull(event.copy(dose = event.dose!!.copy(skipped = true)).error(at(10)))
        assertNotNull(event.copy(kind = Kind.DIAPER, detail = "Pis").error(at(10)))
        assertNotNull(daily.copy(minutes = emptyList()).error())
        assertNotNull(daily.copy(minutes = listOf(300, 300)).error())
        assertNotNull(daily.copy(minutes = listOf(1440)).error())
        assertNotNull(daily.copy(endDay = day.toEpochDay() - 1).error())
        assertNotNull(fixed.copy(everyHours = 0).error())
        assertNotNull(daily.copy(zone = "desconocida").error())
    }

    @Test fun calendarAndOptionalReportUseActualDateAndSeparateOmissions() {
        val dose = DoseSlot(daily, at(20)).recordAt(at(25)).copy(note = "Privado", consult = true, photoId = "foto")
        val skipped = DoseSlot(daily, at(32)).recordAt(at(33), true)
        val data = schedule().record(dose).record(skipped)
        val tomorrow = day.plusDays(1)
        assertEquals(2, data.calendarMonth(YearMonth.from(tomorrow), zone)[tomorrow]!!.size)
        assertTrue(data.carePeriod(day, day, zone).medication.isEmpty())
        val period = data.carePeriod(tomorrow, tomorrow, zone)
        assertTrue(period.records.isEmpty())
        assertThrows(IllegalArgumentException::class.java) { period.report(ReportDetail.ALL, null, emptySet()) }
        val report = period.report(ReportDetail.NONE, null, emptySet(), includeMedication = true)
        assertEquals(2, report.entries.size)
        assertTrue(report.entries.first().description.contains("Administrado"))
        assertTrue(report.entries.last().description.contains("Omitida"))
        assertTrue(report.photos.isEmpty())
        assertEquals("Privado", report.entries.first().note)
        val ordinary = data.record(Care(Kind.DIAPER, at(36), detail = "Pis"))
            .carePeriod(tomorrow, tomorrow, zone).report(ReportDetail.ALL, null, emptySet())
        assertEquals(Kind.DIAPER, ordinary.entries.single().kind)
    }

    @Test fun encryptedCopyPreservesScheduleSnapshotPhotoAndOmission() {
        val photo = UUID.randomUUID().toString()
        val data = schedule().record(DoseSlot(daily, at(8)).recordAt(at(9)).copy(photoId = photo))
            .record(DoseSlot(daily, at(20)).recordAt(at(20), skipped = true))
        val out = ByteArrayOutputStream()
        val key = "Ejemplo4826".toCharArray()
        data.writeBackup(out, key, at(22)) { byteArrayOf(1, 2, 3) }
        val backup = readBackup(out.toByteArray().inputStream(), key) { id, _ -> id }
        assertEquals(data, backup.journal)
        assertEquals(1, backup.photoCount)
        assertEquals(at(32), backup.journal.medicationWindows(at(21)).single().next!!.at)
        assertTrue(Json.decodeFromString<Journal>("""{"firstSlot":1}""").treatments.isEmpty())
    }
}
