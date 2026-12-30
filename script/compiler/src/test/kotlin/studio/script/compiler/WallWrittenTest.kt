package studio.script.compiler

import studio.kernel.AssetId
import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.script.compiler.film.Unfair
import studio.script.model.ir.Target
import studio.script.model.story.DarkSpan
import studio.script.model.story.FeedCamera
import studio.script.model.story.FeedExit
import studio.script.model.story.FeedFilm
import studio.script.model.story.FeedRecord
import studio.script.model.story.WallFeed
import studio.script.model.story.WallSpec
import studio.script.model.story.WallTable
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

/** Whatever a writer types about a wall is what the player gets, and a fault stands in the line it is about. */
@Suppress("MagicNumber") // Minutes and seconds of the wall in WallText.
internal class WallWrittenTest {
    @Test
    fun everyWordOfACameraArrives() {
        val wall =
            title(
                "minutes = 20\n" to "minutes = 20\nplan = \"depot-plan\"\n",
                "quiet = \"yard-quiet\"\n" to "quiet = \"yard-quiet\"\nfast = -45\n${KNOWN}mark = \"corner\"\n",
                more = PLAN,
            ).put(DRAWING, DRAWN).wall("depot-wall")
        assertEquals("depot-plan", wall.plan)
        val yard =
            WallFeed(
                "yard",
                "Yard",
                FeedCamera(AssetId("yard-quiet"), -45 * SECOND, known = true, mark = "corner"),
                FeedRecord(
                    listOf(FeedFilm(AssetId("yard-walk"), 2 * MINUTE + 30 * SECOND)),
                    listOf(DarkSpan(8 * MINUTE, 12 * MINUTE, "No signal")),
                ),
                listOf(FeedExit("door", "Door", listOf(0.0, 0.3, 0.1, 0.5), listOf("hall", "store"))),
            )
        assertEquals(yard, wall["yard"])
    }

    @Test
    fun aMarkStandsOnThePlanOfItsWall() {
        val plan = "minutes = 20\n" to "minutes = 20\nplan = \"depot-plan\"\n"
        val mark = "quiet = \"yard-quiet\"\n" to "quiet = \"yard-quiet\"\nmark = \"corne\"\n"
        val strange = "The plan 'depot-plan' has no mark 'corne'. The nearest is 'corner'"
        assertEquals(listOf("mark = \"corne\"" to strange), title(plan, mark, more = PLAN).put(DRAWING, DRAWN).told())
        val nowhere = "The mark 'corne' stands on no plan. Name the wall's plan too, or leave the mark out"
        assertEquals(listOf("mark = \"corne\"" to nowhere), title(mark, more = PLAN).put(DRAWING, DRAWN).told())
        val lost = "There is no [[plan]] 'depot-plan' in this file"
        assertEquals(
            listOf("plan = \"depot-plan\"" to lost),
            title(plan, mark).told(),
            "a lost plan has no marks to miss",
        )
        assertEquals("[[plan]]", title(plan, mark, more = PLAN).told().single().first, "a plan without its drawing")
    }

    /** Its clock is ahead, so by the true time its record began before the wall does. */
    @Test
    fun aFilmCanLieBeforeTheFirstMinute() {
        val wall = title("at = \"17.03.10\"" to "at = \"16.57.10\"").wall("depot-wall")
        assertEquals(
            listOf(-170 * SECOND),
            wall["store"]
                ?.record
                ?.films
                ?.map { it.atMs },
        )
    }

    @Test
    fun everyFaultStandsAtItsOwnWallAndCamera() {
        val broken = title("to = [\"yard\", \"hall\"]" to "to = [\"yard\"]", more = NORTH.replace("20.30", "21.30"))
        assertEquals(
            listOf(
                "id = \"gate\"" to "camera 'gate': the way out 'road' does not lead to two other cameras",
                "id = \"north-two\"" to "camera 'north-two': something lies outside what the camera recorded",
            ),
            broken.told(),
        )
        val long = title(more = NORTH.replace("minutes = 40", "minutes = 90")).told()
        assertEquals(listOf("id = \"north-wall\"" to "a wall shows at most one hour"), long)
        val both = title(more = NORTH.replace("20.30", "21.30").replace("fast = 30", "fast = 9000")).told()
        assertEquals(listOf("id = \"north-one\"", "id = \"north-two\""), both.map { it.first })
        assertEquals("id = \"north-wall\"" to "BIND_HOLE_SHORT", unfair(NORTH.replace("20.12", "20.11.30")))
        assertEquals("id = \"north-wall\"" to "BIND_HOLE_EARLY", unfair(NORTH.replace(KNOWN, "")))
    }

