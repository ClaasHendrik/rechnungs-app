package de.chc.rechnung.load

import android.database.Cursor
import android.database.CursorWrapper
import android.os.CancellationSignal
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.SupportSQLiteQuery
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import de.chc.rechnung.RechnungApp
import de.chc.rechnung.data.AppDatabase
import de.chc.rechnung.data.ChangeStamps
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicLong

/**
 * Counts what the app reads: every SELECT and every row a cursor hands out. Test only: it puts a database with a
 * counting open helper in the place of [AppDatabase]'s instance, built by the app's own builder (same migrations
 * and callbacks). Room's own bookkeeping queries are left out.
 */
object CountingDatabase {
    val queries = AtomicLong()
    val rows = AtomicLong()
    /** SQL text → (times asked, rows read), since the last [reset]. */
    val statements = ConcurrentHashMap<String, Pair<AtomicLong, AtomicLong>>()

    fun reset() { queries.set(0); rows.set(0); statements.clear() }

    fun install(app: RechnungApp) {
        AppDatabase.closeAndReset()
        val companion = AppDatabase.Companion
        val build = companion.javaClass.getDeclaredMethod("builder", android.content.Context::class.java, String::class.java).apply { isAccessible = true }
        @Suppress("UNCHECKED_CAST")
        val builder = build.invoke(companion, app, "rechnungen.db") as RoomDatabase.Builder<AppDatabase>
        val db = builder.addCallback(ChangeStamps.callback(app))
            .openHelperFactory { config -> Helper(FrameworkSQLiteOpenHelperFactory().create(config)) }
            .build()
        AppDatabase::class.java.getDeclaredField("instance").apply { isAccessible = true }.set(null, db)
    }

    private class Helper(private val real: SupportSQLiteOpenHelper) : SupportSQLiteOpenHelper by real {
        override val writableDatabase: SupportSQLiteDatabase get() = Db(real.writableDatabase)
        override val readableDatabase: SupportSQLiteDatabase get() = Db(real.readableDatabase)
    }

    private class Db(private val real: SupportSQLiteDatabase) : SupportSQLiteDatabase by real {
        override fun query(query: String): Cursor = counted(query, real.query(query))
        override fun query(query: String, bindArgs: Array<out Any?>): Cursor = counted(query, real.query(query, bindArgs))
        override fun query(query: SupportSQLiteQuery): Cursor = counted(query.sql, real.query(query))
        override fun query(query: SupportSQLiteQuery, cancellationSignal: CancellationSignal?): Cursor =
            counted(query.sql, real.query(query, cancellationSignal))
    }

    private fun counted(sql: String, cursor: Cursor): Cursor {
        if ("room_" in sql || sql.startsWith("PRAGMA", true)) return cursor
        queries.incrementAndGet()
        val mine = statements.getOrPut(sql.replace(Regex("\\?(,\\s*\\?)+"), "?…").replace(Regex("\\s+"), " ")) { AtomicLong() to AtomicLong() }
        mine.first.incrementAndGet()
        fun row(moved: Boolean): Boolean { if (moved) { rows.incrementAndGet(); mine.second.incrementAndGet() }; return moved }
        return object : CursorWrapper(cursor) {
            override fun moveToNext() = row(super.moveToNext())
            override fun moveToFirst() = row(super.moveToFirst())
        }
    }
}
