package com.marting94.registrobebe

import android.app.Notification
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class TimerNoticeTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val start = 1_800_000_000_000L
    private val timer = NursingTimer(start, "Izquierdo")

    @Test fun lockScreenShowsCurrentSideAndTotalAcrossChangesAndPauses() {
        val running = timer.change(start + 20_000).pause(start + 35_000).resume(start + 95_000)
        val notice = context.nursingNotice(running, start + 100_000)
        assertEquals("Pecho · Derecho", notice.extras.getCharSequence(Notification.EXTRA_TITLE).toString())
        assertEquals(start + 60_000, notice.`when`)
        assertTrue(notice.extras.getBoolean(Notification.EXTRA_SHOW_CHRONOMETER))
        assertEquals(Notification.VISIBILITY_PUBLIC, notice.visibility)
        assertTrue(notice.flags and Notification.FLAG_ONGOING_EVENT != 0)
        assertTrue(notice.flags and Notification.FLAG_ONLY_ALERT_ONCE != 0)
        assertNotNull(notice.contentIntent)
    }

    @Test fun pauseKeepsFixedElapsedTimeEvenAfterRebuildingNotice() {
        val paused = timer.pause(start + 65_900)
        val notice = context.nursingNotice(paused, start + 60 * MINUTE)
        assertEquals("Pecho · Izquierdo", notice.extras.getCharSequence(Notification.EXTRA_TITLE).toString())
        assertEquals("En pausa · 01:05", notice.extras.getCharSequence(Notification.EXTRA_TEXT).toString())
        assertFalse(notice.extras.getBoolean(Notification.EXTRA_SHOW_CHRONOMETER))
        assertFalse(notice.extras.getBoolean(Notification.EXTRA_SHOW_WHEN))
    }

    @Test fun sleepHasItsOwnRunningClockAndShortcut() {
        val notice = context.sleepNotice(SleepTimer(start, NIGHT))
        val nursing = context.nursingNotice(timer, start)
        assertEquals(start, notice.`when`)
        assertTrue(notice.extras.getBoolean(Notification.EXTRA_SHOW_CHRONOMETER))
        assertEquals(Notification.VISIBILITY_PUBLIC, notice.visibility)
        assertNotEquals(nursing.channelId, notice.channelId)
        assertNotEquals(nursing.contentIntent, notice.contentIntent)
    }
}
