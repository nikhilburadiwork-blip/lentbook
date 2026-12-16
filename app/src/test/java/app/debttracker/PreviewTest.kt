package app.debttracker

import android.graphics.Bitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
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
                            person = "Alex", direction = Direction.LENT, cents = 25000, date = today.minusDays(40),
                            due = today.minusDays(5), note = "Concert tickets",
                            payments = listOf(Payment(0, 10000, today.minusDays(12))),
                        ),
                        Debt(
                            person = "Maya", direction = Direction.BORROWED, cents = 8000, date = today.minusDays(6),
                            due = today.plusDays(20), note = "Groceries",
                        ),
                    )
                )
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
        ui.onAllNodesWithText("Record payback").onFirst().performClick()
        shot("preview-payback")
        ui.activityRule.scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
        ui.onNodeWithText("Add debt").performClick()
        shot("preview-add")
    }

    @Test @Config(qualifiers = "+night") fun dark() = shot("preview-dark")
}
