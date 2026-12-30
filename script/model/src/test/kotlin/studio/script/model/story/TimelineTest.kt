package studio.script.model.story

import org.junit.Test
import studio.kernel.PlaceId
import studio.kernel.Rng
import studio.kernel.StoryClock
import studio.kernel.StoryDate
import studio.kernel.StoryInstant
import studio.script.model.ir.Target
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

/** A fact is written `source 21:00-21:10 @place ~offset /lane`; a time over 24:00 is the next day. */
class TimelineTest {
    @Test
    fun aSilenceRunsFromTheLastVouchedMinuteToTheNext() {
        val night = facts("gate 21:29", "call 21:00-21:10")
        val silence = night.gaps(ANY).single()
        assertEquals("call>gate 21:10-21:29 19", listOf(silence).text())
        assertEquals(listOf(silence), night.gaps(silence.minutes))
        assertEquals("", night.gaps(silence.minutes.inc()).text())
    }

    @Test
    fun aLongFactCoversTheShortOnesInsideIt() {
        val night = facts("watch 20:00-21:00", "a 20:05", "b 20:20-20:30", "c 21:15")
        assertEquals("watch>c 21:00-21:15 15", night.gaps(ANY).text())
    }

    @Test
    fun lanesDoNotVouchForEachOther() {
        val night = facts("a 20:00", "b 20:10 /other", "c 20:20")
        assertEquals("a>c 20:00-20:20 20", night.gaps(ANY).text())
    }

    @Test
    fun findingsOfAllLanesStandInTheOrderOfTheNight() {
        val night =
            facts(
                "a 21:00 @hall /late",
                "b 21:10 @hall /late",
                "c 21:10 @yard /late",
                "d 20:00 @hall /early",
                "e 20:10 @hall /early",
                "f 20:10 @yard /early",
            )
        assertEquals("d>e 20:00-20:10 10, a>b 21:00-21:10 10", night.gaps(ANY).text())
        assertEquals("e>f 20:10-20:10 0, b>c 21:10-21:10 0", night.clashes().text())
    }

    /** The lane that begins first has its finding last, so the order cannot come from the lanes. */
    @Test
    fun findingsStandByTheirOwnMinuteAndNotByTheirLane() {
        val night = facts("a 20:00-21:10 @hall", "b 21:00-22:00 @yard", "c 20:30 @hall /late", "d 20:30 @yard /late")
        assertEquals("c>d 20:30-20:30 0, a>b 21:00-21:10 0", night.clashes().text())
        val quiet = facts("a 20:00-21:00", "b 22:00", "c 20:30 /late", "d 20:50 /late")
        assertEquals("c>d 20:30-20:50 20, a>b 21:00-22:00 60", quiet.gaps(ANY).text())
    }

    @Test
    fun noSilenceIsShorterThanAMinute() {
        val night = facts("a 21:00-21:10", "b 21:10", "c 21:05")
        assertEquals("", night.gaps(ANY.dec()).text())
        assertEquals("", night.gaps(-ANY).text())
    }

    @Test
    fun aSilenceMayCrossMidnight() {
        assertEquals("a>b 23:50-00:09 19", facts("a 23:50", "b 24:09").gaps(ANY).text())
    }

    /** Ten years are no silence. Three days are one, as long as somebody else's days go on. */
    @Test
    fun noSilenceReachesFromOneNightIntoAnother() {
        val old = facts("a 20:00", "b 20:19")
        val now = facts("c 68:20", "d 68:50", "e 70:00 /other")
        assertEquals("a>b 20:00-20:19 19, c>d 20:20-20:50 30", (now + old).gaps(ANY).text())
        assertEquals(listOf(old, now), (now + old).nights())
        assertEquals("b>c 20:19-20:19 2880", (old + facts("c 68:19")).gaps(HOUR.toInt()).text())
        val between = facts("f 21:00-70:00 /other")
        assertEquals("b>c 20:19-20:20 2881", (old + between + now).gaps(HOUR.toInt()).text())
        assertEquals(emptyList(), facts().nights())
    }

    @Test
    fun oneLaneInTwoPlacesIsAClash() {
        val night = facts("seen 21:10-21:50 @yard", "inside 21:00-21:30 @hall")
        assertEquals("inside>seen 21:10-21:30 0", night.clashes().text())
        assertEquals("", facts("seen 21:10 @yard", "inside 21:00-21:30 @hall /other", "x 21:00-22:00").clashes().text())
    }

