package studio.script.compiler

import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import studio.kernel.AssetId
import studio.kernel.ContactId
import studio.kernel.SeasonId
import studio.script.model.CanonicalJson
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Presentation
import studio.script.model.story.Clause
import studio.script.model.story.ClauseRule
import studio.script.model.story.Clauses
import studio.script.model.story.Statement
import studio.script.model.story.StoryLine
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull

/** What the writer types under `[statements.first]`, and how he hears of every mistake in it. */
internal class ClauseBindingTest {
    @get:Rule
    val temp = TemporaryFolder()

    private fun room(
        form: String = FormRoom.FORM,
        answers: String = FormRoom.answers(),
        story: String = FormRoom.STORY,
    ) = FormRoom.of(temp.newFolder().toPath(), form, answers, story)

    private fun bytes(pack: EpisodePack) = CanonicalJson.encode(EpisodePack.serializer(), pack).decodeToString()

    @Test
    fun theWrittenRowsAreTheFormHeFillsIn() {
        val room = room()
        assertEquals("", room.faults())
        val expected =
            Statement(
                at = StoryLine(SeasonId("s1"), FIRST, room.pc(FormRoom.QUESTION)),
                kind = Statement.Kind.STATEMENT,
                clauses =
                    listOf(
                        Clause("tuesday", "On Tuesday I had the key.", "day", listOf("day")),
                        Clause("monday", "On Monday I had the key.", "day", listOf("day", "early")),
                        Clause("knew", "I knew the box was empty.", says = listOf("knew")),
                    ),
                rules = listOf(ClauseRule("Which day was it?", needs = "day")),
                paper =
                    Statement.Paper(AssetId("first"), "Statement", ContactId("ash"), listOf("Taken at the desk")),
                pen = true,
            )
        assertEquals(mapOf("first" to expected), room.forms)
    }

    @Test
    fun theQuestionOpensItsFormAndNothingElseOfTheEpisodeChanges() {
        val bound = room()
        val without = "[[choice]]\nat = \"${FormRoom.QUESTION}\"\nresolve = \"retry\"\n"
        val plain = room(form = "", answers = without)
        assertEquals("", plain.faults())
        assertEquals(Presentation.TOOL to "statement", bound.writing.run { present to tool })
        val question = "choice.${bound.pc(FormRoom.QUESTION)}"
        // Until Phase 71 mounts the composer the answers are open as a list from the start (decision 114).
        val opens = setOf("present", "tool", "optionPolicy")
        assertEquals(
            plain.pack.direction[question]
                .orEmpty()
                .toMap(),
            bound.pack.direction.getValue(question) - opens,
        )
        val rest = { room: Room ->
            val beside = room.pack.direction - question - Clauses.TABLE.name
            val header = room.pack.header.copy(contentHash = "", structureHash = "")
            with(
                room.pack,
            ) { bytes(EpisodePack(header, ops, plain.pack.interactions, pages, pins, places, assets, beside)) }
        }
        assertEquals(rest(plain), rest(bound))
        val options = { room: Room -> room.writing.options.map { Triple(it.label, it.result, it.outcome) } }
        assertEquals(options(plain), options(bound))
    }

    @Test
    fun aReplyIsTypedInWords() {
        val room = room(FormRoom.REPLY)
        assertEquals("", room.faults())
        assertEquals("words", room.writing.tool)
        assertEquals(
            PAIR,
            room.forms.values
                .single()
                .words,
        )
    }

    /** The table is a picture: the evening somebody is in goes on with the new words. */
    @Test
    fun aMendedSentenceNeverBeginsARunningEveningAgain() {
        val before = room().pack.withHashes().header
        for ((old, new) in listOf(
            "the box was empty" to "that the box was empty",
            "Which day was it?" to "On what day?",
            "says = [\"knew\"]" to "says = [\"knew\"], retired = true",
        )) {
            assertContains(FormRoom.FORM, old)
            val mended = room(FormRoom.FORM.replace(old, new))
            assertEquals("", mended.faults(), new)
            val after = mended.pack.withHashes().header
            assertEquals(before.structureHash, after.structureHash, new)
            assertNotEquals(before.contentHash, after.contentHash, new)
        }
    }

