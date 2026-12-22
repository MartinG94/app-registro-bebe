package com.marting94.registrobebe

import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.*
import org.junit.Test

class DiarySearchTest {
    private val zone = ZoneId.of("America/Argentina/Buenos_Aires")
    private val today = LocalDate.of(2027, 1, 4)
    private val day = today.toEpochDay()
    private val start = today.midnight(zone)
    private val diaper = Care(Kind.DIAPER, start, detail = "Ambos", color = "Marrón", consistency = "Líquida",
        note = "Después del baño", photoId = "foto", consult = true)
    private val observation = Care(Kind.OBSERVATION, start - MINUTE, note = "Manchas",
        photoId = "uno", additionalPhotos = listOf("dos")).answered("Revisar en el próximo control", start)
    private val treatment = Treatment("Ejemplo", "Suplemento", "Unidad de prueba", day, listOf(90),
        instructions = "Anotación especial")
    private fun search(vararg events: Care) = DiarySearch(Journal(0, events.toList()), zone)
    private fun DiarySearch.events(query: DiaryQuery) = find(query).days.values.flatten()

    @Test fun wordsCanSpanDifferentFieldsRegardlessOfOrderAccentsOrDecimalSeparator() {
        val health = Care(Kind.HEALTH, start, health = HealthReading(3750, "Axila", listOf("Vómitos")))
        val index = search(diaper, health)
        assertEquals(listOf(health), index.events(DiaryQuery("   vomito  37.5  AXILA  ")))
        assertEquals(listOf(diaper), index.events(DiaryQuery("liquida pañal MARRON bano pis")))
        assertTrue(index.events(DiaryQuery("liquida vomito")).isEmpty())
        assertEquals(listOf(diaper, health), index.events(DiaryQuery("   ")))
    }

    @Test fun pediatricAnswerAndPendingAreIndependentOfMerelyClosingAQuestion() {
        val closed = Care(Kind.QUESTION, start, note = "Pregunta consultada")
        val index = search(diaper, observation, closed)
        val response = DiaryQuery(consultation = ConsultationFilter.ANSWERED)
        assertEquals(listOf(observation), index.events(response))
        assertEquals(listOf(observation), index.events(response.copy(text = "proximo manchas",
            type = PEDIATRIC_HISTORY, detail = "Observación", photos = true)))
        assertEquals(listOf(diaper), index.events(DiaryQuery(consultation = ConsultationFilter.PENDING)))
        assertEquals(listOf(diaper.answered("Listo", start)), search(diaper.answered("Listo", start)).events(response))
        assertTrue(search(diaper.copy(consult = false)).events(response).isEmpty())
    }

    @Test fun lastFifteenDaysIncludesBothEndsAndCombinesAllConditions() {
        val first = diaper.copy(id = "first", start = today.minusDays(14).midnight(zone))
        val last = diaper.copy(id = "last", start = today.plusDays(1).midnight(zone) - 1)
        val index = search(last, observation, first, first.copy(id = "older", start = first.start - 1),
            diaper.copy(id = "noPhoto", photoId = null), diaper.copy(id = "closed", consult = false))
        val query = DiaryQuery("despues", Kind.DIAPER.title, "Con caca", photos = true,
            consultation = ConsultationFilter.PENDING).recent(15, today)
        assertEquals(listOf(last, first), index.events(query))
        assertEquals(listOf(last), index.events(query.recent(1, today)))
        assertFalse(query.copy(to = day - 15).validDates)
        assertTrue(index.events(query.copy(to = day - 15)).isEmpty())
    }

    @Test fun dateUsesLocalStartForSleepAndOriginalVaccineDayEvenAfterTravel() {
        val night = Care(Kind.SLEEP, start - MINUTE, start + MINUTE, NIGHT)
        val vaccination = Care(Kind.VACCINE, today.midnight(ZoneId.of("Asia/Tokyo")),
            vaccine = Vaccination("Ejemplo", day, lot = "AB72"))
        val index = search(night, vaccination)
        assertEquals(listOf(night), index.events(DiaryQuery(to = day - 1)))
        assertEquals(listOf(vaccination), index.events(DiaryQuery("ab72", from = day)))
    }

    @Test fun switchingTypeClearsDetailAndKeepsOtherFilters() {
        val bottle = Care(Kind.BOTTLE, start, detail = "Materna", ml = 100)
        val formula = bottle.copy(id = "formula", detail = "Fórmula")
        val query = DiaryQuery(type = Kind.BOTTLE.title, detail = "Materna").recent(7, today)
        val index = search(diaper, formula, bottle)
        assertEquals(listOf(bottle), index.events(query))
        assertEquals(listOf(diaper), index.events(query.select(Kind.DIAPER.title)))
        assertEquals(DiaryQuery().recent(7, today), query.select(ALL_HISTORY))
    }

