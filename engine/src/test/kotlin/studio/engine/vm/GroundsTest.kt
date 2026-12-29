package studio.engine.vm

import org.junit.Test
import studio.kernel.AssetId
import studio.kernel.PinId
import studio.kernel.ThreadId
import studio.script.model.ir.ClaimId
import studio.script.model.ir.Grounds
import studio.script.model.ir.SetOf
import studio.script.model.ir.Target
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

internal class GroundsTest {
    private val key = Target.Pin(PinId("KEY"))
    private val spare = Target.Pin(PinId("SPARE"))
    private val receipt = Target.File(AssetId("receipt"))
    private val line = Target.Message(ThreadId("room"), "back before nine")
    private val bill = Target.Pin(PinId("BILL"))
    private val photo = Target.Pin(PinId("PHOTO"))
    private val hand = listOf(key, spare, receipt, line, bill, photo)

    /** Door: either key. Time: the receipt or the message. Place: the receipt alone, so one paper can hold two grounds. */
    private val door = SetOf(listOf(key, spare))
    private val time = SetOf(listOf(receipt, line))
    private val place = SetOf(listOf(receipt))
    private val legs = listOf(door, time, place)
    private val case = Grounds(legs)

    /** All sixty four. */
    private val subsets = hand.fold(listOf(emptyList<Target>())) { some, paper -> some + some.map { it + paper } }

    /** A second rule, written from the sentence in the work order and not from the code. */
    private fun stands(papers: List<Target>): Boolean {
        val opened = key in papers || spare in papers
        return opened && receipt in papers && bill !in papers && photo !in papers
    }

    @Test
    fun exactlyTheSetsTheWriterAllowsAreAccepted() {
        for (papers in subsets) assertEquals(stands(papers), case.matches(SetOf(papers)), "$papers")
        assertFalse(case.matches(SetOf(hand)), "everything at once is not a case")
        assertEquals(ALLOWED, subsets.count { case.matches(SetOf(it)) })
    }

    @Test
    fun theOrderInWhichHeLaidThemNeverMatters() {
        for (papers in subsets) {
            assertEquals(
                case.matches(SetOf(papers)),
                case.matches(SetOf(papers.reversed())),
                "$papers",
            )
        }
    }

    @Test
    fun theWriterCanAnswerTheFirstGroundThatIsEmpty() {
        val lacks = legs.indices.map { Grounds(legs, lacking = it) }
        for (papers in subsets.filter { it.isNotEmpty() }) {
            val answer = lacks.singleOrNull { it.matches(SetOf(papers)) }
            assertEquals(!stands(papers - setOf(bill, photo)), answer != null, "$papers")
        }
        val (noDoor, _, noPlace) = lacks
        assertTrue(noDoor.matches(SetOf(listOf(receipt, bill))), "a missing ground comes before a stranger")
        assertFalse(noPlace.matches(SetOf(listOf(bill))), "only the first empty ground is taken up")
        assertTrue(noPlace.matches(SetOf(listOf(key, line))))
    }

    @Test
    fun aMessageIsKnownByItsFragment() {
        val twoLegs = Grounds(listOf(door, time))
        val said = Target.Message(line.thread, "I will be Back before nine, promise")
        assertTrue(twoLegs.matches(SetOf(listOf(spare, said))))
        assertFalse(twoLegs.matches(SetOf(listOf(spare, said.copy(fragment = "back before ten")))))
    }

    @Test
    fun aSealedCaseTakesWhateverHeLaysButNotNothing() {
        val sealed = Grounds(emptyList())
        for (papers in subsets) assertEquals(papers.isNotEmpty(), sealed.matches(SetOf(papers)), "$papers")
        assertTrue(sealed.matches(photo))
    }

    @Test
    fun onePaperMayComeBareAndADeclarationIsNoAnswer() {
        val single = Grounds(listOf(door))
        assertTrue(single.matches(key))
        assertFalse(single.matches(bill))
        assertFalse(single.matches(single))
        assertFalse(Grounds(emptyList()).matches(single))
    }

    @Test
    fun aChosenSentenceHasItsOwnGrounds() {
        val said = Target.Against(ClaimId("he-came"), case)
        val papers = SetOf(listOf(key, receipt))
        assertTrue(said.matches(Target.Against(ClaimId("he-came"), papers)))
        assertFalse(said.matches(Target.Against(ClaimId("he-left"), papers)))
        assertFalse(said.matches(papers))
    }

    private companion object {
        /** Receipt, with one key or both, with the message or without it. */
        const val ALLOWED = 6
    }
}
