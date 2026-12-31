package studio.script.compiler

import org.junit.Rule
import studio.kernel.ContactId
import studio.kernel.Severity
import studio.kernel.SourceRef
import studio.script.compiler.emit.Emitter
import studio.script.compiler.read.TomlSource
import studio.script.model.ir.ContactTarget
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals

/** What the compiler says to somebody who writes a story and knows no code. The message names the word to mend. */
@Suppress("MagicNumber")
internal class WriterAdviceTest {
    @get:Rule
    val rig = PhoneRig()

    private val ref = SourceRef("e1.bind.toml", 1)

    /** The form is right and the name is not. Whoever reads "looks like contact(anna)" has typed just that. */
    @Test
    fun anAnswerWhoseFormIsRightHearsWhichNameIsUnknown() {
        val told =
            mapOf(
                "contact(tov)" to "Nobody in the cast is called 'tov'. Did you mean 'tove'?",
                "thread(toev)" to "No chat is called 'toev'. Did you mean 'tove'?",
                "contact(instagram)" to "Nobody in the cast is called 'instagram'. Known here: ona, tove, rask, runa.",
                "app(chats)" to "No app of this phone is called 'chats'. Did you mean 'chat'?",
                "pin(P09)" to "No paper is called 'P09'. Did you mean 'P01'?",
                "hotspot(shelf, cupp)" to "No place in a picture is called 'shelf, cupp'. Did you mean 'shelf, cup'?",
                "message(tov, 06:05, \"The key\")" to "No chat is called 'tov'. Did you mean 'tove'?",
                "phrase(message(tove, 06:05, \"The key\"), \"cup\")" to
                    "The words \"cup\" do not stand in that message, letter by letter and whole.",
                "phrase(message(tove, 06:05, \"The key\"), key)" to "The words to mark stand in straight quotes.",
            )
        for ((typed, words) in told) {
            assertContains(
                answer(typed),
                "Unknown or malformed target $typed. $words Such an ",
            )
        }
    }

    /** Of an answer in an answer the inner one is wrong, so the outer form is no help. */
    @Test
    fun theInnerAnswerIsNamedWhereItIsTheWrongOne() {
        assertContains(answer("set(pin(P01), contact(tov))"), "Nobody in the cast is called 'tov'")
        assertContains(answer("set(1 of pin(P09), contact(tove))"), "No paper is called 'P09'")
        assertContains(answer("phrase(message(tov, 06:05, \"The key\"), \"key\")"), "No chat is called 'tov'")
    }

    /** The paper is there and the form is right. Only its chapter has not come yet. */
    @Test
    fun aPaperOfALaterChapterIsNamedWithItsChapter() {
        val first = "@ Tove\n06:05 Tove: Hm\n? Which?\n- [ok] This => Yes."
        val story = SmallTitle(first, "@ Tove\n06:05 Tove: Look\n+ P02 | Key | A key.")
        val row = "[[choice.option]]\nat = \"This\"\ntargets = [\"pin(P02)\"]\n"
        val says = faults(story.bind(1, "[[choice]]\nat = \"Which?\"\npresent = \"proof\"\n$row")).single()
        assertEquals("4: P02 is first found in episode 2, nobody can show it here", says)
    }

    /** Ash and Kit are both in the group, each on a phone of their own. The names to choose from stand in the message. */
    @Test
    fun aConversationThatIsOnTwoPhonesAsksWhichOne() {
        val row = "[[choice.option]]\nat = \"Yes\"\ntargets = [\"thread(crew)\"]\n"
        val typed = "[[choice]]\nat = \"Reply\"\npresent = \"card\"\n$row"
        val (day, end) = PhoneRig.HOUR.split("\n! ")
        val asked = "$day\n@ Kit\n09:16 Kit: Well?\n${PhoneRig.REPLY}! $end"
        val says = rig.errors(asked, bind = typed).map { it.message }
        assertEquals(listOf("Several phones have this conversation. Say which: kit-crew, ash-crew"), says)
    }

    @Test
    fun aFormThatIsWrongShowsTheFormAndBlamesNoName() {
        for (typed in listOf("contact()", "contact(tove", "pin(P01, P02)", "message(tove)")) {
            val says = answer(typed)
            assertContains(says, "Such an answer looks like ", message = typed)
            assertEquals(false, "called" in says, says)
        }
    }

    /** "Wait" is an answer and so is "Wait for him". No further word could tell the first from the second. */
    @Test
    fun aShortAnswerBesideALongerOneCanBeMeant() {
        val rows = listOf("Wait" to "tove", "Wait for him" to "rask")
        val typed =
            rows.joinToString("", "[[choice]]\nat = \"Who?\"\nresolve = \"commit\"\ndeadline = 12\n") {
                "[[choice.option]]\nat = \"${it.first}\"\ntargets = [\"contact(${it.second})\"]\n"
            } + "onTimeout = true\n"
        val story = SmallTitle("@ Tove\n06:05 Tove: Hm\n? Who?\n- [ok] Wait => Yes.\n- [x] Wait for him => No.")
        assertEquals(emptyList(), faults(story.bind(1, typed)))
        val choice =
            story.episodes
                .single()
                .pack.interactions
                .single()
        assertEquals(rows.map { ContactTarget(ContactId(it.second)) }, choice.options.map { it.targets.single() })
    }

