package studio.script.compiler

import studio.kernel.AssetId
import studio.kernel.Rng
import studio.kernel.StoryInstant
import studio.script.compiler.film.FairAnswer
import studio.script.compiler.film.Unfair
import studio.script.model.ir.ClaimId
import studio.script.model.ir.Moment
import studio.script.model.ir.OptionDef
import studio.script.model.ir.RegionAt
import studio.script.model.ir.SetOf
import studio.script.model.ir.SpanTarget
import studio.script.model.ir.Stretch
import studio.script.model.ir.Target
import studio.script.model.story.FilmDef
import studio.script.model.story.FilmSize
import studio.script.model.story.FilmStills
import studio.script.model.story.FilmStrip
import studio.script.model.story.FilmTable
import studio.script.model.story.FilmThing
import studio.script.model.story.FilmWords
import studio.script.model.story.MomentMark
import studio.script.model.story.ThingPlace
import studio.script.model.story.WallTable
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

@Suppress("MagicNumber") // Seconds, frames and places of the films below.
internal class FairAnswerTest {
    /** A strip still shows one frame. A still of its own stands for every frame of its moment. */
    @Test
    fun whateverPassesIsFoundOnTheStillsAlone() {
        var (fair, unseen) = 0 to 0
        val told = FilmTitle(WallText.STORY, WallText.bind()).pack()
        val shown = assertNotNull(FilmTable.TABLE.of(told))
        val good =
            told.interactions.flatMap { it.options }.flatMap { it.targets }.mapNotNull { target ->
                shown.of(target)?.to(target)
            }
        assertEquals(4, good.size)
        val dice = Dice(5410)
        for ((film, target) in good + List(4_000) { dice.film().let { it to dice.target(it) } }) {
            val fault =
                FairAnswer(
                    FilmTable(listOf(film)),
                    WallTable(),
                ).of(listOf(OptionDef("a", targets = listOf(target))))
            val found =
                film.wanted(target).all { frames ->
                    film.pictures().any { shows -> shows.all(frames::contains) }
                }
            when (fault.singleOrNull()?.second) {
                null -> assertTrue(found, "$target of $film").also { fair++ }
                Unfair.BIND_ANSWER_UNSEEN -> assertTrue(!found, "$target of $film").also { unseen++ }
                else -> Unit
            }
        }
        assertTrue(fair > 500 && unseen > 500, "$fair fair, $unseen unseen")
    }

    private fun FilmTable.of(target: Target): FilmDef? =
        when (target) {
            is Moment -> get(target.clip)
            is Stretch -> get(target.clip)
            is RegionAt -> get(target.clip)
            else -> null
        }

    /** The frames of which one has to be pointed at, once for each finger. */
    private fun FilmDef.wanted(target: Target): List<IntRange> =
        when (target) {
            is Moment -> listOf(target.frame - target.within..target.frame + target.within)
            is Stretch -> listOf(target.from, target.to).map { it - target.within..it + target.within }
            is RegionAt -> listOf(target.frame..target.through)
            else -> error("$target")
        }

    private fun FilmDef.pictures(): List<List<Int>> =
        List(stills.strip.count) { listOf(stills.strip.frameOf(it, size.frames)) } +
            words.seen.filter { it.still != null }.map { (it.from..it.to).toList() }

    private class Dice(
        seed: Long,
    ) {
        private var rng = Rng(seed)

        fun draw(
            from: Int,
            until: Int,
        ): Int {
            val (drawn, next) = rng.nextInt(until - from)
            rng = next
            return from + drawn
        }

        fun film(): FilmDef {
            val fps = draw(10, 31)
            val frames = draw(3, 60) * fps
            val marks =
                List(draw(0, 4)) {
                    val from = draw(0, frames - fps)
                    MomentMark(from, from + draw(0, fps), "something", AssetId("mark-$it").takeIf { draw(0, 3) > 0 })
                }
            val (enter, leave) = List(2) { draw(0, frames) }.sorted()
            val bag = listOf(0.4, 0.4, 0.2, 0.2) to enter..leave
            return film(frames, fps, listOf(bag), marks, stills = draw(1, 25))
        }

        fun target(film: FilmDef): Target {
            val (frames, fps) = film.size.frames to film.size.fps
            val (from, to) = List(2) { draw(0, frames) }.sorted()
            return when (draw(0, 3)) {
                0 -> {
                    Moment(film.id, from, fps / 2 + draw(0, fps))
                }

                1 -> {
                    Stretch(film.id, from, to, fps / 2 + draw(0, fps))
                }

                else -> {
                    film.things.single().path.let {
                        RegionAt(
                            film.id,
                            it.first().frame,
                            "thing-0",
                            it.last().frame,
                        )
                    }
                }
            }
        }
    }

