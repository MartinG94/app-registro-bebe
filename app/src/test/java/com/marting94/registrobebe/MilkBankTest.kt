package com.marting94.registrobebe

import java.io.ByteArrayOutputStream
import java.util.Base64
import kotlinx.serialization.json.Json
import org.junit.Assert.*
import org.junit.Test

class MilkBankTest {
    private val now = reference(180_002).from
    private val fridge = MilkStorage(MilkPlace.FRIDGE, "Azul")
    private val frozen = MilkStorage(MilkPlace.FREEZER, "Verde")
    private val pump = Care(Kind.PUMP, now - MINUTE, now, "Ambos", 120, id = "p", milkStorage = fridge)
    private val reserve = ExistingMilk(now - 10 * MINUTE, 80, frozen, "r")
    private val before = Journal(180_002, events = listOf(pump), existingMilk = listOf(reserve))
    private val bottle = Care(Kind.BOTTLE, now + MINUTE, detail = "Materna", ml = 130, id = "b",
        milkUsed = mapOf("r" to 80, "p" to 50))
    private val fed = before.record(bottle)

    @Test fun oldPumpsAndImmediateMilkNeverInventStockOrFeedings() {
        val old = Json.decodeFromString<Journal>("""{"firstSlot":180002,"events":[{"kind":"PUMP","start":123,"detail":"Ambos","ml":80}]}""")
        assertTrue(old.milkBank().containers.isEmpty())
        assertNull(old.milkError())
        assertNull(old.lastFeed)
        assertEquals(0L, old.record(pump.copy(milkStorage = null)).milkBank().total)
        assertNull(before.record(pump.copy(ml = 0, milkStorage = null)).milkError())
        assertNotNull(before.record(pump.copy(ml = 0)).milkError())
    }

    @Test fun oneWholeContainerPerSessionAndManualStockDoesNotChangeDiaryOrSchedule() {
        val bank = before.milkBank()
        assertEquals(200L, bank.total)
        assertEquals(120L, bank.totalAt(MilkPlace.FRIDGE))
        assertEquals(80L, bank.totalAt(MilkPlace.FREEZER))
        assertEquals(listOf("r","p"), bank.available.map { it.id })
        val without = before.copy(existingMilk = emptyList())
        assertEquals(before.plan(), without.plan())
        assertEquals(before.statistics(now.date(), 7).current.days, without.statistics(now.date(), 7).current.days)
        assertEquals(120L, before.milkBank().find("p")!!.remaining)
    }

    @Test fun portionsUseOnlyChosenContainersAndHonorManualSplit() {
        val bank = before.milkBank()
        assertEquals(mapOf("p" to 25), bank.portions(25, mapOf("p" to "")))
        assertEquals(mapOf("r" to 80), bank.portions(125, mapOf("r" to "")))
        assertEquals(mapOf("r" to 80, "p" to 50), bank.portions(130, linkedMapOf("r" to "", "p" to "")))
        assertEquals(mapOf("r" to 30, "p" to 100), bank.portions(130, linkedMapOf("r" to "", "p" to "100")))
    }

    @Test fun oneBottleHasOneMovementWithEverySelectedSource() {
        val split = bottle.copy(milkUsed = mapOf("r" to 60, "p" to 70))
        val bank = before.record(split).milkBank()
        val movement = bank.movements().single { it.bottle != null }
        assertEquals(-130, movement.delta)
        assertEquals("Verde · 60 ml\nAzul · 70 ml", movement.note)
        assertEquals(50L, bank.totalAt(MilkPlace.FRIDGE))
        assertEquals(20L, bank.totalAt(MilkPlace.FREEZER))
    }

