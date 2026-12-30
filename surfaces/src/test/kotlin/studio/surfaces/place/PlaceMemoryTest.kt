package studio.surfaces.place

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.place.Places
import studio.engine.place.Places.Ask
import studio.engine.place.evidence
import studio.engine.session.Intent
import studio.engine.session.ViewState
import studio.render.scene3d.fake.FakeScene3d
import studio.script.model.Words
import studio.surfaces.SpokenScreen
import studio.surfaces.StoreRoomPlace
import studio.surfaces.ToolSession
import studio.surfaces.label
import studio.surfaces.spokenScreen
import studio.ui.kit.LocalStudioLexicon
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNotSame
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

/** The second time in the same room. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class PlaceMemoryTest {
    private val place = StoreRoomPlace.place
    private val plain = PlaceMeans(model = false, rounds = false)
    private val crate = checkNotNull(Places.evidence(place, "crate-a", "crate-b"))

    @Test
    fun theNextQuestionBeginsWhereHeStoodWithHisLengthsAndAnEmptyHand() {
        val memory = PlaceMemory(FIRST)
        val before = memory.open(place, Ask.TAPE, plain)
        listOf("d", "hatch-a", "hatch-b").forEach { before.touch(listOf(it)) }
        before.shelf = TapeShelf().keep(crate).carry(crate)
        memory.leave(before)

        val length = memory.open(place, Ask.TAPE, plain)
        assertEquals(before.state.at, length.state.at)
        assertEquals(before.shelf, length.shelf)
        assertEquals(emptyList(), length.state.tape, "the answer he gave is not in his hand again")
        assertNull(length.answer)
        val touch = memory.open(place, Ask.TOUCH, plain)
        assertNull(touch.state.tape)
        assertEquals("d", touch.state.at.stand)
        assertEquals(PlaceSession(place).open(plain).at, memory.open(place.copyAs("yard"), null, plain).state.at)
    }

    @Test
    fun aRoomThatFellOnceTriesItsBestTierAgain() {
        val memory = PlaceMemory(FIRST)
        val means = PlaceMeans(model = true, rounds = true)
        val open = memory.open(place, null, means)
        open.change(PlaceSession(place).fall(open.state, means))
        memory.leave(open)
        assertEquals(PlaceTier.FULL, memory.open(place, null, means).state.tier)
        assertEquals(PlaceTier.STILL, memory.open(place, null, plain).state.tier, "the phone has less now")
    }

    @Test
    fun whoSawItFromOutsideOnlyComesFromNowhereTheNextTimeToo() {
        val memory = PlaceMemory(FIRST)
        val means = PlaceMeans(model = true, rounds = true)
        repeat(BOTH) { memory.leave(memory.open(place, null, means)) }
        assertFalse(
            memory
                .open(place, null, means)
                .state.at.been,
        )
        assertFalse(
            memory
                .open(place, null, plain)
                .state.at.been,
            "nor on the plan of a phone without the model",
        )
    }

    @Test
    fun aSessionHasOneMemoryUntilItPlaysAgain() {
        ToolSession { measured(it, place) }.use { phone ->
            val memory = PlaceMemory.of(phone.session)
            assertSame(memory, PlaceMemory.of(phone.session))
            val before = phone.state.playback
            phone.playAgain()
            assertNotEquals(before, phone.state.playback)
            assertNotSame(memory, PlaceMemory.of(phone.session))
        }
    }

    @Test
    fun whatHeKeptOnThePageOfThePinLiesThereWhenHeComesBack() {
        ToolSession { measured(it, place) }.use { phone ->
            val kept = "100 cm, "
            visit(phone) {
                assertFalse(reads(kept))
                pick("Measure")
                pick("Plan")
                listOf("crate-a", "crate-b").forEach { id ->
                    custom(
                        place.things.tape
                            .first { it.id == id }
                            .label,
                    )
                }
                pick("Keep")
            }
            visit(phone) {
                assertFalse(reads("Keep"), "the tape is put away")
                pick("Measure")
                assertTrue(reads(kept) && reads("Remove"))
            }
        }
    }

    @Test
    fun thePlanKnowsWhereHeCameFromUntilTheEpisodeIsPlayedAgain() {
        fun SpokenScreen.came() = nodes().mapNotNull { it.config.getOrNull(SemanticsProperties.StateDescription) }
        ToolSession { measured(it, place) }.use { phone ->
            val media = PlaceMedia(FakeScene3d()) { null }
            visit(phone, media) {
                assertEquals(emptyList(), came(), "from outside he comes from nowhere")
                pick("B")
                pick("Plan")
                assertEquals(listOf("You came from b"), came())
            }
            visit(phone, media) { assertEquals(listOf("You came from b"), came()) }
            phone.playAgain()
            visit(phone, media) { assertEquals(emptyList(), came()) }
        }
    }

    // Only the page of the title may play an episode again.
    private fun ToolSession.playAgain() {
        session.intent(Intent.View(ViewState(route = "title")))
        session.intent(Intent.RestartEpisode)
        time.advance(A_MOMENT)
    }

    private fun visit(
        phone: ToolSession,
        media: PlaceMedia = PlaceMedia(null) { null },
        play: SpokenScreen.() -> Unit,
    ) = spokenScreen({
        CompositionLocalProvider(LocalStudioLexicon provides Words.of("en")) {
            PlaceVisit(phone.session, place, media)
        }
    }, play)

    private fun SpokenScreen.reads(text: String): Boolean = nodes().any { text in it.label }

    private companion object {
        const val FIRST = 0L
        const val BOTH = 2
        const val A_MOMENT = 1_000L
    }
}
