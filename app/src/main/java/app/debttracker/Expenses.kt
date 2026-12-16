package app.debttracker

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter

/** Money spent that nobody pays back. It is never part of what people owe. */
@Composable
fun ExpensesScreen(model: AppModel, inner: PaddingValues) {
    val expenses = model.expenses
    val months = expenses.sortedWith(compareByDescending<Expense> { it.date }.thenByDescending { it.id }).groupBy { YearMonth.from(it.date) }
    LazyColumn(
        Modifier.fillMaxSize().padding(inner),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        item {
            TotalCard(model)
            Button(
                onClick = { model.expenseForm = ExpenseTarget(null) },
                Modifier.fillMaxWidth().padding(vertical = 14.dp).heightIn(min = 52.dp),
            ) { Text("Add expense") }
        }
        if (expenses.isEmpty()) item {
            Text(
                "No expenses yet. Add money you spent that nobody pays back, like a fridge or home repairs.",
                Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 48.dp),
                textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else item { CategoriesCard(model) }
        months.forEach { (month, list) ->
            item(key = month.toString()) {
                Row(Modifier.padding(start = 4.dp, end = 4.dp, top = 20.dp, bottom = 8.dp)) {
                    val style = MaterialTheme.typography.titleSmall
                    Text(month.format(DateTimeFormatter.ofPattern("MMMM yyyy")), Modifier.weight(1f), style = style, color = MaterialTheme.colorScheme.primary)
                    Text(model.money(list.sumOf { it.cents }), style = style, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            itemsIndexed(list, key = { _, e -> e.id }) { i, expense ->
                val top = if (i == 0) 20.dp else 4.dp
                val bottom = if (i == list.lastIndex) 20.dp else 4.dp
                ExpenseRow(model, expense, RoundedCornerShape(top, top, bottom, bottom))
            }
        }
    }
}

@Composable
private fun TotalCard(model: AppModel) {
    val soft = Color(0xFFB9D6C8)
    val thisMonth = model.expenses.filter { YearMonth.from(it.date) == YearMonth.now() }.sumOf { it.cents }
    Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(28.dp), color = Color(0xFF124D37), contentColor = Color.White) {
        Column(Modifier.padding(24.dp)) {
            Text("Total spent", color = soft)
            Text(
                model.money(model.expenses.sumOf { it.cents }),
                maxLines = 1,
                autoSize = TextAutoSize.StepBased(minFontSize = 20.sp, maxFontSize = 44.sp),
                fontWeight = FontWeight.SemiBold,
                lineHeight = 52.sp,
            )
            Text("${model.money(thisMonth)} this month", Modifier.padding(top = 8.dp), color = soft)
        }
    }
}

/** Every category's total, largest first. Bars are measured against the largest one. */
@Composable
private fun CategoriesCard(model: AppModel) {
    val totals = totalsByCategory(model.expenses)
    Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surfaceContainerLow) {
        Column(Modifier.padding(20.dp)) {
            Text("By category", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            totals.forEach { (category, cents) ->
                Row(Modifier.padding(top = 14.dp, bottom = 6.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(category, Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(model.money(cents), fontWeight = FontWeight.SemiBold)
                }
                LinearProgressIndicator(
                    progress = { cents.toFloat() / totals.first().second },
                    modifier = Modifier.fillMaxWidth().height(8.dp).clearAndSetSemantics {},
                    color = MaterialTheme.colorScheme.primary, trackColor = Color.Transparent, drawStopIndicator = {},
                )
            }
        }
    }
}

@Composable
private fun ExpenseRow(model: AppModel, expense: Expense, shape: RoundedCornerShape) {
    var menu by remember { mutableStateOf(false) }
    val edit = { model.expenseForm = ExpenseTarget(expense) }
    Surface(onClick = edit, Modifier.fillMaxWidth(), shape = shape, color = MaterialTheme.colorScheme.surfaceContainerLow) {
        Row(Modifier.padding(start = 20.dp, top = 10.dp, bottom = 10.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f).padding(end = 12.dp)) {
                Text(
                    expense.note.ifEmpty { expense.category },
                    style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
                Text(
                    listOfNotNull(expense.category.takeIf { expense.note.isNotEmpty() }, formatDate(expense.date)).joinToString(" · "),
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
            }
            Text(model.money(expense.cents), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Box {
                IconButton(onClick = { menu = true }) { Icon(painterResource(R.drawable.ic_more), contentDescription = "Expense options") }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    DropdownMenuItem(text = { Text("Edit") }, onClick = { menu = false; edit() })
                    DropdownMenuItem(text = { Text("Delete") }, onClick = { menu = false; model.askDelete(expense) })
                }
            }
        }
    }
}

@Composable
fun ExpenseForm(model: AppModel, target: ExpenseTarget) {
    val existing = target.expense
    var category by rememberSaveable { mutableStateOf(existing?.category ?: "") }
    var amount by rememberSaveable { mutableStateOf(existing?.let { plainAmount(it.cents) } ?: "") }
    var date by rememberSaveable { mutableStateOf(existing?.date ?: LocalDate.now()) }
    var note by rememberSaveable { mutableStateOf(existing?.note ?: "") }
    var problem by rememberSaveable { mutableStateOf<String?>(null) }

    FormScreen(
        title = if (existing == null) "Add expense" else "Edit expense",
        save = saveLabel(model, amount),
        problem = problem,
        onBack = { model.expenseForm = null },
        onSave = {
            val cents = parseAmount(amount)
            problem = expenseProblem(category, cents)
            if (problem == null) model.saveExpense(Expense(existing?.id ?: 0, category, cents!!, date, note))
        },
    ) {
        AmountEntry(model, amount, roundAmounts(model.currency)) { amount = it; problem = null }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            model.categories.forEach { name ->
                FilterChip(
                    selected = name.equals(category.trim(), ignoreCase = true),
                    onClick = { category = name; problem = null },
                    label = { Text(name) },
                )
            }
        }
        OutlinedTextField(
            value = category,
            onValueChange = { category = it.take(40); problem = null },
            modifier = Modifier.fillMaxWidth(),
            label = { Text("Category") },
            supportingText = { Text("Pick one above or type your own") },
            singleLine = true,
            shape = FieldShape,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
        )
        DateField("Date", date, Modifier.fillMaxWidth()) { date = it }
        OutlinedTextField(
            value = note,
            onValueChange = { note = it.take(200) },
            modifier = Modifier.fillMaxWidth(),
            label = { Text("What was it? (optional)") },
            shape = FieldShape,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
        )
    }
}
