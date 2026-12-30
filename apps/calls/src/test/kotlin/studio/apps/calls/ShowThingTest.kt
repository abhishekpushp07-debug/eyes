package studio.apps.calls

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.kernel.PinId
import studio.script.model.Words
import studio.ui.kit.LocalStudioLexicon
import studio.ui.kit.StudioTheme
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

@Suppress("MagicNumber") // Places on a phone of 412 by 915.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class ShowThingTest {
    private val key = Thing(PinId("key"), "Spare key")
    private val note = Thing(PinId("note"), "Note from Wim", shown = true)
    private val shown = mutableListOf<PinId>()
    private val hand = ThingHand({}, shown::add)

    @Test
    fun oneDragIsOneAnswer() =
        onPhone({ call(listOf(key)) }) {
            slide(fromY = 860f, toY = 200f)
            assertEquals(listOf(key.pin), shown)
            assertNull(hand.held)
        }

    @Test
    fun lettingGoOnTheWayKeepsItInHisHandAndATapFinishes() =
        onPhone({ call(listOf(key)) }) {
            slide(fromY = 860f, toY = 760f)
            advance(100)
            assertEquals(emptyList(), shown)
            assertEquals(key, hand.held)
            push("Show it")
            assertEquals(listOf(key.pin), shown)
        }

    @Test
    fun twoTapsDoTheSameAsTheDrag() =
        onPhone({ call(listOf(key, note), camera = false) }) {
            push("Spare key")
            push("Describe it")
            push("Describe it")
            assertEquals(listOf(key.pin), shown)
        }

    @Test
    fun whatSheHasSeenStaysOnTheTable() {
        onPhone({ call(listOf(key, note)) }) {
            push("Note from Wim")
            assertNull(hand.held)
        }
        assertFalse(hand.lift(note, Offset.Zero))
    }

    @Test
    fun aGestureTheSystemTakesAwayIsNoAnswer() {
        hand.camera = Rect(0f, 0f, 100f, 100f)
        assertTrue(hand.lift(key, Offset(50f, 500f)))
        hand.move(Offset(0f, -450f))
        assertTrue(hand.near)
        hand.letGo(cancelled = true)
        assertEquals(emptyList(), shown)
        assertEquals(key, hand.held)
    }

    @Composable
    private fun call(
        table: List<Thing>,
        camera: Boolean = true,
    ) = CompositionLocalProvider(LocalStudioLexicon provides Words.of("en")) {
        StudioTheme {
            Box(Modifier.fillMaxSize()) {
                Column {
                    Box(Modifier.weight(1f).fillMaxWidth().camera(hand))
                    Column { things(Turn.Show(question = 0, table), hand, camera) {} }
                }
                lifted(hand)
            }
        }
    }
}
