package studio.apps.evidence

import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.evidence.board.BoardState
import studio.apps.evidence.board.boardLine
import studio.kernel.PinId
import studio.script.model.ir.Target
import studio.ui.kit.StudioTheme
import studio.ui.kit.components.QuietButton
import studio.ui.phone.plugin.NightBoard
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The way from the board to the line of the night. What the line looks like is not known here. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], qualifiers = "w360dp-h640dp-mdpi")
internal class BoardLineTest {
    private var lies by mutableStateOf(false)
    private val clue = PinId("P01")
    private val night =
        NightBoard({ lies }, { null }) { open -> QuietButton(THREAD, { open(Target.Pin(clue)) }) }

    @Test
    fun theWayStandsBesideTheNameOnlyWhenSomethingHasATime() {
        val board = BoardState(sampleInventory(TWO))
        var plain = emptyList<String>()
        withShell({ StudioTheme { BoardContent(board) } }) { view -> plain = view.says() }
        withShell({ StudioTheme { BoardContent(board, night = night) } }) { view ->
            assertEquals(plain, view.says())
            lies = true
            view.settleShell()
            assertEquals(listOf(LAY_OUT), view.says() - plain.toSet())
            val way = view.shellNodes().single { LAY_OUT in it.words() && SemanticsActions.OnClick in it.config }
            assertTrue(way.size.height >= FINGER && way.size.width >= FINGER)
            view.press(LAY_OUT)
            assertTrue(night.open)
        }
    }

    @Test
    fun aClueGoesToItsCardAndTheSameButtonLeadsBack() {
        lies = true
        night.open = true
        val asked = mutableListOf<PinId>()
        withShell({ StudioTheme { boardLine(night) { asked += it } } }) { view ->
            view.press(THREAD)
            assertEquals(listOf(clue), asked)
            assertTrue(night.open)
            view.press(AS_KEPT)
            assertTrue(!night.open)
        }
    }

    /** Back leads from the line to the board, not out of the app. */
    @Test
    fun backOnTheLineBringsTheBoard() {
        lies = true
        night.open = true
        withShell({ StudioTheme { boardLine(night) {} } }) { view ->
            (view.context as ComponentActivity).onBackPressedDispatcher.onBackPressed()
            view.settleShell()
            assertTrue(!night.open)
        }
    }

    private fun ComposeView.press(label: String) {
        val button = shellNodes().single { label in it.words() && SemanticsActions.OnClick in it.config }
        assertEquals(true, button.config[SemanticsActions.OnClick].action?.invoke())
        settleShell()
    }

    private fun ComposeView.says() = shellNodes().flatMap { it.words() }

    private fun SemanticsNode.words() =
        config.getOrNull(SemanticsProperties.Text).orEmpty().map { it.text } +
            config.getOrNull(SemanticsProperties.ContentDescription).orEmpty()

    private companion object {
        const val TWO = 2
        const val FINGER = 48
        const val THREAD = "The thread"
        const val LAY_OUT = "Lay out by time"
        const val AS_KEPT = "As I had it"
    }
}