    /** The first thing is a box, the second an outline that reaches into it, the third lies elsewhere. */
    private val yard =
        film(
            300,
            15,
            listOf(
                listOf(0.1, 0.1, 0.3, 0.3) to 0..150,
                listOf(0.45, 0.1, 0.3, 0.3, 0.3, 0.5) to 120..299,
                listOf(0.7, 0.7, 0.2, 0.2) to 0..299,
            ),
        )

    @Test
    fun whatOneHandCannotTellApartTouches() {
        fun stretch(
            from: Int,
            to: Int,
        ) = Stretch(yard.id, from, to, 8)

        fun thing(
            name: String,
            frames: IntRange,
        ) = RegionAt(yard.id, frames.first, name, frames.last)

        fun span(
            from: Long,
            to: Long,
        ) = SpanTarget(StoryInstant(from), StoryInstant(to), "wall")

        fun way(vararg cameras: String) = Target.Sequence(cameras.map { Target.Hotspot(AssetId("wall"), it) })
        val cases =
            listOf(
                Moment(yard.id, 100, 8) to Moment(yard.id, 117, 8) to true,
                Moment(yard.id, 100, 8) to Moment(yard.id, 118, 8) to false,
                stretch(50, 100) to stretch(60, 110) to true,
                stretch(50, 100) to stretch(50, 150) to false,
                thing("thing-0", 0..150) to thing("thing-1", 120..299) to true,
                thing("thing-0", 0..150) to thing("thing-2", 0..299) to false,
                thing("thing-0", 0..110) to thing("thing-1", 160..299) to false,
                span(5, 9) to span(9, 12) to true,
                span(5, 9) to span(10, 12) to false,
                way("a", "b") to way("a", "b") to true,
                way("a", "b") to way("a", "c") to false,
            )
        val wrong =
            cases.filterNot { (pair, touch) ->
                val (one, two) = pair
                val same = touches(against("a", one), against("a", two))
                val other = touches(against("a", one), against("b", two))
                listOf(touches(one, two), same, other) == listOf(touch, touch, false)
            }
        assertEquals(emptyList(), wrong)
    }

    /** A strip is cut into equal parts of its film and not into seconds. Every window below holds a whole second. */
    @Test
    fun theStillsOfTheStripCountAndNoSeconds() {
        val film = film(100, 10, emptyList(), stills = 8)
        assertEquals(listOf(0, 12, 25, 37, 50, 62, 75, 87), (0..7).map { film.stills.strip.frameOf(it, 100) })
        val fair = FairAnswer(FilmTable(listOf(film)), WallTable())
        val told =
            (6..93).associateWith { frame ->
                fair.of(listOf(OptionDef("a", targets = listOf(Moment(film.id, frame, 5))))).map { it.second }
            }
        val unseen = told.filterValues { it.isNotEmpty() }
        assertEquals(listOf(6, 18, 19, 31, 43, 44, 56, 68, 69, 81, 93), unseen.keys.toList())
        assertEquals(setOf(listOf(Unfair.BIND_ANSWER_UNSEEN)), unseen.values.toSet())
    }

    @Test
    fun aProofIsAsFairAsAQuestion() {
        val tight = Moment(yard.id, 100, 2)
        for (target in listOf(tight, against("a", tight), SetOf(setOf(Target.Pick(1), against("a", tight))))) {
            assertEquals(listOf(Unfair.BIND_ANSWER_TIGHT), faults(target), "$target")
        }
    }

    private fun touches(
        one: Target,
        two: Target,
    ): Boolean = Unfair.BIND_ANSWERS_TOUCH in faults(one, two)

    private fun faults(vararg targets: Target): List<Unfair> =
        FairAnswer(FilmTable(listOf(yard)), WallTable())
            .of(targets.map { OptionDef("a", targets = listOf(it)) })
            .map { it.second }

    private fun against(
        claim: String,
        target: Target,
    ) = Target.Against(ClaimId(claim), target)
}

@Suppress("MagicNumber") // The size of a small picture and of its sheet.
private fun film(
    frames: Int,
    fps: Int,
    things: List<Pair<List<Double>, IntRange>>,
    marks: List<MomentMark> = emptyList(),
    stills: Int = 24,
) = FilmDef(
    AssetId("film"),
    FilmSize(frames, fps, 640, 360),
    FilmStills(AssetId("poster"), FilmStrip(AssetId("strip"), 6, 4, stills)),
    FilmWords(marks),
    things.mapIndexed { index, (coords, path) ->
        FilmThing("thing-$index", "thing", listOf(path.first, path.last).distinct().map { ThingPlace(it, coords) })
    },
)