    @Test
    fun leavingAndArrivingInOneMinuteIsNoClashUntilTheRoadIsKnown() {
        val road = listOf(way("yard hall 25"))
        val night = facts("inside 21:00-21:30 @hall", "seen 21:30 @yard")
        assertEquals("", night.clashes().text())
        assertEquals("inside>seen 21:30-21:30 25", night.clashes(road).text())
        assertEquals("", facts("inside 21:00-21:30 @hall", "seen 21:55 @yard").clashes(road).text())
        assertEquals("inside>seen 21:30-21:54 25", facts("inside 21:30 @hall", "seen 21:54 @yard").clashes(road).text())
    }

    @Test
    fun twoSightingsInOneMinuteClashAndTwoNamesOfOneSpotDoNot() {
        val night = facts("a 21:00 @hall", "b 21:00 @yard")
        assertEquals("a>b 21:00-21:00 0", night.clashes().text())
        assertEquals("", night.clashes(listOf(way("hall yard 0"))).text())
    }

    /** Whichever name of the spot a source uses, the road is as long. */
    @Test
    fun namesOfOneSpotShareTheirRoads() {
        val roads = listOf("yard hall 25", "hall lobby 0", "porch lobby 0", "gate yard 0", "gate porch 30").map(::way)
        for (here in listOf("hall", "lobby", "porch")) {
            for (there in listOf("yard", "gate")) {
                val night = facts("a 21:00 @$here", "b 21:24 @$there")
                assertEquals("a>b 21:00-21:24 25", night.clashes(roads).text(), "$here $there")
                assertEquals("", facts("a 21:00 @$here", "b 21:25 @$there").clashes(roads).text())
            }
            assertEquals("", facts("a 21:00 @$here", "b 21:00 @hall").clashes(roads).text())
        }
    }

    /** Three names of one spot, and only the last of them has a road. */
    @Test
    fun aRoadIsSharedAlongAChainOfNames() {
        val chain = listOf(way("hall lobby 0"), way("lobby porch 0"), way("porch yard 25"))
        val night = facts("a 21:00 @hall", "b 21:10 @yard")
        for (ways in listOf(chain, chain.reversed())) {
            assertEquals("a>b 21:00-21:10 25", night.clashes(ways).text())
        }
        assertEquals("", night.clashes(chain.drop(ANY)).text())
    }

    /** The longest stay is remembered: a short sighting inside it does not hide it from what comes later. */
    @Test
    fun aShortSightingDoesNotHideALongStay() {
        val night = facts("stay 21:00-22:00 @hall", "a 21:05 @hall", "b 21:20 @yard")
        assertEquals("stay>b 21:20-21:20 0", night.clashes().text())
        // Of two that end together the later one is the closest.
        val both = facts("stay 21:00-22:00 @hall", "late 21:10-22:00 @hall", "b 21:20 @yard")
        assertEquals("late>b 21:20-21:20 0", both.clashes().text())
    }

    /** The gate's clock runs seven minutes fast. Its fact keeps what it printed and stands where it belongs. */
    @Test
    fun aCorrectedClockBringsOutTheClash() {
        assertEquals("", facts("home 20:30-21:05 @hall", "gate 21:07 @yard").clashes().text())
        val corrected = facts("home 20:30-21:05 @hall", "gate 21:07 @yard ~-7")
        assertEquals("home>gate 21:00-21:00 0", corrected.clashes().text())
        assertEquals(
            "21:07",
            corrected
                .last()
                .shown.clock
                .format(),
        )
    }

    /** Held against a minute-by-minute count that knows nothing of sorting or sweeping. */
    @Test
    fun theSweepAgreesWithCountingEveryMinute() {
        var random = Rng(SEED)

        fun draw(bound: Int): Int = random.nextInt(bound).also { random = it.second }.first
        repeat(ROUNDS) {
            val night =
                List(draw(ROWS).inc()) { row ->
                    fact("r$row 10:00 @p${draw(PLACES)} ~${draw(SPREAD)}").copy(lasts = draw(LONGEST))
                }
            val vouched = night.flatMap { it.at.epochMinute..it.until.epochMinute }.toSortedSet()
            val silences = vouched.zipWithNext().filter { (a, b) -> b - a >= SHORTEST }
            assertEquals(silences, night.gaps(SHORTEST).gapTimes())
            assertEquals(
                silences,
                random
                    .shuffled(night)
                    .first
                    .gaps(SHORTEST)
                    .gapTimes(),
            )
            val road = draw(LONGEST).inc()
            for (ways in listOf(emptyList(), listOf(way("p0 p1 0"), way("p1 p2 $road"), way("p3 p0 $road")))) {
                assertEquals(night.outOfReach(ways), night.clashes(ways).map { it.second.source }.toSet())
            }
        }
    }

