package app.debttracker

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import java.time.LocalDate
import java.util.Currency

private class Setting(val title: String, val detail: String, val onClick: () -> Unit)

@Composable
fun SettingsScreen(model: AppModel, inner: PaddingValues) {
    var choosingCurrency by rememberSaveable { mutableStateOf(false) }
    val save = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        uri?.let(model::writeBackup)
    }
    val restore = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let(model::readBackup)
    }
    val export = rememberExport(model, person = null)
    val expenses = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        uri?.let(model::writeExpensesCsv)
    }
    val context = LocalContext.current
    val version = context.packageManager.getPackageInfo(context.packageName, 0).versionName

    Column(
        Modifier.fillMaxSize().padding(inner).verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, bottom = 24.dp),
    ) {
        Section("Money", listOf(Setting("Currency", currencyName(model.currency)) { choosingCurrency = true }))
        if (model.debts.isNotEmpty()) Section(
            "Download everyone's debts",
            listOf(
                Setting("PDF statement", "Easy to read, print, or share", export.pdf),
                Setting("CSV file", "Opens in Excel or Google Sheets", export.csv),
            ),
        )
        if (model.expenses.isNotEmpty()) Section(
            "Download expenses",
            listOf(Setting("CSV file", "Opens in Excel or Google Sheets") { expenses.launch("expenses-${LocalDate.now()}.csv") }),
        )
        Section(
            "Backup",
            listOf(
                Setting("Save backup", "Keep a copy somewhere other than this phone") { save.launch("debt-backup-${LocalDate.now()}.json") },
                // Some file apps label JSON files differently, so allow any type and check the contents.
                Setting("Open backup file", "Add to what you have, or replace it") { restore.launch(arrayOf("*/*")) },
            ),
        )
        Text(
            "Your debts and expenses are stored on this phone. If backup is turned on in your phone's Google settings, Android also keeps a copy in your Google account.\n\nVersion $version",
            Modifier.padding(start = 4.dp, top = 24.dp),
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    if (choosingCurrency) CurrencyDialog(model) { choosingCurrency = false }
}

@Composable
private fun Section(title: String, settings: List<Setting>) {
    Text(
        title, Modifier.padding(start = 4.dp, top = 20.dp, bottom = 8.dp),
        style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary,
    )
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        settings.forEachIndexed { i, s ->
            val top = if (i == 0) 20.dp else 4.dp
            val bottom = if (i == settings.lastIndex) 20.dp else 4.dp
            Surface(
                onClick = s.onClick, Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(top, top, bottom, bottom), color = MaterialTheme.colorScheme.surfaceContainerLow,
            ) {
                Column(Modifier.padding(horizontal = 20.dp, vertical = 14.dp)) {
                    Text(s.title, style = MaterialTheme.typography.titleMedium)
                    Text(s.detail, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

private fun currencyName(code: String) = "${CURRENCIES[code]}  ${Currency.getInstance(code).displayName}"

@Composable
private fun CurrencyDialog(model: AppModel, close: () -> Unit) = AlertDialog(
    onDismissRequest = close,
    title = { Text("Currency") },
    text = {
        LazyColumn {
            item { Text("This changes the symbol only. Amounts are not converted.") }
            items(CURRENCIES.keys.toList()) { code ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    RadioButton(selected = code == model.currency, onClick = { model.chooseCurrency(code) })
                    TextButton(onClick = { model.chooseCurrency(code) }) { Text(currencyName(code)) }
                }
            }
        }
    },
    confirmButton = { TextButton(onClick = close) { Text("Done") } },
)
