package studio.script.model.story

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import studio.kernel.AssetId
import studio.kernel.SeasonId
import studio.kernel.StoryDate
import studio.kernel.StoryInstant
import studio.kernel.TitleId
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Moment
import studio.script.model.ir.Op
import studio.script.model.ir.OptionDef
import studio.script.model.ir.PackHeader
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

@Suppress("MagicNumber") // Frames, milliseconds and picture parts of two invented cameras.
internal class WallTableTest {
    private val film =
        FilmDef(
            AssetId("yard-a"),
            FilmSize(100, 25, 640, 360),
            FilmStills(AssetId("yard-a-poster"), FilmStrip(AssetId("yard-a-strip"), 4, 2, 7)),
            FilmWords(listOf(MomentMark(10, 30, "A cart crosses the yard.")), listOf(HeardLine(5, 9, "[a bell]"))),
            listOf(
                FilmThing(
                    "cart",
                    "The cart",
                    listOf(ThingPlace(10, listOf(0.0, 0.4, 0.2, 0.2)), ThingPlace(30, listOf(0.8, 0.4, 0.2, 0.2))),
                ),
            ),
        )
    private val films = FilmTable(listOf(film))
    private val exit = FeedExit("left", "The left edge", listOf(0.0, 0.2, 0.1, 0.8), listOf("roof", "gate"))
    private val yard =
        WallFeed(
            "yard",
            "Yard",
            FeedCamera(AssetId("yard-quiet"), fastMs = 4_000),
            FeedRecord(listOf(FeedFilm(film.id, 10_000)), listOf(DarkSpan(20_000, 30_000))),
        )
    private val gate = WallFeed("gate", "Gate", FeedCamera(AssetId("gate-quiet")))
    private val roof = WallFeed("roof", "Roof", FeedCamera(AssetId("roof-quiet"), fastMs = -59_999))
    private val leaving = yard.copy(exits = listOf(exit))
    private val wall = WallSpec("north", 12, WallSpan(StoryInstant(1_000), 60_000), listOf(leaving, gate, roof))

    @Test
    fun bothTablesSurviveTheTripThroughJson() {
        val walls = WallTable(listOf(wall))
        val filmJson = FilmTable.TABLE.encode(films)
        val wallJson = WallTable.TABLE.encode(walls)
        assertEquals(films, FilmTable.TABLE.decode(filmJson))
        assertEquals(walls, WallTable.TABLE.decode(wallJson))
        assertNull(WallTable.TABLE.decode(JsonObject(mapOf("walls" to JsonPrimitive(3)))))
        val later = "later" to JsonPrimitive(true)
        assertNull(WallTable.TABLE.decode(JsonObject(wallJson + later)))
        assertNull(FilmTable.TABLE.decode(JsonObject(filmJson + later)))
        assertEquals(emptyList(), films.faults() + walls.faults(films))
    }

    /** One question whose right answer is this frame. */
    private fun asked(frame: Int): EpisodePack {
        val header = PackHeader(TitleId("sample"), SeasonId("s1"), 1, "", StoryDate(2028, 1, 1), "")
        val then = OptionDef("Then", targets = listOf(Moment(film.id, frame, 5)))
        val question = InteractionDef(Presentation.TOOL, "film", Resolution.COMMIT, "When?", null, listOf(then))
        return EpisodePack(header, listOf(Op.Ask(0)), listOf(question)).withHashes()
    }

    @Test
    fun anUpdateThatBringsOrMendsAFilmRestartsNoSavedGame() {
        val log = asked(20)
        val pictures =
            mapOf(
                FilmTable.TABLE.run { name to encode(films) },
                WallTable.TABLE.run { name to encode(WallTable(listOf(wall))) },
            )
        val filmed = log.withTables(emptyMap(), pictures).withHashes()
        assertEquals(films to WallTable(listOf(wall)), FilmTable.TABLE.of(filmed) to WallTable.TABLE.of(filmed))
        for (update in listOf(filmed, asked(24))) {
            assertNotEquals(log.header.contentHash, update.header.contentHash, "the phone sees that it is another pack")
            assertEquals(log.header.structureHash, update.header.structureHash)
        }
    }

    @Test
    fun aStillBelongsToTheFramesAfterIt() {
        val strip = film.stills.strip
        for (still in 0 until strip.count) {
            val opens = strip.frameOf(still, 100)
            assertEquals(still, strip.stillAt(opens, 100))
            if (still > 0) assertEquals(still - 1, strip.stillAt(opens - 1, 100))
        }
        assertEquals(6, strip.stillAt(99, 100))
    }

    @Test
    fun aThingMovesInAStraightLineAndIsNowhereElse() {
        val cart = film.things.single()
        assertNull(cart.at(9))
        assertEquals(listOf(0.4, 0.4, 0.2, 0.2), assertNotNull(cart.at(20)).coords)
        assertEquals("rect", cart.at(30)?.shape)
        assertNull(cart.at(31))
    }

