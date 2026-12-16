package app.debttracker

import android.graphics.Bitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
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
import java.io.File

/** Runs the real screens and the real database on this computer, without a phone. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "en-rUS-w393dp-h851dp-xhdpi")
class AppTest {
    @get:Rule val ui = createAndroidComposeRule<MainActivity>()

    private fun field(label: String) = ui.onNode(hasSetTextAction() and hasText(label))

    private fun shot(name: String) {
        val file = File("build/screenshots/$name.png").apply { parentFile!!.mkdirs() }
        val image = ui.onRoot().captureToImage().asAndroidBitmap()
        file.outputStream().use { image.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private fun add(person: String, amount: String, borrowed: Boolean = false) {
        ui.onNodeWithText("Add debt").performClick()
        if (borrowed) ui.onNodeWithText("I borrowed money").performClick()
        field("Person").performTextInput(person)
        field("Amount (USD)").performTextInput(amount)
        ui.onNodeWithText("Save").performScrollTo().performClick()
    }

    @Test fun addPayBackAndReopen() {
        ui.onNodeWithText("No debts yet", substring = true).assertIsDisplayed()
        ui.onNodeWithText("Add debt").performClick()
        ui.onNodeWithText("Save").performScrollTo().performClick()
        ui.onNodeWithText("Enter a name.").assertIsDisplayed()
        shot("form")
        ui.activityRule.scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }

        add("Sam", "50")
        ui.onNodeWithText("owes you \$50.00").assertIsDisplayed()

        ui.onNodeWithText("Record payback").performClick()
        field("Amount (USD)").performTextReplacement("60")
        ui.onNodeWithText("Save").performClick()
        ui.onNodeWithText("That is more than the amount left.").assertIsDisplayed()
        field("Amount (USD)").performTextReplacement("20.10")
        ui.onNodeWithText("Save").performClick()
        ui.onNodeWithText("\$29.90 left").assertIsDisplayed()

        ui.activityRule.scenario.recreate()
        ui.onNodeWithText("\$29.90 left").assertIsDisplayed()

        add("Priya", "120", borrowed = true)
        ui.onNodeWithText("you owe \$120.00").assertIsDisplayed()
        shot("home")

        val stored = Store(RuntimeEnvironment.getApplication()).use { it.all() }
        assertEquals(listOf(2990L, 12000L), stored.map { it.left })
    }
}
