package studio.script.compiler

import studio.kernel.Severity
import studio.script.compiler.FairEvenings.FORK
import studio.script.compiler.FairEvenings.lines
import studio.script.compiler.FairEvenings.onlyIf
import studio.script.compiler.emit.Emitter
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals

/** A question that wants the words a message in a chat had before it was changed. Nobody has to have kept them. */
@Suppress("MagicNumber")
internal class ChangedAnswerTest {
    /** The evening, then "Show him." with the messages and papers in [answers], each of them right. */
    private fun evening(
        script: String,
        rows: String = CHANGED,
        answers: List<String> = listOf(SHUT),
        tool: String = "search",
    ): Evening {
        val options = answers.indices.joinToString("\n") { "- [ok] Way $it => He nods." }
        val asked = "@ Bruno\n21:20 Bruno: Well?\n$ASK\n$options\n- [x] No => He waits."
        val bound = answers.withIndex().joinToString("") { (at, answer) -> way(at, answer) }
        return Evening("$SAID\n$script\n$asked", rows + TOOL.replace("search", tool) + bound)
    }

    private fun way(
        at: Int,
        answer: String,
    ) = "[[choice.option]]\nat = \"Way $at\"\ntargets = ['$answer']\n"

    /** What the writer is told of the question. Nothing else is wrong, and a draft stops for none of it. */
    private fun Evening.told(board: String = "social"): List<String> {
        val title = FeedTitle(this, board = board)
        assertEquals(emptyList(), title.faults)
        return lines(title.season.problems.filter { SAYS in it.message })
    }

    @Test
    fun theWordsFromBeforeAChangeAreNoAnswer() {
        val gone = "the message (e1 line 3) has other words since e1 line 5"
        val advice =
            "Nobody has to have kept it. Ask before the change, or give the question a second right answer that " +
                "stands on every road that leads here. If it is meant, write '# MEANT: why' above it."
        assertEquals(listOf("e1.story:8 \"Show him.\" $SAYS any more: $gone. $advice"), evening(CHANGE).told())
        val last = evening(CHANGE, rows = "", answers = listOf(LOCK)).told().single()
        assertContains(
            last,
            "the message (e1 line 4) has other words",
            message = "Nobody named it, so it is his last one",
        )
        assertContains(evening(DELETE, DELETED).told().single(), "the message (e1 line 3) is deleted before it")
    }

    @Test
    fun aTitleWithoutAFeedIsLookedAtToo() {
        fun told(evening: Evening) = evening.told(board = "files")
        assertContains(told(evening(CHANGE)).single(), "the message (e1 line 3) has other words since e1 line 5")
        val last = evening(CHANGE, rows = "", answers = listOf(LOCK))
        assertContains(told(last).single(), "the message (e1 line 4) has other words")
        assertContains(told(evening(DELETE, DELETED)).single(), "the message (e1 line 3) is deleted before it")
        assertEquals(emptyList(), told(evening(DELETE, "")), "Nobody said which message it was")
    }

    @Test
    fun wordsThatStandWhenHeIsAskedAreAnAnswer() {
        assertEquals(emptyList(), evening("21:06 Bruno: Hello?", "").told())
        val longer = CHANGE.replace("open", "shut. I saw it")
        assertEquals(emptyList(), evening(longer).told(), "They are among the new ones")
        val back = CHANGE.replace("21:05", "21:07").replace("open", "shut")
        val rows = CHANGED + CHANGED.replace("21:05", "21:07")
        assertEquals(emptyList(), evening("$CHANGE\n$back", rows).told(), "He took the change back")
        assertEquals(emptyList(), evening(CHANGE, answers = listOf(LOCK)).told(), "Another message was changed")
        val mat = "21:02 Bruno: Under the mat.\n* 21:05 · Bruno changed it to \"Under the mat. Look.\""
        val some = "$FORK\n@ Bruno\n${onlyIf("STAY", mat)}"
        val under = CHANGED.replace("The door", "Under")
        val wanted = listOf("message(bruno, \"Under\")")
        assertEquals(emptyList(), evening(some, under, wanted).told(), "It says so still, to whoever got it")
        val after = "$SAID\n$ASK\n- [ok] Way 0 => He nods.\n- [x] No => He waits.\n21:04 Bruno: Fine.\n$CHANGE"
        assertEquals(
            emptyList(),
            Evening(after, CHANGED + TOOL + way(0, SHUT)).told(),
            "It is changed after the question",
        )
    }

