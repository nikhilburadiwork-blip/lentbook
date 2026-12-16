package app.debttracker

import android.app.Application
import android.content.Context
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate

/** The add/edit form. [debt] is null when adding; [person] and [direction] are then filled in. */
class FormTarget(val debt: Debt?, val person: String = "", val direction: Direction = Direction.LENT)

/** The add/edit form for an expense. [expense] is null when adding. */
class ExpenseTarget(val expense: Expense?)

/** A question before a change. [other] is an optional second way to go ahead. */
class Confirmation(
    val title: String, val text: String, val action: String, val other: Pair<String, () -> Unit>? = null, val onConfirm: () -> Unit,
)

class AppModel(app: Application) : AndroidViewModel(app) {
    private val store = Store(app)
    private val prefs = app.getSharedPreferences("settings", Context.MODE_PRIVATE)

    var debts by mutableStateOf(store.all())
        private set
    var expenses by mutableStateOf(store.expenses())
        private set
    private var contacts by mutableStateOf(store.contacts())
    var currency by mutableStateOf(prefs.getString("currency", null) ?: CURRENCIES.keys.first())
        private set
    var tab by mutableStateOf(Tab.HOME)
    var filter by mutableStateOf(Filter.OPEN)
    var form by mutableStateOf<FormTarget?>(null)
    var expenseForm by mutableStateOf<ExpenseTarget?>(null)

    /** The debts a payback is being recorded for: one, or several in the same direction. Empty when not recording. */
    var paying by mutableStateOf<List<Debt>>(emptyList())

    /** Whose page is open, if any. */
    var person by mutableStateOf<String?>(null)

    /** Whose phone and email are being edited, if any. */
    var editingContact by mutableStateOf<String?>(null)
    var confirmation by mutableStateOf<Confirmation?>(null)
    var message by mutableStateOf<String?>(null)

    init {
        openStarter()
    }

    /** A private build can carry starter data. It is used once, and only when there is nothing here yet. */
    private fun openStarter() {
        if (prefs.getBoolean("started", false)) return
        val starter = runCatching { getApplication<Application>().assets.open("starter.json").use { it.readBytes().decodeToString() } }.getOrNull()
            ?.let(Backup::fromJson) ?: return
        if (debts.isEmpty() && expenses.isEmpty()) {
            store.replaceAll(starter.debts, starter.contacts, starter.expenses)
            chooseCurrency(starter.currency)
            reload()
        }
        prefs.edit().putBoolean("started", true).apply()
    }

    /** Everyone I have debts with, most recently added first. */
    val people: List<String> get() = debts.sortedByDescending { it.id }.map { it.person }.distinctBy { it.lowercase() }

    /** The suggested categories, then any others already used. */
    val categories: List<String> get() = (CATEGORIES + expenses.map { it.category }).distinctBy { it.lowercase() }

    fun money(cents: Long) = formatMoney(cents, currency)

    fun contactOf(name: String) = contacts[name.lowercase()] ?: Contact(name)

    /** Whether renaming [from] to [to] would mix two people together. */
    fun nameTaken(from: String, to: String) =
        !from.equals(to.trim(), ignoreCase = true) && people.any { it.equals(to.trim(), ignoreCase = true) }

    /** Saves the phone and email, and gives all of the person's debts the new name if it changed. */
    fun saveContact(name: String, phone: String, email: String, newName: String = name) {
        val after = newName.trim()
        store.rename(name, Contact(after, phone.trim(), email.trim()))
        if (person != null) person = after
        editingContact = null
        reload()
    }

    fun chooseCurrency(code: String) {
        prefs.edit().putString("currency", code).apply()
        currency = code
    }

    fun saveDebt(debt: Debt) {
        // Reuse the existing spelling so "sam" and "Sam" stay one person.
        val name = debt.person.trim()
        val known = debts.firstOrNull { it.id != debt.id && it.person.equals(name, ignoreCase = true) }?.person
        val before = debts.firstOrNull { it.id == debt.id }?.person
        store.save(debt.copy(person = known ?: name, note = debt.note.trim()))
        val after = known ?: name
        // If that was the last debt under the old name, the person was renamed, so their contact moves too.
        if (before != null && !before.equals(after, ignoreCase = true) && after.lowercase() !in contacts &&
            debts.none { it.id != debt.id && it.person.equals(before, ignoreCase = true) }
        ) store.saveContact(contactOf(before).copy(name = after))
        if (person != null) person = after
        form = null
        reload()
    }

    fun savePayback(debts: List<Debt>, cents: Long, date: LocalDate) {
        store.addPayments(splitPayback(debts, cents), date)
        paying = emptyList()
        reload()
    }

    fun askDelete(debt: Debt) {
        confirmation = Confirmation(
            "Delete debt?", "The ${money(debt.cents)} debt with ${debt.person} and its paybacks will be removed.", "Delete",
        ) { store.delete(debt.id); reload() }
    }

