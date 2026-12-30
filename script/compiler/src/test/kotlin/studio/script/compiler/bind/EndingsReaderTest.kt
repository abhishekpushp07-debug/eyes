package studio.script.compiler.bind

import org.junit.Test
import studio.kernel.FlagId
import studio.script.compiler.CheckedSeason
import studio.script.compiler.checkSeason
import studio.script.model.pack.PackCodec
import studio.script.model.story.EndingTable
import studio.script.model.story.EndingTable.Settled
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

internal class EndingsReaderTest {
    @Test
    fun theTableStandsWholeFromTheLastEveningOnAndInNoneBefore() {
        val title = WrittenTitle(SEASON)
        assertEquals(emptyList(), title.faults())
        val season = title.season()
        val table = assertNotNull(season.table(FOUR))
        assertEquals(listOf(null, null, null, table, table), (ONE..FIVE).map { season.table(it) })
        assertEquals(listOf("names", "seat", "museum", "stop"), table.endings.map { it.id.value })
        assertEquals(
            listOf("KEPT+WROTE"),
            table.endings
                .first()
                .whenAny
                .map { "${it.flags}" },
        )
        val seat = table.endings[ONE].whenAny.single()
        assertEquals("KEPT-WROTE" to listOf(BUS), "${seat.flags}" to seat.chose)
        assertEquals(FOUR to true, table.after to table.epilogue)
    }

    /** What is left is written out in rows of its own: one of them holds where no other ending does, and none beside one. */
    @Test
    fun whatIsLeftIsWrittenOutInFull() {
        val table = assertNotNull(WrittenTitle(SEASON).season().table(FOUR))
        val found =
            listOf(BUS, CAR).flatMap { way ->
                listOf(setOf(KEPT, WROTE), setOf(KEPT), setOf(WROTE), emptySet()).map { flags ->
                    val ending = table.matching(flags, setOf(way)).single()
                    assertEquals(ONE, ending.whenAny.count { it.holds(flags, setOf(way)) })
                    ending.id.value
                }
            }
        assertEquals(listOf("names", "seat", "museum", "stop", "names", "stop", "museum", "stop"), found)
    }

    @Test
    fun aCommaMeansAndAlsoBetweenFlags() {
        val season = ending("KEPT+WROTE" to "KEPT, WROTE").also { assertEquals(emptyList(), it.faults()) }.season()
        assertEquals("KEPT+WROTE", "${season.table(FOUR)?.endings?.first()?.whenAny?.single()?.flags}")
    }

    /** In a chat every question is called the same, so the answer has to find it. */
    @Test
    fun anAnswerInAChatFindsItsQuestion() {
        val title = ending("KEPT+WROTE" to "chose e1 Reply · I will keep it., chose e2 Reply · I will write to them.")
        assertEquals(emptyList(), title.faults())
        val row =
            assertNotNull(title.season().table(FOUR))
                .endings
                .first()
                .whenAny
                .single()
        assertEquals(null to listOf(Settled(ONE, FIRST, FIRST), Settled(TWO, FIRST, FIRST)), row.flags to row.chose)
    }

    /** Otherwise nobody could name the short one of two that begin alike. */
    @Test
    fun theAnswerThatReadsExactlySoIsMeant() {
        val title = WrittenTitle(SEASON).change(THIRD_STORY, "Take the car" to "Take the last bus, and get off early")
        assertEquals(emptyList(), title.faults())
        assertEquals(listOf(BUS), title.seat())
    }

    /** The last dot parts the question from the answer to it, for a question may hold one itself. */
    @Test
    fun aQuestionMayHoldADot() {
        val title =
            ending("How do you want to go home" to "Tomorrow · How do you want to go")
                .change(THIRD_STORY, "How do you want to go home tomorrow?" to "Tomorrow · How do you want to go home?")
        assertEquals(emptyList(), title.faults())
        assertEquals(listOf(BUS), title.seat())
    }

    @Test
    fun everyBadTableHasItsOneProblemAtItsLine() {
        val found = bad.mapValues { (_, change) -> ending(*change.toTypedArray()).faults().joinToString() }
        assertEquals(expected, found)
    }

