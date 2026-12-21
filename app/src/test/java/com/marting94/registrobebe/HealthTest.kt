package com.marting94.registrobebe

import java.io.ByteArrayOutputStream
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.util.UUID
import kotlinx.serialization.json.Json
import org.junit.Assert.*
import org.junit.Test

class HealthTest {
    private val zone = ZoneId.of("America/Argentina/Buenos_Aires")
    private val date = LocalDate.of(2026, 2, 1)
    private val midnight = date.midnight(zone)
    private val now = midnight + 60 * MINUTE
    private val journal = Journal(180002)
    private val dose = Care(Kind.MEDICINE, midnight + MINUTE, detail = "Medicamento", dose = Dose("Ejemplo", "1 ml"))
    private val vaccine = Care(Kind.VACCINE, midnight, vaccine = Vaccination("Vacuna de prueba", date.toEpochDay()))
    private val reading = HealthReading(3725, "Axila", listOf("Tos", "Mocos"), "Otra molestia")
    private val record = Care(Kind.HEALTH, midnight + 5 * MINUTE, health = reading, note = "Nota de control")
    private val symptom = Care(Kind.HEALTH, midnight, health = HealthReading(otherSymptoms = "Molestia"))
    private fun id() = UUID.randomUUID().toString()

    @Test fun decimalInputIsExactWithEitherSeparatorAndNeverRounded() {
        for ((raw, expected) in mapOf("37" to 3700, "37,0" to 3700, " 37.4 " to 3740, "37,05" to 3705, "37.29" to 3729)) {
            assertEquals(expected, parseTemperature(raw))
            assertEquals(expected, parseTemperature(temperatureText(expected)))
        }
        assertEquals("37,0", temperatureText(3700))
        assertEquals("37,05", temperatureText(3705))
        assertEquals("37,4", temperatureText(3740))
        for (bad in listOf("", "3", "375", "37.", "3.75", "37,200", "37.3,2", "-37", "NaN", "1e2", "37 °C")) {
            assertNull(bad, parseTemperature(bad))
        }
    }

    @Test fun requiresTemperatureOrSymptomsWithNoUnrelatedCareFields() {
        assertNull(record.error(now))
        assertNull(symptom.error(now))
        assertNull(record.copy(health = HealthReading(3700)).error(now))
        assertNull(record.copy(health = HealthReading(symptoms = listOf("Tos"))).error(now))
        for (bad in listOf(HealthReading(), HealthReading(otherSymptoms = " "), HealthReading(site = "Axila"),
            reading.copy(site = "Otra"), reading.copy(hundredths = 999), reading.copy(hundredths = 10000),
            reading.copy(symptoms = listOf("Tos", "Tos")), reading.copy(linkedId = ""))) {
            assertNotNull(record.withPhotos(listOf(id())).copy(health = bad).error(now))
        }
        assertNotNull(record.copy(health = null).error(now))
        assertNotNull(record.copy(kind = Kind.DIAPER, detail = "Pis").error(now))
        assertNotNull(record.copy(end = now).error(now))
        assertNotNull(record.copy(ml = 10).error(now))
        assertNotNull(record.copy(slot = 1).error(now))
        assertNotNull(record.copy(dose = dose.dose).error(now))
        assertNotNull(record.error(midnight))
    }

    @Test fun onlyActualDosesAndAppliedVaccinesAreEligibleForManualLinks() {
        val plan = VaccinePlan("Pendiente", date.toEpochDay() + 1)
        val omitted = dose.copy(dose = dose.dose!!.copy(skipped = true))
        val data = journal.record(vaccine).record(dose).record(symptom).changeVaccinePlan(null, plan)
        assertTrue(vaccine.healthTarget && dose.healthTarget)
        assertFalse(omitted.healthTarget)
        assertFalse(symptom.healthTarget)
        assertNull(data.record(record).healthError(now))
        for (link in listOf(dose.id, vaccine.id)) {
            assertNull(data.record(record.copy(health = reading.copy(linkedId = link))).healthError(now))
        }
        for (link in listOf(plan.id, symptom.id, id(), record.id)) {
            assertNotNull(data.record(record.copy(health = reading.copy(linkedId = link))).healthError(now))
        }
        val linked = record.copy(health = reading.copy(linkedId = dose.id))
        assertNotNull(data.record(linked).record(omitted).healthError(now))
        assertEquals(record, data.record(linked).recordDose(omitted).events.first { it.id == record.id })
    }

