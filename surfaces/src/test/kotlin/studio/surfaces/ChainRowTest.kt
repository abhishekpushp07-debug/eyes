package studio.surfaces

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.director.Pace
import studio.engine.session.Intent
import studio.script.model.ir.ChoiceResult
import studio.script.model.ir.SetOf
import studio.script.model.ir.Target
import studio.surfaces.hearing.Chain
import studio.surfaces.hearing.ChainLink
import studio.surfaces.hearing.NONE
import studio.surfaces.hearing.ONE
import studio.ui.kit.tokens.Haptics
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
            assertEquals(List(ONE + ONE) { "Both of these are Nell's word." }, states())
        }

    @Test
    fun aVoiceHeDoesNotKnowIsOneHand() = refused("caller", "Both of these come from one hand.")

    @Test
    fun twoLinesOfOnePaperAreOneProof() =
        sit(chain) {
            layVan()
            layLocked()
            assertEquals(emptyList(), laid)
            assertNotNull(said("Both of these stand in one place: Gate book."))
        }

    @Test
    fun takingOneOutClosesTheRow() =
        refused("nell", "Both of these are Nell's word.") {
            val first = nodes().single { it.description.startsWith("Proof 1 ") }
            assertEquals(
                "Take it out",
                first.config[SemanticsActions.OnClick].label,
                "A screen reader says what a touch does",
            )
            first.activate()
            assertNull(said("Both of these are Nell's word."))
            assertEquals(listOf("Proof 1 of 2: still empty.", "Proof 2 of 2: $WEIGHED"), places())
            assertEquals(listOf(null, null), states())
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
            layLocked()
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

    /** Three places, and one voice sits in two of them, with the third between or behind. That one is not meant. */
    @Test
    fun onlyTheTwoThatAreMeantAreNamed() {
        val said = "Both of these stand in one place: Gate book."
        for (named in listOf(listOf(said, null, said), listOf(said, said, null))) {
            sit(chainQuestion(setOf(vanLine, slip), voices = named.size)) {
                layVan()
                if (named[ONE] == null) layTicket() else layLocked()
                if (named[ONE] == null) layLocked() else layTicket()
                assertEquals(named, states())
            }
        }
    }

    /** He has laid it down. Whatever he touches while the room is quiet, it stays laid down. */
    @Test
    fun nothingIsTakenOutInTheQuiet() =
        sit(chain, chain) {
            layVan()
            pull(TICKET)
            pick(WEIGHT)
            pick(LAY)
            nodes().single { it.description.startsWith("Proof 1 ") }.activate()
            assertEquals(listOf("Proof 1 of 2: Gate book. 21:12, in, one van", "Proof 2 of 2: still empty."), places())
            screen.advance(OVER)
            assertEquals(listOf<Target>(Target.Against(atHome, SetOf(setOf(vanLine, slip)))), laid)
        }

    /** The room had moved on. The paper is still in his hand, and the place it was meant for is still empty. */
    @Test
    fun aProofThatCameTooLateIsNotInTheRow() =
        sit(chain) {
            layVan()
            pull(TICKET)
            pick(WEIGHT)
            val lay = nodes().single { it.label == LAY }
            hearing.session.intent(Intent.SetPace(Pace.FAST))
            hearing.settle()
            lay.activate()
            assertEquals(emptyList(), laid)
            assertNull(nodes().firstOrNull { it.label == LAY }, "It lies on the table again")
            assertNotNull(nodes().firstOrNull { it.label == words("hearing.bench.wait") }, "and he hears why")
            assertEquals(listOf("Proof 1 of 2: Gate book. 21:12, in, one van", "Proof 2 of 2: still empty."), places())
        }

    /** The bench asks the same again: he begins with an empty row, and nothing of the old one goes along. */
    @Test
    fun whoeverMayTryAgainBeginsWithAnEmptyRow() {
        val locked = Target.Line(gateBook, ONE + ONE + ONE)
        sit(chainQuestion(setOf(vanLine, slip), setOf(locked, slip), result = ChoiceResult.WRONG)) {
            layVan()
            layLocked()
            nodes().single { it.description.startsWith("Proof 1 ") }.activate()
            layTicket()
            assertEquals(Target.Against(atHome, SetOf(setOf(slip, locked))), laid.last())
            assertEquals(listOf("Proof 1 of 2: still empty.", "Proof 2 of 2: still empty."), places())
            // The mark of the first time is still on the ticket.
            pull(TICKET)
            lay()
            layVan()
            assertEquals(Target.Against(atHome, SetOf(setOf(slip, vanLine))), laid.last())
        }
    }

    /** The question was over before he had both. What he laid down for it does not count for the next one. */
    @Test
    fun theNextClaimHasARowOfItsOwn() =
        sit(chain, chain, paperQuestion(vanLine)) {
            layVan()
            hearing.play(Target.Against(atHome, SetOf(setOf(vanLine, slip))))
            assertEquals(listOf("Proof 1 of 2: still empty.", "Proof 2 of 2: still empty."), places())
            hearing.play(Target.Against(atHome, SetOf(setOf(vanLine, slip))))
            assertEquals(emptyList(), places(), "One paper needs no row")
        }

    @Test
    fun heFeelsThatAProofLies() =
        sit(chain) {
            layVan()
            assertEquals(listOf(Haptics.tick), felt)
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

    /** Another line of it may be a voice of its own, so it stays in the hand, and one sees that a piece is gone. */
    @Test
    fun aPaperOfWhichALineIsLaidLacksACorner() =
        sit(chain) {
            layVan()
            assertEquals(words("hearing.table.laid"), onTheTable(GATE_BOOK)?.state)
            assertNull(onTheTable(TICKET)?.state)
            nodes().single { it.description.startsWith("Proof 1 ") }.activate()
            assertEquals(words("hearing.table.marked"), onTheTable(GATE_BOOK)?.state)
        }

    @Test
    fun aPaperThatIsLaidWholeLeavesTheHand() =
        sit(chain) {
            pull(TICKET)
            lay()
            assertNull(onTheTable(TICKET))
            nodes().single { it.description.startsWith("Proof 1 ") }.activate()
            assertNotNull(onTheTable(TICKET))
        }

    /** He looked it up again: now it is in his hand, and its place in the row is free. */
    @Test
    fun fetchingItAgainTakesItOutOfTheRow() =
        sit(chain) {
            pull(TICKET)
            lay()
            pick(words("hearing.table.all"))
            nodes()
            assertEquals(true, attach?.invoke(Target.File(ticket)))
            pick(words("hearing.paper.back"))
            assertEquals(listOf("Proof 1 of 2: still empty.", "Proof 2 of 2: still empty."), places())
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

    private fun Desk.layLocked() {
        pull(GATE_BOOK)
        pick(LOCKED)
        lay()
    }

    private fun Desk.layTicket() {
        pull(TICKET)
        pick(WEIGHT)
        lay()
    }

    private fun Desk.places() = nodes().map { it.description }.filter { it.startsWith("Proof ") }

    private fun Desk.states() = nodes().filter { it.description.startsWith("Proof ") }.map { it.state }

    private fun Desk.onTheTable(paper: String) = nodes().find(paper)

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
