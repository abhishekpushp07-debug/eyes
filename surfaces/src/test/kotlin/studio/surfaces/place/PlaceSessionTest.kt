package studio.surfaces.place

import org.junit.Test
import studio.engine.place.Places.Ask
import studio.kernel.AssetId
import studio.render.scene3d.api.Availability
import studio.render.scene3d.api.Scene3d
import studio.render.scene3d.fake.FakeScene3d
import studio.script.model.ir.SetOf
import studio.script.model.ir.Target
import studio.script.model.scene.FloorPlan
import studio.script.model.scene.PlaceRef
import studio.script.model.scene.PlaceSpot
import studio.script.model.scene.PlanFrame
import studio.script.model.scene.PlanPoint
import studio.script.model.scene.RoomPoint
import studio.script.model.scene.RoomThings
import studio.script.model.scene.StandPicture
import studio.script.model.scene.StandPictures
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

    private val stands =
        listOf(StandingPoint("a", "By the door", at(50), 0), StandingPoint("b", "Upstairs", at(300, "loft"), 90))
    private val place = cell(stands)

    private fun cell(stands: List<StandingPoint>) =
        PlaceRef(
            AssetId("cell"),
            "The cell",
            listOf("ground", "loft").map { FloorPlan(it, PlanFrame(400, 300), emptyList()) },
            stands,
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
        assertEquals(PlaceState(PlaceTier.FULL, Whereabouts(Showing.MODEL, "a", "ground", been = false)), good)
        val weak = session.open(plain)
        assertEquals(PlaceState(PlaceTier.STILL, Whereabouts(Showing.ROOM, "a", "ground")), weak)
        assertEquals(Showing.PLAN, session.show(weak, Showing.MODEL).at.showing)
        assertEquals(PlaceTier.ROUND, session.open(PlaceMeans(model = false, rounds = true)).tier)
        val above = PlaceSession(cell(stands.reversed())).open(plain)
        assertEquals(Whereabouts(Showing.ROOM, "b", "loft"), above.at, "the first stand may be upstairs")
    }

    /** One stand without a round would take the turning picture out of his hand in the middle of a walk. */
    @Test
    fun aRoundCountsWhenEveryStandHasOneAndAModelWhenThisPhoneCanTurnIt() {
        fun means(
            scene: Scene3d?,
            rounds: Set<String>,
        ): PlaceMeans {
            val view = StandPicture(AssetId("view"))
            val drawn = stands.map { it.copy(pictures = StandPictures(view, view.takeIf { _ -> it.id in rounds })) }
            return PlaceMedia(scene) { null }.means(cell(drawn))
        }
        assertEquals(PlaceMeans(model = false, rounds = false), means(null, setOf("a")))
        assertEquals(PlaceMeans(model = false, rounds = true), means(null, setOf("a", "b")))
        assertEquals(PlaceMeans(model = true, rounds = false), means(FakeScene3d(Availability.NotProbed), emptySet()))
        val broken = FakeScene3d(Availability.Unavailable("no driver"))
        assertEquals(PlaceMeans(model = false, rounds = true), means(broken, setOf("a", "b")))
    }

    @Test
    fun whereHeStandsIsHisAnswer() {
        val house = session.open(all)
        val there = house.touch("b", ask = Ask.STAND)
        assertEquals(PlaceState(PlaceTier.FULL, Whereabouts(Showing.ROOM, "b", "loft"), stood = true), there)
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
    fun aStandIsAnAnswerOnlyWhenHeHasChosenIt() {
        for (means in listOf(all, plain)) {
            val start = session.open(means)
            assertNull(session.answer(start, Ask.STAND))
            val chosen = session.go(start, start.at.stand)
            assertEquals(spot(start.at.stand), session.answer(chosen, Ask.STAND))
            assertEquals(chosen, session.restore(session.save(chosen), means))
            assertNull(session.answer(session.again(chosen.at, means), Ask.STAND), "he comes back and chooses again")
            assertNull(session.answer(session.touch(start, listOf("box"), Ask.STAND) ?: start, Ask.STAND))
            assertNull(session.answer(session.fall(start, plain), Ask.STAND))
        }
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
        val old = listOf("ROUND", "ROOM", "cellar", "cellar", "ghost", "true", "true", "true", "ghost", "left", "right")
        val state = session.restore(old, all)
        assertEquals(
            PlaceState(PlaceTier.ROUND, Whereabouts(Showing.ROOM, "a", "ground"), null, listOf("left", "right")),
            state,
        )
        val moved = listOf("STILL", "ROOM", "b", "ground", "", "false", "false", "false")
        assertEquals(Whereabouts(Showing.ROOM, "b", "loft"), session.restore(moved, all).at, "the stand has moved up")
        for (torn in listOf(emptyList(), listOf("FULL"), listOf("BEST") + old.drop(1))) {
            assertEquals(session.open(all), session.restore(torn, all))
        }
    }

    /** The plan says "You came from ..." of a stand he has stood on, and of no other. */
    @Test
    fun whereHeHasBeenIsTrueAfterADeadProcessToo() {
        val outside = session.show(session.open(all), Showing.PLAN)
        val inside = session.show(session.go(outside, "b"), Showing.PLAN)
        assertEquals(false to true, outside.at.been to inside.at.been)
        for (state in listOf(outside, inside)) {
            assertEquals(state, session.restore(session.save(state), all))
            assertEquals(state.at, session.again(state.at, all).at)
        }
        assertEquals(Whereabouts(Showing.ROOM, "a", "ground"), session.show(outside, Showing.ROOM).at)
        val gone = session.save(inside).map { if (it == "b") "cellar" else it }
        assertEquals(Whereabouts(Showing.PLAN, "a", "loft", been = false), session.restore(gone, all).at)
    }

    @Test
    fun aStateFromBeforeHeHadBeenAnywhereStartsFresh() {
        val before = listOf("FULL", "PLAN", "b", "loft", "box", "true", "true")
        for (tape in listOf(emptyList(), listOf("left"), listOf("left", "right"))) {
            assertEquals(session.open(all), session.restore(before + tape, all))
        }
    }
}