    @Test
    fun theChronologyStandsInTrueOrderWithItsMarks() {
        val night = facts("gate 21:36 ~-7", "call 21:00-21:10")
        val gap = night.gaps(ANY).single()
        val paper = Chronology(night, listOf(gap, gap)).rows
        assertEquals("call 21:00-21:10, call>gate 21:10-21:29, gate 21:29-21:29", paper.joinToString { it.line() })
        assertEquals(paper, Chronology(night.reversed(), listOf(gap)).rows)
    }

    /** What the player marked is a silence or a contradiction. A fact handed in as a mark is not a second row. */
    @Test
    fun aFactStandsBeforeTheMarkOfItsMinuteAndIsNoMarkItself() {
        val night = facts("a 21:00", "b 21:00", "c 21:20")
        val marks = night.gaps(ANY) + night
        assertEquals(
            "a 21:00-21:00, b 21:00-21:00, b>c 21:00-21:20, c 21:20-21:20",
            Chronology(night, marks).rows.joinToString { it.line() },
        )
        assertEquals("", Chronology(emptyList(), night).rows.joinToString { it.line() })
    }

    @Test
    fun aFactCannotEndBeforeItBegins() {
        assertFailsWith<IllegalArgumentException> { fact("a 21:00").copy(lasts = -ANY) }
    }
}

/** Every fact that an earlier one of another spot leaves no time for. The first way only joins two names. */
private fun List<LaneFact>.outOfReach(ways: List<Way>): Set<Target> {
    val twin = ways.firstOrNull()

    fun spot(place: PlaceId?) = if (place == twin?.from) twin?.to else place
    val order = sortedBy { it.at }
    val late =
        order.filterIndexed { index, later ->
            order.take(index).any { sooner ->
                val ends = setOf(spot(sooner.place), spot(later.place))
                val road = ways.firstOrNull { setOf(spot(it.from), spot(it.to)) == ends }?.minutes ?: ANY.dec()
                val together = later.at < sooner.until || later.at == sooner.at
                ends.size > ANY && (together || later.at - sooner.until < road)
            }
        }
    return late.map { it.source }.toSet()
}

private fun facts(vararg lines: String) = lines.map(::fact)

private fun fact(line: String): LaneFact {
    val (source, stay) = line.split(' ')
    val marks = line.split(' ').associate { it.first() to it.drop(MARK) }
    val times = stay.split('-').map(::instant)
    return LaneFact(
        source = Target.Text(source),
        lane = LaneId(marks['/'] ?: "first"),
        shown = times.first(),
        lasts = (times.last() - times.first()).toInt(),
        place = marks['@']?.let(::PlaceId),
        offset = (marks['~'] ?: "0").toInt(),
    )
}

private fun way(line: String): Way {
    val (from, to, minutes) = line.split(' ')
    return Way(PlaceId(from), PlaceId(to), minutes.toInt())
}

private fun instant(text: String): StoryInstant {
    val (hours, minutes) = text.split(':').map { it.toLong() }
    return MIDNIGHT + (hours * HOUR + minutes)
}

private fun List<TimelineRow>.gapTimes() = map { it.at.epochMinute to it.until.epochMinute }

private fun TimelineRow.line(): String {
    val names = sources.joinToString(">") { (it as Target.Text).folded }
    return "$names ${at.clock.format()}-${until.clock.format()}"
}

private fun List<TimelineRow>.text() =
    joinToString { row -> "${row.line()} ${if (row is Gap) row.minutes else (row as Clash).needs}" }

private val MIDNIGHT =
    StoryInstant(
        checkNotNull(StoryDate.parse("22 Feb 2028").getOrNull()),
        checkNotNull(StoryClock.parse("00:00").getOrNull()),
    )
private const val ANY = 1
private const val MARK = 1
private const val HOUR = 60L
private const val SEED = 67L
private const val ROUNDS = 300
private const val ROWS = 13
private const val PLACES = 4
private const val SPREAD = 90
private const val LONGEST = 9
private const val SHORTEST = 2
