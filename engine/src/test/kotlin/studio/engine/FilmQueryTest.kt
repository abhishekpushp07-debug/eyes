package studio.engine

import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import studio.engine.director.Pace
import studio.engine.director.RevealedWorld
import studio.engine.query.FilmAsk
import studio.engine.query.confirmLocalToolOption
import studio.engine.query.film
import studio.engine.query.filmQuestion
import studio.engine.query.localToolOptions
import studio.engine.query.routeAnswer
import studio.engine.query.visibleFilmTarget
import studio.engine.query.wall
import studio.engine.session.Intent
import studio.engine.vm.Input
import studio.kernel.AssetId
import studio.kernel.StoryInstant
import studio.script.model.ContactKind
import studio.script.model.ir.Body
import studio.script.model.ir.ChoiceResult
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Moment
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.RegionAt
import studio.script.model.ir.Resolution
import studio.script.model.ir.SpanTarget
import studio.script.model.ir.Stretch
import studio.script.model.ir.Target
import studio.script.model.story.DarkSpan
import studio.script.model.story.FeedCamera
import studio.script.model.story.FeedFilm
import studio.script.model.story.FeedRecord
import studio.script.model.story.FilmDef
import studio.script.model.story.FilmSize
import studio.script.model.story.FilmStills
import studio.script.model.story.FilmStrip
import studio.script.model.story.FilmTable
import studio.script.model.story.FilmThing
import studio.script.model.story.ThingPlace
import studio.script.model.story.WallFeed
import studio.script.model.story.WallLanes
import studio.script.model.story.WallSpan
import studio.script.model.story.WallSpec
import studio.script.model.story.WallTable
import studio.script.model.story.gap
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@Suppress("MagicNumber") // Frames, places and minutes of two invented films and one wall.
internal class FilmQueryTest {
    private val fixture = sample()
    private val thread =
        fixture.first.cast.threads
            .first()
    private val chat = OpContext.InThread(thread.id)
    private val alone = film("alone")
    private val seen = film("seen-by-a")
    private val starts = StoryInstant(1_000)
    private val feeds =
        listOf("a", "b", "c").map { id ->
            val films = if (id == "a") listOf(FeedFilm(seen.id, 0)) else emptyList()
            WallFeed(
                id,
                id.uppercase(),
                FeedCamera(AssetId("quiet")),
                FeedRecord(films, listOf(DarkSpan(300_000, 540_000))),
            )
        }
    private val spec = WallSpec("north", WALL, WallSpan(starts, 630_000), feeds)
    private val older = spec.copy(id = "older", item = -1, feeds = feeds.drop(1))
    private val way = Target.Sequence(listOf("a", "b").map(::camera))
    private val gap = SpanTarget(starts + 5, starts + 9, "north")

    @Test
    fun onlyThePlaceWithinTheToleranceIsRight() {
        val targets =
            listOf(Moment(alone.id, 50, 5), Stretch(alone.id, 20, 40, 3), RegionAt(alone.id, 60, "cart", 70))
        open("film(alone)", targets).use { time ->
            fun right(target: Target): Boolean {
                val frame = time.director.state.value
                assertTrue(time.director.visibleFilmTarget(frame, target), "$target")
                var sent = false
                assertTrue(time.director.routeAnswer(frame, Input.Submit(0, target), {}) { sent = true })
                return sent
            }
            assertEquals(listOf(false, true, true, false), listOf(44, 45, 55, 56).map { right(Moment(alone.id, it)) })
            val ends = listOf(17 to 43, 16 to 43, 17 to 44, 23 to 37, 24 to 37, 10 to 50)
            assertEquals(
                listOf(true, false, false, true, false, false),
                ends.map { (from, to) -> right(Stretch(alone.id, from, to)) },
            )
            assertEquals(
                listOf(false, true, true, false),
                listOf(59, 60, 70, 71).map { right(RegionAt(alone.id, it, "cart")) },
            )
        }
    }

