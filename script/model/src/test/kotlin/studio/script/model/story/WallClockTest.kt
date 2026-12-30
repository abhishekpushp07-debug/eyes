package studio.script.model.story

import studio.kernel.AssetId
import studio.kernel.StoryInstant
import studio.script.model.ir.SpanTarget
import studio.script.model.ir.Target
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

@Suppress("MagicNumber") // Minutes and frames of invented walls.
internal class WallClockTest {
    private val films =
        FilmTable(
            listOf(15 to 105, 24 to 480, 25 to 300, 30 to 900).map { (fps, frames) ->
                val still = AssetId("still-$fps")
                FilmDef(
                    AssetId("film-$fps"),
                    FilmSize(frames, fps, 960, 540),
                    FilmStills(still, FilmStrip(still, 4, 2)),
                )
            },
        )

    @Test
    fun setRightEveryCameraShowsTheFrameOfOneMillisecond() {
        val whole =
            List(6) {
                feed(
                    "c$it",
                    fast = (it - 2) * MINUTE,
                    films =
                        listOf(
                            FeedFilm(
                                films.films[it % 4].id,
                                5 * MINUTE,
                            ),
                        ),
                )
            }
        val clock = WallClock(wall(whole), films).right()
        repeat(10_000) { step ->
            val place = step * 120L
            for ((index, feed) in whole.withIndex()) {
                val time = checkNotNull(films.films[index % 4].size.clock)
                val into = place - 5 * MINUTE
                val picture = clock.picture(feed, place)
                if (into in 0 until time.durationMs) {
                    assertEquals(time.frameAt(into), assertIs<FeedPicture.Film>(picture).frame)
                } else {
                    assertTrue(picture !is FeedPicture.Film)
                }
            }
        }
    }

    @Test
    fun aFastCameraPrintsLaterAndItsLaneLooksWhole() {
        val fast = feed("fast", fast = 4 * MINUTE, films = listOf(FeedFilm(films.films[0].id, 6 * MINUTE)))
        val clock = WallClock(wall(listOf(fast, feed("other"))), films)
        assertEquals(0, assertIs<FeedPicture.Film>(clock.picture(fast, 10 * MINUTE)).frame)
        assertEquals(FeedPicture.Quiet, clock.picture(fast, 6 * MINUTE))
        assertEquals(FeedPicture.Quiet, clock.picture(fast, 0))
        assertEquals(FeedPicture.Quiet, clock.picture(fast, 20 * MINUTE - 1))
        val right = clock.shifted(fast, 4 * MINUTE)
        assertEquals(0, assertIs<FeedPicture.Film>(right.picture(fast, 6 * MINUTE)).frame)
        assertEquals(10 * MINUTE, right.printed(fast, 6 * MINUTE))
        assertEquals(FeedPicture.Quiet, right.picture(fast, 16 * MINUTE - 1))
        assertEquals(FeedPicture.Outside, right.picture(fast, 16 * MINUTE))
        assertEquals(clock.picture(fast, 10 * MINUTE), right.shifted(fast, 0).picture(fast, 10 * MINUTE))
        assertEquals(20 * MINUTE - 1, clock.shift(clock.shifted(fast, 99 * MINUTE), fast))
        val told = fast.copy(camera = fast.camera.copy(known = true))
        assertIs<FeedPicture.Film>(WallClock(wall(listOf(told, feed("other"))), films).picture(told, 6 * MINUTE))
    }

    /** The story may have told of a clock in between. What he has set himself is his. */
    @Test
    fun atTheNextQuestionHisClocksStandAsHeLeftThem() {
        val (one, two, three) = listOf("one", "two", "three").map { feed(it, fast = 4 * MINUTE) }
        val opened = WallClock(wall(listOf(one, two, three)), films)
        val left = opened.shifted(one, MINUTE)
        val next = listOf(one, two).fold(opened) { clock, feed -> clock.shifted(feed, 4 * MINUTE) }.after(left)
        assertEquals(listOf(MINUTE, 4 * MINUTE, 0), listOf(one, two, three).map(next::shift))
        assertEquals(0, next.after(left.shifted(one, 0)).shift(one), "set back by hand")
    }

