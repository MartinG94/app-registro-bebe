package com.marting94.registrobebe

import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import kotlinx.serialization.json.Json
import org.junit.Assert.*
import org.junit.Test

class FeaturesTest {
    private val day = LocalDate.of(2026, 12, 31)
    private val zone = ZoneId.of("America/Argentina/Buenos_Aires")
    private val midnight = day.plusDays(1).midnight(zone)
    private val allHidden = Features(Feature.entries.toSet())
    private val treatment = Treatment("Ejemplo", "Suplemento", "Unidad de prueba", day.toEpochDay(),
        listOf(23 * 60), alerts = true, zone = zone.id)
    private val journal = Journal(180002, profile = Profile(reminders = true, sleepNotice = true),
        treatments = listOf(treatment))
    private val dose = Care(Kind.MEDICINE, midnight - 40 * MINUTE, detail = treatment.type,
        dose = Dose("Ejemplo", "Unidad de prueba"), note = "Nota", consult = true, photoId = "imagen")

    @Test fun newAndExistingProfilesShowAllFeatures() {
        val previous = Json.decodeFromString<Journal>("""{"firstSlot":180002,"profile":{"reminders":true}}""")
        for (data in listOf(journal, previous)) {
            assertTrue(Feature.entries.all { it in data.features })
            assertTrue(Kind.entries.all(data.features::shows))
            assertTrue(Tab.entries.all { it.visible(data.features) })
            assertTrue(data.features.handsFree)
            assertTrue(data.features.report)
        }
    }

    @Test fun hiddenCareIsStillInHistoryCalendarConsultationsAndReportAcrossMidnight() {
        val sleep = Care(Kind.SLEEP, midnight - 90 * MINUTE, midnight + 30 * MINUTE, NIGHT)
        val data = journal.record(sleep).record(dose)
        val hidden = data.withFeatures(Features(setOf(Feature.SLEEP, Feature.MEDICINE)))
        assertFalse(hidden.features.shows(Kind.SLEEP))
        assertFalse(hidden.features.shows(Kind.MEDICINE))
        assertSame(data.events, hidden.events)
        assertTrue(hidden.historyFilters.containsAll(listOf("Sueño", "Medicación", "Tratamientos")))
        assertEquals(data.byDay(), hidden.byDay())
        assertEquals(listOf(sleep), hidden.calendarMonth(YearMonth.from(day.plusDays(1)), zone)[day.plusDays(1)])
        assertEquals(listOf(dose), hidden.consultations(true))
        val report = hidden.carePeriod(day, day.plusDays(1), zone).report(ReportDetail.ALL, null,
            setOf("imagen"), includeSleep = true, includeMedication = true)
        assertEquals(120 * MINUTE, report.sleep!!.total)
        assertEquals("imagen", report.photos.single().id)
        assertEquals(setOf(Kind.SLEEP, Kind.MEDICINE), report.entries.map { it.kind }.toSet())
        assertEquals(data, hidden.withFeatures(Features()))
    }

    @Test fun hiddenFeaturesSurviveReloadAndAnotherEntryWithoutLosingSettings() {
        val data = journal.record(dose).withFeatures(allHidden)
        val loaded = Json.decodeFromString<Journal>(Json.encodeToString(data))
        val saved = loaded.record(Care(Kind.DIAPER, midnight, detail = "Ambos"))
        assertEquals(allHidden, saved.features)
        assertEquals(listOf(Tab.HOME, Tab.HISTORY), Tab.entries.filter { it.visible(saved.features) })
        assertFalse(saved.features.hasEvents)
        assertFalse(saved.features.plan)
        assertFalse(saved.features.handsFree)
        assertTrue(saved.features.actions.isEmpty())
        assertTrue(Kind.DIAPER.title in saved.historyFilters)
        assertFalse(Kind.SLEEP.title in saved.historyFilters)
        assertEquals(dose, saved.events.last())
        assertEquals(journal.profile, saved.withFeatures(Features()).profile)
    }

