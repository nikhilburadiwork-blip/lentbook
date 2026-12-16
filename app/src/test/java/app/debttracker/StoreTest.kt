package app.debttracker

import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class StoreTest {
    @Test fun databaseKeepsUpdatesAndReplaces() {
        val day = LocalDate.of(2026, 1, 10)
        Store(RuntimeEnvironment.getApplication()).use { store ->
            store.save(Debt(person = "Sam", direction = Direction.LENT, cents = 5000, date = day))
            val saved = store.all().single()
            store.addPayment(saved.id, 1000, day)
            store.save(saved.copy(cents = 6000, due = day))
            assertEquals(5000, store.all().single().left)
            store.replaceAll(store.all() + Debt(person = "Al", direction = Direction.BORROWED, cents = 1, date = day))
            assertEquals(listOf(5000L, 1L), store.all().map { it.left })
            store.delete(store.all().first().id)
            assertEquals(listOf("Al"), store.all().map { it.person })
        }
    }

    @Test fun upgradeFromFirstVersionKeepsDebts() {
        val app = RuntimeEnvironment.getApplication()
        app.openOrCreateDatabase("debts.db", 0, null).use { db ->
            db.execSQL("CREATE TABLE debts (id INTEGER PRIMARY KEY AUTOINCREMENT, person TEXT NOT NULL, direction TEXT NOT NULL, cents INTEGER NOT NULL, date TEXT NOT NULL, due TEXT, note TEXT NOT NULL)")
            db.execSQL("CREATE TABLE payments (id INTEGER PRIMARY KEY AUTOINCREMENT, debt_id INTEGER NOT NULL REFERENCES debts(id) ON DELETE CASCADE, cents INTEGER NOT NULL, date TEXT NOT NULL)")
            db.execSQL("INSERT INTO debts VALUES (1, 'Sam', 'LENT', 5000, '2026-01-10', NULL, '')")
            db.execSQL("INSERT INTO payments VALUES (1, 1, 2000, '2026-01-11')")
            db.version = 1
        }
        Store(app).use { store ->
            assertEquals(3000, store.all().single().left)
            store.saveContact(Contact("Sam", "12345", ""))
            assertEquals("12345", store.contacts().getValue("sam").phone)
        }
    }

    @Test fun addingAFileKeepsExistingDebtsAndContacts() {
        val day = LocalDate.of(2026, 1, 10)
        val model = AppModel(RuntimeEnvironment.getApplication())
        model.saveDebt(Debt(person = "Sam", direction = Direction.LENT, cents = 100, date = day))
        model.saveContact("Sam", "11111", "")
        val file = Backup(
            "INR",
            listOf("sam", "Al").map { Debt(person = it, direction = Direction.LENT, cents = 200, date = day) },
            listOf(Contact("sam", "22222", ""), Contact("Al", "", "al@example.com")),
        )
        model.offerRestore(file)
        assertEquals("Add", model.confirmation!!.action)
        model.confirmation!!.onConfirm()
        assertEquals(listOf("Sam", "Sam", "Al"), model.debts.map { it.person })
        assertEquals("11111", model.contactOf("Sam").phone)
        assertEquals("al@example.com", model.contactOf("Al").email)

        // Renaming a person's only debt moves their contact; deleting it forgets them.
        model.saveDebt(model.debts.last().copy(person = "Alan"))
        assertEquals("al@example.com", model.contactOf("Alan").email)
        model.askDelete(model.debts.last())
        model.confirmation!!.onConfirm()
        assertEquals("", model.contactOf("Alan").email)

        model.offerRestore(file.copy(currency = "USD"))
        assertEquals("Replace", model.confirmation!!.action)
        assertEquals(null, model.confirmation!!.other)
    }
}
