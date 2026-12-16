package app.debttracker

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.LocalDate
import kotlin.math.abs

/** Everything between me and one person: the balance, each debt, and its history. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PersonScreen(model: AppModel, group: PersonGroup) {
    BackHandler { model.person = null }
    Scaffold(snackbarHost = { Messages(model) }, topBar = {
        TopAppBar(
            title = {},
            navigationIcon = {
                IconButton(onClick = { model.person = null }) { Icon(painterResource(R.drawable.ic_back), contentDescription = "Back") }
            },
            actions = {
                TextButton(onClick = { model.form = FormTarget(null, group.name) }) { Text("Add debt") }
                PersonMenu(model, group.name)
            },
        )
    }) { inner ->
        LazyColumn(
            Modifier.fillMaxSize().padding(inner),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item { Header(model, group) }
            items(group.shown.sortedBy { it.settled }, key = { it.id }) { DebtCard(model, it, LocalDate.now()) }
        }
    }
}

@Composable
private fun Header(model: AppModel, group: PersonGroup) {
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    Column(Modifier.fillMaxWidth().padding(bottom = 12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Avatar(group.name, 72.dp)
        Text(group.name, Modifier.padding(top = 12.dp), style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
        if (group.net == 0L) Text("You are all even", color = muted)
        else {
            Text(
                model.money(abs(group.net)),
                color = if (group.net > 0) incoming() else outgoing(),
                maxLines = 1,
                autoSize = TextAutoSize.StepBased(minFontSize = 18.sp, maxFontSize = 36.sp),
                lineHeight = 44.sp,
                fontWeight = FontWeight.SemiBold,
            )
            Text(if (group.net > 0) "owes you" else "you owe", color = muted)
        }
        ContactDetails(model, model.contactOf(group.name))
        PayAll(model, group)
    }
}

/** One payback for several debts. Money owed each way is kept apart, as a payback only goes one way. */
@Composable
private fun PayAll(model: AppModel, group: PersonGroup) {
    val open = group.shown.filter { !it.settled }.groupBy { it.direction }
    Direction.entries.forEach { direction ->
        val debts = open[direction].orEmpty()
        if (debts.size > 1) Button(onClick = { model.paying = debts }, Modifier.fillMaxWidth().padding(top = 12.dp).heightIn(min = 52.dp)) {
            Text(
                when {
                    open.size == 1 -> "Record payback for all"
                    direction == Direction.LENT -> "Record payback to me"
                    else -> "Record payback by me"
                }
            )
        }
    }
}

/** Tapping the number or address opens the phone's own dialler or mail app; nothing is called or sent from here. */
@Composable
private fun ContactDetails(model: AppModel, contact: Contact) {
    val context = LocalContext.current
    fun open(action: String, scheme: String, value: String, missing: String) {
        runCatching { context.startActivity(Intent(action, Uri.fromParts(scheme, value, null))) }.onFailure { model.message = missing }
    }
    FlowRow(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)) {
        if (contact.phone.isNotEmpty()) AssistChip(
            onClick = { open(Intent.ACTION_DIAL, "tel", contact.phone, "No phone app found") },
            label = { Text(contact.phone) },
            leadingIcon = { Icon(painterResource(R.drawable.ic_phone), contentDescription = "Call", Modifier.size(18.dp)) },
        )
        if (contact.email.isNotEmpty()) AssistChip(
            onClick = { open(Intent.ACTION_SENDTO, "mailto", contact.email, "No email app found") },
            label = { Text(contact.email) },
            leadingIcon = { Icon(painterResource(R.drawable.ic_mail), contentDescription = "Email", Modifier.size(18.dp)) },
        )
    }
    if (contact.phone.isEmpty() && contact.email.isEmpty()) {
        TextButton(onClick = { model.editingContact = contact.name }) { Text("Add phone or email") }
    }
}

@Composable
private fun PersonMenu(model: AppModel, name: String) {
    var open by remember { mutableStateOf(false) }
    val export = rememberExport(model, name)
    Box {
        IconButton(onClick = { open = true }) { Icon(painterResource(R.drawable.ic_more), contentDescription = "Person options") }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            DropdownMenuItem(text = { Text("Edit name, phone, or email") }, onClick = { open = false; model.editingContact = name })
            ExportItems(export) { open = false }
        }
    }
}

@Composable
private fun DebtCard(model: AppModel, debt: Debt, today: LocalDate) {
    val lent = debt.direction == Direction.LENT
    val accent = if (lent) incoming() else outgoing()
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val small = MaterialTheme.typography.bodyMedium
    Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surfaceContainerLow) {
        Column(Modifier.padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    debt.note.ifEmpty { if (lent) "Money lent" else "Money borrowed" },
                    Modifier.weight(1f), style = MaterialTheme.typography.titleMedium,
                )
                DebtMenu(model, debt)
            }
            debt.due?.let {
                val late = debt.overdue(today)
                Text((if (late) "Overdue since " else "Due ") + formatDate(it), style = small, color = if (late) outgoing() else muted)
            }
            LinearProgressIndicator(
                progress = { debt.paid.toFloat() / debt.cents },
                modifier = Modifier.fillMaxWidth().padding(top = 12.dp).height(8.dp),
                color = accent,
                trackColor = MaterialTheme.colorScheme.surfaceVariant,
                drawStopIndicator = {},
            )
            Row(Modifier.padding(top = 8.dp, bottom = 12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("${model.money(debt.paid)} paid back", Modifier.weight(1f), style = small, color = muted)
                Text(
                    if (debt.settled) "Settled" else "${model.money(debt.left)} left",
                    style = small, fontWeight = FontWeight.SemiBold, color = if (debt.settled) muted else accent,
                )
            }
            Event(
                (if (lent) "Lent " else "Borrowed ") + model.money(debt.cents), debt.date, muted,
                first = true, last = debt.payments.isEmpty(),
            )
            debt.payments.forEachIndexed { i, p ->
                Event("Paid back ${model.money(p.cents)}", p.date, accent, first = false, last = i == debt.payments.lastIndex) {
                    IconButton(onClick = { model.askRemove(p) }) {
                        Icon(painterResource(R.drawable.ic_close), contentDescription = "Remove payback", tint = muted)
                    }
                }
            }
            if (!debt.settled) Button(onClick = { model.paying = listOf(debt) }, Modifier.fillMaxWidth().padding(top = 12.dp)) { Text("Record payback") }
        }
    }
}

/** One step in a debt's history, with a dot joined by a line to the steps around it. */
@Composable
private fun Event(text: String, date: LocalDate, dot: Color, first: Boolean, last: Boolean, action: @Composable () -> Unit = {}) {
    val line = MaterialTheme.colorScheme.outlineVariant
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp).drawBehind {
            val x = 5.dp.toPx()
            val middle = size.height / 2
            drawLine(line, Offset(x, if (first) middle else 0f), Offset(x, if (last) middle else size.height), 2.dp.toPx())
            drawCircle(dot, 5.dp.toPx(), Offset(x, middle))
        }.padding(start = 24.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f).padding(vertical = 4.dp)) {
            Text(text, style = MaterialTheme.typography.bodyMedium)
            Text(formatDate(date), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        action()
    }
}

@Composable
private fun DebtMenu(model: AppModel, debt: Debt) {
    var open by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { open = true }) { Icon(painterResource(R.drawable.ic_more), contentDescription = "Debt options") }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            DropdownMenuItem(text = { Text("Edit") }, onClick = { open = false; model.form = FormTarget(debt) })
            DropdownMenuItem(text = { Text("Delete") }, onClick = { open = false; model.askDelete(debt) })
        }
    }
}
