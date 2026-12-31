package studio.ui.settings.panel

import android.os.SystemClock
import android.view.MotionEvent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.AccessibilityManager
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalAccessibilityManager
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.panel.LostWhy
import studio.panel.PanelLine
import studio.script.model.Words
import studio.script.model.words.P57Words
import studio.ui.kit.LocalStudioLexicon
import studio.ui.kit.StudioTheme
import studio.ui.kit.components.LocalHapticPlayer
import studio.ui.testkit.ViewFrames
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

/** The ring under a real finger, a clock and a screen reader. Broken by S15: each holds a fault no other test noticed. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], qualifiers = "mdpi")
@Suppress("MagicNumber") // Places on one screen, and seconds.
internal class RingTouchTest {
    private val at = PanelLine(season = 1, episode = 2, line = 40, edition = 1)
    private val words = Words.of("en")
    private val written = mutableListOf<LostWhy?>()
    private val kept = mutableListOf<LostWhy?>()
    private val state = LostMeState({ at }, { _, why -> kept.add(why) }) { _, why -> written.add(why) }
    private var ticks = 0
    private var below = 0

    /** The ring over a story that takes every touch it gets. */
    private fun play(
        full: Boolean = false,
        stay: Long? = null,
        evening: Ring.() -> Unit,
    ) {
        val frames = ViewFrames()
        frames.mount { view ->
            view.setContent {
                val manager = stay?.let(::Slower) ?: LocalAccessibilityManager.current
                CompositionLocalProvider(
                    LocalStudioLexicon provides words,
                    LocalHapticPlayer provides { ticks++ },
                    LocalAccessibilityManager provides manager,
                ) {
                    StudioTheme {
                        Box(Modifier.fillMaxSize().background(Color.Black).clickable { below++ })
                        LostMe(state, kept = !full)
                    }
                }
            }
            Ring(view, frames).evening()
        }
    }

    private class Slower(
        private val ms: Long,
    ) : AccessibilityManager {
        override fun calculateRecommendedTimeoutMillis(
            originalTimeoutMillis: Long,
            containsIcons: Boolean,
            containsText: Boolean,
            containsControls: Boolean,
        ): Long = if (containsText && containsControls) ms else originalTimeoutMillis
    }

    private inner class Ring(
        private val view: ComposeView,
        private val frames: ViewFrames,
    ) {
        fun wait(ms: Long = 400) = view.nodes { frames.advance(ms) }

        val ring get() = wait().single { SemanticsProperties.StateDescription in it.config }

        fun says(key: String) = wait().filter { words.text(key) in it.texts() }

        fun tap() = press(ring)

        /** The words of a button may lie in a stop of their own inside it. */
        fun choose(key: String) {
            val label = says(key).first()
            press(generateSequence(label) { it.parent }.first { it.isButton })
        }

        private fun press(node: SemanticsNode) {
            assertEquals(true, node.config[SemanticsActions.OnClick].action?.invoke())
            wait()
        }

        fun touch(at: Offset) {
            val down = SystemClock.uptimeMillis()
            for (action in listOf(MotionEvent.ACTION_DOWN, MotionEvent.ACTION_UP)) {
                val event = MotionEvent.obtain(down, SystemClock.uptimeMillis(), action, at.x, at.y, 0)
                view.dispatchTouchEvent(event)
                event.recycle()
                frames.advance(32)
            }
            wait()
        }
    }

    @Test
    fun everyReasonOnTheCardSaysWhatStandsOnIt() {
        for (full in listOf(false, true)) {
            play(full) {
                for (why in LostWhy.entries) {
                    tap()
                    choose(PanelKeys.of(why))
                    assertEquals(why, kept.last())
                    assertEquals(emptyList(), says(PanelKeys.of(why)), "the card has done its work")
                    wait(LOST_STAY_MS)
                    assertEquals(why, written.last())
                }
            }
        }
        assertEquals<List<LostWhy?>>(LostWhy.entries + LostWhy.entries, written)
    }

    /** Whoever cannot see the card has the same four reasons at the ring itself. */
    @Test
    fun everyReasonOfAScreenReaderIsTheOneItReadOut() {
        play {
            for (why in LostWhy.entries) {
                tap()
                val label = words.text(PanelKeys.of(why))
                val action = ring.config[SemanticsActions.CustomActions].single { it.label == label }
                assertEquals(true, action.action())
                wait(LOST_STAY_MS)
            }
        }
        assertEquals<List<LostWhy?>>(LostWhy.entries, written)
    }

    @Test
    fun theWayBackOnTheCardLeavesNothing() {
        play {
            tap()
            choose(P57Words.LOST_UNDO)
            assertEquals(null, state.report)
            wait(LOST_STAY_MS)
        }
        assertEquals(emptyList(), written)
    }

    /** The story lies behind the card and goes on. A thumb beside a reason must not answer a question there. */
    @Test
    fun aThumbBesideAReasonTouchesNothingOfTheStory() {
        play {
            tap()
            val head = says(P57Words.LOST_ASK).first().boundsInRoot
            touch(head.center)
            assertEquals(0, below)
            assertNotNull(state.report, "and the card is still there")
            touch(Offset(head.center.x, 600f))
            assertEquals(1, below, "beside the card the story takes every touch")
        }
    }

    /** Who told his phone that he needs more time for buttons gets it here too. */
    @Test
    fun whoNeedsMoreTimeGetsIt() {
        play(stay = 20_000) {
            tap()
            wait(LOST_STAY_MS + 4_000)
            assertNotNull(state.report)
            wait(12_000)
            assertEquals(listOf<LostWhy?>(null), written)
        }
    }

    @Test
    fun everyTapHasItsOwnSixSecondsAndItsTick() {
        play {
            repeat(2) { times ->
                tap()
                assertEquals(times + 1, ticks)
                wait(LOST_STAY_MS)
                assertEquals(times + 1, written.size)
            }
        }
    }

    /** A screen reader stands on the ring. What comes up below it has to be said to him. */
    @Test
    fun theCardIsReadOutWhenItComes() {
        for (full in listOf(false, true)) {
            play(full) {
                tap()
                val head = says(if (full) P57Words.LOST_FULL else P57Words.LOST_ASK).first()
                assertEquals(true, SemanticsProperties.LiveRegion in head.config)
                wait(LOST_STAY_MS)
            }
        }
    }
}