    @Test
    fun aSecondAnswerHelpsWhereItStands() {
        assertEquals(emptyList(), evening(CHANGE, answers = listOf(SHUT, LOCK)).told())
        val paper = "+ P01 | A photo of the door | Shut."
        val either = listOf(SHUT, "pin(P01)")
        assertEquals(emptyList(), evening("$CHANGE\n$paper", answers = either).told())
        val some = "$SAYS on every road: the message (e1 line 3) has other words since e1 line 5"
        for ((answer, line) in listOf("pin(P01)" to paper, "message(bruno, \"It was the wind\")" to WIND)) {
            val fork = "$CHANGE\n$FORK\n@ Bruno\n${onlyIf("STAY", line)}"
            val road = evening(fork, answers = listOf(SHUT, answer)).told().single()
            assertContains(road, some)
            assertContains(road, "For example: e1 line 7 > Go")
        }
    }

    @Test
    fun aPaperThatHeCanLeaveLyingHelpsAsLongAsItLiesThere() {
        val source = "source = 'message(bruno, 21:01, \"Look at\")'"
        val offered = "$CHANGED[[pin]]\nid = \"P01\"\n$source\ngrant = \"manual\"\n"
        val lying = "$CHANGE\n+ P01 | A photo of the door | Shut.\n21:06 Orla: I see."
        val either = listOf(SHUT, "pin(P01)")
        assertEquals(emptyList(), evening(lying, offered, either).told(), "He can still pick it up")
        val left = evening("$lying\n@ Noticeboard · Ines\n21:08 Ines: So?", offered, either).told().single()
        assertContains(left, "For example: e1 line 6 > P01 left lying")
    }

    /** He left the paper lying. As long as the message says the same he can keep it himself, and then he has it. */
    @Test
    fun aPaperOfAChangedMessageIsGoneWithItsWords() {
        val source = "[[pin]]\nid = \"P01\"\nsource = 'message(bruno, 21:00, \"The door\")'\n"
        val proof = "$ASK\n- [pin P01] What he wrote first => He nods.\n- [pin P02 x] The lock => He waits."
        val papers = "+ P01 | His message | Shut.\n+ P02 | The lock | Open."

        fun told(
            change: String,
            rows: String,
        ) = Evening(
            "$SAID\n$papers\n21:03 Orla: I see.\n@ Noticeboard · Ines\n21:04 Ines: So?\n@ Bruno\n$change\n$proof",
            rows,
        ).told()
        val manual = "${source}grant = \"manual\"\n"
        val gone = told(CHANGE, CHANGED + manual).single()
        assertContains(gone, "$SAYS on every road: the message (e1 line 3) has other words since e1 line 11")
        assertContains(gone, "P01 left lying")
        assertEquals(emptyList(), told("21:05 Bruno: Well?", manual), "He can still keep the message")
        assertEquals(emptyList(), told(CHANGE, CHANGED + source), "The story gave it to him")
    }

    /** The story's paper of a message is no message: who is asked for the message itself cannot hand that in. */
    @Test
    fun aPaperOfTheMessageDoesNotAnswerForItsWords() {
        val given = "[[pin]]\nid = \"P01\"\nsource = 'message(bruno, 21:00, \"The door\")'\n"
        assertEquals(1, evening("+ P01 | His message | Shut.\n$CHANGE", CHANGED + given).told().size)
    }

    @Test
    fun aTableWantsAllOfItsMessages() {
        fun laid(
            wanted: String,
            script: String,
            rows: String,
        ) = evening(script, rows, listOf(wanted), tool = "cross").told()
        val both = "set($SHUT, $LOCK)"
        assertContains(laid(both, CHANGE, CHANGED).single(), "has other words since e1 line 5")
        assertEquals(emptyList(), laid(both, "21:06 Bruno: Hello?", ""))
        assertEquals(emptyList(), laid("set(1 of $SHUT, $LOCK)", CHANGE, CHANGED), "One is enough")
    }

