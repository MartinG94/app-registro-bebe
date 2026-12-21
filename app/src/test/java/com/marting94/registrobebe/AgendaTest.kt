package com.marting94.registrobebe

import java.io.ByteArrayOutputStream
import java.time.LocalDate
import java.time.ZoneId
import java.util.UUID
import org.junit.Assert.*
import org.junit.Test

class AgendaTest {
    private val zone = ZoneId.of("America/Argentina/Buenos_Aires")
    private val date = LocalDate.of(2026, 12, 31).toEpochDay()
    private val midnight = LocalAlert(date + 1, 0).at(zone)
    private val doctor = Professional("Ejemplo", "Pediatría", "Consultorio", "123")
    private val question = Care(Kind.QUESTION, midnight - MINUTE, note = "Pregunta", consult = true)
    private val observation = Care(Kind.OBSERVATION, midnight - 2 * MINUTE, note = "Nota", consult = true)
    private val visit = Appointment("Control", date + 1, 5, professional = doctor, place = doctor.place,
        alert = LocalAlert(date, 1439), linkedIds = listOf(question.id, observation.id))
    private val data = Journal(180002, events = listOf(question, observation), professionals = listOf(doctor))
        .withAppointment(visit)

    @Test fun oldJournalAndHiddenAgendaPreserveHistoryWithoutChangingCarePlan() {
        val hidden = data.withFeatures(Features(setOf(Feature.AGENDA)))
        assertTrue(Feature.AGENDA in Journal(180002).features)
        assertFalse(Feature.AGENDA in hidden.features)
        assertTrue(AGENDA_HISTORY in hidden.historyFilters)
        assertTrue(AGENDA_HISTORY in hidden.copy(appointments = emptyList()).historyFilters)
        assertEquals(Journal(180002).plan(), hidden.plan())
        assertTrue(hidden.accepts(QuickRequest(Shortcut.APPOINTMENT, visit.token)))
        assertEquals(visit, hidden.appointmentForNotice(visit.token))
        assertNull(hidden.appointmentForNotice(null))
    }

    @Test fun contactChangesDoNotRewriteVisits() {
        val changed = data.copy(professionals = listOf(doctor.copy(place = "Nuevo lugar")))
        val removed = changed.copy(professionals = emptyList())
        assertEquals(doctor, removed.appointments.single().professional)
        assertNull(removed.agendaError())
        assertNotNull(data.copy(professionals = listOf(doctor, doctor)).agendaError())
        assertNotNull(data.copy(professionals = listOf(doctor.copy(name = " "))).agendaError())
    }

    @Test fun answeringLeavesBothLinksAndDeletingOnlyUnlinksThatRecord() {
        val answered = data.updateConsultation(question.answered("Respuesta", midnight)).withoutRemovedLinks(data)
        assertEquals(visit, answered.appointments.single())
        assertEquals(listOf(observation), answered.consultations(true))
        assertEquals("Respuesta", answered.consultations(false).single().answer?.text)
        val deleted = answered.copy(events = answered.events - observation).withoutRemovedLinks(answered)
        assertEquals(listOf(question.id), deleted.appointments.single().linkedIds)
        assertNull(deleted.agendaError())
        assertEquals(answered.events, answered.copy(appointments = emptyList()).events)
        assertNotNull(data.withAppointment(visit.copy(linkedIds = listOf("missing"))).agendaError())
        assertNotNull(data.withAppointment(visit.copy(linkedIds = listOf(question.id, question.id))).agendaError())
    }

    @Test fun beforeMidnightAlertAndAfterMidnightAppointmentAreLocal() {
        assertEquals(midnight - MINUTE, visit.alert!!.at(zone))
        assertEquals(midnight + 5 * MINUTE, visit.time.at(zone))
        assertNull(visit.schedulingError(midnight - 2 * MINUTE, zone = zone))
        assertNotNull(visit.schedulingError(midnight, zone = zone))
        assertNull(visit.copy(note = "Otro dato").schedulingError(midnight, visit, zone))
        assertNotNull(visit.copy(minute = 8).schedulingError(midnight, visit, zone))
        assertNotNull(visit.copy(alert = LocalAlert(date + 1, 6)).error())
        assertNull(visit.copy(alert = visit.time).error())
        assertNotNull(visit.finish(true).schedulingError(midnight, zone = zone))
        assertNull(visit.finish(true).schedulingError(midnight + 5 * MINUTE, zone = zone))
        assertNotNull(visit.copy(title = " ").error())
        assertNotNull(visit.copy(minute = 1440).error())
    }

