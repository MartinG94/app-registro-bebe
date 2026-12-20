package com.marting94.registrobebe

import java.io.ByteArrayOutputStream
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.util.UUID
import kotlinx.serialization.json.Json
import org.junit.Assert.*
import org.junit.Test

class VaccinationTest {
    private val zone = ZoneId.of("America/Argentina/Buenos_Aires")
    private val date = LocalDate.of(2026, 2, 1)
    private val day = date.toEpochDay()
    private val midnight = date.midnight(zone)
    private val alert = VaccineAlert(day, 60)
    private val planned = VaccinePlan("Ejemplo", day + 1, "1ª", "Lugar", "Nota", alert)
    private val applied = Care(Kind.VACCINE, midnight, vaccine = Vaccination("Ejemplo", day, "1ª", "123", "Lugar"))
    private val journal = Journal(180002)
    private fun id() = UUID.randomUUID().toString()

    @Test fun plansNeverCountAsDosesAndOnlyExplicitConfirmationRemovesOne() {
        val other = VaccinePlan("Otra", day + 3)
        val waiting = journal.changeVaccinePlan(null, other).changeVaccinePlan(null, planned)
        assertEquals(listOf(planned, other), waiting.vaccinePlans)
        assertTrue(waiting.calendarMonth(YearMonth.from(date), zone).isEmpty())
        assertTrue(waiting.carePeriod(date, date.plusDays(5), zone).vaccinations.isEmpty())
        assertEquals(waiting.vaccinePlans, waiting.recordVaccine(applied, null).vaccinePlans)
        val confirmed = waiting.recordVaccine(applied, planned)
        assertNull(confirmed.vaccineError(midnight))
        assertEquals(listOf(other), confirmed.vaccinePlans)
        assertEquals(listOf(applied), confirmed.events)
        assertEquals(journal.plan(), confirmed.plan())
        assertThrows(IllegalArgumentException::class.java) { confirmed.recordVaccine(applied, planned) }
        assertEquals(listOf(applied), confirmed.changeVaccinePlan(other, null).events)
    }

    @Test fun cardDateStaysInItsOriginalMonthWhenTravellingWest() {
        val west = ZoneId.of("America/Los_Angeles")
        val data = journal.record(applied)
        assertEquals(date, applied.recordDate(west))
        assertTrue(data.calendarMonth(YearMonth.of(2026, 1), west).isEmpty())
        assertEquals(listOf(applied), data.calendarMonth(YearMonth.from(date), west)[date])
        assertEquals(listOf(applied), data.carePeriod(date, date, west).vaccinations)
        assertTrue(data.carePeriod(date.minusDays(1), date.minusDays(1), west).vaccinations.isEmpty())
        assertEquals("01/02/2026", applied.recordStamp())
    }

    @Test fun rejectsInvalidDatesMixedFieldsAndDuplicateDoses() {
        assertNotNull(applied.error(midnight - 1))
        assertNotNull(applied.copy(vaccine = null).error(midnight))
        assertNotNull(applied.copy(kind = Kind.DIAPER, detail = "Pis").error(midnight))
        assertNotNull(applied.copy(end = midnight + MINUTE).error(midnight + MINUTE))
        assertNotNull(applied.copy(ml = 50).error(midnight))
        val info = applied.vaccine!!
        assertNotNull(applied.copy(vaccine = info.copy(day = day - 1)).error(midnight))
        assertNotNull(applied.copy(vaccine = info.copy(name = " ")).error(midnight))
        assertNotNull(applied.copy(vaccine = info.copy(day = Long.MAX_VALUE)).error(midnight))
        val data = journal.record(applied)
        val twin = applied.copy(id = id(), vaccine = info.copy(name = " ejemplo ", dose = " 1ª "))
        val scheduled = planned.copy(day = day)
        val waiting = journal.changeVaccinePlan(null, scheduled)
        assertEquals(scheduled, waiting.matchingPlan(twin.vaccine!!))
        assertNull(waiting.matchingPlan(info.copy(dose = "2ª")))
        assertNull(waiting.matchingPlan(info.copy(day = day + 1)))
        assertNotNull(data.record(twin).vaccineError())
        assertNull(data.record(twin.copy(vaccine = info.copy(name = "Otra"))).vaccineError())
        assertNull(data.record(applied.copy(note = "Corrección")).vaccineError())
        assertNotNull(data.changeVaccinePlan(null, planned.copy(day = day)).vaccineError())
        assertNotNull(data.copy(vaccinePlans = listOf(planned, planned.copy(id = id()))).vaccineError())
        assertNotNull(data.copy(vaccinePlans = listOf(planned, planned.copy(name = "Otra"))).vaccineError())
    }

    @Test fun validSchedulesAllowIndependentSingleLocalAlertAndOlderPlansSurvive() {
        assertNull(planned.schedulingError(midnight, zone = zone))
        assertNull(planned.copy(alert = null).schedulingError(midnight, zone = zone))
        assertNotNull(planned.schedulingError(alert.at(zone), zone = zone))
        assertNotNull(planned.copy(alert = alert.copy(minute = 1440)).error())
        assertNotNull(planned.copy(alert = alert.copy(minute = -1)).error())
        assertNotNull(planned.copy(day = Long.MIN_VALUE).error())
        val old = planned.copy(day = day - 1, alert = null)
        assertNotNull(old.schedulingError(midnight, zone = zone))
        assertNull(old.schedulingError(midnight, old, zone))
        assertNull(journal.changeVaccinePlan(null, planned).vaccineError(midnight + 10 * 1440 * MINUTE))
        assertEquals(midnight + 60 * MINUTE, alert.at(zone))
        assertEquals(midnight - 120 * MINUTE, alert.at(ZoneId.of("UTC")))
    }

