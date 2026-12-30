package studio.script.compiler

import org.junit.Rule
import org.junit.rules.TemporaryFolder
import studio.kernel.AssetId
import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.SeasonId
import studio.kernel.Severity
import studio.script.model.story.Quote
import studio.script.model.story.QuoteTable
import studio.script.model.story.StoryLine
import studio.testkit.Fixtures
import kotlin.io.path.createDirectories
import kotlin.io.path.writeText
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull

/** A sentence of the first evening is read out on the second. What the writer hears before anybody plays it. */
internal class QuoteBindingTest {
    @get:Rule
    val temp = TemporaryFolder()

    /** Two evenings. On the first he signs, on the second somebody reads. */
    @Suppress("LongParameterList") // The files of two evenings.
    private fun season(
        first: String = DESK,
        form: String = FormRoom.answers() + FormRoom.FORM,
        second: String = LATER,
        quotes: String = QUOTE,
        ledger: String = "",
        third: Pair<String, String>? = null,
    ): Room {
        val folder = temp.newFolder().toPath()
        if (ledger.isNotEmpty()) {
            folder
                .resolve("book")
                .createDirectories()
                .resolve("ledger.toml")
                .writeText(ledger)
        }
        return Room.of(folder, first, form, *listOfNotNull(second to quotes, third).toTypedArray())
    }

    private fun Problem.isError(words: String) {
        assertContains(message, words)
        assertEquals(Severity.ERROR to ProblemCode.BIND_CLAUSE_INVALID, severity to code)
    }

    private fun Problem.isWarning(
        code: ProblemCode,
        vararg words: String,
    ) {
        for (some in words) assertContains(message, some)
        assertEquals(Severity.WARNING to code, severity to this.code)
        assertEquals(QUOTE.lines().indexOfFirst { it.startsWith("at =") }.inc(), ref?.line)
    }

    @Test
    fun theRowNamesTheLineThePaperAndTheTag() {
        val room = season(quotes = QUOTE.replace("knew", "day"))
        assertEquals("", room.faults())
        val at = StoryLine(SeasonId("s1"), SECOND, room.pc("Page one."))
        assertEquals(mapOf("page-one" to Quote(at, AssetId("first"), "day")), QuoteTable.TABLE.of(room.pack))
        val plain = season(quotes = "").pack.withHashes().header
        assertEquals(
            plain.structureHash,
            room.pack
                .withHashes()
                .header.structureHash,
            "only the picture changes",
        )
    }

    @Test
    fun theExampleOfThePageForWritersCompiles() {
        val example = Fixtures.read("docs/bindings/quotes.md").substringAfter("```toml\n").substringBefore("```")
        val chat =
            behind(
                "KNEW",
            ).replace("* Kit: \"Page one.\"", "@ Kit\n10:02 Kit: Page one.").replace("? And", "@ Kit\n? And")
        val room = season(form = KNOWN + FormRoom.FORM, first = FLAGGED, second = chat, quotes = example)
        assertEquals("", room.faults())
        assertEquals(setOf("page-one"), QuoteTable.TABLE.of(room.pack)?.keys)
    }

    @Test
    fun aPaperOfALaterEveningIsRefused() {
        val nobody = "= EP 1 | One | 28 Feb 2028 | Nobody has signed, and it is read out all the same.\n$LINES"
        val folder = temp.newFolder().toPath()
        val later = DESK.replace("EP 1", "EP 2")
        Room.of(folder, nobody, QUOTE, later to FormRoom.answers() + FormRoom.FORM)
        val problem = Room(folder, FIRST).problems.single()
        problem.isError("He signs this paper later, e2 line 4")
        assertEquals("e1.bind.toml" to THIRD, problem.ref?.run { file to line })
        val question = "* 09:58 · You are at Room One · two chairs"
        val early = DESK.replace(question, "$question\n* Kit: \"Page one.\"")
        val same = Room.of(temp.newFolder().toPath(), early, QUOTE + FormRoom.answers() + FormRoom.FORM)
        same.problems.single().isError("He signs this paper later, e1 line 5")
    }

    @Test
    fun whatIsNotThereIsNamedWithTheNearestThing() {
        season(quotes = QUOTE.replace("\"first\"", "\"frist\"")).problems.single().isError("Did you mean \"first\"?")
        season(quotes = QUOTE.replace("\"knew\"", "\"kenw\"")).problems.single().isError("Did you mean \"knew\"?")
        season(
            quotes = QUOTE.replace("first", "closing"),
            first = SpeechBindingTest.STORY,
            form = SpeechBindingTest.BINDING,
        ).problems
            .single()
            .isError("\"closing\" is a speech. Quote a statement")
        season(form = "").problems.single().isError("There is no paper at all: it stands in a [statements.<id>]")
        val named = season(quotes = QUOTE.replace("\"knew\"", "\"tuesday\"")).problems.single()
        named.isError("Give the sentence of that name says = [\"tuesday\"]")
        val asked = season(quotes = QUOTE.replace("'event(\"Kit: \"Page one\")'", "\"And now?\"")).problems.single()
        asked.isError("Nobody says this")
        val twice = season(quotes = QUOTE + QUOTE.replace("page-one", "page-two")).problems
        assertEquals(ONE, twice.count { "Another quotation stands under this line already" in it.message })
        assertContains(season(quotes = QUOTE.replace("Page one", "Page two")).faults(), "Anchor not found")
    }

