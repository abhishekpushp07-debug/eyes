package studio.script.compiler.bind

import studio.kernel.AssetId
import studio.kernel.ContactId
import studio.kernel.FactId
import studio.kernel.FlagExpr
import studio.kernel.Outcome
import studio.kernel.ProblemCode
import studio.kernel.StoryClock
import studio.kernel.StoryDate
import studio.kernel.StoryInstant
import studio.script.compiler.SmallTitle
import studio.script.compiler.bind.LedgerBook.End
import studio.script.compiler.bind.LedgerBook.Subject
import studio.script.compiler.bind.LedgerBook.Who
import studio.script.compiler.read.TomlSource
import studio.script.model.story.Held
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

@Suppress("MagicNumber") // Lines and hours of a made-up season.
internal class LedgerReaderTest {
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

    private fun read(text: String): Outcome<LedgerBook> {
        val file = Files.createTempFile("ledger", ".toml").also { it.toFile().deleteOnExit() }
        Files.writeString(file, text.trimIndent())
        return TomlSource.read(file).flatMap { LedgerReader(it, title.source.cast, title.season).read() }
    }

    private val meet = FactId("meet")
    private val rask = ContactId("rask")

    @Test
    fun oneBlockTellsAWholeFactAndALineThatNamesNobodySaysWho() {
        val book =
            assertNotNull(
                read(
                    """
                    [[fact]]
                    id = "meet"
                    is = "When they meet at the pump"
                    false = true
                    told = ['e1 · message(tove, "By the pump, nine")', 'e1 · message(rask, "By the pump, half")']
                    acts = 'e2 · message(rask, "Half past")'

                    [[told]]
                    fact = "meet"
                    at = 'e2 · event("You are at")'
                    to = ["tove", "runa"]

                    [[acts]]
                    fact = "meet"
                    at = 'e2 · event("You are at")'
                    who = "rask"
                    """,
                ).getOrNull(),
            )
        val fact = book.facts.single()
        assertEquals(Triple(meet, "When they meet at the pump", true), Triple(fact.id, fact.words, fact.lie))
        assertEquals(listOf(1, 1, 2), book.told.map { it.at.episode })
        assertEquals(listOf(null, null, setOf(ContactId("tove"), ContactId("runa"))), book.told.map { it.people })
        assertEquals(listOf(null, setOf(rask)), book.acts.map { it.people })
        assertEquals(listOf(8, 4), listOf(book.told[1], book.acts[0]).map { it.at.line?.line })
    }

    @Test
    fun aPaperIsItsOwnLedger() {
        val book =
            assertNotNull(
                read(
                    """
                    [[paper]]
                    file = "bag-label"
                    thing = "glove"
                    who = "text"
                    until = "cell(1)"
                    forged = [3]

                    [[paper]]
                    file = "night-book"
                    place = "gate"
                    by = "runa"
                    covers = 60
                    given = "LENT"
                    """,
                ).getOrNull(),
            )
        val (label, night) = book.papers
        assertEquals(
            LedgerBook.Paper(
                AssetId("bag-label"),
                Subject(false, "glove"),
                Who.In(LedgerBook.TEXT),
                End.In(1),
                setOf(3),
                null,
                label.ref,
            ),
            label,
        )
        assertEquals(Who.Always(ContactId("runa")) to End.After(60), night.who to night.end)
        assertEquals(Subject(true, "gate"), night.subject)
        assertEquals(FlagExpr.parse("LENT").getOrNull(), night.given)
    }

    @Test
    fun whatNoPaperShowsIsWrittenByHand() {
        val book =
            assertNotNull(
                read(
                    """
                    [[held]]
                    thing = "key"
                    by = "rask"
                    from = "9 Nov 2028 23:40"
                    until = "10 Nov 2028 00:20"
                    given = "LENT"

                    [[watched]]
                    place = "gate"
                    by = "tove"
                    from = "10 Nov 2028 04:00"
                    """,
                ).getOrNull(),
            )
        val lent = assertNotNull(FlagExpr.parse("LENT").getOrNull())
        val day = StoryDate(2028, 11, 9)
        val from = StoryInstant(day, StoryClock(23 * 60 + 40))
        assertEquals(Held("key", rask, from, from + 40, lent), book.holds[0].row)
        assertEquals(Subject(true, "gate") to null, book.holds[1].subject to book.holds[1].row.until)
    }

    @Test
    fun everyFaultIsNamedOnceWithItsLine() {
        val fact = "[[fact]]\nid = \"meet\"\nis = \"They meet\"\n"
        val held = "[[held]]\nthing = \"key\"\nby = \"rask\"\n"
        val bad =
            mapOf(
                "[[fakt]]\nid = \"meet\"" to (1 to ProblemCode.PARSE_KEY_UNKNOWN),
                "[[fact]]\nid = \"Meet Me\"\nis = \"x\"" to (2 to ProblemCode.PARSE_VALUE_INVALID),
                "[[fact]]\nid = \"meet\"" to (1 to ProblemCode.PARSE_KEY_MISSING),
                fact + fact to (4 to ProblemCode.BIND_DUPLICATE_KEY),
                "${fact}told = 'e1 · message(tove, \"Nobody wrote this\")'" to (4 to null),
                "${fact}acts = \"e7\"" to (4 to ProblemCode.BIND_FACT_INVALID),
                "$fact[[acts]]\nfact = \"other\"\nat = \"e2\"\nwho = \"rask\"" to (5 to ProblemCode.BIND_FACT_INVALID),
                "$fact[[told]]\nfact = \"meet\"\nat = \"e2\"\nto = \"nobody\"" to (7 to ProblemCode.BIND_FACT_INVALID),
                "$held from = \"yesterday\"" to (4 to ProblemCode.PARSE_VALUE_INVALID),
                "${held}from = \"9 Nov 2028 06:10\"\nuntil = \"9 Nov 2028 06:00\"" to
                    (5 to ProblemCode.BIND_FACT_INVALID),
                "${held}from = \"9 Nov 2028 06:10\"\ngiven = \"NEVER\"" to (5 to ProblemCode.BIND_FACT_INVALID),
                "[[paper]]\nfile = \"book\"\nthing = \"key\"\nwho = \"name\"\ncovers = 60" to
                    (4 to ProblemCode.PARSE_VALUE_INVALID),
                "[[paper]]\nfile = \"book\"\nthing = \"key\"\nplace = \"gate\"\nby = \"rask\"\ncovers = 60" to
                    (3 to ProblemCode.BIND_FACT_INVALID),
                "[[paper]]\nfile = \"book\"\nplace = \"gate\"\nby = \"rask\"\nwho = \"text\"\ncovers = 60" to
                    (5 to ProblemCode.BIND_FACT_INVALID),
                "[[paper]]\nfile = \"book\"\nplace = \"gate\"\nby = \"rask\"\ncovers = 60\nuntil = \"text\"" to
                    (6 to ProblemCode.BIND_FACT_INVALID),
                "[[paper]]\nfile = \"book\"\nplace = \"gate\"\nby = \"rask\"" to (1 to ProblemCode.BIND_FACT_INVALID),
                "[[paper]]\nfile = \"book\"\nplace = \"gate\"\nby = \"rask\"\ncovers = 0" to
                    (5 to ProblemCode.PARSE_VALUE_INVALID),
            )
        for ((text, expected) in bad) {
            val problem = read(text).problemsOrEmpty().single()
            assertEquals(expected.first, problem.ref?.line, "$text\n$problem")
            expected.second?.let { assertEquals(it, problem.code, text) }
        }
    }
}
