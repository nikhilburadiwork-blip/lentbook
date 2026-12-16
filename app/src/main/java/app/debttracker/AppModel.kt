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

/** The add/edit form. [debt] is null when adding; [person] fills in the name. */
class FormTarget(val debt: Debt?, val person: String = "")

class Confirmation(val title: String, val text: String, val action: String, val onConfirm: () -> Unit)

class AppModel(app: Application) : AndroidViewModel(app) {
    private val store = Store(app)
    private val prefs = app.getSharedPreferences("settings", Context.MODE_PRIVATE)

    var debts by mutableStateOf(store.all())
        private set
    var currency by mutableStateOf(prefs.getString("currency", null) ?: CURRENCIES.keys.first())
        private set
    var filter by mutableStateOf(Filter.OPEN)
    var form by mutableStateOf<FormTarget?>(null)
    var paying by mutableStateOf<Debt?>(null)

    /** Whose page is open, if any. */
    var person by mutableStateOf<String?>(null)
    var confirmation by mutableStateOf<Confirmation?>(null)
    var message by mutableStateOf<String?>(null)

    val people: List<String> get() = debts.map { it.person }.distinctBy { it.lowercase() }.sorted()

    fun money(cents: Long) = formatMoney(cents, currency)

    fun chooseCurrency(code: String) {
        prefs.edit().putString("currency", code).apply()
        currency = code
    }

    fun saveDebt(debt: Debt) {
        // Reuse the existing spelling so "sam" and "Sam" stay one person.
        val name = debt.person.trim()
        val known = debts.firstOrNull { it.id != debt.id && it.person.equals(name, ignoreCase = true) }?.person
        store.save(debt.copy(person = known ?: name, note = debt.note.trim()))
        if (person != null) person = known ?: name
        form = null
        reload()
    }

    fun savePayback(debt: Debt, cents: Long, date: LocalDate) {
        store.addPayment(debt.id, cents, date)
        paying = null
        reload()
    }

    fun askDelete(debt: Debt) {
        confirmation = Confirmation(
            "Delete debt?", "The ${money(debt.cents)} debt with ${debt.person} and its paybacks will be removed.", "Delete",
        ) { store.delete(debt.id); reload() }
    }

    fun askRemove(payment: Payment) {
        confirmation = Confirmation(
            "Remove payback?", "The ${money(payment.cents)} payback will be removed.", "Remove",
        ) { store.deletePayment(payment.id); reload() }
    }

    fun writeBackup(uri: Uri) {
        val json = Backup(currency, debts).toJson()
        viewModelScope.launch {
            val saved = withContext(Dispatchers.IO) {
                runCatching { resolver.openOutputStream(uri, "wt")!!.use { it.write(json.toByteArray()) } }.isSuccess
            }
            message = if (saved) "Backup saved" else "Could not save the backup"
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
            confirmation = Confirmation(
                "Restore backup?",
                "Your current debts (${debts.size}) will be replaced by the ones in the backup (${backup.debts.size}).",
                "Restore",
            ) {
                store.replaceAll(backup.debts)
                chooseCurrency(backup.currency)
                reload()
            }
        }
    }

    override fun onCleared() = store.close()

    private val resolver get() = getApplication<Application>().contentResolver

    private fun reload() {
        debts = store.all()
        if (debts.none { it.person.equals(person, ignoreCase = true) }) person = null
    }
}
