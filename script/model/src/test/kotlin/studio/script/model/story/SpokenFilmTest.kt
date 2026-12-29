package studio.script.model.story

import studio.kernel.AssetId
import studio.kernel.StoryInstant
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

@Suppress("MagicNumber") // Frames and seconds of an invented film.
internal class SpokenFilmTest {
    private val cart =
        FilmThing(
            "cart",
            "The cart",
            listOf(ThingPlace(40, listOf(0.0, 0.4, 0.2, 0.2)), ThingPlace(90, listOf(0.8, 0.4, 0.2, 0.2))),
        )
    private val film =
        FilmDef(
            AssetId("yard"),
            FilmSize(250, 25, 640, 360),
            FilmStills(AssetId("poster"), FilmStrip(AssetId("strip"), 4, 2)),
            FilmWords(
                listOf(MomentMark(100, 200, "The yard is empty."), MomentMark(50, 80, "A cart rolls past the door.")),
                listOf(HeardLine(60, 70, "Leave it there.", "The porter")),
            ),
            listOf(cart),
        )
    private val feed =
        WallFeed(
            "yard",
            "Yard",
            FeedCamera(AssetId("quiet"), fastMs = 5_000),
            FeedRecord(listOf(FeedFilm(film.id, 10_000)), listOf(DarkSpan(30_000, 40_000))),
        )
    private val clock =
        WallClock(
            WallSpec("north", 1, WallSpan(StoryInstant(1), 60_000), listOf(feed, feed.copy(id = "b"))),
            FilmTable(listOf(film)),
        )

    @Test
    fun whatIsSeenAndHeardStandsInItsOrderWithTheThingsInReach() {
        val lines = film.spoken()
        assertEquals(
            listOf("A cart rolls past the door.", "Leave it there.", "The yard is empty."),
            lines.map { it.text },
        )
        assertEquals(listOf(listOf("cart"), emptyList(), emptyList()), lines.map { line -> line.things.map { it.id } })
        assertEquals(listOf(65, 65, 150), lines.map { it.middle })
        val brief = film.copy(words = FilmWords(listOf(MomentMark(85, 200, "Something leaves."))))
        assertEquals(listOf(cart), brief.spoken().single().things)
        assertEquals(listOf(null, "The porter", null), lines.map { it.who })
    }

    @Test
    fun aCameraIsToldWithoutAGapAsItStandsNow() {
        val film = clock.spoken(feed)
        assertEquals(
            listOf(
                0L to 15_000L,
                15_000L to 25_000L,
                25_000L to 35_000L,
                35_000L to 45_000L,
                45_000L to 60_000L,
            ),
            film.map { it.from to it.until },
        )
        assertEquals(listOf(17_000L, 17_400L, 19_000L), (film[1] as SpokenPart.Film).lines.map { it.first })
        val slid = clock.shifted(feed, 17_200).spoken(feed)
        val left = (slid.first() as SpokenPart.Film).lines.map { (at, line) -> at to line.text }
        val cart = 0L to "A cart rolls past the door."
        assertEquals(listOf(cart, 200L to "Leave it there.", 1_800L to "The yard is empty."), left)
        for ((ms, first) in listOf(18_239L to "A cart rolls past the door.", 18_240L to "The yard is empty.")) {
            val told = clock.shifted(feed, ms).spoken(feed).first()
            assertEquals(
                first,
                assertIs<SpokenPart.Film>(told)
                    .lines
                    .first()
                    .second.text,
            )
        }
        assertEquals(SpokenPart.Still(42_800, 60_000, FeedPicture.Outside), slid.last())
    }

    @Test
    fun theListSaysWhatThePictureShows() {
        val random = Random(3)
        repeat(300) {
            val moved = clock.shifted(feed, random.nextLong(-59_000, 59_000))
            val parts = moved.spoken(feed)
            assertEquals(0L, parts.first().from)
            assertEquals(60_000L, parts.last().until)
            for ((a, b) in parts.zipWithNext()) assertEquals(a.until, b.from)
            for (place in 0L until 60_000L step 211) {
                val part = parts.single { place >= it.from && place < it.until }
                val picture = moved.picture(feed, place)
                assertEquals(picture is FeedPicture.Film, part is SpokenPart.Film)
                if (part is SpokenPart.Still) assertEquals(picture, part.picture)
            }
        }
    }
}
