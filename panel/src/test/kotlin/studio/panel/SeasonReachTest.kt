package studio.panel

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Test
import studio.script.model.seal.BuildMark
import java.util.Random
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

private const val SEASON = 1
private const val LINE = 9
private const val EDITION = 7

/** People for the counts of a whole season of three episodes. */
internal object SeasonPeople {
    const val EPISODES = 3
    const val EPILOGUE = 4
    const val TODAY = 100

    /** Exactly so long ago that he counts as silent. */
    const val SILENT = TODAY - PanelReport.SILENT_DAYS
    val last = PanelEpisode(SEASON, EPISODES)
    val yes = PanelYes(SEASON, SEASON)
    private val random = Random(EDITION.toLong())

    fun mark(): BuildMark = BuildMark.create(ByteArray(BuildMark.LENGTH).also(random::nextBytes))

    fun at(episode: Int): PanelLine = PanelLine(SEASON, episode, LINE, EDITION)

    /** `1 finished, 2 left`: the episode, and what happened in it. */
    fun road(
        text: String,
        day: Int = SILENT,
    ): List<PanelRecord> =
        text.split(", ").map { row ->
            val at = at(row.substringBefore(' ').toInt())
            if (row.endsWith(
                    "finished",
                )
            ) {
                PanelRecord.Finished(at, PanelDay(day))
            } else {
                PanelRecord.Left(at, PanelDay(day))
            }
        }

    fun people(
        number: Int,
        records: List<PanelRecord>,
    ): List<PanelFile> = List(number) { PanelFile(mark(), yes, records) }

    fun reach(files: List<PanelFile>): SeasonReach? = SeasonReach.of(files, last, PanelDay(TODAY))
}

class SeasonReachTest {
    private val ended = SeasonPeople.road("1 finished, 3 finished")
    private val four = FIVE.dec()

    private fun people(
        number: Int,
        road: String,
        day: Int = SeasonPeople.SILENT,
    ) = SeasonPeople.people(number, SeasonPeople.road(road, day))

    /** All that can be asked, in one line. */
    private fun counts(files: List<PanelFile>): String =
        with(assertNotNull(SeasonPeople.reach(files))) {
            assertEquals(players, ended + playing + stopped)
            "$players: $ended ended, $playing playing, $stopped stopped $stoppedAfter"
        }

    /** `test_season_gate.py` holds the same reports against the rule, so the numbers here and there are one file. */
    @Test
    fun twentyOfThirtyNineteenAndTwelveOfFourteenGiveTheReportsOfTheGate() {
        val sample = checkNotNull(javaClass.getResource("/season-reach.json")).readText()
        val reports = Json.parseToJsonElement(sample).jsonObject
        assertEquals(setOf("passed", "failed", "waiting"), reports.keys)
        for (report in reports.values.map { it.jsonObject }) {
            val numbers = report.getValue("numbers").jsonObject
            val reached = numbers.count("ended")
            val files = SeasonPeople.people(reached, ended) + people(numbers.count("players") - reached, "1 finished")
            val reach = assertNotNull(SeasonPeople.reach(files))
            assertEquals(report, Json.parseToJsonElement(reach.report("p75", "abc", "e1")))
        }
    }

    @Test
    fun fourPlayersGiveNothingAtAll() {
        assertNull(SeasonPeople.reach(emptyList()))
        assertNull(SeasonPeople.reach(SeasonPeople.people(four, ended)))
        assertEquals("5: 5 ended, 0 playing, 0 stopped {}", counts(SeasonPeople.people(FIVE, ended)))
    }

    @Test
    fun anEpisodeWhereFewerThanFiveStoppedGivesNoNumber() {
        val first = people(FIVE, "1 left")
        val second = people(FIVE.inc(), "1 finished, 2 left")
        assertEquals("11: 0 ended, 0 playing, 11 stopped {0=5, 1=6}", counts(second + first))
        val few = SeasonPeople.people(FIVE, ended) + first.take(four)
        assertEquals("9: 5 ended, 0 playing, 4 stopped {}", counts(few))
        // Ten minus six would tell the four, so the six are not told either.
        assertEquals("10: 0 ended, 0 playing, 10 stopped {}", counts(first.take(four) + second))
    }

    @Test
    fun whoIsStillPlayingNeverCountsAsStopped() {
        val playing = people(FIVE, "1 finished, 2 left", SeasonPeople.SILENT.inc())
        val silent = people(FIVE, "1 finished, 2 left")
        assertEquals("10: 0 ended, 5 playing, 5 stopped {1=5}", counts(playing + silent))
        val back = silent.map { it.copy(records = SeasonPeople.road("2 left", SeasonPeople.TODAY)) }
        assertEquals("10: 0 ended, 10 playing, 0 stopped {}", counts(playing + silent + back))
    }

    /** The others are not here yet, so the gate goes on waiting for them. */
    @Test
    fun onlyWhoBeganAndSaidYesIsCounted() {
        val here = SeasonPeople.people(FIVE, ended)
        val refused = SeasonPeople.people(FIVE, ended).map { it.copy(yes = PanelYes(SEASON)) }
        val nextSeason = ended.filterIsInstance<PanelRecord.Finished>().map { it.copy(at = it.at.copy(season = LINE)) }
        val others = refused + SeasonPeople.people(FIVE, nextSeason) + SeasonPeople.people(FIVE, emptyList())
        assertEquals("5: 5 ended, 0 playing, 0 stopped {}", counts(here + others))
        val later = SeasonPeople.road("3 left", SeasonPeople.TODAY)
        val takenBack = here.first().copy(yes = PanelYes(SEASON), records = ended + later)
        assertNull(SeasonPeople.reach(here + takenBack))
    }

    /** A phone that died while it wrote loses one line. What came later still says how far he was. */
    @Test
    fun aLostLineCostsNobodyHisEnding() {
        assertEquals("5: 5 ended, 0 playing, 0 stopped {}", counts(people(FIVE, "1 finished, 4 left")))
        assertEquals("5: 5 ended, 0 playing, 0 stopped {}", counts(people(FIVE, "3 finished, 4 finished")))
        assertEquals("5: 0 ended, 0 playing, 5 stopped {2=5}", counts(people(FIVE, "1 finished, 3 left")))
    }

    /** On the same phone or on another one, whose page knows nothing of the first. */
    @Test
    fun whoBeginsAgainAfterTheEndingHasStillEnded() {
        assertEquals("5: 5 ended, 0 playing, 0 stopped {}", counts(people(FIVE, "3 finished, 1 left")))
        val here = SeasonPeople.people(FIVE, ended)
        val again = here.map { it.copy(records = SeasonPeople.road("1 left")) }
        assertEquals("5: 5 ended, 0 playing, 0 stopped {}", counts(here + again))
    }

    private fun JsonObject.count(name: String) = getValue(name).jsonPrimitive.int

    private companion object {
        const val FIVE = GroupCounts.SMALLEST
    }
}