    @Test
    fun aMeterIsRefusedWithTheReason() {
        val meter = "[[meters]]\nid = \"trust\"\nup = \"M+\"\ndown = \"M-\"\nstart = 0\nmin = 0\nmax = 9\n[vocab]"
        val title = ending("KEPT+WROTE" to "trust > 2").change("title.toml", "[vocab]" to meter)
        val reason = "Nobody could prove that every road has one ending. Let an answer set a flag"
        assertEquals(listOf("endings.toml:7 An ending cannot read the meter 'trust'. $reason"), title.faults())
    }

    /** What he never said decides nothing. A flag of the answers is simply not there then. */
    @Test
    fun aQuestionThatHeMayLeaveOpenIsRefused() {
        val aside = "[[choice]]\nthread = \"lodd\"\nat = \"Reply\"\nnth = 1\nresolve = \"optional\"\n"
        val title = ending("KEPT+WROTE" to "chose e2 Reply · I will write").write("seasons/s1/e2.bind.toml", aside)
        val reason = "Then nobody knows what he would have said. Read a flag of its answers"
        assertEquals(listOf("endings.toml:7 \"Reply\" can be left open. $reason"), title.faults())
        val flags = WrittenTitle(SEASON).write("seasons/s1/e2.bind.toml", aside)
        assertEquals(emptyList(), flags.faults())
    }

    @Test
    fun aTitleOfSeveralSeasonsSaysWhoseEndItIs() {
        val more = "[[seasons]]\nid = \"s2\"\nname = \"Line Eight\"\n"
        val episodes = "episodes = [{id=\"again\", number=1, file=\"e1.story\", name=\"Again\"}]\n"
        val two = { change: Pair<String, String> ->
            ending(change)
                .change("title.toml", "\n[vocab]" to "$more$episodes\n[vocab]")
                .copy("seasons/s1/e1.story", "seasons/s2/e1.story")
        }
        val question = "endings.toml:1 Say which season ends like this, as in season = \"s1\""
        assertEquals(listOf(question), two("epilogue" to "epilogue").faults())
        val named = two("after = 4" to "after = 4\nseason = \"s1\"")
        assertEquals(emptyList(), named.faults())
        assertEquals(FOUR, named.season().table(FOUR)?.after)
        val other =
            checkSeason(
                named.source,
                named.source.manifest.seasons
                    .last(),
            )
        assertEquals(null, other.table(ONE))
    }

    @Test
    fun withoutTheFileThePacksAreAsBefore() {
        val without = WrittenTitle(SEASON).remove(ENDINGS).season()
        val with = WrittenTitle(SEASON).season()
        assertEquals(listOf<EndingTable?>(null), (ONE..FIVE).map { without.table(it) }.distinct())
        for (episode in listOf(ONE, TWO, THREE)) {
            assertContentEquals(PackCodec.V1.encode(without.pack(episode)), PackCodec.V1.encode(with.pack(episode)))
        }
    }

    private fun WrittenTitle.seat() =
        assertNotNull(season().table(FOUR))
            .endings[ONE]
            .whenAny
            .single()
            .chose

    private fun ending(vararg changes: Pair<String, String>) = WrittenTitle(SEASON).change(ENDINGS, *changes)

    private fun CheckedSeason.pack(episode: Int) = episodes.map { it.pack }.single { it.header.episode == episode }

    private fun CheckedSeason.table(episode: Int): EndingTable? = EndingTable.TABLE.of(pack(episode))

