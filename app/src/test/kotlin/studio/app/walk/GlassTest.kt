package studio.app.walk

import androidx.activity.compose.setContent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

internal class GlassTest : WalkCase() {
    private val pressed = mutableListOf<String>()

    /** The tree knows all five. A finger reaches one of them, and the sheet that lies over another. */
    @Test fun `what is covered or disabled or off the screen cannot be pressed`() =
        stage {
            it.player.activity.setContent { screen() }
            it.player.settle()
            val shown = it.finger.shown
            val free = shown.filter { thing -> Can.PRESS in thing.can }.flatMap(Seen::words)
            assertEquals(listOf(OPEN, SHEET), free)
            assertTrue(shown.any { thing -> thing.says(COVERED) } && shown.none { thing -> thing.says(BELOW) })
            for (name in listOf(COVERED, DISABLED)) {
                assertFailsWith<Lost> { it.finger.press(shown.single { thing -> thing.says(name) }) }
            }
            it.finger.press(shown.single { thing -> thing.says(OPEN) })
            assertEquals(listOf(OPEN), pressed)
        }

    @Composable
    private fun screen() =
        Box(Modifier.fillMaxSize()) {
            thing(COVERED, Modifier.align(Alignment.BottomCenter))
            Column {
                thing(OPEN)
                thing(DISABLED, enabled = false)
                Spacer(Modifier.height(FAR.dp))
                thing(BELOW)
            }
            thing(SHEET, Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(HIGH.dp))
        }

    @Composable
    private fun thing(
        name: String,
        modifier: Modifier = Modifier,
        enabled: Boolean = true,
    ) = BasicText(name, modifier.clickable(enabled) { pressed.add(name) }.height(ROW.dp))

    private companion object {
        const val OPEN = "open"
        const val COVERED = "covered"
        const val DISABLED = "disabled"
        const val BELOW = "below"
        const val SHEET = "sheet"
        const val ROW = 48
        const val HIGH = 300
        const val FAR = 2_000
    }
}
