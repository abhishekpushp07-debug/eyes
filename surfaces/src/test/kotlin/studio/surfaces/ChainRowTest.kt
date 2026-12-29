package studio.surfaces

import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.script.model.ir.SetOf
import studio.script.model.ir.Target
import studio.surfaces.hearing.Chain
import studio.surfaces.hearing.ChainLink
import studio.surfaces.hearing.NONE
import studio.surfaces.hearing.ONE
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class ChainRowTest {
    @Test
    fun nothingIsWeighedBeforeTheLastPlaceIsFilled() =
        sit(chain, chain) {
            assertEquals(listOf("Proof 1 of 2: still empty.", "Proof 2 of 2: still empty."), places())
            layVan()
            assertEquals(emptyList(), laid)
            assertEquals(listOf("Proof 1 of 2: Gate book. 21:12, in, one van", "Proof 2 of 2: still empty."), places())
            layTicket()
            assertEquals(listOf<Target>(Target.Against(atHome, SetOf(setOf(vanLine, slip)))), laid)
        }

    @Test
    fun theBenchNamesTheSpeakerWhoIsHeardTwice() =
        refused("nell", "Both of these are Nell's word.") {
            val proofs = nodes().filter { it.description.startsWith("Proof ") }
            assertEquals(List(proofs.size) { "Both of these are Nell's word." }, proofs.map { it.state })
        }

    @Test
    fun aVoiceHeDoesNotKnowIsOneHand() = refused("caller", "Both of these come from one hand.")

    @Test
    fun twoLinesOfOnePaperAreOneProof() =
        sit(chain) {
            layVan()
            pull(GATE_BOOK)
            pick(LOCKED)
            lay()
            assertEquals(emptyList(), laid)
            assertNotNull(said("Both of these stand in one place: Gate book."))
        }

    @Test
    fun takingOneOutClosesTheRow() =
        refused("nell", "Both of these are Nell's word.") {
            nodes().single { it.description.startsWith("Proof 1 ") }.activate()
            assertNull(said("Both of these are Nell's word."))
            assertEquals(listOf("Proof 1 of 2: still empty.", "Proof 2 of 2: $WEIGHED"), places())
            assertEquals(listOf(null, null), nodes().filter { it.description.startsWith("Proof ") }.map { it.state })
        }

    /** What the eye sees of it: the ring is whole again, whichever of the two went. */
    @Test
    fun aJoinIsOpenOnlyWhileBothProofsLieThere() {
        for (place in listOf(NONE, ONE)) {
            val row = Chain(ONE + ONE)
            repeat(ONE + ONE) { row.lay(ChainLink(TICKET, WEIGHT)) }
            assertNull(row.parted)
            row.part(NONE, ONE)
            assertEquals(NONE..ONE, row.parted)
            row.takeOut(place)
            assertNull(row.parted)
            assertEquals(place, row.next)
        }
    }

    @Test
    fun whatHeTookOutIsNotLaidDownWithTheRest() {
        val locked = Target.Line(gateBook, ONE + ONE + ONE)
        sit(chainQuestion(setOf(locked, slip)), chain) {
            layVan()
            pull(GATE_BOOK)
            pick(LOCKED)
            lay()
            nodes().single { it.description.startsWith("Proof 1 ") }.activate()
            layTicket()
            assertEquals(listOf<Target>(Target.Against(atHome, SetOf(setOf(slip, locked)))), laid)
        }
    }

    @Test
    fun aFullRowTakesNothingMore() =
        refused("nell", "Both of these are Nell's word.") {
            val before = places()
            layVan()
            assertEquals(before, places())
            assertNotNull(said("Take one of them out first."))
        }

    /** The next question has a row of its own, and an emptied row would tell him before the room does. */
    @Test
    fun theRowStandsStillForTheWholeQuiet() =
        sit(chain, chain, chain) {
            layVan()
            val before = places()
            pull(TICKET)
            pick(WEIGHT)
            pick(LAY)
            hearing.play(Target.Against(atHome, SetOf(setOf(vanLine, slip))))
            assertEquals(before, places())
            screen.advance(OVER)
            assertEquals(listOf("Proof 1 of 2: still empty.", "Proof 2 of 2: still empty."), places())
        }

    /** The bench says "Go on" and nothing about which of them it was. */
    @Test
    fun whatAnswersNothingStaysInTheRow() =
        sit(chainQuestion(setOf(vanLine, Target.File(gateBook)))) {
            layVan()
            layTicket()
            assertEquals(emptyList(), laid)
            assertEquals(listOf(hearing.state), misses)
            assertEquals(listOf("Proof 1 of 2: Gate book. 21:12, in, one van", "Proof 2 of 2: $WEIGHED"), places())
        }

    private fun refused(
        voice: String,
        reason: String,
        then: Desk.() -> Unit = {},
    ) = sit(chain, sitting = { it.copy(voices = mapOf(gateBook.value to voice, ticket.value to voice)) }) {
        layVan()
        layTicket()
        assertEquals(emptyList(), laid)
        assertNotNull(said(reason))
        then()
    }

    private fun Desk.layVan() {
        pull(GATE_BOOK)
        pick(VAN)
        lay()
    }

    private fun Desk.layTicket() {
        pull(TICKET)
        pick(WEIGHT)
        lay()
    }

    private fun Desk.places() = nodes().map { it.description }.filter { it.startsWith("Proof ") }

    private fun Desk.said(words: String) = nodes().firstOrNull { it.label == words }

    private val SemanticsNode.state: String? get() = config.getOrNull(SemanticsProperties.StateDescription)

    private companion object {
        val slip = Target.Line(ticket, ONE)
        val chain = chainQuestion(setOf(vanLine, slip))
        const val OVER = 700L
        const val VAN = "21:12, in, one van"
        const val LOCKED = "21:30, gate locked"
        const val WEIGHT = "One van, 21:12, gross 2,140 kg."
        const val WEIGHED = "Weighbridge ticket. One van, 21:12, gross 2,140 kg."
    }
}
