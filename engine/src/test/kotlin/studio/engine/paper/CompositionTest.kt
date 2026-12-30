package studio.engine.paper

import studio.script.model.story.Clause
import studio.script.model.story.ClauseRule
import studio.script.model.story.Statement
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertSame

internal class CompositionTest {
    private val clauses =
        listOf(
            Clause("tuesday", "On Tuesday I had the key.", slot = "day", says = listOf("day")),
            Clause("monday", "On Monday I had the key.", slot = "day", says = listOf("day")),
            Clause("opened", "I opened the box."),
            Clause("knew", "I knew it was empty.", says = listOf("knew")),
        )
    private val rules =
        listOf(
            ClauseRule("Which day was it?", needs = "day"),
            ClauseRule("Nobody asked what you knew.", bars = "knew"),
        )
    private val inPen = Statement(Desk.place(ASK), Statement.Kind.STATEMENT, clauses, rules, pen = true)
    private val inPencil = inPen.copy(pen = false)

    private fun Composition.text() = lines.map { if (it.struck) "(${it.text})" else it.text }

    private fun Statement.page(vararg ids: String) =
        ids.fold(Composition.of(this)) { page, id -> page.write(clauses.indexOfFirst { it.id == id }) }

    @Test
    fun oneOfTwoDaysStandsAndTheLinesReadInTheOrderOfTheForm() {
        val page = inPencil.page("knew", "tuesday", "monday")
        assertEquals(listOf("On Monday I had the key.", "I knew it was empty."), page.text())
        assertEquals(listOf(MONDAY, null, KNEW), page.places.map { it.standing })
    }

    @Test
    fun aPenStrikesWhatPencilErases() {
        val struck = inPen.page("knew", "opened").takeBack(LAST_PLACE)
        assertEquals(listOf("I opened the box.", "(I knew it was empty.)"), struck.text())
        assertEquals(listOf("~knew", "opened"), struck.picked)
        assertEquals(listOf("opened"), inPencil.page("knew", "opened").takeBack(LAST_PLACE).picked)
    }

    @Test
    fun thePenCanBeLiftedFromTheLineItJustWrote() {
        assertEquals(listOf("opened"), inPen.page("opened", "knew").takeBack(LAST_PLACE).picked)
        assertEquals(listOf("monday"), inPen.page("tuesday", "monday").picked)
    }

    @Test
    fun whatStoodOnThePageWhenItCameBackIsDry() {
        val back = Composition.of(inPen, listOf("tuesday", "knew"))
        assertEquals(listOf("tuesday", "~knew"), back.takeBack(LAST_PLACE).picked)
        assertEquals(listOf("~tuesday", "knew", "monday"), back.write(MONDAY).picked)
        val shorter = Composition.of(inPen, listOf("~knew", "knew")).takeBack(LAST_PLACE)
        assertEquals(listOf("~knew"), shorter.write(OPENED).takeBack(FIRST_PLACE.inc()).picked)
    }

    @Test
    fun aLineChangedForeverIsOnlyStruckOnce() {
        var page = Composition.of(inPen, listOf("knew"))
        repeat(TIMES) {
            page =
                page
                    .takeBack(LAST_PLACE)
                    .write(OPENED)
                    .write(KNEW)
                    .takeBack(FIRST_PLACE.inc())
        }
        assertEquals(setOf("~knew", "~opened", "knew"), page.picked.toSet())
        assertEquals(page.picked.size, page.picked.toSet().size)
    }

    @Test
    fun aReplyReadsInTheOrderOfTheTaps() {
        val words = listOf(Clause("tea", "tea"), Clause("no", "no"), Clause("nell", "Nell"))
        val reply = Statement(Desk.place(ASK), Statement.Kind.REPLY, words, words = TIMES)
        assertEquals(listOf("no", "Nell", "tea"), reply.page("no", "nell", "tea").text())
        assertEquals(listOf("no", "tea"), reply.page("no", "nell", "tea").takeBack(FIRST_PLACE.inc().inc()).text())
    }

