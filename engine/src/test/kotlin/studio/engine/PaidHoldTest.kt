package studio.engine

import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import studio.engine.director.DirectorMode
import studio.engine.director.Notice
import studio.engine.director.Pace
import studio.engine.director.PacingMath
import studio.engine.director.Recap
import studio.engine.director.notice
import studio.engine.save.AtomicStore
import studio.engine.save.SaveFile
import studio.engine.session.Intent
import studio.engine.session.TitleSession
import studio.engine.vm.Emit
import studio.engine.world.Item
import studio.engine.world.World
import studio.script.model.ContactKind
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.SysEvent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull

internal class PaidHoldTest {
    private val fixture = sample()
    private val title = fixture.first
    private val threads = title.cast.threads
    private val chat = OpContext.InThread(threads.first().id)
    private val next = OpContext.InThread(threads.first { it.id != chat.id }.id)
    private val sender = title.cast.contacts.first { it.kind == ContactKind.PERSON && it.typing.indicator }
    private val message = Op.Sys(SysEvent("ledger.open"))
    private val reply = Op.Say(sender.id, Body.Text("Ready"))
    private val ops = listOf(Op.Enter(chat), message, Op.Enter(next), reply, Op.Lock("End", true))
    private val episode = program(NOW)
    private val source = SamplePacks { _, _ -> title to episode }
    private val items = CheckedVm.run(episode, World.start(title, episode)).emits.filterIsInstance<Emit.ItemAdded>()
    private val line = items.last().item as Item.Bubble
    private val preview = title.notice(next, line)
    private val timing = PacingMath(title.manifest.pacing, title.cast)
    private val gapStart = HOLD_MS - SPENT
    private val typingStart = gapStart + timing.gapBefore(line, items.first().item)
    private val arrival = typingStart + timing.typingFor(line)

    @Test
    fun lastHoldTickIsStillDue() = interruptAt(gapStart.dec())

    @Test
    fun firstGapTickKeepsPaidHold() = interruptAt(gapStart)

    @Test
    fun lastGapTickKeepsPaidHold() = interruptAt(typingStart.dec())

    @Test
    fun firstTypingTickKeepsPaidHold() = interruptAt(typingStart)

    @Test
    fun lastTypingTickKeepsPaidHold() = interruptAt(arrival.dec())

    @Test
    fun postedReplyStaysPosted() = interruptAt(arrival)

    @Test
    fun legacyNoticeCannotSkipLastHoldTick() = interruptAt(gapStart.dec(), legacy = true)

    @Test
    fun legacyNoticeAtFirstGapTickStillWaits() = interruptAt(gapStart, legacy = true)

    @Test
    fun legacyNoticeAtLastGapTickStillWaits() = interruptAt(typingStart.dec(), legacy = true)

    @Test
    fun legacyNoticeAtFirstTypingTickStillWaits() = interruptAt(typingStart, legacy = true)

    @Test
    fun legacyNoticeAtLastTypingTickStillWaits() = interruptAt(arrival.dec(), legacy = true)

    @Test
    fun legacyNoticeCannotReplacePostedReply() = interruptAt(arrival, legacy = true)

    @Test
    fun switchingToFastInGapKeepsPaidHold() = interruptAt(gapStart + PART, saveAfterFast = Pace.FAST)

    @Test
    fun switchingToFastInTypingKeepsPaidHold() = interruptAt(typingStart + PART, saveAfterFast = Pace.FAST)

    @Test
    fun leavingFastInGapKeepsPaidHold() = interruptAt(gapStart + PART, saveAfterFast = Pace.NORMAL)

    @Test
    fun leavingFastInTypingKeepsPaidHold() = interruptAt(typingStart + PART, saveAfterFast = Pace.NORMAL)

    @Test
    fun aGapCanReplayWithoutAnotherHold() = checkRecovery(NOW, Pace.NORMAL, Pace.NORMAL)

    @Test
    fun aSkippablePauseCanReplayWithoutAnotherHold() = checkRecovery(PAUSE_MS, Pace.NORMAL, Pace.NORMAL)

