package studio.script.compiler

import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.script.compiler.bind.TargetHeads
import studio.script.compiler.emit.Emitter
import studio.script.compiler.report.Abilities
import studio.script.compiler.report.Asking
import studio.script.compiler.report.NeedKind
import studio.testkit.Fixtures
import kotlin.io.path.listDirectoryEntries
import kotlin.io.path.name
import kotlin.io.path.readLines
import kotlin.io.path.readText
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** Decision 138: every answer a writer may write has a hand that can give it, or says that it waits. */
@Suppress("MagicNumber", "TitleFileWalk") // Columns and counts, and the tests of the app, no title.
internal class AnswerRowsTest {
    private val root = Fixtures.repoRoot()
    private val rows = Abilities.rows.filter { it.kind == NeedKind.ANSWER }

    private fun Abilities.Row.hands(word: String) = hands.values.filter { it.word == word }

    private fun taken(way: Asking) = rows.filter { way.reaches(it.name) }.map { it.name }

    @Test
    fun everyAnswerHasAWordForEachWayOfAsking() {
        assertEquals(TargetHeads.all.keys.sorted(), rows.map { it.name })
        for (row in rows) {
            assertEquals(Asking.entries, row.hands.keys.toList(), row.name)
            for (hand in row.hands.values) {
                assertContains(listOf("ready", "waits", "no"), hand.word, row.name)
                assertEquals(hand.word == "no", hand.proof.isEmpty(), "${row.name}: ${hand.word} ${hand.proof}")
            }
            assertTrue(row.hands("no").size < row.hands.size, "Nobody plans a hand for ${row.name}(..) at all")
        }
    }

    /** The modules with a screen. A test of the engine gives an answer to the session, and that is no hand. */
    @Test
    fun aReadyAnswerNamesATestOnAScreenThatIsThere() {
        val tests =
            listOf("app", "apps", "surfaces", "ui").flatMap { module ->
                val files = root.resolve(module).toFile().walk()
                files.onEnter { it.name != "build" }.filter { "/src/test" in it.path && it.extension == "kt" }
            }
        for (row in rows) {
            for (hand in row.hands("ready")) {
                val named = tests.filter { it.nameWithoutExtension == hand.proof }
                assertEquals(1, named.size, "${row.name}(..) names ${hand.proof}, found $named")
                val text = named.single().readText()
                assertTrue("class ${hand.proof}" in text && "@Test" in text, "${hand.proof} holds no test")
            }
        }
    }

    @Test
    fun aWaitingAnswerNamesWhoBringsItAndWhoeverHasNoHandWhatToWriteInstead() {
        val orders = root.resolve("docs/book3").listDirectoryEntries("phase-*.md")
        for (row in rows) {
            for (order in row.hands("waits").map { it.proof }) {
                val phase = "phase-${order.removePrefix("P").substringBefore('.')}"
                val pages = orders.filter { it.name.startsWith(phase) }.map { it.readText() }
                // A phase alone, as in the other rows, stands where no pocket orders the hand yet.
                val pocket = if ('.' in order) "## $order " else ""
                assertTrue(pages.any { pocket in it }, "Nobody orders $order for ${row.name}(..)")
            }
            val everywhere = row.hands("ready").size == row.hands.size
            assertEquals(everywhere, row.instead.isNullOrBlank(), "What does a writer do instead of ${row.name}(..)?")
        }
    }

    @Test
    fun theGuideSaysTheSame() {
        val guide = Fixtures.read("docs/bindings/targets.md").lines().filter { it.startsWith("| ") }

        fun forms(line: String) = line.split(" | ")[1].split("` `").map { it.trim('`', ' ', '|').substringBefore('(') }
        val waits = rows.filter { row -> Asking.entries.none { it.reaches(row.name) } }.map { it.name }
        assertEquals(waits, guide.filter { "**Waits**" in it }.flatMap(::forms).sorted())
        assertEquals(taken(Asking.SEARCH), forms(guide.single { it.startsWith("| with a search") }))
        assertEquals(taken(Asking.ACTION), forms(guide.single { it.startsWith("| as an action") }))
        assertEquals((rows.map { it.name } - waits.toSet()) - "details", taken(Asking.TOOL))
    }

    private fun title(
        targets: String,
        asked: String = SEARCH,
        cup: String = "targets = ['app(messages)']",
        cups: String = "ok",
    ): SmallTitle {
        val question = "? What is gone?\n- [ok] The key => Yes.\n- [$cups] A cup => No."
        val rows = "[[choice.option]]\nat = \"The key\"\ntargets = $targets\n"
        return SmallTitle("@ Tove\n06:05 Tove: The key is gone, phrase(it)\n$question")
            .bind(1, "[[choice]]\nat = \"What is gone\"\n$asked\n$rows[[choice.option]]\nat = \"A cup\"\n$cup\n")
    }

