package com.marting94.registrobebe

import org.junit.Assert.assertEquals
import org.junit.Test

class NursingTimerTest {
    @Test fun totalCrossesMidnightAndExcludesPausesOnBothSides() {
        val start = 24 * 60 * MINUTE - 30_000
        val timer = NursingTimer(start, "Izquierdo").pause(start + 25_000)
        assertEquals("00:25", timer.clock(start + MINUTE))
        val other = timer.resume(start + MINUTE).change(start + 2 * MINUTE)
        assertEquals("01:30", other.clock(start + 2 * MINUTE + 5_000))
        assertEquals("01:30", other.pause(start + 2 * MINUTE + 5_000).clock(start + 5 * MINUTE))
    }

    @Test fun clockNeverDisplaysNegativeElapsedTime() {
        assertEquals("00:00", NursingTimer(MINUTE, "Derecho").clock(0))
    }
}
