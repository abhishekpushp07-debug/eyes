package studio.surfaces.place

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import kotlinx.collections.immutable.toPersistentList
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.place.Places
import studio.engine.place.Places.Ask
import studio.engine.place.evidence
import studio.engine.save.AtomicStore
import studio.engine.session.Intent
import studio.engine.session.ViewState
import studio.kernel.AssetId
import studio.render.scene3d.fake.FakeScene3d
import studio.script.model.Words
import studio.script.model.ir.Target
import studio.surfaces.SpokenScreen
import studio.surfaces.StoreRoomPlace
import studio.surfaces.ToolSession
import studio.surfaces.ToolStorage
import studio.surfaces.activate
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
                onThePlan("crate-a", "crate-b")
                pick("Keep")
                phone.time.advanceUntilIdle()
            }
            visit(phone) {
                assertFalse(reads("Keep"), "the tape is put away")
                pick("Measure")
                assertTrue(reads(kept) && reads("Remove"))
            }
        }
    }

    /** Only the save goes from one phone to the next, as after a night on which Android has ended the app. */
    @Test
    fun theNextDayTheLengthIsLaidOnTheHatchAndWhatHeRemovesStaysAway() {
        val storage = ToolStorage()

        fun day(play: SpokenScreen.(ToolSession) -> Unit) =
            ToolSession({ measured(it, place) }, storage).use { phone -> visit(phone) { play(phone) } }
        day { phone ->
            onThePlan("crate-a", "crate-b")
            pick("Keep")
            phone.time.advanceUntilIdle()
        }
        day { phone ->
            onThePlan("hatch-a", "hatch-b")
            assertTrue(CRATE in readAloud(), "with both its names")
            pick("Lay it here")
            pick("Keep")
            phone.time.advanceUntilIdle()
            assertTrue(reads("The old one is 100 cm, 40 cm too long"), "it lies there while he keeps the other one too")
            nodes().last { it.label == "Remove" }.activate()
            phone.time.advanceUntilIdle()
            assertFalse(reads("100 cm"))
        }
        day {
            pick("Measure")
            assertTrue(reads("60 cm, hatch-a to hatch-b") && !reads("100 cm"))
        }
    }

    /** Sixty things of his own are all that a save takes. */
    @Test
    fun withoutAPlaceForOneMoreHeReadsWhatToDo() {
        val storage = ToolStorage()
        ToolSession({ measured(it, place) }, storage).close()
        val store = AtomicStore(storage)
        val file = checkNotNull(store.load().getOrNull())
        val others = List(PLACES.dec()) { Target.Hotspot(AssetId("yard"), "$it") }
        val mine = checkNotNull(Places.answer(place, Ask.TAPE, listOf("crate-a", "crate-b")))
        val player = ViewState.Player(kept = (others + mine).toPersistentList())
        checkNotNull(store.save(file.copy(view = ViewState(player))).getOrNull())
        ToolSession({ measured(it, place) }, storage).use { phone ->
            visit(phone) {
                onThePlan("hatch-a", "hatch-b")
                assertTrue(reads(FULL) && nodes().none { it.label == "Keep" }, "it would not be kept")
                pick("Remove")
                phone.time.advanceUntilIdle()
                assertTrue(reads("Keep") && !reads(FULL))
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

    private fun SpokenScreen.onThePlan(vararg points: String) {
        pick("Measure")
        pick("Plan")
        for (point in points.map { id -> place.things.tape.first { it.id == id } }) {
            val floor = place.floors.first { it.id == point.at.floor }
            pick(floor.areas.single().label)
            custom(point.label)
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
        const val PLACES = 60
        const val CRATE = "100 cm, crate-a to crate-b"
        const val FULL = "No place left"
    }
}
