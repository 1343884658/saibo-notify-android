package com.saiboxian.notify

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

data class QueueItem(
    val id: Long,
    val amount: Double,
    val rawText: String,
    val receivedAt: Long,
    val attempts: Int,
    val lastError: String?,
    val status: String // PENDING / SENT / FAILED
)

class QueueDb(ctx: Context) : SQLiteOpenHelper(ctx, "saibo_queue.db", null, 1) {

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE notifications (
              id INTEGER PRIMARY KEY AUTOINCREMENT,
              amount REAL NOT NULL,
              raw_text TEXT NOT NULL,
              received_at INTEGER NOT NULL,
              attempts INTEGER NOT NULL DEFAULT 0,
              last_error TEXT,
              status TEXT NOT NULL DEFAULT 'PENDING',
              dedupe_key TEXT NOT NULL UNIQUE
            )
            """.trimIndent()
        )
        db.execSQL("CREATE INDEX idx_status ON notifications(status)")
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {}

    fun enqueue(amount: Double, rawText: String, receivedAt: Long, dedupeKey: String): Long {
        val cv = ContentValues().apply {
            put("amount", amount)
            put("raw_text", rawText)
            put("received_at", receivedAt)
            put("dedupe_key", dedupeKey)
            put("status", "PENDING")
        }
        return try {
            writableDatabase.insertOrThrow("notifications", null, cv)
        } catch (_: Exception) {
            -1L // duplicate
        }
    }

    fun pendingItems(limit: Int = 20): List<QueueItem> {
        val list = mutableListOf<QueueItem>()
        readableDatabase.rawQuery(
            "SELECT id,amount,raw_text,received_at,attempts,last_error,status FROM notifications WHERE status IN ('PENDING','FAILED') ORDER BY id ASC LIMIT ?",
            arrayOf(limit.toString())
        ).use { c ->
            while (c.moveToNext()) {
                list += QueueItem(
                    c.getLong(0), c.getDouble(1), c.getString(2), c.getLong(3),
                    c.getInt(4), c.getString(5), c.getString(6)
                )
            }
        }
        return list
    }

    fun recent(limit: Int = 50): List<QueueItem> {
        val list = mutableListOf<QueueItem>()
        readableDatabase.rawQuery(
            "SELECT id,amount,raw_text,received_at,attempts,last_error,status FROM notifications ORDER BY id DESC LIMIT ?",
            arrayOf(limit.toString())
        ).use { c ->
            while (c.moveToNext()) {
                list += QueueItem(
                    c.getLong(0), c.getDouble(1), c.getString(2), c.getLong(3),
                    c.getInt(4), c.getString(5), c.getString(6)
                )
            }
        }
        return list
    }

    fun markSent(id: Long) {
        writableDatabase.execSQL(
            "UPDATE notifications SET status='SENT', last_error=NULL WHERE id=?",
            arrayOf<Any>(id)
        )
    }

    fun markFailed(id: Long, error: String) {
        writableDatabase.execSQL(
            "UPDATE notifications SET status='FAILED', attempts=attempts+1, last_error=? WHERE id=?",
            arrayOf<Any>(error, id)
        )
    }

    fun bumpAttempt(id: Long, error: String) {
        writableDatabase.execSQL(
            "UPDATE notifications SET attempts=attempts+1, last_error=? WHERE id=?",
            arrayOf<Any>(error, id)
        )
    }
}
