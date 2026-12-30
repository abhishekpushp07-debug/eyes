package studio.script.compiler

import org.junit.Rule
import org.junit.rules.TemporaryFolder
import studio.kernel.AppId
import studio.kernel.ContactId
import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.kernel.ThreadId
import studio.script.compiler.sem.EventKinds
import studio.script.model.CallDef
import studio.script.model.ThreadKind
import studio.script.model.ir.Body
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.testkit.Fixtures
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

internal class CallResolverTest {
    @get:Rule val folder = TemporaryFolder()

    private val fixture by lazy { CallFixture(folder.root.toPath()) }
    private val ravi = ContactId("ravi")
    private val line = ThreadId("call-ravi")
    private val chat = OpContext.InThread(ThreadId("ravi"))

    /** The first lines are the same in every case, so that each case shows only what it is about. */
    private fun script(vararg lines: String): String = (OPENING + lines + "! Kal.").joinToString("\n")

    private fun problems(vararg lines: String): List<Triple<ProblemCode, Severity, Int?>> =
        fixture.compile(script(*lines)).problems.map { Triple(it.code, it.severity, it.ref?.line) }

    @Test
    fun theWritersExampleRingsSpeaksAndEndsAfterFiftyTwoSeconds() {
        val text = Fixtures.read("script/compiler/src/test/fixtures/loose-call.txt")
        val compiled = fixture.compile(text.trimEnd().replace("= EP 2", "= EP 1") + "\n! Kal.")
        assertEquals(emptyList(), compiled.errors)
        val (first, second) = compiled.calls
        // The script says whose phone it is, and every conversation belongs to its phone.
        val line = ThreadId("asha-$line")
        assertEquals(CallDef(line, ravi, FIFTY_TWO), first.call)
        assertEquals(CallDef(line, ravi, FIVE), second.call)
        val ops = compiled.pack.ops
        val ring = assertIs<Op.Sys>(ops[first.opensAt.dec()])
        assertEquals(EventKinds.CALL_INCOMING, ring.event.kind)
        assertEquals(mapOf("kind" to "voice", "who" to "Ravi"), ring.event.fields)
        assertEquals(listOf(ravi, ContactId("asha")), ops.speakers(first.opensAt, first.endsAt))
        val thread =
            compiled.title.cast.threads
                .single { it.id == line }
        assertEquals(ThreadKind.CALL, thread.kind)
        assertEquals(listOf(ravi), thread.members)
        assertEquals(AppId("calls"), thread.host)
    }

    @Test
    fun aTitleWithAPhoneAppIsTheHostAndAVideoCallSaysSo() {
        val lines = script("* Incoming video call · Ravi", "@ CALL · Ravi", "15:20 Ravi: Haan.", ENDED)
        val compiled = fixture.compile(lines, apps = CallFixture.CALLS_APP)
        assertEquals(
            AppId("phone"),
            compiled.title.cast.threads
                .single { it.id == line }
                .host,
        )
        val ring =
            compiled.pack.ops
                .filterIsInstance<Op.Sys>()
                .first()
        assertEquals("video", ring.event.fields["kind"])
        assertEquals(emptyList(), compiled.problems)
    }

    @Test
    fun anAnswerInsideTheCallIsSpokenByTheOtherOne() {
        val road = arrayOf("% IF HAAN | he agrees", "* Chai ban rahi hai.", "% END")
        val compiled = fixture.compile(script("@ CALL · Ravi", "15:20 Ravi: Aaoge?", *QUESTION, ENDED, *road))
        val answers =
            compiled.pack.interactions
                .single()
                .options
                .map { it.outcome.filterIsInstance<Op.Say>() }
        assertTrue(answers.all { said -> said.any { it.from == ravi } }, answers.toString())
    }

    @Test
    fun whatFollowsTheEndIsNoLongerOnTheLine() {
        val lines = arrayOf("* Incoming voice call · Ravi", "@ CALL · Ravi", "15:20 Ravi: Haan.", ENDED)
        val ops = fixture.compile(script(*lines, "# a note", "* Der ho gayi.")).pack.ops
        val after = ops.indexOfLast { it is Op.Narrate }
        assertEquals(
            chat,
            ops
                .take(after)
                .filterIsInstance<Op.Enter>()
                .last()
                .context,
        )
    }

    @Test
    fun aCallThatNeverEndsIsRefusedAtItsFirstWord() {
        val open = Triple(ProblemCode.STORY_RULE_FAILED, Severity.ERROR, FIRST_LINE.inc())
        assertEquals(listOf(open), problems("@ CALL · Ravi", "15:20 Ravi: Haan.", "@ Ravi", "15:30 Ravi: Suno."))
        val onOneRoad = arrayOf(*QUESTION, "% IF HAAN | he agrees", ENDED, "% END", "@ Ravi", "15:30 Ravi: Suno.")
        assertEquals(listOf(open), problems("@ CALL · Ravi", "15:20 Ravi: Aaoge?", *onOneRoad))
    }