    @Test
    fun everyFaultOfAFilmIsNamed() {
        fun faults(change: FilmDef.() -> FilmDef) = film.change().faults().single()
        assertEquals("the size is impossible", faults { copy(size = size.copy(fps = 0)) })
        assertEquals(
            "the strip has not that many stills",
            faults {
                copy(stills = stills.copy(strip = stills.strip.copy(count = 9)))
            },
        )
        val late = MomentMark(90, 100, "Too late.")
        assertEquals(
            "the moment at frame 90 has no words or lies outside the film",
            faults { copy(words = FilmWords(listOf(late))) },
        )
        assertEquals("two things are called 'cart'", faults { copy(things = things + things) })
        val away = FilmThing("cart", "The cart", listOf(ThingPlace(1, listOf(0.9, 0.4, 0.2, 0.2))))
        assertEquals("'cart' has no name, no shape, or leaves the film", faults { copy(things = listOf(away)) })
        val back = listOf(ThingPlace(9, listOf(0.1, 0.4, 0.2, 0.2)), ThingPlace(9, listOf(0.1, 0.4, 0.2, 0.2)))
        assertEquals(
            "'cart' has no name, no shape, or leaves the film",
            faults {
                copy(things = listOf(away.copy(path = back)))
            },
        )
    }

    @Test
    fun anOpeningFilmIsShortAndHasWords() {
        fun faults(change: FilmDef.() -> FilmDef) = FilmTable(listOf(film.change()), film.id).faults()
        assertEquals(emptyList(), faults { this })
        assertEquals(emptyList(), faults { copy(size = size.copy(frames = 3_000)) })
        assertEquals(
            "the opening film runs longer than two minutes",
            faults {
                copy(size = size.copy(frames = 3_001))
            }.single(),
        )
        assertEquals(
            "the opening film has no words for somebody who cannot see it",
            faults { copy(words = words.copy(seen = emptyList())) }.single(),
        )
        assertEquals(
            "the opening film 'none' is not among the films",
            FilmTable(listOf(film), AssetId("none")).faults().single(),
        )
    }

    @Test
    fun everyFaultOfAWallIsNamed() {
        fun faults(vararg feeds: WallFeed) = wall.copy(feeds = feeds.toList()).faults(films)
        assertEquals("a wall has two to six cameras", faults(gate).single())
        assertEquals(
            "a wall shows at most one hour",
            wall.copy(span = wall.span.copy(lengthMs = 3_600_001)).faults(films).single(),
        )
        assertEquals(
            listOf("two cameras are called 'gate'", "two cameras carry the name 'Gate'"),
            faults(gate, gate, yard),
        )
        val over = yard.copy(record = FeedRecord(yard.record.films, listOf(DarkSpan(13_999, 14_500))))
        assertEquals("camera 'yard': two films, or a film and a dark part, overlap", faults(over, gate).single())
        val next = yard.copy(record = FeedRecord(yard.record.films, listOf(DarkSpan(14_000, 56_000))))
        assertEquals(emptyList(), faults(next, gate))
        val beyond = yard.copy(record = FeedRecord(dark = listOf(DarkSpan(55_000, 56_001))))
        assertEquals("camera 'yard': something lies outside what the camera recorded", faults(beyond, gate).single())
        val told = yard.copy(camera = yard.camera.copy(known = true), record = next.record)
        assertEquals(emptyList(), faults(told.copy(record = FeedRecord(dark = listOf(DarkSpan(0, 60_000)))), gate))
        val lost = yard.copy(record = FeedRecord(listOf(FeedFilm(AssetId("none"), 0))))
        assertEquals("camera 'yard': there is no film 'none'", faults(lost, gate).single())
        val nowhere = "camera 'yard': the way out 'left' does not lead to two other cameras"
        for (to in listOf(
            emptyList(),
            listOf("gate"),
            listOf("gate", "gate"),
            listOf("yard", "gate"),
            listOf("gate", "x"),
        )) {
            assertEquals(nowhere, faults(yard.copy(exits = listOf(exit.copy(to = to))), gate, roof).single(), "$to")
        }
        val out = yard.copy(exits = listOf(exit.copy(coords = listOf(0.95, 0.2, 0.1, 0.8))))
        assertEquals("camera 'yard': the way out 'left' lies outside the picture", faults(out, gate, roof).single())
        assertEquals(
            "camera 'yard': two ways out are called 'left'",
            faults(yard.copy(exits = listOf(exit, exit)), gate, roof).single(),
        )
    }

    /** An answer names the wall as an asset, and a save that holds an impossible id cannot be read again. */
    @Test
    fun aWallNobodyCouldAnswerIsNamed() {
        assertEquals(
            "its id has to be a short name in small letters",
            wall.copy(id = "North wall").faults(films).single(),
        )
        val far = roof.copy(camera = roof.camera.copy(fastMs = -60_000))
        assertEquals(
            "camera 'roof': its clock is further off than the wall is long",
            wall.copy(feeds = listOf(gate, far)).faults(films).single(),
        )
        assertEquals(
            "camera 'roof': it has no name",
            wall.copy(feeds = listOf(gate, roof.copy(label = " "))).faults(films).single(),
        )
    }
}
