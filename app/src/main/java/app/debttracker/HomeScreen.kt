package app.debttracker

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.LocalDate
import java.util.Currency
import kotlin.math.abs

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
        topBar = {
            TopAppBar(title = { Text("Debt Tracker", fontWeight = FontWeight.SemiBold) }, actions = { Menu(model) })
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { model.form = FormTarget(null) },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
            ) {
                Icon(painterResource(R.drawable.ic_add), contentDescription = null)
                Text("Add debt", Modifier.padding(start = 12.dp))
            }
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { inner ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(inner),
            state = list,
            // The space at the bottom keeps the last person clear of the Add button.
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 96.dp),
            // Rows sit almost together so they read as one list.
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            item {
                BalanceCard(model, overdue = model.debts.count { it.overdue(today) })
                Spacer(Modifier.height(20.dp))
            }
            item {
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                    Filter.entries.forEachIndexed { i, f ->
                        SegmentedButton(
                            selected = model.filter == f,
                            onClick = { model.filter = f },
                            shape = SegmentedButtonDefaults.itemShape(i, Filter.entries.size),
                            label = { Text(f.label) },
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
            }
            if (groups.isEmpty()) item {
                Text(
                    if (model.debts.isEmpty()) "No debts yet. Tap “Add debt” to record the first one." else "Nothing to show here.",
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 56.dp),
                    textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            itemsIndexed(groups, key = { _, g -> g.name.lowercase() }) { i, group ->
                val top = if (i == 0) 20.dp else 4.dp
                val bottom = if (i == groups.lastIndex) 20.dp else 4.dp
                PersonRow(model, group, today, RoundedCornerShape(top, top, bottom, bottom))
            }
        }
    }
}

@Composable
private fun BalanceCard(model: AppModel, overdue: Int) {
    val owed = totalLeft(model.debts, Direction.LENT)
    val owing = totalLeft(model.debts, Direction.BORROWED)
    val net = owed - owing
    val soft = Color(0xFFB9D6C8)
    val mint = Color(0xFF8FE0B9)
    val peach = Color(0xFFFFBE9E)
    Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(28.dp), color = Color(0xFF124D37), contentColor = Color.White) {
        Column(Modifier.padding(24.dp)) {
            Text(
                when {
                    net > 0 -> "Overall, you are owed"
                    net < 0 -> "Overall, you owe"
                    else -> "You are all even"
                },
                color = soft,
            )
            Text(
                model.money(abs(net)),
                maxLines = 1,
                autoSize = TextAutoSize.StepBased(minFontSize = 20.sp, maxFontSize = 44.sp),
                fontWeight = FontWeight.SemiBold,
                lineHeight = 52.sp,
            )
            if (owed > 0 || owing > 0) Row(
                Modifier.fillMaxWidth().padding(top = 16.dp).height(8.dp), horizontalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                if (owed > 0) Box(Modifier.weight(owed.toFloat()).fillMaxSize().background(mint, CircleShape))
                if (owing > 0) Box(Modifier.weight(owing.toFloat()).fillMaxSize().background(peach, CircleShape))
            }
            Row(Modifier.padding(top = 16.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Part("Owed to me", model.money(owed), mint, soft, Modifier.weight(1f))
                Part("I owe", model.money(owing), peach, soft, Modifier.weight(1f))
            }
            if (overdue > 0) Text(
                if (overdue == 1) "1 debt is overdue" else "$overdue debts are overdue",
                Modifier.padding(top = 16.dp).background(Color.White.copy(alpha = 0.12f), CircleShape).padding(horizontal = 12.dp, vertical = 6.dp),
                color = peach,
                style = MaterialTheme.typography.labelLarge,
            )
        }
    }
}

@Composable
private fun Part(label: String, amount: String, dot: Color, soft: Color, modifier: Modifier) {
    Column(modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(8.dp).background(dot, CircleShape))
            Text(label, Modifier.padding(start = 8.dp), color = soft, style = MaterialTheme.typography.bodyMedium)
        }
        Text(amount, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun PersonRow(model: AppModel, group: PersonGroup, today: LocalDate, shape: RoundedCornerShape) {
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val small = MaterialTheme.typography.bodyMedium
    val open = group.shown.filter { !it.settled }
    val nextDue = open.mapNotNull { it.due }.minOrNull()
    val late = nextDue != null && nextDue < today
    Surface(onClick = { model.person = group.name }, Modifier.fillMaxWidth(), shape = shape, color = MaterialTheme.colorScheme.surfaceContainerLow) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Avatar(group.name)
            Column(Modifier.weight(1f)) {
                Text(group.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    when {
                        nextDue != null -> (if (late) "Overdue since " else "Due ") + formatDate(nextDue)
                        open.isEmpty() -> "Paid back in full"
                        open.size == 1 -> open.single().note.ifEmpty { "1 open debt" }
                        else -> "${open.size} open debts"
                    },
                    style = small, color = if (late) outgoing() else muted, maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
            }
            if (group.net == 0L) Text(if (open.isEmpty()) "Settled" else "All even", style = small, color = muted)
            else Column(horizontalAlignment = Alignment.End) {
                val color = if (group.net > 0) incoming() else outgoing()
                Text(model.money(abs(group.net)), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = color)
                Text(if (group.net > 0) "owes you" else "you owe", style = small, color = muted)
            }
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
            DropdownMenuItem(text = { Text("Currency: ${CURRENCIES[model.currency]} ${model.currency}") }, onClick = { open = false; choosingCurrency = true })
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
                items(CURRENCIES.toList()) { (code, symbol) ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(selected = code == model.currency, onClick = { model.chooseCurrency(code) })
                        TextButton(onClick = { model.chooseCurrency(code) }) {
                            Text("$symbol  ${Currency.getInstance(code).displayName}")
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = { choosingCurrency = false }) { Text("Done") } },
    )
}