    @Test fun simultaneousAlertsSurviveLateDeliveryAndNeverRepeatOnRefreshOrRestore() {
        val next = planned.copy(id = id(), name = "Siguiente", alert = alert.copy(day = day + 1))
        val plans = listOf(planned, planned.copy(id = id(), name = "Otra"), next)
        val initial = plans.vaccineQueue(midnight, emptySet(), emptySet(), zone)
        assertEquals(alert.at(zone), initial.next)
        val late = alert.at(zone) + 10 * MINUTE
        val delivered = plans.vaccineQueue(late, initial.armed, initial.delivered, zone)
        assertEquals(plans.take(2), delivered.due)
        assertEquals(setOf(next.id), delivered.armed)
        assertEquals(next.alert!!.at(zone), delivered.next)
        assertTrue(plans.vaccineQueue(late, delivered.armed, delivered.delivered, zone).due.isEmpty())
        val restored = plans.vaccineQueue(late, emptySet(), emptySet(), zone)
        assertTrue(restored.due.isEmpty())
        assertEquals(delivered.next, restored.next)
        val changed = listOf(next).vaccineQueue(late, initial.armed, delivered.delivered, zone)
        assertTrue(changed.delivered.isEmpty() && changed.due.isEmpty())
        val empty = emptyList<VaccinePlan>().vaccineQueue(late, initial.armed, emptySet(), zone)
        assertNull(empty.next)
        assertTrue(empty.due.isEmpty())
    }

    @Test fun hiddenFeaturePreservesCardPlansHistoryAndNotificationAccess() {
        val hidden = journal.withFeatures(Features(setOf(Feature.VACCINE)))
        assertFalse(hidden.features.shows(Kind.VACCINE))
        assertFalse(Kind.VACCINE.title in hidden.historyFilters)
        assertTrue(Kind.VACCINE.title in hidden.copy(vaccineCard = listOf(id())).historyFilters)
        val data = hidden.changeVaccinePlan(null, planned)
        assertTrue(Kind.VACCINE.title in data.historyFilters)
        assertTrue(data.accepts(QuickRequest(Shortcut.VACCINE, planned.id)))
        assertTrue(data.accepts(QuickRequest(Shortcut.EDIT_VACCINE, planned.id)))
        assertFalse(data.accepts(QuickRequest(Shortcut.VACCINE)))
        assertTrue(Kind.VACCINE.title in data.recordVaccine(applied, planned).historyFilters)
    }

    @Test fun reportRequiresSeparateConsentForDosesPhotosAndAnswers() {
        val event = applied.withPhotos(listOf(id(), id())).answered("Respuesta", midnight + MINUTE)
        val card = listOf(id())
        val data = journal.record(event).record(Care(Kind.DIAPER, midnight, detail = "Pis"))
        val period = data.carePeriod(date, date, zone)
        val basic = period.report(ReportDetail.ALL, null, emptySet(), vaccineCard = card)
        assertEquals(1, basic.recordCount)
        assertEquals(Kind.DIAPER, basic.entries.single().kind)
        assertTrue(basic.photos.isEmpty())
        val selected = period.report(ReportDetail.NONE, null, setOf(card.first()), includeVaccines = true, vaccineCard = card)
        assertEquals(card.first(), selected.photos.single().id)
        assertNull(selected.entries.single().answer)
        assertEquals("Aplicada", selected.entries.single().time)
        assertTrue(selected.entries.single().description.contains("Lote 123"))
        val full = period.report(ReportDetail.NONE, null, event.photoIds.toSet(), includeAnswers = true, includeVaccines = true)
        assertTrue(full.entries.single().answer!!.contains("Respuesta"))
        assertEquals(event.photoIds, full.photos.map { it.id })
        val onlyAlbum = journal.carePeriod(date, date, zone).report(ReportDetail.NONE, null, card.toSet(), vaccineCard = card)
        assertTrue(onlyAlbum.entries.isEmpty())
        assertEquals(card.first(), onlyAlbum.photos.single().id)
    }

    @Test fun backupRemapsAllPhotosAndKeepsPlansAndVisibility() {
        val card = listOf(id(), id())
        val event = applied.withPhotos(listOf(id(), id()))
        val data = journal.record(event).copy(vaccineCard = card, vaccinePlans = listOf(planned))
            .withFeatures(Features(setOf(Feature.VACCINE)))
        assertEquals(event.photoIds.toSet(), data.detachedPhotos(data.copy(events = emptyList())))
        assertEquals(card.toSet(), data.detachedPhotos(data.copy(vaccineCard = emptyList())))
        assertEquals(data, Json.decodeFromString<Journal>(Json.encodeToString(data)))
        val output = ByteArrayOutputStream()
        val password = "ejemplo de prueba".toCharArray()
        data.writeBackup(output, password, midnight + MINUTE) { it.encodeToByteArray() }
        val fresh = data.photoIds().associateWith { id() }
        val result = readBackup(output.toByteArray().inputStream(), password) { original, bytes ->
            assertEquals(original, bytes.decodeToString())
            fresh.getValue(original)
        }
        assertEquals(4, result.photoCount)
        assertEquals(data.copy(vaccineCard = card.map(fresh::getValue),
            events = listOf(event.withPhotos(event.photoIds.map(fresh::getValue)))), result.journal)
        assertThrows(IllegalArgumentException::class.java) {
            data.copy(vaccineCard = event.photoIds).writeBackup(ByteArrayOutputStream(), password, midnight + MINUTE) {
                it.encodeToByteArray()
            }
        }
    }
}
