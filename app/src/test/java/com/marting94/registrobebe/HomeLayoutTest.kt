package com.marting94.registrobebe

import kotlinx.serialization.json.Json
import org.junit.Assert.*
import org.junit.Test

class HomeLayoutTest {
    private val features = Features()
    private val journal = Journal(180_002L)
    private val layout = HomeLayout()
    private val disabled = Features(Feature.entries.toSet())

    @Test fun existingJournalKeepsOriginalSectionsAndButtonsAfterUpgrade() {
        val old = Json.decodeFromString<Journal>("""{"firstSlot":180002,"profile":{"name":"Bebé"}}""")
        assertEquals(layout, old.profile.home)
        assertEquals(listOf(HomeAction.BREAST, HomeAction.BOTTLE, HomeAction.PUMP, HomeAction.DIAPER),
            old.profile.home.shortcuts(features))
        assertEquals(listOf(HomeSection.FEEDING, HomeSection.REGISTER, HomeSection.SLEEP, HomeSection.AGENDA,
            HomeSection.HEALTH, HomeSection.MEDICINE, HomeSection.VACCINE, HomeSection.MILK_BANK,
            HomeSection.CONSULTATION, HomeSection.SUMMARY, HomeSection.RECENT), old.homeSections())
    }

    @Test fun reorderingDoesNotDisplaceDisabledSectionsOrForgetNewOnes() {
        val partial = HomeLayout(order = listOf(HomeSection.RECENT, HomeSection.AGENDA, HomeSection.REGISTER))
        val inactive = Features(setOf(Feature.AGENDA))
        val moved = partial.swapSections(HomeSection.REGISTER, HomeSection.RECENT)
        assertEquals(listOf(HomeSection.REGISTER, HomeSection.RECENT), moved.sections(inactive).take(2))
        assertEquals(listOf(HomeSection.REGISTER, HomeSection.AGENDA, HomeSection.RECENT), moved.sections(features).take(3))
        assertEquals(HomeSection.entries.toSet(), moved.order.toSet())
        assertTrue(moved.valid())
    }

    @Test fun hidingEverySectionKeepsAllActiveActionsAvailableAndPreservesDiaryAndReminders() {
        val original = journal.copy(profile = Profile(reminders = true))
            .record(Care(Kind.DIAPER, reference(journal.firstSlot).from, detail = "Pis"))
        val hidden = layout.copy(hidden = HomeSection.entries.toSet())
        val changed = original.withHome(hidden)
        assertTrue(changed.homeSections().isEmpty())
        assertEquals(HomeAction.entries.toList(), hidden.moreActions(features))
        assertEquals(original, changed.withHome(HomeLayout()))
        assertSame(original.events, changed.events)
        assertEquals(original.plan(), changed.plan())
        assertTrue(changed.profile.reminders)
    }

    @Test fun emptyFavoritesAndDisabledFeaturesNeverLeaveDeadButtons() {
        val empty = HomeLayout(favorites = emptyList())
        assertTrue(empty.shortcuts(features).isEmpty())
        assertEquals(HomeAction.entries.toList(), empty.moreActions(features))
        assertEquals(listOf(HomeAction.HISTORY), empty.moreActions(disabled))
        val noFeeds = Features(setOf(Feature.BREAST, Feature.BOTTLE, Feature.CONSULTATION))
        assertFalse(HomeAction.PLAN in empty.moreActions(noFeeds))
        assertFalse(HomeAction.HANDS_FREE in empty.moreActions(noFeeds))
        assertFalse(HomeAction.OBSERVATION in empty.moreActions(noFeeds))
        assertFalse(HomeAction.QUESTION in empty.moreActions(noFeeds))
        assertFalse(HomeSection.FEEDING in layout.sections(noFeeds))
        assertTrue(HomeSection.GROWTH in layout.sections(disabled.copy(hidden = disabled.hidden - Feature.GROWTH)))
    }

    @Test fun favoriteOrderAndCapRespectInactiveFeatures() {
        val hidden = Features(setOf(Feature.DIAPER))
        assertEquals(3, layout.shortcuts(hidden).size)
        assertEquals(layout, layout.addFavorite(HomeAction.AGENDA, features))
        assertEquals(layout, layout.addFavorite(HomeAction.DIAPER, hidden))
        assertEquals(layout, layout.addFavorite(HomeAction.BOTTLE, hidden))
        val changed = layout.addFavorite(HomeAction.SLEEP, hidden)
            .swapFavorites(HomeAction.PUMP, HomeAction.SLEEP)
        assertEquals(listOf(HomeAction.BREAST, HomeAction.BOTTLE, HomeAction.SLEEP, HomeAction.PUMP),
            changed.shortcuts(features))
        assertTrue(changed.moreActions(features).contains(HomeAction.DIAPER))
        assertTrue(changed.shortcuts(features).intersect(changed.moreActions(features).toSet()).isEmpty())
        val restored = journal.withFeatures(hidden).withFeatures(features)
        assertEquals(layout, restored.profile.home)
        assertEquals(layout.shortcuts(features), restored.profile.home.shortcuts(features))
    }

    @Test fun activeSleepMovesOutOfTheOrdinaryListAndTimersSurviveHiddenCardsAndFeatures() {
        val now = reference(journal.firstSlot).from
        val active = journal.copy(timer = NursingTimer(now, "Izquierdo")).startSleep(now)
        assertFalse(HomeSection.SLEEP in active.homeSections())
        val hidden = active.withHome(HomeLayout(hidden = setOf(HomeSection.SLEEP, HomeSection.FEEDING)))
            .withFeatures(disabled)
        assertEquals(active.timer, hidden.timer)
        assertEquals(active.sleep, hidden.sleep)
        assertTrue(HomeSection.SLEEP in active.finishSleep(now + MINUTE).homeSections())
    }

    @Test fun duplicateOrOversizedPreferencesAreInvalid() {
        assertFalse(layout.copy(order = layout.order + HomeSection.SLEEP).valid())
        assertFalse(layout.copy(favorites = listOf(HomeAction.PUMP, HomeAction.PUMP)).valid())
        assertFalse(layout.copy(favorites = layout.favorites + HomeAction.AGENDA).valid())
    }
}
