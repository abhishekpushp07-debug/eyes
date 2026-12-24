package studio.apps.chat

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import kotlinx.collections.immutable.persistentListOf
import studio.apps.chat.composer.proofQuote
import studio.apps.chat.proof.ConversationProof
import studio.apps.chat.proof.ProofAttachment
import studio.apps.chat.proof.ProofFlow
import studio.apps.chat.proof.ProofStage
import studio.engine.session.HistoryItem
import studio.engine.session.Intent
import studio.engine.world.Item
import studio.kernel.AppId
import studio.kernel.ThreadId
import studio.script.model.Cast
import studio.script.model.Contact
import studio.script.model.ContactKind
import studio.script.model.ThreadDef
import studio.script.model.ThreadKind
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNotSame
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

internal class ProofAttachmentTest : ProofSessionFixture() {
    @Test
    fun theSameProtectedSenderAppearsInThePickerAndAttachment() =
        exercise { time, _ ->
            val actor = time.director
            val row =
                actor.state.value.view
                    .items(context)
                    .single { it.seq == actor.anchorLine() } as Item.Bubble
            val number = "+1 202 555 0150"
            val peer = Contact(row.from, number, kind = ContactKind.UNKNOWN_NUMBER)
            val thread = ThreadDef(context.id, "test", ThreadKind.CHAT, "test", AppId("chat"), listOf(peer.id), true)
            val cast = Cast(listOf(peer), listOf(thread))
            val quote = assertNotNull(cast.proofQuote(context.id, row, "Visible text", Color.Blue))
            assertEquals("••••", quote.sender)
            assertFalse(number in quote.toString())
            assertEquals("Visible text", quote.preview)
        }

    @Test
    fun onlyCurrentRowsCanExposeTheGestureAndTheAccessibleAction() =
        exercise { time, owner ->
            val host = time.director
            val proof = checkNotNull(owner.open())
            val line =
                host.state.value.view
                    .items(context)
                    .single { it.seq == host.anchorLine() }
            val active = HistoryItem(line.seq.inc(), EPISODE, line, history = false)
            assertFalse(proof.permits(context.id, active.copy(history = true)))
            assertFalse(proof.permits(context.id, active.copy(seq = -HISTORY_SEQ)))
            assertFalse(proof.permits(ThreadId("archive"), active))
            assertTrue(proof.permits(context.id, active))
            assertTrue(proof.swipe(active.item.seq))
            val controls = ConversationProof(proof, owner.shown(proof.index)) { time.nowMs }
            assertTrue(controls.picking())
            assertEquals(line.seq, controls.quote)
            assertTrue(controls.choose(pin.value) { error("Unexpected quote") })
            assertFalse(controls.picking())
            assertEquals(pin.value, controls.attachment)
            assertFalse(controls.choose(pin.value) { error("Repeated delivery") })
            owner.retire()
            assertFalse(proof.permits(context.id, active))
            assertFalse(proof.advance(time.nowMs + ProofFlow.SEND_MS))
        }

    @Test
    fun aNamedOptionUsesTheSameAttachmentAndCannotBeConfirmedTwice() =
        exercise { time, owner ->
            val entry = assertNotNull(owner.open())
            val allowed = persistentListOf(pin.value)
            val proof = ConversationProof(entry, emptySet(), options = allowed) { time.nowMs }
            proof.chooseOption(pin.value)
            assertNull(proof.attachment)
            proof.showOptions()
            assertTrue(proof.listing)
            proof.chooseOption("hidden")
            assertNull(proof.attachment)
            proof.chooseOption(pin.value)
            assertFalse(proof.listing)
            assertEquals(pin.value, proof.attachment)
            proof.chooseOption(pin.value)
            time.advance(ProofFlow.SEND_MS)
            assertTrue(entry.advance(time.nowMs))
            assertFalse(entry.advance(time.nowMs))
        }