    @Test fun notificationsKeepTheirScheduleAndActionsWhileOldWidgetButtonsAreBlocked() {
        val hidden = journal.withFeatures(allHidden)
        assertEquals(journal.reminders(), hidden.reminders())
        assertEquals(journal.medicationWindows(midnight), hidden.medicationWindows(midnight))
        for (shortcut in listOf(Shortcut.MEDICINE, Shortcut.OMIT_DOSE, Shortcut.TIMER, Shortcut.PUMP, Shortcut.FEED)) {
            assertTrue(hidden.accepts(QuickRequest(shortcut, "token")))
        }
        for (shortcut in listOf(Shortcut.BREAST, Shortcut.BOTTLE, Shortcut.SLEEP, Shortcut.DIAPER)) {
            assertFalse(hidden.accepts(QuickRequest(shortcut)))
        }
        assertTrue(hidden.accepts(QuickRequest(Shortcut.BACKUP)))
        assertTrue(hidden.profile.reminders)
        assertTrue(hidden.profile.sleepNotice)
        assertTrue(hidden.treatments.single().alerts)
    }

    @Test fun activeTimersCanFinishAfterHidingTheirShortcuts() {
        val timer = NursingTimer(midnight, "Izquierdo")
        val hidden = journal.copy(timer = timer).startSleep(midnight).withFeatures(allHidden)
        assertTrue(hidden.accepts(QuickRequest(Shortcut.SLEEP)))
        val saved = hidden.finishSleep(midnight + MINUTE).record(hidden.timer!!.finish(midnight + MINUTE), true)
        assertFalse(saved.accepts(QuickRequest(Shortcut.SLEEP)))
        assertNull(saved.timer)
        assertEquals(setOf(Kind.SLEEP, Kind.BREAST), saved.events.map { it.kind }.toSet())
    }

    @Test fun linkedMilkAndStatisticsRemainAccurateWithAllShortcutsHidden() {
        val pump = Care(Kind.PUMP, midnight - MINUTE, detail = "Ambos", ml = 90,
            milkStorage = MilkStorage(MilkPlace.FRIDGE))
        val bottle = Care(Kind.BOTTLE, midnight, detail = "Materna", ml = 60, milkUsed = mapOf(pump.id to 60))
        val data = journal.record(pump).record(bottle).copy(growth = listOf(GrowthCheck(day.toEpochDay(), 3250)))
        val hidden = data.withFeatures(allHidden)
        assertEquals(30L, hidden.milkBank().total)
        assertTrue(hidden.historyFilters.containsAll(listOf("Crecimiento", "Movimientos de leche")))
        assertEquals(60L, hidden.statistics(day.plusDays(1), 7, zone).current.totals.drunkMl)
        assertTrue(Metric.DRUNK in hidden.historyMetrics())
        assertTrue(Metric.PUMPS in hidden.historyMetrics())
        assertFalse(Metric.DIAPERS in hidden.historyMetrics())
        assertEquals(data.plan(), hidden.plan())
        assertEquals(data, hidden.withFeatures(Features()))
    }

    @Test fun planAndHandsFreeDependOnVisibleFeedTypesWithoutOverwritingPreferences() {
        val one = journal.withFeatures(Features(setOf(Feature.BREAST, Feature.PUMP)))
        assertTrue(one.features.plan)
        assertFalse(one.features.handsFree)
        assertEquals(Kind.BOTTLE, one.features.feedChoice(null))
        assertEquals(listOf(Kind.BOTTLE, Kind.DIAPER), one.features.actions)
        assertNull(one.slotFor(Kind.BREAST, one.plan(), midnight))
        val noFeeds = Features(setOf(Feature.BREAST, Feature.BOTTLE))
        assertFalse(noFeeds.plan)
        assertTrue(Feature.PLAN in noFeeds)
        val noPlan = journal.withFeatures(Features(setOf(Feature.PLAN)))
        assertNull(noPlan.slotFor(Kind.BOTTLE, noPlan.plan(), midnight))
        assertTrue(noPlan.features.handsFree)
    }
}
