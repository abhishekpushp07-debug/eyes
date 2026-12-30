package studio.surfaces.place

import androidx.compose.runtime.saveable.SaverScope
import studio.engine.place.Places
import studio.engine.place.Places.Ask
import studio.engine.place.evidence
import studio.surfaces.StoreRoomPlace
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

internal class OpenPlaceTest {
    private val place = StoreRoomPlace.place
    private val session = PlaceSession(place)
    private val full = PlaceMeans(model = true, rounds = true)
    private val plain = PlaceMeans(model = false, rounds = false)
    private val crate = checkNotNull(Places.evidence(place, "crate-a", "crate-b"))

    private fun open(
        ask: Ask?,
        means: PlaceMeans = plain,
    ) = OpenPlace(place, ask, session.open(means))

    @Test
    fun aThingHasItsRingOnlyWhereItIsSeen() {
        fun ringed(
            thing: String,
            state: PlaceState,
        ) = OpenPlace(place, null, state.copy(thing = thing)).marks("").chosen != null
        val house = session.open(full)
        assertEquals(false to true, ringed("trunk", session.go(house, "a")) to ringed("trunk", session.go(house, "d")))
        assertEquals(
            false to true,
            ringed("trunk", session.level(house, "ground")) to ringed("trunk", session.level(house, "loft")),
        )
        assertEquals(true, ringed("crate", session.level(house, "loft")), "the floor below stays in sight")
    }

    @Test
    fun theTapeLeadsToAnEndThatNobodySees() {
        val room = open(null)
        room.measure(true)
        room.touch(listOf("crate-a"))
        room.touch(listOf("hatch-a"))
        assertEquals(listOf("crate-a", "hatch-a"), room.state.tape)
        assertEquals(room.state.tape?.size, room.marks("").tape.size)
    }

    @Test
    fun whoIsAskedForALengthHasTheTapeInHisHand() {
        val room = open(Ask.TAPE)
        assertNotNull(room.state.tape)
        assertNull(room.answer)
        listOf("hatch-a", "hatch-b").forEach { room.touch(listOf(it)) }
        assertEquals(Places.answer(place, Ask.TAPE, listOf("hatch-b", "hatch-a")), room.answer)
        assertNull(open(Ask.TOUCH).state.tape)
    }

    @Test
    fun fromOutsideNobodyStandsAnywhere() {
        val room = open(Ask.STAND, full)
        assertNull(room.answer)
        room.touch(listOf("c"))
        assertEquals(Places.answer(place, Ask.STAND, listOf("c")), room.answer)
        room.state = session.show(room.state, Showing.PLAN)
        assertNull(room.answer)
    }

    @Test
    fun aFingerThatFindsNothingIsCountedAndChangesNothing() {
        val room = open(Ask.TOUCH)
        room.touch(listOf("crate"))
        val before = room.state
        val aside = listOf(emptyList(), listOf("crate-a"))
        aside.forEach(room::touch)
        assertEquals(aside.size, room.misses)
        assertEquals(before, room.state)
        room.touch(listOf("lamp"))
        assertEquals(open(null).misses, room.misses, "he found something")
        room.touch(emptyList())
        room.change(session.go(room.state, "b"))
        assertEquals(open(null).misses, room.misses, "he went on")
    }

    /** The slip of the crate lay on the crate's own crosses (the walk of S07, 347 to 354). */
    @Test
    fun whoMeasuresReadsNoSlip() {
        val room = open(null)
        room.touch(listOf("crate"))
        assertEquals(true, room.reads)
        room.measure(true)
        assertEquals(false, room.reads, "it goes when he takes the tape")
        room.touch(listOf("crate-a"))
        assertEquals(false, room.reads, "and no cross brings it back")
        room.measure(false)
        room.touch(listOf("crate"))
        assertEquals(true, room.reads)
        room.touch(listOf("b"))
        assertEquals(false, room.reads, "a letter on the floor is no thing to read")
    }

    @Test
    fun aDeadProcessGivesBackWhereHeWasAndWhatHeCarried() {
        val room = open(Ask.TAPE)
        room.touch(listOf("d"))
        room.touch(listOf("hatch-b"))
        room.shelf = TapeShelf().keep(crate).carry(crate)
        val saver = OpenPlace.saver(place, Ask.TAPE, plain)
        val saved = with(saver) { SaverScope { true }.save(room) }
        val back = checkNotNull(saver.restore(checkNotNull(saved)))
        assertEquals(room.state to room.shelf, back.state to back.shelf)
        assertEquals(listOf("hatch-b"), back.state.tape)
        val other = OpenPlace.saver(place.copyAs("yard"), Ask.TAPE, plain)
        assertEquals(TapeShelf(), other.restore(saved)?.shelf, "a reading of another place is left out")
    }
}
