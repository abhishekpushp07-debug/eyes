package studio.script.compiler

import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import studio.kernel.AssetId
import studio.kernel.ContactId
import studio.kernel.SeasonId
import studio.script.compiler.check.Compositions
import studio.script.compiler.check.PageRules
import studio.script.model.ir.ClauseTarget
import studio.script.model.ir.ClauseTerms
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.story.Clause
import studio.script.model.story.ClauseRule
import studio.script.model.story.Statement
import studio.script.model.story.StoryLine
import java.util.concurrent.TimeUnit
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Every page somebody could sign, held against every answer, before anybody signs one. */
internal class ClauseCheckTest {
    @get:Rule
    val temp = TemporaryFolder()

    /** A form with so many sentences in each place. */
    private fun form(
        vararg places: Int,
        kind: Statement.Kind = Statement.Kind.STATEMENT,
    ) = Statement(
        StoryLine(SeasonId("s1"), ONE, ONE),
        kind,
        places.flatMapIndexed { place, size -> List(size) { Clause("p$place-$it", "Line $place.$it.", "p$place") } },
        paper = Statement.Paper(AssetId("first"), "Statement", ContactId("ash")),
        pen = true,
    )

    private fun Compositions.counted(): Int {
        val pages = pages
        assertEquals(pages.size, pages.map { it.toSet() }.toSet().size, "one page twice")
        assertEquals(count.toInt(), pages.size)
        return pages.size
    }

    @Test
    fun thePagesOfAFormAreCountedAndEachIsBuiltOnce() {
        assertEquals(TWENTY_THREE, Compositions(form(THREE, TWO, ONE)).counted())
        val words = IntArray(TWELVE) { ONE }
        assertEquals(ALL_WORDS, Compositions(form(*words, kind = Statement.Kind.REPLY)).counted())
        // Two sentences or none, and beside them the line that is asked about: struck, standing, both or neither.
        val asked = Compositions(form(TWO, ONE), listOf("~p1-0", "~p0-9", "p0-0"))
        assertEquals(TEN, asked.counted())
        assertTrue(listOf("p0-0", "~p1-0", "p1-0") in asked.pages)
        assertEquals(FIVE, Compositions(form(TWO, ONE).copy(pen = false), listOf("~p1-0")).counted(), "nobody strikes with a pencil")
        val retired = form(TWO, ONE).run { copy(clauses = clauses.dropLast(ONE) + clauses.last().copy(retired = true)) }
        assertEquals(TWO, Compositions(retired).counted())
    }

    private fun faults(form: Statement): List<String> {
        val anything = ClauseTarget(listOf(form.clauses.first().id), ClauseTerms())
        return PageRules(form, question(anything), null, ::problem).check().map { it.message }
    }

    /** 4,096 are tried one by one. Of 4,097 he hears how many there are and reads the shortest that can be signed. */
    @Test
    fun moreThanAnybodyCanTryAreRefusedBeforeOneIsBuilt() {
        assertEquals(MOST, Compositions(form(MOST)).counted())
        assertEquals(emptyList(), faults(form(MOST)))
        val tagged = form(MOST.inc()).run { copy(clauses = clauses.map { if (it.id == "p0-1") it.copy(says = listOf("day")) else it }) }
        assertEquals(
            "He could write 4097 different pages on this form, and 4096 are the limit. Most of them come from \"p0\" (4098). " +
                "The shortest is:\n    Line 0.1.",
            faults(tagged.copy(rules = listOf(ClauseRule("Which day was it?", needs = "day")))).single(),
        )
        val struck = IntArray(TWELVE) { SIX }.let(::form)
        assertContains(faults(struck.copy(pen = false)).single(), "13841287200 different pages")
        // Every line struck in every way is no page he would call short, and the one he can sign is not lost among them.
        val late = struck.run { copy(clauses = clauses.map { if (it.id in listOf("p10-5", "p11-5")) it.copy(says = listOf(it.id)) else it }) }
        val both = late.copy(rules = listOf("p10-5", "p11-5").map { ClauseRule("Both of them.", needs = it) })
        val fault = assertNotNull(Compositions(both, both.clauses.map { "~" + it.id }).fault)
        assertContains(fault, "The shortest is:\n    Line 10.5.\n    Line 11.5.")
        val huge = Compositions(form(ONE, SIX, TWO, *IntArray(NINE) { SIX }), listOf("~p2-0"))
        assertContains(assertNotNull(huge.fault), "Most of them come from \"p1\" (7), \"p3\" (7), \"p4\" (7)")
    }

