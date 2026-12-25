package com.marting94.registrobebe

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import androidx.core.database.sqlite.transaction
import java.io.Closeable
import kotlinx.serialization.json.Json

internal class JournalChanged : IllegalStateException()

// SQLiteOpenHelper implements AutoCloseable only from API 29. Make use {} safe on API 26–28 too.
class JournalStore(context: Context) : SQLiteOpenHelper(context, "diario.db", null, 2), Closeable {
    private val json = Json { encodeDefaults = true; ignoreUnknownKeys = true }
    private var loaded: Journal? = null
    private var revision = 0L

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("CREATE TABLE events (id TEXT PRIMARY KEY, data TEXT NOT NULL)")
        db.execSQL("CREATE TABLE settings (id INTEGER PRIMARY KEY, data TEXT NOT NULL)")
        createAgenda(db)
        val first = nearest(System.currentTimeMillis()).key
        db.execSQL("INSERT INTO settings VALUES (1, ?)", arrayOf(json.encodeToString(Journal(first))))
        // Only a newly created database gets this local flag. Old empty diaries are already set up.
        db.execSQL("INSERT INTO settings VALUES (2, 'welcome')")
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        check(oldVersion == 1 && newVersion == 2)
        createAgenda(db)
    }

    private fun createAgenda(db: SQLiteDatabase) {
        db.execSQL("CREATE TABLE appointments (id TEXT PRIMARY KEY, data TEXT NOT NULL)")
    }

    internal fun needsWelcome(): Boolean = readableDatabase.rawQuery(
        "SELECT 1 FROM settings WHERE id=2 AND data='welcome'", null
    ).use { it.moveToFirst() }

    // Local metadata only. Existing databases start at zero and backups never copy this row.
    private fun SQLiteDatabase.revision() =
        rawQuery("SELECT data FROM settings WHERE id=3", null).use { if (it.moveToFirst()) it.getLong(0) else 0L }

    @Synchronized
    fun read(): Journal {
        val db = readableDatabase
        val (data, version) = db.transaction(exclusive = false) { readJournal(db) to db.revision() }
        loaded = data
        revision = version
        return data
    }

    private fun readJournal(db: SQLiteDatabase): Journal {
        val settings = db.rawQuery("SELECT data FROM settings WHERE id=1", null).use {
            check(it.moveToFirst())
            json.decodeFromString<Journal>(it.getString(0))
        }
        val events = db.rawQuery("SELECT data FROM events", null).use { rows ->
            buildList {
                while (rows.moveToNext()) add(json.decodeFromString<Care>(rows.getString(0)))
            }
        }
        val appointments = db.rawQuery("SELECT data FROM appointments ORDER BY rowid", null).use { rows ->
            buildList {
                while (rows.moveToNext()) add(json.decodeFromString<Appointment>(rows.getString(0)))
            }
        }
        return settings.copy(events = events.sortedByDescending { it.start }, appointments = appointments)
    }

    // Compare and advance the revision in the same transaction as the edits. A second editor
    // must reload before it can write. A rollback leaves the current snapshot usable.
    @Synchronized
    private fun commit(before: Journal, after: Journal, change: (SQLiteDatabase) -> Unit) {
        val db = writableDatabase
        db.transaction {
            if (loaded != before || db.revision() != revision) throw JournalChanged()
            change(db)
            db.execSQL("INSERT OR REPLACE INTO settings VALUES (3, ?)", arrayOf(revision + 1))
        }
        loaded = after
        revision++
    }

    // Verify even the read-back inside the transaction, before detaching any original photos.
    internal fun replace(before: Journal, restored: Journal) {
        commit(before, restored) { db ->
            val current = readJournal(db)
            if (current.copy(events = emptyList()) != before.copy(events = emptyList()) ||
                current.events.associateBy { it.id } != before.events.associateBy { it.id }) throw JournalChanged()
            db.delete("events", null, null)
            db.delete("appointments", null, null)
            write(db, emptyList(), emptyList(), restored)
            check(readJournal(db) == restored)
            db.delete("settings", "id=2", null)
        }
    }

    // The timer, plan and corresponding care event change together, even after an interruption.
    fun save(before: Journal, after: Journal, finishWelcome: Boolean = false) {
        commit(before, after) { db ->
            write(db, before.events, before.appointments, after)
            if (finishWelcome) db.delete("settings", "id=2", null)
        }
    }

    private fun write(db: SQLiteDatabase, previous: List<Care>, visits: List<Appointment>, after: Journal) {
        require(after.milkError() == null)
        require(after.growthError() == null)
        require(after.sleepError() == null)
        require(after.medicineError() == null)
        require(after.vaccineError() == null)
        require(after.healthError() == null)
        require(after.agendaError() == null)
        if (visits != after.appointments) {
            val old = visits.associateBy { it.id }.toMutableMap()
            for (visit in after.appointments) {
                val prior = old.remove(visit.id)
                if (prior == null) db.execSQL("INSERT INTO appointments VALUES (?, ?)",
                    arrayOf(visit.id, json.encodeToString(visit)))
                else if (prior != visit) db.execSQL("UPDATE appointments SET data=? WHERE id=?",
                    arrayOf(json.encodeToString(visit), visit.id))
            }
            old.keys.forEach { db.delete("appointments", "id=?", arrayOf(it)) }
        }
        if (previous !== after.events) {
            val remaining = previous.associateByTo(mutableMapOf()) { it.id }
            for (event in after.events) {
                if (remaining.remove(event.id) != event) {
                    db.execSQL("INSERT OR REPLACE INTO events VALUES (?, ?)",
                        arrayOf(event.id, json.encodeToString(event)))
                }
            }
            remaining.keys.forEach { db.delete("events", "id=?", arrayOf(it)) }
        }
        db.execSQL("UPDATE settings SET data=? WHERE id=1",
            arrayOf(json.encodeToString(after.copy(events = emptyList(), appointments = emptyList()))))
    }
}