    private companion object {
        const val FIRST = 0
        const val ONE = 1
        const val TWO = 2
        const val THREE = 3
        const val FOUR = 4
        const val FIVE = 5
        const val SEASON = "p73"
        const val ENDINGS = "book/endings.toml"
        const val AS_IN = "Write it as in 'KEPT-WROTE, chose e3 <question> · <answer>'"
        const val LAST_BUS = "chose e3 How do you want to go home · Take the last bus"
        val KEPT = FlagId("KEPT")
        val WROTE = FlagId("WROTE")
        val BUS = Settled(THREE, FIRST, FIRST)
        val CAR = Settled(THREE, FIRST, ONE)

        val bad =
            mapOf(
                "a flag nobody sets" to listOf("KEPT+WROTE" to "KEEPT+WROTE"),
                "a flag of the epilogue only" to listOf("KEPT+WROTE" to "KEPT+LATER"),
                "no condition" to listOf("KEPT+WROTE" to "kept and wrote"),
                "nobody asks this" to listOf("How do you want to go home" to "How will you go"),
                "nobody can answer this" to listOf("Take the last bus" to "Walk"),
                "an answer that stands twice" to listOf("KEPT+WROTE" to "chose e3 How · Take the"),
                "no answer named" to listOf(LAST_BUS to "chose e3 the last bus"),
                "two answers to one question" to listOf(LAST_BUS to "$LAST_BUS, chose e3 How do · Take the car"),
                "a question of the epilogue" to listOf(LAST_BUS to "chose e5 Reply · Good morning."),
                "one name for two" to listOf("In a museum" to "Six names"),
                "a name with a space" to listOf("\"museum\"" to "\"the museum\""),
                "the rest comes too early" to listOf("KEPT-WROTE, $LAST_BUS" to "otherwise"),
                "nothing is left" to listOf("\"KEPT+WROTE\"" to "\"KEPT\", \"-KEPT\""),
                "no row" to listOf("\"KEPT+WROTE\"" to ""),
                "the wrong last evening" to listOf("after = 4" to "after = 3"),
                "a forgotten epilogue" to listOf("epilogue = true" to ""),
                "a season that is not there" to listOf("after = 4" to "after = 4\nseason = \"s2\""),
            )
        val expected =
            mapOf(
                "a flag nobody sets" to
                    "endings.toml:7 No answer of the season sets 'KEEPT'. Did you mean 'KEPT'?",
                "a flag of the epilogue only" to
                    "endings.toml:7 No answer of the season sets 'LATER'. Did you mean 'WROTE'?",
                "no condition" to
                    "endings.toml:7 'kept and wrote' is no condition. $AS_IN",
                "nobody asks this" to
                    "endings.toml:12 Nothing in episode 3 asks \"How will you go\". The nearest is \"How " +
                    "do you want to go home tomorrow?\"",
                "nobody can answer this" to
                    "endings.toml:12 No answer starts with \"Walk\". There are \"Take the last bus\", " +
                    "\"Take the car\"",
                "an answer that stands twice" to
                    "endings.toml:7 \"Take the\" may mean \"Take the last bus\" in line 6 or \"Take the " +
                    "car\" in line 6. Write more of its words, or read a flag",
                "no answer named" to
                    "endings.toml:12 'chose e3 the last bus' names no answer: $AS_IN",
                "two answers to one question" to
                    "endings.toml:12 A question has one answer: write the second one as a row of its own",
                "a question of the epilogue" to
                    "endings.toml:12 Episode 5 comes after the end. It cannot decide which end he has",
                "one name for two" to
                    "endings.toml:16 Two endings are called \"Six names\"",
                "a name with a space" to
                    "endings.toml:15 'the museum' is no name for an ending: small letters, numbers and " +
                    "'-'",
                "the rest comes too early" to
                    "endings.toml:12 'otherwise' stands alone in the last ending and takes what no other " +
                    "one takes",
                "nothing is left" to
                    "endings.toml:22 The endings above take every road, so this one never comes",
                "no row" to
                    "endings.toml:7 Say when this ending comes",
                "the wrong last evening" to
                    "endings.toml:1 The epilogue is the episode behind the last one. This season has 5, " +
                    "so write after = 4",
                "a forgotten epilogue" to
                    "endings.toml:1 The season has 5 episodes. Write after = 5, or epilogue = true if " +
                    "the last one comes weeks later",
                "a season that is not there" to
                    "endings.toml:2 This title has no season 's2'",
            )
    }
}