    @Test
    fun leavingInstantBehindRecapRestoresOnlyTheGapAndTyping() = checkRecovery(NOW, Pace.INSTANT, Pace.NORMAL)

    @Test
    fun leavingInstantBehindRecapAlsoReplaysASkippablePause() = checkRecovery(PAUSE_MS, Pace.INSTANT, Pace.NORMAL)

    @Test
    fun stayingInstantDeliversAtRecapDismissal() = checkRecovery(NOW, Pace.INSTANT, Pace.INSTANT)

    @Test
    fun stayingInstantAlsoSkipsThePauseAtRecapDismissal() = checkRecovery(PAUSE_MS, Pace.INSTANT, Pace.INSTANT)

    private fun program(pause: Long): EpisodePack {
        val stage =
            buildJsonObject {
                put("hold", HOLD_SECONDS)
                if (pause > NOW) put("pause", pause / SECOND_MS)
            }
        return EpisodePack(fixture.second.header, ops, direction = mapOf("stage.3" to stage)).withHashes()
    }

    private fun checkRecovery(
        pause: Long,
        savedPace: Pace,
        returnPace: Pace,
    ) {
        val pack = program(pause)
        val delay = pause + timing.gapBefore(line, items.first().item) + timing.typingFor(line)
        SaveRig(AtomicStore(MemoryFileSpace()), source = SamplePacks { _, _ -> title to pack }).use { rig ->
            val session = rig.open()
            session.intent(Intent.Unlock())
            session.intent(Intent.Focus(chat))
            rig.time.advance(timing.gapBefore(items.first().item, null) + HOLD_MS + PART)
            assertEquals(FIRST, session.state.value.director.revealed)
            session.intent(Intent.Pause)
            rig.time.advance(NOW)
            assertEquals(DirectorMode.PAUSED, session.state.value.director.mode)
            if (savedPace == Pace.INSTANT) session.intent(Intent.SetPace(savedPace))
            rig.close(session)
            val file = assertNotNull(rig.store.load().getOrNull())
            val point = assertNotNull(file.current).director
            assertEquals(savedPace, point.pace)
            assertEquals(HOLD_MS, point.elapsedHoldMs)
            rig.time.setEpochMs(file.updatedMs + Recap.RETURN_AFTER_MS + TICK)
            val restored = rig.open()
            val state = restored.state
            if (savedPace != returnPace) restored.intent(Intent.SetPace(returnPace))
            rig.time.advance(NOW)
            assertEquals(returnPace, state.value.director.pace)
            assertNotNull(state.value.restoredRecap)
            assertEquals(emptyList(), state.value.director.notices)
            restored.intent(Intent.DismissRecap(state.value.playback))
            if (returnPace == Pace.NORMAL) {
                rig.time.advance(delay.dec())
                assertEquals(emptyList(), state.value.director.notices)
            }
            rig.time.advance(if (returnPace == Pace.NORMAL) TICK else NOW)
            assertEquals(listOf(preview), state.value.director.notices)
            assertEquals(DirectorMode.WAITING_FOCUS, state.value.director.mode)
            rig.close(restored)
        }
    }

