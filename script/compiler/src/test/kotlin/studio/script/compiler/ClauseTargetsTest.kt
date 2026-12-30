package studio.script.compiler

import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import studio.kernel.AssetId
import studio.kernel.ContactId
import studio.kernel.Outcome
import studio.kernel.ProblemCode
import studio.kernel.SeasonId
import studio.kernel.SourceRef
import studio.script.compiler.bind.ClauseTargets
import studio.script.compiler.bind.OptionBinding
import studio.script.model.ir.ClauseTarget
import studio.script.model.ir.Target
import studio.script.model.story.Clause
import studio.script.model.story.ClauseRule
import studio.script.model.story.Statement
import studio.script.model.story.StoryLine
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** `targets = ["clauses(needs(knew), bars(monday), most(3))"]`: which page gets which answer. */
internal class ClauseTargetsTest {
    @get:Rule
    val temp = TemporaryFolder()

    private val ref = SourceRef("e1.bind.toml", LINE)
    private val form =
        Statement(
            at = StoryLine(SeasonId("s1"), LINE, LINE),
            kind = Statement.Kind.STATEMENT,
            clauses =
                listOf(
                    Clause("tuesday", "On Tuesday I had the key.", "day", listOf("day")),
                    Clause("monday", "On Monday I had the key.", "day", listOf("day", "early")),
                    Clause("opened", "I opened the box."),
                    Clause("knew", "I knew it was empty.", says = listOf("knew")),
                ),
            rules = listOf(ClauseRule("Which day was it?", needs = "day")),
            paper = Statement.Paper(AssetId("first"), "Statement", ContactId("ash")),
            pen = true,
        )
    private val reply =
        Statement(form.at, Statement.Kind.REPLY, listOf("not", "me", "nell").map { Clause(it, it) }, words = PAIR)

    private fun read(
        vararg written: String,
        form: Statement = this.form,
    ): Outcome<Map<Int, List<Target>>> =
        ClauseTargets(form, ref).resolve(
            written.withIndex().associate { (option, raw) -> option to OptionBinding(false, null, listOf(raw)) },
        )

    private fun targets(
        vararg written: String,
        form: Statement = this.form,
    ): List<ClauseTarget> {
        val read = read(*written, form = form)
        val found = assertNotNull(read.getOrNull(), "${read.problemsOrEmpty()}")
        return found.toSortedMap().values.map { it.single() as ClauseTarget }
    }

    private fun refusal(
        vararg written: String,
        form: Statement = this.form,
    ): String {
        val problem = read(*written, form = form).problemsOrEmpty().single()
        assertEquals(ref to ProblemCode.BIND_CLAUSE_INVALID, problem.ref to problem.code)
        return problem.message
    }

    @Test
    fun everyFormTakesThePagesItNamesAndNoOthers() {
        for ((raw, pages) in FORMS) {
            val target = targets(raw).single()
            val (taken, refused) = pages
            for (page in taken) assertTrue(target.allows(page.split(" ")), "$raw should take $page")
            for (page in refused) assertTrue(!target.allows(page.split(" ")), "$raw should not take $page")
        }
    }

    /** Somebody may have signed it before the sentence was taken out, and his page has to meet the same answer again. */
    @Test
    fun aTagStandsForItsRetiredSentencesToo() {
        val later = form.copy(clauses = form.clauses.map { if (it.id == "monday") it.copy(retired = true) else it })
        assertEquals(
            targets("clauses(needs(day))").single().terms,
            targets("clauses(needs(day))", form = later).single().terms,
        )
        assertContains(refusal("clauses(needs(early))", form = later), "no page has all of this")
    }

    @Test
    fun theExampleIsTheShortestPageThatGetsThisAnswerAndNotAnEarlierOne() {
        fun examples(vararg written: String) = targets(*written).map { it.picked.joinToString(" ") }
        assertEquals(listOf("tuesday"), examples("clauses()"))
        assertEquals(listOf("tuesday knew", "tuesday"), examples("clauses(needs(knew))", "clauses()"))
        assertEquals(listOf("tuesday", "tuesday knew"), examples("clauses(bars(knew))", "clauses(needs(tuesday))"))
        assertEquals(listOf("tuesday ~knew", "tuesday"), examples("clauses(needs(~knew))", "clauses()"))
        assertEquals(listOf("monday", "tuesday"), examples("clauses(needs(early))", "clauses()"))
        assertEquals(
            listOf("tuesday knew", "tuesday knew"),
            examples("clauses(needs(knew))", "clauses(needs(knew))"),
            "his second answer",
        )
        assertEquals(listOf("tuesday opened knew"), examples("clauses(knew, opened, tuesday)"))
    }

