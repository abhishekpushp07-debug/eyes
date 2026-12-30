package studio.script.compiler

import studio.kernel.AssetId
import studio.kernel.ProblemCode.BIND_TARGET_NOT_IN_ARTIFACT
import studio.kernel.ProblemCode.BIND_WALL_INVALID
import studio.kernel.StoryClock
import studio.kernel.StoryDate
import studio.kernel.StoryInstant
import studio.script.compiler.emit.AssetManifest
import studio.script.compiler.emit.AssetRecord
import studio.script.compiler.emit.Missing
import studio.script.compiler.emit.Placeholders
import studio.script.compiler.film.Unfair
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.ir.SpanTarget
import studio.script.model.ir.Target
import studio.script.model.story.FeedFilm
import studio.script.model.story.WallTable
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

@Suppress("MagicNumber") // Minutes, seconds and frames of the wall below.
internal class WallBindingTest {
    private val five = StoryInstant(StoryDate(2031, 10, 7), StoryClock(17 * 60))

    @Test
    fun aGoodWallArrivesInMilliseconds() {
        val pack = title().pack()
        val wall = assertNotNull(WallTable.TABLE.of(pack)?.get("depot-wall"))
        assertEquals(five to 20 * MINUTE, wall.span.starts to wall.span.lengthMs)
        assertEquals("Everything that was filmed.", pack.said(wall.item))
        assertEquals(listOf("gate", "yard", "hall", "store"), wall.feeds.map { it.id })
        val store = assertNotNull(wall["store"])
        assertEquals(4 * MINUTE to false, store.camera.fastMs to store.camera.known)
        assertEquals(listOf(FeedFilm(AssetId("store-walk"), 3 * MINUTE + 10 * SECOND)), store.record.films)
        assertEquals(listOf(8 * MINUTE to 12 * MINUTE), store.record.dark.map { it.fromMs to it.untilMs })
        val told = pack.interactions.flatMap { it.options }.flatMap { it.targets }
        assertContains(told, SpanTarget(five + 8, five + 12, "depot-wall"))
        val way = listOf("gate", "yard", "store").map { Target.Hotspot(AssetId("depot-wall"), it) }
        assertContains(told, Target.Sequence(way))
    }

    @Test
    fun aWallCrossesMidnightAndCanBeOlder() {
        val minute = Regex("""(07 Oct 2031, |")17\.(\d\d)""")
        val late =
            bind().replace(minute) { found ->
                val (day, at) = found.destructured
                val time = (at.toInt() + 55).let { if (it < 60) "23.$it" else "00.%02d".format(it - 60) }
                (if (time < "01") day.replace("07", "08") else day) + time
            }
        val wall = assertNotNull(WallTable.TABLE.of(title(late).pack())?.get("depot-wall"))
        val early = assertNotNull(WallTable.TABLE.of(title().pack())?.get("depot-wall"))
        assertEquals(early.feeds, wall.feeds)
        assertEquals(five + (6 * 60 + 55), wall.span.starts)
        val old = title().change("at = 'message(brae, \"Everything that was filmed\")'\n", "").pack()
        assertEquals(
            -1,
            WallTable.TABLE
                .of(old)
                ?.get("depot-wall")
                ?.item,
        )
    }

