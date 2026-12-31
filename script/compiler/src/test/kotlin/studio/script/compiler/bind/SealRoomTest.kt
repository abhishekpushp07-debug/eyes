package studio.script.compiler.bind

import org.junit.Test
import studio.kernel.Severity
import kotlin.test.assertEquals

/** A hearing beside an envelope, a clock on it, and doubts: what has to be refused, and what the writer may do. */
internal class SealRoomTest {
    /** Whoever does not go into the branch never sat in that room, and reads no outcome. */
    @Test
    fun aHearingInsideOneBranchIsNotOverForTheOthers() {
        val title =
            sealedReply(AT_WROTE to "'e4 $NOBODY'")
                .change(FOURTH_STORY, TOLD to "$TOLD\n08:50 Olm: Now we sit down.\n08:51 Olm: And that was it.")
                .room("e4", "message(floor, 08:50, \"Now we sit\")", "message(floor, 08:51, \"And that\")", ASKED)
        assertEquals(listOf("case.toml:4 On the road -QUIET it never opens."), title.leaks())
    }

    /** The others have opened theirs by the time the branch is behind them. He has not, and reads the outcome in it. */
    @Test
    fun aHearingThatClosesInABranchIsOverInItToo() {
        val lines = listOf("08:49, \"Here is yours\"", "08:51, \"And here is\"")
        val opens = lines.joinToString { "'e4 message(floor, $it)'" }
        val title =
            sealedReply(AT_WROTE to opens)
                .change(
                    FOURTH_STORY,
                    KEPT to "% IF -QUIET | He talked before\n08:49 Olm: Here is yours.\n% END\n$KEPT",
                    TOLD to "$TOLD\n08:51 Olm: And here is yours.",
                ).room("e4", "message(olm, 08:40, \"You wanted\")", NOBODY, ASKED)
        assertEquals(listOf("case.toml:3 ASKED, $SOME, $CHOOSES at e4 line 29, before it opens. $TELLS"), title.leaks())
    }

    /** The first degree that holds is the outcome, so each of them can say it. */
    @Test
    fun everyOutcomeOfAHearingCanSayIt() {
        val degrees =
            "{ id = \"a\", words = \"A\", when = \"QUIET\" }, { id = \"b\", words = \"B\", when = \"SAID_T\" }, $REST"
        val title = WrittenTitle().room("e2", ASKS, "message(unknown, 08:50, \"You are\")", degrees)
        assertEquals(
            listOf("case.toml:3 SAID_T, $SOME, $CHOOSES at e2 line 26, before it opens. $TELLS"),
            title.leaks(),
        )
    }

    /** What happens after every answer says nothing about his. */
    @Test
    fun whatFollowsEveryAnswerAlikeIsFair() {
        assertEquals(emptyList(), moved("strikes = [\"Tarn\", \"Wick\", \"Somebody\"]").leaks())
        assertEquals(emptyList(), moved(answers("olm", "olm", "olm")).leaks())
    }

    /** The same paper, but once it is Olm who puts it in and once Tarn. */
    @Test
    fun whoPutsThePaperInTellsHimToo() {
        val fault = "case.toml:3 His answer changes the record of the hearing \"room\" at once."
        assertEquals(listOf(fault), moved(answers("olm", "tarn", "olm")).leaks())
    }

    /** One half of a clock is a clock: the writer may add the other half tomorrow. */
    @Test
    fun halfAClockIsRefusedToo() {
        val option = "[[choice.option]]\nat = \"Somebody else\"\nonTimeout = true\n"
        for (half in listOf("deadline = 10\n", option)) {
            val clock = "[[choice]]\nat = \"Put a name in the drawer.\"\n$half"
            val title = WrittenTitle().write("seasons/s1/e2.bind.toml", clock)
            assertEquals(listOf(RUNS_OUT), title.leaks().map { it.take(RUNS_OUT.length) }, half)
        }
    }

    /** The tablet comes in a branch that hangs on so many flags that nobody can walk to it. That is a doubt and no fault. */
    @Test
    fun whatNobodyCanProveIsAWarning() {
        val found = doubted().season().problems.filter { "too many roads" in it.message }
        assertEquals(listOf(Severity.WARNING), found.map { it.severity }, "$found")
        assertEquals(listOf("case.toml:3 $DOUBT"), doubted().leaks())
    }