    @Test
    fun aHoleOpensOnlyWhenTheClockIsRight() {
        val a = feed("a", dark = listOf(DarkSpan(8 * MINUTE, 13 * MINUTE)))
        val b =
            feed(
                "b",
                fast = 6 * MINUTE,
                dark =
                    listOf(
                        DarkSpan(5 * MINUTE, 9 * MINUTE),
                        DarkSpan(
                            9 * MINUTE,
                            12 * MINUTE,
                        ),
                    ),
            )
        val clock = WallClock(wall(listOf(a, b)), films)
        assertEquals(listOf(LanePart(11 * MINUTE, 13 * MINUTE)), WallLanes(clock).holes)
        val hole = WallLanes(clock.shifted(b, 6 * MINUTE)).holes.single()
        assertEquals(LanePart(8 * MINUTE, 12 * MINUTE), hole)
        assertEquals(8L..12L, hole.minutes())
        assertEquals(7L..13L, LanePart(8 * MINUTE - 1, 12 * MINUTE + 1).minutes())
        assertEquals(emptyList(), WallLanes(clock.shifted(b, -3 * MINUTE)).holes)
    }

    @Test
    fun aWrongClockHidesTheHole() {
        val a = feed("a", dark = listOf(DarkSpan(8 * MINUTE, 12 * MINUTE)))
        val b = a.copy(id = "b", camera = a.camera.copy(fastMs = 4 * MINUTE))
        val clock = WallClock(wall(listOf(a, b)), films)
        assertEquals(emptyList(), WallLanes(clock).holes)
        val hole = WallLanes(clock.right()).holes.single()
        assertEquals(8L..12L, hole.minutes())
        val starts = clock.wall.span.starts
        assertEquals(SpanTarget(starts + 8, starts + 12, "north"), clock.wall.gap(hole))
    }

    @Test
    fun aCameraWithNothingAtAllIsQuietAndLeadsNowhere() {
        val bare = listOf(feed("a"), feed("b"))
        val lanes = WallLanes(WallClock(wall(bare), films))
        assertEquals(emptyList(), lanes[bare.first()] + lanes.holes)
        assertEquals(null to null, lanes.next(0) to lanes.before(20 * MINUTE))
        val broken = WallClock(wall(emptyList(), 0), films)
        assertEquals(emptyList(), WallLanes(broken).holes)
        assertEquals(FeedPicture.Outside, broken.shifted(bare.first(), 5).picture(bare.first(), 0))
    }

    @Test
    fun aJumpLeavesTheFilmItStandsOn() {
        val film = films.films[0].id
        val feeds = listOf(feed("a", films = listOf(FeedFilm(film, MINUTE), FeedFilm(film, 3 * MINUTE))), feed("b"))
        val lanes = WallLanes(WallClock(wall(feeds), films))
        assertEquals(listOf(MINUTE, 3 * MINUTE, null), listOf(0, MINUTE, 3 * MINUTE).map(lanes::next))
        assertEquals(listOf(null, MINUTE, 3 * MINUTE), listOf(MINUTE, 3 * MINUTE, 3 * MINUTE + 1).map(lanes::before))
    }

    @Test
    fun aFilmThatTheEdgeCutsGoesOnWhereItIs() {
        val film = films.films[1] // Twenty seconds at 24 frames.
        val feed = feed("a", fast = MINUTE, films = listOf(FeedFilm(film.id, 0)))
        val clock = WallClock(wall(listOf(feed, feed("b"))), films)
        val early = clock.shifted(feed, MINUTE + 5_000)
        assertEquals(LanePart(0, 15_000, film.id, cut = 5_000), WallLanes(early)[feed].single())
        assertEquals(FeedPicture.Film(film.id, 120), early.picture(feed, 0))
        val late = clock.shifted(feed, MINUTE - 20 * MINUTE + 8_000)
        assertEquals(LanePart(20 * MINUTE - 8_000, 20 * MINUTE, film.id), WallLanes(late)[feed].single())
        assertEquals(FeedPicture.Film(film.id, 191), late.picture(feed, 20 * MINUTE - 1))
    }

    @Test
    fun aCameraWhoseRecordIsOverMakesNoHole() {
        val a = feed("a", dark = listOf(DarkSpan(15 * MINUTE, 20 * MINUTE)))
        val b = feed("b", fast = 3 * MINUTE, dark = listOf(DarkSpan(15 * MINUTE, 17 * MINUTE)))
        assertEquals(
            LanePart(15 * MINUTE, 17 * MINUTE),
            WallLanes(WallClock(wall(listOf(a, b)), films).right()).holes.single(),
        )
    }

