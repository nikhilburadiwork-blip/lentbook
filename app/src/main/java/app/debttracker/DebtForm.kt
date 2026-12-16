package app.debttracker

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

private val FieldShape = RoundedCornerShape(16.dp)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DebtForm(model: AppModel, target: FormTarget) {
    val existing = target.debt
    var direction by rememberSaveable { mutableStateOf(existing?.direction ?: Direction.LENT) }
    var person by rememberSaveable { mutableStateOf(existing?.person ?: target.person) }
    var amount by rememberSaveable { mutableStateOf(existing?.let { plainAmount(it.cents) } ?: "") }
    var date by rememberSaveable { mutableStateOf(existing?.date ?: LocalDate.now()) }
    var due by rememberSaveable { mutableStateOf(existing?.due) }
    var note by rememberSaveable { mutableStateOf(existing?.note ?: "") }
    var problem by rememberSaveable { mutableStateOf<String?>(null) }

    FormScreen(
        title = if (existing == null) "Add debt" else "Edit debt",
        problem = problem,
        onBack = { model.form = null },
        onSave = {
            val cents = parseAmount(amount)
            problem = debtProblem(person, cents, date, due, existing?.paid ?: 0)
            if (problem == null) model.saveDebt(Debt(existing?.id ?: 0, person, direction, cents!!, date, due, note))
        },
    ) {
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
            SegmentedButton(
                direction == Direction.LENT, { direction = Direction.LENT }, SegmentedButtonDefaults.itemShape(0, 2), label = { Text("I lent") },
            )
            SegmentedButton(
                direction == Direction.BORROWED, { direction = Direction.BORROWED }, SegmentedButtonDefaults.itemShape(1, 2), label = { Text("I borrowed") },
            )
        }
        AmountField(model, amount) { amount = it; problem = null }
        OutlinedTextField(
            value = person,
            onValueChange = { person = it.take(80); problem = null },
            modifier = Modifier.fillMaxWidth(),
            label = { Text("Person") },
            singleLine = true,
            shape = FieldShape,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
        )
        val matches = model.people.filter { it.contains(person.trim(), ignoreCase = true) && it != person }
        if (matches.isNotEmpty()) Row(
            Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            matches.take(8).forEach { name -> SuggestionChip(onClick = { person = name }, label = { Text(name) }) }
        }
        Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            DateField("Date", date, Modifier.weight(1f).fillMaxHeight()) { date = it; problem = null }
            DateField("Due (optional)", due, Modifier.weight(1f).fillMaxHeight(), onClear = { due = null }) { due = it; problem = null }
        }
        OutlinedTextField(
            value = note,
            onValueChange = { note = it.take(200) },
            modifier = Modifier.fillMaxWidth(),
            label = { Text("Note (optional)") },
            shape = FieldShape,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
        )
    }
}

@Composable
fun PaybackForm(model: AppModel, debt: Debt) {
    var amount by rememberSaveable { mutableStateOf(plainAmount(debt.left)) }
    var date by rememberSaveable { mutableStateOf(LocalDate.now()) }
    var problem by rememberSaveable { mutableStateOf<String?>(null) }

    FormScreen(
        title = "Record payback",
        problem = problem,
        onBack = { model.paying = null },
        onSave = {
            val cents = parseAmount(amount)
            problem = paybackProblem(cents, debt.left)
            if (problem == null) model.savePayback(debt, cents!!, date)
        },
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Avatar(debt.person)
            Column {
                Text(
                    if (debt.direction == Direction.LENT) "${debt.person} pays you back" else "You pay ${debt.person} back",
                    style = MaterialTheme.typography.titleMedium,
                )
                Text("${model.money(debt.left)} left to pay", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        AmountField(model, amount) { amount = it; problem = null }
        if (debt.left >= 2) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SuggestionChip(onClick = { amount = plainAmount(debt.left / 2); problem = null }, label = { Text("Half") })
            SuggestionChip(onClick = { amount = plainAmount(debt.left); problem = null }, label = { Text("Full amount") })
        }
        DateField("Date", date, Modifier.fillMaxWidth()) { date = it }
    }
}

@Composable
private fun AmountField(model: AppModel, amount: String, onChange: (String) -> Unit) = OutlinedTextField(
    value = amount,
    onValueChange = onChange,
    modifier = Modifier.fillMaxWidth(),
    label = { Text("Amount (${CURRENCIES[model.currency]})") },
    textStyle = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.SemiBold),
    singleLine = true,
    shape = FieldShape,
    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
)

/** The Save button and any problem stay in view at the bottom, above the keyboard. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FormScreen(
    title: String, problem: String?, onBack: () -> Unit, onSave: () -> Unit, content: @Composable ColumnScope.() -> Unit,
) {
    BackHandler(onBack = onBack)
    Scaffold(
        modifier = Modifier.imePadding(),
        topBar = {
            TopAppBar(
                title = { Text(title) },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(painterResource(R.drawable.ic_back), contentDescription = "Back") }
                },
            )
        },
        bottomBar = {
            Column(
                Modifier.navigationBarsPadding().padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                problem?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                Button(onClick = onSave, Modifier.fillMaxWidth().heightIn(min = 52.dp)) { Text("Save") }
            }
        },
    ) { inner ->
        Column(
            Modifier.fillMaxSize().padding(inner).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            content = content,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DateField(
    label: String, value: LocalDate?, modifier: Modifier, onClear: (() -> Unit)? = null, onPick: (LocalDate) -> Unit,
) {
    var picking by rememberSaveable { mutableStateOf(false) }
    OutlinedCard(onClick = { picking = true }, modifier, shape = FieldShape, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)) {
        Row(Modifier.heightIn(min = 64.dp).padding(start = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f).padding(vertical = 10.dp)) {
                Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(value?.let(::formatDate) ?: "None")
            }
            if (value != null && onClear != null) IconButton(onClick = onClear) {
                Icon(painterResource(R.drawable.ic_close), contentDescription = "Clear due date")
            }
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

@Composable
fun ContactForm(model: AppModel, name: String) {
    val contact = model.contactOf(name)
    var phone by rememberSaveable { mutableStateOf(contact.phone) }
    var email by rememberSaveable { mutableStateOf(contact.email) }
    var problem by rememberSaveable { mutableStateOf<String?>(null) }

    FormScreen(
        title = "Contact details",
        problem = problem,
        onBack = { model.editingContact = null },
        onSave = {
            problem = contactProblem(phone, email)
            if (problem == null) model.saveContact(name, phone, email)
        },
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Avatar(name)
            Text(name, style = MaterialTheme.typography.titleMedium)
        }
        OutlinedTextField(
            value = phone,
            onValueChange = { phone = it.take(30); problem = null },
            modifier = Modifier.fillMaxWidth(),
            label = { Text("Phone (optional)") },
            singleLine = true,
            shape = FieldShape,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
        )
        OutlinedTextField(
            value = email,
            onValueChange = { email = it.take(120); problem = null },
            modifier = Modifier.fillMaxWidth(),
            label = { Text("Email (optional)") },
            singleLine = true,
            shape = FieldShape,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
        )
    }
}
