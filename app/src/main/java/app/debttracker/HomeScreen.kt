package app.debttracker

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import java.time.LocalDate

@Composable
private fun incoming() = if (isSystemInDarkTheme()) Color(0xFF6FCF9F) else Color(0xFF17694A)

@Composable
private fun outgoing() = if (isSystemInDarkTheme()) Color(0xFFF0A07C) else Color(0xFFA8441F)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(model: AppModel, list: LazyListState) {
    val snackbar = remember { SnackbarHostState() }
    LaunchedEffect(model.message) {
        model.message?.let { snackbar.showSnackbar(it); model.message = null }
    }
    val today = LocalDate.now()
    val groups = groupByPerson(model.debts, model.filter)

    Scaffold(
        topBar = { TopAppBar(title = { Text("Debt Tracker") }, actions = { Menu(model) }) },
        floatingActionButton = {
            ExtendedFloatingActionButton(onClick = { model.form = FormTarget(null) }) {
                Icon(painterResource(R.drawable.ic_add), contentDescription = null)
                Text("Add debt", Modifier.padding(start = 12.dp))
            }
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { inner ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(inner),
            state = list,
            // The space at the bottom keeps the last card clear of the Add button.
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Total("Owed to me", model.money(totalLeft(model.debts, Direction.LENT)), incoming(), Modifier.weight(1f))
                    Total("I owe", model.money(totalLeft(model.debts, Direction.BORROWED)), outgoing(), Modifier.weight(1f))
                }
            }
            val overdue = model.debts.count { it.overdue(today) }
            if (overdue > 0) item {
                Text(
                    if (overdue == 1) "1 debt is overdue" else "$overdue debts are overdue",
                    color = outgoing(), fontWeight = FontWeight.Medium,
                )
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Filter.entries.forEach { f ->
                        FilterChip(selected = model.filter == f, onClick = { model.filter = f }, label = { Text(f.label) })
                    }
                }
            }
            if (groups.isEmpty()) item {
                Text(
                    if (model.debts.isEmpty()) "No debts yet. Tap “Add debt” to record the first one." else "Nothing to show here.",
                    modifier = Modifier.fillMaxWidth().padding(vertical = 48.dp),
                    textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            items(groups, key = { it.name.lowercase() }) { PersonCard(model, it, today) }
        }
    }

    model.confirmation?.let { c ->
        AlertDialog(
            onDismissRequest = { model.confirmation = null },
            title = { Text(c.title) },
            text = { Text(c.text) },
            confirmButton = { TextButton(onClick = { model.confirmation = null; c.onConfirm() }) { Text(c.action) } },
            dismissButton = { TextButton(onClick = { model.confirmation = null }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun Total(label: String, amount: String, color: Color, modifier: Modifier) {
    Card(modifier) {
        Column(Modifier.padding(16.dp)) {
            Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(amount, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold, color = color)
        }
    }
}

@Composable
private fun PersonCard(model: AppModel, group: PersonGroup, today: LocalDate) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(group.name, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                val (text, color) = when {
                    group.net > 0 -> "owes you ${model.money(group.net)}" to incoming()
                    group.net < 0 -> "you owe ${model.money(-group.net)}" to outgoing()
                    else -> "all even" to MaterialTheme.colorScheme.onSurfaceVariant
                }
                Text(text, color = color, fontWeight = FontWeight.SemiBold)
            }
            group.shown.forEach { debt ->
                HorizontalDivider()
                DebtRow(model, debt, today)
            }
        }
    }
}

@Composable
private fun DebtRow(model: AppModel, debt: Debt, today: LocalDate) {
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val small = MaterialTheme.typography.bodyMedium
    Column {
        Text((if (debt.direction == Direction.LENT) "I lent " else "I borrowed ") + model.money(debt.cents))
        if (debt.note.isNotEmpty()) Text(debt.note, style = small)
        Text(formatDate(debt.date), style = small, color = muted)
        debt.due?.let {
            val late = debt.overdue(today)
            Text((if (late) "Overdue since " else "Due ") + formatDate(it), style = small, color = if (late) outgoing() else muted)
        }
        debt.payments.forEach { p ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("${model.money(p.cents)} paid back, ${formatDate(p.date)}", Modifier.weight(1f), style = small, color = muted)
                TextButton(onClick = { model.askRemove(p) }) { Text("Remove") }
            }
        }
        Text(
            if (debt.settled) "Settled" else "${model.money(debt.left)} left",
            fontWeight = FontWeight.Medium,
            color = if (debt.settled) muted else if (debt.direction == Direction.LENT) incoming() else outgoing(),
        )
        Row(Modifier.padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            if (!debt.settled) FilledTonalButton(onClick = { model.paying = debt }) { Text("Record payback") }
            TextButton(onClick = { model.form = FormTarget(debt) }) { Text("Edit") }
            TextButton(onClick = { model.askDelete(debt) }) { Text("Delete") }
        }
    }
}

@Composable
private fun Menu(model: AppModel) {
    var open by remember { mutableStateOf(false) }
    var choosingCurrency by rememberSaveable { mutableStateOf(false) }
    val save = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        uri?.let(model::writeBackup)
    }
    val restore = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let(model::readBackup)
    }
    Box {
        IconButton(onClick = { open = true }) { Icon(painterResource(R.drawable.ic_more), contentDescription = "Menu") }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            DropdownMenuItem(text = { Text("Currency: ${model.currency}") }, onClick = { open = false; choosingCurrency = true })
            DropdownMenuItem(text = { Text("Save backup") }, onClick = { open = false; save.launch("debt-backup-${LocalDate.now()}.json") })
            // Some file apps label JSON files differently, so allow any type and check the contents.
            DropdownMenuItem(text = { Text("Restore backup") }, onClick = { open = false; restore.launch(arrayOf("*/*")) })
        }
    }
    if (choosingCurrency) AlertDialog(
        onDismissRequest = { choosingCurrency = false },
        title = { Text("Currency") },
        text = {
            LazyColumn {
                item { Text("This changes the symbol only. Amounts are not converted.") }
                items(CURRENCIES) { code ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(selected = code == model.currency, onClick = { model.chooseCurrency(code) })
                        TextButton(onClick = { model.chooseCurrency(code) }) { Text(code) }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = { choosingCurrency = false }) { Text("Done") } },
    )
}
