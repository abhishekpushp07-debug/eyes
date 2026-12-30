package studio.surfaces.place

import androidx.compose.runtime.Composable
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.director.Pace
import studio.engine.place.Places
import studio.engine.place.Places.Ask
import studio.engine.session.Intent
import studio.engine.vm.Input
import studio.script.model.LexKeys
import studio.script.model.Words
import studio.script.model.ir.Target
import studio.script.model.words.P68Words
import studio.surfaces.SpokenScreen
import studio.surfaces.StoreRoomPlace
import studio.surfaces.ToolSession
import studio.surfaces.clickable
import studio.surfaces.label
import studio.surfaces.spokenScreen
import studio.ui.kit.components.Text
import studio.ui.phone.plugin.SurfaceHost
import studio.ui.phone.plugin.SurfacePlugin
import studio.ui.phone.plugin.SurfaceRequest
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotSame
import kotlin.test.assertTrue

/** What he has in his hand outlives every new picture of the story, and goes to the story as it stands then. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class PlaceHeldAnswerTest {
    private val place = StoreRoomPlace.place
    private val words = Words.of("en")
    private val confirm = words.text(LexKeys.DECISION_CONFIRM)
    private val media = PlaceMedia(null) { null }
    private val hatch = checkNotNull(Places.answer(place, Ask.TAPE, listOf("hatch-a", "hatch-b")))
    private val reads = "60 cm"

    private object Card : SurfacePlugin {
        override val kind = "card"

        @Composable
        override fun Surface(
            request: SurfaceRequest,
            host: SurfaceHost<Target>,
        ) = Text(CARD)
    }

    private class Host : SurfaceHost<Target> {
        val given = mutableListOf<Target>()

        override fun submit(target: Target) {
            given += target
        }

        override fun choose(optionIndex: Int) = error("Nothing is chosen from a list")

        override fun dismiss() = error("Nothing is put away")
    }

    /** He has measured the hatch and has not said yes. */
    private fun measured(
        questions: Int = 1,
        play: SpokenScreen.(ToolSession, Host) -> Unit,
    ) = ToolSession { measured(it, place, questions = questions) }.use { phone ->
        val host = Host()
        val request = SurfaceRequest("place", checkNotNull(phone.state.interaction))
        val plugin = PlacePlugin(phone.session, Card) { media }
        spokenScreen({ InWords { plugin.Surface(request, host) } }) {
            upstairs()
            listOf("hatch-a", "hatch-b").forEach { cross(it) }
            play(phone, host)
        }
    }

    /** The hatch lies there. */
    private fun SpokenScreen.upstairs() {
        pick("Plan")
        pick(floor("loft"))
    }

    private fun floor(id: String): String =
        place.floors
            .first { it.id == id }
            .areas
            .single()
            .label

    private fun SpokenScreen.cross(id: String) =
        custom(
            place.things.tape
                .first { it.id == id }
                .label,
        )

    private fun SpokenScreen.reads(text: String): Boolean = nodes().any { text in it.label }

    /** A finger that is faster than the next picture: the button as it stands on the glass now. */
    private fun SpokenScreen.button(label: String): () -> Unit {
        val press = nodes().single { it.clickable && it.label == label }.config[SemanticsActions.OnClick].action
        return { check(checkNotNull(press).invoke()) }
    }

    private fun ToolSession.publishes(news: Intent) {
        val before = state
        session.intent(news)
        time.advanceUntilIdle()
        assertNotSame(before, state)
    }

    @Test
    fun theLengthStaysInHisHandWhileTheStoryIsAwayForAMoment() =
        measured { phone, host ->
            assertTrue(reads(reads))
            phone.publishes(Intent.Pause)
            assertTrue(reads(reads), "he still sees what he has measured")
            assertFalse(reads(CARD), "and never the card in between")
            phone.publishes(Intent.Resume)
            assertTrue(reads(reads))
            pick(confirm)
            assertEquals(listOf<Target>(hatch), host.given)
        }

    @Test
    fun hisYesArrivesOnceWhateverWasPublishedBeforeTheNextPicture() =
        measured { phone, host ->
            val yes = button(confirm)
            phone.publishes(Intent.SetPace(Pace.NORMAL))
            yes()
            assertEquals(listOf<Target>(hatch), host.given)
        }

    @Test
    fun aYesInAMomentWhenTheStoryDoesNotWaitGoesWhenItDoesAndOnce() =
        measured { phone, host ->
            phone.publishes(Intent.Pause)
            repeat(TWICE) { pick(confirm) }
            assertEquals(emptyList(), host.given)
            phone.publishes(Intent.Resume)
            advance(A_MOMENT)
            assertEquals(listOf<Target>(hatch), host.given)
        }

    /** He has thought again before the story was back. */
    @Test
    fun ofTwoYesesInTheWaitTheLastOneCounts() =
        measured { phone, host ->
            phone.publishes(Intent.Pause)
            pick(confirm)
            pick(floor("ground"))
            listOf("crate-a", "crate-b").forEach { cross(it) }
            pick(confirm)
            phone.publishes(Intent.Resume)
            advance(A_MOMENT)
            val crate = checkNotNull(Places.answer(place, Ask.TAPE, listOf("crate-a", "crate-b")))
            assertEquals(listOf(crate), host.given)
        }

    /** Both questions want the same length. The first is answered somewhere else while he still thinks. */
    @Test
    fun aYesToAQuestionThatIsGoneIsRefusedAloudAndNeverAnswersTheNext() =
        measured(questions = BOTH) { phone, host ->
            val yes = button(confirm)
            phone.play(Input.Submit(FIRST, hatch))
            val inputs = phone.state.committedInputs
            yes()
            val told = words.text(P68Words.ASK_OVER)
            val line = nodes().single { it.label == told }
            assertTrue(SemanticsProperties.LiveRegion in line.config, "the reader says it without being asked")
            assertTrue(told in readAloud())
            assertFalse(reads(CARD) || reads(confirm), "there is nothing to confirm")
            advance(A_MOMENT)
            assertEquals(emptyList(), host.given)
            assertEquals(FIRST.inc() to inputs, phone.state.interaction?.index to phone.state.committedInputs)
        }

    /** The page of the pin asks nothing. What he holds there is the end of his tape, and "Keep" is his yes. */
    @Test
    fun onThePageOfThePinHisTapeAndHisKeepOutliveTheNextPicture() =
        ToolSession { measured(it, place) }.use { phone ->
            spokenScreen({ InWords { PlaceVisit(phone.session, place, media) } }) {
                pick("Measure")
                upstairs()
                cross("hatch-a")
                phone.publishes(Intent.Pause)
                assertTrue(reads("to where?"))
                cross("hatch-b")
                val keep = button("Keep")
                phone.publishes(Intent.Resume)
                keep()
                assertTrue(reads("Remove") && reads(reads))
            }
        }

    private companion object {
        const val CARD = "The card"
        const val A_MOMENT = 1_000L
        const val FIRST = 0
        const val BOTH = 2
        const val TWICE = 2
    }
}
