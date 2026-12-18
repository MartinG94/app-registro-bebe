package com.marting94.registrobebe

import java.io.ByteArrayOutputStream
import java.time.LocalDate
import java.time.ZoneId
import java.util.UUID
import kotlinx.serialization.json.Json
import org.junit.Assert.*
import org.junit.Test

class PediatricTest {
    private val zone = ZoneId.of("America/Argentina/Buenos_Aires")
    private val date = LocalDate.of(2026, 2, 28)
    private val midnight = date.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
    private val now = midnight + 10 * MINUTE
    private val ids = List(3) { UUID.randomUUID().toString() }
    private val observation = Care(Kind.OBSERVATION, midnight - MINUTE, consult = true).withPhotos(ids)
    private val question = Care(Kind.QUESTION, midnight, note = "¿Qué llevamos al próximo control?", consult = true)
    private val empty = Journal(nearest(midnight).key)
    private val diary = empty.record(observation).record(question)

    @Test fun observationsNeedTextOrPhotosAndQuestionsNeedText() {
        assertNull(observation.error(now))
        val noPhotos = observation.withPhotos(emptyList())
        assertNotNull(noPhotos.copy(note = "  ").error(now))
        assertNull(noPhotos.copy(note = "Anotar un cambio").error(now))
        assertNotNull(observation.withPhotos(ids + ids.first()).error(now))
        assertNotNull(question.copy(note = "\n").error(now))
        assertNotNull(question.withPhotos(ids.take(1)).error(now))
        assertNotNull(question.copy(slot = 8).error(now))
        assertNotNull(question.error(midnight - 1))
        assertNotNull(Care(Kind.DIAPER, now, detail = "Pis").withPhotos(ids).error(now))
    }

    @Test fun answersMoveToHistoryAndCanBeEditedOrReopenedWithoutLosingTheOriginal() {
        assertEquals(listOf(question, observation), diary.consultations(true))
        assertTrue(diary.consultations(false).isEmpty())
        assertNotNull(question.answered(" ", now).error(now))
        assertNotNull(question.answered("Texto", midnight - 1).error(now))
        assertNotNull(question.answered("Texto", now + 1).error(now))
        val answer = question.answered("  El carnet  ", now)
        assertEquals(PediatricAnswer("El carnet", now), answer.answer)
        val saved = diary.updateConsultation(answer)
        assertEquals(listOf(observation), saved.consultations(true))
        assertEquals(listOf(answer), saved.consultations(false))
        val edited = saved.updateConsultation(answer.answered("Carnet y estudios", now))
        val reopened = edited.updateConsultation(edited.consultations(false).single().copy(consult = true))
        assertEquals("Carnet y estudios", reopened.consultations(true).first().answer?.text)
        assertTrue(reopened.consultations(false).isEmpty())
        assertEquals(2, reopened.events.size)
        assertEquals(listOf(observation.copy(consult = false)), diary.unmark(observation).consultations(false))
    }

    @Test fun storingAnAnswerOnAnOlderCareKeepsThePlanAndThePhotograph() {
        val slot = empty.plan().next
        val care = Care(Kind.BOTTLE, midnight, detail = "Materna", ml = 60, photoId = ids.first(),
            consult = true, slot = slot.key)
        val data = empty.record(care).copy(choices = mapOf(slot.key to Choice(feed = Kind.BREAST)))
        val updated = data.updateConsultation(care.answered("Revisado", now))
        assertEquals(data.choices, updated.choices)
        assertEquals(data.plan(), updated.plan())
        assertEquals(ids.first(), updated.consultations(false).single().photoId)
        assertTrue(data.detachedPhotos(updated).isEmpty())
    }

    @Test fun consultationOnlyDaysNeverChangeScheduleStatisticsOrRunningTimer() {
        val timer = NursingTimer(midnight, "Izquierdo", slot = empty.plan().next)
        val updated = diary.copy(timer = timer).record(observation.answered("Observación revisada", now))
        assertEquals(empty.plan(), updated.plan())
        assertEquals(timer, updated.timer)
        assertNull(updated.lastFeed)
        assertEquals(0, updated.statistics(date.plusDays(1), 7, zone).current.recordedDays)
        assertTrue(updated.carePeriod(date, date.plusDays(1), zone).byDay.isEmpty())
        assertEquals(2, updated.byDay().values.sumOf { it.size })
    }