    @Test
    fun detailRouteAndSwipeUseTheSameQuoteAndClock() =
        exercise { time, owner ->
            val session = time.director
            val line = session.anchorLine()
            session.intent(Intent.Focus(null))
            time.advanceUntilIdle()
            val entry = checkNotNull(owner.open())
            val proof = ConversationProof(entry, owner.shown(entry.index)) { time.nowMs }
            assertTrue(proof.useFromDetail(pin.value))
            assertNull(proof.attachment)
            time.advanceUntilIdle()
            proof.focusChanged()
            assertEquals(pin.value, proof.attachment)
            assertEquals(line, proof.quote)
            assertFalse(proof.useFromDetail(pin.value))
            time.advance(ProofFlow.SEND_MS)
            assertTrue(entry.advance(time.nowMs))
            time.advanceUntilIdle()
            assertNull(session.state.value.interaction)
            assertNull(session.state.value.lastRejection)
        }

    @Test
    fun inlineAndDetailUseOneTimerAfterFocusArrives() =
        exercise { time, owner ->
            time.director.intent(Intent.Focus(null))
            time.advanceUntilIdle()
            val request = checkNotNull(owner.open())
            val line = time.director.anchorLine()
            assertTrue(request.route())
            assertFalse(request.attachFromDetail("", time.nowMs))
            assertTrue(request.attachFromDetail(pin.value, time.nowMs))
            assertFalse(request.attachFromDetail(pin.value, time.nowMs))
            assertEquals(ProofStage.Idle, request.stage)
            time.advanceUntilIdle()
            val rival = checkNotNull(owner.open())
            assertSame(request, rival)
            assertFalse(rival.swipe(line))
            time.advance(DELAY)
            request.refresh(time.nowMs)
            assertEquals(time.nowMs, assertIs<ProofStage.Attached>(request.stage).since)
            time.advance(ProofFlow.SEND_MS.dec())
            assertFalse(request.advance(time.nowMs))
            time.advance(DELAY)
            assertTrue(request.advance(time.nowMs))
            assertFalse(rival.advance(time.nowMs))
            assertNull(owner.open())
            time.advanceUntilIdle()
            assertNull(time.director.state.value.lastRejection)
            assertNull(time.director.state.value.interaction)
        }

    @Test
    fun staleSwipeCannotSubmitAfterRestart() =
        exercise { time, owner ->
            val request = checkNotNull(owner.open())
            val line = time.director.anchorLine()
            assertTrue(request.swipe(line))
            assertTrue(request.select(pin.value, time.nowMs) { error("Wanted the anchor") })
            owner.retire()
            time.director.intent(Intent.StartEpisode(EPISODE))
            time.advanceUntilIdle()
            assertFalse(request.advance(time.nowMs + ProofFlow.SEND_MS))
            assertNull(owner.open())
            assertNull(time.director.state.value.lastRejection)
        }

    @Test
    fun queuedReplayCannotInheritATapOrReopenTheOldOwner() =
        exercise { time, owner ->
            val host = time.director
            val old = checkNotNull(owner.open())
            assertTrue(old.swipe(host.anchorLine()))
            assertTrue(old.select(pin.value, time.nowMs) { error("Unexpected anchor") })
            time.advance(ProofFlow.SEND_MS)
            host.intent(Intent.StartEpisode(EPISODE))
            host.intent(Intent.Unlock())
            host.intent(Intent.Focus(context))
            assertTrue(old.advance(time.nowMs))
            time.advanceUntilIdle()
            assertEquals(QUESTION, checkNotNull(host.state.value.interaction).index)
            assertNull(owner.open())
            assertNull(host.state.value.lastRejection)
        }

    @Test
    fun lostFocusCancelsTheQueuedAttachment() =
        exercise { time, owner ->
            val request = checkNotNull(owner.open())
            val line = time.director.anchorLine()
            assertTrue(request.swipe(line))
            assertFalse(request.select("", time.nowMs) { error("Unknown key") })
            assertTrue(request.select(pin.value, time.nowMs) { error("Wanted the anchor") })
            time.director.intent(Intent.Focus(null))
            time.advance(ProofFlow.SEND_MS)
            assertFalse(request.advance(time.nowMs))
            assertEquals(ProofStage.Idle, request.stage)
            time.director.intent(Intent.Focus(context))
            time.advanceUntilIdle()
            assertTrue(checkNotNull(owner.open()).swipe(line))
            assertEquals(QUESTION, checkNotNull(time.director.state.value.interaction).index)
        }

