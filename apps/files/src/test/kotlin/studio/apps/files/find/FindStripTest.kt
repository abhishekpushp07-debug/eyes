package studio.apps.files.find

import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View.MeasureSpec
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.input.InputModeManager
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getAllSemanticsNodes
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.text.AnnotatedString
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.find.Finds
import studio.script.model.Words
import studio.ui.kit.LocalStudioLexicon
import studio.ui.kit.StudioTheme
import studio.ui.kit.components.QuietButton
import studio.ui.testkit.ViewFrames
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import androidx.compose.ui.input.key.KeyEvent as KeyPress

/** The strip as somebody uses it who hears it and has a keyboard. Every button is found by the name it says. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class FindStripTest {
    private val frames = ViewFrames()
    private val paper = Finds.paper(listOf("The gate was shut.", "Nobody came.", "The gate again, the gate."))
    private val kept = mutableListOf<String>()

    @Test
    fun bothArrowsDoWhatTheySayAndEveryStepIsToldOnce() =
        strip { view ->
            val line = view.line().id
            view.write("gate")
            assertEquals(listOf("1 of 3"), view.told())
            view.press("Next place")
            assertEquals(listOf("2 of 3"), view.told())
            view.press("Previous place")
            view.press("Previous place")
            assertEquals(listOf("3 of 3"), view.told())
            // A line that is new on the screen is not read out by itself. This one was there before the first word.
            assertEquals(line, view.line().id)
        }

    @Test
    fun aKeyboardGoesFromPlaceToPlace() =
        strip { view ->
            view.write("gate")
            view.key("Next place")
            view.key("Next place")
            assertEquals(listOf("3 of 3"), view.told())
            view.key("Previous place")
            assertEquals(listOf("2 of 3"), view.told())
        }

    @Test
    fun nothingFoundIsToldAndCanBeKept() =
        strip { view ->
            view.write("boat")
            assertEquals(listOf("“boat” appears nowhere"), view.told())
            assertEquals(emptyList(), view.named("Next place") + view.named("Previous place"))
            view.press("Keep")
            assertEquals(listOf("boat"), kept)
            view.press("Close the search")
            assertEquals(emptyList(), view.told() + view.named("Keep"))
        }

    /** Nothing leads anywhere before there is somewhere to go. */
    @Test
    fun aSingleWayHasNoArrowsAndAnEmptyFieldNothingToClose() =
        strip { view ->
            assertEquals(emptyList(), view.named("Close the search"))
            view.write("Nobody")
            assertEquals(listOf("1 of 1"), view.told())
            assertEquals(emptyList(), view.named("Next place") + view.named("Previous place"))
            assertEquals(1, view.named("Close the search").size)
        }

    @Test
    fun whoTypesOnStaysWhereHeStandsInThePaper() =
        strip { view ->
            view.write("the")
            view.press("Next place")
            assertEquals(listOf("2 of 3"), view.told())
            view.write("the gate")
            assertEquals(listOf("2 of 3"), view.told())
        }

    @Test
    fun aTouchOnTheRailGoesToTheNearestPlace() =
        strip { view ->
            view.write("gate")
            view.touch(WIDTH - EDGE, HEIGHT - EDGE)
            assertEquals(listOf("2 of 3"), view.told())
            view.touch(WIDTH - EDGE, HEIGHT / 2 - EDGE)
            assertEquals(listOf("1 of 3"), view.told())
        }

    private fun ComposeView.touch(
        x: Float,
        y: Float,
    ) {
        for (action in listOf(MotionEvent.ACTION_DOWN, MotionEvent.ACTION_UP)) {
            val event = MotionEvent.obtain(FRAME_MS, FRAME_MS, action, x, y, ORIGIN)
            dispatchTouchEvent(event)
            event.recycle()
        }
        frames.advance(SETTLE_MS)
    }

    private fun strip(check: (ComposeView) -> Unit) =
        frames.mount { view ->
            view.setContent {
                CompositionLocalProvider(
                    LocalStudioLexicon provides Words.of("en"),
                    LocalInputModeManager provides Keys,
                ) {
                    StudioTheme(reduceMotion = true) {
                        findable(
                            Searched(paper, EmptyCoroutineContext),
                            { QuietButton("Keep", { kept += it.words }) },
                        ) {}
                    }
                }
            }
            check(view)
        }

    private fun ComposeView.write(words: String) {
        val field = nodes().single { SemanticsActions.SetText in it.config }
        assertTrue(assertNotNull(field.config[SemanticsActions.SetText].action)(AnnotatedString(words)))
        frames.advance(SETTLE_MS)
    }

    private fun ComposeView.press(name: String) {
        assertTrue(assertNotNull(named(name).single().config[SemanticsActions.OnClick].action)())
        frames.advance(SETTLE_MS)
    }

    private fun ComposeView.key(name: String) {
        assertTrue(assertNotNull(named(name).single().config[SemanticsActions.RequestFocus].action)())
        frames.advance(SETTLE_MS)
        for (action in listOf(KeyEvent.ACTION_DOWN, KeyEvent.ACTION_UP)) {
            root().sendKeyEvent(KeyPress(KeyEvent(action, KeyEvent.KEYCODE_ENTER)))
        }
        frames.advance(SETTLE_MS)
    }

    private fun ComposeView.named(name: String): List<SemanticsNode> =
        nodes().filter { node ->
            val said = node.config.getOrNull(SemanticsProperties.ContentDescription).orEmpty()
            SemanticsActions.OnClick in node.config && name in said + node.texts()
        }

    /** The one line that speaks by itself, and waits until the reader has finished. */
    private fun ComposeView.line(): SemanticsNode =
        nodes()
            .single { SemanticsProperties.LiveRegion in it.config }
            .also { assertEquals(LiveRegionMode.Polite, it.config[SemanticsProperties.LiveRegion]) }

    private fun ComposeView.told(): List<String> = line().texts()

    private fun SemanticsNode.texts() = config.getOrNull(SemanticsProperties.Text).orEmpty().map { it.text }

    private fun ComposeView.root() = getChildAt(ORIGIN) as RootForTest

    private fun ComposeView.nodes(): List<SemanticsNode> {
        frames.advance(FRAME_MS)
        measure(
            MeasureSpec.makeMeasureSpec(WIDTH, MeasureSpec.EXACTLY),
            MeasureSpec.makeMeasureSpec(HEIGHT, MeasureSpec.EXACTLY),
        )
        layout(ORIGIN, ORIGIN, WIDTH, HEIGHT)
        root().measureAndLayoutForTest()
        val nodes = root().semanticsOwner.getAllSemanticsNodes(mergingEnabled = true)
        return nodes.filterNot { it.boundsInRoot.isEmpty }
    }

    /** A button takes the focus as soon as a key was pressed. Here nobody has touched the screen. */
    private object Keys : InputModeManager {
        override val inputMode = InputMode.Keyboard

        override fun requestInputMode(inputMode: InputMode) = inputMode == InputMode.Keyboard
    }

    private companion object {
        const val ORIGIN = 0
        const val WIDTH = 360
        const val HEIGHT = 640
        const val EDGE = 10f
        const val FRAME_MS = 16L
        const val SETTLE_MS = 64L
    }
}
