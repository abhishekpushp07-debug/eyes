package studio.apps.chat

import kotlinx.coroutines.CoroutineDispatcher
import studio.apps.chat.proof.ConversationProof
import studio.apps.chat.proof.ProofAttachment
import studio.apps.chat.proof.ProofFlow
import studio.apps.chat.proof.ProofStage
import studio.engine.director.Pace
import studio.engine.query.Pins
import studio.engine.query.selectors
import studio.engine.session.HistoryItem
import studio.engine.session.Intent
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.kernel.AppId
import studio.kernel.ContactId
import studio.kernel.EngineApi
import studio.kernel.PinId
import studio.kernel.SeasonId
import studio.kernel.StoryDate
import studio.kernel.ThreadId
import studio.kernel.TitleId
import studio.script.model.Cast
import studio.script.model.CatalogEntry
import studio.script.model.Contact
import studio.script.model.ContactKind
import studio.script.model.ThreadDef
import studio.script.model.ThreadKind
import studio.script.model.TitleManifest
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.OptionDef
import studio.script.model.ir.PackHeader
import studio.script.model.ir.PinDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.pack.TitlePack
import studio.testkit.VirtualDirector
import kotlin.coroutines.ContinuationInterceptor
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNotSame
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

internal class ProofAttachmentTest {
    private var readingPins: () -> Unit = {}
    private val id = TitleId("sample")
    private val player = ContactId("player")
    private val other = ContactId("other")
    private val context = OpContext.InThread(ThreadId("test"))
    private val pin = PinId("item")
    private val header =
        PackHeader(id, SeasonId("s1"), EPISODE, "test", StoryDate(YEAR, MONTH, DAY), "", release = true)
    private val title = title()

    private fun title(): TitlePack {
        val manifest = TitleManifest(id, "test", VERSION, EngineApi.CURRENT, seasons = emptyList())
        val members = listOf(player, other)
        val thread = ThreadDef(context.id, "test", ThreadKind.CHAT, "test", AppId("chat"), members, true)
        val cast = Cast(listOf(Contact(player, "Me", kind = ContactKind.ME), Contact(other, "Other")), listOf(thread))
        val catalog = CatalogEntry(id, "test", VERSION, "", null, emptyList(), EngineApi.CURRENT)
        return TitlePack(manifest, cast, emptyMap(), catalog, emptyMap(), emptyMap(), true)
    }

    private val options = listOf(OptionDef("Proof", pins = listOf(pin)))
    private val question = InteractionDef(Presentation.PROOF, null, Resolution.PATIENCE, "Show", null, options)
    private val program =
        EpisodePack(
            header,
            listOf(
                Op.Enter(context),
                Op.Say(other, Body.Text("First")),
                Op.Grant(pin),
                Op.Say(other, Body.Text("Second")),
                Op.Ask(QUESTION),
                Op.Lock("Done", true),
            ),
            listOf(question),
            pins = listOf(PinDef(pin, "Test", "")),
        )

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
            assertFalse(proof.permits(context.id, active.copy(seq = -1)))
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
            host.intent(Intent.Resume)
            time.advanceUntilIdle()
            val retry = checkNotNull(owner.open())
            assertNotSame(first, retry)
            assertFalse(first.swipe(line))
            assertTrue(retry.swipe(line))
            assertTrue(retry.select(pin.value, time.nowMs) { error("Unexpected anchor") })
            time.advance(ProofFlow.SEND_MS)
            assertTrue(retry.advance(time.nowMs))
            assertNull(owner.open())
            assertFalse(retry.advance(time.nowMs))
            time.advanceUntilIdle()
            assertNull(host.state.value.lastRejection)
            assertNull(host.state.value.interaction)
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

    private fun TitleSession.anchorLine(): Int = checkNotNull(state.value.interaction?.anchor).seq

    private fun exercise(run: (VirtualDirector<TitleSession, SessionState>, ProofAttachment.Owner) -> Unit) {
        val time =
            VirtualDirector(
                { scope, clock ->
                    val dispatcher = scope.coroutineContext[ContinuationInterceptor] as CoroutineDispatcher
                    TitleSession(scope, title, program, clock, dispatcher = dispatcher)
                },
                { it.state },
            )
        time.use {
            val host = it.director
            var available: Pins? = null
            it.observe(host.selectors.pins) { latest -> available = latest }
            val owner =
                ProofAttachment.Owner(host) {
                    readingPins()
                    checkNotNull(available)
                }
            assertNull(owner.open())
            host.intent(Intent.SetPace(Pace.INSTANT))
            host.intent(Intent.Unlock(null))
            host.intent(Intent.Focus(context))
            it.advanceUntilIdle()
            assertEquals(QUESTION, checkNotNull(host.state.value.interaction).index)
            run(it, owner)
            owner.retire()
            host.intent(Intent.Close)
            it.advanceUntilIdle()
            assertNull(owner.open())
        }
    }

    private companion object {
        const val REJECTIONS = 2
        const val VERSION = 1
        const val EPISODE = 1
        const val YEAR = 2028
        const val MONTH = 1
        const val DAY = 1
        const val DELAY = 1L
        const val QUESTION = 0
    }
}