    /** He can always say that he does not know, and it is right. */
    @Test
    fun anAnswerThatPointsAtNothingIsAWayOut() {
        val asked = "@ Bruno\n21:20 Bruno: Well?\n$ASK\n- [ok] Way 0 => He nods.\n- [ok] I forgot => He nods."
        assertEquals(emptyList(), Evening("$SAID\n$CHANGE\n$asked", CHANGED + TOOL + way(0, SHUT)).told())
    }

    @Test
    fun aReleaseWaitsUnlessItIsMeant() {
        fun severity(
            evening: Evening,
            release: Boolean,
        ) = FeedTitle(evening).read { source ->
            val all = Emitter.prepare(source, CompileOptions(release = release)).compilation.problems
            all.filter { SAYS in it.message }.map { it.severity }
        }
        val evening = evening(CHANGE)
        assertEquals(listOf(Severity.WARNING), severity(evening, release = false))
        assertEquals(listOf(Severity.ERROR), severity(evening, release = true))
        val note = "# MEANT: she shall wish that she had kept it"
        val meant = Evening(evening.script.replace(ASK, "$note\n$ASK"), evening.rows)
        assertEquals(emptyList(), severity(meant, release = true))
        assertEquals(emptyList(), meant.told())
    }

    /** An optional question: what he is told of the lines [before] it, and of those that come while it is open. */
    private fun open(
        after: String,
        until: String = "Late",
        before: String = "21:02 Bruno: Well?",
        answers: String = SHUT,
    ): List<String> {
        val asked = "$before\n$ASK\n- [ok] Way 0 => He nods. {SEEN}\n- [x] No => He waits.\n$after"
        val closes = "resolve = \"optional\"\nuntil = 'message(bruno, \"$until\")'\n"
        return Evening("$SAID\n$asked\n21:30 Bruno: Late.", CHANGED + TOOL + closes + way(0, answers)).told()
    }

    /** Nobody has to answer it. The story runs on and takes the words away while he still looks for them. */
    @Test
    fun aChangeWhileTheQuestionIsOpenCounts() {
        val says = "$SAYS until it closes: the message (e1 line 3) has other words"
        assertContains(open("21:04 Bruno: Fine.\n$CHANGE").single(), says)
        assertEquals(emptyList(), open("21:04 Bruno: Fine.\n$CHANGE", until = "Fine"), "It closes before the change")
    }

    /** The words were gone before he was asked. Another answer is still in time while the question is open. */
    @Test
    fun aSecondAnswerMayComeWhileHeIsAsked() {
        val either = "$SHUT', 'message(bruno, \"Fine\")"
        val fine = "21:08 Bruno: Fine."
        assertEquals(1, open(fine, before = CHANGE).size)
        assertEquals(emptyList(), open(fine, before = CHANGE, answers = either))
        val some = open(onlyIf("STAY", fine), before = "$CHANGE\n$FORK\n@ Bruno", answers = either)
        assertEquals(1, some.size, "Only who stayed hears it")
        val stayed = "$CHANGE\n$FORK\n@ Bruno\n% IF STAY | Only then"
        assertEquals(emptyList(), open("$fine\n% END", before = stayed, answers = either), "Whoever is asked hears it")
    }

    private companion object {
        const val SAYS = "cannot be answered"
        const val ASK = "? Show him."
        const val SAID = "@ Bruno\n21:00 Bruno: The door was shut.\n21:01 Bruno: Look at the lock."
        const val CHANGE = "* 21:05 · Bruno changed it to \"The door was open.\""
        const val CHANGED = "[[edit]]\nat = 'event(\"21:05 · Bruno changed\")'\nof = 'message(bruno, \"The door\")'\n"
        const val DELETE = "* This message was deleted"
        const val DELETED =
            "[[edit]]\nat = 'event(\"This message was deleted\")'\nof = 'message(bruno, \"The door\")'\n"
        const val WIND = "21:10 Bruno: It was the wind."
        const val SHUT = "message(bruno, \"The door was shut\")"
        const val LOCK = "message(bruno, \"Look at the lock\")"
        const val TOOL = "[[choice]]\nat = \"Show him\"\npresent = \"tool\"\ntool = \"search\"\n"
    }
}
