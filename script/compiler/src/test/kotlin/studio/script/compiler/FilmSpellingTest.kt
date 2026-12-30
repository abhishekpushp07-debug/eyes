package studio.script.compiler

import studio.kernel.AssetId
import studio.kernel.ProblemCode
import studio.kernel.ProblemCode.BIND_CLIP_INVALID
import studio.script.compiler.FilmText.STORY
import studio.script.model.ir.Moment
import studio.script.model.ir.RegionAt
import studio.script.model.ir.Stretch
import studio.script.model.ir.Target
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals

/** The other way to write the same answer, and the one word that must never change its unit. */
@Suppress("MagicNumber") // Seconds and frames of the film.
internal class FilmSpellingTest {
    private val yard = AssetId("yard")

    @Test
    fun aNumberMayCarryItsNameAndAFilmMayBeAClip() {
        val moment = Moment(yard, 126, 9)
        for (way in listOf("yard, 8.4, 0.6", "clip(yard), 8.40, within=0.6", "yard, within = 0.6, at = 8.4")) {
            assertEquals(listOf<Target>(moment), answer(MOMENT, way), way)
        }
        val stretch = Stretch(yard, 30, 60, 9)
        for (way in listOf(
            "yard, 2, 4, 0.6",
            "clip( yard ), from = 2, to = 4, within = 0.6",
            "yard, 2, within = 0.6, to = 4",
        )) {
            assertEquals(listOf<Target>(stretch), answer(STRETCH, way), way)
        }
        val thing = RegionAt(yard, 60, "bag", 90)
        for (way in listOf("yard, bag, 4, 6", "clip(yard), bag, from = 4, to = 6", "yard, bag, to = 6, from = 4")) {
            assertEquals(listOf<Target>(thing), answer(THING, way), way)
        }
        assertEquals(listOf<Target>(RegionAt(yard, 45, "bag", 135)), answer(THING, "clip(yard), bag"))
        assertEquals(listOf<Target>(RegionAt(yard, 60, "bag", 135)), answer(THING, "yard, bag, from = 4"))
    }

    @Test
    fun aHairOfASecondIsNoFrame() {
        val pack =
            FilmTitle(
                STORY,
                FilmText.bind(250, 25),
            ).change("moment(yard, 8.40)", "moment(yard, 5.00, 2.24)").pack()
        val targets = pack.interactions.flatMap { it.options }.flatMap { it.targets }
        assertEquals(listOf(Moment(yard, 125, 56)), targets.filterIsInstance<Moment>())
    }

    @Test
    fun aNameNobodyKnowsIsRefused() {
        val moments =
            listOf(
                "yard, 8.4, near = 0.6",
                "yard, 8.4, at = 8.4",
                "yard, within = 0.6",
                "yard, 8.4, within = NaN",
                "clip(roof), 8.4",
            )
        val stretches = listOf("yard, 2, to = 4, to = 5", "yard, from = 4, to = 2", "yard, 2, within = 0.6")
        val things = listOf("yard, bag, 6, 4", "yard, bag, within = 1", "yard, bag, 1, 2, 3")
        for ((head, all) in mapOf(MOMENT to moments, STRETCH to stretches, THING to things)) {
            for (way in all) {
                assertContains(told(head, way), "Such an answer looks like $head(yard", message = "$head($way)")
            }
        }
        assertContains(told(MOMENT, "roof, 8.4"), "for a film with its [[film]]")
        assertContains(told(THING, "yard, bag, 1, 2"), "BIND_THING_HIDDEN")
        assertContains(told(THING, "yard, bag, 4, 11"), "BIND_ANSWER_OUTSIDE")
    }

    /** Twelve seconds would be twelve frames, and nobody would notice. */
    @Test
    fun aFilmWithoutItsRowIsNotCountedInFrames() {
        val art = "[[art]]\nat = 'message(brae, 17:14, \"[video\")'\nassets = [\"yard\"]\n"
        val told =
            "option 'Just after the gate': 'yard' is a film and has no [[film]] in this file, so its numbers would " +
                "count frames. Write [[film]] with id = \"yard\" and its size, and they are seconds"
        val inside = "set(moment(yard, 12), nothing())"
        for (answer in listOf("moment(yard, 12)", "stretch(yard, 2, 9)", "thing(yard, bag, 3)", inside)) {
            val question =
                "[[choice]]\nat = \"When does\"\n[[choice.option]]\nat = \"Just after\"\ntargets = [\"$answer\"]\n"
            assertEquals(listOf(told), FilmTitle(STORY, art + question).faults().map { it.message }, answer)
            val missing = FilmTitle(STORY, question).faults().map { it.code }
            assertEquals(
                listOf(ProblemCode.ASSET_MISSING),
                missing,
                "nothing says that it is a film, only that it is not there",
            )
            val lying = FilmTitle(STORY, question).film("yard.mp4", "plain.mp4").faults()
            assertEquals(listOf(BIND_CLIP_INVALID to told), lying.map { it.code to it.message }, answer)
        }
    }

    private fun title(
        head: String,
        way: String,
    ): FilmTitle {
        val lines = FilmText.bind().lines()
        val old = lines.single { it.startsWith("targets = [\"$head(") }
        val alone = lines.filter { it == old || !it.startsWith("targets") }.joinToString("\n")
        return FilmTitle(STORY, alone).change(old, "targets = [\"$head($way)\"]")
    }

    private fun answer(
        head: String,
        way: String,
    ): List<Target> =
        title(head, way)
            .pack()
            .interactions
            .flatMap { it.options }
            .flatMap { it.targets }
            .filter { it !is Target.Pick }

    private fun told(
        head: String,
        way: String,
    ): String = title(head, way).faults().joinToString { it.message }

    private companion object {
        const val MOMENT = "moment"
        const val STRETCH = "stretch"
        const val THING = "thing"
    }
}
