package studio.apps.chat

import android.view.MotionEvent
import androidx.compose.ui.semantics.SemanticsActions
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.script.model.ir.Op
import studio.ui.phone.plugin.AppRoute
import studio.ui.testkit.ShotConfig
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Ann writes, Gale goes on talking, and then Ann's words change where they stand. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
@Suppress("MagicNumber") // Frames, pixels and minutes of one evening.
internal class EditInPlaceTest : EditedEvening() {
    @Test
    fun aChangeGrowsDownAndNothingAboveItMoves() =
        evening(talk(12) + say(ann, OLD, 47) + talk(6), edit(ann, LONG, 52)) { view, change ->
            view.scroll(BACK)
            val before = view.bubbles()
            val old = before.getValue(OLD)
            val seen = change()
            val steps = seen.map { it.row(old) }
            val after = seen.last()
            val now = after.words(LONG)
            val grown = now.bounds.height - old.bounds.height
            assertTrue(grown > 10f, "It has not grown: $grown")
            assertEquals(old.id, now.id)
            assertEquals(setOf(old.bounds.top), steps.map { it.bounds.top }.toSet())
            val heights = steps.map { it.bounds.height }
            assertEquals(heights.sorted(), heights)
            assertTrue(heights.count { it > old.bounds.height && it < now.bounds.height } >= 5, heights.toString())
            assertTrue(heights.indexOf(now.bounds.height) in 8..13, "It lasts 180 ms: $heights")
            val (above, below) = (before - OLD).entries.partition { it.value.bounds.top < old.bounds.top }
            for ((words, row) in above) assertEquals(row.bounds.top, after.getValue(words).bounds.top, words)
            // The others below it are pushed out of sight.
            val next = below.minBy { it.value.bounds.top }
            assertEquals(next.value.bounds.top + grown, after.getValue(next.key).bounds.top)
        }

    @Test
    fun withoutMotionTheNextFrameHasTheNewWords() =
        evening(talk(12) + say(ann, OLD, 47) + talk(6), edit(ann, LONG, 52), still = true) { view, change ->
            view.scroll(BACK)
            val old = view.bubbles().getValue(OLD)
            val steps = change().map { it.row(old) }
            assertEquals(setOf(old.bounds.top), steps.map { it.bounds.top }.toSet())
            val heights = steps.map { it.bounds.height } - old.bounds.height
            assertEquals(1, heights.toSet().size, heights.toString())
            assertTrue(heights.first() > old.bounds.height)
        }

    /** The top of the bubble is out of sight, so it grows out of sight. */
    @Test
    fun aChangeAtTheUpperEdgeMovesNothingThatHeSees() =
        evening(talk(12) + say(ann, OLD, 47) + talk(20), edit(ann, LONG, 52)) { view, change ->
            view.scroll(ALL / 20)
            view.scroll(
                view.timelineNode().positionInRoot.y -
                    view
                        .bubbles()
                        .getValue(OLD)
                        .bounds.top - 10f,
            )
            val before = view.bubbles()
            val old = before.getValue(OLD)
            assertTrue(old.bounds.top < view.timelineNode().positionInRoot.y && old.bounds.bottom > 0f, "$old")
            val steps = change()
            assertTrue(
                steps
                    .last()
                    .row(old)
                    .bounds.height > old.bounds.height,
            )
            for ((words, row) in before.filterValues { it.bounds.top > old.bounds.top }) {
                assertEquals(setOf(row.bounds.top), steps.map { it.getValue(words).bounds.top }.toSet(), words)
            }
        }

