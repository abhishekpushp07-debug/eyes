package studio.engine.vm

import org.junit.Test
import studio.kernel.AssetId
import studio.kernel.PinId
import studio.kernel.ThreadId
import studio.script.model.ir.ClaimId
import studio.script.model.ir.Grounds
import studio.script.model.ir.Nothing
import studio.script.model.ir.SetOf
import studio.script.model.ir.Target
import studio.script.model.ir.withParts
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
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
    private val door = SetOf(setOf(key, spare), enough = ANY)
    private val time = SetOf(setOf(receipt, line), enough = ANY)
    private val place = SetOf(setOf(receipt))
    private val legs = listOf(door, time, place)
    private val case = Grounds(legs)

    /** All sixty three. */
    private val subsets =
        hand.fold(listOf(emptySet<Target>())) { some, paper -> some + some.map { it + paper } } - setOf(emptySet())

    /** A second rule, written from the sentence in the work order and not from the code. */
    private fun stands(papers: Set<Target>): Boolean {
        val opened = key in papers || spare in papers
        return opened && receipt in papers && bill !in papers && photo !in papers
    }

    @Test
    fun exactlyTheSetsTheWriterAllowsAreAccepted() {
        for (papers in subsets) assertEquals(stands(papers), case.matches(SetOf(papers)), "$papers")
        assertFalse(case.matches(SetOf(hand.toSet())), "everything at once is not a case")
        assertEquals(ALLOWED, subsets.count { case.matches(SetOf(it)) })
    }

    @Test
    fun theOrderInWhichHeLaidThemNeverMatters() {
        for (papers in subsets) {
            assertEquals(
                case.matches(SetOf(papers)),
                case.matches(SetOf(papers.reversed().toSet())),
                "$papers",
            )
        }
    }

    @Test
    fun theWriterCanAnswerTheFirstGroundThatIsEmpty() {
        val lacks = legs.indices.map { Grounds(legs, lacking = it) }
        for (papers in subsets) {
            val answer = lacks.singleOrNull { it.matches(SetOf(papers)) }
            assertEquals(!stands(papers - setOf(bill, photo)), answer != null, "$papers")
        }
        val (noDoor, _, noPlace) = lacks
        assertTrue(noDoor.matches(SetOf(setOf(receipt, bill))), "a missing ground comes before a stranger")
        assertFalse(noPlace.matches(SetOf(setOf(bill))), "only the first empty ground is taken up")
        assertTrue(noPlace.matches(SetOf(setOf(key, line))))
    }

    @Test
    fun aMessageIsKnownByItsFragment() {
        val twoLegs = Grounds(listOf(door, time))
        val said = Target.Message(line.thread, "I will be Back before nine, promise")
        assertTrue(twoLegs.matches(SetOf(setOf(spare, said))))
        assertFalse(twoLegs.matches(SetOf(setOf(spare, said.copy(fragment = "back before ten")))))
    }

    @Test
    fun aSealedCaseTakesWhateverHeLays() {
        val sealed = Grounds(emptyList())
        for (papers in subsets) assertTrue(sealed.matches(SetOf(papers)), "$papers")
        assertTrue(sealed.matches(photo))
    }

    @Test
    fun onePaperMayComeBareAndADeclarationIsNoAnswer() {
        val single = Grounds(listOf(door))
        assertTrue(single.matches(key))
        assertFalse(single.matches(bill))
        assertFalse(single.matches(single))
        val sealed = Grounds(emptyList())
        for (none in listOf(single, Nothing, Target.Against(ClaimId("he-came"), key), SetOf(setOf(key)))) {
            assertFalse(sealed.matches(SetOf(setOf(key, none))), "$none lies among the papers")
            assertEquals(none is SetOf, sealed.matches(none), "$none")
        }
    }

    @Test
    fun aGroundMayAskForTwoPapers() {
        val two = Grounds(listOf(SetOf(setOf(key, receipt, photo), enough = BOTH)))
        for (papers in subsets) {
            val good = papers.intersect(setOf(key, receipt, photo))
            assertEquals(good.size >= BOTH && good == papers, two.matches(SetOf(papers)), "$papers")
        }
    }

    @Test
    fun aDeclarationKnowsOneWayToLayItFromWhatHeHolds() {
        for (held in subsets) {
            val find = { paper: Target -> paper.takeIf(held::contains) }
            val whole = case.withParts(find)
            assertEquals(held.any { it in door.items } && receipt in held, whole != null, "$held")
            if (whole != null) assertTrue(case.matches(whole), "$held")
            for (index in legs.indices) {
                val without = Grounds(legs, lacking = index)
                without.withParts(find)?.let { assertTrue(without.matches(it), "$held lacks $index") }
            }
        }
        assertNull(Grounds(emptyList()).withParts { it }, "anything would do, so it does not choose for him")
    }

    @Test
    fun aChosenSentenceHasItsOwnGrounds() {
        val said = Target.Against(ClaimId("he-came"), case)
        val papers = SetOf(setOf(key, receipt))
        assertTrue(said.matches(Target.Against(ClaimId("he-came"), papers)))
        assertFalse(said.matches(Target.Against(ClaimId("he-left"), papers)))
        assertFalse(said.matches(papers))
    }

    private companion object {
        /** Receipt, with one key or both, with the message or without it. */
        const val ALLOWED = 6

        /** One paper holds a ground. */
        const val ANY = 1
        const val BOTH = 2
    }
}
