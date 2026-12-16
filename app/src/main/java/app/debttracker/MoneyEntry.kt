package app.debttracker

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.text.NumberFormat

/** The amount, large and centred, with one-tap amounts below. Each [shortcuts] entry is a label and what it fills in. */
@Suppress("DEPRECATION") // The newer text field keeps its own copy of the text, which the one-tap amounts would have to sync.
@Composable
fun AmountEntry(model: AppModel, amount: String, shortcuts: List<Pair<String, String>>, onChange: (String) -> Unit) {
    val focus = remember { FocusRequester() }
    // Long amounts use smaller text so they stay on one line.
    val size = when {
        amount.length <= 8 -> 52.sp
        amount.length <= 11 -> 38.sp
        else -> 26.sp
    }
    val style = MaterialTheme.typography.displayMedium.copy(
        fontSize = size, lineHeight = 60.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface,
    )
    val faint = MaterialTheme.colorScheme.onSurfaceVariant
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Row(
            // The whole row opens the keyboard, not just the digits.
            Modifier.fillMaxWidth().clickable(remember { MutableInteractionSource() }, indication = null) { focus.requestFocus() }
                .padding(vertical = 12.dp),
            horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(CURRENCIES.getValue(model.currency), Modifier.padding(end = 4.dp), style = style, color = faint)
            BasicTextField(
                value = amount,
                onValueChange = { onChange(it.take(18)) },
                modifier = Modifier.width(IntrinsicSize.Min).focusRequester(focus).semantics { contentDescription = "Amount" },
                textStyle = style,
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                decorationBox = { field ->
                    Box {
                        if (amount.isEmpty()) Text("0", style = style, color = faint.copy(alpha = 0.6f))
                        field()
                    }
                },
            )
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)) {
            shortcuts.forEach { (label, value) -> SuggestionChip(onClick = { onChange(value) }, label = { Text(label) }) }
        }
    }
}

/** Round amounts that suit the currency. */
fun roundAmounts(currency: String): List<Pair<String, String>> =
    (if (currency == "INR") listOf(100, 500, 1000, 2000) else listOf(10, 20, 50, 100)).map {
        CURRENCIES.getValue(currency) + NumberFormat.getIntegerInstance().format(it) to it.toString()
    }

/** A row of people to pick from, starting with "New" for someone who is not in the list. */
@Composable
fun PersonPicker(people: List<String>, chosen: String?, onNew: () -> Unit, onPick: (String) -> Unit) {
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        PickerItem("New", selected = chosen == null, onNew) {
            Box(Modifier.size(52.dp).background(MaterialTheme.colorScheme.surfaceVariant, CircleShape), contentAlignment = Alignment.Center) {
                Icon(painterResource(R.drawable.ic_add), contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        people.forEach { name ->
            PickerItem(name, selected = name.equals(chosen, ignoreCase = true), { onPick(name) }) { Avatar(name, 52.dp) }
        }
    }
}

@Composable
private fun PickerItem(name: String, selected: Boolean, onClick: () -> Unit, picture: @Composable () -> Unit) {
    Column(
        Modifier.width(76.dp).clip(RoundedCornerShape(16.dp)).selectable(selected, onClick = onClick).padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier.border(2.dp, if (selected) MaterialTheme.colorScheme.primary else Color.Transparent, CircleShape).padding(4.dp),
        ) { picture() }
        Text(
            name, Modifier.padding(top = 4.dp),
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
            color = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center, maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
    }
}
