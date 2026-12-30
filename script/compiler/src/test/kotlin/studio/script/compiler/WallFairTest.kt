package studio.script.compiler

import studio.kernel.AssetId
import studio.kernel.StoryInstant
import studio.script.compiler.film.FairAnswer
import studio.script.compiler.film.Unfair
import studio.script.model.ir.ClaimId
import studio.script.model.ir.Moment
import studio.script.model.ir.OptionDef
import studio.script.model.ir.RegionAt
import studio.script.model.ir.SpanTarget
import studio.script.model.ir.Stretch
import studio.script.model.ir.Target
import studio.script.model.story.FilmDef
import studio.script.model.story.FilmSize
import studio.script.model.story.FilmStills
import studio.script.model.story.FilmStrip
import studio.script.model.story.FilmTable
import studio.script.model.story.FilmThing
import studio.script.model.story.ThingPlace
import studio.script.model.story.WallTable
import kotlin.test.Test
import kotlin.test.assertEquals

/** Where fair ends, to the frame and to the minute, and what is not the same although it looks alike. */
@Suppress("MagicNumber") // Frames, minutes and places of the films and the wall below.
internal class WallFairTest {
    @Test
    fun aHoleThatNobodyHasToLookForIsNotEarly() {
        val known = "known = 'message(brae, \"Everything that was filmed\")'"
        assertEquals(emptyList(), told("fast = 240" to "fast = 240\n$known"), "the story has said it")
        assertEquals(emptyList(), told("fast = 240\n" to ""), "every clock is right")
    }

    @Test
    fun aHoleOfTwoMinutesIsLongEnough() {
        val shorter = "17.07\", to = \"17.12" to "17.10\", to = \"17.12"
        assertEquals(emptyList(), told(shorter, "7 Oct 2031, 17.08\", \"07" to "7 Oct 2031, 17.10\", \"07"))
        val second = "17.07\", to = \"17.12" to "17.10.01\", to = \"17.12"
        assertEquals(listOf(Unfair.BIND_HOLE_SHORT), told(second).distinct())
    }

    @Test
    fun aWrongAnswerLiesOnTheWallToo() {
        val minutes = "17.02\", \"07 Oct 2031, 17.05"
        assertEquals(emptyList(), told(minutes to "17.17\", \"07 Oct 2031, 17.20"))
        assertEquals(listOf(Unfair.BIND_ANSWER_OUTSIDE), told(minutes to "17.17\", \"07 Oct 2031, 17.21"))
    }

    @Test
    fun everyStepOfAWayIsLookedAt() {
        val way = "camera(depot-wall, gate), camera(depot-wall, yard), camera(depot-wall, store)"
        for (cameras in listOf("hall, yard, store", "gate, store, yard", "gate, yard, gate")) {
            val steps = cameras.split(", ").joinToString { "camera(depot-wall, $it)" }
            assertEquals(listOf(Unfair.BIND_TRAIL_BROKEN), told(way to steps), cameras)
        }
    }

    /** 16 frames a second: 8 are half a second. */
    @Test
    fun fairBeginsAtTheVeryFrame() {
        val last = one.size.frames - 1
        val cases =
            listOf(
                Moment(one.id, 100, 8) to null,
                Moment(one.id, 100, 7) to Unfair.BIND_ANSWER_TIGHT,
                Moment(one.id, 9, 8) to null,
                Moment(one.id, 8, 8) to Unfair.BIND_ANSWER_EDGE,
                Moment(one.id, last - 9, 8) to null,
                Moment(one.id, last - 8, 8) to Unfair.BIND_ANSWER_EDGE,
                Moment(one.id, last + 1, 8) to Unfair.BIND_ANSWER_OUTSIDE,
                Stretch(one.id, 100, 116, 8) to null,
                Stretch(one.id, 100, 115, 8) to Unfair.BIND_STRETCH_SHORT,
            )
        assertEquals(cases.map { listOfNotNull(it.second) }, cases.map { faults(listOf(it.first)) })
    }

