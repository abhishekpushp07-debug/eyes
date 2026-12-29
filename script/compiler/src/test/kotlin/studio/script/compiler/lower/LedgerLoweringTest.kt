package studio.script.compiler.lower

import studio.script.compiler.SmallTitle
import studio.script.compiler.bookFaults
import studio.script.model.story.BEFORE_EPISODE
import studio.script.model.story.LedgerTable
import studio.script.model.story.Told
import kotlin.test.Test
import kotlin.test.assertEquals

@Suppress("MagicNumber") // Lines of made-up seasons.
internal class LedgerLoweringTest {
    private val title =
        SmallTitle(
            """
            @ Tove
            09:00 ME: Rask has asked again.
            ? What do you tell her?
            - [ok] Lie: "The pump, I think." => Good. {PUMP}
            - [ok] The truth: "The well, I think." => Good. {WELL}
            - [ok] Neither: "I forget." => Good.
            % IF PUMP | She knows
            @ Tove
            09:10 ME: Nine sharp, by the pump.
            % END
            ? And the laptop?
            - [ok] Log it out => It is off. {CUT}
            - [ok] Leave it => It hums.
            """,
            """
            * You are at the hall · Runa and you
            ? What do you say to Runa?
            - [ok] The pump again => She nods. {PUMP}
            - [ok] Nothing => She shrugs.
            """,
            "@ Tove\n13:00 Tove: Bread?",
        )

    private fun watch(words: String) =
        "[[watch]]\nid = 'desk'\nreader = 'rask'\nthrough = 'tove'\nway = 'linked'\nover = ['tove']\n$words\n"

    private fun ledger(words: String) = "[[fact]]\nid = \"meet\"\nis = \"When they meet\"\n$words\n"

    /** For every episode its rows: who, by whom, on what, where, with which answer, in which world, through what. */
    private fun rows(
        ledger: String,
        watch: String = "",
        title: SmallTitle = this.title,
    ): List<List<String>> {
        val checked = title.with("ledger" to ledger, "watch" to watch)
        assertEquals(emptyList(), checked.bookFaults())
        return checked.episodes.map { episode ->
            val table = LedgerTable.TABLE.of(episode.pack) ?: LedgerTable()
            table.told.filter { it.to.value != "ona" }.map { it.short(episode.sources.refs.map { ref -> ref.line }) }
        }
    }

    private fun Told.short(lines: List<Int>): String {
        val at = if (at == BEFORE_EPISODE) "before" else lines[at].toString()
        return listOfNotNull(to, by?.let { "by $it" }, on?.let { "on $it" }, at, option?.let { "[$it]" }, given, watch)
            .joinToString(" ")
    }

    private val said = ledger("""told = ['e1 message(tove, "Nine sharp")']""")

    @Test
    fun oneMessageTellsWhoeverReadsItNowAndLater() {
        val her = "tove by ona on tove 10 PUMP"
        assertEquals(listOf(her, "rask by ona on tove 10 PUMP desk"), rows(said, watch("")).first())
        val late = watch("from = 'e1 And the laptop?'\npast = true")
        assertEquals(listOf(her, "rask by ona on tove 12 PUMP desk"), rows(said, late).first(), "he scrolls up")
        val opened = rows(said, watch("given = 'CUT'\npast = true")).first()
        assertEquals(listOf(her, "rask by ona on tove 12 [0] PUMP desk"), opened, "an answer lets him in")
        assertEquals(listOf(her), rows(said, watch("from = 'e1 And the laptop?'")).first(), "too late for him")
        assertEquals(listOf(her), rows(said, watch("given = '-PUMP'")).first(), "never in one world")
    }

    @Test
    fun anAnswerAndADoorTellToo() {
        val option = ledger("") + "[[told]]\nfact = 'meet'\nat = 'e1 What do you tell her?'\noption = 'The well'\n"
        val (first, second, third) = rows(option)
        assertEquals(listOf("tove by ona on tove 4 [1]"), first)
        assertEquals(listOf("tove by ona on tove before WELL"), second)
        assertEquals(second, third)
        val door = ledger("") + "[[told]]\nfact = 'meet'\nat = 'e2 event(\"You are at\")'\nwho = ['runa']\n"
        assertEquals(listOf(emptyList(), listOf("runa 2"), listOf("runa before")), rows(door))
    }

    /** A thing held out on the line. Rask reads her chat, but nobody else is on the phone. */
    @Test
    fun aThingShownInACallTellsOnlyTheOtherEnd() {
        val call =
            SmallTitle(
                """
                @ Tove
                09:00 Tove: I am calling you.
                + P01 | The receipt | It says nine sharp.
                * 09:05 · Incoming voice call · Tove
                @ CALL · Tove
                09:05 Tove: How do you know?
                ? Show her.
                - [pin P01] The receipt => Tove: "Nine, then."
                * Voice call ended · Tove · 1 min 00 sec
                @ Rask
                09:10 Rask: Well?
                """,
            )
        val shown = ledger("") + "[[told]]\nfact = 'meet'\nat = 'e1 Show her'\noption = 'The receipt'\n"
        assertEquals(listOf(listOf("tove by ona on call-tove 8 [0]")), rows(shown, watch("past = true"), call))
    }

    @Test
    fun aLaterEpisodeIsToldOnlyWhatIsSureThere() {
        val (_, second, third) = rows(said, watch("given = '-CUT'"))
        assertEquals(emptyList(), second + third, "PUMP can still be set at Runa's door, so it proves nothing")
        val plain = ledger("""told = ['e1 message(tove, "Rask has")']""")
        val cut = rows(plain, watch("given = '-CUT'"))
        assertEquals(listOf("tove by ona on tove before", "rask by ona on tove before desk"), cut.last())
        val quiet = ledger("") + "[[told]]\nfact = 'meet'\nat = 'e1 What do you tell her?'\noption = 'I forget'\n"
        assertEquals(listOf(1, 0, 0), rows(quiet).map { it.size }, "an answer that leaves no flag is not seen later")
    }

    @Test
    fun aTitleWithoutTheFileGetsNoTable() {
        val checked = SmallTitle("@ Tove\n09:00 Tove: Morning.").with()
        assertEquals(emptyList(), checked.episodes.flatMap { it.pack.tables.keys })
    }
}
