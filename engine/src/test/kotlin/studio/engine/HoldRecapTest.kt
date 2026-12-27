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

    @Test
    fun leavingInstantWhilePausedPreservesTheWaitOnResume() = roundTrip(recap = false, reopen = false)

    @Test
    fun leavingInstantWhilePausedPreservesTheWaitOnReload() = roundTrip(recap = false, reopen = true)

    @Test
    fun leavingInstantBehindARecapPreservesTheWaitOnDismissal() = roundTrip(recap = true, reopen = false)

    @Test
    fun leavingInstantBehindARecapPreservesTheWaitOnReload() = roundTrip(recap = true, reopen = true)

    @Test
    fun stayingInstantDeliversImmediatelyAfterResumeOrRecapDismissal() {
        for (recap in listOf(false, true)) {
            rig(AtomicStore(MemoryFileSpace())).use { rig ->
                val session = rig.blockedAtInstant(recap)
                session.continuePlayback()
                rig.time.advance(NOW)
                assertEquals(FIRST.inc(), session.state.value.director.revealed)
                rig.close(session)
            }
        }
    }

    private fun roundTrip(
        recap: Boolean,
        reopen: Boolean,
    ) {
        rig(AtomicStore(MemoryFileSpace())).use { rig ->
            val session = rig.blockedAtInstant(recap)
            session.intent(Intent.SetPace(Pace.NORMAL))
            rig.time.advance(NOW)
            assertEquals(Pace.NORMAL, session.state.value.director.pace)
            val ready =
                when {
                    !reopen -> {
                        session
                    }

                    recap -> {
                        rig.pauseAndClose(session)
                        rig.returnAfterBreak(Pace.NORMAL)
                    }

                    else -> {
                        rig.close(session)
                        val saved = assertNotNull(rig.store.load().getOrNull())
                        assertEquals(SPENT, assertNotNull(saved.current).director.elapsedHoldMs)
                        rig.time.setEpochMs(saved.updatedMs + TICK)
                        rig.open()
                    }
                }
            rig.verifyDelivery(ready, HOLD_MS - SPENT, Pace.NORMAL)
        }
    }

    private fun SaveRig.blockedAtInstant(recap: Boolean): TitleSession {
        val first = partialHold()
        first.intent(Intent.Pause)
        time.advance(NOW)
        if (recap) close(first)
        val session = if (recap) returnAfterBreak(Pace.NORMAL) else first
        session.intent(Intent.SetPace(Pace.INSTANT))
        time.advance(NOW)
        val state = session.state.value
        assertEquals(Pace.INSTANT, state.director.pace)
        assertEquals(FIRST, state.director.revealed)
        if (recap) assertNotNull(state.restoredRecap) else assertEquals(DirectorMode.PAUSED, state.director.mode)
        return session
    }

    private fun TitleSession.continuePlayback() {
        val current = state.value
        if (current.restoredRecap != null) intent(Intent.DismissRecap(current.playback))
        if (current.director.mode == DirectorMode.PAUSED) intent(Intent.Resume)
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

    private fun SaveRig.partialHold(): TitleSession {
        val first = open()
        first.intent(Intent.Unlock())
        first.intent(Intent.Focus(chat))
        time.advance(gap + SPENT)
        assertEquals(DirectorMode.HOLDING, first.state.value.director.mode)
        return first
    }

    private fun SaveRig.savePartialHold(pace: Pace) {
        val first = partialHold()
        first.intent(Intent.SetPace(pace))
        pauseAndClose(first)
    }

    private fun SaveRig.verifyDelivery(
        session: TitleSession,
        remaining: Long,
        pace: Pace,
    ) {
        session.continuePlayback()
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
