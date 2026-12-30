package studio.surfaces

import android.os.SystemClock
import android.view.MotionEvent
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getAllSemanticsNodes
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.unit.Density
import kotlinx.collections.immutable.toPersistentList
import kotlinx.collections.immutable.toPersistentMap
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.kernel.PinId
import studio.script.model.LexKeys
import studio.script.model.Words
import studio.script.model.ir.ClaimId
import studio.script.model.ir.Target
import studio.script.model.words.P72Words
import studio.surfaces.cross.BoardEditor
import studio.surfaces.cross.CrossState
import studio.surfaces.cross.argumentBoard
import studio.surfaces.cross.identified
import studio.ui.kit.LocalStudioLexicon
import studio.ui.kit.StudioTheme
import studio.ui.testkit.ViewFrames
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** A paper that lies on the board of cross-examination leaves it by a button that he can see, on the smallest phone. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], qualifiers = "w360dp-h568dp-mdpi")
@Suppress("MagicNumber") // Sizes of a phone and of a finger.
internal class OrderTakeOutTest {
    private val frames = ViewFrames()
    private val oak = Target.Pin(PinId("P01"))
    private val elm = Target.Pin(PinId("P02"))
    private val ash = Target.Pin(PinId("P03"))

    @Test
    fun aFingerTakesTheMiddlePaperAwayAndTheGapCloses() =
        board { view ->
            val button = view.takes(ELM).boundsInRoot
            assertTrue(button.width >= 48 && button.height >= 48, "$button")
            view.tap(button.center)
            assertEquals(listOf(oak, ash), editor.current.filled.toList())
            assertEquals(listOf(OAK, ASH), view.taken())
            view.tap(view.takes(OAK).boundsInRoot.center)
            view.tap(view.takes(ASH).boundsInRoot.center)
            assertEquals(emptyList(), view.taken(), "an empty place has nothing to take away")
        }

    @Test
    fun aReaderHearsWhichPaperTheButtonTakesAway() =
        board { view ->
            val button = view.takes(ASH)
            assertEquals(Role.Button, button.config.getOrNull(SemanticsProperties.Role))
            button.activate()
            assertEquals(listOf(oak, elm), editor.current.filled.toList())
        }

    @Test
    fun withTheLargestLettersLongPapersLeaveEveryButtonInReachInEveryLanguage() {
        for (language in listOf("hi-Latn", "hi", "en")) {
            board(language, letters = 2f, names = listOf(OAK, ELM, ASH).map { "$it, $LONG" }, claims = 3) { view ->
                val sure = view.nodes().single { it.label == Words.of(language).text(LexKeys.DECISION_CONFIRM) }
                assertTrue(sure.boundsInRoot.whole(view), "$language: ${sure.boundsInRoot}")
                val button = view.takes(view.taken().first(), language)
                assertTrue(button.boundsInRoot.whole(view), "$language: ${button.boundsInRoot}")
                view.tap(button.boundsInRoot.center)
                assertEquals(listOf(elm, ash), editor.current.filled.toList())
            }
        }
    }

    private lateinit var editor: BoardEditor

    private fun board(
        language: String = "en",
        letters: Float = 1f,
        names: List<String> = listOf(OAK, ELM, ASH),
        claims: Int = 0,
        play: (ComposeView) -> Unit,
    ) {
        val papers = listOf(oak, elm, ash)
        val said = (1..claims).associate { ClaimId("claim$it") to LONG }
        val state = CrossState<ClaimId, Target>(said.keys.toList(), setOf(2, 3))
        papers.forEachIndexed { place, paper -> assertTrue(state.order.set(place, paper)) }
        said.keys.firstOrNull()?.let(state::choose)
        editor = BoardEditor(state)
        val rows = papers.zip(names).identified().toPersistentList()
        frames.mount { view ->
            view.setContent {
                StudioTheme(reduceMotion = true) {
                    CompositionLocalProvider(
                        LocalStudioLexicon provides Words.of(language),
                        LocalDensity provides Density(LocalDensity.current.density, letters),
                    ) { argumentBoard(ArgumentSample.CALLS, said.toPersistentMap(), editor, rows) {} }
                }
            }
            play(view)
        }
    }

    private fun ComposeView.nodes(): List<SemanticsNode> {
        frames.advance(SETTLE)
        val root = getChildAt(0) as RootForTest
        root.measureAndLayoutForTest()
        return root.semanticsOwner.getAllSemanticsNodes(mergingEnabled = true)
    }

    private fun ComposeView.takes(
        name: String,
        language: String = "en",
    ): SemanticsNode {
        val all = nodes().filter { it.clickable }
        val wanted = Words.of(language).text(P72Words.TAKE, "paper" to name)
        return all.singleOrNull { it.description == wanted } ?: error("no '$wanted' in ${all.map { it.description }}")
    }

    /** The papers that lie there, by the name that he reads on each. */
    private fun ComposeView.taken(): List<String> =
        nodes()
            .filter { SemanticsActions.CustomActions in it.config }
            .map { it.label.substringAfter(". ") }

    private fun Rect.whole(view: ComposeView) =
        height >= 48 && width >= 48 && top >= 0 && left >= 0 && bottom <= view.height && right <= view.width

    private fun ComposeView.tap(at: Offset) {
        for (action in listOf(MotionEvent.ACTION_DOWN, MotionEvent.ACTION_UP)) {
            val now = SystemClock.uptimeMillis()
            val event = MotionEvent.obtain(now, now, action, at.x, at.y, 0)
            dispatchTouchEvent(event)
            event.recycle()
        }
        frames.advance(SETTLE)
    }

    private companion object {
        const val OAK = "Oak"
        const val ELM = "Elm"
        const val ASH = "Ash"
        const val LONG = "the delivery note that the night porter signed at the gate"
        const val SETTLE = 64L
    }
}
