package app.debttracker

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import java.math.BigDecimal
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import kotlin.math.abs

data class MonthTotal(val month: YearMonth, val lent: Long, val borrowed: Long, val paidBack: Long)

/** Totals for [count] months up to and including [last], oldest first. */
fun monthlyTotals(debts: List<Debt>, last: YearMonth, count: Int = 6): List<MonthTotal> =
    (count - 1 downTo 0).map { back ->
        val month = last.minusMonths(back.toLong())
        fun started(direction: Direction) =
            debts.filter { it.direction == direction && YearMonth.from(it.date) == month }.sumOf { it.cents }
        MonthTotal(
            month, started(Direction.LENT), started(Direction.BORROWED),
            debts.flatMap { it.payments }.filter { YearMonth.from(it.date) == month }.sumOf { it.cents },
        )
    }

/** The smallest of 1, 2, 4 or 10 times a power of ten that covers [cents], so half of it is a round number too. */
fun axisTop(cents: Long): Long {
    var unit = 100L
    while (true) {
        for (step in listOf(1, 2, 4)) if (unit * step >= cents) return unit * step
        unit *= 10
    }
}

/** A short amount for the chart's scale: 1.5K, 2L (lakh) and 3Cr (crore) in rupees, or K and M elsewhere. */
fun shortMoney(cents: Long, currency: String): String {
    val units = if (currency == "INR") listOf(1_00_00_000L to "Cr", 1_00_000L to "L", 1_000L to "K")
    else listOf(1_000_000L to "M", 1_000L to "K")
    val (size, suffix) = units.firstOrNull { cents >= it.first * 100 } ?: (1L to "")
    val number = BigDecimal.valueOf(cents, 2).divide(BigDecimal(size)).stripTrailingZeros().toPlainString()
    return "${CURRENCIES[currency]}$number$suffix"
}

/** Every year in which something was lent, borrowed, or paid back, newest first. */
fun yearsOf(debts: List<Debt>): List<Int> =
    debts.flatMap { d -> d.payments.map { it.date.year } + d.date.year }.distinct().sortedDescending()

private class SeriesColors(val lent: Color, val borrowed: Color, val paidBack: Color)

// Checked for contrast on the card colour and for telling apart with colour blindness, in both modes.
@Composable
private fun seriesColors() =
    if (isSystemInDarkTheme()) SeriesColors(Color(0xFF3FB384), Color(0xFFD9733F), Color(0xFF5B93EE))
    else SeriesColors(Color(0xFF17794F), Color(0xFFE0703A), Color(0xFF3D7FE0))

@Composable
fun InsightsScreen(model: AppModel, inner: PaddingValues) {
    if (model.debts.isEmpty()) {
        Text(
            "Add a debt and your monthly totals will show here.",
            Modifier.fillMaxWidth().padding(inner).padding(horizontal = 32.dp, vertical = 96.dp),
            textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        return
    }
    val people = groupByPerson(model.debts, Filter.ALL)
    // A null year means the last 6 months; a null person means everyone.
    var year by rememberSaveable { mutableStateOf<Int?>(null) }
    var picked by rememberSaveable { mutableStateOf<String?>(null) }
    val person = people.firstOrNull { it.name.equals(picked, ignoreCase = true) }?.name
    val debts = model.debts.filter { person == null || it.person.equals(person, ignoreCase = true) }
    val scroll = rememberScrollState()
    val scope = rememberCoroutineScope()
    // The chart is at the top, so go there to show what changed.
    val pick = { name: String -> picked = name.takeIf { it != person }; scope.launch { scroll.animateScrollTo(0) }; Unit }
    Column(
        Modifier.fillMaxSize().padding(inner).verticalScroll(scroll).padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Choice("Period", year?.toString() ?: RECENT, listOf(RECENT) + yearsOf(model.debts).map { it.toString() }, year != null) {
                year = it.toIntOrNull()
            }
            Choice("Person", person ?: EVERYONE, listOf(EVERYONE) + people.map { it.name }, person != null) { name ->
                picked = name.takeIf { it != EVERYONE }
            }
        }
        val months = year?.let { monthlyTotals(debts, YearMonth.of(it, 12), 12) } ?: monthlyTotals(debts, YearMonth.now())
        MonthsCard(model, person ?: EVERYONE, year?.toString() ?: RECENT, months)
        Ranking(model, "Who owes me most", people.filter { it.net > 0 }, incoming(), person, pick)
        Ranking(model, "Who I owe most", people.filter { it.net < 0 }, outgoing(), person, pick)
    }
}