    @Test fun editAndDeleteRecomputeBothBalancesWithoutDoubleCounting() {
        assertNull(fed.milkError())
        assertEquals(70L, fed.milkBank().total)
        assertEquals(200L, fed.milkBank(bottle.id).total)
        assertEquals(1, fed.milkBank().available.size)
        assertEquals(70L, fed.record(bottle.copy(note = "Cambio")).milkBank().total)
        val changed = fed.record(bottle.copy(ml = 20, milkUsed = mapOf("r" to 20)))
        assertEquals(180L, changed.milkBank().total)
        assertEquals(120L, changed.milkBank().totalAt(MilkPlace.FRIDGE))
        assertEquals(60L, changed.milkBank().totalAt(MilkPlace.FREEZER))
        assertEquals(200L, fed.copy(events = fed.events - bottle).milkBank().total)
        val formula = fed.record(bottle.copy(detail = "Fórmula", milkUsed = emptyMap()))
        assertEquals(200L, formula.milkBank().total)
        assertEquals(70L, formula.record(bottle).milkBank().total)
    }

    @Test fun preventDoubleSpendingOrUsingMissingAndFutureMilk() {
        val invalid = listOf(bottle.copy(detail = "Fórmula"), bottle.copy(ml = 127),
            bottle.copy(milkUsed = mapOf("r" to 81, "p" to 49)), bottle.copy(milkUsed = mapOf("missing" to 130)),
            bottle.copy(start = now - MINUTE), bottle.copy(kind = Kind.PUMP), bottle.copy(ml = 0, milkUsed = mapOf("p" to 0)))
        for (item in invalid) assertNotNull(before.record(item).milkError())
        assertNotNull(fed.record(bottle.copy(id = "other")).milkError())
        assertNotNull(fed.record(pump.copy(ml = 45)).milkError())
        assertNotNull(fed.record(pump.copy(milkStorage = null)).milkError())
        assertNotNull(fed.copy(events = listOf(bottle)).milkError())
        assertNotNull(fed.copy(existingMilk = emptyList()).milkError())
        assertNull(fed.record(pump.copy(ml = 50)).milkError())
    }

    @Test fun transfersMoveTheRemainingVolumeAndDiscardsAreNotConsumption() {
        val shifted = fed.applyChange(fed.milkBank().find("p")!!, MilkChange(now + 2 * MINUTE, to = MilkPlace.FREEZER))
        val next = shifted.applyChange(shifted.milkBank().find("p")!!,
            MilkChange(now + 3 * MINUTE, discarded = 30, note = "Prueba"))
        assertNull(next.milkError())
        val bank = next.milkBank()
        assertEquals(40L, bank.total)
        assertEquals(0L, bank.totalAt(MilkPlace.FRIDGE))
        assertEquals(40L, bank.totalAt(MilkPlace.FREEZER))
        assertEquals(50L, bank.find("p")!!.used)
        assertEquals(30L, bank.find("p")!!.discarded)
        assertEquals(now, bank.find("p")!!.extractedAt)
        assertEquals("Prueba", bank.movements().first().note)
        assertEquals(bank.total, bank.movements().sumOf { it.delta.toLong() })
        assertEquals(next.statistics(now.date(), 7).current.days, fed.statistics(now.date(), 7).current.days)
        assertEquals(fed.plan(), next.plan())
        assertNotNull(next.applyChange(bank.find("p")!!, MilkChange(now + 4 * MINUTE, discarded = 41)).milkError())
        assertEquals(0L, next.applyChange(bank.find("p")!!, MilkChange(now + 4 * MINUTE, discarded = 40)).milkBank().total)
    }

    @Test fun protectionAgainstInvalidHistoryOrDeletingAUsedSource() {
        val item = before.milkBank().find("p")!!
        assertNotNull(before.applyChange(item, MilkChange(now, to = MilkPlace.FRIDGE)).milkError())
        assertNotNull(before.applyChange(item, MilkChange(now - MINUTE, discarded = 1)).milkError())
        assertNotNull(before.applyChange(item, MilkChange(now, discarded = 0)).milkError())
        val used = before.applyChange(item, MilkChange(now + MINUTE, discarded = 10))
        assertNotNull(used.copy(events = emptyList()).milkChangeError(used))
        assertNull(used.changeStorage("p", fridge).milkChangeError(used))
        val moved = before.applyChange(before.milkBank().find("r")!!, MilkChange(now, to = MilkPlace.FRIDGE))
        assertNotNull(moved.copy(existingMilk = emptyList()).milkChangeError(moved))
        assertNotNull(moved.changeStorage("r", fridge).milkChangeError(moved))
        assertNull(moved.changeStorage("r", frozen).milkChangeError(moved))
        assertNotNull(before.copy(existingMilk = listOf(reserve.copy(id = "p"))).milkError())
    }

