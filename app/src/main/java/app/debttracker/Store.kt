package app.debttracker

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import java.time.LocalDate

class Store(context: Context) : SQLiteOpenHelper(context, "debts.db", null, 1) {

    override fun onConfigure(db: SQLiteDatabase) = db.setForeignKeyConstraintsEnabled(true)

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """CREATE TABLE debts (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                person TEXT NOT NULL,
                direction TEXT NOT NULL,
                cents INTEGER NOT NULL CHECK (cents > 0),
                date TEXT NOT NULL,
                due TEXT,
                note TEXT NOT NULL)"""
        )
        db.execSQL(
            """CREATE TABLE payments (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                debt_id INTEGER NOT NULL REFERENCES debts(id) ON DELETE CASCADE,
                cents INTEGER NOT NULL CHECK (cents > 0),
                date TEXT NOT NULL)"""
        )
        db.execSQL("CREATE INDEX payments_by_debt ON payments(debt_id)")
    }

    // When the tables change, migrate here. Never drop them: this is the user's only copy.
    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit

    fun all(): List<Debt> {
        val payments = mutableMapOf<Long, MutableList<Payment>>()
        readableDatabase.rawQuery("SELECT debt_id, id, cents, date FROM payments ORDER BY date, id", null).use { c ->
            while (c.moveToNext()) {
                payments.getOrPut(c.getLong(0)) { mutableListOf() } +=
                    Payment(c.getLong(1), c.getLong(2), LocalDate.parse(c.getString(3)))
            }
        }
        return readableDatabase.rawQuery(
            "SELECT id, person, direction, cents, date, due, note FROM debts ORDER BY id", null
        ).use { c ->
            buildList {
                while (c.moveToNext()) {
                    add(
                        Debt(
                            id = c.getLong(0),
                            person = c.getString(1),
                            direction = Direction.valueOf(c.getString(2)),
                            cents = c.getLong(3),
                            date = LocalDate.parse(c.getString(4)),
                            due = c.getString(5)?.let(LocalDate::parse),
                            note = c.getString(6),
                            payments = payments[c.getLong(0)].orEmpty(),
                        )
                    )
                }
            }
        }
    }

    /** Adds the debt when its id is 0, otherwise updates it. Payments are left as they are. */
    fun save(debt: Debt) {
        if (debt.id == 0L) insert(writableDatabase, debt)
        else writableDatabase.update("debts", values(debt), "id = ?", arrayOf(debt.id.toString()))
    }

    fun delete(debtId: Long) {
        writableDatabase.delete("debts", "id = ?", arrayOf(debtId.toString()))
    }

    fun addPayment(debtId: Long, cents: Long, date: LocalDate) {
        insertPayment(writableDatabase, debtId, cents, date)
    }

    fun deletePayment(paymentId: Long) {
        writableDatabase.delete("payments", "id = ?", arrayOf(paymentId.toString()))
    }

    /** Swaps everything for [debts]. If any part fails, the old data stays. */
    fun replaceAll(debts: List<Debt>) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            db.delete("debts", null, null)
            for (debt in debts) {
                val id = insert(db, debt)
                for (p in debt.payments) insertPayment(db, id, p.cents, p.date)
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    private fun insert(db: SQLiteDatabase, debt: Debt) = db.insertOrThrow("debts", null, values(debt))

    private fun insertPayment(db: SQLiteDatabase, debtId: Long, cents: Long, date: LocalDate) {
        db.insertOrThrow("payments", null, ContentValues().apply {
            put("debt_id", debtId)
            put("cents", cents)
            put("date", date.toString())
        })
    }

    private fun values(debt: Debt) = ContentValues().apply {
        put("person", debt.person)
        put("direction", debt.direction.name)
        put("cents", debt.cents)
        put("date", debt.date.toString())
        put("due", debt.due?.toString())
        put("note", debt.note)
    }
}