    @Test
    fun aPaperIsFoundByItsNameAlone() {
        val again = DESK.replace("EP 1", "EP 2").replace("? Is that all?", "* Kit: \"Page one.\"\n? Is that all?")
        val form = FormRoom.answers() + FormRoom.FORM
        season(
            second = again,
            quotes = QUOTE + form,
        ).problems.single().isError("2 papers of this season are called \"first\"")
        val own = form.replace("id = \"first\"", "id = \"second\"")
        assertEquals("", season(second = again, quotes = QUOTE.replace("knew", "day") + own).faults())
    }

    /** `clauses()` takes what is left, and the letter takes the pages without it. Only one of them has it. */
    @Test
    fun aRoadWithoutTheSentenceIsNamed() {
        val open = FormRoom.answers(letter = "clauses(bars(knew))").replace("\"retry\"", "\"commit\"")
        val room = season(form = open + FormRoom.FORM)
        val says =
            arrayOf(
                "Not on every road",
                "e1 line 4 > A letter. There \"A letter\" takes this page:\n    On Tuesday I had the key.\nPut the line under",
            )
        room.problems.single().isWarning(ProblemCode.BIND_CLAUSE_INVALID, *says)
        // Kit pushes every such page back, once. Whoever hands in the same page again has signed it.
        val again = "There \"You sign\" takes this page:\n    On Tuesday I had the key.\n"
        season().problems.single().isWarning(ProblemCode.BIND_CLAUSE_INVALID, again)
        val any = FormRoom.answers("clauses(needs(early))", "clauses()") + FormRoom.FORM
        season(form = any).problems.single().isWarning(ProblemCode.BIND_CLAUSE_INVALID, "There \"You sign\" takes")
    }

    @Test
    fun aLineBehindTheRightConditionIsNeverAlone() {
        val form = KNOWN + FormRoom.FORM
        assertEquals("", season(first = FLAGGED, form = form, second = behind("KNEW")).faults())
        val wrong = season(first = FLAGGED, form = form, second = behind("-KNEW")).problems.single()
        wrong.isWarning(
            ProblemCode.BIND_CLAUSE_INVALID,
            "On no road does his paper say \"knew\"",
            "e1 line 4 > You sign",
        )
    }

    /** What he struck is read out too, as struck. That is a sentence and no gap. */
    @Test
    fun aStruckSentenceIsReadOutToo() {
        val first = DESK.replace("You sign => Kit nods.", "You sign => Kit nods. {WROTE}")
        val neither = FormRoom.answers("clauses(bars(knew, ~knew))").replace("\"retry\"", "\"commit\"") + FormRoom.FORM
        assertEquals("", season(first = first, form = neither, second = behind("WROTE")).faults())
        val asked = neither.replace("bars(knew, ~knew)", "needs(~knew)")
        val gap = season(first = first, form = asked, second = behind("WROTE")).problems.single()
        gap.isWarning(ProblemCode.BIND_CLAUSE_INVALID, "e1 line 4 > You sign")
    }

    /** The form lies in a branch, for whoever did a thing or for whoever did not. */
    @Test
    fun aRoadOnWhichHeNeverSignsIsNamedWithItsBranch() {
        for ((branch, never) in listOf("SAT" to "No", "-SAT" to "Yes")) {
            val asks =
                "* Kit: \"Sit down, please.\"\n? Do you sit down?\n- [ok] Yes => Kit nods. {SAT}\n" +
                    "- [ok] No => Kit nods.\n% IF $branch | The desk"
            val desk = DESK.replace("* Kit: \"Sit down, please.\"", asks)
            val problem = season(first = desk.replace("? Is that all?", "% END\n? Is that all?")).problems.single()
            problem.isWarning(
                ProblemCode.BIND_CLAUSE_INVALID,
                "e1 line 4 > $never",
                "never signs, for the form lies under IF $branch",
            )
        }
    }