    @Test fun removingOrCorrectingATargetNeverDeletesReadingsPhotosOrAnswers() {
        val original = record.copy(health = reading.copy(linkedId = dose.id))
            .withPhotos(listOf(id(), id())).answered("Respuesta", now)
        val other = symptom.copy(health = symptom.health!!.copy(linkedId = vaccine.id))
        val data = journal.record(dose).record(vaccine).record(original).record(other)
        val edit = dose.copy(dose = Dose("Corrección", "Otra cantidad"))
        val corrected = data.recordDose(edit)
        assertNull(corrected.healthError(now))
        assertEquals(original, corrected.linkedReadings(edit.id).single())
        val after = corrected.removeHealthTarget(edit)
        assertNull(after.healthError(now))
        assertEquals(original.copy(health = reading), after.events.first { it.id == original.id })
        assertEquals(other, after.linkedReadings(vaccine.id).single())
        assertTrue(data.detachedPhotos(after).isEmpty())
        assertEquals(symptom, after.removeHealthTarget(vaccine).events.first { it.id == symptom.id })
    }

    @Test fun dayBoundariesAndChronologyPreserveSymptomsWithoutInventingTemperaturesOrTimes() {
        val earlier = record.copy(id = id(), start = midnight - 1, end = midnight - 1)
        val future = record.copy(id = id(), start = midnight + 1440 * MINUTE, end = midnight + 1440 * MINUTE)
        val data = journal.record(dose).record(vaccine).record(symptom).record(record).record(earlier).record(future)
        val period = data.healthPeriod(date, date, true, zone)
        assertEquals(listOf(record, dose, symptom, vaccine), period.timeline[date])
        assertEquals(listOf(record, symptom), period.readings)
        assertEquals(listOf(record), period.temperatures)
        assertEquals(period.readings, data.healthPeriod(date, date, false, zone).timeline[date])
        assertEquals(listOf(earlier, record), data.healthPeriod(null, date, true, zone).temperatures)
        val care = data.carePeriod(date, date, zone)
        assertEquals(listOf(symptom, record), care.health)
        assertTrue(care.records.isEmpty() && care.byDay.isEmpty())
        assertEquals(journal.plan(), data.plan())
        assertEquals(listOf(earlier), data.calendarMonth(YearMonth.of(2026, 1), zone)[date.minusDays(1)])
        assertEquals(listOf(earlier), data.carePeriod(date.minusDays(1), date.minusDays(1), zone).health)
    }

    @Test fun chartSpacingUsesRealIntervalsAndHandlesRepeatedTimesAndConstantReadings() {
        val points = listOf(TemperatureSample(midnight, 3730), TemperatureSample(midnight + 15 * MINUTE, 3740),
            TemperatureSample(now, 3720))
        val scale = TemperatureScale(points)
        assertEquals(0.25f, scale.x(1), 0.001f)
        assertEquals(0.5f, scale.y(0), 0.001f)
        assertEquals(0f, scale.y(1), 0.001f)
        assertEquals(1f, scale.y(2), 0.001f)
        val same = TemperatureScale(listOf(points[0], points[0]))
        assertEquals(0.5f, same.x(0), 0.001f)
        assertEquals(0.5f, same.y(1), 0.001f)
    }

    @Test fun hiddenHealthIsStillAvailableInHistoryAndConsultations() {
        val marked = record.copy(consult = true)
        val hidden = journal.withFeatures(Features(setOf(Feature.HEALTH)))
        assertTrue(Feature.HEALTH in journal.features)
        assertFalse(hidden.features.shows(Kind.HEALTH))
        assertFalse(Kind.HEALTH.title in hidden.historyFilters)
        val data = hidden.record(marked)
        assertTrue(Kind.HEALTH.title in data.historyFilters)
        assertEquals(marked, data.consultations(true).single())
        assertEquals(marked, data.calendarMonth(YearMonth.from(date), zone)[date]!!.single())
        assertEquals(marked, data.healthPeriod(date, date, false, zone).temperatures.single())
        val done = data.updateConsultation(marked.answered("Respuesta", now))
        assertFalse(done.events.single().consult)
        assertEquals(reading, done.consultations(false).single().health)
        assertEquals(done, Json.decodeFromString<Journal>(Json.encodeToString(done)))
    }