    /** He copies the rows of an answer and forgets to change the name. One of the two would be lost without a word. */
    @Test
    fun twoRowsForOneAnswerAreRefused() {
        val row = "[[choice.option]]\nat = \"Tove\"\ntargets = [\"contact(tove)\"]\n"
        val story = SmallTitle("@ Tove\n06:05 Tove: Hm\n? Who?\n- [ok] Tove => Yes.\n- [x] Rask => No.")
        val says = faults(story.bind(1, "[[choice]]\nat = \"Who?\"\npresent = \"card\"\n$row$row")).single()
        assertEquals("7: Expected one unbound option starting with Tove. The answers are \"Tove\", \"Rask\"", says)
    }

    @Test
    fun aQuestionThatBeginsLikeALongerOneCanBeMeant() {
        val story = "@ Tove\n06:05 Tove: Hm\n? Who\n- [ok] Tove => Yes.\n? Who else\n- [ok] Rask => Yes."
        assertEquals(emptyList(), faults(SmallTitle(story).bind(1, "[[choice]]\nat = \"Who\"\nhints = [\"Look.\"]\n")))
        val twice = SmallTitle("$story\n? Who\n- [ok] Runa => Yes.").bind(1, "[[choice]]\nat = \"Who\"\n")
        assertEquals(1, faults(twice).size)
    }

    @Test
    fun aWordThatNoBlockKnowsIsNamedAtItsOwnLine() {
        val choice = "[[choice]]\nat = \"Who?\"\n"
        val told =
            mapOf(
                "${choice}hint = [\"Look.\"]" to "3: Unknown key choice.hint. Did you mean 'hints'?",
                "${choice}onTimeout = true" to "3: Unknown key choice.onTimeout. It belongs below a [[choice.option]]",
                "$choice[[choice.option]]\nat = \"Tove\"\nhints = [\"Look.\"]" to
                    "5: Unknown key choice.option.hints. It belongs to its [[choice]], above the first [[choice.option]]",
                "${choice}hints = \"Look.\"" to
                    "3: This cannot be read. choice.hints is written like hints = [\"...\"], nothing in it empty",
                "${choice}deadline = \"12\"" to
                    "3: This cannot be read. choice.deadline is written like deadline = 12, a whole number without quotes",
                "[[choices]]\nat = \"Who?\"" to "1: No block here is called 'choices'. Did you mean [[choice]]?",
                "[choice]\nat = \"Who?\"" to "1: Write [[choice]] with two brackets, one for each",
                "${choice}present = \"list\"" to "present = \"list\". Write card, reply, proof, tool, action or dialog",
                "${choice}resolve = \"again\"" to "resolve = \"again\". Write commit, retry, patience or optional",
                "${choice}weight = \"big\"" to "weight = \"big\". Write normal or heavy",
                "${choice}route = \"tove\"" to "route = \"tove\". Write scene, app(id) or thread(id)",
            )
        for ((typed, words) in told) {
            val story = SmallTitle("@ Tove\n06:05 Tove: Hm\n? Who?\n- [ok] Tove => Yes.")
            assertContains(faults(story.bind(1, typed)).single(), words)
        }
    }

    /** Word and Pages bend the quotes of a file, and the reader of the file only knows their number. */
    @Test
    fun aBentQuoteInAFileIsNamed() {
        val says = TomlSource.parse("e1.bind.toml", "[[choice]]\nat = “Who?”\n").problemsOrEmpty().first()
        assertContains(says.message, "Only straight quotes count here")
        assertEquals(2, says.ref?.line)
        val other = TomlSource.parse("e1.bind.toml", "[[choice]]\nat = Who?\n").problemsOrEmpty()
        assertEquals(emptyList(), other.filter { "straight" in it.message })
    }

    private fun answer(target: String): String {
        val region = "[[art.regions]]\nid = \"cup\"\ncoords = [0.1, 0.1, 0.2, 0.2]\n"
        val art = "[[art]]\nat = \"pin(P01)\"\nassets = [\"shelf\"]\n$region"
        val option = "[[choice.option]]\nat = \"Tove\"\ntargets = ['$target']\n"
        val ask = "[[choice]]\nat = \"Who?\"\npresent = \"card\"\n$option"
        val story = "@ Tove\n06:05 Tove: The key is gone\n+ P01 | Slip | A slip.\n? Who?\n- [ok] Tove => Yes."
        return faults(SmallTitle(story).bind(1, art + ask)).single()
    }

    private fun faults(story: SmallTitle): List<String> =
        Emitter
            .prepare(story.source, CompileOptions())
            .compilation.problems
            .filter { it.severity == Severity.ERROR }
            .map { "${it.ref?.line}: ${it.message}" }
}