private const val RECENT = "Last 6 months"
private const val EVERYONE = "Everyone"

/** A button showing the current choice, which opens a list to change it. */
@Composable
private fun Choice(label: String, value: String, options: List<String>, filtered: Boolean, onPick: (String) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        FilterChip(
            selected = filtered,
            onClick = { open = true },
            label = { Text(value, Modifier.widthIn(max = 130.dp), maxLines = 1, overflow = TextOverflow.Ellipsis) },
            trailingIcon = { Icon(painterResource(R.drawable.ic_down), contentDescription = null, Modifier.size(18.dp)) },
            modifier = Modifier.semantics { contentDescription = "$label: $value" },
        )
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            options.forEach { DropdownMenuItem(text = { Text(it) }, onClick = { open = false; onPick(it) }) }
        }
    }
}

@Composable
private fun InsightCard(title: String, content: @Composable ColumnScope.() -> Unit) =
    Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surfaceContainerLow) {
        Column(Modifier.padding(20.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            content()
        }
    }

/** Grouped bars for each month. The key above them has the totals, or one month's amounts after tapping it. */
@Composable
private fun MonthsCard(model: AppModel, who: String, period: String, months: List<MonthTotal>) = InsightCard(who) {
    var chosen by rememberSaveable(period) { mutableStateOf<Int?>(null) }
    val colors = seriesColors()
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val month = chosen?.let(months::get)
    val shown = month?.let(::listOf) ?: months
    val top = axisTop(months.maxOf { maxOf(it.lent, it.borrowed, it.paidBack) })

    Text(month?.month?.format(DateTimeFormatter.ofPattern("MMMM yyyy")) ?: "$period, total", Modifier.padding(top = 4.dp, bottom = 12.dp), color = muted)
    Key("Lent", model.money(shown.sumOf { it.lent }), colors.lent)
    Key("Borrowed", model.money(shown.sumOf { it.borrowed }), colors.borrowed)
    Key("Paid back", model.money(shown.sumOf { it.paidBack }), colors.paidBack)

    Row(Modifier.padding(top = 20.dp)) {
        // Half a line taller than the plot at each end, so each label sits level with its line.
        Column(
            Modifier.width(48.dp).height(176.dp).clearAndSetSemantics {}, verticalArrangement = Arrangement.SpaceBetween,
        ) {
            listOf(top, top / 2, 0L).forEach {
                Text(shortMoney(it, model.currency), style = MaterialTheme.typography.labelSmall, color = muted, maxLines = 1)
            }
        }
        val grid = MaterialTheme.colorScheme.outlineVariant
        Box(Modifier.weight(1f)) {
            Canvas(Modifier.fillMaxWidth().height(176.dp).padding(vertical = 8.dp)) {
                for (f in listOf(0f, 0.5f, 1f)) drawLine(grid, Offset(0f, size.height * f), Offset(size.width, size.height * f), 1.dp.toPx())
            }
            Row {
                months.forEachIndexed { i, m ->
                    MonthBars(m, top, colors, i == chosen, describe(model, m), months.size > 6, Modifier.weight(1f)) {
                        chosen = i.takeIf { it != chosen }
                    }
                }
            }
        }
    }
    Text(
        if (month == null) "Tap a month to see its amounts" else "Tap the month again for the total", Modifier.fillMaxWidth().padding(top = 8.dp),
        style = MaterialTheme.typography.bodySmall, color = muted, textAlign = TextAlign.Center,
    )
}

private fun describe(model: AppModel, m: MonthTotal) =
    "${m.month.format(DateTimeFormatter.ofPattern("MMMM yyyy"))}: lent ${model.money(m.lent)}, " +
        "borrowed ${model.money(m.borrowed)}, paid back ${model.money(m.paidBack)}"

@Composable
private fun MonthBars(
    m: MonthTotal, top: Long, colors: SeriesColors, selected: Boolean, description: String, narrow: Boolean, modifier: Modifier, onClick: () -> Unit,
) {
    val highlight = if (selected) MaterialTheme.colorScheme.onSurface.copy(alpha = 0.07f) else Color.Transparent
    Column(
        modifier.clip(RoundedCornerShape(8.dp)).background(highlight)
            .selectable(selected, onClick = onClick).semantics { contentDescription = description },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Canvas(Modifier.fillMaxWidth().height(176.dp).padding(vertical = 8.dp)) {
            val gap = 2.dp.toPx()
            val bar = minOf(12.dp.toPx(), (size.width - (if (narrow) 4 else 8).dp.toPx() - 2 * gap) / 3)
            var x = (size.width - 3 * bar - 2 * gap) / 2
            for ((cents, color) in listOf(m.lent to colors.lent, m.borrowed to colors.borrowed, m.paidBack to colors.paidBack)) {
                if (cents > 0) {
                    // Never thinner than 2dp, so a small amount beside a large one is still visible.
                    val tall = maxOf(2.dp.toPx(), size.height * (cents.toFloat() / top))
                    val round = CornerRadius(minOf(4.dp.toPx(), tall))
                    val shape = RoundRect(Rect(Offset(x, size.height - tall), Size(bar, tall)), topLeft = round, topRight = round)
                    drawPath(Path().apply { addRoundRect(shape) }, color)
                }
                x += bar + gap
            }
        }
        Text(
            m.month.format(DateTimeFormatter.ofPattern(if (narrow) "MMMMM" else "MMM")),
            Modifier.padding(bottom = 8.dp).clearAndSetSemantics {},
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
            color = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
        )
    }
}

@Composable
private fun Key(label: String, amount: String, color: Color) =
    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(10.dp).background(color, CircleShape))
        Text(label, Modifier.padding(start = 10.dp).weight(1f), color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(amount, fontWeight = FontWeight.SemiBold)
    }

