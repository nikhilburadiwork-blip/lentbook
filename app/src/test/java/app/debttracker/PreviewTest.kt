package app.debttracker

import android.graphics.Bitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import org.junit.Rule
import org.junit.Test
import org.junit.rules.ExternalResource
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.time.LocalDate

/** Draws the README pictures from sample data, into app/build/screenshots. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "en-rUS-w393dp-h851dp-xhdpi")
class PreviewTest {
    // Runs before the app opens, so it starts with these debts.
    @get:Rule(order = 0) val sampleData = object : ExternalResource() {
        override fun before() {
            val today = LocalDate.now()
            Store(RuntimeEnvironment.getApplication()).use {
                it.replaceAll(
                    listOf(
                        Debt(
                            person = "Alex", direction = Direction.LENT, cents = 250000, date = today.minusDays(40),
                            due = today.minusDays(5), note = "Concert tickets",
                            payments = listOf(Payment(0, 100000, today.minusDays(12))),
                        ),
                        Debt(
                            person = "Alex", direction = Direction.LENT, cents = 60000, date = today.minusDays(70), note = "Train fare",
                            payments = listOf(Payment(0, 60000, today.minusDays(50))),
                        ),
                        Debt(
                            person = "Maya", direction = Direction.BORROWED, cents = 80000, date = today.minusDays(6),
                            due = today.plusDays(20), note = "Groceries",
                        ),
                        Debt(person = "Jordan Lee", direction = Direction.LENT, cents = 420000, date = today.minusDays(20), note = "Laptop repair", payments = listOf(Payment(0, 140000, today.minusDays(3)))),
                        Debt(person = "Maya", direction = Direction.BORROWED, cents = 300000, date = today.minusDays(100), note = "Rent", payments = listOf(Payment(0, 180000, today.minusDays(65)), Payment(0, 120000, today.minusDays(35)))),
                        Debt(person = "Jordan Lee", direction = Direction.LENT, cents = 180000, date = today.minusDays(130), note = "Books", payments = listOf(Payment(0, 180000, today.minusDays(95)))),
                        Debt(person = "Priya", direction = Direction.BORROWED, cents = 45500, date = today.minusDays(2), note = "Dinner"),
                        Debt(person = "Sam", direction = Direction.LENT, cents = 80000, date = today.minusDays(15), note = "Shoes"),
                        Debt(person = "Sam", direction = Direction.LENT, cents = 50000, date = today.minusDays(25), note = "Lunch"),
                    ),
                    expenses = listOf(
                        Expense(category = "Appliances", cents = 3200000, date = today.minusDays(34), note = "Fridge"),
                        Expense(category = "Home", cents = 1850000, date = today.minusDays(9), note = "Kitchen paint"),
                        Expense(category = "Home", cents = 640000, date = today.minusDays(38), note = "Plumbing"),
                        Expense(category = "Bills", cents = 214000, date = today.minusDays(4), note = "Electricity"),
                    ),
                )
                it.saveContact(Contact("Alex", "+91 98765 43210", "alex@example.com"))
            }
        }
    }
    @get:Rule(order = 1) val ui = createAndroidComposeRule<MainActivity>()

    private fun shot(name: String) {
        val file = File("build/screenshots/$name.png").apply { parentFile!!.mkdirs() }
        val image = ui.onRoot().captureToImage().asAndroidBitmap()
        file.outputStream().use { image.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test fun light() {
        shot("preview-home")
        ui.onNodeWithText("Alex").performClick()
        shot("preview-person")
        ui.onNodeWithText("Record payback").performClick()
        shot("preview-payback")
        ui.activityRule.scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
        ui.waitForIdle()
        ui.activityRule.scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
        ui.waitForIdle()
        ui.onNodeWithText("I lent").performClick()
        shot("add-new-person")
        ui.onNodeWithText("Maya").performClick()
        ui.onNodeWithText("500", substring = true).performClick()
        shot("preview-add")
        ui.activityRule.scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
        ui.waitForIdle()
        ui.onNodeWithText("Expenses").performClick()
        shot("preview-expenses")
        ui.onNodeWithText("Add expense").performClick()
        ui.onNodeWithText("Home").performClick()
        shot("add-expense")
        ui.activityRule.scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
        ui.waitForIdle()
        ui.onNodeWithText("Insights").performClick()
        shot("preview-insights")
        ui.onNodeWithContentDescription("Period: Last 6 months").performClick()
        ui.onNodeWithText("${LocalDate.now().year}").performClick()
        ui.onNodeWithText("Jordan Lee").performScrollTo().performClick()
        shot("insights-year-person")
        ui.onNodeWithText("Settings").performClick()
        shot("preview-settings")
    }

    // Draws onto pictures, because Robolectric cannot write real PDF files.
    @Test fun statement() {
        val debts = Store(RuntimeEnvironment.getApplication()).use { it.all() }
        val pages = mutableListOf<Bitmap>()
        fun draw(list: List<Debt>) = drawStatement("Everyone", list, "INR", LocalDate.now()) {
            pages += Bitmap.createBitmap(PAGE_WIDTH * 2, PAGE_HEIGHT * 2, Bitmap.Config.ARGB_8888).apply { eraseColor(android.graphics.Color.WHITE) }
            android.graphics.Canvas(pages.last()).apply { scale(2f, 2f) }
        }
        draw(debts)
        org.junit.Assert.assertEquals(1, pages.size)
        draw((1..12).flatMap { n -> debts.map { it.copy(person = it.person + " " + n, note = it.note + " with a long note that does not fit in the column") } })
        listOf("preview-statement" to 0, "statement-long-2" to 2).forEach { (name, i) ->
            File("build/screenshots/$name.png").apply { parentFile!!.mkdirs() }.outputStream().use { pages[i].compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
    }

    @Test fun payAll() {
        ui.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("Sam"))
        ui.onNodeWithText("Sam").performClick()
        shot("pay-all-person")
        ui.onNodeWithText("Record payback for all").performClick()
        ui.onNodeWithText("Half").performClick()
        shot("pay-all-form")
    }

    @Test @Config(qualifiers = "+night") fun dark() {
        shot("preview-dark")
        ui.onNodeWithText("Insights").performClick()
        shot("dark-insights")
    }
}