    /** Two ways past the form, one with a question more. He reads the one that he can walk faster. */
    @Test
    fun theExampleIsTheShortestRoad() {
        val asks =
            """
            * Kit: "Sit down, please."
            ? Do you sit down?
            - [ok] Yes => Kit nods. {SAT}
            - [ok] No => Kit nods.
            % IF SAT | He stays
            ? Shall we begin?
            - [ok] Yes => Kit writes. {BEGUN}
            - [ok] No => Kit waits.
            % END
            % IF BEGUN | The desk
            """.trimIndent()
        val desk = DESK.replace("* Kit: \"Sit down, please.\"", asks).replace("? Is that all?", "% END\n? Is that all?")
        val said = season(first = desk).problems.single()
        said.isWarning(ProblemCode.BIND_CLAUSE_INVALID, "e1 line 4 > No", "under IF BEGUN")
        assertFalse("Shall we" in said.message || "line 4 > Yes" in said.message, said.message)
    }

    /** Nobody can follow so many roads. The writer hears that, for he would take a silence for a yes. */
    @Test
    fun whereNobodyCanTellTheWriterIsToldSo() {
        val asks =
            (ONE..MANY).joinToString(
                "",
            ) { "? Is it $it?\n- [ok] Yes => Kit nods. {F$it}\n- [ok] No => Kit writes.\n" }
        val all = (ONE..MANY).joinToString("+") { "F$it" }
        val problems = season(second = behind(all).replace("% IF", "$asks% IF")).problems
        problems
            .single { it.code == ProblemCode.BIND_CLAUSE_INVALID }
            .isWarning(
                ProblemCode.BIND_CLAUSE_INVALID,
                "Too many roads lead here",
                "See that this line makes sense alone",
            )
    }

    @Test
    fun whoeverReadsItOutHasSeenIt() {
        val nell = LATER.replace("Kit: \"Page one.\"", "Nell: \"Page one.\"")
        val quotes = QUOTE.replace("Kit", "Nell").replace("knew", "day")
        val room = season(second = nell, quotes = quotes)
        room.problems.single().isWarning(
            ProblemCode.STORY_WATCHER_QUOTE,
            "nell reads out \"first\" and cannot have seen it",
        )
        val there = DESK.replace("two chairs", "Kit, Nell")
        assertEquals("", season(first = there, second = nell, quotes = quotes).faults(), "she sat beside him")
        val shown = nell.replace("* Nell:", "* Kit: \"Read this, Nell.\"\n* Nell:")
        assertEquals(
            ONE,
            season(second = shown, quotes = quotes).problems.size,
            "the studio cannot know what he hands her",
        )
        val ledger = "[[fact]]\nid = \"first\"\nis = \"his statement\"\ntold = ['e2 event(\"Kit: \"Read this\")']\n"
        assertEquals("", season(second = shown, quotes = quotes, ledger = ledger).faults())
    }

    @Test
    fun theRoadOnWhichSheWasNotThereIsNamed() {
        val first = DESK.replace("You sign => Kit nods.", "You sign => Nell leans over it. {NEAR}")
        val form = FormRoom.answers("clauses(needs(early))").replace("\"retry\"", "\"commit\"") + FormRoom.FORM
        val quotes = QUOTE.replace("Kit", "Nell").replace("knew", "day")
        val nell = behind("NEAR").replace("Kit: \"Page one", "Nell: \"Page one")
        assertEquals("", season(first = first, form = form, second = nell, quotes = quotes).faults())
        val open =
            behind(
                "NEAR",
            ).replace("% IF NEAR | He knew\n", "").replace("% END\n", "* If only she had been there.\n")
        val said = open.replace("Kit: \"Page one", "Nell: \"Page one")
        val problems = season(first = first, form = form, second = said, quotes = quotes).problems
        val seen = problems.single { it.code == ProblemCode.STORY_WATCHER_QUOTE }
        assertContains(seen.message, "nell reads out \"first\" and cannot have seen it IF -NEAR")
    }

    private companion object {
        const val ONE = 1
        const val FIRST = 1
        const val SECOND = 2
        const val THIRD = 3
        const val MANY = 49
        val QUOTE = "[quotes.page-one]\nat = 'event(\"Kit: \"Page one\")'\npaper = \"first\"\nsays = \"knew\"\n"
        const val LINES =
            "* 09:58 · You are at Room One · Kit\n* Kit: \"Page one.\"\n? And now?\n- [ok] Nothing => Kit nods.\n" +
                "! 10:09 · Chats · One new message."
        const val LATER = "= EP 2 | Two | 1 Mar 2028 | Somebody reads out what he wrote on the first day.\n$LINES"

        /** Room One, and nobody but Kit in it. */
        val DESK = FormRoom.STORY.replace("two chairs\n@ Nell\n10:02 Nell: I closed at noon.", "two chairs")

        /** Two answers that both take the page, and only one of them has the sentence. */
        val KNOWN = FormRoom.answers("clauses(needs(knew))", "clauses()").replace("\"retry\"", "\"commit\"")
        val FLAGGED = DESK.replace("\"And what did you know?\"", "\"And what did you know?\" {KNEW}")

        fun behind(flag: String) =
            LATER.replace("* Kit:", "% IF $flag | He knew\n* Kit:").replace("? And now", "% END\n? And now")
    }
}