/** The five largest balances now. Tapping one shows only that person in the chart, and again shows everyone. Bars are measured against the largest one. */
@Composable
private fun Ranking(model: AppModel, title: String, people: List<PersonGroup>, color: Color, selected: String?, onPick: (String) -> Unit) {
    if (people.isEmpty()) return
    val ranked = people.sortedByDescending { abs(it.net) }.take(5)
    InsightCard(title) {
        ranked.forEach { person ->
            val on = person.name == selected
            val highlight = if (on) MaterialTheme.colorScheme.onSurface.copy(alpha = 0.07f) else Color.Transparent
            Column(
                Modifier.fillMaxWidth().padding(top = 6.dp).clip(RoundedCornerShape(8.dp)).background(highlight)
                    .selectable(on) { onPick(person.name) }.padding(vertical = 8.dp, horizontal = 6.dp),
            ) {
                Row(Modifier.padding(bottom = 6.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(person.name, Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(model.money(abs(person.net)), fontWeight = FontWeight.SemiBold)
                }
                LinearProgressIndicator(
                    progress = { abs(person.net).toFloat() / abs(ranked.first().net) },
                    modifier = Modifier.fillMaxWidth().height(8.dp).clearAndSetSemantics {},
                    color = color, trackColor = Color.Transparent, drawStopIndicator = {},
                )
            }
        }
    }
}
