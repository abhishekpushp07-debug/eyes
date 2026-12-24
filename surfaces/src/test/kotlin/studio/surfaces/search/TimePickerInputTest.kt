package studio.surfaces.search

import android.view.KeyEvent
import android.view.View.MeasureSpec
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.focus.FocusManager
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getAllSemanticsNodes
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextRange
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.kernel.StoryDate
import studio.ui.kit.StudioTheme
import studio.ui.testkit.ViewFrames
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class TimePickerInputTest {
    private val frames = ViewFrames()
    private lateinit var focus: FocusManager
    private val day = StoryDate(YEAR, ONE, ONE)
    private var window by mutableStateOf(TimeSearch(day))
    private val controls = TimeControls(setOf(day), { _, _ -> ZERO }, { window = it }, { it.name }, { it.toString() })

    @Test
    fun directEntryChecksTheClockAndTheOtherEndpointBeforeApplying() {
        mounted { view ->
            view.press("START  00:00")
            view.enter("2400", "START")
            assertTrue(view.button("Confirm").config.contains(SemanticsProperties.Disabled))
            assertEquals(TimeSearch(day), window)
            view.enter("1800", "START")
            view.press("Confirm")
            assertEquals(EVENING, window.start)
            view.press("END  23:59")
            view.enter("17:59", "END")
            assertTrue(view.button("Confirm").config.contains(SemanticsProperties.Disabled))
            view.enter("18:15", "END")
            view.press("Confirm")
            assertEquals(TimeSearch(day, EVENING, EVENING + QUARTER), window)
            view.press("START  18:00")
            view.enter("7.30", "START")
            view.press("Back")
            assertEquals(EVENING, window.start)
        }
    }

    @Test
    fun keyboardDoneReadsTheFinalEditEvenBeforeAnotherFrame() {
        mounted { view ->
            view.press("START  00:00")
            view.editAndFinish("25:30")
            val field = view.nodes().single { it.config.getOrNull(SemanticsActions.SetText) != null }
            assertEquals("25:30", field.config[SemanticsProperties.EditableText].text)
            assertEquals(FIRST_MINUTE, window.start)
            view.editAndFinish("730")
            view.button("START  07:30")
            assertEquals(MORNING, window.start)
        }
    }

    @Test
    fun restoringFocusAfterAResizeKeepsThePendingEditAndCursor() {
        mounted { view ->
            view.press("END  23:59")
            view.enter("18:15", "END")
            val editor = view.nodes().single { it.config.getOrNull(SemanticsActions.SetText) != null }
            assertTrue(view.button("Back").boundsInRoot.width >= TOUCH)
            assertTrue(view.button("Confirm").boundsInRoot.width >= TOUCH)
            assertTrue(editor.config[SemanticsActions.SetSelection].action?.invoke(ONE, ONE, false) == true)
            focus.clearFocus()
            val resized = view.nodes(HEIGHT, WIDTH).single { it.config.getOrNull(SemanticsActions.SetText) != null }
            assertEquals("18:15", resized.config[SemanticsProperties.EditableText].text)
            assertTrue(resized.config[SemanticsActions.RequestFocus].action?.invoke() == true)
            val restored = view.nodes().single { it.config.getOrNull(SemanticsActions.SetText) != null }
            assertTrue(restored.config[SemanticsProperties.Focused])
            assertEquals(TextRange(ONE), restored.config[SemanticsProperties.TextSelectionRange])
            assertEquals(LAST_MINUTE, window.end)
            view.press("Confirm")
            assertEquals(EVENING + QUARTER, window.end)
        }
    }

    @Test
    fun bothRowsExposeFourFullSizeStepsWithTheirUnit() {
        mounted { view ->
            val buttons = view.nodes().filter { it.config.contains(SemanticsActions.OnClick) }
            for (label in listOf("-10 min", "-1 min", "+1 min", "+10 min")) {
                val steps =
                    buttons.filter { label in it.config.getOrNull(SemanticsProperties.ContentDescription).orEmpty() }
                assertEquals(TWO, steps.size)
                assertTrue(steps.all { it.boundsInRoot.width >= TOUCH && it.boundsInRoot.height >= TOUCH })
            }
        }
    }

    private fun ComposeView.editAndFinish(value: String) {
        val field = nodes().single { it.config.getOrNull(SemanticsActions.SetText) != null }
        assertTrue(field.config[SemanticsActions.SetText].action?.invoke(AnnotatedString(value)) == true)
        assertTrue(field.config[SemanticsActions.OnImeAction].action?.invoke() == true)
    }

    @Test
    fun aFocusedHandleMovesByKeyboardAndRoundsScreenReaderProgressToMinutes() {
        mounted { view ->
            val start = view.handle("START")
            assertTrue(start.config[SemanticsActions.RequestFocus].action?.invoke() == true)
            view.nodes()
            val right = KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_DPAD_RIGHT)
            assertTrue(view.getChildAt(ZERO).dispatchKeyEvent(right))
            assertEquals(ONE, window.start)
            val progress = view.handle("START").config[SemanticsActions.SetProgress].action
            assertTrue(progress?.invoke(EVENING + FRACTION) == true)
            assertEquals(EVENING.inc(), window.start)
            val stop = view.handle("END").config[SemanticsActions.SetProgress].action
            assertTrue(stop?.invoke(EVENING.toFloat()) == true)
            assertEquals(window.start, window.end)
        }
    }

    private fun mounted(check: (ComposeView) -> Unit) {
        frames.mount { view ->
            view.setContent {
                focus = LocalFocusManager.current
                StudioTheme(dark = false, textScale = SCALE) { TimeStrip(window, controls) }
            }
            check(view)
        }
    }

    private fun ComposeView.enter(
        text: String,
        label: String,
    ) {
        val field = nodes().single { it.config.getOrNull(SemanticsActions.SetText) != null }
        assertTrue(label in field.config[SemanticsProperties.ContentDescription])
        assertTrue(field.config[SemanticsActions.SetText].action?.invoke(AnnotatedString(text)) == true)
    }

    private fun ComposeView.handle(label: String): SemanticsNode =
        nodes().single {
            it.config.getOrNull(SemanticsActions.SetProgress) != null &&
                label in it.config.getOrNull(SemanticsProperties.ContentDescription).orEmpty()
        }

    private fun ComposeView.press(text: String) {
        val button = button(text)
        assertTrue(button.config[SemanticsActions.OnClick].action?.invoke() == true)
    }

    private fun ComposeView.button(text: String): SemanticsNode =
        nodes().single { node ->
            node.config
                .getOrNull(SemanticsProperties.Text)
                .orEmpty()
                .any { it.text == text }
        }

    private fun ComposeView.nodes(
        w: Int = WIDTH,
        h: Int = HEIGHT,
    ): List<SemanticsNode> {
        repeat(FRAMES) {
            frames.advance(FRAME_MS)
            measure(
                MeasureSpec.makeMeasureSpec(w, MeasureSpec.EXACTLY),
                MeasureSpec.makeMeasureSpec(h, MeasureSpec.EXACTLY),
            )
            layout(ZERO, ZERO, w, h)
            (getChildAt(ZERO) as RootForTest).measureAndLayoutForTest()
        }
        return (getChildAt(ZERO) as RootForTest).semanticsOwner.getAllSemanticsNodes(true)
    }

    private companion object {
        const val ZERO = 0
        const val ONE = 1
        const val TWO = 2
        const val YEAR = 2024
        const val WIDTH = 320
        const val HEIGHT = 640
        const val TOUCH = 48f
        const val FRAMES = 4
        const val FRAME_MS = 16L
        const val MORNING = 450
        const val EVENING = 1_080
        const val QUARTER = 15
        const val FRACTION = 0.6f
        const val SCALE = 1.3f
    }
}