    @Test
    fun aSecondCallWaitsUntilTheFirstIsOver() {
        val busy = Triple(ProblemCode.STORY_RULE_FAILED, Severity.ERROR, FIRST_LINE.inc().inc())
        assertEquals(
            listOf(busy),
            problems("@ CALL · Ravi", "15:20 Ravi: Haan.", "* Incoming voice call · Maa", ENDED),
        )
        val other = arrayOf("@ CALL · Ravi", "15:20 Ravi: Haan.", "@ CALL · Maa", "15:21 Maa: Beta.")
        val wrong = busy.copy(third = FIRST_LINE + other.size.dec())
        assertEquals(listOf(wrong), problems(*other, "* Voice call ended · Maa · 0 min 05 sec"))
        val stranger = arrayOf("@ CALL · Ravi", "15:20 Ravi: Haan.", "* Voice call ended · Maa · 0 min 05 sec")
        assertEquals(listOf(busy), problems(*stranger))
    }

    @Test
    fun nobodyInTheCastCanNeitherRingNorSpeak() {
        val nobody = Triple(ProblemCode.SEMANTIC_CONTACT_UNKNOWN, Severity.ERROR, FIRST_LINE)
        assertEquals(listOf(nobody), problems("* Incoming voice call · Kavya", "* Missed voice call · Ravi · 15.21"))
        val lines = arrayOf("@ CALL · Kavya", "15:20 Ravi: Haan.", "* Voice call ended · Kavya · 0 min 05 sec")
        assertEquals(listOf(nobody), problems(*lines))
    }

    /** Nobody is at the other end of his own line, by whichever of his names it is written. */
    @Test
    fun thePlayerCannotRingHimself() {
        for (name in listOf("Asha", "ME")) {
            val lines =
                arrayOf(
                    "* Incoming voice call · $name",
                    "@ CALL · $name",
                    "15:20 $name: Is that me?",
                    "* Voice call ended · $name · 0 min 05 sec",
                )
            val nobody = Triple(ProblemCode.SEMANTIC_CONTACT_UNKNOWN, Severity.ERROR, FIRST_LINE)
            assertEquals(listOf(nobody, nobody.copy(third = FIRST_LINE.inc())), problems(*lines).sortedBy { it.third })
        }
    }

    @Test
    fun anEndWithoutItsCallIsOnlyANoteAndOnlyWhereCallsAreWritten() {
        assertEquals(emptyList(), problems(ENDED))
        val spoken = arrayOf("@ CALL · Ravi", "15:20 Ravi: Haan.", ENDED, "@ Ravi")
        val note = Triple(ProblemCode.STORY_RULE_FAILED, Severity.WARNING, FIRST_LINE + spoken.size)
        assertEquals(listOf(note), problems(*spoken, ENDED))
        assertEquals(emptyList(), problems(*spoken, "* Incoming voice call · Ravi", ENDED))
        assertEquals(emptyList(), problems(*spoken, "* Calling · Ravi · ringing", ENDED))
    }

    @Test
    fun aCallMayEndInEachOfTwoBranches() {
        val branches =
            arrayOf("% IF HAAN | he agrees", "15:21 Ravi: Aata hoon.", ENDED, "% END") +
                arrayOf("% IF -HAAN | he does not", "15:21 Ravi: Kal.", ENDED, "% END", "@ Ravi", "15:30 Ravi: Suno.")
        val lines = script("@ CALL · Ravi", "15:20 Ravi: Aaoge?", *QUESTION, *branches)
        assertEquals(emptyList(), fixture.compile(lines).problems)
    }

    @Test
    fun aQuestionOnTheRingingPhoneNeitherAnswersNorHangsUp() {
        val answered = arrayOf("% IF HAAN | he answers", "15:21 Ravi: Aata hoon.", ENDED, "% END", "@ Ravi")
        val lines = arrayOf("* Incoming voice call · Ravi", "@ CALL · Ravi", *QUESTION, *answered, "15:30 Ravi: Suno.")
        assertEquals(emptyList(), problems(*lines))
        val road = arrayOf("% IF HAAN | he answers", "* Der ho gayi.", "% END")
        assertEquals(emptyList(), problems("* Incoming voice call · Ravi", *QUESTION, ENDED, *road))
    }