    @Test
    fun hisSentencesArriveLetterByLetterInEveryScript() {
        val sentences =
            listOf(
                "\u092e\u0941\u091d\u0947 \u092a\u0924\u093e \u0925\u093e\u0964 \u0915\u093c\u093e\u0928\u0942\u0928",
                "\u0645\u06cc\u0631\u06d2 \u067e\u0627\u0633 \u06a9\u0646\u062c\u06cc \u062a\u06be\u06cc\u06d4",
                "\u0b85\u0ba4\u0bc1 \u0b95\u0bbe\u0bb2\u0bbf",
                "\u0915\u094d\u200d\u0937 \u2014 \u201cnot so\u201d \u2026",
                "Cafe\u0301 and caf\u00e9  with two spaces, a # and a tail ",
                "It cost \u20b9500 \ud83d\udd11",
            )
        for (words in sentences) {
            val room = room(FormRoom.FORM.replace("I knew the box was empty.", words))
            assertEquals("", room.faults(), words)
            assertEquals(
                words,
                room.forms.values
                    .single()
                    .clauses
                    .last()
                    .text,
            )
        }
    }

    @Test
    fun aMistakeIsNamedAtItsLineWithTheWayOut() {
        for ((right, mistake, words) in WRONG) check(FormRoom.FORM, right, mistake, words)
        for ((right, mistake, words) in WRONG_REPLY) check(FormRoom.REPLY, right, mistake, words)
    }

    private fun check(
        form: String,
        right: String,
        mistake: String,
        words: String,
    ) {
        assertContains(form, right)
        val room = room(form.replace(right, mistake))
        val line =
            (FormRoom.answers() + form.replace(right, mistake))
                .lines()
                .indexOfFirst {
                    mistake.lines().last() in
                        it
                }.inc()
        val problem = room.problems.firstOrNull { words in it.message }
        assertEquals(line, assertNotNull(problem, "$mistake: ${room.faults()}").ref?.line, mistake)
    }

    /** Who gives nobody a sentence to write hears of that, and of nothing that only follows from it. */
    @Test
    fun aRuleCanOnlyAskForWhatCanStillBeWritten() {
        val slip = room(FormRoom.FORM.replace("needs = \"day\"", "needs = \"dya\"")).problems.single()
        assertContains(slip.message, "Did you mean \"day\"?")
        val taken = FormRoom.FORM.replace("says = [\"knew\"]", "says = [\"knew\"], retired = true")
        assertContains(
            room(taken.replace("needs = \"day\"", "bars = \"knew\"")).faults(),
            "No sentence of this form says \"knew\"",
        )
    }

    @Test
    fun aFormThatNobodyCouldOverlookIsRefusedAtTheRowTooMany() {
        val words = rows(TWELVE.inc()) { "text = \"Word$it\"" }
        val places = rows(TWELVE.inc()) { "text = \"Line $it.\"" }
        val slot = rows(SIX.inc()) { "slot = \"day\", text = \"Day $it.\"" }
        for ((form, row) in listOf(
            form(FormRoom.REPLY, words) to TWELVE,
            form(FormRoom.FORM, places) to TWELVE,
            form(FormRoom.FORM, slot) to SIX,
        )) {
            val room = room(form)
            val line = (FormRoom.answers() + form).lines().indexOfFirst { "\"c$row\"" in it }.inc()
            assertEquals(
                line,
                room.problems
                    .single { "not more" in it.message }
                    .ref
                    ?.line,
                room.faults(),
            )
        }
        assertEquals(false, "not more" in room(form(FormRoom.REPLY, words.dropLast(ONE))).faults())
        val gone = slot.map { it.replace("text = \"Day 0.\"", "text = \"Day 0.\", retired = true") }
        assertEquals(false, "not more" in room(form(FormRoom.FORM, gone)).faults(), "a retired sentence takes no room")
    }

    /** A quotation names the paper alone, so an evening has one of each name. */
    @Test
    fun twoPapersOfOneEveningHaveTwoNames() {
        val answers =
            FormRoom.answers() + "[[choice]]\nat = \"Is that all?\"\n" +
                "[[choice.option]]\nat = \"Yes\"\ntargets = ['clauses()']\n"
        val again =
            FormRoom.FORM
                .replace("statements.first", "statements.second")
                .replace(FormRoom.QUESTION, "Is that all?")
        val problem = room(FormRoom.FORM + "\n" + again, answers).problems.single()
        assertContains(problem.message, "Another paper of this evening is called \"first\" too")
        val second = (answers + FormRoom.FORM + "\n" + again).lines().indexOfLast { FormRoom.PAPER in it }
        assertEquals(second.inc(), problem.ref?.line, "the second one is told")
        val named = room(FormRoom.FORM + "\n" + again.replace("id = \"first\"", "id = \"second\""), answers)
        assertEquals("", named.faults())
        assertEquals(setOf("first", "second"), named.forms.keys)
    }