    @Test
    fun whatStandsInAnotherPlaceOrInAnotherFilmIsAnotherAnswer() {
        fun thing(
            film: FilmDef,
            name: String,
            frames: IntRange = 0..319,
        ) = RegionAt(film.id, frames.first, name, frames.last)

        fun span(wall: String) = SpanTarget(StoryInstant(5), StoryInstant(9), wall)
        val cases =
            listOf(
                thing(one, "left") to thing(one, "below") to false,
                thing(one, "left") to thing(one, "beside") to false,
                thing(one, "beside") to thing(one, "outline") to true,
                thing(one, "left", 0..99) to thing(one, "same", 100..319) to false,
                thing(one, "left", 0..100) to thing(one, "same", 100..319) to true,
                thing(one, "left") to thing(two, "left") to false,
                Moment(one.id, 100, 8) to Moment(two.id, 100, 8) to false,
                Stretch(one.id, 100, 200, 8) to Stretch(two.id, 100, 200, 8) to false,
                span("wall") to span("other") to false,
                span("wall") to span("wall") to true,
            )
        val wrong =
            cases.filterNot { (pair, touch) ->
                val (a, b) = pair
                (Unfair.BIND_ANSWERS_TOUCH in faults(listOf(a), listOf(b))) == touch
            }
        assertEquals(emptyList(), wrong)
    }

    @Test
    fun oneFaultIsToldOnceAndEveryPlaceOfAnOptionIsLookedAt() {
        val (tight, near) = Moment(one.id, 100, 2) to Moment(one.id, 103, 8)
        assertEquals(listOf(Unfair.BIND_ANSWER_TIGHT), faults(listOf(tight), listOf(near)))
        val far = Moment(one.id, 200, 8)
        assertEquals(listOf(Unfair.BIND_ANSWER_TIGHT), faults(listOf(far, Target.Against(ClaimId("a"), tight))))
        assertEquals(listOf(Unfair.BIND_ANSWERS_TOUCH), faults(listOf(far, near), listOf(near)))
    }

    /** What the compiler says about the binding with these changes, by the names a writer can look up. */
    private fun told(vararg changes: Pair<String, String>): List<Unfair> {
        val bind =
            changes.fold(WallText.bind()) { text, (old, new) ->
                assertEquals(2, text.split(old).size, "the binding has to hold once: $old")
                text.replace(old, new)
            }
        return FilmTitle(WallText.STORY, bind).faults().map { fault ->
            Unfair.entries.single { fault.message.substringAfter("': ").startsWith("${it.name}:") }
        }
    }

    private fun faults(vararg options: List<Target>): List<Unfair> =
        FairAnswer(FilmTable(listOf(one, two)), WallTable())
            .of(options.map { OptionDef("a", targets = it) })
            .map { it.second }

    private companion object {
        /** The same three boxes in both takes, and one outline that reaches from the left into the box beside. */
        val one = film("one")
        val two = film("two")

        fun film(name: String): FilmDef {
            val things =
                mapOf(
                    "left" to listOf(0.1, 0.1, 0.2, 0.2),
                    "same" to listOf(0.1, 0.1, 0.2, 0.2),
                    "below" to listOf(0.1, 0.6, 0.2, 0.2),
                    "beside" to listOf(0.6, 0.1, 0.2, 0.2),
                    "outline" to listOf(0.4, 0.1, 0.7, 0.2, 0.4, 0.3),
                )
            return FilmDef(
                AssetId(name),
                FilmSize(320, 16, 640, 360),
                FilmStills(AssetId("$name-poster"), FilmStrip(AssetId("$name-strip"), 8, 4, 32)),
                things =
                    things.map { (id, coords) ->
                        FilmThing(id, id, listOf(0, 319).map { ThingPlace(it, coords) })
                    },
            )
        }
    }
}
