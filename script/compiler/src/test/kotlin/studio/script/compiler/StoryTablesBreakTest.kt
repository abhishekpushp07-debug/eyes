package studio.script.compiler

import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.serializer
import studio.kernel.ProblemCode
import studio.kernel.SeasonId
import studio.script.compiler.check.SeasonCheck
import studio.script.compiler.check.SeasonRules
import studio.script.compiler.check.TableMaker
import studio.script.model.story.StoryLine
import studio.script.model.story.StoryTable
import studio.script.model.story.WriterOnly
import java.io.IOException
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** What broke when a second worker used P51.01 and P51.03. */
@Suppress("MagicNumber", "TooManyFunctions")
internal class StoryTablesBreakTest : OddBooks() {
    @Test
    fun aMapMayHaveNumbersAsKeys() {
        assertEquals(mapOf(7 to "x"), crate(head + "byNumber = { 7 = \"x\" }\n").byNumber)
    }

    @Test
    fun aMapMayHaveLinesAsKeys() {
        assertEquals(setOf("x"), crate(head + "byLine = { \"e1 pin(P01)\" = \"x\" }\n").byLine.values.toSet())
    }

    @Test
    fun aWordTheTypeRefusesIsNamedAtItsLine() {
        val fine = head + "\n[[crate]]\nid = \"b\"\n"
        assertEquals(listOf<Int?>(6), lines(fine + "art = \"No Such Name\"\n"))
    }

    @Test
    fun aMomentIsTypedInWordsAndNeverAsANumber() {
        val year = "28 Feb 2028, 14.05"
        assertEquals(30_589_325, crate(head + "since = \"$year\"\n").since?.epochMinute)
        val fault = faults(head + "since = 1405\n").single()
        assertEquals(3, fault.ref?.line)
        assertContains(fault.message, "28 Feb 2028, 23.49")
    }

    @Test
    fun aRuleInsideARowIsNamedAtTheRow() {
        val fine = head + "\n[[crate]]\nid = \"b\"\n"
        assertEquals(listOf<Int?>(4), lines(fine + "size = 0\n"))
    }

    @Test
    fun aRuleWrittenWithCheckIsAFaultOfTheWriterToo() {
        assertContains(faults(head + "size = 100\n").single().message, "never full")
    }

    @Test
    fun spacesAroundALineDoNotHideIt() {
        assertNotNull(crate(head + "seen = \" e1  pin(P01) \"\n").seen)
    }

    @Test
    fun aPictureTableOfTheTitleReachesThePack() {
        val pictures = StoryTable("pictures", Crates.serializer(), picture = true)
        assertTrue("pictures" in finish(head, pictures).books.packed)
    }

    private fun rule(run: () -> Nothing) = SeasonRules(listOf(SeasonCheck { run() }), emptyList())

    private fun CheckedSeason.broken() = problems.count { it.code == ProblemCode.STORY_RULE_FAILED }

    @Test
    fun aRuleThatCannotReadAFileIsNamed() {
        assertEquals(1, finish(head, rules = rule { throw IOException("gone") }).broken())
    }

    @Test
    fun aRuleThatIsNotWrittenYetIsNamed() {
        assertEquals(1, finish(head, rules = rule { TODO() }).broken())
    }

    private fun made(
        episode: Int,
        vararg names: String,
    ): SeasonRules {
        val makers =
            names.map { name ->
                TableMaker { _, into -> into.put(episode, cellar, Cellar(shelf(name))) }
            }
        return SeasonRules(emptyList(), makers)
    }

    private fun shelf(name: String) = listOf(Shelf(name, StoryLine(SeasonId("s1"), 1, 0), "Only the writer knows."))

    @Test
    fun whatIsForTheWriterOnlyStaysOutOfAMadeTableToo() {
        val season = finish(head, rules = made(1, "a"))
        val tables =
            season.episodes
                .first()
                .pack.tables
        assertTrue("cellar" in tables)
        assertTrue("Only the writer" !in tables.toString())
    }

    @Test
    fun twoMakersOfOneTableAreAFault() {
        assertEquals(1, finish(head, rules = made(1, "a", "b")).broken())
    }

    @Test
    fun aTableMadeForAnEpisodeThatIsNotThereIsAFault() {
        assertEquals(1, finish(head, rules = made(9, "a")).broken())
    }

    @Test
    fun aMadeTableThatHidesAWrittenOneIsAFault() {
        val row = "\n[[shelf]]\nname = \"left\"\nat = \"pin(P01)\"\n"
        val rules = made(1, "a")
        assertEquals(1, finish(head, rules = rules, rows = row).broken())
    }

    @Test
    fun aRuleOfTheTypeThatNeedsTheWritersOwnFieldIsFoundByTheCompiler() {
        val table = StoryTable("vault", Vault.serializer())
        val season = finish("name = \"a\"\ntruth = \"b\"\n", table)
        assertTrue(season.problems.any { it.ref?.file == "book/vault.toml" })
    }
}

/** Complete for the writer, and empty of its truth in the pack. */
@Serializable
internal data class Vault(
    val name: String,
    @property:WriterOnly val truth: String = "",
) {
    init {
        require(truth.isNotEmpty()) { "A vault has a truth" }
    }
}
