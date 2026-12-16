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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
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
    Column(
        Modifier.fillMaxSize().padding(inner).verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        MonthsCard(model, monthlyTotals(model.debts, YearMonth.now()))
        Ranking(model, "Who owes me most", people.filter { it.net > 0 }, incoming())
        Ranking(model, "Who I owe most", people.filter { it.net < 0 }, outgoing())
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

/** Grouped bars for each month. Tapping a month shows its exact amounts in the key above the bars. */
@Composable
private fun MonthsCard(model: AppModel, months: List<MonthTotal>) = InsightCard("Last 6 months") {
    var chosen by rememberSaveable { mutableIntStateOf(months.lastIndex) }
    val colors = seriesColors()
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val month = months[chosen]
    val top = axisTop(months.maxOf { maxOf(it.lent, it.borrowed, it.paidBack) })

    Text(month.month.format(DateTimeFormatter.ofPattern("MMMM yyyy")), Modifier.padding(top = 4.dp, bottom = 12.dp), color = muted)
    Key("Lent", model.money(month.lent), colors.lent)
    Key("Borrowed", model.money(month.borrowed), colors.borrowed)
    Key("Paid back", model.money(month.paidBack), colors.paidBack)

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
                    MonthBars(m, top, colors, i == chosen, describe(model, m), Modifier.weight(1f)) { chosen = i }
                }
            }
        }
    }
    Text(
        "Tap a month to see its amounts", Modifier.fillMaxWidth().padding(top = 8.dp),
        style = MaterialTheme.typography.bodySmall, color = muted, textAlign = TextAlign.Center,
    )
}

private fun describe(model: AppModel, m: MonthTotal) =
    "${m.month.format(DateTimeFormatter.ofPattern("MMMM yyyy"))}: lent ${model.money(m.lent)}, " +
        "borrowed ${model.money(m.borrowed)}, paid back ${model.money(m.paidBack)}"

@Composable
private fun MonthBars(
    m: MonthTotal, top: Long, colors: SeriesColors, selected: Boolean, description: String, modifier: Modifier, onClick: () -> Unit,
) {
    val highlight = if (selected) MaterialTheme.colorScheme.onSurface.copy(alpha = 0.07f) else Color.Transparent
    Column(
        modifier.clip(RoundedCornerShape(8.dp)).background(highlight)
            .selectable(selected, onClick = onClick).semantics { contentDescription = description },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Canvas(Modifier.fillMaxWidth().height(176.dp).padding(vertical = 8.dp)) {
            val gap = 2.dp.toPx()
            val bar = minOf(12.dp.toPx(), (size.width - 8.dp.toPx() - 2 * gap) / 3)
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
            m.month.format(DateTimeFormatter.ofPattern("MMM")),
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

/** The five largest balances. Bars are measured against the largest one. */
@Composable
private fun Ranking(model: AppModel, title: String, people: List<PersonGroup>, color: Color) {
    if (people.isEmpty()) return
    val ranked = people.sortedByDescending { abs(it.net) }.take(5)
    InsightCard(title) {
        ranked.forEach { person ->
            Column(Modifier.fillMaxWidth().padding(top = 14.dp)) {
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