    @Test
    fun theLanesAgreeWithTheCountOfEveryMoment() {
        val dice = Dice(7)
        repeat(200) {
            val feeds = List(dice.draw(2, 7)) { dice.feed("c$it") }
            var clock = WallClock(wall(feeds, 60_000), films)
            assertEquals(emptyList(), clock.wall.faults(films))
            for (feed in feeds) clock = clock.shifted(feed, dice.draw(-20_000, 20_000).toLong())
            val lanes = WallLanes(clock)
            for (place in 0L until 60_000L step 97) {
                val seen = feeds.map { clock.picture(it, place) }
                for ((feed, picture) in feeds.zip(seen)) {
                    val part = lanes[feed].singleOrNull { place >= it.from && place < it.until }
                    assertEquals((picture as? FeedPicture.Film)?.film, part?.film)
                    assertEquals(picture is FeedPicture.Dark, part != null && part.film == null)
                }
                assertEquals(seen.any { it is FeedPicture.Film }, lanes.busy(place))
                assertEquals(
                    seen.all { it is FeedPicture.Dark },
                    lanes.holes.any { place >= it.from && place < it.until },
                )
                val next = lanes.next(place) ?: 60_000L
                if (!lanes.busy(place)) assertTrue((place until next step 97).none(lanes::busy))
                assertTrue((lanes.before(place) ?: -1) < place)
            }
        }
    }

    @Test
    fun aTrailIsWhereThePlayerLooked() {
        val exit = FeedExit("door", "The door", listOf(0.0, 0.0, 0.1, 1.0), listOf("d", "b"))
        val feeds = listOf("a", "b", "c", "d").map { feed(it) }
        val wall = wall(feeds.map { if (it.id == "a") it.copy(exits = listOf(exit)) else it })
        val (a, b, c, d) = wall.feeds
        val empty = WallTrail(wall)
        assertNull(empty.answer)
        assertEquals(listOf("b", "d"), empty.behind(exit).map { it.id })
        val way = empty.follow(a, 5, b).follow(b, 9, d)
        assertEquals(listOf(5L, 9L, null), way.steps.map { it.left })
        assertEquals(Target.Sequence(listOf(a, b, d).map(wall::camera)), way.answer)
        assertTrue(way.answer != empty.follow(a, 5, d).answer)
        assertEquals(
            listOf(a, b, c),
            way
                .back()
                .follow(b, 11, c)
                .steps
                .map { it.feed },
        )
        assertEquals(listOf(a, b), way.back().steps.map { it.feed })
        assertNull(way.back().back().answer)
        assertEquals(listOf(c, a), way.follow(c, 12, a).steps.map { it.feed })
        val ring = (feeds + feed("e") + feed("f")).let { it + it.first() }
        val round =
            ring.zipWithNext().fold(
                WallTrail(wall(ring.dropLast(1))),
            ) { trail, (from, to) -> trail.follow(from, 1, to) }
        assertEquals(ring, round.steps.map { it.feed })
        assertEquals(listOf(a, b, d, a), way.follow(d, 12, a).steps.map { it.feed })
    }

    private fun WallClock.shift(
        other: WallClock,
        feed: WallFeed,
    ) = other.shift(feed)

    private fun Dice.feed(id: String): WallFeed {
        val fast = draw(-10_000, 10_000).toLong()
        var free = -fast
        val shown = mutableListOf<FeedFilm>()
        val dark = mutableListOf<DarkSpan>()
        while (true) {
            val at = free + draw(0, 15_000)
            val film = if (coin()) films.films[draw(0, 4)] else null
            free = at + (film?.size?.clock?.durationMs ?: draw(1, 20_000).toLong())
            if (free > 60_000 - fast) break
            if (film == null) dark += DarkSpan(at, free) else shown += FeedFilm(film.id, at)
        }
        return feed(id, fast, shown, dark)
    }

    private fun feed(
        id: String,
        fast: Long = 0,
        films: List<FeedFilm> = emptyList(),
        dark: List<DarkSpan> = emptyList(),
    ) = WallFeed(id, id.uppercase(), FeedCamera(AssetId("$id-quiet"), fast), FeedRecord(films, dark))

    private fun wall(
        feeds: List<WallFeed>,
        length: Long = 20 * MINUTE,
    ) = WallSpec("north", 3, WallSpan(StoryInstant(1_000), length), feeds)

    private companion object {
        const val MINUTE = 60_000L
    }
}
