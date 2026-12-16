package app.debttracker

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

@Composable
fun DebtForm(model: AppModel, existing: Debt?) {
    var direction by rememberSaveable { mutableStateOf(existing?.direction ?: Direction.LENT) }
    var person by rememberSaveable { mutableStateOf(existing?.person ?: "") }
    var amount by rememberSaveable { mutableStateOf(existing?.let { plainAmount(it.cents) } ?: "") }
    var date by rememberSaveable { mutableStateOf(existing?.date ?: LocalDate.now()) }
    var due by rememberSaveable { mutableStateOf(existing?.due) }
    var note by rememberSaveable { mutableStateOf(existing?.note ?: "") }
    var problem by rememberSaveable { mutableStateOf<String?>(null) }

    FormScreen(if (existing == null) "Add debt" else "Edit debt", onBack = { model.form = null }) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(direction == Direction.LENT, { direction = Direction.LENT }, label = { Text("I lent money") })
            FilterChip(direction == Direction.BORROWED, { direction = Direction.BORROWED }, label = { Text("I borrowed money") })
        }
        OutlinedTextField(
            value = person,
            onValueChange = { person = it.take(80) },
            modifier = Modifier.fillMaxWidth(),
            label = { Text("Person") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
        )
        val matches = model.people.filter { it.contains(person.trim(), ignoreCase = true) && it != person }
        if (matches.isNotEmpty()) Row(
            Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            matches.take(8).forEach { name -> SuggestionChip(onClick = { person = name }, label = { Text(name) }) }
        }
        OutlinedTextField(
            value = amount,
            onValueChange = { amount = it },
            modifier = Modifier.fillMaxWidth(),
            label = { Text("Amount (${model.currency})") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        )
        DateField("Date", date) { date = it }
        DateField("Due date (optional)", due, onClear = { due = null }) { due = it }
        OutlinedTextField(
            value = note,
            onValueChange = { note = it.take(200) },
            modifier = Modifier.fillMaxWidth(),
            label = { Text("Note (optional)") },
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
        )
        problem?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        Button(
            onClick = {
                val cents = parseAmount(amount)
                problem = debtProblem(person, cents, date, due, existing?.paid ?: 0)
                if (problem == null) model.saveDebt(
                    Debt(existing?.id ?: 0, person, direction, cents!!, date, due, note)
                )
            },
            modifier = Modifier.fillMaxWidth(),
        ) { Text("Save") }
    }
}

@Composable
fun PaybackForm(model: AppModel, debt: Debt) {
    var amount by rememberSaveable { mutableStateOf(plainAmount(debt.left)) }
    var date by rememberSaveable { mutableStateOf(LocalDate.now()) }
    var problem by rememberSaveable { mutableStateOf<String?>(null) }

    FormScreen("Record payback", onBack = { model.paying = null }) {
        Text(
            (if (debt.direction == Direction.LENT) "${debt.person} pays you back. " else "You pay ${debt.person} back. ") +
                "${model.money(debt.left)} is outstanding."
        )
        OutlinedTextField(
            value = amount,
            onValueChange = { amount = it; problem = null },
            modifier = Modifier.fillMaxWidth(),
            label = { Text("Amount (${model.currency})") },
            singleLine = true,
            isError = problem != null,
            supportingText = problem?.let { { Text(it) } },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        )
        DateField("Date", date) { date = it }
        Button(
            onClick = {
                val cents = parseAmount(amount)
                problem = paybackProblem(cents, debt.left)
                if (problem == null) model.savePayback(debt, cents!!, date)
            },
            modifier = Modifier.fillMaxWidth(),
        ) { Text("Save") }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FormScreen(title: String, onBack: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    BackHandler(onBack = onBack)
    Scaffold(topBar = {
        TopAppBar(
            title = { Text(title) },
            navigationIcon = {
                IconButton(onClick = onBack) { Icon(painterResource(R.drawable.ic_back), contentDescription = "Back") }
            },
        )
    }) { inner ->
        Column(
            Modifier.padding(inner).consumeWindowInsets(inner).imePadding()
                .verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            content = content,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DateField(label: String, value: LocalDate?, onClear: (() -> Unit)? = null, onPick: (LocalDate) -> Unit) {
    var picking by rememberSaveable { mutableStateOf(false) }
    Column {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { picking = true }) { Text(value?.let(::formatDate) ?: "Choose date") }
            if (value != null && onClear != null) TextButton(onClick = onClear) { Text("Clear") }
        }
    }
    if (picking) {
        // The picker works in UTC, so convert in UTC both ways to keep the day unchanged.
        val start = (value ?: LocalDate.now()).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        val state = rememberDatePickerState(initialSelectedDateMillis = start)
        DatePickerDialog(
            onDismissRequest = { picking = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { onPick(Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate()) }
                    picking = false
                }) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { picking = false }) { Text("Cancel") } },
        ) { DatePicker(state) }
    }
}