    private fun rows(
        count: Int,
        row: (Int) -> String,
    ) = List(count) { "  { id = \"c$it\", ${row(it)} }," }

    private fun form(
        form: String,
        rows: List<String>,
    ) = form.substringBefore("clauses = [").replace(Regex("rules = .*\n"), "") +
        "clauses = [\n${rows.joinToString("\n")}\n]"

    @Test
    fun oneQuestionHasOneFormThatItOpens() {
        val twice = FormRoom.FORM + "\n" + FormRoom.FORM.replace("statements.first", "statements.second")
        assertContains(room(twice).faults(), "Another form lies in front of this question")
        val other =
            FormRoom
                .answers()
                .replace(
                    "resolve =",
                    "tool = \"exhibit\"\npresent = \"tool\"\nresolve =",
                ).replace(Regex("targets.*"), "")
        assertContains(room(answers = other).faults(), "This question does not open the form")
        assertContains(room(answers = "").faults(), "This question does not open the form")
        val typed = FormRoom.answers().replace("resolve =", "tool = \"words\"\npresent = \"tool\"\nresolve =")
        assertContains(room(answers = typed).faults(), "This question does not open the form")
        val listed = FormRoom.answers().replace("resolve =", "present = \"card\"\nresolve =")
        assertContains(room(answers = listed).faults(), "This question does not open the form")
        val elsewhere = FormRoom.FORM.replace("\"${FormRoom.QUESTION}\"", "'event(\"Kit: \"Sit\")'")
        assertContains(room(elsewhere).faults(), "Lay a form in front of it")
        assertContains(room(elsewhere, answers = "").faults(), "at is the start of a question")
        val bare = FormRoom.answers().replace("resolve =", "tool = \"statement\"\npresent = \"tool\"\nresolve =")
        assertContains(room(form = "", answers = bare).faults(), "Lay a form in front of it")
    }

    private companion object {
        const val FIRST = 1
        const val DAY = "slot = \"day\", text = \"On Monday"
        const val ONE = 1
        const val PAIR = 2
        const val SIX = 6
        const val TWELVE = 12
        val WRONG =
            listOf(
                Triple("at = \"Write it", "at = \"Read it", "Anchor not found"),
                Triple("kind = \"statement\"", "kind = \"letter\"", "one of statement, reply"),
                Triple("by = \"ash\"", "by = \"ush\"", "This title has no 'ush'. Did you mean 'ash'"),
                Triple("\"monday\", $DAY", "\"tuesday\", $DAY", "Two rows of clauses have the same id"),
                Triple("id = \"knew\"", "id = \"I knew\"", "\"I knew\" is no name"),
                Triple("says = [\"knew\"]", "says = [\"~knew\"]", "\"~knew\" is no name"),
                Triple(
                    "needs = \"day\"",
                    "needs = \"dya\"",
                    "No sentence of this form says \"dya\". Did you mean \"day\"?",
                ),
                Triple("needs = \"day\"", "bars = \"tuesday\"", "Give the sentence of that name says = [\"tuesday\"]"),
                Triple("\"day\", why = \"Which day was it?\"", "\"day\"", "Missing 'why'"),
                Triple("why = \"Which day was it?\"", "why = \" \"", "why is the sentence he reads"),
                Triple("needs = \"day\"", "needs = \"day\", bars = \"early\"", "needs, bars or apart, one of them"),
                Triple("needs = \"day\"", "apart = [\"day\"]", "apart names two different tags"),
                Triple("needs = \"day\"", "apart = [\"day\", \"day\"]", "apart names two different tags"),
                Triple("needs = \"day\"", "apart = [\"early\", \"kenw\"]", "says \"kenw\". Did you mean \"knew\"?"),
                Triple(
                    "needs = \"day\"",
                    "apart = [\"day\", \"early\"]",
                    "\"monday\" says both, so nobody could ever sign it",
                ),
                Triple("pen = true", "pen = true\nwords = 2", "words is for a reply"),
            )
        val WRONG_REPLY =
            listOf(
                Triple("text = \"Nell\"", "text = \"Nell did\"", "Make two rows of it"),
                Triple("text = \"Nell\"", "text = \"Nell\u00a0did\"", "Make two rows of it"),
                Triple("words = 2", "words = 2\npen = true", "A word taken back leaves no trace"),
                Triple("words = 2", FormRoom.PAPER, "becomes no paper"),
                Triple("kind = \"reply\"\nwords = 2", "kind = \"statement\"", "A statement becomes a paper"),
            )
    }
}