    private fun room(
        letter: String,
        signed: String,
        edit: (String) -> String = { it },
    ) = FormRoom.of(temp.newFolder().toPath(), answers = edit(FormRoom.answers(letter, signed)))

    @Test
    fun aPageThatNobodyAnswersIsShownAsHeWouldReadIt() {
        val room = room("clauses(needs(knew))", "clauses(tuesday)")
        val problem = room.problems.single()
        assertEquals(
            "He can sign this and nobody answers him:\n    On Monday I had the key.\n1 of the 4 pages of this form are like it. " +
                "Say at an answer what it needs, or give the last one \"clauses()\", which takes whatever is left",
            problem.message,
        )
        assertEquals("e1.bind.toml" to ONE, problem.ref?.run { file to line })
        val struck = room("clauses(bars(~knew))", "clauses(needs(monday))")
        assertContains(struck.faults(), "    On Tuesday I had the key.\n    I knew the box was empty. (struck out)\n")
    }

    /** Nothing fits it better than the page a person finds who tries all of them by hand. */
    @Test
    fun theShortestPageIsTheOneAPersonFinds() {
        val form = form(TWO, ONE, TWO).copy(pen = false)
        val ids = form.clauses.map { it.id }
        val sets = ids.fold(listOf(emptyList<String>())) { sets, id -> sets + sets.map { it + id } }.filter { it.isNotEmpty() }
        val byHand = sets.filter { set -> set.map { it.substringBefore('-') }.run { size == distinct().size } }
        val terms =
            listOf(
                ClauseTerms(bars = listOf("p1-0")),
                ClauseTerms(needs = listOf(listOf("p0-0", "p2-1"))),
                ClauseTerms(least = THREE),
                ClauseTerms(most = ONE),
            )
        for (one in terms) {
            val target = ClauseTarget(byHand.first(one::allows), one)
            val open = byHand.filterNot(one::allows).groupBy { it.size }.toSortedMap().values.first()
            val message = PageRules(form, question(target), null, ::problem).check().single().message
            val shown = message.lines().filter { it.startsWith("    ") }.map { it.trim() }
            val lines = open.map { page -> form.clauses.filter { it.id in page }.map { it.text } }
            assertTrue(shown in lines, "$one: $shown is none of $lines")
        }
    }

    private fun problem(text: String) = studio.script.compiler.bind.invalid(studio.kernel.SourceRef("e1", ONE), text)

    private fun question(vararg targets: ClauseTarget) =
        InteractionDef(
            Presentation.TOOL,
            "statement",
            Resolution.COMMIT,
            "Write it down.",
            null,
            targets.map { OptionDef("Taken", targets = listOf(it)) },
        )

    @Test
    fun anAnswerThatNobodyEverGetsIsNamedWithTheOneThatTakesItsPages() {
        val again = room("clauses()", "clauses(needs(knew))")
        assertEquals("", again.faults(), "he pushes it back once and signs it the second time")
        val once = room("clauses()", "clauses(needs(knew))") { it.replace("retry", "commit") }
        assertEquals(
            "\"You sign\": nobody ever gets this answer. Whoever signs this hears \"A letter\" first:\n" +
                "    On Tuesday I had the key.\n    I knew the box was empty.\nAsk for more there",
            once.problems.single().message,
        )
        val taken = FormRoom.STORY.replace("[x] A letter", "[ok] A letter")
        val right = FormRoom.of(temp.newFolder().toPath(), answers = FormRoom.answers("clauses()", "clauses(needs(knew))"), story = taken)
        assertContains(right.faults(), "nobody ever gets this answer", message = "only a wrong page comes back to him")
        val bare = room("clauses()", "") { it.replace("targets = ['']", "") }
        assertContains(bare.faults(), "\"You sign\": no page gets this answer")
        val late = room("clauses()", "") { it.replace("targets = ['']", "onTimeout = true").replace("retry\"", "commit\"\ndeadline = 9") }
        assertEquals("", late.faults(), "whoever says nothing writes no page")
    }

