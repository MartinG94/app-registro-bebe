package com.marting94.registrobebe

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import androidx.core.database.sqlite.transaction
import kotlinx.serialization.json.Json

class JournalStore(context: Context) : SQLiteOpenHelper(context, "diario.db", null, 2) {
    private val json = Json { encodeDefaults = true; ignoreUnknownKeys = true }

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

    fun read(): Journal {
        val db = readableDatabase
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

    // Verify even the read-back inside the transaction, before detaching any original photos.
    internal fun replace(before: Journal, restored: Journal) {
        val db = writableDatabase
        db.transaction {
            val current = read()
            check(current.copy(events = emptyList()) == before.copy(events = emptyList()) &&
                current.events.associateBy { it.id } == before.events.associateBy { it.id })
            db.delete("events", null, null)
            db.delete("appointments", null, null)
            write(db, emptyList(), emptyList(), restored)
            check(read() == restored)
            db.delete("settings", "id=2", null)
        }
    }

    // The timer, plan and corresponding care event change together, even after an interruption.
    fun save(before: Journal, after: Journal, finishWelcome: Boolean = false) {
        val db = writableDatabase
        db.transaction {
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