    private fun interruptAt(
        stop: Long,
        legacy: Boolean = false,
        saveAfterFast: Pace? = null,
    ) {
        val prior = if (legacy) persistentListOf(preview.copy(seq = null, preview = "")) else persistentListOf()
        val posted = stop == arrival
        val pace = saveAfterFast ?: Pace.NORMAL
        SaveRig(AtomicStore(MemoryFileSpace()), source = source).use { rig ->
            rig.savePartialHold(prior)
            val session = rig.open()
            val state = session.state
            assertEquals(DirectorMode.HOLDING, state.value.director.mode)
            assertEquals(prior, state.value.director.notices)
            rig.time.advance(stop)
            assertEquals(stop in typingStart until arrival, next in state.value.director.typing)
            assertEquals(if (posted) prior + preview else prior, state.value.director.notices)
            if (saveAfterFast != null) {
                session.intent(Intent.SetPace(Pace.FAST))
                rig.time.advance(NOW)
                assertEquals(Pace.FAST, state.value.director.pace)
                if (pace == Pace.NORMAL) session.intent(Intent.SetPace(pace))
            }
            val file = rig.pauseAndClose(session)
            val point = assertNotNull(file.current).director
            assertEquals(pace, point.pace)
            val paid = timing.scale((SPENT + stop).coerceAtMost(HOLD_MS), pace)
            assertEquals(if (posted) NOW else paid, point.elapsedHoldMs)
            val gap = timing.gapBefore(line, items.first().item, pace)
            val delay = if (posted) NOW else timing.scale(HOLD_MS, pace) - paid + gap + timing.typingFor(line, pace)
            rig.verifyDelivery(prior, delay, pace)
        }
    }

    private fun SaveRig.savePartialHold(prior: PersistentList<Notice>) {
        val session = open()
        session.intent(Intent.Unlock())
        session.intent(Intent.Focus(chat))
        time.advance(title.manifest.pacing.bubbleGapMs + SPENT)
        assertEquals(DirectorMode.HOLDING, session.state.value.director.mode)
        val file = pauseAndClose(session)
        val saved = assertNotNull(file.current)
        assertEquals(SPENT, saved.director.elapsedHoldMs)
        assertEquals(emptyList(), saved.director.notices)
        if (prior.isNotEmpty()) {
            val point = saved.director.copy(notices = prior)
            assertNotNull(store.save(file.copy(current = saved.copy(director = point))).getOrNull())
        }
    }

    private fun SaveRig.pauseAndClose(session: TitleSession): SaveFile {
        val before = session.state.value
        assertEquals(FIRST, before.view.revealed)
        session.intent(Intent.Pause)
        time.advance(NOW)
        close(session)
        val file = assertNotNull(store.load().getOrNull())
        val point = assertNotNull(file.current).director
        assertEquals(FIRST, point.revealed)
        assertEquals(before.director.notices.map { it.seq }, point.notices.map { it.seq })
        time.setEpochMs(file.updatedMs + TICK)
        return file
    }

    private fun SaveRig.verifyDelivery(
        prior: List<Notice>,
        delay: Long,
        pace: Pace,
    ) {
        val session = open()
        val state = session.state
        assertEquals(pace, state.value.director.pace)
        assertEquals(if (delay == NOW) SECOND else FIRST, state.value.restoredThrough)
        if (delay > NOW) {
            assertEquals(prior, state.value.director.notices)
            time.advance(delay.dec())
            assertEquals(FIRST, state.value.view.revealed)
            assertEquals(prior, state.value.director.notices)
            time.advance(TICK)
        }
        assertEquals(FIRST, state.value.view.revealed)
        assertEquals(DirectorMode.WAITING_FOCUS, state.value.director.mode)
        assertEquals(prior + preview, state.value.director.notices)
        session.intent(Intent.Focus(next))
        time.advance(NOW)
        assertEquals(SECOND, state.value.view.revealed)
        val lock = timing.scale(title.manifest.pacing.lockHoldMs, pace)
        time.advance(lock.dec())
        assertFalse(state.value.director.locked)
        assertNull(state.value.director.ending)
        time.advance(TICK)
        val ending = assertNotNull(state.value.director.ending)
        assertEquals("End", ending.text)
        time.advance(lock.dec())
        assertEquals(DirectorMode.HOLDING, state.value.director.mode)
        time.advance(TICK)
        assertEquals(DirectorMode.ENDED, state.value.director.mode)
        close(session)
    }

    private companion object {
        const val FIRST = 1
        const val SECOND = 2
        const val HOLD_SECONDS = 2
        const val HOLD_MS = 2_000L
        const val SPENT = 1_000L
        const val PAUSE_MS = 500L
        const val SECOND_MS = 1_000.0
        const val PART = 100L
        const val TICK = 1L
        const val NOW = 0L
    }
}
