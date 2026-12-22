package com.marting94.registrobebe

import java.time.LocalDate
import org.junit.Assert.*
import org.junit.Test

class WelcomeTest {
    private val original = Journal(180_002)
    private val initial = WelcomeDraft()
    private val selected = initial.copy(step = WelcomeStep.REMINDERS, name = "  Luz  ",
        birth = LocalDate.of(2026, 3, 1), minimum = "135", maximum = "165",
        reminders = true, sleepNotice = true, backupDays = 7)

    @Test fun optionalProfileKeepsAllFeaturesAndNotificationsOffByDefault() {
        assertEquals(original, initial.applyTo(original, notifications = true, backupNotifications = true))
        assertEquals(Feature.entries.size, Feature.entries.count { it in initial.features })
        assertEquals(WelcomeStep.INTRO, initial.step)
    }

    @Test fun backPreservesDraftAndDoesNotModifyDiary() {
        val draft = selected.back().back().back()
        assertEquals(selected.copy(step = WelcomeStep.INTRO), draft)
        assertEquals(Profile(), original.profile)
    }

    @Test fun finishingAppliesOnlyTheSelectedProfileValues() {
        val features = Features(setOf(Feature.HEALTH, Feature.CALENDAR))
        val saved = selected.copy(features = features).applyTo(original, true, true)
        assertEquals(original.copy(profile = Profile(name = "Luz", birth = "2026-03-01", minMinutes = 135,
            maxMinutes = 165, reminders = true, sleepNotice = true, backupDays = 7, features = features)), saved)
        assertEquals(listOf(Tab.HOME, Tab.PLAN, Tab.HISTORY, Tab.STATS), Tab.entries.filter { it.visible(saved.features) })
    }

    @Test fun decliningPermissionStillKeepsAllOtherChoices() {
        val saved = selected.applyTo(original, false, true)
        assertEquals("Luz", saved.profile.name)
        assertEquals("2026-03-01", saved.profile.birth)
        assertFalse(saved.profile.reminders)
        assertFalse(saved.profile.sleepNotice)
        assertEquals(0, saved.profile.backupDays)
        val blockedBackup = selected.applyTo(original, true, false).profile
        assertTrue(blockedBackup.reminders && blockedBackup.sleepNotice)
        assertEquals(0, blockedBackup.backupDays)
    }

    @Test fun returningToHideFeaturesDropsInapplicableAlertsAndIntervals() {
        val hidden = Features(setOf(Feature.BOTTLE, Feature.BREAST, Feature.SLEEP))
        val saved = selected.copy(features = hidden, minimum = "").applyTo(original, true, true)
        assertFalse(saved.features.plan)
        assertEquals(150, saved.profile.minMinutes)
        assertEquals(180, saved.profile.maxMinutes)
        assertFalse(saved.profile.reminders)
        assertFalse(saved.profile.sleepNotice)
        assertEquals(7, saved.profile.backupDays)
        assertEquals(listOf(Tab.HOME, Tab.HISTORY), Tab.entries.filter { it.visible(Features(Feature.entries.toSet())) })
    }

    @Test fun invalidIntervalsCannotBeSavedWithPlanEnabled() {
        for ((lower, upper) in listOf("" to "120", "0" to "1", "140" to "120", "1" to "1441",
            "0" to "0", "9999999999999" to "120")) {
            val draft = initial.copy(minimum = lower, maximum = upper)
            assertFalse(draft.validInterval)
            assertThrows(IllegalArgumentException::class.java) { draft.applyTo(original, true, true) }
        }
        assertTrue(initial.copy(minimum = "1", maximum = "1440").validInterval)
    }
}