    @Test
    fun thePageLearnsTheFormAndNeverThePlace() {
        open("film(alone)", listOf(Moment(alone.id, 50), RegionAt(alone.id, 60, "cart"))).use { time ->
            val question = assertNotNull(time.director.filmQuestion(time.director.state.value))
            assertEquals(setOf(FilmAsk.MOMENT, FilmAsk.THING), question.asks.toSet())
            assertEquals(listOf(alone), question.films.toList())
            assertNull(question.wall)
            assertNull(
                time.director.filmQuestion(
                    time.director.state.value
                        .copy(),
                ),
            )
        }
        open("wall(north)", listOf(way, gap, camera("a"), Stretch(seen.id, 1, 9)), wallAhead = false).use { time ->
            val question = assertNotNull(time.director.filmQuestion(time.director.state.value))
            assertEquals(setOf(FilmAsk.WAY, FilmAsk.GAP, FilmAsk.CAMERA, FilmAsk.STRETCH), question.asks.toSet())
            assertEquals(spec, question.wall?.wall)
        }
        for (broken in listOf("film(alone,alone,alone)", "wall(north,north)", "clip(alone)", "film(nobody)")) {
            open(
                broken,
                listOf(Moment(alone.id, 50)),
            ).use { assertNull(it.director.filmQuestion(it.director.state.value), broken) }
        }
    }

    @Test
    fun noPageOpensWhileTheStoryStandsStillOrAnotherToolAsks() {
        open("film(alone)", listOf(Moment(alone.id, 50))).use { time ->
            time.perform(Intent.Pause)
            assertNotNull(time.director.state.value.interaction)
            assertNull(time.director.filmQuestion(time.director.state.value))
            time.perform(Intent.Resume)
            assertNotNull(time.director.filmQuestion(time.director.state.value))
        }
        open("film(alone)", listOf(Moment(alone.id, 50)), tool = "clock").use { time ->
            assertNull(time.director.filmQuestion(time.director.state.value))
        }
    }

    @Test
    fun aWallOneMessageAheadIsNotThereEvenWhenTheSameWordsCameBefore() {
        open("wall(north)", listOf(way, gap, Moment(seen.id, 5)), wallAhead = true).use { time ->
            val frame = time.director.state.value
            assertNull(frame.wall("north"))
            assertEquals(older, frame.wall("older")?.wall)
            assertNull(frame.film(seen.id))
            assertNotNull(frame.film(alone.id))
            assertNull(time.director.filmQuestion(frame))
            for (target in listOf(way, gap, camera("a"), Moment(seen.id, 5))) {
                assertFalse(time.director.visibleFilmTarget(frame, target), "$target")
            }
        }
        open("wall(north)", listOf(way, gap)).use { time ->
            val frame = time.director.state.value
            assertNotNull(frame.wall("north"))
            assertEquals(seen, frame.film(seen.id))
            val late =
                frame.view
                    .items(chat)
                    .last()
                    .seq
            val cut = frame.copy(view = RevealedWorld(frame.view.raw, late.dec(), frame.view.pack))
            assertNull(cut.wall("north"))
            assertNull(cut.film(seen.id))
        }
    }

    @Test
    fun onlyWhatThePageShowsCanBePointedAt() {
        open("wall(north)", listOf(way, gap)).use { time ->
            val hole =
                WallLanes(
                    assertNotNull(
                        time.director.state.value
                            .wall("north"),
                    ),
                ).holes.single()

            fun can(target: Target) = time.director.visibleFilmTarget(time.director.state.value, target)
            val good =
                listOf(
                    way,
                    spec.gap(hole),
                    SpanTarget(starts, starts + 11, "north"),
                    camera("c"),
                    Moment(seen.id, 99),
                    RegionAt(seen.id, 10, "cart"),
                )
            assertEquals(gap, spec.gap(hole))
            for (target in good) assertTrue(can(target), "$target")
            val bad =
                listOf(
                    camera("d"),
                    Target.Hotspot(AssetId("south"), "a"),
                    Target.Sequence(listOf(camera("a"))),
                    Target.Sequence(listOf(camera("a"), gap)),
                    SpanTarget(starts + 5, starts + 12, "north"),
                    SpanTarget(starts + -1, starts + 9, "north"),
                    SpanTarget(starts + 5, starts + 9),
                    Moment(seen.id, 100),
                    Stretch(seen.id, 50, 100),
                    Moment(alone.id, 5),
                    RegionAt(seen.id, 9, "cart"),
                    RegionAt(seen.id, 10, "door"),
                )
            for (target in bad) assertFalse(can(target), "$target")
        }
    }