    @Test
    fun pauseAheadOfPlayAllowsAFreshAttemptOnlyAfterTheRejection() =
        exercise { time, owner ->
            val host = time.director
            val line = host.anchorLine()
            val first = checkNotNull(owner.open())
            assertTrue(first.swipe(line))
            assertTrue(first.select(pin.value, time.nowMs) { error("Unexpected anchor") })
            time.advance(ProofFlow.SEND_MS)
            host.intent(Intent.Pause)
            assertTrue(first.advance(time.nowMs))
            assertNull(owner.open())
            time.advanceUntilIdle()
            assertNull(host.state.value.lastRejection)
            assertEquals(QUESTION, checkNotNull(host.state.value.interaction).index)
            assertNull(owner.open())
            assertNull(submitted[context.id, line])
            assertTrue(submitted.shown(QUESTION).isEmpty())
            host.intent(Intent.Resume)
            time.advanceUntilIdle()
            val retry = checkNotNull(owner.open())
            assertNotSame(first, retry)
            assertFalse(first.swipe(line))
            assertTrue(retry.swipe(line))
            assertTrue(retry.select(pin.value, time.nowMs) { error("Unexpected anchor") })
            time.advance(ProofFlow.SEND_MS)
            val origin = Rect(PROOF_LEFT, PROOF_LEFT, PROOF_EDGE, PROOF_EDGE)
            val now = time.nowMs
            retry.composer = origin
            assertTrue(retry.advance(time.nowMs))
            assertNull(submitted[context.id, line])
            assertNull(owner.open())
            assertFalse(retry.advance(time.nowMs))
            time.advanceUntilIdle()
            assertNull(host.state.value.lastRejection)
            assertNull(host.state.value.interaction)
            checkSubmission(line, now, origin)
        }

    @Test
    fun repeatedFocusRacesReleaseOnlyTheRejectedAttempt() =
        exercise { time, owner ->
            val host = time.director
            val line = host.anchorLine()
            val original = owner.receipts.value
            var rebound: ProofAttachment? = null
            time.observe(owner.receipts) { if (it != original) rebound = owner.open() }
            repeat(REJECTIONS) {
                val request = checkNotNull(owner.open())
                assertTrue(request.swipe(line))
                assertTrue(request.select(pin.value, time.nowMs) { error("Unexpected anchor") })
                time.advance(ProofFlow.SEND_MS)
                host.intent(Intent.Focus(null))
                assertTrue(request.advance(time.nowMs))
                assertNull(owner.open())
                time.advanceUntilIdle()
                assertEquals(QUESTION, checkNotNull(host.state.value.interaction).index)
                assertNull(host.state.value.lastRejection)
                host.intent(Intent.Focus(context))
                time.advanceUntilIdle()
                assertFalse(request.swipe(line))
                assertSame(checkNotNull(rebound), owner.open())
            }
            val fresh = checkNotNull(owner.open())
            assertTrue(fresh.swipe(line))
            assertTrue(fresh.select(pin.value, time.nowMs) { error("Unexpected anchor") })
            time.advance(ProofFlow.SEND_MS)
            assertTrue(fresh.advance(time.nowMs))
            time.advanceUntilIdle()
            assertNull(host.state.value.interaction)
        }

    @Test
    fun retiringFromTheInventoryCallbackPreventsLateDispatch() =
        exercise { time, owner ->
            val host = time.director
            val line = host.anchorLine()
            val request = checkNotNull(owner.open())
            assertTrue(request.swipe(line))
            assertTrue(request.select(pin.value, time.nowMs) { error("Unexpected anchor") })
            time.advance(ProofFlow.SEND_MS)
            readingPins = owner::retire
            assertFalse(request.advance(time.nowMs))
            time.advanceUntilIdle()
            assertNull(owner.open())
            assertNotNull(host.state.value.interaction)
            assertNull(host.state.value.lastRejection)
        }
}

private const val HISTORY_SEQ = 1
private const val PROOF_LEFT = 0f
private const val PROOF_EDGE = 48f
