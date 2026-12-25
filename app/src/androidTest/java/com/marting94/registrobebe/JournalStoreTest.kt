package com.marting94.registrobebe

import android.content.Context
import android.content.ContextWrapper
import android.database.DatabaseErrorHandler
import android.database.sqlite.SQLiteDatabase
import android.graphics.Bitmap
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.io.ByteArrayOutputStream
import java.io.File
import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith

// Each test owns its database, reports and attachments. Never open the device's journal.
@RunWith(AndroidJUnit4::class)
class JournalStoreTest {
    private val app = InstrumentationRegistry.getInstrumentation().targetContext
    @get:Rule val folder = TemporaryFolder(app.cacheDir)
    private val context = object : ContextWrapper(app) {
        override fun getCacheDir() = folder.root
        override fun getNoBackupFilesDir() = folder.root
        override fun getDatabasePath(name: String) = File(folder.root, name)
        override fun openOrCreateDatabase(name: String, mode: Int, factory: SQLiteDatabase.CursorFactory?,
                                          errorHandler: DatabaseErrorHandler?): SQLiteDatabase =
            app.openOrCreateDatabase(getDatabasePath(name).absolutePath, Context.MODE_PRIVATE, factory, errorHandler)
    }
    private val day = LocalDate.of(2026, 1, 2)
    private val at = day.midnight(ZoneId.systemDefault()) + 8 * 60 * MINUTE
    private val diaper = Care(Kind.DIAPER, at, detail = "Pis", note = "Prueba")

    @Test fun backgroundReadClosesTheDatabaseAndAllowsAnotherReader() {
        lateinit var connection: SQLiteDatabase
        val first = JournalStore(context).use { store ->
            connection = store.readableDatabase
            store.read()
        }
        assertFalse(connection.isOpen)
        assertEquals(first, JournalStore(context).use { it.read() })
    }

    @Test fun freshInstallPersistsBothTimersAndCompletesWelcomeOnlyOnce() {
        val data = JournalStore(context).use { db ->
            val original = db.read()
            assertTrue(db.needsWelcome())
            val next = original.copy(timer = NursingTimer(at, "Izquierdo")).startSleep(at, NAP)
            db.save(original, next, finishWelcome = true)
            next
        }
        JournalStore(context).use { db ->
            val loaded = db.read()
            assertFalse(db.needsWelcome())
            assertEquals(data, loaded)
            val timer = requireNotNull(loaded.timer)
            val feed = timer.pause(at + MINUTE).resume(at + 2 * MINUTE).finish(at + 4 * MINUTE)
            db.save(loaded, loaded.record(feed, closeTimer = true).finishSleep(at + 5 * MINUTE))
        }
        JournalStore(context).use { db ->
            val actual = db.read()
            assertNull(actual.timer)
            assertNull(actual.sleep)
            assertEquals(2, actual.events.size)
            assertEquals(3 * MINUTE, actual.lastBreast?.duration)
            assertEquals(5 * MINUTE, actual.events.sleepSummary(day, day).total)
        }
    }

    @Test fun schemaOnePreservesAnOldDiaryAndAcceptsTheFirstAppointment() {
        context.openOrCreateDatabase("diario.db", Context.MODE_PRIVATE, null, null).use { db ->
            db.execSQL("CREATE TABLE settings (id INTEGER PRIMARY KEY, data TEXT NOT NULL)")
            db.execSQL("CREATE TABLE events (id TEXT PRIMARY KEY, data TEXT NOT NULL)")
            db.execSQL("INSERT INTO settings VALUES (1, ?)", arrayOf("""{"firstSlot":180002,"profile":{"name":"Prueba"}}"""))
            val event = """{"id":"${diaper.id}","kind":"DIAPER","start":$at,"detail":"Pis","note":"Prueba"}"""
            db.execSQL("INSERT INTO events VALUES (?, ?)", arrayOf(diaper.id, event))
            db.version = 1
        }
        val appointment = Appointment("Control", day.toEpochDay(), 600, linkedIds = listOf(diaper.id))
        JournalStore(context).use { db ->
            val data = db.read()
            assertFalse(db.needsWelcome())
            assertEquals("Prueba", data.profile.name)
            assertEquals(listOf(diaper), data.events)
            db.save(data, data.withAppointment(appointment))
        }
        JournalStore(context).use { db ->
            assertEquals(listOf(appointment), db.read().appointments)
        }
    }