    @Test fun noticesFireOnceIncludingConcurrentAppointmentsWithoutReplayingRestores() {
        val other = visit.copy(id = uuid(), title = "Segundo")
        val list = listOf(visit, other)
        val initial = list.appointmentQueue(midnight - 2 * MINUTE, emptySet(), emptySet(), zone)
        assertEquals(midnight - MINUTE, initial.next)
        assertEquals(2, initial.armed.size)
        val late = list.appointmentQueue(midnight, initial.armed, emptySet(), zone)
        assertEquals(list, late.due)
        assertTrue(list.appointmentQueue(midnight, initial.armed, late.delivered, zone).due.isEmpty())
        assertTrue(list.appointmentQueue(midnight, emptySet(), emptySet(), zone).due.isEmpty())
        assertNull(late.next)
    }

    @Test fun reschedulingCancellingAndCompletingInvalidateOldNotices() {
        val later = visit.copy(minute = 9, alert = LocalAlert(date + 1, 4))
        val changed = data.withAppointment(later)
        assertEquals(1, changed.appointments.size)
        assertNull(changed.appointmentForNotice(visit.token))
        val newQueue = changed.appointments.appointmentQueue(midnight, setOf(visit.token), emptySet(), zone)
        assertEquals(setOf(later.token), newQueue.armed)
        assertTrue(newQueue.due.isEmpty())
        for (end in listOf(visit.finish(true), visit.finish(false))) {
            assertNull(end.alert)
            assertNull(data.withAppointment(end).appointmentForNotice(visit.token))
            val empty = listOf(end).appointmentQueue(midnight, setOf(visit.token), setOf(visit.token), zone)
            assertTrue(empty.delivered.isEmpty() && empty.due.isEmpty() && empty.armed.isEmpty())
        }
    }

    private fun uuid() = UUID.randomUUID().toString()
    private val order = VisitFiles("Preparación", listOf(uuid(), uuid()), listOf(MedicalPdf(uuid(), "Orden.pdf")))
    private val result = VisitFiles("Indicaciones", listOf(uuid()), listOf(MedicalPdf(uuid(), "Resultado.pdf")))
    private val study = visit.copy(type = AppointmentType.STUDY, order = order, result = result)
    private val diary = data.withAppointment(study).withFeatures(Features(setOf(Feature.AGENDA)))
    private val password = "Prueba345".toCharArray()

    private fun backup(): ByteArray {
        val output = ByteArrayOutputStream()
        diary.writeBackup(output, password, midnight) { id ->
            if (id in study.photos) id.encodeToByteArray() else "%PDF-$id".encodeToByteArray()
        }
        return output.toByteArray()
    }

    @Test fun encryptedBackupPreservesSectionsAndRemapsPrivateAttachments() {
        val bytes = backup()
        assertFalse(bytes.toString(Charsets.ISO_8859_1).contains("Orden.pdf"))
        val remap = diary.attachmentIds().associateWith { uuid() }
        val restored = readBackup(bytes.inputStream(), password) { id, content ->
            assertEquals(id !in study.photos, content.isPdf())
            assertTrue(content.decodeToString().endsWith(id))
            remap.getValue(id)
        }
        val saved = restored.journal.appointments.single()
        assertEquals(3, restored.photoCount)
        assertEquals("Indicaciones", saved.result.note)
        assertEquals(study.photos.map(remap::getValue), saved.photos)
        assertEquals(study.documents.map { it.copy(id = remap.getValue(it.id)) }, saved.documents)
        assertEquals(diary, restored.journal.withAppointment(saved.copy(order = order, result = result)))
        assertEquals(remap.values.toSet(), restored.journal.attachmentIds())
    }

    @Test fun rejectsWrongOrSharedFilesAndCleansUpIncompleteRestores() {
        assertNotNull(diary.withAppointment(study.copy(result = order)).agendaError())
        assertNotNull(diary.withAppointment(study.copy(order = VisitFiles(photoIds = listOf("../x")))).agendaError())
        assertThrows(IllegalArgumentException::class.java) {
            diary.writeBackup(ByteArrayOutputStream(), password, midnight) { "imagen".encodeToByteArray() }
        }
        val staged = mutableListOf<String>()
        val bytes = backup()
        assertThrows(java.io.EOFException::class.java) {
            StagedBackup.read(bytes.copyOf(bytes.size - 1).inputStream(), password,
                { uuid().also(staged::add) }, { staged.remove(it) })
        }
        assertTrue(staged.isEmpty())
    }
}
