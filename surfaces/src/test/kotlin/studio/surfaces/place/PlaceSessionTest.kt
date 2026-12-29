package studio.surfaces.place

import org.junit.Test
import studio.engine.place.Places.Ask
import studio.kernel.AssetId
import studio.script.model.ir.SetOf
import studio.script.model.ir.Target
import studio.script.model.scene.FloorPlan
import studio.script.model.scene.PlaceRef
import studio.script.model.scene.PlaceSpot
import studio.script.model.scene.PlanFrame
import studio.script.model.scene.PlanPoint
import studio.script.model.scene.RoomPoint
import studio.script.model.scene.RoomThings
import studio.script.model.scene.StandingPoint
import studio.script.model.scene.TapePoint
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

@Suppress("MagicNumber") // A room of four by three metres with a loft.
internal class PlaceSessionTest {
    private fun at(
        x: Int,
        floor: String = "ground",
    ) = RoomPoint(floor, PlanPoint(x, 100), 0)

    private val place =
        PlaceRef(
            AssetId("cell"),
            "The cell",
            listOf("ground", "loft").map { FloorPlan(it, PlanFrame(400, 300), emptyList()) },
            listOf(StandingPoint("a", "By the door", at(50), 0), StandingPoint("b", "Upstairs", at(300, "loft"), 90)),
            RoomThings(
                listOf("box", "sack").map { PlaceSpot(it, it, at(100), 30) },
                listOf("left" to 100, "right" to 160, "far" to 320).map { (id, x) -> TapePoint(id, id, at(x)) },
            ),
        )
    private val session = PlaceSession(place)
    private val all = PlaceMeans(model = true, rounds = true)
    private val plain = PlaceMeans(model = false, rounds = false)

    private fun spot(name: String) = Target.Hotspot(place.id, name)

    private fun PlaceState.touch(
        vararg under: String,
        ask: Ask? = null,
    ) = checkNotNull(session.touch(this, under.toList(), ask))

    @Test
    fun aGoodPhoneShowsTheHouseAndAPlainOneTheRoomAndThePlan() {
        val good = session.open(all)
        assertEquals(PlaceState(PlaceTier.FULL, Whereabouts(Showing.MODEL, "a", "ground")), good)
        val weak = session.open(plain)
        assertEquals(PlaceState(PlaceTier.STILL, Whereabouts(Showing.ROOM, "a", "ground")), weak)
        assertEquals(Showing.PLAN, session.show(weak, Showing.MODEL).at.showing)
        assertEquals(PlaceTier.ROUND, session.open(PlaceMeans(model = false, rounds = true)).tier)
    }

    @Test
    fun whereHeStandsIsHisAnswer() {
        val house = session.open(all)
        val there = house.touch("b", ask = Ask.STAND)
        assertEquals(PlaceState(PlaceTier.FULL, Whereabouts(Showing.ROOM, "b", "loft")), there)
        assertEquals(spot("b"), session.answer(there, Ask.STAND))
        assertEquals(
            "loft",
            session.show(session.level(there, "ground"), Showing.ROOM).at.level,
            "he is still upstairs",
        )
        assertEquals(there, session.go(there, "cellar"))
        assertEquals(there, session.level(there, "cellar"))
    }

    @Test
    fun aFingerTakesWhatTheQuestionAsksFor() {
        val room = session.open(plain)
        assertEquals("sack", room.touch("left", "sack", "box").thing)
        assertEquals(spot("sack"), session.answer(room.touch("left", "sack"), Ask.TOUCH))
        assertEquals(listOf("left"), room.touch("sack", "left", ask = Ask.TAPE).tape)
        assertNull(session.touch(room, listOf("sack"), Ask.TAPE), "no point of the tape is near")
        assertNull(session.touch(room, listOf("left"), null))
        assertNull(session.touch(room, emptyList(), null))
        assertNull(session.answer(room, Ask.TOUCH))
    }

    @Test
    fun theTapeHoldsReadsAndStartsAgainAndComesWithHimUpstairs() {
        val one = session.measure(session.open(all), on = true).touch("left")
        assertNull(session.reading(one))
        assertNull(session.answer(one, Ask.TAPE))
        val two = one.touch("b").touch("right")
        assertEquals("b" to 60, two.at.stand to session.reading(two)?.centimetres)
        assertEquals(SetOf(setOf(spot("right"), spot("left"))), session.answer(two, Ask.TAPE))
        assertEquals(listOf("far"), two.touch("far").tape)
        assertEquals(emptyList(), one.touch("left").tape, "the same point lets go")
        assertNull(session.measure(two, on = false).tape)
        assertEquals(two.tape, session.measure(two, on = true).tape)
    }

    @Test
    fun aFailureInTheMiddleOfAReadingKeepsTheFirstPoint() {
        val held = session.open(all).touch("box").touch("left", ask = Ask.TAPE)
        val round = session.fall(held, all)
        assertEquals(held.copy(tier = PlaceTier.ROUND, at = held.at.copy(showing = Showing.PLAN)), round)
        val room = session.show(round, Showing.ROOM)
        val still = session.fall(room, all)
        assertEquals(room.copy(tier = PlaceTier.STILL), still)
        assertEquals(still, session.fall(still, all), "there is nothing below the stills")
        assertEquals(PlaceTier.STILL, session.fall(held, PlaceMeans(model = true, rounds = false)).tier)
        assertNotNull(session.reading(still.touch("right", ask = Ask.TAPE)))
    }

    @Test
    fun aDeadProcessComesBackToTheSameStandAndNeverToABetterTier() {
        val left = session.fall(session.open(all).touch("b").touch("box"), all).touch("left", ask = Ask.TAPE)
        assertEquals(left, session.restore(session.save(left), all))
        assertEquals(PlaceTier.STILL, session.restore(session.save(left), plain).tier)
        val house = session.open(all)
        assertEquals(house, session.restore(session.save(house), all))
        assertEquals(Showing.PLAN, session.restore(session.save(house), plain).at.showing)
    }

    @Test
    fun whatANewVersionOfTheTitleNoLongerHasIsLeftOut() {
        val old = listOf("ROUND", "ROOM", "cellar", "cellar", "ghost", "true", "ghost", "left", "right")
        val state = session.restore(old, all)
        assertEquals(
            PlaceState(PlaceTier.ROUND, Whereabouts(Showing.ROOM, "a", "ground"), null, listOf("left", "right")),
            state,
        )
        for (torn in listOf(emptyList(), listOf("FULL"), listOf("BEST") + old.drop(1))) {
            assertEquals(session.open(all), session.restore(torn, all))
        }
    }
}