    @Test fun milkAndBottleAreSavedAsOneOperationIncludingCorrectionsAndDeletion() {
        val pump = Care(Kind.PUMP, at, detail = "Ambos", ml = 120, milkStorage = MilkStorage(MilkPlace.FRIDGE))
        fun bottle(ml: Int) = Care(Kind.BOTTLE, at + MINUTE, detail = "Materna", ml = ml,
            milkUsed = mapOf(pump.id to ml), id = "bottle")
        JournalStore(context).use { db ->
            val initial = db.read()
            db.save(initial, initial.record(pump).record(bottle(80)))
            val saved = db.read()
            assertEquals(40L, saved.milkBank().total)
            assertThrows(IllegalArgumentException::class.java) { db.save(saved, saved.record(bottle(121))) }
            assertEquals(saved, db.read())
            db.save(saved, saved.record(bottle(70)))
        }
        JournalStore(context).use { db ->
            val corrected = db.read()
            assertEquals(50L, corrected.milkBank().total)
            assertEquals(70L, corrected.statistics(day, 7).current.totals.drunkMl)
            db.save(corrected, corrected.copy(events = corrected.events - bottle(70)))
            assertEquals(120L, db.read().milkBank().total)
        }
    }

    @Test fun hiddenSectionsKeepHealthLinksQuestionsAndAgendaAfterReopening() {
        val date = day.toEpochDay()
        val visit = Appointment("Control", date, 600, linkedIds = listOf(diaper.id))
        val control = GrowthCheck(date, grams = 3250)
        val treatment = Treatment("Ejemplo", "Suplemento", "Prueba", date, listOf(480),
            everyHours = 8, fromActual = true)
        val dose = Care(Kind.MEDICINE, at + MINUTE, detail = treatment.type,
            dose = DoseSlot(treatment, at).snapshot(treatment.dose, skipped = false))
        val reading = Care(Kind.HEALTH, at + 2 * MINUTE, health = HealthReading(3725, "Axila", linkedId = dose.id))
        val vaccine = Care(Kind.VACCINE, day.midnight(ZoneId.systemDefault()), vaccine = Vaccination("Ejemplo", date))
        JournalStore(context).use { db ->
            val initial = db.read()
            val data = initial.copy(growth = listOf(control), treatments = listOf(treatment))
                .record(diaper.answered("Respuesta de prueba", at + MINUTE))
                .recordDose(dose).record(reading).recordVaccine(vaccine, null).withAppointment(visit)
                .withFeatures(Features(Feature.entries.toSet()))
            db.save(initial, data)
        }
        JournalStore(context).use { db ->
            val data = db.read()
            assertTrue(data.features.actions.isEmpty())
            assertEquals(at + 481 * MINUTE, data.medicationWindows(at + 3 * MINUTE).single().next?.at)
            assertEquals(listOf(reading), data.linkedReadings(dose.id))
            assertEquals(listOf(control), data.growth)
            assertEquals(vaccine, data.events.single { it.kind == Kind.VACCINE })
            val index = DiarySearch(data)
            assertEquals(1, index.find(DiaryQuery(consultation = ConsultationFilter.ANSWERED)).count)
            assertEquals(listOf(visit), index.find(DiaryQuery(type = AGENDA_HISTORY)).visits)
            val unlinked = data.removeHealthTarget(dose)
            val updated = unlinked.copy(events = unlinked.events.filterNot { it.id == diaper.id })
                .withoutRemovedLinks(data)
            db.save(data, updated)
            val saved = db.read()
            assertTrue(saved.appointments.single().linkedIds.isEmpty())
            assertNull(saved.events.single { it.kind == Kind.HEALTH }.health?.linkedId)
        }
    }

    @Test fun interruptedRestoreRollsBackEvenAfterInsertingReplacementRows() {
        JournalStore(context).use { db ->
            val initial = db.read()
            val original = initial.record(diaper)
            db.save(initial, original)
            db.writableDatabase.execSQL("""CREATE TRIGGER fail_write BEFORE UPDATE ON settings
                WHEN OLD.id = 1 BEGIN SELECT RAISE(ABORT, 'test failure'); END""")
            val replacement = initial.record(diaper.copy(id = "new"))
            assertTrue(runCatching { db.replace(original, replacement) }.isFailure)
            assertEquals(original, db.read())
            assertTrue(db.needsWelcome())
            db.writableDatabase.execSQL("DROP TRIGGER fail_write")
            db.replace(original, replacement)
            assertEquals(replacement, db.read())
            assertFalse(db.needsWelcome())
        }
    }

    @Test fun outdatedEditorCannotOverwriteAChangeFromAnotherInstance() {
        JournalStore(context).use { first ->
            JournalStore(context).use { second ->
                val before = first.read()
                val stale = second.read()
                val latest = before.copy(profile = before.profile.copy(name = "Prueba")).record(diaper)
                first.save(before, latest, finishWelcome = true)
                val edit = stale.copy(timer = NursingTimer(at, "Derecho"))
                assertThrows(JournalChanged::class.java) { second.save(stale, edit) }
                assertThrows(JournalChanged::class.java) { second.replace(stale, edit) }
                assertEquals(latest, second.read())
                second.save(latest, latest.copy(timer = edit.timer))
                assertEquals(latest.copy(timer = edit.timer), first.read())
            }
        }
    }

