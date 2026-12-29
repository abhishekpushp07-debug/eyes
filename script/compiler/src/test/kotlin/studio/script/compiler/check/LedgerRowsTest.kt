package studio.script.compiler.check

import studio.kernel.ProblemCode
import studio.kernel.StoryClock
import studio.kernel.StoryDate
import studio.kernel.StoryInstant
import studio.script.compiler.SmallTitle
import studio.script.compiler.bookFaults
import studio.script.model.story.LedgerBook
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

@Suppress("MagicNumber") // Lines and hours of a made-up season.
internal class LedgerRowsTest {
    private val title =
        SmallTitle(
            """
            @ Tove
            09:00 ME: By the pump, nine sharp.
            ? What do you do?
            - [ok] Lend it => The key is gone. {LENT}
            - [ok] Keep it => It stays in the pocket.
            @ Rask
            09:05 ME: By the pump, half past nine.
            """,
            """
            * You are at the pump · somebody has moved the bucket
            @ Rask
            10:00 Rask: Half past nine is late for a bucket.
            """,
        )

    @Test
    fun whatTheWriterTypesArrivesAsLinesPeopleAndHours() {
        val checked = title.with("ledger" to GOOD)
        assertEquals(emptyList(), checked.bookFaults())
        val book = assertNotNull(checked.books.of(LedgerBook.TABLE))
        val fact = book.value.fact.single()
        assertEquals("When they meet at the pump" to true, fact.words to fact.lie)
        val lines =
            (fact.told + fact.acts).map {
                it.episode to
                    checked.episodes[it.episode - 1]
                        .sources.refs[it.pc]
                        .line
            }
        assertEquals(listOf(1 to 3, 1 to 8, 2 to 4), lines)
        val (heard) = book.value.told
        assertEquals(listOf("tove", "runa"), heard.who.map { it.value })
        val (key) = book.value.held
        val from = StoryInstant(StoryDate(2028, 11, 9), StoryClock(23 * 60 + 40))
        assertEquals(from to from + 40, key.from to key.until)
        assertEquals(8, book.at("told[0]").line)
    }

    private val fact = "[[fact]]\nid = \"meet\"\nis = \"They meet\"\n"
    private val held = "[[held]]\nthing = \"key\"\nby = \"rask\"\n"
    private val paper = "[[paper]]\nfile = \"book\"\nplace = \"gate\"\nby = \"rask\"\n"
    private val shape = ProblemCode.BIND_INVALID
    private val sense = ProblemCode.BIND_FACT_INVALID

    @Test
    fun aFactThatNamesNothingIsNamedAtItsLine() {
        val at = "at = 'e2 event(\"You are at\")'"
        val bad =
            listOf(
                Triple("[[fakt]]\nid = \"meet\"", 1, shape),
                Triple("[[fact]]\nid = \"Meet Me\"\nis = \"x\"", 1, shape),
                Triple("[[fact]]\nid = \"meet\"", 1, shape),
                Triple(fact + fact, 4, ProblemCode.BIND_DUPLICATE_KEY),
                Triple(
                    "${fact}told = ['e1 message(tove, \"Nobody wrote this\")']",
                    4,
                    ProblemCode.BIND_ANCHOR_NOT_FOUND,
                ),
                Triple("${fact}acts = ['e7 event(\"You\")']", 4, shape),
                Triple("$fact[[acts]]\nfact = \"other\"\n$at\nwho = [\"rask\"]", 5, sense),
                Triple("$fact[[acts]]\nfact = \"meet\"\n$at\nwho = []", 4, sense),
                Triple("$fact[[told]]\nfact = \"meet\"\n$at\nwho = [\"nobody\"]", 7, shape),
            )
        for ((text, line, code) in bad) assertEquals(listOf(line to code), faults(text), text)
    }

    @Test
    fun aPaperOrAHandThatCannotBeReadIsNamedAtItsLine() {
        val bad =
            listOf(
                Triple("${held}from = \"9 Nov 2028, noon\"", 4, ProblemCode.PARSE_TIME),
                Triple("${held}from = \"9 Nov 2028, 06:10\"\nuntil = \"9 Nov 2028, 06:00\"", 5, sense),
                Triple("${held}from = \"9 Nov 2028, 06:10\"\ngiven = \"NEVER\"", 5, shape),
                Triple("${held}from = \"9 Nov 2028, 06:10\"\nplace = \"gate\"", 5, sense),
                Triple("${paper}covers = 60", 2, sense),
            )
        for ((text, line, code) in bad) assertEquals(listOf(line to code), faults(text), text)
        val lost = 2 to sense // The register itself is in no files.toml.
        assertEquals(listOf(6 to shape), faults("${paper}covers = 60\npin = \"P09\""))
        assertEquals(listOf(lost, 6 to sense), faults("${paper}covers = 60\nwho = 0"))
        assertEquals(listOf(lost, 6 to sense), faults("${paper}covers = 60\nuntil = 1"))
        assertEquals(listOf(lost, 5 to sense), faults("${paper}covers = 0"))
        assertEquals(listOf(1 to sense, lost), faults(paper))
    }

    /** The line and the code of every fault, from the top of the file down. */
    private fun faults(text: String): List<Pair<Int?, ProblemCode>> =
        title
            .with("ledger" to text)
            .bookFaults()
            .map { it.ref?.line to it.code }
            .sortedBy { it.first }

    private companion object {
        const val GOOD =
            """
            [[fact]]
            id = "meet"
            is = "When they meet at the pump"
            false = true
            told = ['e1 message(tove, "By the pump, nine")', 'e1 message(rask, "By the pump, half")']
            acts = ['e2 message(rask, "Half past")']

            [[told]]
            fact = "meet"
            at = 'e2 event("You are at")'
            who = ["tove", "runa"]

            [[held]]
            thing = "key"
            by = "rask"
            from = "9 Nov 2028, 23:40"
            until = "10 Nov 2028, 00:20"
            given = "LENT"
            """
    }
}
