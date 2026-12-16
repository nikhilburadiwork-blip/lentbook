package app.debttracker

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class ModelTest {
    private val day = LocalDate.of(2026, 1, 10)

    private fun debt(
        cents: Long, vararg paid: Long, who: String = "Sam", dir: Direction = Direction.LENT, due: LocalDate? = null,
    ) = Debt(1, who, dir, cents, day, due, "", paid.map { Payment(0, it, day) })

    @Test fun balanceAfterPartialAndFullPayback() {
        assertEquals(2990, debt(5000, 2010).left)
        assertFalse(debt(5000, 2010).settled)
        assertTrue(debt(5000, 2010, 2990).settled)
    }

    @Test fun overdueOnlyAfterDueDateAndWhileUnpaid() {
        assertFalse(debt(100, due = day).overdue(day))
        assertTrue(debt(100, due = day).overdue(day.plusDays(1)))
        assertFalse(debt(100, 100, due = day).overdue(day.plusDays(1)))
        assertFalse(debt(100).overdue(day))
    }

    @Test fun netCombinesBothDirectionsAndIgnoresNameCase() {
        val all = listOf(debt(5000, 2000), debt(1000, who = "sam", dir = Direction.BORROWED), debt(700, 700, who = "Al"))
        val open = groupByPerson(all, Filter.OPEN)
        assertEquals(listOf("Sam"), open.map { it.name })
        assertEquals(2000, open.single().net)
        assertEquals(listOf("Al"), groupByPerson(all, Filter.SETTLED).map { it.name })
        assertEquals(listOf("Al", "Sam"), groupByPerson(all, Filter.ALL).map { it.name })
        assertEquals(3000, totalLeft(all, Direction.LENT))
        assertEquals(1000, totalLeft(all, Direction.BORROWED))
    }

    @Test fun amounts() {
        mapOf("50" to 5000L, "49.9" to 4990L, "1,200.50" to 120050L, "1,00,000" to 10000000L, "12,50" to 1250L, " 0.01 " to 1L)
            .forEach { (text, cents) -> assertEquals(text, cents, parseAmount(text)) }
        listOf("", "0", "-5", "1.234", "abc", "1,2,3", "1e5", "99999999999999999999")
            .forEach { assertNull(it, parseAmount(it)) }
    }

    @Test fun money() {
        mapOf(5L to "₹0.05", 99900L to "₹999.00", 100000L to "₹1,000.00", 10000000L to "₹1,00,000.00", 1234567890L to "₹1,23,45,678.90")
            .forEach { (cents, text) -> assertEquals(text, formatMoney(cents, "INR")) }
        CURRENCIES.keys.forEach { assertTrue(it, formatMoney(120050, it).contains("200")) }
    }

    @Test fun csv() {
        val debts = listOf(debt(150000, 50000, who = "Sam, Jr", due = day).copy(note = "=1+1 \"x\""))
        val lines = csvOf(debts, "INR").removePrefix("\uFEFF").trim().lines()
        assertEquals("Person,Type,Date,Amount,Currency,Note,Due date,Amount left", lines[0])
        assertEquals("\"Sam, Jr\",Lent,2026-01-10,1500.00,INR,\"'=1+1 \"\"x\"\"\",2026-01-10,1000.00", lines[1])
        assertEquals("\"Sam, Jr\",Paid back to me,2026-01-10,500.00,INR,\"'=1+1 \"\"x\"\"\",,", lines[2])
        assertEquals(3, lines.size)
    }

    @Test fun contactRules() {
        listOf("" to "", "+91 98765 43210" to "", "" to "sam@example.com").forEach { (p, e) -> assertNull(contactProblem(p, e)) }
        listOf("12" to "", "call me" to "", "" to "sam", "" to "sam@home").forEach { (p, e) -> assertNotNull(contactProblem(p, e)) }
    }

    @Test fun rules() {
        assertNull(debtProblem("Sam", 100, day, day, 0))
        assertNotNull(debtProblem(" ", 100, day, null, 0))
        assertNotNull(debtProblem("Sam", null, day, null, 0))
        assertNotNull(debtProblem("Sam", 100, day, day.minusDays(1), 0))
        assertNotNull(debtProblem("Sam", 100, day, null, 101))
        assertNull(paybackProblem(100, 100))
        assertNotNull(paybackProblem(101, 100))
    }

    @Test fun backupRoundTripAndRejection() {
        val backup = Backup("INR", listOf(debt(5000, 2000, due = day).copy(id = 0, note = "Café \"lunch\"")), listOf(Contact("Sam", "12345", "")))
        assertEquals(backup, Backup.fromJson(backup.toJson()))
        val old = """{"app":"debt-tracker","version":1,"currency":"INR","debts":[]}"""
        assertEquals(Backup("INR", emptyList()), Backup.fromJson(old))
        assertNull(Backup.fromJson("not json"))
        assertNull(Backup.fromJson("{}"))
        assertNull(Backup.fromJson(Backup("INR", listOf(debt(100, 200))).toJson()))
    }
}