    @Test fun restoreInvalidatesOpenDraftsEvenIfTheSameDiaryIsImportedAgain() {
        JournalStore(context).use { first ->
            JournalStore(context).use { second ->
                val original = first.read()
                val stale = second.read()
                first.replace(original, original)
                assertThrows(JournalChanged::class.java) { second.save(stale, stale.record(diaper)) }
                assertEquals(original, second.read())
                assertFalse(second.needsWelcome())
            }
        }
    }

    @Test fun rejectedChangesCannotLoseACommittedRecordOrItsAttachment() {
        val photos = PhotoStore(context)
        val image = Bitmap.createBitmap(40, 30, Bitmap.Config.ARGB_8888)
        val bytes = ByteArrayOutputStream()
        assertTrue(image.compress(Bitmap.CompressFormat.JPEG, 80, bytes))
        image.recycle()
        val photo = photos.stageAttachment(bytes.toByteArray())
        JournalStore(context).use { db ->
            val before = db.read()
            val data = before.record(diaper.copy(photoId = photo))
            db.save(before, data)
            val archive = ByteArrayOutputStream()
            val password = "Contraseña de prueba".toCharArray()
            data.writeBackup(archive, password, at + MINUTE, photos::backupBytes)
            val pending = StagedBackup.read(archive.toByteArray().inputStream(), password,
                { photos.stageAttachment(it) }, photos::discardPhoto)
            val staged = pending.content.journal.photoIds().single()
            val updated = data.record(diaper.copy(photoId = photo, note = "Corregido"))
            db.save(data, updated)
            assertThrows(JournalChanged::class.java) { pending.commit { db.replace(data, it) } }
            assertEquals(updated, db.read())
            assertArrayEquals(bytes.toByteArray(), photos.backupBytes(photo))
            assertTrue(runCatching { photos.backupBytes(staged) }.isFailure)
        }
    }

    @Test fun realPhotoAndMultiPageReportSurviveRestoreWithFreshFileIds() {
        val photos = PhotoStore(context)
        val image = Bitmap.createBitmap(64, 48, Bitmap.Config.ARGB_8888)
        val bytes = ByteArrayOutputStream().also { assertTrue(image.compress(Bitmap.CompressFormat.JPEG, 85, it)) }
        image.recycle()
        val photoId = photos.stageAttachment(bytes.toByteArray())
        val care = diaper.copy(photoId = photoId, note = "Observación de prueba. ".repeat(300))
        val data = Journal(180002, events = listOf(care))
        val report = data.carePeriod(day, day).report(ReportDetail.ALL, null, setOf(photoId))
        val reports = ReportFiles(context)
        val (id, pages) = reports.generate(report, photos)
        assertTrue(pages > 1)
        reports.page(id, pages - 1).recycle()
        val pdf = photos.stageAttachment(File(context.cacheDir, "reports/$id.pdf").readBytes())
        val order = VisitFiles(pdfs = listOf(MedicalPdf(pdf, "informe.pdf")))
        val visit = Appointment("Estudio", day.toEpochDay(), 600, type = AppointmentType.STUDY, order = order)
        val original = data.withAppointment(visit)
        val archive = ByteArrayOutputStream()
        val password = "Prueba de integración".toCharArray()
        original.writeBackup(archive, password, at + MINUTE, photos::backupBytes)
        val staged = StagedBackup.read(archive.toByteArray().inputStream(), password,
            { photos.stageAttachment(it) }, photos::discardPhoto)
        val draftPhoto = photos.stageAttachment(bytes.toByteArray())
        JournalStore(context).use { db ->
            val before = db.read()
            db.save(before, original)
            staged.commit { db.replace(original, it) }
            val restored = db.read()
            photos.discardDetached(original, restored)
            assertArrayEquals(bytes.toByteArray(), photos.backupBytes(draftPhoto))
            assertTrue(runCatching { photos.backupBytes(photoId) }.isFailure)
            assertTrue(runCatching { photos.backupBytes(pdf) }.isFailure)
            photos.recover(restored, Sheet.Entry(Kind.DIAPER, photoId = draftPhoto))
            assertArrayEquals(bytes.toByteArray(), photos.backupBytes(draftPhoto))
            assertTrue(original.attachmentIds().intersect(restored.attachmentIds()).isEmpty())
            val newPhoto = requireNotNull(restored.events.single().photoId)
            assertArrayEquals(bytes.toByteArray(), photos.backupBytes(newPhoto))
            val newPdf = restored.appointments.single().documents.single().id
            val (page, count) = photos.pdfPage(newPdf, 0)
            page.recycle()
            assertEquals(pages, count)
        }
    }
}