    @Test
    fun aRuleThatNothingKeepsIsShownWithTheClosestPage() {
        val rules = "rules = [{ needs = \"day\", why = \"Which day was it?\" }, { bars = \"day\", why = \"No days, please.\" }]"
        val form = FormRoom.FORM.replace(Regex("rules = .*"), rules)
        val problem = FormRoom.of(temp.newFolder().toPath(), form).problems.single()
        assertEquals(
            "Nobody can sign this form. Whatever he writes, it asks \"No days, please.\", here too:\n    On Tuesday I had the key.",
            problem.message,
        )
        val open = form(TWO).copy(rules = listOf(ClauseRule("Why?", bars = "day")))
        assertNull(Compositions(open).fault)
    }

    /** Two words are what he was asked for. Whoever sends a third has said more, and hears another answer to it. */
    @Test
    fun aThirdWordReachesAnotherAnswer() {
        val words = FormRoom.of(temp.newFolder().toPath(), FormRoom.REPLY, FormRoom.answers("clauses(least(3))", "clauses(most(2))"))
        assertEquals("", words.faults())
        val answered = { page: List<String> ->
            words.writing.options.first { option -> option.targets.any { (it as ClauseTarget).allows(page) } }.label
        }
        for (page in listOf(listOf("me"), listOf("not", "me"), listOf("nell", "not"))) assertEquals("You sign", answered(page))
        assertEquals("A letter", answered(listOf("not", "me", "nell")))
        val gap = FormRoom.of(temp.newFolder().toPath(), FormRoom.REPLY, FormRoom.answers("clauses(least(4))", "clauses(most(2))"))
        assertContains(gap.faults(), "clauses(least(4)): no page has all of this")
        val open = FormRoom.of(temp.newFolder().toPath(), FormRoom.REPLY, FormRoom.answers("clauses(most(1))", "clauses(most(2))"))
        assertContains(open.faults(), "nobody answers him:\n    Not me Nell\n1 of the 7 pages")
    }

    /** What the form itself refuses needs no answer, and what it lets through alone does. */
    @Test
    fun aPairThatMayNotStandTogetherIsNoPage() {
        val rule = "rules = [{ apart = [\"early\", \"knew\"], why = \"Did you know, or not?\" }]"
        val form = FormRoom.FORM.replace(Regex("rules = .*"), rule)

        fun room(signed: String) = FormRoom.of(temp.newFolder().toPath(), form, FormRoom.answers("clauses(knew, tuesday)", signed))
        assertEquals("", room("clauses(most(1))").faults())
        assertContains(room("clauses(monday, knew)").faults(), "the form itself refuses every such page with \"Did you know, or not?\"")
        assertContains(room("clauses(needs(early))").faults(), "nobody answers him:\n    On Tuesday I had the key.\n2 of the 4 pages")
    }

    @Test
    fun fourThousandPagesAreHeldAgainstEightAnswersInNoTime() {
        val form = form(*IntArray(TWELVE) { ONE })
        val terms = List(EIGHT) { ClauseTerms(needs = listOf(listOf("p$it-0")), bars = listOf("p${it.inc()}-0")) }
        val question = question(*terms.mapIndexed { place, one -> ClauseTarget(listOf("p$place-0"), one) }.toTypedArray())
        val times =
            List(FIVE) {
                val start = System.nanoTime()
                assertEquals(ONE, PageRules(form, question, null, ::problem).check().size)
                TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - start)
            }
        assertTrue(times.min() < LIMIT, "$times ms")
    }

    private companion object {
        const val ONE = 1
        const val TWO = 2
        const val THREE = 3
        const val FIVE = 5
        const val SIX = 6
        const val EIGHT = 8
        const val NINE = 9
        const val TEN = 10
        const val TWELVE = 12
        const val TWENTY_THREE = 23
        const val ALL_WORDS = 4_095
        const val MOST = 4_096
        const val LIMIT = 200L
    }
}
