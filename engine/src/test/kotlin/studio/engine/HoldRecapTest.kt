package studio.engine

import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import studio.engine.director.DirectorMode
import studio.engine.director.Pace
import studio.engine.director.PacingMath
import studio.engine.director.Recap
import studio.engine.save.AtomicStore
import studio.engine.session.Intent
import studio.engine.session.TitleSession
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.SysEvent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

internal class HoldRecapTest {
    private val fixture = sample()
    private val title = fixture.first
    private val chat =
        OpContext.InThread(
            title.cast.threads
                .first()
                .id,
        )
    private val message = Op.Sys(SysEvent("message"))
    private val ops = listOf(Op.Enter(chat), message, message, Op.Lock("End", true))
    private val direction = mapOf("stage.2" to buildJsonObject { put("hold", HOLD_SECONDS) })
    private val episode = EpisodePack(fixture.second.header, ops, direction = direction).withHashes()
    private val timing = PacingMath(title.manifest.pacing, title.cast)
    private val gap = title.manifest.pacing.bubbleGapMs

    @Test
    fun closingBeforeRecapDismissalPreservesThePartialHold() {
        checkHold(closeRecap = false)
        checkHold(closeRecap = true)
    }

    @Test
    fun aPaceChangeDuringTheHoldPreservesTheRemainingWaitOnReload() {
        checkHold(closeRecap = false, pace = Pace.FAST)
    }

    @Test
    fun changingPaceBehindARecapKeepsTheElapsedPortionScaled() {
        val store = AtomicStore(MemoryFileSpace())
        rig(store).use { rig ->
            rig.savePartialHold(Pace.NORMAL)
            val recap = rig.returnAfterBreak(Pace.NORMAL)
            recap.intent(Intent.SetPace(Pace.FAST))
            rig.pauseAndClose(recap)
            val paid = timing.scale(SPENT, Pace.FAST)
            val session = rig.returnAfterBreak(Pace.FAST, paid)
            rig.verifyDelivery(session, timing.scale(HOLD_MS, Pace.FAST) - paid, Pace.FAST)
        }
    }

    private fun rig(store: AtomicStore) = SaveRig(store, source = SamplePacks { _, _ -> title to episode })

    private fun checkHold(
        closeRecap: Boolean,
        pace: Pace = Pace.NORMAL,
    ) {
        val store = AtomicStore(MemoryFileSpace())
        rig(store).use { rig ->
            rig.savePartialHold(pace)
            if (closeRecap) rig.pauseAndClose(rig.returnAfterBreak(pace))
            rig.verifyDelivery(rig.returnAfterBreak(pace), timing.scale(HOLD_MS - SPENT, pace), pace)
        }
    }

    private fun SaveRig.savePartialHold(pace: Pace) {
        val first = open()
        first.intent(Intent.Unlock())
        first.intent(Intent.Focus(chat))
        time.advance(gap + SPENT)
        assertEquals(DirectorMode.HOLDING, first.state.value.director.mode)
        first.intent(Intent.SetPace(pace))
        pauseAndClose(first)
    }

    private fun SaveRig.verifyDelivery(
        session: TitleSession,
        remaining: Long,
        pace: Pace,
    ) {
        session.intent(Intent.DismissRecap(session.state.value.playback))
        time.advance(remaining - TICK)
        assertEquals(DirectorMode.HOLDING, session.state.value.director.mode)
        time.advance(TICK)
        assertEquals(DirectorMode.REVEALING, session.state.value.director.mode)
        time.advance(timing.scale(gap, pace) - TICK)
        assertEquals(FIRST, session.state.value.director.revealed)
        time.advance(TICK)
        assertEquals(FIRST.inc(), session.state.value.director.revealed)
        close(session)
    }

    private fun SaveRig.pauseAndClose(session: TitleSession) {
        session.intent(Intent.Pause)
        time.advance(NOW)
        close(session)
    }

    private fun SaveRig.returnAfterBreak(
        pace: Pace,
        paid: Long =
            timing.scale(HOLD_MS, pace) -
                timing.scale(HOLD_MS - SPENT, pace),
    ): TitleSession {
        val saved = assertNotNull(store.load().getOrNull())
        val point = assertNotNull(saved.current).director
        assertEquals(FIRST, point.revealed)
        assertEquals(pace, point.pace)
        assertEquals(paid, point.elapsedHoldMs)
        time.setEpochMs(saved.updatedMs + Recap.RETURN_AFTER_MS + TICK)
        return open().also { assertNotNull(it.state.value.restoredRecap) }
    }

    private companion object {
        const val FIRST = 1
        const val SPENT = 750L
        const val HOLD_SECONDS = 2
        const val HOLD_MS = 2_000L
        const val TICK = 1L
        const val NOW = 0L
    }
}
