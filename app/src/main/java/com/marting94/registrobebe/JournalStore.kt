package com.marting94.registrobebe

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import androidx.core.database.sqlite.transaction
import kotlinx.serialization.json.Json

class JournalStore(context: Context) : SQLiteOpenHelper(context, "diario.db", null, 1) {
    private val json = Json { encodeDefaults = true; ignoreUnknownKeys = true }

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("CREATE TABLE events (id TEXT PRIMARY KEY, data TEXT NOT NULL)")
        db.execSQL("CREATE TABLE settings (id INTEGER PRIMARY KEY, data TEXT NOT NULL)")
        val first = nearest(System.currentTimeMillis()).key
        db.execSQL("INSERT INTO settings VALUES (1, ?)", arrayOf(json.encodeToString(Journal(first))))
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        error("Falta la migración de $oldVersion a $newVersion")
    }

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
        return settings.copy(events = events.sortedByDescending { it.start })
    }

    // Verify even the read-back inside the transaction, before detaching any original photos.
    internal fun replace(before: Journal, restored: Journal) {
        val db = writableDatabase
        db.transaction {
            val current = read()
            check(current.copy(events = emptyList()) == before.copy(events = emptyList()) &&
                current.events.associateBy { it.id } == before.events.associateBy { it.id })
            db.delete("events", null, null)
            write(db, emptyList(), restored)
            check(read() == restored)
        }
    }

    // The timer, plan and corresponding care event change together, even after an interruption.
    fun save(before: Journal, after: Journal) {
        val db = writableDatabase
        db.transaction { write(db, before.events, after) }
    }

    private fun write(db: SQLiteDatabase, previous: List<Care>, after: Journal) {
        require(after.milkError() == null)
        require(after.growthError() == null)
        require(after.sleepError() == null)
        require(after.medicineError() == null)
        require(after.vaccineError() == null)
        require(after.healthError() == null)
        val remaining = previous.associateBy { it.id }.toMutableMap()
        for (event in after.events) {
            if (remaining.remove(event.id) != event) {
                db.execSQL("INSERT OR REPLACE INTO events VALUES (?, ?)",
                    arrayOf(event.id, json.encodeToString(event)))
            }
        }
        remaining.keys.forEach { db.delete("events", "id=?", arrayOf(it)) }
        db.execSQL("UPDATE settings SET data=? WHERE id=1",
            arrayOf(json.encodeToString(after.copy(events = emptyList()))))
    }
}