    private fun SmallTitle.told(release: Boolean = false) =
        Emitter.prepare(source, CompileOptions(release = release)).compilation.problems.filter {
            it.code == ProblemCode.STORY_ANSWER_WAITS
        }

    @Test
    fun aDraftHearsOfItAtTheLineOfTheAnswerAndAReleaseStops() {
        val answer = "['$STOP']"
        val said =
            "No hand can give control(..) to a search yet, so write app(..) with the app of the recorder, which he touches"
        val draft = title(answer).told().single()
        assertEquals(Severity.WARNING to said, draft.severity to draft.message)
        val ref = assertNotNull(draft.ref)
        val file = title(answer).source.titleDir.resolve("seasons/s1/${ref.file}")
        assertEquals("at = \"The key\"", file.readLines()[ref.line])
        assertEquals(
            listOf(Severity.ERROR to said),
            title(answer).told(release = true).map { it.severity to it.message },
        )
    }

    /** Decision 145: a hand for a tool is none for a search, and on a card he touches the option itself. */
    @Test
    fun theSameAnswerIsToldByTheWayOfAsking() {
        fun told(
            answer: String,
            asked: String,
        ) = title("['$answer']", asked).told(release = true).map { it.message.substringBefore(", so") }
        val action = "present = \"action\""
        val chat = "thread(tove)"
        assertEquals(listOf("No hand can give thread(..) to a search"), told(chat, SEARCH))
        for (way in listOf(action, TOOL, CARD)) assertEquals(emptyList(), told(chat, way), way)
        assertEquals(listOf("No hand can give control(..) to an action yet"), told(STOP, action))
        assertEquals(listOf("No hand can give control(..) to a tool yet"), told(STOP, TOOL))
        assertEquals(emptyList(), told(STOP, CARD))
    }

    private fun action(
        key: String,
        cup: String,
        resolve: String = "commit",
        right: String = "x",
    ): List<String> {
        val way = "present = \"action\"\nresolve = \"$resolve\""
        val asked = title("['$key']", way, "targets = ['$cup']", right)
        val problems = Emitter.prepare(asked.source, CompileOptions()).compilation.problems
        val said = problems.map { it.message }.filter { "answer this action" in it || "No hand can" in it }
        return said.map { it.substringBefore(", ") }
    }

    /** The check for actions reads the same rows. What no hand gives is told by one of the two and never by both. */
    @Test
    fun anActionThatNobodyCanAnswerIsToldOnce() {
        val words = "text(\"key\")"
        assertEquals(listOf("Nobody can answer this action"), action(words, "contact(rask)"))
        assertEquals(listOf("No hand can give control(..) to an action yet"), action(words, STOP))
        assertEquals(emptyList(), action(words, "thread(tove)"), "One thing to touch is enough")
        // The key is the right answer, and he is asked until he gives it.
        assertEquals(listOf("No hand can give text(..) to an action"), action(words, "thread(tove)", "retry"))
        assertEquals(emptyList(), action(words, "thread(tove)", "retry", right = "ok"))
    }

    @Test
    fun whereTheListLiesOpenHeTouchesTheOptionItself() {
        val stop = "['$STOP']"
        assertEquals(1, title(stop, "$SEARCH\noptionPolicy = \"never\"").told(release = true).size)
        assertEquals(emptyList(), title(stop, "$SEARCH\noptionPolicy = \"always\"").told(release = true))
        assertEquals(emptyList(), title(stop, "$SEARCH\noptionDelayMs = 900").told(release = true))
        val act = "present = \"action\"\noptionDelayMs = 900"
        assertEquals(1, title(stop, act).told(release = true).size, "the list of an action never comes by itself")
        assertEquals(emptyList(), title(stop, cup = "").told(release = true), "one option with nothing to touch")
        val waits = Abilities.rows.first { it.kind == NeedKind.PROMPT && it.name == "plea" }
        assertEquals("70", "${waits.state}".filter(Char::isDigit), "take another tool that nobody has built")
        assertEquals(emptyList(), title(stop, "present = \"tool\"\ntool = \"plea\"").told(release = true))
    }

    @Test
    fun insideAnotherAnswerItWaitsTooAndWordsInQuotesAreNoAnswer() {
        val nested = title("""['set(thread(tove), sequence($STOP, thread(tove)))']""", TOOL).told()
        assertContains(nested.single().message, "control(..)")
        assertEquals(1, title("""['$STOP', '$STOP']""").told().size, "once for each form")
        for (free in listOf("""['message(tove, "The key is gone, phrase(")']""", """['$STOP', 'app(chat)']""")) {
            assertEquals(emptyList(), title(free).told(release = true), free)
        }
    }

    private companion object {
        const val SEARCH = "present = \"tool\"\ntool = \"search\""
        const val TOOL = "present = \"tool\"\ntool = \"cross\""
        const val STOP = "control(recorder-stop)"
        const val CARD = "present = \"card\""
    }
}