    fun saveExpense(expense: Expense) {
        store.saveExpense(expense.copy(category = knownCategory(expense.category), note = expense.note.trim()))
        expenseForm = null
        reload()
    }

    /** Reuses the existing spelling so "home" and "Home" stay one category. */
    private fun knownCategory(name: String) = categories.firstOrNull { it.equals(name.trim(), ignoreCase = true) } ?: name.trim()

    fun askDelete(expense: Expense) {
        confirmation = Confirmation(
            "Delete expense?", "The ${money(expense.cents)} expense for ${expense.note.ifEmpty { expense.category }} will be removed.", "Delete",
        ) { store.deleteExpense(expense.id); reload() }
    }

    fun askRemove(payment: Payment) {
        confirmation = Confirmation(
            "Remove payback?", "The ${money(payment.cents)} payback will be removed.", "Remove",
        ) { store.deletePayment(payment.id); reload() }
    }

    fun writeBackup(uri: Uri) = write(uri, "Backup saved") { Backup(currency, debts, contacts.values.toList(), expenses).toJson().toByteArray() }

    /** Saves a CSV or PDF of one person's debts, or of everyone's when [name] is null. */
    fun writeCsv(uri: Uri, name: String?) = write(uri, "CSV saved") { csvOf(debtsOf(name), currency).toByteArray() }

    fun writeExpensesCsv(uri: Uri) = write(uri, "CSV saved") { expensesCsvOf(expenses, currency).toByteArray() }

    fun writePdf(uri: Uri, name: String?) = write(uri, "PDF saved") { pdfOf(name ?: "Everyone", debtsOf(name), currency, LocalDate.now()) }

    private fun debtsOf(name: String?) = debts.filter { name == null || it.person.equals(name, ignoreCase = true) }

    private fun write(uri: Uri, done: String, content: () -> ByteArray) {
        viewModelScope.launch {
            val saved = withContext(Dispatchers.IO) {
                runCatching {
                    val bytes = content()
                    resolver.openOutputStream(uri, "wt")!!.use { it.write(bytes) }
                }.isSuccess
            }
            message = if (saved) done else "Could not save the file"
        }
    }

    fun readBackup(uri: Uri) {
        viewModelScope.launch {
            val backup = withContext(Dispatchers.IO) {
                runCatching { resolver.openInputStream(uri)!!.use { it.readBytes().decodeToString() } }.getOrNull()
            }?.let(Backup::fromJson)
            if (backup == null) {
                message = "That file is not a valid backup. Nothing was changed."
                return@launch
            }
            offerRestore(backup)
        }
    }

    fun offerRestore(backup: Backup) {
        val replace = {
            store.replaceAll(backup.debts, backup.contacts, backup.expenses)
            chooseCurrency(backup.currency)
            reload()
        }
        val found = "This file has ${count(backup.debts, backup.expenses)}."
        val mine = count(debts, expenses)
        confirmation = when {
            debts.isEmpty() && expenses.isEmpty() -> Confirmation("Open file?", found, "Open", onConfirm = replace)
            // Amounts are not converted, so data in another currency cannot be mixed in.
            backup.currency != currency -> Confirmation(
                "Replace everything?",
                "$found It is in ${backup.currency} and your data is in $currency, so it can only replace your $mine.",
                "Replace", onConfirm = replace,
            )
            else -> Confirmation(
                "Add or replace?",
                "$found Add to keep your $mine as well, or replace to remove yours first. Adding the same file twice creates duplicates.",
                "Add", other = "Replace" to replace,
            ) {
                val spelling = people.associateBy { it.lowercase() }
                store.addAll(backup.debts.map { it.copy(person = spelling[it.person.lowercase()] ?: it.person) }, backup.contacts, backup.expenses.map { it.copy(category = knownCategory(it.category)) })
                reload()
            }
        }
    }

    private fun count(debts: List<Debt>, expenses: List<Expense>): String {
        fun several(n: Int, word: String) = if (n == 1) "1 $word" else "$n ${word}s"
        return if (expenses.isEmpty()) several(debts.size, "debt")
        else if (debts.isEmpty()) several(expenses.size, "expense")
        else several(debts.size, "debt") + " and " + several(expenses.size, "expense")
    }

    override fun onCleared() = store.close()

    private val resolver get() = getApplication<Application>().contentResolver

    private fun reload() {
        debts = store.all()
        expenses = store.expenses()
        // Forget the phone and email of people who no longer have any debts.
        val names = debts.map { it.person.lowercase() }.toSet()
        store.contacts().filterKeys { it !in names }.values.forEach { store.deleteContact(it.name) }
        contacts = store.contacts()
        if (debts.none { it.person.equals(person, ignoreCase = true) }) person = null
    }
}
