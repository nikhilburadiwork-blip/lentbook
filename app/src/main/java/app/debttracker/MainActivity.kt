package app.debttracker

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable

class MainActivity : ComponentActivity() {
    private val model: AppModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent {
            AppTheme {
                // Kept here so the list stays where it was after another screen closes.
                val list = rememberLazyListState()
                val form = model.form
                val expense = model.expenseForm
                val paying = model.paying
                val contact = model.editingContact
                val person = model.person?.let { name ->
                    groupByPerson(model.debts, Filter.ALL).firstOrNull { it.name.equals(name, ignoreCase = true) }
                }
                when {
                    form != null -> DebtForm(model, form)
                    expense != null -> ExpenseForm(model, expense)
                    paying.isNotEmpty() -> PaybackForm(model, paying)
                    contact != null -> ContactForm(model, contact)
                    person != null -> PersonScreen(model, person)
                    else -> TabScreen(model, list)
                }
                ConfirmationDialog(model)
            }
        }
    }
}

@Composable
private fun ConfirmationDialog(model: AppModel) {
    val c = model.confirmation ?: return
    AlertDialog(
        onDismissRequest = { model.confirmation = null },
        title = { Text(c.title) },
        text = { Text(c.text) },
        confirmButton = { TextButton(onClick = { model.confirmation = null; c.onConfirm() }) { Text(c.action) } },
        dismissButton = {
            TextButton(onClick = { model.confirmation = null }) { Text("Cancel") }
            c.other?.let { (label, act) -> TextButton(onClick = { model.confirmation = null; act() }) { Text(label) } }
        },
    )
}
