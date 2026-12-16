package app.debttracker

import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate

data class Backup(
    val currency: String, val debts: List<Debt>, val contacts: List<Contact> = emptyList(), val expenses: List<Expense> = emptyList(),
) {

    fun toJson(): String = JSONObject()
        .put("app", APP)
        .put("version", 3)
        .put("currency", currency)
        .put("debts", JSONArray(debts.map { d ->
            JSONObject()
                .put("person", d.person)
                .put("direction", d.direction.name)
                .put("cents", d.cents)
                .put("date", d.date.toString())
                .put("due", d.due?.toString() ?: "")
                .put("note", d.note)
                .put("payments", JSONArray(d.payments.map { p ->
                    JSONObject().put("cents", p.cents).put("date", p.date.toString())
                }))
        }))
        .put("contacts", JSONArray(contacts.map { JSONObject().put("name", it.name).put("phone", it.phone).put("email", it.email) }))
        .put("expenses", JSONArray(expenses.map {
            JSONObject().put("category", it.category).put("cents", it.cents).put("date", it.date.toString()).put("note", it.note)
        }))
        .toString(2)

    companion object {
        private const val APP = "debt-tracker"

        /** Returns null unless the whole file is a valid backup, so a bad file never replaces good data. */
        fun fromJson(text: String): Backup? = runCatching {
            val root = JSONObject(text)
            require(root.getString("app") == APP && root.getInt("version") in 1..3)
            val currency = root.getString("currency")
            require(currency in CURRENCIES)
            // Version 1 files have no contacts.
            val contacts = root.optJSONArray("contacts")?.objects().orEmpty().map { c ->
                Contact(c.getString("name"), c.getString("phone"), c.getString("email")).also { require(it.name.isNotBlank()) }
            }
            // Files before version 3 have no expenses.
            val expenses = root.optJSONArray("expenses")?.objects().orEmpty().map { e ->
                Expense(0, e.getString("category"), e.getLong("cents"), LocalDate.parse(e.getString("date")), e.getString("note"))
                    .also { require(it.category.isNotBlank() && it.cents > 0) }
            }
            Backup(currency, root.getJSONArray("debts").objects().map { d ->
                Debt(
                    person = d.getString("person"),
                    direction = Direction.valueOf(d.getString("direction")),
                    cents = d.getLong("cents"),
                    date = LocalDate.parse(d.getString("date")),
                    due = d.getString("due").ifEmpty { null }?.let(LocalDate::parse),
                    note = d.getString("note"),
                    payments = d.getJSONArray("payments").objects().map { p ->
                        Payment(0, p.getLong("cents"), LocalDate.parse(p.getString("date")))
                    },
                ).also { debt ->
                    require(debt.person.isNotBlank() && debt.cents > 0 && debt.left >= 0)
                    require(debt.payments.all { it.cents > 0 })
                }
            }, contacts, expenses)
        }.getOrNull()

        private fun JSONArray.objects() = (0 until length()).map { getJSONObject(it) }
    }
}