    @Test
    fun everyBrokenRuleSaysItsSentenceAtItsPlaceAndOnlyThose() {
        fun Composition.reasons() = missing.map { it.why to it.place }
        val day = "Which day was it?" to FIRST_PLACE
        val knew = "Nobody asked what you knew." to LAST_PLACE
        assertEquals(listOf(day), inPen.page("opened").reasons())
        assertEquals(listOf(day, knew), inPen.page("knew").reasons())
        assertEquals(listOf(knew), inPen.page("knew", "monday").reasons())
        assertEquals(emptyList(), inPen.page("knew", "monday").takeBack(LAST_PLACE).reasons())
    }

    /** The line he wrote last is the one that made the pair, wherever it stands on the form. */
    @Test
    fun twoThingsThatCannotBothBeTrueStandOnlyAlone() {
        val both = "Did you know, or did you open it?"
        val tagged = clauses.map { if (it.id == "opened") it.copy(says = listOf("deed")) else it }
        val form = inPen.copy(clauses = tagged, rules = listOf(ClauseRule(both, apart = listOf("deed", "knew"))))

        fun Composition.reasons() = missing.map { it.why to it.place }
        for (alone in listOf("opened", "knew", "monday")) assertEquals(emptyList(), form.page(alone).reasons(), alone)
        assertEquals(listOf(both to LAST_PLACE), form.page("opened", "knew").reasons())
        assertEquals(listOf(both to FIRST_PLACE.inc()), form.page("knew", "monday", "opened").reasons())
        val struck = Composition.of(form, listOf("opened", "knew")).takeBack(LAST_PLACE)
        assertEquals(emptyList(), struck.reasons())
        assertEquals(listOf("I opened the box.", "(I knew it was empty.)"), struck.text(), "it can still be read")
    }

    @Test
    fun aDraftForgetsWhatTheTableNoLongerHas() {
        val page = Composition.of(inPen, listOf("gone", "~away", "tuesday", "~knew", "tuesday"))
        assertEquals(listOf("tuesday", "~knew"), page.picked)
        assertEquals(listOf("tuesday"), Composition.of(inPencil, page.picked).picked)
        assertEquals(
            listOf("~knew", "tuesday"),
            Composition.of(inPen, listOf("~knew", "tuesday", "~knew")).picked,
            "struck once",
        )
    }

    /** An update may put other words in the place of a sentence. The old ones stay for whoever has signed them. */
    @Test
    fun aRetiredSentenceStandsOnlyWhereItWasSigned() {
        val old = clauses.map { if (it.id == "monday" || it.id == "opened") it.copy(retired = true) else it }
        val later =
            inPen.copy(
                clauses = old + Clause("noon", "On Monday, at noon.", slot = "day", says = listOf("day")),
            )
        val signed = Composition.of(later, listOf("monday", "opened"))
        assertEquals(listOf("On Monday I had the key.", "I opened the box."), signed.text())
        val draft = Composition.draft(later, listOf("monday", "opened", "knew"))
        assertEquals(listOf("I knew it was empty."), draft.text())
        val offered = draft.places.map { place -> place.sentences.map { it.text } }
        assertEquals(
            listOf(listOf("On Tuesday I had the key.", "On Monday, at noon."), listOf("I knew it was empty.")),
            offered,
        )
        val loose = clauses.map { it.copy(slot = null, retired = it.id == "tuesday") }
        val missing = Composition.of(inPen.copy(clauses = loose)).missing.first()
        assertEquals(
            "monday",
            loose.filterNot { it.retired }[checkNotNull(missing.place)].id,
            "the place that can be filled",
        )
    }

    @Test
    fun aTapOnWhatStandsOrOnNothingChangesNothing() {
        val page = inPen.page("monday")
        assertSame(page, page.write(MONDAY))
        assertSame(page, page.write(clauses.size))
        assertSame(page, page.takeBack(LAST_PLACE))
    }

    private companion object {
        const val ASK = 4
        const val MONDAY = 1
        const val OPENED = 2
        const val KNEW = 3
        const val FIRST_PLACE = 0
        const val LAST_PLACE = 2
        const val TIMES = 3
    }
}