    /** Which answer comes first is the order of the story, however the rows of the binding stand. */
    @Test
    fun theAnswersAreTriedInTheOrderOfTheStory() {
        val rows = listOf(ONE to "clauses()", NONE to "clauses(needs(tuesday))")
        val read =
            ClauseTargets(form, ref).resolve(
                rows.associate { (option, raw) ->
                    option to
                        OptionBinding(false, null, listOf(raw))
                },
            )
        val pages =
            assertNotNull(read.getOrNull()).mapValues { (_, targets) ->
                (targets.single() as ClauseTarget).picked
            }
        assertEquals(mapOf(NONE to listOf("tuesday"), ONE to listOf("monday")), pages)
    }

    @Test
    fun theExampleOfAReplyReadsAsTheWriterPutIt() {
        val said = targets("clauses(nell, not)", "clauses(needs(me))", form = reply).map { it.picked }
        assertEquals(listOf(listOf("nell", "not"), listOf("me")), said)
        assertTrue(
            targets("clauses(nell, not)", form = reply).single().allows(listOf("not", "nell")),
            "he may put them otherwise",
        )
    }

    @Test
    fun aNameHasToMeanOneThing() {
        val both =
            form.copy(
                clauses =
                    form.clauses.map {
                        if (it.id ==
                            "opened"
                        ) {
                            it.copy(says = listOf("tuesday"))
                        } else {
                            it
                        }
                    },
            )
        assertContains(
            refusal("clauses(needs(tuesday))", form = both),
            "tuesday is a sentence and also what opened say",
        )
        assertContains(refusal("clauses(bars(open))"), "called open and none says it. Did you mean opened?")
        assertContains(refusal("clauses(needs(~knew))", form = form.copy(pen = false)), "Write pen = true")
    }

    @Test
    fun aMistakeShowsHowItIsWritten() {
        for (raw in listOf(
            "pin(P01)",
            "clauses(least(many))",
            "clauses(has(knew))",
            "clauses(knew, most(2))",
            "clauses(needs(day)",
        )) {
            assertContains(refusal(raw), "clauses(needs(came, called), bars(~alone), most(3))")
        }
    }

    @Test
    fun anAnswerThatNoPageCanGetIsShownWithWhatKeepsItAway() {
        assertEquals(
            "clauses(opened): the form itself refuses every such page with \"Which day was it?\", this one too:\n    I opened the box.",
            refusal("clauses(opened)"),
        )
        assertContains(refusal("clauses(tuesday, monday)"), "Sentences of one slot shut each other out")
    }

    @Test
    fun theOptionsOfAQuestionTakeThem() {
        val room = FormRoom.of(temp.newFolder().toPath())
        assertEquals("", room.faults())
        val examples = room.writing.options.map { (it.targets.single() as ClauseTarget).picked }
        assertEquals(listOf(listOf("tuesday"), listOf("tuesday", "knew")), examples)
        val wrong = FormRoom.of(temp.newFolder().toPath(), answers = FormRoom.answers(letter = "clauses(needs(dya))"))
        assertContains(wrong.faults(), "Did you mean day?")
    }

    /** A form that cannot be read is told about once, at the row that is wrong. */
    @Test
    fun aBrokenFormIsNotBlamedOnItsAnswers() {
        val room = FormRoom.of(temp.newFolder().toPath(), FormRoom.FORM.replace("why =", "wyh ="))
        assertEquals(emptyList(), room.problems.filter { "wyh" !in it.message && "'why'" !in it.message })
    }

    private companion object {
        const val NONE = 0
        const val ONE = 1
        const val LINE = 1
        const val PAIR = 2
        val FORMS =
            mapOf(
                "clauses(needs(knew))" to (listOf("tuesday knew", "knew") to listOf("tuesday", "tuesday ~knew")),
                "clauses(needs(day))" to (listOf("tuesday", "monday knew") to listOf("knew", "~monday knew")),
                "clauses(needs(opened, knew))" to (listOf("opened", "tuesday knew") to listOf("tuesday")),
                "clauses(needs(opened), needs(knew))" to (listOf("opened knew") to listOf("opened", "knew")),
                "clauses(needs(~knew))" to (listOf("~knew tuesday", "~knew knew") to listOf("knew tuesday")),
                "clauses(bars(early), needs(day))" to (listOf("tuesday") to listOf("monday", "knew")),
                "clauses(most(1))" to (listOf("tuesday", "tuesday ~knew") to listOf("tuesday knew")),
                "clauses(least(2), most(2))" to (listOf("tuesday knew") to listOf("tuesday", "tuesday opened knew")),
                "clauses(most(2), least(2))" to (listOf("tuesday knew") to listOf("tuesday", "tuesday opened knew")),
                "clauses(tuesday, ~knew)" to (listOf("tuesday ~knew") to listOf("tuesday", "tuesday opened ~knew")),
                "clauses()" to (listOf("tuesday", "opened ~knew") to emptyList()),
                "clauses(tuesday, knew)" to
                    (listOf("tuesday knew", "knew tuesday") to listOf("tuesday", "tuesday opened knew")),
            )
    }
}
