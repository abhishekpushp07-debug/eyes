package studio.engine.query

import kotlinx.collections.immutable.persistentListOf
import studio.engine.MemoryFileSpace
import studio.engine.SessionClock
import studio.engine.query.CaseFixture.Companion.BILL
import studio.engine.query.CaseFixture.Companion.FIRST
import studio.engine.query.CaseFixture.Companion.KEY
import studio.engine.query.CaseFixture.Companion.LINE
import studio.engine.query.CaseFixture.Companion.LONG
import studio.engine.query.CaseFixture.Companion.PHOTO
import studio.engine.query.CaseFixture.Companion.RECEIPT
import studio.engine.query.CaseFixture.Companion.SPARE
import studio.engine.query.CaseFixture.Companion.leg
import studio.engine.query.CaseFixture.Companion.option
import studio.engine.query.CaseFixture.Companion.said
import studio.engine.save.AtomicStore
import studio.engine.session.ReplayCodes
import studio.engine.session.SessionStatus
import studio.engine.session.TitleSession
import studio.engine.vm.Input
import studio.engine.vm.ReplayResult
import studio.engine.vm.Replayer
import studio.engine.world.Status
import studio.engine.world.World
import studio.script.model.ir.ChoiceResult
import studio.script.model.ir.ClaimId
import studio.script.model.ir.Grounds
import studio.script.model.ir.SetOf
import studio.script.model.ir.Target
import java.lang.reflect.Modifier
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

internal class WeakPointTest {
    /** Either key opens the door. The receipt or the message gives the hour. The receipt alone gives the place. */
    private val grounds = Grounds(listOf(leg(KEY, SPARE), leg(RECEIPT, LINE), leg(RECEIPT)))
    private val evening = CaseFixture(listOf(option("He came back", grounds)))
    private val strangers = listOf(BILL, PHOTO)

    /** Every table of the six papers but the empty one, and each of them laid from both ends. */
    private val tables =
        listOf(KEY, SPARE, RECEIPT, LINE, BILL, PHOTO)
            .fold(listOf(emptyList<Target>())) { some, paper -> some + some.map { it + paper } }
            .filter { it.isNotEmpty() }
            .flatMap { listOf(it, it.reversed()) }

    private fun TitleSession.lay(
        papers: List<Target>,
        sentence: ClaimId? = null,
        rest: () -> Unit,
    ): Cases.Weak? {
        var weak: Cases.Weak? = null
        assertTrue(Cases.lay(this, state.value, sentence, papers) { weak = it })
        rest()
        return weak
    }

    private fun SessionClock.lay(
        papers: List<Target>,
        sentence: ClaimId? = null,
    ) = director.lay(papers, sentence, ::advanceUntilIdle)

    /** Written from the sentence of the work order: what is missing first, then the first that does not belong. */
    private fun expected(papers: List<Target>): Cases.Weak? {
        val stands = (KEY in papers || SPARE in papers) && RECEIPT in papers
        return if (stands) {
            papers.firstOrNull { it in strangers }?.let {
                Cases.Weak.Foreign(
                    it,
                )
            }
        } else {
            Cases.Weak.Missing
        }
    }

    @Test
    fun oneThingIsSaidAndWhoeverTakesItAwayHasTheCase() {
        for (table in tables) {
            evening.open().use { time ->
                var papers = table
                while (true) {
                    val weak = time.lay(papers)
                    assertEquals(expected(papers), weak, "$papers")
                    papers = papers - ((weak as? Cases.Weak.Foreign)?.paper ?: break)
                }
                val open = time.director.state.value.interaction != null
                assertEquals(expected(papers) != null, open, "$papers")
            }
        }
    }

    @Test
    fun whatIsMissingHasNoNumberAndNoName() {
        val missing = Cases.Weak.Missing
        val fields = missing.javaClass.declaredFields.filterNot { Modifier.isStatic(it.modifiers) }
        assertTrue(fields.isEmpty(), "$fields")
        assertEquals("Missing", missing.toString())
        assertEquals(listOf("paper"), Cases.Weak.Foreign::class.java.declaredFields.map { it.name })
    }

    @Test
    fun theSameTableCostsOnceAndSaysTheSame() {
        evening.open().use { time ->
            val session = time.director
            val table = listOf(KEY, RECEIPT, BILL)
            val weak = assertNotNull(time.lay(table))
            val after = session.state.value
            for (again in listOf(table, table.reversed())) assertEquals(weak, time.lay(again))
            assertEquals(after.recordedToolMisses(), session.state.value.recordedToolMisses())
            assertEquals(SetOf(table.toSet()), assertIs<Input.Submit>(session.journal.inputs.single()).target)
            time.lay(listOf(KEY))
            assertNotEquals(after.recordedToolMisses(), session.state.value.recordedToolMisses())
        }
    }

    @Test
    fun anotherSentenceIsMeasuredByItsOwnGrounds() {
        val claims = mapOf("came" to "He came back", "left" to "He left early")
        val other = Grounds(listOf(leg(BILL)))
        val options =
            listOf(
                option("Came", said("came", grounds)),
                option("Left", said("left", other), ChoiceResult.WRONG),
                option("No door", said("came", Grounds(grounds.legs, FIRST)), ChoiceResult.WRONG),
            )
        CaseFixture(options, claims).open().use { time ->
            assertEquals(Cases.Weak.Foreign(BILL), time.lay(listOf(KEY, RECEIPT, BILL), ClaimId("came")))
            assertEquals(Cases.Weak.Foreign(KEY), time.lay(listOf(KEY, BILL), ClaimId("left")))
            assertNull(time.lay(listOf(RECEIPT), ClaimId("came")), "the writer has an answer for a missing door")
            val tries = time.director.journal.inputs.size
            assertEquals(Cases.Weak.Missing, time.lay(listOf(RECEIPT), ClaimId("came")))
            assertEquals(tries, time.director.journal.inputs.size)
        }
    }

    @Test
    fun theTableIsStillThereAfterARestart() {
        val claims = mapOf("came" to "He came back")
        CaseFixture(listOf(option("Came", said("came", grounds))), claims).let { fixture ->
            fixture.saved().use { rig ->
                val first = fixture.reopen(rig)
                assertNull(Cases.refused(first, first.state.value))
                val rest = { rig.time.advance(LONG) }
                val table = listOf(LINE, BILL, KEY)
                assertEquals(Cases.Weak.Missing, first.lay(table, ClaimId("came"), rest))
                rig.close(first)
                val next = fixture.reopen(rig)
                val seen = assertNotNull(Cases.refused(next, next.state.value))
                val laid = listOf(LINE.copy(row = FIRST.inc()), BILL, KEY)
                assertEquals(ClaimId("came") to laid, seen.sentence to seen.papers.toList())
                val before = next.journal
                assertEquals(Cases.Weak.Missing, next.lay(seen.papers, seen.sentence, rest))
                assertEquals(before, next.journal)
                rig.close(next)
            }
        }
    }
}