    /** What is unfair about a wall that does not hold together only confuses. */
    @Test
    fun aBrokenWallIsOnlyBroken() {
        val broken = NORTH.replace(KNOWN, "").replace("20.30", "21.30")
        assertEquals(listOf("id = \"north-two\""), title(more = broken).told().map { it.first })
    }

    @Test
    fun aQuestionKnowsItsOwnWallAndACameraIsNamedOnce() {
        val good = "camera(depot-wall, yard), camera(depot-wall, hall))"
        val points = { camera: String -> title(good to "camera(depot-wall, yard), $camera)", more = NORTH).faults() }
        val strange = points("camera(north-wall, north-one)").single()
        assertEquals(ProblemCode.BIND_TARGET_NOT_IN_ARTIFACT, strange.code)
        assertEquals("An option points outside wall(depot-wall)", strange.message)
        for (camera in listOf("camera(depot-wall, hall, store)", "camera(north-wall, hall)")) {
            assertContains(points(camera).joinToString { it.message }, camera.substringBefore(')'))
        }
        val told =
            title(more = NORTH)
                .pack()
                .interactions
                .flatMap { it.options }
                .flatMap { it.targets }
        val way = listOf("yard", "hall").map { Target.Hotspot(AssetId("depot-wall"), it) }
        assertContains(told, Target.Sequence(way))
    }

    private fun title(
        vararg changes: Pair<String, String>,
        more: String = "",
    ): FilmTitle {
        val all =
            changes.fold(WallText.bind() + more) { text, (old, new) ->
                assertEquals(2, text.split(old).size, "the binding has to hold once: $old")
                text.replace(old, new)
            }
        return FilmTitle(WallText.STORY, all).also { bind = all }
    }

    private var bind = ""

    private fun FilmTitle.wall(id: String): WallSpec = assertNotNull(WallTable.TABLE.of(pack())?.get(id))

    /** The line each fault stands in, and what it says after the name of the wall. */
    private fun FilmTitle.told(): List<Pair<String, String>> =
        faults().map { it.line() to it.message.substringAfter("': ") }

    private fun Problem.line(): String = bind.lines()[assertNotNull(ref).line - 1]

    private fun unfair(more: String): Pair<String, String> {
        val (line, words) = title(more = more).told().single()
        return line to Unfair.entries.single { words.startsWith("${it.name}:") }.name
    }

    private companion object {
        const val SECOND = 1_000L
        const val MINUTE = 60 * SECOND
        const val KNOWN = "known = 'message(brae, \"Everything that was filmed\")'\n"

        const val DRAWING = "assets/place/depot-plan.json"
        const val PLAN = "[[plan]]\nid = \"depot-plan\"\nnames = [{ id = \"corner\", label = \"The corner\" }]\n"

        /** One room, and the camera in its corner. */
        val DRAWN =
            """
            {"id":"depot-plan","frame":{"width":400,"depth":300},"walls":[
            {"id":"south","from":{"x":0,"y":0},"to":{"x":400,"y":0},"openings":[]},
            {"id":"east","from":{"x":400,"y":0},"to":{"x":400,"y":300},"openings":[]},
            {"id":"north","from":{"x":400,"y":300},"to":{"x":0,"y":300},"openings":[]},
            {"id":"west","from":{"x":0,"y":300},"to":{"x":0,"y":0},"openings":[]}],
            "areas":[],"marks":[{"id":"corner","kind":"camera","outline":[{"x":20,"y":20}],"look":{"facing":45}}]}
            """.trimIndent().encodeToByteArray()

        /** A second wall of the same evening, dark for the same two minutes. The story has told whose clock is wrong. */
        val NORTH =
            """
            |[[wall]]
            |id = "north-wall"
            |at = 'message(brae, "Everything that was filmed")'
            |starts = "07 Oct 2031, 20.00"
            |minutes = 40
            |[[wall.cameras]]
            |id = "north-one"
            |label = "One"
            |quiet = "north-one-quiet"
            |fast = 30
            |known = 'message(brae, "Everything that was filmed")'
            |dark = [{ from = "20.10", to = "20.12" }]
            |[[wall.cameras]]
            |id = "north-two"
            |label = "Two"
            |quiet = "north-two-quiet"
            |films = [{ film = "gate-walk", at = "20.30" }]
            |dark = [{ from = "20.05", to = "20.15" }]
            |
            """.trimMargin()
    }
}
