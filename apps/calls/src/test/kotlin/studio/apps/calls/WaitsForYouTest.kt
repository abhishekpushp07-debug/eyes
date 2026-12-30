package studio.apps.calls

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import studio.ui.phone.call.CallErrand
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** He says nothing, lays the phone on its face and takes it up after ten seconds. She has waited, and he sees it. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [Config.NEWEST_SDK])
internal class WaitsForYouTest {
    private val hand = TalkHand({}) { _, _ -> }
    private val time = TalkClock()
    private val errand = CallErrand("Where does it stop?", "TAPE") { }
    private var talk by mutableStateOf(CallSample.speaks)
    private var room by mutableStateOf(true)

    /** The smallest phone, the largest letters, nothing moves and there is no place for her picture. */
    @Test
    fun afterTenSecondsTheWordsAreThereWhateverSheAsks() =
        with(CallSample) {
            for (asked in listOf(waits, asks, wants, sends)) {
                onThePhone(CallSample.speaks) {
                    advance(TEN_SECONDS_MS)
                    assertEquals(null, waited(), "She speaks")
                    talk = asked
                    advance(AT_ONCE_MS)
                    assertEquals(null, waited(), "Who answers at once has let nobody wait")
                    advance(TEN_SECONDS_MS)
                    assertEquals("$WAITS...", waited(), "${asked.turn}")
                    talk = speaks
                    advance(AT_ONCE_MS)
                    assertEquals(null, waited(), "He has answered")
                }
            }
        }

    @Test
    fun itGrowsWhileSheWaitsAndThenStandsStill() =
        onThePhone(CallSample.asks) {
            val seen = List(TIMES) { waited().also { advance(SECOND_MS) } }
            assertEquals(listOf(null, WAITS, "$WAITS.", "$WAITS..", "$WAITS..."), seen.distinct())
            val before = compositions
            advance(TEN_SECONDS_MS)
            assertEquals(before, compositions, "Nothing is drawn anew for it")
        }

    /** He makes the call small, reads something, and comes back: she has waited all the time. */
    @Test
    fun aCallThatWasSmallHasWaitedToo() =
        onThePhone(CallSample.asks) {
            advance(AT_ONCE_MS)
            room = false
            advance(TEN_SECONDS_MS)
            room = true
            advance(AT_ONCE_MS)
            assertEquals("$WAITS...", waited())
        }

    /** What stands under her name. It is whole and in sight, or it says nothing to anybody. */
    private fun CallPhone.waited(): String? {
        val node = nodes().singleOrNull { WAITS in it.words } ?: return null
        val seen = node.boundsInRoot
        val pane = nodes().first { SemanticsProperties.PaneTitle in it.config }.size
        assertEquals(IntSize(WIDTH, HEIGHT), pane, "This is no small phone")
        assertTrue(
            seen.height >= node.size.height && seen.width >= node.size.width && seen.right <= WIDTH,
            "Cut: $seen",
        )
        val name = nodes().first { it.words == talk.caller.contact.name }.boundsInRoot
        assertTrue(seen.top >= name.bottom, "$seen lies over the name $name")
        return node.words.removeSuffix(node.spoken)
    }

    private fun onThePhone(
        first: Talk,
        play: CallPhone.() -> Unit,
    ) {
        talk = first
        onPhone({
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, LETTERS)) {
                // The first box is the whole window, whatever size it asks for.
                Box {
                    Box(Modifier.size(WIDTH.dp, HEIGHT.dp)) {
                        sampleTalk(talk, hand, time, reduceMotion = true, errand = errand, open = room)
                    }
                }
            }
        }, play)
    }

    private companion object {
        const val WAITS = "Waits for you"
        const val AT_ONCE_MS = 1_000L
        const val SECOND_MS = 1_000L
        const val TEN_SECONDS_MS = 10_000L
        const val TIMES = 12
        const val LETTERS = 2f
        const val WIDTH = 360
        const val HEIGHT = 568
    }
}
