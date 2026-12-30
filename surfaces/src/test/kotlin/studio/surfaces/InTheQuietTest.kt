package studio.surfaces

import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.session.Intent
import studio.script.model.ir.Target
import studio.surfaces.hearing.HearingPlugin
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** What can still happen between his paper and the answer of the room, in the real session and before the real instrument. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class InTheQuietTest {
    private val van = paperQuestion(vanLine, Target.File(ticket))
    private val answer = Target.Against(atHome, vanLine)

    @Test
    fun aLineThatArrivesIsNotOnThePageBeforeTheRoomAnswers() =
        sit(van, van, van) {
            layTheVan()
            hearing.play(answer)
            assertTrue(
                hearing.view.record.lines
                    .any { it.text == ARRIVED },
                "The story has gone on",
            )
            assertFalse(reads(ARRIVED), "The page gave it away")
            assertFalse(reads("D-1"), "The stamp gave it away")
            screen.advance(OVER)
            assertTrue(reads(ARRIVED) && reads("D-1"))
        }

    /** A screen reader presses what is under the paper that lies before the bench: no blocker of touches stops it. */
    @Test
    fun aSecondPaperIsNotTakenWhileTheFirstOneLiesThere() =
        sit(van, van, van) {
            layTheVan()
            pull(TICKET)
            pick(LAY)
            screen.advance(OVER)
            assertEquals(listOf<Target>(answer), laid)
        }

    /** His place is kept while he is away, so what lay before the bench has to be back on his table. */
    @Test
    fun whoLeavesInTheQuietFindsHisPaperOnTheTable() =
        sit(van, van) {
            layTheVan()
            assertNull(nodes().find(GATE_BOOK), "It lies before the bench")
            away = true
            screen.advance(OVER)
            away = false
            assertNotNull(nodes().find(GATE_BOOK))
            assertEquals(emptyList(), laid)
        }

    /** The phone rings, or he puts it down, before the room has answered. What he has laid down is laid down. */
    @Test
    fun aCallInTheQuietDoesNotTakeHisPaperBack() {
        for (question in listOf(van, chainQuestion(setOf(vanLine, Target.File(ticket))))) {
            HearingSession(testimony, listOf(question, HearingQuestion(plainQuestion()))).use { hearing ->
                val plugin = HearingPlugin(hearing.session, hearing.cast, emptyList(), NoSitting)
                spokenScreen({ hearingDesk { plugin.Scene(covered = false) {} } }) {
                    if (question !== van) {
                        pull(TICKET)
                        pick(LAY)
                    }
                    pull(GATE_BOOK)
                    pick(VAN)
                    pick(LAY)
                    hearing.session.intent(Intent.Pause)
                    hearing.settleQuietly()
                    advance(OVER)
                    hearing.session.intent(Intent.Resume)
                    hearing.settleQuietly()
                    advance(OVER)
                    hearing.settle()
                    val first = hearing.view.exhibits.firstOrNull()
                    assertEquals("D-1", first?.mark, "${question.move}")
                }
            }
        }
    }

    private fun SpokenScreen.pull(paper: String) = nodes().first { it.clickable && it.label == paper }.activate()

    private fun Desk.layTheVan() {
        pull(GATE_BOOK)
        pick(VAN)
        pick(LAY)
    }

    private fun Desk.reads(words: String) = nodes().any { words in it.description || words in it.label }

    private companion object {
        const val VAN = "21:12, in, one van"
        const val ARRIVED = "Go on."
        const val OVER = 700L
    }
}
