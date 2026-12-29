package studio.ui.phone

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.os.Looper
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.IntState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.unit.dp
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import studio.engine.director.DeadlineState
import studio.engine.director.DirectorState
import studio.engine.director.SpanState
import studio.engine.director.TimePolicy
import studio.kernel.StoryInstant
import studio.script.model.Words
import studio.ui.kit.LocalStudioLexicon
import studio.ui.kit.StudioTheme
import studio.ui.kit.components.LocalHapticPlayer
import studio.ui.phone.clock.Burning
import studio.ui.phone.clock.FuseLine
import studio.ui.phone.clock.LetItPass
import studio.ui.phone.clock.LocalMonotonicMs
import studio.ui.phone.clock.MinuteRing
import studio.ui.phone.clock.burning
import studio.ui.phone.clock.minutes
import studio.ui.phone.clock.passable
import studio.ui.phone.clock.rememberFuse
import studio.ui.phone.clock.rememberStepsLeft
import studio.ui.testkit.ViewFrames
import java.time.Duration
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@Suppress("MagicNumber") // The lengths of a clock and the parts of it.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class FuseTest {
    private val frames = ViewFrames()
    private val clock = shadowOf(Looper.getMainLooper())
    private val words = Words.of("en")
    private val drawn = mutableListOf<Float>()
    private val ticks = mutableListOf<Long>()
    private var composed = 0

    private fun now() = android.os.SystemClock.elapsedRealtime()

    private fun runs(
        totalMs: Long,
        leftMs: Long = totalMs,
    ) = DeadlineState(1, totalMs, leftMs, null, now() + leftMs)

    @Test
    fun aFullDrainComposesNothing() {
        val question = runs(20_000)
        show({
            line(question)
            FuseLine(question, counted())
        }) {
            frames.advance(100)
            val before = composed
            frames.advance(20_000)
            assertEquals(before, composed)
            assertNear(1f, drawn.first())
            assertEquals(0f, drawn.last())
            assertTrue(drawn.size > 900 && drawn == drawn.sortedDescending())
            val seen = drawn.size
            frames.advance(5_000)
            assertEquals(seen, drawn.size, "Nothing is drawn after the end")
        }
    }

    @Test
    fun aLineThatComesLateShowsWhatIsLeft() {
        val question = runs(20_000)
        clock.idleFor(Duration.ofSeconds(12))
        show({ line(question) }) {
            assertNear(0.4f, drawn.first())
        }
    }

    @Test
    fun itStopsWithTheAppAndGoesOnFromThere() {
        val question = mutableStateOf(runs(20_000))
        var left: IntState? = null
        show({
            line(question.value)
            left = question.value.run { rememberStepsLeft(Burning(totalMs, remainingMs, untilMs), 1_000) }
        }) {
            frames.advance(5_000)
            question.value = DeadlineState(1, 20_000, 15_000, null)
            frames.advance(60_000)
            assertNear(0.75f, drawn.last())
            question.value = runs(20_000, 15_000)
            frames.advance(5_000)
            assertNear(0.5f, drawn.last())
            val seen = drawn.size
            val steps = left?.intValue
            clock.idleFor(Duration.ofSeconds(5))
            assertEquals(seen, drawn.size, "An app without frames draws nothing")
            assertEquals(steps, left?.intValue, "and counts nothing")
            frames.advance(100)
            assertNear(0.25f, drawn.last())
        }
    }

    @Test
    fun reducedMotionStepsInTenths() {
        val question = runs(20_000)
        show({ line(question) }, still = true) {
            frames.advance(21_000)
            assertEquals((10 downTo 0).map { it / 10f }, drawn.distinct())
        }
    }

    @Test
    fun tenTicksInTheLastMinuteAndFiveInTheLastFiveSeconds() {
        val question = mutableStateOf(runs(90_000))
        val end = now() + 90_000
        show({ FuseLine(question.value) }) {
            frames.advance(100_000)
            assertEquals(listOf(60, 45, 30, 20, 10, 5, 4, 3, 2, 1), ticks.map { near(end - it) })
            ticks.clear()
            question.value = runs(20_000)
            frames.advance(12_000)
            assertEquals(1, ticks.size, "Twenty seconds do not begin with a tick")
            // Behind another app no frame comes. What he missed there is not made up for.
            clock.idleFor(Duration.ofMillis(5_500))
            frames.advance(10_000)
            assertEquals(3, ticks.size)
            ticks.clear()
            question.value = DeadlineState(1, 20_000, 4_000, null)
            frames.advance(10_000)
            assertEquals(emptyList(), ticks)
        }
    }

    @Test
    fun theLastFifthHasASignBesidesItsColour() {
        val question = mutableStateOf(DeadlineState(1, 20_000, 4_100, null))
        show({ FuseLine(question.value) }) { view ->
            val before = view.rows(view.pixels())
            question.value = DeadlineState(1, 20_000, 4_000, null)
            frames.advance(100)
            val after = view.rows(view.pixels())
            assertTrue(before <= 2 && after >= 6, "$before and $after")
        }
    }

    @Test
    fun theRingGoesRoundOnceInAStoryMinute() {
        // Five minutes in two: a round takes 24 seconds.
        val span = SpanState(120_000, 120_000, StoryInstant(1_270), StoryInstant(1_265), now() + 120_000)
        show({ MinuteRing(span) { Spacer(Modifier.padding(8.dp).size(60.dp, 20.dp)) } }) { view ->
            val drawn =
                List(8) {
                    frames.advance(6_000)
                    view.pixels().count(::bright)
                }
            val round = drawn[2] * 4 / 3f
            val turns = drawn.map { (it / round * 4).roundToInt() % 4 }
            assertEquals(listOf(1, 2, 3, 0, 1, 2, 3, 0), turns, "$drawn")
            assertTrue(round > 100)
        }
    }

    @Test
    fun letItPassSendsOneInput() {
        val question = DeadlineState(1, 20_000, 20_000, null)
        val answers = mutableListOf<(Boolean) -> Unit>()
        show({ LetItPass(question, answers::add) }) { view ->
            frames.advance(100)
            assertTrue("Let it pass" in view.shellText())
            repeat(3) { view.press() }
            frames.advance(100)
            view.press()
            assertEquals(1, answers.size)
            answers.single()(false)
            frames.advance(100)
            view.press()
            assertEquals(2, answers.size, "The story did not take it, so he may say it again")
            answers.last()(true)
            frames.advance(100)
            view.press()
            assertEquals(2, answers.size)
        }
    }

    @Test
    fun aClockRunsOrThePlayerEndsItNeverBoth() {
        val question = runs(20_000)
        val span = SpanState(120_000, 120_000, StoryInstant(1_270), StoryInstant(1_265), now() + 120_000)
        for (policy in TimePolicy.entries) {
            val state = DirectorState(timePolicy = policy, deadline = question, span = span)
            val timed = policy != TimePolicy.Untimed
            assertEquals(timed, state.burning != null)
            assertEquals(timed, state.passable == null)
            assertEquals(timed, state.minutes != null)
        }
        assertNull(DirectorState().burning ?: DirectorState().passable ?: DirectorState().minutes)
        assertNotNull(DirectorState(span = span).minutes)
        assertNull(DirectorState(span = span.copy(totalMs = 0, remainingMs = 0)).minutes, "At his own pace")
        assertNull(DirectorState(span = span.copy(startsAt = null)).minutes)
    }

    private fun near(ms: Long): Int = ((ms + 100) / 1_000).toInt()

    private fun assertNear(
        expected: Float,
        actual: Float,
    ) = assertTrue(abs(expected - actual) < 0.01f, "Not $expected but $actual")

    private fun ComposeView.pixels(): IntArray {
        val picture = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        draw(Canvas(picture))
        return IntArray(width * height).also { picture.getPixels(it, 0, width, 0, 0, width, height) }
    }

    private fun bright(colour: Int) = Color.red(colour) > 170

    private fun ComposeView.rows(picture: IntArray) = picture.toList().chunked(width).count { row -> row.any(::bright) }

    private fun ComposeView.press() {
        val chip = shellNodes().firstNotNullOf { node -> node.config.getOrNull(SemanticsActions.OnClick) }
        assertTrue(chip.action?.invoke() == true)
    }

    @Composable
    private fun line(question: DeadlineState) {
        val left = rememberFuse(question)
        Spacer(counted().then(Modifier.drawBehind { drawn += left() }))
    }

    /** Counted whenever the one who holds it is composed. */
    private fun counted(): Modifier =
        Modifier.composed {
            composed++
            this
        }

    private fun show(
        content: @Composable () -> Unit,
        still: Boolean = false,
        check: (ComposeView) -> Unit,
    ) = frames.mount { view ->
        view.setContent {
            StudioTheme(reduceMotion = still) {
                CompositionLocalProvider(
                    LocalStudioLexicon provides words,
                    LocalHapticPlayer provides { ticks += now() },
                    LocalMonotonicMs provides ::now,
                ) { Column { content() } }
            }
        }
        frames.advance(16)
        check(view)
    }
}