    @Test
    fun aWrongAnswerAlreadyGivenIsNotAskedForAgain() {
        val thing = RegionAt(alone.id, 60, "cart")
        open("film(alone)", listOf(Moment(alone.id, 50), thing), Resolution.RETRY).use { time ->
            time.perform(Intent.Play(Input.Submit(0, thing)))
            val question = assertNotNull(time.director.filmQuestion(time.director.state.value))
            assertEquals(setOf(FilmAsk.MOMENT), question.asks.toSet())
        }
    }

    @Test
    fun theThirdMissOpensTheListAndItsLineIsTheAnswer() {
        open("wall(north)", listOf(way, gap, camera("d"))).use { time ->
            val session = time.director
            val frame = session.state.value
            assertEquals(emptyList(), session.localToolOptions(frame, 2, 0))
            val rows = session.localToolOptions(frame, 3, 0)
            assertEquals(listOf("Option 0", "Option 1"), rows.map { it.label })
            assertTrue(session.confirmLocalToolOption(frame, rows.last(), 3, 0) { assertTrue(it) })
            time.advanceUntilIdle()
            assertEquals(Input.Submit(0, gap), session.journal.inputs.single())
        }
        open("wall(north)", listOf(way), wallAhead = true).use { time ->
            assertEquals(emptyList(), time.director.localToolOptions(time.director.state.value, 3, 0))
        }
    }

    private fun camera(id: String): Target = Target.Hotspot(AssetId("north"), id)

    private fun film(id: String): FilmDef {
        val box = listOf(0.1, 0.1, 0.2, 0.2)
        val still = AssetId("$id-still")
        val cart = FilmThing("cart", "The cart", listOf(ThingPlace(10, box), ThingPlace(80, box)))
        return FilmDef(
            AssetId(id),
            FilmSize(100, 25, 640, 360),
            FilmStills(still, FilmStrip(still, 4, 2)),
            things = listOf(cart),
        )
    }

    private val sender by lazy {
        val contacts = fixture.first.cast.contacts
        thread.members.first { id -> contacts.first { it.id == id }.kind != ContactKind.ME }
    }

    private fun open(
        artifact: String,
        targets: List<Target>,
        resolve: Resolution = Resolution.COMMIT,
        wallAhead: Boolean = false,
        tool: String = "film",
    ): SessionClock {
        val question =
            InteractionDef(
                Presentation.TOOL,
                tool,
                resolve,
                "Which?",
                null,
                targets.mapIndexed { index, target ->
                    val result = if (index == 0) ChoiceResult.RIGHT else ChoiceResult.WRONG
                    OptionDef("Option $index", result = result, targets = listOf(target))
                },
            )
        val wall = Op.Say(sender, Body.Text("North, ten minutes"))
        val video = Op.Say(sender, Body.Media("video", seconds = 4, assets = listOf(alone.id)))
        val start = listOf(Op.Enter(chat), wall, video)
        val ask = Op.Ask(0)
        val ops = start + (if (wallAhead) listOf(ask, wall) else listOf(wall, ask)) + Op.Lock("End", true)
        val table = WallTable(listOf(older, spec.copy(item = ops.lastIndexOf(wall))))
        val episode =
            EpisodePack(
                fixture.second.header,
                ops,
                listOf(question),
                direction = mapOf("choice.${ops.indexOf(ask)}" to buildJsonObject { put("artifact", artifact) }),
                tables =
                    mapOf(
                        "films" to FilmTable.TABLE.encode(FilmTable(listOf(alone, seen))),
                        "walls" to WallTable.TABLE.encode(table),
                    ),
            )
        return (fixture.first to episode).sessionClock().also { time ->
            time.perform(Intent.SetPace(Pace.INSTANT))
            time.perform(Intent.Unlock())
            time.perform(Intent.Focus(chat))
            assertNotNull(time.director.state.value.interaction)
        }
    }

    private companion object {
        const val WALL = 3
    }
}
