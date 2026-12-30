package studio.script.compiler.check

import org.junit.Test
import studio.kernel.FlagId
import studio.script.compiler.bind.WrittenTitle
import studio.script.compiler.bind.endings
import studio.script.compiler.lower.player
import studio.script.model.ir.Op
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

/** The small season that Phase 73 is built on. If this is red, the fixture is wrong and not the code under test. */
internal class FourEndsTest {
    @Test
    fun itIsSound() {
        assertEquals(emptyList(), WrittenTitle("p73").faults())
    }

    /** Every road by hand, with the last line that he reads on it: it has to be true for what he did. */
    @Test
    fun eachOfTheEightRoadsHasAnEndAndALastLineThatIsTrue() {
        val season = WrittenTitle("p73").season()
        val source = WrittenTitle("p73").source
        val input = SeasonInput(source, season.tree, season.episodes, season.books)
        val table = assertNotNull(input.endings()?.getOrNull())
        val evenings = season.episodes.filter { it.pack.header.episode <= table.after }
        val last = evenings.last()
        val written =
            source.titleDir
                .resolve("seasons/s1/e4.story")
                .toFile()
                .readLines()
        val found =
            HandWalk(evenings.map { it.pack }, source.player)
                .run()
                .ends
                .map { road ->
                    val end = table.matching(road.flags, road.settled).single().id
                    val shown =
                        last.pack.ops.indices
                            .filter { last.pack.header.episode to it in road.passed }
                    // The lock is the last line of the file and the same for everybody.
                    val line = shown.map { last.sources.refs[it].line }.last { it < written.size }
                    "${road.flags.sortedBy(FLAGS::indexOf).joinToString("+")}: $end · ${written[line.dec()]}"
                }.toSet()
        assertEquals(roads.lines().toSet(), found)
    }

    /** Weeks later. Lodd writes after three of the ends, and whoever waited at stop four never hears from him again. */
    @Test
    fun theRightOneWritesOnceMoreAfterEachEnd() {
        val title = WrittenTitle("p73")
        val season = title.season()
        val input = SeasonInput(title.source, season.tree, season.episodes, season.books)
        val table = assertNotNull(input.endings()?.getOrNull())
        val late = season.episodes.last().pack
        val roads = HandWalk(season.episodes.map { it.pack }, title.source.player).run().ends
        val found =
            roads.groupBy({
                table
                    .matching(it.flags, it.settled)
                    .single()
                    .id.value
            }) { road ->
                val shown = late.ops.indices.filter { late.header.episode to it in road.passed }
                shown.mapNotNull { (late.ops[it] as? Op.Say)?.from?.value }
            }
        val writers =
            mapOf("names" to "brae, lodd", "seat" to "lodd", "museum" to "lodd", "stop" to "fenn")
        assertEquals(writers, found.mapValues { (_, some) -> some.toSet().single().joinToString() })
    }

    @Test
    fun aSpoiledCopyTellsTheWriterWhatToMend() {
        val spoiled =
            mapOf(
                "both answers lead the same way" to
                    ("e2.story" to ("sell it on Monday.\"" to "sell it on Monday.\" {WROTE}")),
                "the question sounds different now" to ("e3.story" to ("want to go home" to "get home")),
                "the answer is another one" to ("e3.story" to ("Take the last bus" to "Walk")),
            )
        val found =
            spoiled.mapValues { (_, change) ->
                val (file, words) = change
                WrittenTitle("p73").change("seasons/s1/$file", words).faults()
            }
        for ((what, message) in expected) assertContains(found.getValue(what), message, "$what: ${found[what]}")
    }

    private companion object {
        val FLAGS = listOf("KEPT", "WROTE", "BUS").map(::FlagId)
        const val MUSEUM = "23:44 Lodd: My mother says they will keep the bus. In a museum, with your letter beside it."
        val roads =
            """
            KEPT+WROTE+BUS: names · * 23:44 · You are at stop four · you read the names twice
            KEPT+WROTE: names · * 23:44 · You are at stop four · you read the names twice
            KEPT+BUS: seat · 23:44 Fenn: You had it in your pocket all the time.
            KEPT: stop · 23:44 Fenn: I waited two minutes. I thought you might still
            WROTE+BUS: museum · $MUSEUM
            WROTE: museum · $MUSEUM
            BUS: stop · 23:44 Fenn: I waited two minutes, and you were the only one. I thought the others might still
            : stop · 23:44 Fenn: I waited two minutes. I thought you might still
            """.trimIndent()
        val expected =
            mapOf(
                "both answers lead the same way" to "endings.toml:12 No road leads to \"The seat behind the driver\"",
                "the question sounds different now" to
                    "endings.toml:12 Nothing in episode 3 asks \"How do you want to go home\". The nearest is " +
                    "\"How do you get home tomorrow?\"",
                "the answer is another one" to
                    "endings.toml:12 No answer starts with \"Take the last bus\". " +
                    "There are \"Walk\", \"Take the car\"",
            )
    }
}