    /** The doubt comes first. The register behind it says his answer for certain, and only a fault stops the build. */
    @Test
    fun aFaultDoesNotHideBehindADoubt() {
        val hold = "[[held]]\nthing = \"key\"\nby = \"olm\"\nfrom = \"3 Mar 2031, 09.00\"\ngiven = \"SAID_T\"\n"
        val title = doubted().write("book/ledger.toml", hold)
        assertEquals(listOf("case.toml:3 SAID_T, $SOME, changes what book/ledger.toml says at once."), title.leaks())
    }

    /** Where he comes by before the envelope opens needs no flag to be proved. So this is certain, and stops the build. */
    @Test
    fun aLeakThatIsCertainIsNoDoubt() {
        val title = tangled(AT_WROTE to "'e4 message(olm, 08:43, \"And this is\")'")
        val found = title.season().problems.filter { "SAID_O, $SOME" in it.message }
        assertEquals(listOf(Severity.ERROR), found.map { it.severity }, "$found")
    }

    /** And behind the opening line it is certain that nothing is told. */
    @Test
    fun whatIsCertainlyFairIsNoDoubt() {
        assertEquals(emptyList(), tangled().leaks())
    }

    /** A second question that hangs on every flag sets one of the flags of the sealed one. */
    private fun tangled(vararg seals: Pair<String, String>): WrittenTitle {
        val again = "$EVERYTHING? Once more\n- [ok] One => So. {SAID_O}\n- [ok] Two => So.\n% END\n"
        return sealed(*seals).change(SECOND_STORY, "? Put a name" to "$again? Put a name").manyFlags()
    }

    /** A tablet stands on the page of his devices from a line on to which nobody can count the roads. */
    private fun doubted(): WrittenTitle {
        val line = "${EVERYTHING}08:57 Olm: All of it at once.\n% END\n"
        val device = "[[device]]\nid = \"tablet\"\nname = \"SM-T510\"\ngiven = \"SAID_T\"\n"
        return WrittenTitle()
            .change(THIRD_STORY, "! 08:59" to "$line! 08:59")
            .manyFlags()
            .write("book/watch.toml", "${device}from = 'e3 message(olm, 08:57, \"All of it\")'\n")
    }

    private fun WrittenTitle.manyFlags() =
        change(FIRST_STORY, "{QUIET}" to MANY.joinToString(" ", "{QUIET} ") { "{$it}" })

    /** The question of the drawer is a move of a hearing. */
    private fun moved(brings: String): WrittenTitle {
        val moves = "{ at = \"Put a name in the drawer.\", kind = \"question\", $brings }"
        return WrittenTitle().room("e2", ASKS, "message(unknown, 08:50, \"You are\")", REST, moves)
    }

    private fun answers(vararg by: String) =
        by
            .zip(listOf("Tarn", "Wick", "Somebody"))
            .joinToString { (who, option) -> "{ option = \"$option\", by = \"$who\", item = \"pin(P05)\" }" }
            .let { "answers = [$it]" }

    /** What is said of the envelopes, without the road it is shown on. */
    private fun WrittenTitle.leaks() =
        faults().filter { it.startsWith("case.toml") }.map { it.substringBefore(" For example: ") }

    private fun WrittenTitle.room(
        episode: String,
        from: String,
        until: String,
        degrees: String,
        moves: String = "",
    ) = write(
        "seasons/s1/$episode.bind.toml",
        """
        |[sittings.room]
        |kind = "hearing"
        |name = "The room"
        |from = '$from'
        |until = '$until'
        |seats = [
        |  { who = "olm", role = "Chair", side = "bench" }, { who = "tarn", role = "Witness", side = "witness" },
        |]
        |moves = [$moves]
        |degrees = [$degrees]
        |
        """.trimMargin(),
    )

    private companion object {
        const val SO_MANY = 48
        val MANY = List(SO_MANY) { "F$it" }
        val EVERYTHING = "% IF ${MANY.joinToString("+")} | Everything\n"
        const val CHOOSES = "chooses the outcome of the hearing \"room\""
        const val SOME = "which only some of the options set"
        const val TELLS = "What stands there tells him."
        const val RUNS_OUT = "case.toml:3 Its time can run out"
        const val DOUBT =
            "SAID_T, $SOME, changes the page of his devices at e3 line 33. " +
                "There are too many roads to prove that the envelope is open by then."
        const val REST = "{ id = \"no\", words = \"No\" }"
        const val ASKED = "{ id = \"yes\", words = \"Yes\", when = \"ASKED\" }, $REST"
        const val ASKS = "message(olm, 08:40, \"Do you know yet\")"
        const val KEPT = "% IF QUIET | He kept his mouth shut"
        const val TOLD = "08:50 Olm: Nobody told you that I had asked. That was right."
        const val NOBODY = "message(floor, 08:50, \"Nobody told you\")"
    }
}