    /** The list stays in his hand, and under his finger nothing slips away. */
    @Test
    fun aChangeWhileHisFingerMovesTheList() {
        for (still in listOf(false, true)) {
            evening(talk(12) + say(ann, OLD, 47) + talk(6), edit(ann, LONG, 52), still) { view, change ->
                view.scroll(BACK)
                view.finger(MotionEvent.ACTION_DOWN, 300f)
                view.finger(MotionEvent.ACTION_MOVE, 330f)
                view.finger(MotionEvent.ACTION_MOVE, 360f)
                val old = view.bubbles().getValue(OLD)
                val steps = change().map { it.row(old).bounds.top }
                assertEquals(setOf(old.bounds.top), steps.toSet(), "still: $still")
                view.finger(MotionEvent.ACTION_MOVE, 400f)
                assertEquals(
                    40f,
                    view
                        .bubbles()
                        .row(old)
                        .bounds.top - steps.last(),
                    "still: $still",
                )
                view.finger(MotionEvent.ACTION_UP, 400f)
            }
        }
    }

    /** He has let go and the list runs on. What changes on its way does not stop it. */
    @Test
    fun aChangeDoesNotStopTheListThatStillRuns() {
        for (still in listOf(false, true)) {
            evening(talk(20) + say(ann, OLD, 47) + talk(12), edit(ann, LONG, 52), still) { view, change ->
                view.scroll(BACK)
                val before =
                    view
                        .bubbles()
                        .getValue(OLD)
                        .bounds.bottom
                assertTrue(checkNotNull(view.timelineNode().config[SemanticsActions.ScrollBy].action)(0f, BACK))
                view.settleChat(4)
                val under = view.bubbles().getValue(OLD)
                assertTrue(under.bounds.bottom - before in 1f..BACK - 1f, "it does not run: $before, $under")
                val after = change().last().row(under)
                // In a list that runs the new words may take their room above, he does not see it. While they grow they still push down.
                val pushed = if (still) 0f else after.bounds.height - under.bounds.height
                assertEquals(BACK + pushed, after.bounds.bottom - before, 1f, "still: $still, $under")
            }
        }
    }

    @Test
    fun atTheNewestEdgeTheRoomComesFromAbove() =
        evening(talk(12) + say(ann, OLD, 47) + talk(2), edit(ann, LONG, 52)) { view, change ->
            val before = view.bubbles()
            val after = change().last()
            val grown = after.words(LONG).bounds.height - before.getValue(OLD).bounds.height
            for ((words, row) in before.filterValues { it.bounds.top > 200f } - OLD) {
                val moved = after.getValue(words).bounds.top - row.bounds.top
                assertEquals(if (row.bounds.top > before.getValue(OLD).bounds.top) 0f else -grown, moved, words)
            }
        }

    @Test
    fun theKeyboardStaysOnTheMessage() =
        evening(talk(12) + say(ann, OLD, 47) + talk(6), edit(ann, LONG, 52)) { view, change ->
            view.scroll(BACK)
            val bubble = view.chatNodes().single { it.chatLabel() == OLD }
            assertTrue(checkNotNull(bubble.config[SemanticsActions.RequestFocus].action)())
            view.layoutChat()
            assertEquals(listOf(OLD), view.focused())
            change().forEach { step -> assertEquals(1, step.count { it.value.focused }) }
            assertEquals(listOf("$LONG\nEdited at 23:52"), view.focused())
        }

    @Test
    fun bothSidesBeforeAndAfter() {
        val lines =
            listOf(say(ann, "The gate is open", 45), say(ann, OLD, 47), say(me, MINE, 48), say(gale, "Fine", 49))
        val changes = listOf(edit(ann, LONG, 52), edit(me, YOURS, 53))
        for (dark in listOf(false, true)) {
            for (scale in listOf(1f, ShotConfig.ACCESSIBLE_FONT)) {
                val config = ShotConfig.PhoneTall.copy(dark = dark, fontScale = scale)
                shot("chat-edited-before", lines, emptyList(), config)
                shot("chat-edited-after", lines, changes, config)
            }
        }
    }

    private fun shot(
        name: String,
        lines: List<Op>,
        changes: List<Op>,
        config: ShotConfig,
    ) = play(lines + changes) { time, graph ->
        time.until(lines.size + changes.size, graph)
        graph.capturePassage(name, AppRoute(chat.host, chat.id), lines.size, config) {}
    }
}
