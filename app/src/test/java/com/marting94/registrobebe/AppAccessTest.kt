package com.marting94.registrobebe

import org.junit.Assert.*
import org.junit.Test

class AppAccessTest {
    @Test fun existingInstallationsAndExplicitOptOutStartOpen() {
        for (stored in listOf(null, "off")) {
            val access = AppAccess(LockDelay.stored(stored))
            assertFalse(access.protected)
            assertTrue(access.lock().leave(0).returnAt(60 * MINUTE).unlocked)
        }
    }

    @Test fun onlyTheDelaySurvivesProcessDeath() {
        for (delay in LockDelay.entries) {
            val current = AppAccess(delay).verified()
            val fresh = AppAccess(LockDelay.stored(current.delay!!.minutes.toString()))
            assertEquals(delay, fresh.delay)
            assertFalse(fresh.unlocked)
            assertFalse(fresh.leave(10).returnAt(11).unlocked)
        }
    }

    @Test fun unexpectedStoredValuesFailClosed() {
        for (stored in listOf("", "-1", "999", "on", "false")) {
            assertEquals(LockDelay.IMMEDIATE, LockDelay.stored(stored))
        }
    }

    @Test fun immediateLocksEvenForShortTripsOutsideTheApp() {
        val active = AppAccess(LockDelay.IMMEDIATE).verified()
        assertTrue(active.returnAt(60 * MINUTE).unlocked)
        val away = active.leave(100)
        assertFalse(away.unlocked)
        assertFalse(away.returnAt(100).unlocked)
    }

    @Test fun eachGracePeriodExpiresAtItsExactBoundaryAndNeverExtendsOnRepeatedStop() {
        for (delay in listOf(LockDelay.ONE, LockDelay.FIVE, LockDelay.FIFTEEN)) {
            val start = 60 * MINUTE
            val boundary = start + delay.minutes * MINUTE
            val away = AppAccess(delay).verified().leave(start)
            assertTrue(away.returnAt(boundary - 1).unlocked)
            assertFalse(away.leave(boundary - 1).returnAt(boundary).unlocked)
            assertFalse(away.returnAt(boundary + 1).unlocked)
            assertFalse(away.returnAt(start - 1).unlocked)
        }
    }

    @Test fun onlyTimeOutsideTheAppIsCounted() {
        val active = AppAccess(LockDelay.ONE).verified().leave(0).returnAt(MINUTE - 1)
        assertTrue(active.returnAt(99 * MINUTE).unlocked)
        assertTrue(active.leave(100 * MINUTE).returnAt(101 * MINUTE - 1).unlocked)
    }

    @Test fun screenOffAlwaysEndsTheSessionIncludingDuringAGracePeriod() {
        for (delay in LockDelay.entries) {
            val open = AppAccess(delay).verified()
            assertFalse(open.lock().unlocked)
            val locked = open.leave(0).lock()
            assertFalse(locked.returnAt(1).unlocked)
            assertTrue(locked.verified().returnAt(99 * MINUTE).unlocked)
        }
    }
}
