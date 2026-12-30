package studio.script.compiler.report

import studio.kernel.ProblemCode
import studio.script.compiler.BookTitle
import studio.script.compiler.CompileOptions
import studio.script.compiler.SmallTitle
import studio.script.compiler.emit.Emitter
import studio.script.compiler.emit.SpoilerScan
import studio.script.model.pack.TitlePack
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

/** The page of `p61`, word for word, and what it says when a ledger is not in order. */
@Suppress("MagicNumber") // Lines of the ledger.
internal class LedgerReportTest {
    private val title = BookTitle("p61")
    private val page = assertNotNull(LedgerReport.of(title.source, title.checked).getOrNull())

    private val small =
        SmallTitle(
            """
            @ Tove
            09:00 Tove: The gate squeaks.
            ? Is it shut?
            - [ok] Yes, it is => {SHUT}
            - [ok] No idea => {OPEN}
            09:40 Tove: So I walk around it.
            """,
        )
    private val book =
        """
        [[fact]]
        id = "gate"
        is = "It is shut"
        acts = ['e1 message(tove, "The gate squeaks")', 'e1 message(tove, "So I walk")']
        [[told]]
        fact = "gate"
        at = 'e1 Is it shut'
        option = "Yes"
        who = ["tove"]
        [[fact]]
        id = "squeak"
        is = "It needs oil"
        told = ['e1 message(tove, "The gate squeaks")']
        """
    private val lamp =
        """
        [[watch]]
        id = "lamp"
        reader = "runa"
        through = "tove"
        way = "linked"
        over = ["tove"]
        from = 'e1 message(tove, "So I walk")'
        past = true
        """

    @Test
    fun thePageOfTheFixture() {
        assertEquals(assertNotNull(javaClass.getResource("/ledger/p61.md")).readText(), page)
    }

    @Test
    fun aPackWithThePageInItIsRefusedForEveryFact() {
        val pack = TitlePack.decode(Emitter.prepare(title.source, CompileOptions()).files.getValue(TITLE)).getOrNull()
        val leaky = assertNotNull(pack).run { copy(lexicon = lexicon + ("help" to page)) }
        val found =
            SpoilerScan.check(
                title.source,
                listOf(title.checked),
                mapOf(TITLE to leaky.encode()),
                release = true,
            )
        assertEquals(setOf(ProblemCode.PACK_PRIVATE_TEXT), found.map { it.code }.toSet())
        assertEquals(secrets, found.mapNotNull { it.ref?.line }.toSet(), "the lie is said in the script")
    }

    @Test
    fun whoActsTooEarlyAndWhoReadsItLaterShows() {
        assertEquals("", LedgerReport.of(small.source, small.with()).getOrNull())
        val page =
            assertNotNull(LedgerReport.of(small.source, small.with("ledger" to book, "watch" to lamp)).getOrNull())
        assertContains(
            page,
            "- e1 09:00 Is it shut? => Yes, it is (seasons/s1/e1.story:4)\n  - Ona, was there, if SHUT\n  - Tove, was there, if SHUT",
        )
        assertContains(page, "squeaks. (seasons/s1/e1.story:3)\n  - Tove has not learned it yet\n")
        assertContains(page, "- Tove learned it 40 min before, if SHUT\n  - Tove has not learned it yet, if -SHUT\n")
        assertContains(page, "- Runa, reads along (lamp), from e1 09:40 on, always\n")
    }

    /** Somebody acts on it between the two lines. The later one has no condition and still comes too late. */
    @Test
    fun whatIsToldAfterwardsIsNotKnownYet() {
        val late =
            """
            [[fact]]
            id = "gate"
            is = "It is shut"
            told = ['e1 message(runa, "It is shut")']
            acts = ['e1 message(tove, "Is it so")']
            """
        val evening = SmallTitle("@ Tove\n09:00 Tove: Is it so?\n@ GROUP · Yard\n09:40 Runa: It is shut.")
        assertContains(
            evening.page("ledger" to late.replace("message(runa", "message(yard")),
            "- Tove has not learned it yet\n",
        )
    }

    /** For everybody the question comes after 09:00, whatever the clock said in a branch that some have played. */
    @Test
    fun aChoiceBehindABranchHasTheMinuteBeforeTheBranch() {
        val evening =
            SmallTitle(
                """
                @ Tove
                09:00 Tove: The gate squeaks.
                ? Go there?
                - [ok] Yes => {GONE}
                - [ok] No => {STAYED}
                % IF GONE | At the gate
                11:30 Tove: You are late.
                % END
                ? Is it shut?
                - [ok] Yes, it is => {SHUT}
                - [ok] No idea => {OPEN}
                """,
            )
        val told =
            """
            [[fact]]
            id = "gate"
            is = "It is shut"
            [[told]]
            fact = "gate"
            at = 'e1 Is it shut'
            option = "Yes"
            who = ["tove"]
            """
        assertContains(evening.page("ledger" to told), "- e1 09:00 Is it shut? => Yes, it is")
    }

    @Test
    fun aLedgerThatPointsAtNothingIsNoPage() {
        for (wrong in listOf(book.replace("So I walk", "Nobody wrote this"), book.replace("\"Yes\"", "\"Maybe\""))) {
            val problems = LedgerReport.of(small.source, small.with("ledger" to wrong)).problemsOrEmpty()
            assertEquals(
                setOf("book/ledger.toml"),
                problems.map { it.ref?.file }.toSet(),
                "An empty page says all is well",
            )
        }
    }

    /** Two rows can speak of the same person at one time. The shorter one does not cut the longer. */
    @Test
    fun neighbouringRowsAreOneStretchAndOthersStayApart() {
        fun held(
            from: String,
            until: String,
        ) = "[[held]]\nthing = \"key\"\nby = \"tove\"\nfrom = \"1 Mar 2031, $from\"\nuntil = \"1 Mar 2031, $until\"\n"
        val meets = small.page("ledger" to held("10:00", "11:00") + held("11:00", "14:00"))
        assertContains(meets, "## key: whose hands\n- 1 Mar 2031 10:00 to 14:00: Tove\n")
        val inside = small.page("ledger" to held("10:00", "14:00") + held("11:00", "12:00"))
        assertContains(inside, "- 1 Mar 2031 10:00 to 14:00: Tove\n- 1 Mar 2031 11:00 to 12:00: Tove\n")
    }

    private fun SmallTitle.page(vararg books: Pair<String, String>): String =
        assertNotNull(LedgerReport.of(source, with(*books)).getOrNull())

    private companion object {
        const val TITLE = "title.pack"

        /** The lines of `book/ledger.toml` with the words of a fact that no line of the script says. */
        val secrets = setOf(4, 43, 50)
    }
}