    @Test fun reportRequiresConsentForNotesAnswersAndEveryIndividualPhoto() {
        val reportData = diary.record(observation.copy(note = "Detalle reservado").answered("Respuesta privada", now))
        val period = reportData.carePeriod(date, date, zone)
        assertEquals(ids, period.photoOptions().map { it.id })
        assertTrue(period.photoOptions()[1].caption.contains("2/3"))
        assertThrows(IllegalArgumentException::class.java) {
            period.report(ReportDetail.ALL, null, emptySet(), includeAnswers = true)
        }
        val photo = period.report(ReportDetail.NONE, null, setOf(ids[1], "otro"))
        assertEquals(ids[1], photo.photos.single().id)
        assertTrue(photo.entries.isEmpty())
        assertFalse(photo.toString().contains("reservado"))
        val text = period.report(ReportDetail.NONE, null, emptySet(), includePediatric = true)
        assertTrue(text.photos.isEmpty())
        assertEquals(0, text.recordCount)
        assertEquals("Detalle reservado", text.entries.single().note)
        assertNull(text.entries.single().answer)
        val full = period.report(ReportDetail.ALL, null, ids.toSet(), includePediatric = true, includeAnswers = true)
        assertTrue(full.entries.single().answer!!.contains("Respuesta privada"))
        assertFalse(full.toString().contains(question.note))
        assertEquals(3, full.photos.size)
        val care = Care(Kind.DIAPER, midnight, detail = "Pis").answered("Respuesta sobre el pañal", now)
        val tomorrow = reportData.record(care).carePeriod(date.plusDays(1), date.plusDays(1), zone)
        val standard = tomorrow.report(ReportDetail.ALL, null, emptySet())
        assertEquals(1, standard.recordCount)
        assertNull(standard.entries.single().answer)
        assertFalse(standard.toString().contains(question.note))
    }

    @Test fun changingTheFirstPhotoPreservesOtherPhotosAndCameraDraft() {
        val idsLeft = ids.drop(1)
        val updated = diary.record(observation.withPhotos(idsLeft))
        assertEquals(setOf(ids.first()), diary.detachedPhotos(updated))
        assertEquals(ids.toSet(), diary.detachedPhotos(empty))
        val draft = Sheet.Entry(observation.kind, edit = observation, captureId = "pendiente").withPhotos(idsLeft)
        val restored = Json.decodeFromString<Sheet.Entry>(Json.encodeToString(draft))
        assertEquals(idsLeft, restored.photoIds)
        assertEquals(ids, restored.edit!!.photoIds)
        assertEquals("pendiente", restored.captureId)
        val legacy = Json.decodeFromString<Care>("""{"kind":"DIAPER","start":1,"detail":"Pis","photoId":"old"}""")
        assertEquals(listOf("old"), legacy.photoIds)
        assertNull(legacy.answer)
    }

    @Test fun encryptedBackupRestoresEachPhotoInOrderAndRollsBackPartialImports() {
        val data = diary.record(question.answered("Llevar el carnet", now))
        val password = "Prueba local 2026".toCharArray()
        val out = ByteArrayOutputStream()
        data.writeBackup(out, password, now) { id -> byteArrayOf(ids.indexOf(id).toByte()) }
        val bytes = out.toByteArray()
        val staged = ids.associateWith { UUID.randomUUID().toString() }
        val restored = readBackup(bytes.inputStream(), password) { id, photo ->
            assertEquals(id, ids[photo.single().toInt()])
            staged.getValue(id)
        }
        assertEquals(3, restored.photoCount)
        assertEquals(data.record(observation.withPhotos(staged.values.toList())), restored.journal)
        val discarded = mutableListOf<String>()
        assertThrows(java.io.EOFException::class.java) {
            StagedBackup.read(bytes.copyOf(bytes.size - 1).inputStream(), password,
                { ids[it.single().toInt()] }, discarded::add)
        }
        assertEquals(ids.take(2), discarded)
    }
}
