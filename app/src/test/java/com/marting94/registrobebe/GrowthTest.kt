package com.marting94.registrobebe

import java.io.ByteArrayOutputStream
import java.time.LocalDate
import java.util.Base64
import kotlinx.serialization.json.Json
import org.junit.Assert.*
import org.junit.Test

class GrowthTest {
    private val born = LocalDate.of(2024, 2, 29)
    private val day = born.toEpochDay()
    private val birth = GrowthCheck(day, 3250, 501, 341, Posture.LYING)
    private val control = GrowthCheck(day + 6, 3200, 507, posture = Posture.LYING)
    private val profile = Profile(birth = born.toString(), growthTable = GrowthTable.GIRLS)
    private val journal = Journal(180002, profile = profile, growth = listOf(birth, control))

    @Test fun weightIsExactAndCentimetresAcceptLocalDecimalInput() {
        assertEquals(3250, parseGrams("3250"))
        assertEquals("3,250 kg", kilos(3250))
        assertEquals("3,005 kg", kilos(3005))
        assertEquals("4,000 kg", kilos(4000))
        assertEquals(505, parseMm("50,5"))
        assertEquals(505, parseMm("50.5"))
        assertEquals(500, parseMm("50"))
        assertEquals("50,5", cmInput(505))
        listOf("", "-1", "0", "0.0", "50,99", "5000000", "d").forEach { assertNull(parseMm(it)) }
        listOf("", "-30", "0", "3,250", "3.250", "20000000").forEach { assertNull(parseGrams(it)) }
    }

    @Test fun birthIsExplicitAndOptionalAndIndependentOfTheSchedule() {
        val plain = Journal(180002)
        val first = plain.withCheck(birth, null, false)
        assertNull(first.growthError())
        assertNull(first.profile.birthDate)
        assertNull(first.growth.first().ageLabel(first.profile))
        assertEquals("Al nacer", birth.ageLabel(profile))
        assertEquals("6 días", control.ageLabel(profile))
        assertEquals(plain.plan(), first.plan())
        assertTrue(first.events.isEmpty())
        val atBirth = plain.withCheck(birth, null, true)
        assertEquals(born, atBirth.profile.birthDate)
        assertNull(atBirth.profile.growthTable)
        assertEquals(atBirth, Json.decodeFromString<Journal>(Json.encodeToString(atBirth)))
    }

    @Test fun validatesEachControlAndAnyBirthDateCorrection() {
        assertNull(journal.growthError())
        assertNotNull(journal.withCheck(birth, null, false).growthError())
        assertNotNull(journal.withCheck(birth, control.day, false).growthError())
        assertNotNull(journal.copy(profile = profile.copy(birth = born.plusDays(1).toString())).growthError())
        assertNotNull(journal.copy(profile = profile.copy(birth = "")).growthError())
        listOf(GrowthCheck(day), GrowthCheck(day, -2), GrowthCheck(day, 8, 0),
            GrowthCheck(day, headMm = -3), GrowthCheck(day, 8, posture = Posture.LYING),
            GrowthCheck(Long.MAX_VALUE, 1)).forEach { assertNotNull(it.error()) }
    }

    @Test fun variationsSkipMissingMeasuresAndRecomputeOnOutOfOrderEditsAndDeletes() {
        val extra = GrowthCheck(day + 13, 3460, 510, 352)
        val partial = GrowthCheck(day + 8, heightMm = 507)
        val data = journal.withCheck(extra, null, false).withCheck(partial, null, false)
        assertEquals(listOf(null, -50, 260), data.growth.series(GrowthMetric.WEIGHT).map { it.delta })
        assertEquals(listOf(null, 6, 0, 3), data.growth.series(GrowthMetric.HEIGHT).map { it.delta })
        assertEquals(listOf(null, 11), data.growth.series(GrowthMetric.HEAD).map { it.delta })
        val moved = data.withCheck(control.copy(day = day + 9, grams = 3260), control.day, false)
        assertEquals(listOf(null, 10, 200), moved.growth.series(GrowthMetric.WEIGHT).map { it.delta })
        assertEquals(210, (data.growth - control).series(GrowthMetric.WEIGHT).last().delta)
        assertEquals("−50 g", GrowthMetric.WEIGHT.variation(-50))
        assertEquals("+1,1 cm", GrowthMetric.HEAD.variation(11))
    }

