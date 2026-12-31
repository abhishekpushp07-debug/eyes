package studio.script.cli.round

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import studio.sim.CarriedOver
import studio.sim.Decision
import studio.sim.EpisodeThrough
import studio.sim.Fate
import studio.sim.OpenAnswer
import studio.sim.OpenPlaces
import studio.sim.Pause
import studio.sim.PutDown
import studio.sim.Reader
import studio.sim.RoundSeasons
import studio.sim.SimulationFailures
import studio.sim.StuckSeason
import studio.sim.ThroughEpisode
import studio.sim.WentApart
import kotlin.test.Test
import kotlin.test.assertEquals

/** What robots can find, all of it at once and more than fits, as the page and the file tell it. */
@Suppress("MagicNumber") // Seasons, seeds and lines of a made-up report.
internal class ThroughPageTest {
    private val choices =
        listOf(
            Decision(1, 7, Fate.READ, listOf(Reader(2, 5), Reader(30)), today = false),
            Decision(1, 9, Fate.AFTER, listOf(Reader(31)), today = true),
            Decision(2, 4, Fate.OVERWRITTEN, emptyList(), today = false),
            Decision(2, 6, Fate.NEVER, emptyList(), today = true),
        )

    private fun again(seed: Int) = "`studioc sim mini --through 30 --again $seed` plays it again"

    private fun made(): ThroughReport {
        val stuck =
            listOf(StuckSeason(5, 12, "there is nothing left to do"), StuckSeason(6, null, "the engine gave up"))
        val rows =
            List(
                30,
            ) { EpisodeThrough("s2.e${it + 1}", 10_000, stuck.take(it % 3), listOf(9), listOf(OpenAnswer(4, 2))) }
        val open = OpenPlaces(List(50) { "s2.e1:$it is never entered" }, SimulationFailures(invariants = 1, rules = 3))
        val apart = listOf(WentApart(7, "s2.e2", 31), WentApart(8, "s2.e2", 40), WentApart(8, "s2.e9", null))
        val names = List(31) { "s2.e${it + 1}" }
        val small = choices + List(9) { Decision(3, it, Fate.NEVER, emptyList(), today = false) }
        val played =
            RoundSeasons(
                ThroughEpisode("mini", 10_000, 60, rows, open),
                PutDown(10_000, mapOf(Pause.QUESTION to 9, Pause.CLOCK to 2), apart),
                CarriedOver(names, 30, small, emptyList()),
            )
        return ThroughReport(played, "abc", List(60) { "s2.e1:${it + 100}" }.toSet())
    }

    @Test
    fun everythingFoundIsToldWithWhoClearsItOnFortyLinesAtMost() {
        val report = made()
        val page = report.page()
        assertEquals(40, page.size)
        assertEquals("s2.e1: 10000 in, 10000 out, lines nobody came to: 1, answers nobody gave: 1", page[1])
        assertEquals("and 19 more, all of them in through.json", page[12])
        assertEquals("Played again, with the phone put down 11 times: question 9, clock 2", page[14])
        assertEquals(
            listOf(
                "Choices: 13, not remembered later in this round: 12",
                "s2.e1:9 is remembered only after this round, first at s2.e31",
                "s2.e2:4 is written over before anybody asks for it",
                "s2.e2:6 matters only on the same evening",
                "s2.e3:0 is never asked for again",
            ),
            page.subList(15, 20),
        )
        assertEquals("and 6 more, all of them in through.json", page[22])
        assertEquals("In the way: 74", page.last())
        assertEquals(
            listOf(
                "s2.e2: 1 of 10000 seasons got stuck. " +
                    "The first on line 12 with seed 5: there is nothing left to do. ${again(5)}",
                "s2.e2: 2 of 10000 seasons went on differently after the phone was put down. " +
                    "The first on line 31 with seed 7. ${again(7)}",
                "s2.e9: 1 of 10000 seasons went on differently after the phone was put down. " +
                    "The first with seed 8. ${again(8)}",
                "rules of the title broken: 3",
                "rules of the engine broken: 1",
                "s2.e1:0 is never entered",
            ),
            listOf(0, 20, 21, 22, 23, 24).map { report.findings[it].says },
        )
        assertEquals(List(24) { Clears.US } + List(50) { Clears.WRITER }, report.findings.map { it.clears })
    }

    @Test
    fun manyEpisodesInWhichNothingHappenedShareOneLine() {
        val names = List(14) { "s1.e${it + 1}" }
        val rows = names.map { EpisodeThrough(it, 10_000, emptyList(), emptyList(), emptyList()) }
        val seasons = ThroughEpisode("mini", 10_000, 60, rows, OpenPlaces(emptyList(), SimulationFailures()))
        val down = PutDown(10_000, mapOf(Pause.PAGE to 3), emptyList())
        val played = RoundSeasons(seasons, down, CarriedOver(names, 14, emptyList(), emptyList()))
        assertEquals(
            listOf(
                "mini through s1.e14: 10000 seasons, seed 60",
                "s1.e1 to s1.e14: 10000 in, 10000 out",
                "Played again, with the phone put down 3 times: page 3",
                "Choices: 0, not remembered later in this round: 0",
                "Nothing stands in the way",
            ),
            ThroughReport(played, "abc").page(),
        )
    }

    @Test
    fun theFileHoldsTheWholeOfItAndIsReadAsTheRobotsReport() {
        val report = made()
        val file = Json.parseToJsonElement(report.json()).jsonObject
        val read = RobotsReport.read(report.json())
        assertEquals(RobotsReport("mini", 30, "abc", report.findings), read, "the number of the episode in its season")

        fun same(
            expected: String,
            found: JsonElement,
        ) = assertEquals(Json.parseToJsonElement(expected), found)
        same(
            """{"episode":"s2.e3","in":10000,"out":9998,"stuck":[{"seed":5,"line":12,"why":"there is nothing left to do"},
                {"seed":6,"line":null,"why":"the engine gave up"}],"unseen":[9],"unanswered":["4/2"]}""",
            file.getValue("episodes").jsonArray[2],
        )
        same(
            """{"seasons":10000,"question":9,"clock":2,"apart":[{"seed":7,"episode":"s2.e2","line":31},
                {"seed":8,"episode":"s2.e2","line":40},{"seed":8,"episode":"s2.e9","line":null}]}""",
            file.getValue("putDown"),
        )
        same(
            """{"at":"s2.e1:7","fate":"read","today":false,"readers":["s2.e2:5","s2.e30"]}""",
            file.getValue("choices").jsonArray[0],
        )
        assertEquals(listOf(60, 13), listOf("closed", "choices").map { file.getValue(it).jsonArray.size })
    }
}
