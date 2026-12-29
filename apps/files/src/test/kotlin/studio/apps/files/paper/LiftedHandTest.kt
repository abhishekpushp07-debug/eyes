package studio.apps.files.paper

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.files.paper.LiftSample.HIDDEN
import studio.apps.files.paper.LiftSample.LIT
import studio.apps.files.paper.LiftSample.NUMBER
import studio.apps.files.paper.LiftSample.layers
import studio.apps.files.paper.LiftSample.relief
import studio.script.model.story.PaperLayers
import studio.ui.testkit.ViewFrames
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** A hand on a lifted paper, and a file that changes under it. */
@Suppress("MagicNumber") // Places on the glass.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class LiftedHandTest {
    private val frames = ViewFrames()

    /** Whoever touches a line of the file below may answer with it. Nobody does that with a hand that lies on the paper. */
    @Test
    fun aHandOnThePaperNeverReachesTheFileBelow() {
        var felt = 0
        frames.read({
            Liftable("pad", { PaperInHand("Pad", layers = layers) { Box(it) } }) { lift ->
                Box(
                    Modifier.fillMaxSize().pointerInput(Unit) {
                        awaitPointerEventScope {
                            while (true) {
                                awaitPointerEvent()
                                felt++
                            }
                        }
                    },
                ) { LiftWord { lift(0) } }
            }
        }) {
            val places = listOf(Offset(206f, 420f), Offset(4f, 420f), Offset(206f, 911f), Offset(250f, 30f))
            for (place in places) touch(place)
            assertTrue(felt >= places.size, "The file feels a finger before")
            press("Lift")
            val through =
                listOf("Lamp", "Light behind the page").flatMap { look ->
                    press(look)
                    places.mapNotNull { place ->
                        val before = felt
                        touch(place)
                        touch(place, place - Offset(0f, 200f))
                        "$look $place".takeIf { felt > before }
                    }
                }
            assertEquals(emptyList(), through)
        }
    }

    /** What keeps the finger from the file must not keep it from the buttons. */
    @Test
    fun theButtonsOfALiftedPaperStillFeelAFinger() =
        frames.read({
            Liftable("pad", { PaperInHand("Pad", relief = relief, layers = layers) { Box(it) } }) { lift ->
                LiftWord { lift(0) }
            }
        }) {
            press("Lift")
            finger("Low lamp on the left")
            assertTrue(spoken().any { NUMBER in it }, spoken().toString())
            finger("Light behind the page")
            assertTrue(nodes().any { it.config.getOrNull(SemanticsActions.SetProgress) != null })
            finger("Put down")
            assertTrue("Lift" in spoken())
        }

    /** The lamp hangs over the table, not over the page. */
    @Test
    fun theLampStaysWhereItHangsWhenThePageChangesUnderIt() {
        var now by mutableStateOf(PaperInHand("Slip") { Box(it) })
        frames.read({
            val paper = now
            Liftable("pad", { paper }) { lift -> LiftWord { lift(0) } }
        }) {
            press("Lift")
            press("Low lamp on the left")
            now = PaperInHand("Slip", relief = relief) { Box(it) }
            assertTrue(spoken().any { NUMBER in it }, spoken().toString())
        }
    }

    @Test
    fun theLightBehindShowsThePageThatIsThereNow() {
        val other = PaperLayers(layers.layers.map { it.copy(text = "Paid in May") })
        var now by mutableStateOf(PaperInHand("Slip", layers = layers) { Box(it) })
        frames.read({
            val paper = now
            Liftable("pad", { paper }) { lift -> LiftWord { lift(0) } }
        }) {
            press("Lift")
            press("Light behind the page")
            light(LIT)
            assertTrue(spoken().any { HIDDEN in it })
            now = PaperInHand("Slip", layers = other) { Box(it) }
            assertTrue(spoken().none { HIDDEN in it }, spoken().toString())
            light(LIT)
            assertTrue(spoken().any { "Paid in May" in it }, spoken().toString())
        }
    }

    /** Silence could also mean that the lamp does not work. Overhead no paper shows anything, and none says so. */
    @Test
    fun aPaperWithNothingInItSaysSoInEveryLowLight() =
        frames.read({ LiftedPaper(PaperInHand("Pad") { Box(it) }) { } }) {
            for (stop in listOf("Low lamp on the left", "Low lamp at the top", "Low lamp on the right")) {
                press(stop)
                assertTrue(spoken().any { SMOOTH in it }, "$stop: ${spoken()}")
                press("Lamp overhead")
                assertTrue(spoken().none { SMOOTH in it }, spoken().toString())
            }
        }

    /** The file can be another one by the time: a page is replaced, or there is one less. */
    @Test
    fun aPageThatChangesWhileItIsLiftedIsTheNewOne() {
        var words by mutableStateOf<String?>("Entry one")
        frames.read({
            val now = words
            Liftable("pad", { now?.let { PaperInHand("Pad") { face -> BasicText(it, face) } } }) { lift ->
                LiftWord { lift(0) }
            }
        }) {
            press("Lift")
            assertTrue(spoken().any { "Entry one" in it })
            words = "Entry two"
            assertTrue(spoken().any { "Entry two" in it }, spoken().toString())
            words = null
            assertEquals(listOf("Lift"), spoken())
        }
    }

    private fun ReaderPlay.finger(label: String) =
        touch(nodes().last { node -> node.words().any { label in it } }.boundsInRoot.center)

    private companion object {
        const val SMOOTH = "In this light the paper is smooth."
    }
}