    @Test fun reportIsOptInAndChangesNeverDrawFromOutsideTheSelectedPeriod() {
        val from = born.plusDays(6)
        val period = journal.carePeriod(from, born.plusDays(9))
        assertThrows(IllegalArgumentException::class.java) { period.report(ReportDetail.ALL, profile, emptySet()) }
        val checks = listOf(birth, control, GrowthCheck(day + 7, headMm = 343), GrowthCheck(day + 9, 3480, 509, 345),
            GrowthCheck(day + 10, 3590))
        val report = period.report(ReportDetail.NONE, null, emptySet(), checks)
        assertNull(report.profileLine)
        assertEquals(0, report.recordCount)
        assertEquals(3, report.growth.size)
        assertNull(report.growth.first().gramsChange)
        assertNull(report.growth[1].headChange)
        assertEquals(280, report.growth.last().gramsChange)
        assertEquals(2, report.growth.last().heightChange)
        assertEquals(2, report.growth.last().headChange)
        val care = Care(Kind.DIAPER, from.atStartOfDay(period.zone).toInstant().toEpochMilli(), detail = "Pis")
        val daily = journal.copy(events = listOf(care)).carePeriod(from, from)
        assertTrue(daily.report(ReportDetail.ALL, profile, emptySet()).growth.isEmpty())
        assertEquals(1, daily.report(ReportDetail.ALL, profile, emptySet(), checks).growth.size)
    }

    @Test fun backupFromPublished019PreservesMilkAndHasNoGrowthOrReference() {
        // Test emulator, one fictitious 145 ml reserve, no baby data.
        val data = Base64.getDecoder().decode(
            "UkJCSwKNsdeCgIQLUTGFLCCKu7jHcSHEaA3xbOYAAAF6BwZRiBI4JhlWC5CwxYJ0Ab2YT/EHySUxD3aPk758CERmD3nV7n" +
            "E0NF1sEGh2hbPWQbvF4RR6nZOqL6SvEvbhrblljl8Ej/M7+ywCpmDiMZKxYll4pR+94NnRuXix05FSECCZkiamJRAtaUX6" +
            "v60mrGhAk8xEAvOi/xjuHOQlsy0U7Fwt57XTpN8YL2R12ye9ODDAKrXeoNZF6l9gstYyhVotT6DHQFAyi3mOUwLPGkQ2DO" +
            "SJ6udJ3G+F1vZI7nb9YNcz1LSMJaThibyuBNBbVmTu4oVKcqv9vbtKofNo6T3IWjEyo0/rEi6jhOXlAO6c1aTb9lMYaja0" +
            "ZLWkvUr9YpNoc14SkieG4utUdFugMPNYc5BpMPnBJFWmBEhrhN1huE/6ehiiC6B2g8sX55kB7ACVXb1v+4XcYG5DLkSqyK" +
            "eA0Xkqnbbsi+L2uYaRDB42qAkd1EfcbQGYU6AZAAC2BvJrbb/m+ACUauheQJgJ0ePOVz7oVTfX5sPF")
        val old = readBackup(data.inputStream(), "Ejemplo4826".toCharArray()) { _, _ -> error("Sin fotos") }.journal
        assertEquals(145L, old.milkBank().total)
        assertTrue(old.growth.isEmpty())
        assertNull(old.profile.growthTable)
    }

    @Test fun encryptedBackupIncludesControlsAndRejectsCorruptHistory() {
        val out = ByteArrayOutputStream()
        val key = "Prueba de medidas".toCharArray()
        journal.writeBackup(out, key, System.currentTimeMillis()) { error("Sin fotos") }
        assertEquals(3, out.toByteArray()[4].toInt())
        val restored = readBackup(out.toByteArray().inputStream(), key) { _, _ -> error("Sin fotos") }
        assertEquals(journal, restored.journal)
        assertThrows(IllegalArgumentException::class.java) {
            journal.copy(growth = listOf(birth, birth)).writeBackup(out, key, 1) { error("Sin fotos") }
        }
    }
}