    @Test
    fun eachRefusalHasItsOwnNameAndNoOther() {
        val moment = "moment(yard-walk, 8)"
        val cases =
            listOf(
                Unfair.BIND_ANSWER_OUTSIDE to (moment to "moment(yard-walk, 21)"),
                Unfair.BIND_ANSWER_OUTSIDE to ("Oct 2031, 17.02\"" to "Oct 2031, 16.50\""),
                Unfair.BIND_ANSWER_TIGHT to (moment to "moment(yard-walk, 8, 0.4)"),
                Unfair.BIND_ANSWER_EDGE to (moment to "moment(yard-walk, 0.4)"),
                Unfair.BIND_ANSWER_EDGE to (moment to "moment(yard-walk, 19.4)"),
                Unfair.BIND_ANSWER_UNSEEN to (moment to "moment(yard-walk, 7.5)"),
                Unfair.BIND_ANSWER_UNSEEN to ("stretch(yard-walk, 3, 5)" to "stretch(yard-walk, 3, 5.9)"),
                Unfair.BIND_ANSWER_UNSEEN to ("{ at = 3," to "{ at = 18.4,"),
                Unfair.BIND_ANSWERS_TOUCH to (moment to "moment(yard-walk, 13.9)"),
                Unfair.BIND_STRETCH_SHORT to ("stretch(yard-walk, 3, 5)" to "stretch(yard-walk, 3, 3.9)"),
                Unfair.BIND_THING_HIDDEN to ("thing(yard-walk, bag)" to "thing(yard-walk, cart)"),
                Unfair.BIND_TRAIL_BROKEN to ("yard), camera(depot-wall, store)" to "yard), camera(depot-wall, gate)"),
                Unfair.BIND_HOLE_NONE to ("Oct 2031, 17.08\"" to "Oct 2031, 17.09\""),
                Unfair.BIND_HOLE_SHORT to ("\"17.07\", to = \"17.12\"" to "\"17.10.10\", to = \"17.12\""),
                Unfair.BIND_HOLE_EARLY to ("fast = 240" to "fast = 230"),
            )
        assertEquals(Unfair.entries.toSet(), cases.map { it.first }.toSet())
        val told =
            cases.map { (_, change) ->
                val faults = title().change(change.first, change.second).faults()
                faults.map { it.message.substringAfter("': ").substringBefore(":") }
            }
        assertEquals(cases.map { listOf(it.first.name) }, told)
    }

    @Test
    fun whatDoesNotHoldTogetherIsNamedAtItsCamera() {
        fun fault(
            old: String,
            new: String,
        ) = title().change(old, new).faults().single()

        val alone = fault("[\"hall\", \"store\"]", "[\"store\"]")
        assertEquals(
            "wall 'depot-wall': camera 'yard': the way out 'door' does not lead to two other cameras",
            alone.message,
        )
        assertEquals("id = \"yard\"", bind().lines()[assertNotNull(alone.ref).line - 1])
        assertEquals(BIND_WALL_INVALID, alone.code)
        assertContains(fault("at = \"17.02.30\"", "at = \"17.31\"").message, "outside what the camera recorded")
        val time = title().change("at = \"17.02.30\"", "at = \"half past\"").faults().map { it.message }
        assertTrue(time.any { "'half past' is no time" in it }, "$time")
    }

    @Test
    fun aQuestionAboutTheWallKnowsItsFilms() {
        val seen = "[[film.seen]]\nfrom = 8\nto = 9\ntext = \"Where he turns round he looks up.\"\n"
        val told =
            title()
                .change(
                    "[[film.things]]\nid = \"bag\"",
                    "$seen[[film.things]]\nid = \"bag\"",
                ).faults()
                .single()
        assertContains(told.message, "film 'yard-walk': \"Where he turns round he looks up.\" gives away")
        val gone = title().change("films = [{ film = \"yard-walk\", at = \"17.02.30\" }]\n", "").faults().single()
        assertEquals(
            BIND_TARGET_NOT_IN_ARTIFACT to "An option points outside wall(depot-wall)",
            gone.code to gone.message,
        )
        val strange =
            title().change(
                "\"sequence(camera(depot-wall, yard), camera(depot-wall, hall))\"",
                "\"camera(depot-wall, roof)\"",
            )
        assertContains(strange.faults().joinToString { it.message }, "camera(depot-wall, gate)")
    }

    @Test
    fun theWallAndItsFilmsAreAskedForWhereItIsHandedOver() {
        val title = title()
        val (shelf, season) = AssetManifest.collect(title.source) to title.season()
        val packs = assertNotNull(Placeholders.resolve(title.source, season, shelf).getOrNull())
        val needs = Missing(shelf) { AssetRecord("own work", standIn = false) }.needs(listOf(season), packs)
        assertEquals(4, needs.count { it.kind == "clip" || it.id.endsWith("-quiet") } - 3, "three films and four views")
        assertEquals(setOf(4), needs.map { it.place.line }.toSet())
    }

    private fun EpisodePack.said(pc: Int): String? = ((ops[pc] as? Op.Say)?.body as? Body.Text)?.text

    private fun title(bind: String = bind()) = FilmTitle(WallText.STORY, bind)

    private fun bind(): String = WallText.bind()

    private companion object {
        const val SECOND = 1_000L
        const val MINUTE = 60 * SECOND
    }
}