    /** Whoever stayed on the line is still there when the next phone rings. */
    @Test
    fun aCallThatEndedOnOneRoadOnlyKeepsTheNextCallerWaiting() {
        val half = arrayOf("@ CALL · Ravi", "15:20 Ravi: Aaoge?", *QUESTION, "% IF HAAN | he agrees", ENDED, "% END")
        val beta = arrayOf("@ CALL · Maa", "15:21 Maa: Beta.", "* Voice call ended · Maa · 0 min 05 sec")
        val open = Triple(ProblemCode.STORY_RULE_FAILED, Severity.ERROR, FIRST_LINE.inc())
        assertEquals(listOf(open), problems(*half, *beta))
        assertEquals(listOf(open), problems(*half, "* Incoming voice call · Maa", *beta))
    }

    /** The phone shows the short name, the script says the long one. Two headings of one person are one call. */
    @Test
    fun whoeverIsCalledByAnotherNameIsTheSamePerson() {
        val long = "* Voice call ended · Ravi Kumar · 0 min 05 sec"
        val compiled =
            fixture.compile(
                script("* Incoming voice call · Ravi", "@ CALL · Ravi", "15:20 Ravi: Haan.", long),
            )
        assertEquals(emptyList(), compiled.problems)
        assertEquals(CallDef(line, ravi, FIVE), compiled.calls.single().call)
        val twice = arrayOf("@ CALL · Ravi", "15:20 Ravi: Haan.", "@ CALL · Ravi Kumar", "15:21 Ravi: Suno.", ENDED)
        val both = fixture.compile(script(*twice))
        assertEquals(emptyList(), both.problems)
        assertEquals(CallDef(line, ravi, FIVE), both.calls.single().call)
    }

    /** An old chat may hold old calls. They are over, and they are not on the line. */
    @Test
    fun aCallInAnOldChatIsHistory() {
        val old = arrayOf("@ ARCHIVE · Ravi purana", "* Incoming voice call · Ravi", "* Der ho gayi.", ENDED)
        val during = arrayOf("@ CALL · Ravi", "15:20 Ravi: Haan.", *old, "@ CALL · Ravi", "15:22 Ravi: Dekha?", ENDED)
        assertEquals(emptyList(), problems(*old))
        val compiled = fixture.compile(script(*during))
        assertEquals(emptyList(), compiled.problems)
        val call = compiled.calls.single()
        val said =
            compiled.pack.ops
                .subList(call.opensAt, call.endsAt)
                .filterIsInstance<Op.Say>()
        assertEquals(listOf("Haan.", "Dekha?"), said.map { (it.body as Body.Text).text })
    }

    @Test
    fun whoDidNotPickUpIsNotOnTheLine() {
        val answered = arrayOf("% IF HAAN | he answers", "@ CALL · Ravi", "15:21 Ravi: Aata hoon.", ENDED, "% END")
        val missed = arrayOf("% IF -HAAN | he does not", "* Missed voice call · Ravi · 15.21", "% END")
        val after = arrayOf("15:29 ME: Ruk.", "* Calling · Ravi · ringing", ENDED, "15:30 Ravi: Suno.")
        val compiled = fixture.compile(script("* Incoming voice call · Ravi", *QUESTION, *answered, *missed, *after))
        assertEquals(emptyList(), compiled.problems)
        assertEquals(ONE_LINE, compiled.calls.size)
        val ops = compiled.pack.ops
        val lost = ops.indexOfFirst { (it as? Op.Sys)?.event?.kind == EventKinds.CALL_MISSED }
        val heading = ops.take(lost).last { it is Op.Enter }
        assertEquals(chat, assertIs<Op.Enter>(heading).context)
        assertEquals(chat, assertIs<Op.Enter>(ops.last { it is Op.Enter }).context)
    }

    @Test
    fun theOldEpisodesHaveNoCallAndNoNewProblem() {
        val source = storySource()
        val compiled =
            CompiledCalls(
                studio.script.compiler.emit.Emitter
                    .prepare(source, CompileOptions()),
            )
        assertEquals(
            source.cast.threads.map { it.id },
            compiled.title.cast.threads
                .map { it.id },
        )
        assertEquals(emptyList(), compiled.problems.filter { it.code == ProblemCode.STORY_RULE_FAILED })
    }

    private fun List<Op>.speakers(
        from: Int,
        until: Int,
    ): List<ContactId> = subList(from, until).filterIsInstance<Op.Say>().map { it.from }

    private companion object {
        val OPENING =
            listOf(
                "= EP 1 | Ek | 2 Jan 2030 | Phone bajta hai aur koi jaldi se utha leta hai.",
                "@ Ravi",
                "15:10 Ravi: Pahunch gaye?",
            )
        val QUESTION = arrayOf("? Reply", "- [ok] Haan => Ravi: \"Chalo.\" {HAAN}", "- [ok] Nahi => Ravi: \"Theek.\"")
        const val FIFTY_TWO = 52
        const val FIVE = 5
        const val ONE_LINE = 1
        const val FIRST_LINE = 4
        const val ENDED = "* Voice call ended · Ravi · 0 min 05 sec"
    }
}