    @Test fun reportRequiresIndependentConsentAndRespectsPeriodForBothEndsOfLinks() {
        val event = record.copy(health = reading.copy(linkedId = dose.id), consult = true)
            .withPhotos(listOf(id(), id())).answered("Respuesta", now)
        val data = journal.record(event).record(dose)
        val period = data.carePeriod(date, date, zone)
        val meds = period.report(ReportDetail.ALL, null, emptySet(), includeMedication = true)
        assertEquals(Kind.MEDICINE, meds.entries.single().kind)
        assertNull(meds.entries.single().temperature)
        assertTrue(meds.photos.isEmpty())
        val control = period.report(ReportDetail.NONE, null, emptySet(), includeHealth = true)
        val row = control.entries.single()
        assertEquals(0, control.recordCount)
        assertEquals("00:05", row.time)
        assertEquals(TemperatureSample(record.start, 3725), row.temperature)
        assertTrue(row.description.contains("37,25 °C") && row.description.contains("Axila"))
        assertTrue(row.description.contains("Tos, Mocos, Otra molestia"))
        assertFalse(row.description.contains("Ejemplo"))
        assertEquals(event.note, row.note)
        assertNull(row.answer)
        assertTrue(control.photos.isEmpty())
        val full = period.report(ReportDetail.MARKED, null, setOf(event.photoIds.last()), includeAnswers = true,
            includeMedication = true, includeHealth = true)
        val entry = full.entries.first { it.kind == Kind.HEALTH }
        assertTrue(entry.description.contains("Ejemplo · 1 ml"))
        assertTrue(entry.answer!!.contains("Respuesta"))
        assertEquals(event.photoIds.last(), full.photos.single().id)
        val onlyPhoto = period.report(ReportDetail.NONE, null, setOf(event.photoIds.first()))
        assertTrue(onlyPhoto.entries.isEmpty())
        val prior = dose.copy(start = midnight - MINUTE, end = midnight - MINUTE)
        val limited = data.record(prior).carePeriod(date, date, zone).report(ReportDetail.ALL, null, emptySet(),
            includeMedication = true, includeHealth = true)
        assertFalse(limited.entries.single().description.contains("Ejemplo"))
        val linked = record.copy(health = reading.copy(linkedId = vaccine.id))
        val combined = journal.record(vaccine).record(linked).carePeriod(date, date, zone)
            .report(ReportDetail.NONE, null, emptySet(), includeVaccines = true, includeHealth = true)
        val label = combined.entries.first { it.kind == Kind.HEALTH }.description
        assertTrue(label.contains("Vacuna de prueba"))
        assertFalse(label.contains("00:00"))
    }

    @Test fun backupResolvesLinksAfterReadingAllEventsAndRemapsEveryPhoto() {
        val event = record.copy(health = reading.copy(linkedId = dose.id)).withPhotos(listOf(id(), id()))
        val data = journal.record(dose).record(event).withFeatures(Features(setOf(Feature.HEALTH)))
        val bytes = ByteArrayOutputStream()
        val password = "Ejemplo de prueba".toCharArray()
        data.writeBackup(bytes, password, now) { it.encodeToByteArray() }
        val names = data.photoIds().associateWith { id() }
        val restored = readBackup(bytes.toByteArray().inputStream(), password) { original, photo ->
            assertEquals(original, photo.decodeToString())
            names.getValue(original)
        }
        assertEquals(2, restored.photoCount)
        assertEquals(data.record(event.withPhotos(event.photoIds.map(names::getValue))), restored.journal)
        assertThrows(IllegalArgumentException::class.java) {
            journal.record(event).writeBackup(ByteArrayOutputStream(), password, now) { it.encodeToByteArray() }
        }
    }
}
