package com.marting94.registrobebe

import java.time.LocalDate
import org.junit.Assert.*
import org.junit.Test

class GrowthReferenceTest {
    private val born = LocalDate.of(2024, 2, 29)
    private val start = born.toEpochDay()
    private val profile = Profile(birth = born.toString(), growthTable = GrowthTable.GIRLS)

    @Test fun independentPercentileColumnsAgreeWithAllSixDailyTables() {
        // WHO expanded percentiles XLSX, columns P3, P50 and P97 (rounded at 0.001 kg or cm).
        fun check(table: GrowthTable, metric: GrowthMetric, day: Int, low: Double, mid: Double, high: Double) {
            val reference = GrowthReference.load(profile.copy(growthTable = table), metric)!!
            val lms = reference.row(start + day)!!
            assertEquals(low, lms.low, 0.000501)
            assertEquals(mid, lms.median, 0.000501)
            assertEquals(high, lms.high, 0.000501)
            assertEquals("P3", lms.percentile(low))
            assertEquals("P50", lms.percentile(mid))
            assertEquals("P97", lms.percentile(high))
            assertNull(reference.row(start - 1))
            assertNull(reference.row(start + 1857))
            for (age in 0..1856) {
                val row = reference.row(start + age)!!
                assertTrue(row.low < row.median && row.high > row.median)
                assertEquals("P50", row.percentile(row.median))
            }
        }
        check(GrowthTable.GIRLS, GrowthMetric.WEIGHT, 0, 2.440, 3.232, 4.166)
        check(GrowthTable.BOYS, GrowthMetric.WEIGHT, 30, 3.433, 4.453, 5.690)
        check(GrowthTable.GIRLS, GrowthMetric.HEIGHT, 730, 80.335, 86.401, 92.467)
        check(GrowthTable.BOYS, GrowthMetric.HEIGHT, 731, 81.382, 87.130, 92.879)
        check(GrowthTable.GIRLS, GrowthMetric.HEAD, 365, 42.338, 44.894, 47.450)
        check(GrowthTable.BOYS, GrowthMetric.HEAD, 1856, 47.960, 50.775, 53.590)
    }

    @Test fun referencesRequireOptInAndUseChronologicalAgeAndCorrectUnits() {
        assertNull(GrowthReference.load(profile.copy(growthTable = null), GrowthMetric.WEIGHT))
        assertNull(GrowthReference.load(profile.copy(birth = ""), GrowthMetric.HEAD))
        val weight = GrowthReference.load(profile, GrowthMetric.WEIGHT)!!
        val head = GrowthReference.load(profile, GrowthMetric.HEAD)!!
        val birth = GrowthCheck(start, 3232, headMm = 339)
        assertEquals("P50", weight.percentile(birth))
        // The median is 33.8787 cm. The recorded 33.9 cm ranks at 50.7174.
        assertEquals("P51", head.percentile(birth))
        assertEquals("P15", weight.percentile(birth.copy(grams = 2779)))
        assertEquals("P85", weight.percentile(birth.copy(grams = 3729)))
        assertEquals("< P1", weight.percentile(birth.copy(grams = 2100)))
        assertEquals("> P99", weight.percentile(birth.copy(grams = 4500)))
        assertNull(weight.percentile(birth.copy(grams = null)))
        assertNull(weight.percentile(birth.copy(day = start + 1857)))
        assertEquals("P50", weight.percentile(birth.copy(day = start + 180, grams = 7265)))
    }

    @Test fun lengthAndHeightDependOnDayAndActualPosition() {
        val chart = GrowthReference.load(profile, GrowthMetric.HEIGHT)!!
        val length = GrowthCheck(start + 730, heightMm = 864, posture = Posture.LYING)
        val height = GrowthCheck(start + 731, heightMm = 857, posture = Posture.STANDING)
        assertEquals("P50", chart.percentile(length))
        assertEquals("P50", chart.percentile(height))
        assertNull(chart.percentile(length.copy(posture = null)))
        assertNull(chart.percentile(length.copy(posture = Posture.STANDING)))
        assertNull(chart.percentile(height.copy(posture = Posture.LYING)))
    }
}
