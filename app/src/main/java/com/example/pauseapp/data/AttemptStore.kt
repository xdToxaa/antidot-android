package com.example.pauseapp.data

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import java.util.Calendar
import java.util.concurrent.Executors

data class TodayStats(
    val totalAttempts: Int,
    val cancelledCount: Int,
)

private class AttemptDbHelper(context: Context) : SQLiteOpenHelper(
    context.applicationContext,
    DB_NAME,
    null,
    DB_VERSION,
) {
    override fun onConfigure(db: SQLiteDatabase) {
        super.onConfigure(db)
        db.enableWriteAheadLogging()
    }

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE $TABLE_ATTEMPTS (
                $COL_ID INTEGER PRIMARY KEY AUTOINCREMENT,
                $COL_PACKAGE_NAME TEXT NOT NULL,
                $COL_TIMESTAMP INTEGER NOT NULL,
                $COL_USER_CANCELLED INTEGER NOT NULL DEFAULT 0
            )
            """.trimIndent()
        )
        db.execSQL(
            "CREATE INDEX idx_attempts_pkg_time ON $TABLE_ATTEMPTS($COL_PACKAGE_NAME, $COL_TIMESTAMP)"
        )
        db.execSQL(
            "CREATE INDEX idx_attempts_time ON $TABLE_ATTEMPTS($COL_TIMESTAMP)"
        )
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        // Initial schema version
    }

    companion object {
        const val DB_NAME = "pause_attempts.db"
        const val DB_VERSION = 1
        const val TABLE_ATTEMPTS = "attempts"
        const val COL_ID = "id"
        const val COL_PACKAGE_NAME = "package_name"
        const val COL_TIMESTAMP = "timestamp"
        const val COL_USER_CANCELLED = "user_cancelled"
    }
}

/**
 * Persists interception attempts in SQLite and provides 24-hour and daily counts.
 */
class AttemptStore private constructor(context: Context) {

    private val dbHelper = AttemptDbHelper(context)
    private val writeExecutor = Executors.newSingleThreadExecutor()

    fun recordAttempt(packageName: String, timestamp: Long = System.currentTimeMillis()): Long {
        val values = ContentValues().apply {
            put(AttemptDbHelper.COL_PACKAGE_NAME, packageName)
            put(AttemptDbHelper.COL_TIMESTAMP, timestamp)
            put(AttemptDbHelper.COL_USER_CANCELLED, 0)
        }
        return dbHelper.writableDatabase.insert(AttemptDbHelper.TABLE_ATTEMPTS, null, values)
    }

    fun recordAttemptAsync(
        packageName: String,
        timestamp: Long = System.currentTimeMillis(),
        onRecorded: (Long) -> Unit,
    ) {
        writeExecutor.execute {
            val id = recordAttempt(packageName, timestamp)
            onRecorded(id)
        }
    }

    fun markAttemptCancelled(attemptId: Long) {
        if (attemptId <= 0L) return
        val values = ContentValues().apply {
            put(AttemptDbHelper.COL_USER_CANCELLED, 1)
        }
        dbHelper.writableDatabase.update(
            AttemptDbHelper.TABLE_ATTEMPTS,
            values,
            "${AttemptDbHelper.COL_ID} = ?",
            arrayOf(attemptId.toString())
        )
    }

    fun markAttemptCancelledAsync(attemptId: Long) {
        if (attemptId <= 0L) return
        writeExecutor.execute {
            markAttemptCancelled(attemptId)
        }
    }

    fun countAttemptsLast24Hours(
        packageName: String,
        nowMs: Long = System.currentTimeMillis(),
    ): Int {
        val since = nowMs - DAY_MS
        val query = """
            SELECT COUNT(*) FROM ${AttemptDbHelper.TABLE_ATTEMPTS}
            WHERE ${AttemptDbHelper.COL_PACKAGE_NAME} = ? AND ${AttemptDbHelper.COL_TIMESTAMP} > ?
        """.trimIndent()

        return dbHelper.readableDatabase
            .rawQuery(query, arrayOf(packageName, since.toString()))
            .use { cursor ->
                if (cursor.moveToFirst()) cursor.getInt(0) else 0
            }
    }

    fun getTodayStats(): TodayStats {
        val startOfDay = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        val query = """
            SELECT COUNT(*), COALESCE(SUM(${AttemptDbHelper.COL_USER_CANCELLED}), 0)
            FROM ${AttemptDbHelper.TABLE_ATTEMPTS}
            WHERE ${AttemptDbHelper.COL_TIMESTAMP} >= ?
        """.trimIndent()

        return dbHelper.readableDatabase
            .rawQuery(query, arrayOf(startOfDay.toString()))
            .use { cursor ->
                if (cursor.moveToFirst()) {
                    TodayStats(
                        totalAttempts = cursor.getInt(0),
                        cancelledCount = cursor.getInt(1),
                    )
                } else {
                    TodayStats(totalAttempts = 0, cancelledCount = 0)
                }
            }
    }

    fun getAllAttempts(): List<AttemptRecord> {
        val query = """
            SELECT ${AttemptDbHelper.COL_PACKAGE_NAME}, ${AttemptDbHelper.COL_TIMESTAMP}, ${AttemptDbHelper.COL_USER_CANCELLED}
            FROM ${AttemptDbHelper.TABLE_ATTEMPTS}
            ORDER BY ${AttemptDbHelper.COL_TIMESTAMP} ASC
        """.trimIndent()

        val result = ArrayList<AttemptRecord>()
        dbHelper.readableDatabase
            .rawQuery(query, null)
            .use { cursor ->
                while (cursor.moveToNext()) {
                    result.add(
                        AttemptRecord(
                            packageName = cursor.getString(0),
                            timestampMs = cursor.getLong(1),
                            userCancelled = cursor.getInt(2) != 0,
                        )
                    )
                }
            }
        return result
    }

    fun getCurrentStreakDays(nowMs: Long = System.currentTimeMillis()): Int {
        val query = """
            SELECT ${AttemptDbHelper.COL_TIMESTAMP}
            FROM ${AttemptDbHelper.TABLE_ATTEMPTS}
            WHERE ${AttemptDbHelper.COL_USER_CANCELLED} = 1
        """.trimIndent()

        val timestamps = ArrayList<Long>()
        dbHelper.readableDatabase
            .rawQuery(query, null)
            .use { cursor ->
                while (cursor.moveToNext()) {
                    timestamps.add(cursor.getLong(0))
                }
            }
        return computeCurrentStreakDays(timestamps, nowMs)
    }

    fun getPeakAutopilotHours(nowMs: Long = System.currentTimeMillis()): Set<Int> {
        val since = nowMs - 8L * DAY_MS
        val query = """
            SELECT ${AttemptDbHelper.COL_PACKAGE_NAME}, ${AttemptDbHelper.COL_TIMESTAMP}, ${AttemptDbHelper.COL_USER_CANCELLED}
            FROM ${AttemptDbHelper.TABLE_ATTEMPTS}
            WHERE ${AttemptDbHelper.COL_TIMESTAMP} >= ?
        """.trimIndent()

        val records = ArrayList<AttemptRecord>()
        dbHelper.readableDatabase
            .rawQuery(query, arrayOf(since.toString()))
            .use { cursor ->
                while (cursor.moveToNext()) {
                    records.add(
                        AttemptRecord(
                            packageName = cursor.getString(0),
                            timestampMs = cursor.getLong(1),
                            userCancelled = cursor.getInt(2) != 0,
                        )
                    )
                }
            }
        return computePeakAutopilotHours(records, nowMs)
    }

    fun getAnalyticsSnapshot(nowMs: Long = System.currentTimeMillis()): AnalyticsSnapshot {
        return computeAnalyticsSnapshot(getAllAttempts(), nowMs)
    }

    companion object {
        private const val DAY_MS = 86_400_000L

        @Volatile
        private var instance: AttemptStore? = null

        fun getInstance(context: Context): AttemptStore {
            return instance ?: synchronized(this) {
                instance ?: AttemptStore(context.applicationContext).also { instance = it }
            }
        }
    }
}