    @Test fun backupFromPublished018KeepsDiaryAndStartsWithEmptyBank() {
        // Synthetic 130 ml session exported by the 0.1.8 emulator. No profile or user data.
        val data = Base64.getDecoder().decode(
            "UkJCSwFfb5ETgTr7ueC7InU4GiMEFLZCYZ63SdUAAADfQAoTfDbt9VdZGYu1Vtbk9xYCnv0P1RmWK2E22OyhAVIors7h" +
                "DDOZSK2APcwyeGuqLWgSp35KCoQf4xepWMlXWyZrc5PLV/aa6JPmKC4H5COSN0DskHxXRS7ER/Ew09e0kYJrc/BV7ahz" +
                "lOQ6BmhZ0Rme6epz40WiIMpY41C+4FFHzwqZh9CbKk5j5XRVFyPDq20bsKA61B05pJGpTfQekj8ilPOwAXcjmskZuN2x" +
                "QB9Wh27fGL/YPkCmtw7fVlBSPj+MtBHHsB1b3jA7I3QgblC7T4w1CAIiLYu0xlOTjwAAARJhvVg8yUeVfHEoLI4EPQKS" +
                "Ob6Hn/2zGzlvmr9XJGk4DAQl1Kl4AOvysQgTtzbOnTzf+kfrKLMn56eocICmmGvISXtMRFn7sl+OrLBGkdS3MgZcAYeE" +
                "aOCf7ytTR7X7Wa4z2RjaEikZ32lDYcMholfCglKxRP8D/RXDPDKebJfhHk4Z4BhptpDr3GCa+al12YalbnIdRO59RViA" +
                "IYxHr99UljvO66GG/KCrqkmjF3OzL2XWHwLGlog7rMHViXUv2+06+WHa+I0l5gCxXtIQfG+IafH6p/f/hCScqZDJ6Oan" +
                "xQv6v8P3N9/OGqDeU29YcAOlTTPfZX3ZN18ttePTa3JW5ScpJwUKo/gjHGiv10aZCixN")
        val journal = readBackup(data.inputStream(), "Ejemplo4826".toCharArray()) { _, _ -> error("Sin fotos") }.journal
        assertEquals(Kind.PUMP, journal.events.single().kind)
        assertEquals(130, journal.events.single().ml)
        assertTrue(journal.milkBank().containers.isEmpty())
    }

    @Test fun backupRoundTripIncludesLinksChangesAndOpeningBalances() {
        val value = fed.applyChange(fed.milkBank().find("p")!!, MilkChange(now + 2 * MINUTE, discarded = 5))
        val out = ByteArrayOutputStream()
        val password = "Prueba del banco".toCharArray()
        value.writeBackup(out, password, now + 5 * MINUTE) { error("Sin fotos") }
        val bytes = out.toByteArray()
        assertEquals(2, bytes[4].toInt())
        val restored = readBackup(bytes.inputStream(), password) { _, _ -> error("Sin fotos") }.journal
        assertEquals(value, restored)
        assertEquals(65L, restored.milkBank().total)
        assertEquals(value.milkBank().movements(), restored.milkBank().movements())
        assertThrows(IllegalArgumentException::class.java) {
            fed.copy(existingMilk = emptyList()).writeBackup(ByteArrayOutputStream(), password, now) { error("Sin fotos") }
        }
    }
}
