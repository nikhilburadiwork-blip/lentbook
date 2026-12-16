package app.debttracker

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Runs the real screens and the real database on this computer, without a phone. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "en-rUS-w393dp-h851dp-xhdpi")
class AppTest {
    @get:Rule val ui = createAndroidComposeRule<MainActivity>()

    private fun field(label: String) = ui.onNode(hasSetTextAction() and hasText(label))

    private fun amount() = ui.onNode(hasSetTextAction() and hasContentDescription("Amount"))

    private fun save() = ui.onNodeWithText("Save", substring = true).performClick()

    private fun add(person: String, amount: String, button: String) {
        ui.onNodeWithText(button).performClick()
        field("Person").performTextInput(person)
        amount().performTextInput(amount)
        save()
    }

    @Test fun addPayBackAndReopen() {
        ui.onNodeWithText("No debts yet", substring = true).assertIsDisplayed()
        ui.onNodeWithText("I lent").performClick()
        save()
        ui.onNodeWithText("Enter a name.").assertIsDisplayed()
        ui.activityRule.scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }

        add("Sam", "50", "I lent")
        ui.onNodeWithText("owes you").assertIsDisplayed()
        ui.onNodeWithText("Sam").performClick()

        ui.onNodeWithText("Record payback").performClick()
        amount().performTextReplacement("60")
        save()
        ui.onNodeWithText("That is more than the amount left.").assertIsDisplayed()
        amount().performTextReplacement("20.10")
        save()
        ui.onNodeWithText("₹29.90 left").assertIsDisplayed()

        ui.onNodeWithText("Add phone or email").performClick()
        field("Email (optional)").performTextInput("sam")
        save()
        ui.onNodeWithText("Enter a valid email address.").assertIsDisplayed()
        field("Email (optional)").performTextReplacement("sam@example.com")
        save()
        ui.onNodeWithText("sam@example.com").assertIsDisplayed()

        ui.activityRule.scenario.recreate()
        ui.onNodeWithText("₹29.90 left").assertIsDisplayed()

        ui.activityRule.scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
        add("Priya", "120", "I borrowed")
        ui.onNodeWithText("Overall, you owe").assertIsDisplayed()
        ui.onNodeWithText("₹90.10").assertIsDisplayed()

        // Picking someone already in the list, and a one-tap amount.
        ui.onNodeWithText("I lent").performClick()
        ui.onNodeWithText("Sam").performClick()
        ui.onNodeWithText("₹500").performClick()
        ui.onNodeWithText("Save ₹500.00").performClick()

        // An expense never changes what people owe.
        ui.onNodeWithText("Expenses").performClick()
        ui.onNodeWithText("Add expense").performClick()
        amount().performTextInput("30000")
        save()
        ui.onNodeWithText("Choose or type a category.").assertIsDisplayed()
        ui.onNodeWithText("Appliances").performClick()
        field("What was it? (optional)").performTextInput("Fridge")
        save()
        ui.onNodeWithText("Fridge").assertIsDisplayed()
        ui.onNodeWithText("₹30,000.00 this month").assertIsDisplayed()

        ui.onNodeWithText("Insights").performClick()
        ui.onNodeWithText("Who owes me most").assertExists()
        ui.onNodeWithText("₹550.00").assertIsDisplayed()

        // Choosing a person from the list, then everyone again, then a person and a year from the menus.
        ui.onNodeWithText("₹20.10").assertIsDisplayed()
        ui.onNodeWithText("Priya").performScrollTo().performClick()
        ui.onNodeWithContentDescription("Person: Priya").assertIsDisplayed()
        ui.onNodeWithText("₹550.00").assertDoesNotExist()
        ui.onNodeWithContentDescription("Person: Priya").performClick()
        ui.onNodeWithText("Everyone").performClick()
        ui.onNodeWithText("₹550.00").assertIsDisplayed()
        ui.onNodeWithContentDescription("Period: Last 6 months").performClick()
        val year = java.time.LocalDate.now().year
        ui.onNodeWithText("$year").performClick()
        ui.onNodeWithText("$year, total").assertIsDisplayed()
        ui.onNodeWithText("₹550.00").assertIsDisplayed()
        ui.onNodeWithText("Settings").performClick()
        ui.onNodeWithText("Save backup").assertExists()
        ui.activityRule.scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
        ui.onNodeWithText("Overall, you are owed").assertIsDisplayed()

        // One payback for both of Sam's debts: first part of it, then the rest.
        ui.onNodeWithText("Sam").performScrollTo().performClick()
        ui.onNodeWithText("Record payback for all").performClick()
        ui.onNodeWithText("Clears all 2 debts.").assertIsDisplayed()
        amount().performTextReplacement("29.90")
        ui.onNodeWithText("Clears 1 of 2 debts", substring = true).assertIsDisplayed()
        save()
        ui.onNodeWithText("Record payback for all").assertDoesNotExist()
        ui.onNodeWithText("₹500.00 left").assertExists()

        val stored = Store(RuntimeEnvironment.getApplication()).use { it.all() }
        assertEquals(listOf(0L, 12000L, 50000L), stored.map { it.left })
    }
}
