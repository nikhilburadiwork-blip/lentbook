package app.debttracker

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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import kotlin.math.abs

@Composable
fun HomeScreen(model: AppModel, list: LazyListState, inner: PaddingValues) {
    val today = LocalDate.now()
    val groups = groupByPerson(model.debts, model.filter)
    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(inner),
        state = list,
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 24.dp),
        // Rows sit almost together so they read as one list.
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        item {
            BalanceCard(model, overdue = model.debts.count { it.overdue(today) })
            Row(Modifier.padding(vertical = 14.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                QuickAdd("I lent", incoming(), Modifier.weight(1f)) { model.form = FormTarget(null, direction = Direction.LENT) }
                QuickAdd("I borrowed", outgoing(), Modifier.weight(1f)) { model.form = FormTarget(null, direction = Direction.BORROWED) }
            }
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
                if (model.debts.isEmpty()) "No debts yet. Tap “I lent” or “I borrowed” to record the first one." else "Nothing to show here.",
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

@Composable
private fun QuickAdd(label: String, color: Color, modifier: Modifier, onClick: () -> Unit) =
    Surface(onClick, modifier, shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surfaceContainerLow) {
        Row(Modifier.heightIn(min = 60.dp).padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(painterResource(R.drawable.ic_add), contentDescription = null, tint = color)
            Text(label, Modifier.padding(start = 10.dp), style = MaterialTheme.typography.titleMedium)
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
