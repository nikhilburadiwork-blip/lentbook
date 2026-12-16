package app.debttracker

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.text.TextPaint
import android.text.TextUtils
import java.io.ByteArrayOutputStream
import java.time.LocalDate
import kotlin.math.abs

/** One row per debt and one per payback. Phone numbers and emails are left out, as these files get shared. */
fun csvOf(debts: List<Debt>, currency: String): String {
    val rows = mutableListOf(listOf("Person", "Type", "Date", "Amount", "Currency", "Note", "Due date", "Amount left"))
    for (d in debts.sortedWith(compareBy({ it.person.lowercase() }, { it.date }))) {
        val lent = d.direction == Direction.LENT
        rows += listOf(
            csvText(d.person), if (lent) "Lent" else "Borrowed", "${d.date}", plainAmount(d.cents), currency,
            csvText(d.note), d.due?.toString() ?: "", plainAmount(d.left),
        )
        for (p in d.payments) rows += listOf(
            csvText(d.person), if (lent) "Paid back to me" else "Paid back by me", "${p.date}", plainAmount(p.cents), currency,
            csvText(d.note), "", "",
        )
    }
    return csvFile(rows)
}

private fun csvFile(rows: List<List<String>>): String {
    // The mark at the start tells Excel the file is UTF-8, so names in any language show correctly.
    return "﻿" + rows.joinToString("") { row -> row.joinToString(",", postfix = "\r\n", transform = ::csvCell) }
}

fun expensesCsvOf(expenses: List<Expense>, currency: String): String {
    val rows = listOf(listOf("Date", "Category", "Amount", "Currency", "Note")) + expenses.sortedBy { it.date }.map {
        listOf("${it.date}", csvText(it.category), plainAmount(it.cents), currency, csvText(it.note))
    }
    return csvFile(rows)
}

/** Stops a spreadsheet from running text such as "=1+1" as a formula. */
private fun csvText(text: String) = if (text.firstOrNull() in listOf('=', '+', '-', '@')) "'$text" else text

private fun csvCell(text: String) =
    if (text.any { it in ",\"\r\n" }) "\"" + text.replace("\"", "\"\"") + "\"" else text

const val PAGE_WIDTH = 595
const val PAGE_HEIGHT = 842

fun pdfOf(title: String, debts: List<Debt>, currency: String, today: LocalDate): ByteArray {
    val document = PdfDocument()
    try {
        var page: PdfDocument.Page? = null
        drawStatement(
            title, debts, currency, today,
            newPage = { n ->
                page?.let(document::finishPage)
                document.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, n).create()).also { page = it }.canvas
            },
        )
        page?.let(document::finishPage)
        return ByteArrayOutputStream().also(document::writeTo).toByteArray()
    } finally {
        document.close()
    }
}

/** Draws an A4 statement. [newPage] is given the page number and returns the page to draw on. */
fun drawStatement(title: String, debts: List<Debt>, currency: String, today: LocalDate, newPage: (Int) -> Canvas) {
    val left = 40f
    val right = PAGE_WIDTH - 40f
    val detailsX = 125f
    val amountX = 440f
    val green = Color.rgb(23, 105, 74)
    val rust = Color.rgb(168, 68, 31)
    val ink = Color.rgb(23, 32, 27)
    val grey = Color.rgb(85, 98, 91)
    val line = Paint().apply { color = Color.rgb(214, 222, 217); strokeWidth = 1f }
    fun money(cents: Long) = formatMoney(cents, currency)

    var number = 1
    var canvas = newPage(number)
    var y = 64f

    fun text(value: String, x: Float, size: Float, color: Int = ink, bold: Boolean = false, end: Boolean = false, width: Float = 600f) {
        val paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = size
            this.color = color
            typeface = if (bold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
            textAlign = if (end) Paint.Align.RIGHT else Paint.Align.LEFT
        }
        canvas.drawText(TextUtils.ellipsize(value, paint, width, TextUtils.TruncateAt.END).toString(), x, y, paint)
    }
    fun footer() {
        y = PAGE_HEIGHT - 28f
        text("Page $number", right, 9f, grey, end = true)
    }
    /** Moves to a new page unless [height] still fits on this one. */
    fun need(height: Float) {
        if (y + height <= PAGE_HEIGHT - 56f) return
        footer()
        canvas = newPage(++number)
        y = 56f
    }

    text("Debt statement", left, 22f, green, bold = true)
    y += 20f
    text("$title, ${formatDate(today)}", left, 11f, grey, width = right - left)
    y += 34f
    val owed = totalLeft(debts, Direction.LENT)
    val owing = totalLeft(debts, Direction.BORROWED)
    val columns = listOf(left, left + 172f, left + 344f)
    val net = owed - owing
    listOf("Owed to me", "I owe", if (net >= 0) "Overall, owed to me" else "Overall, I owe").forEachIndexed { i, s -> text(s, columns[i], 10f, grey) }
    y += 18f
    text(money(owed), columns[0], 14f, green, bold = true, width = 165f)
    text(money(owing), columns[1], 14f, rust, bold = true, width = 165f)
    text(money(abs(net)), columns[2], 14f, ink, bold = true, width = 165f)
    y += 34f

    for (person in groupByPerson(debts, Filter.ALL)) {
        need(90f)
        canvas.drawLine(left, y - 16f, right, y - 16f, line)
        y += 6f
        text(person.name, left, 14f, bold = true, width = 270f)
        when {
            person.net > 0 -> text("owes me ${money(person.net)}", right, 12f, green, bold = true, end = true)
            person.net < 0 -> text("I owe ${money(-person.net)}", right, 12f, rust, bold = true, end = true)
            else -> text("settled", right, 12f, grey, end = true)
        }
        y += 20f
        text("Date", left, 9f, grey)
        text("Details", detailsX, 9f, grey)
        text("Amount", amountX, 9f, grey, end = true)
        text("Left", right, 9f, grey, end = true)
        y += 16f
        for (d in person.shown.sortedBy { it.date }) {
            need(if (d.due == null) 18f else 32f)
            val kind = if (d.direction == Direction.LENT) "Lent" else "Borrowed"
            text(formatDate(d.date), left, 10f)
            text(if (d.note.isEmpty()) kind else "$kind: ${d.note}", detailsX, 10f, width = 205f)
            text(money(d.cents), amountX, 10f, end = true)
            text(if (d.settled) "Settled" else money(d.left), right, 10f, if (d.settled) grey else ink, bold = !d.settled, end = true)
            d.due?.takeIf { !d.settled }?.let {
                y += 13f
                text((if (d.overdue(today)) "Overdue since " else "Due ") + formatDate(it), detailsX, 9f, if (d.overdue(today)) rust else grey)
            }
            y += 16f
            for (p in d.payments) {
                need(16f)
                text(formatDate(p.date), left, 10f, grey)
                text("Paid back", detailsX, 10f, grey)
                text("- ${money(p.cents)}", amountX, 10f, grey, end = true)
                y += 16f
            }
            y += 4f
        }
        y += 20f
    }
    footer()
}
