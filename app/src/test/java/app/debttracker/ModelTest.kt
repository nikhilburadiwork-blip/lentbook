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

    @Test fun expenses() {
        val list = listOf(Expense(1, "Home", 500, day), Expense(2, "Appliances", 900, day.minusDays(1), "Fridge, new"), Expense(3, "home", 600, day))
        assertEquals(listOf("Home" to 1100L, "Appliances" to 900L), totalsByCategory(list))
        assertEquals("2026-01-09,Appliances,9.00,INR,\"Fridge, new\"", expensesCsvOf(list, "INR").lines()[1])
        assertNull(expenseProblem("Home", 1))
        assertNotNull(expenseProblem(" ", 1))
        assertNotNull(expenseProblem("Home", null))
    }

    @Test fun contactRules() {
        listOf("" to "", "+91 98765 43210" to "", "" to "sam@example.com").forEach { (p, e) -> assertNull(contactProblem(p, e)) }
        listOf("12" to "", "call me" to "", "" to "sam", "" to "sam@home").forEach { (p, e) -> assertNotNull(contactProblem(p, e)) }
    }

    @Test fun months() {
        val debts = listOf(debt(5000, 2000), debt(700, dir = Direction.BORROWED).copy(date = day.minusMonths(1)), debt(900).copy(date = day.minusYears(1)))
        val months = monthlyTotals(debts, java.time.YearMonth.from(day), 2)
        assertEquals(listOf(MonthTotal(java.time.YearMonth.of(2025, 12), 0, 700, 0), MonthTotal(java.time.YearMonth.of(2026, 1), 5000, 0, 2000)), months)
    }

    @Test fun years() {
        val debts = listOf(debt(5000, 2000).copy(date = day.minusYears(2)), debt(900))
        assertEquals(listOf(2026, 2024), yearsOf(debts))
        assertEquals(emptyList<Int>(), yearsOf(emptyList()))
    }

    @Test fun splitting() {
        val new = debt(800).copy(id = 1)
        val old = debt(500, 100).copy(id = 2, date = day.minusDays(3))
        val done = debt(50, 50).copy(id = 3, date = day.minusDays(9))
        val all = listOf(new, old, done)
        assertEquals(listOf(old to 400L, new to 800L), splitPayback(all, 1200))
        assertEquals(listOf(old to 400L, new to 1L), splitPayback(all, 401))
        assertEquals(listOf(old to 300L), splitPayback(all, 300))
    }

    @Test fun chartScale() {
        mapOf(0L to 100L, 100L to 100L, 101L to 200L, 250000L to 400000L, 420000L to 1000000L).forEach { (max, top) -> assertEquals(top, axisTop(max)) }
        mapOf(0L to "₹0", 50L to "₹0.5", 50000L to "₹500", 200000L to "₹2K", 20000000L to "₹2L", 5000000000L to "₹5Cr")
            .forEach { (cents, text) -> assertEquals(text, shortMoney(cents, "INR")) }
        assertEquals("$2M", shortMoney(200000000L, "USD"))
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
        val backup = Backup("INR", listOf(debt(5000, 2000, due = day).copy(id = 0, note = "Café \"lunch\"")), listOf(Contact("Sam", "12345", "")), listOf(Expense(0, "Home", 99, day, "Paint")))
        assertEquals(backup, Backup.fromJson(backup.toJson()))
        val old = """{"app":"debt-tracker","version":1,"currency":"INR","debts":[]}"""
        assertEquals(Backup("INR", emptyList()), Backup.fromJson(old))
        assertNull(Backup.fromJson(backup.copy(expenses = listOf(Expense(0, "Home", 0, day))).toJson()))
        assertNull(Backup.fromJson("not json"))
        assertNull(Backup.fromJson("{}"))
        assertNull(Backup.fromJson(Backup("INR", listOf(debt(100, 200))).toJson()))
    }
}