    @Test fun skippedDosesAndPlansAreNeverAdministrations() {
        val given = Care(Kind.MEDICINE, start, detail = treatment.type, dose = Dose(treatment.name, treatment.dose))
        val skip = given.copy(id = "skip", dose = DoseSlot(treatment, start).snapshot("", true))
        val index = DiarySearch(Journal(0, listOf(given, skip), treatments = listOf(treatment)), zone)
        val query = DiaryQuery("ejemplo", Kind.MEDICINE.title, "Administrada")
        assertEquals(listOf(given), index.events(query))
        assertEquals(listOf(skip), index.events(query.copy(detail = "Omitida")))
        assertEquals(1, index.find(query).count)
        assertEquals(3, index.find(DiaryQuery("ejemplo")).count)
    }

    @Test fun allIncludesOtherSectionsEvenIfTheirFeaturesAreHidden() {
        val visit = Appointment("Control", day, 700, professional = Professional("Lucía", "Pediatría"),
            order = VisitFiles("Orden", listOf("foto")), result = VisitFiles("Resultados",
                pdfs = listOf(MedicalPdf("file", "Análisis.pdf"))))
        val data = Journal(0, listOf(diaper), appointments = listOf(visit), treatments = listOf(treatment),
            growth = listOf(GrowthCheck(day, grams = 3250)),
            existingMilk = listOf(ExistingMilk(start, 150, MilkStorage(MilkPlace.FREEZER, "Bolsa A"))))
        for (journal in listOf(data, data.withFeatures(Features(Feature.entries.toSet())))) {
            val index = DiarySearch(journal, zone)
            assertTrue(journal.historyFilters.containsAll(listOf(AGENDA_HISTORY, GROWTH_HISTORY,
                MILK_HISTORY, TREATMENT_HISTORY, Kind.DIAPER.title)))
            assertEquals(1, index.find(DiaryQuery()).count)
            assertEquals(5, index.find(DiaryQuery(from = day, to = day)).count)
            assertEquals(0, index.find(DiaryQuery(from = day + 1)).count)
            assertEquals(listOf(visit), index.find(DiaryQuery("lucia analisis resultados", photos = true)).visits)
            assertEquals(data.growth, index.find(DiaryQuery("peso 3.250")).growth)
            assertEquals(data.treatments, index.find(DiaryQuery("anotacion")).treatments)
            assertEquals(1, index.find(DiaryQuery("bolsa freezer")).movements.size)
            assertEquals(2, index.find(DiaryQuery(photos = true)).count)
            assertEquals(1, index.find(DiaryQuery(consultation = ConsultationFilter.PENDING)).count)
        }
    }

    @Test fun scheduledVaccinesAndUndatedAlbumStaySeparateFromActualDoses() {
        val event = Care(Kind.VACCINE, start, vaccine = Vaccination("Ejemplo", day))
        val plan = VaccinePlan("Ejemplo", day + 1)
        val index = DiarySearch(Journal(0, listOf(event), vaccinePlans = listOf(plan), vaccineCard = listOf("a", "b")), zone)
        val vaccines = DiaryQuery(type = Kind.VACCINE.title)
        assertEquals(3, index.find(vaccines).count)
        assertEquals(1, index.find(vaccines.copy(detail = "Aplicada")).count)
        assertEquals(listOf(plan), index.find(vaccines.copy(detail = "Programada")).plans)
        assertEquals(2, index.find(DiaryQuery("ejemplo")).count)
        assertEquals(1, index.find(DiaryQuery(photos = true)).count)
        assertEquals(0, index.find(DiaryQuery(photos = true, from = day)).count)
    }

    @Test fun allAvoidsDoubleCountingBottleAndExtractionButKeepsTransfers() {
        val storage = MilkStorage(MilkPlace.FRIDGE, "Botella",
            listOf(MilkChange(start + MINUTE, to = MilkPlace.FREEZER, note = "Traslado especial")))
        val pump = Care(Kind.PUMP, start, detail = "Ambos", ml = 100, milkStorage = storage)
        val bottle = Care(Kind.BOTTLE, start + 2 * MINUTE, detail = "Materna", ml = 50, milkUsed = mapOf(pump.id to 50))
        val index = search(bottle, pump)
        assertEquals(3, index.find(DiaryQuery(from = day)).count)
        assertEquals(3, index.find(DiaryQuery(type = MILK_HISTORY)).movements.size)
        assertEquals(1, index.find(DiaryQuery("especial")).movements.size)
    }
}
