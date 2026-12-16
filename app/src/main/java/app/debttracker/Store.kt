package app.debttracker

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import java.time.LocalDate

class Store(context: Context) : SQLiteOpenHelper(context, "debts.db", null, 2) {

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
        createContacts(db)
    }

    // When the tables change, migrate here. Never drop them: this is the user's only copy.
    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (oldVersion < 2) createContacts(db)
    }

    /** [key] is the lowercase name, which is how debts are grouped into people. */
    private fun createContacts(db: SQLiteDatabase) = db.execSQL(
        "CREATE TABLE contacts (key TEXT PRIMARY KEY, name TEXT NOT NULL, phone TEXT NOT NULL, email TEXT NOT NULL)"
    )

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

    fun contacts(): Map<String, Contact> =
        readableDatabase.rawQuery("SELECT key, name, phone, email FROM contacts", null).use { c ->
            buildMap { while (c.moveToNext()) put(c.getString(0), Contact(c.getString(1), c.getString(2), c.getString(3))) }
        }

    /** Saves the contact, or removes it when there is nothing left to keep. */
    fun saveContact(contact: Contact) {
        if (contact.phone.isEmpty() && contact.email.isEmpty()) deleteContact(contact.name)
        else insertContact(writableDatabase, contact, SQLiteDatabase.CONFLICT_REPLACE)
    }

    fun deleteContact(name: String) {
        writableDatabase.delete("contacts", "key = ?", arrayOf(name.lowercase()))
    }

    /** Swaps everything for this data. If any part fails, the old data stays. */
    fun replaceAll(debts: List<Debt>, contacts: List<Contact> = emptyList()) = import(debts, contacts, replace = true)

    /** Adds this data to what is already here. Existing contacts win over imported ones. */
    fun addAll(debts: List<Debt>, contacts: List<Contact>) = import(debts, contacts, replace = false)

    private fun import(debts: List<Debt>, contacts: List<Contact>, replace: Boolean) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            if (replace) {
                db.delete("debts", null, null)
                db.delete("contacts", null, null)
            }
            for (debt in debts) {
                val id = insert(db, debt)
                for (p in debt.payments) insertPayment(db, id, p.cents, p.date)
            }
            for (contact in contacts) insertContact(db, contact, SQLiteDatabase.CONFLICT_IGNORE)
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    private fun insertContact(db: SQLiteDatabase, contact: Contact, onConflict: Int) {
        db.insertWithOnConflict("contacts", null, ContentValues().apply {
            put("key", contact.name.lowercase())
            put("name", contact.name)
            put("phone", contact.phone)
            put("email", contact.email)
        }, onConflict)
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
