package app.debttracker

import java.math.BigDecimal
import java.text.NumberFormat
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Currency

enum class Direction { LENT, BORROWED }

enum class Filter(val label: String) { OPEN("Open"), SETTLED("Settled"), ALL("All") }

data class Payment(val id: Long, val cents: Long, val date: LocalDate)

/** Amounts are whole cents. The balance is always calculated from the payments, never stored. */
data class Debt(
    val id: Long = 0,
    val person: String,
    val direction: Direction,
    val cents: Long,
    val date: LocalDate,
    val due: LocalDate? = null,
    val note: String = "",
    val payments: List<Payment> = emptyList(),
) {
    val paid: Long get() = payments.sumOf { it.cents }
    val left: Long get() = cents - paid
    val settled: Boolean get() = left <= 0
    fun overdue(today: LocalDate) = due != null && due < today && !settled
}

/** Optional ways to reach a person. Matched to their debts by name, ignoring case. */
data class Contact(val name: String, val phone: String = "", val email: String = "")

/** Money spent that is not paid back, such as a fridge. Kept apart from debts. */
data class Expense(val id: Long = 0, val category: String, val cents: Long, val date: LocalDate, val note: String = "")

/** Suggestions for the expense form. Any other category can be typed. */
val CATEGORIES = listOf("Home", "Appliances", "Food", "Bills", "Travel", "Health")

/** Each category with its total, largest first. */
fun totalsByCategory(expenses: List<Expense>): List<Pair<String, Long>> =
    expenses.groupBy { it.category.lowercase() }.values.map { all -> all.first().category to all.sumOf { it.cents } }.sortedByDescending { it.second }

/** [net] covers all of a person's debts (positive: they owe me); [shown] only those in the filter. */
data class PersonGroup(val name: String, val net: Long, val shown: List<Debt>)

fun totalLeft(debts: List<Debt>, direction: Direction) =
    debts.filter { it.direction == direction }.sumOf { it.left }

fun groupByPerson(debts: List<Debt>, filter: Filter): List<PersonGroup> =
    debts.groupBy { it.person.lowercase() }.values
        .map { all ->
            PersonGroup(
                name = all.first().person,
                net = all.sumOf { if (it.direction == Direction.LENT) it.left else -it.left },
                shown = all.filter { filter == Filter.ALL || it.settled == (filter == Filter.SETTLED) }
                    .sortedByDescending { it.date },
            )
        }
        .filter { it.shown.isNotEmpty() }
        .sortedBy { it.name.lowercase() }

private const val MAX_CENTS = 10_000_000_000_000L
private val PLAIN_OR_GROUPED = Regex("""(\d+|\d{1,3}(,\d{2,3})*,\d{3})(\.\d{1,2})?""")
private val DECIMAL_COMMA = Regex("""\d+,\d{1,2}""")

/** Reads "1200", "1,200.50", "1,00,000" and "12,50". Returns null for anything else. */
fun parseAmount(text: String): Long? {
    val t = text.trim()
    val plain = when {
        DECIMAL_COMMA.matches(t) -> t.replace(',', '.')
        PLAIN_OR_GROUPED.matches(t) -> t.replace(",", "")
        else -> return null
    }
    val cents = BigDecimal(plain).movePointRight(2)
    return if (cents > BigDecimal.ZERO && cents <= BigDecimal(MAX_CENTS)) cents.toLong() else null
}

fun plainAmount(cents: Long): String = BigDecimal.valueOf(cents, 2).toPlainString()

/** Currency codes and their symbols. The first one is the default. */
val CURRENCIES = linkedMapOf(
    "INR" to "₹", "USD" to "$", "EUR" to "€", "GBP" to "£", "CAD" to "C$", "AUD" to "A$", "AED" to "AED", "SGD" to "S$",
)

fun formatMoney(cents: Long, currency: String): String {
    if (currency == "INR") return "₹" + groupIndian(plainAmount(cents))
    return NumberFormat.getCurrencyInstance().apply {
        this.currency = Currency.getInstance(currency)
        minimumFractionDigits = 2
        maximumFractionDigits = 2
    }.format(BigDecimal.valueOf(cents, 2))
}

/** Groups digits the Indian way: 12345678.00 becomes 1,23,45,678.00. */
private fun groupIndian(amount: String): String {
    val (whole, part) = amount.split('.')
    val head = whole.dropLast(3).reversed().chunked(2).joinToString(",").reversed()
    return (if (head.isEmpty()) whole else head + "," + whole.takeLast(3)) + "." + part
}

fun formatDate(date: LocalDate): String =
    date.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM))

/** Returns what is wrong with the debt, or null if it can be saved. */
fun debtProblem(person: String, cents: Long?, date: LocalDate, due: LocalDate?, alreadyPaid: Long): String? = when {
    person.isBlank() -> "Enter a name."
    cents == null -> "Enter an amount above zero, like 50 or 49.99."
    due != null && due < date -> "The due date is before the debt date."
    cents < alreadyPaid -> "More than this is already paid back."
    else -> null
}

fun expenseProblem(category: String, cents: Long?): String? = when {
    cents == null -> "Enter an amount above zero, like 50 or 49.99."
    category.isBlank() -> "Choose or type a category."
    else -> null
}

/** Phone and email are both optional, so only what was typed is checked. */
fun contactProblem(phone: String, email: String): String? = when {
    phone.isNotBlank() && (phone.count { it.isDigit() } < 5 || phone.any { !it.isDigit() && it !in "+-() ." }) -> "Enter a valid phone number."
    email.isNotBlank() && !Regex("""[^\s@]+@[^\s@]+\.[^\s@]+""").matches(email.trim()) -> "Enter a valid email address."
    else -> null
}

/** Shares one payback between [debts], oldest first. Returns each debt it reaches and how much goes to it. */
fun splitPayback(debts: List<Debt>, cents: Long): List<Pair<Debt, Long>> {
    var rest = cents
    return debts.filter { !it.settled }.sortedWith(compareBy({ it.date }, { it.id })).mapNotNull { debt ->
        val part = minOf(rest, debt.left)
        rest -= part
        if (part > 0) debt to part else null
    }
}

fun paybackProblem(cents: Long?, left: Long): String? = when {
    cents == null -> "Enter an amount above zero, like 50 or 49.99."
    cents > left -> "That is more than the amount left."
    else -> null
}
