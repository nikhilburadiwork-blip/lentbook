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
}
