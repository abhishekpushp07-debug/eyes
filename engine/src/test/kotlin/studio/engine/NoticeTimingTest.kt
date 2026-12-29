package studio.engine

import kotlinx.collections.immutable.persistentListOf
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import studio.engine.director.DirectorMode
import studio.engine.director.Notice
import studio.engine.director.PacingMath
import studio.engine.director.draft
import studio.engine.save.AtomicStore
import studio.engine.session.Intent
import studio.engine.session.TitleSession
import studio.engine.session.rebuild
import studio.engine.vm.Emit
import studio.engine.world.Item
import studio.engine.world.World
import studio.script.model.AttentionMode
import studio.script.model.ContactKind
import studio.script.model.TitleManifest
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.SysEvent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

internal class NoticeTimingTest {
    private val fixture = sample()
    private val title = fixture.first
    private val free = title.copy(manifest = freeManifest())
    private val threads = title.cast.threads
    private val first = OpContext.InThread(threads.first().id)
    private val next = OpContext.InThread(threads.first { it.id != first.id }.id)
    private val sender = title.cast.contacts.first { it.kind == ContactKind.PERSON && it.typing.indicator }
    private val ops =
        listOf(
            Op.Enter(first),
            Op.Sys(SysEvent("ledger.open")),
            Op.Enter(next),
            Op.Say(sender.id, Body.Text("Ready")),
            Op.Lock("End", true),
        )
    private val direction = mapOf("stage.3" to buildJsonObject { put("hold", HOLD_SECONDS) })
    private val episode = EpisodePack(fixture.second.header, ops, direction = direction).withHashes()
    private val step = CheckedVm.run(episode, World.start(title, episode))
    private val items = step.emits.filterIsInstance<Emit.ItemAdded>()
    private val line = items.last().item as Item.Bubble
    private val timing = PacingMath(title.manifest.pacing, title.cast)
    private val gap = timing.gapBefore(line, items.first().item)
    private val typing = timing.typingFor(line)
    private val store = AtomicStore(MemoryFileSpace())

    private fun rig() = SaveRig(store, source = SamplePacks { _, _ -> title to episode })

    private fun SaveRig.readFirst(): TitleSession {
        val session = open()
        session.intent(Intent.Unlock())
        session.intent(Intent.Focus(first))
        time.advance(timing.gapBefore(items.first().item, null))
        assertEquals(items.first().item.seq, session.state.value.view.revealed)
        assertTrue(
            session.state.value.director.notices
                .isEmpty(),
        )
        return session
    }

    @Test
    fun onlyTheNextChatWaitsAndThePreviewIsStillReadyAfterProcessDeath() {
        rig().use { rig ->
            val session = rig.readFirst()
            rig.time.advance(HOLD_MS + gap + typing - TICK)
            val before = session.state.value
            assertEquals(items.first().item.seq, before.view.revealed)
            assertTrue(before.director.notices.isEmpty())
            rig.time.advance(TICK)
            val waiting = session.state.value.director
            assertEquals(DirectorMode.WAITING_FOCUS, waiting.mode)
            assertEquals(line.seq, waiting.notices.single().seq)
            assertTrue(waiting.typing.isEmpty())
            rig.pauseAndClose(session)
        }
        rig().use { rig ->
            val session = rig.open()
            val waiting = session.state.value.director
            assertEquals(DirectorMode.WAITING_FOCUS, waiting.mode)
            assertEquals("Ready", waiting.notices.single().preview)
            assertTrue(waiting.typing.isEmpty())
            session.intent(Intent.Focus(next))
            rig.time.advance(NOW)
            val arrived = session.state.value
            assertEquals(line, arrived.view.items(next).last())
            assertTrue(arrived.director.notices.isEmpty())
            rig.close(session)
        }
    }

    @Test
    fun leavingDuringTypingAndReturningDuringPauseNeverReplaysThePreview() {
        rig().use { rig ->
            val session = rig.readFirst()
            session.intent(Intent.Focus(next))
            rig.time.advance(HOLD_MS + gap)
            assertEquals(
                sender.id,
                session.state.value.director.typing[next]
                    ?.contact,
            )
            session.intent(Intent.Focus(first))
            rig.time.advance(typing.dec())
            assertTrue(
                session.state.value.director.notices
                    .isEmpty(),
            )
            rig.time.advance(TICK)
            assertEquals(
                line.seq,
                session.state.value.director.notices
                    .single()
                    .seq,
            )
            session.intent(Intent.Pause)
            session.intent(Intent.Focus(next))
            rig.time.advance(typing)
            assertEquals(DirectorMode.PAUSED, session.state.value.director.mode)
            assertEquals(items.first().item.seq, session.state.value.view.revealed)
            session.intent(Intent.Resume)
            rig.time.advance(NOW)
            val arrived = session.state.value
            assertEquals(line, arrived.view.items(next).last())
            assertTrue(arrived.director.typing.isEmpty())
            assertTrue(arrived.director.notices.isEmpty())
            rig.close(session)
        }
    }

    private fun SaveRig.pauseAndClose(session: TitleSession) {
        session.intent(Intent.Pause)
        time.advance(NOW)
        close(session)
    }

    private fun freeManifest() =
        title.manifest.run {
            TitleManifest(
                id,
                name,
                version,
                engineApi,
                seasons = seasons,
                pacing = pacing,
                attention = AttentionMode.FREE,
            )
        }

    @Test
    fun restoringABlankFreeModePreviewCannotExposeTheNextLineOrSkipItsHold() {
        val empty = Op.Sys(SysEvent("ledger.open", mapOf("label" to "")))
        val script = listOf(Op.Enter(first), empty, Op.Say(sender.id, Body.Text("Later")), Op.Lock("End", true))
        val hold = mapOf("stage.2" to buildJsonObject { put("hold", HOLD_SECONDS) })
        val program = EpisodePack(episode.header, script, direction = hold).withHashes()
        val source = SamplePacks { _, _ -> free to program }
        SaveRig(store, source = source).use { rig ->
            val session = rig.open()
            session.intent(Intent.Unlock())
            rig.time.advance(free.manifest.pacing.bubbleGapMs)
            val before = session.state.value.director
            val notice = before.notices.single()
            assertEquals(DirectorMode.HOLDING, before.mode)
            assertEquals("", notice.preview)
            assertEquals(before.revealed, notice.seq)
            rig.pauseAndClose(session)

            val restored = rig.open()
            rig.time.advance(HOLD_MS.dec())
            val waiting = restored.state.value.director
            assertEquals(DirectorMode.HOLDING, waiting.mode)
            assertEquals(before.revealed, waiting.revealed)
            assertEquals(notice, waiting.notices.single())
            rig.time.advanceUntilIdle()
            assertEquals(before.revealed.inc(), restored.state.value.view.revealed)
            rig.close(restored)
        }
    }

    private fun sameSenderProgram(blank: Item.Bubble): EpisodePack {
        val script =
            listOf(Op.Enter(next), Op.Say(sender.id, blank.body), Op.Say(sender.id, line.body), Op.Lock("End", true))
        val hold = mapOf("stage.2" to buildJsonObject { put("hold", HOLD_SECONDS) })
        return EpisodePack(episode.header, script, direction = hold).withHashes()
    }

    @Test
    fun aLegacyFreeModeNoticeCannotSkipTheNextHoldForTheSameSender() = checkSameSenderHold(savedSeq = null)

    @Test
    fun aFutureFreeModeNoticeCannotSkipTheNextHoldForTheSameSender() = checkSameSenderHold(savedSeq = line.seq)

    private fun SaveRig.saveDuringHold(
        blank: Item.Bubble,
        savedSeq: Int?,
        program: EpisodePack,
    ): List<Notice> {
        val session = open()
        session.intent(Intent.Unlock())
        time.advance(timing.gapBefore(blank, null) + timing.typingFor(blank))
        val before = session.state.value.director
        val notice = before.notices.single()
        assertEquals(DirectorMode.HOLDING, before.mode)
        assertEquals("", notice.preview)
        assertEquals(line.seq.dec(), before.revealed)
        assertEquals(before.revealed, notice.seq)
        pauseAndClose(session)

        val file = assertNotNull(store.load().getOrNull())
        val current = assertNotNull(file.current)
        assertEquals(notice, current.director.notices.single())
        val saved = current.director.copy(notices = persistentListOf(notice.copy(seq = savedSeq)))
        val changed = file.copy(current = current.copy(director = saved))
        val direct = assertNotNull(rebuild(free, program, changed, current.seed).getOrNull())
        val expected = if (savedSeq == null) saved.notices else emptyList()
        assertEquals(expected, assertNotNull(direct.point).notices)
        assertNotNull(store.save(changed).getOrNull())
        val decoded = assertNotNull(store.load().getOrNull()?.current)
        assertEquals(saved.notices, decoded.director.notices)
        return expected
    }

    private fun checkSameSenderHold(savedSeq: Int?) {
        val blank = line.copy(body = Body.Text(""))
        val previous = line.seq.dec()
        val program = sameSenderProgram(blank)
        SaveRig(store, source = SamplePacks { _, _ -> free to program }).use { rig ->
            val expected = rig.saveDuringHold(blank, savedSeq, program)
            val restored = rig.open()
            assertEquals(previous, restored.state.value.restoredThrough)
            assertEquals(expected, restored.state.value.director.notices)
            rig.time.advance(HOLD_MS.dec())
            val waiting = restored.state.value.director
            assertEquals(DirectorMode.HOLDING, waiting.mode)
            assertEquals(previous, waiting.revealed)
            assertEquals(expected, waiting.notices)
            rig.time.advance(timing.gapBefore(line, blank) + typing)
            assertEquals(previous, restored.state.value.view.revealed)
            assertEquals(expected, restored.state.value.director.notices)
            rig.time.advance(TICK)
            val arrived = restored.state.value
            assertEquals(line.seq, arrived.view.revealed)
            assertEquals(line.body, (arrived.view.items(next).last() as Item.Bubble).body)
            val posted = arrived.director.notices.last()
            assertEquals(line.seq, posted.seq)
            assertEquals(expected + posted, arrived.director.notices)
            rig.close(restored)
        }
    }

    @Test
    fun aPostedFreeDraftSurvivesRecoveryExactlyOnce() {
        val draft = Op.Sys(SysEvent("draft.deleted", mapOf("text" to "Almost")))
        val program = EpisodePack(episode.header, listOf(Op.Enter(next), draft, Op.Lock("End", true))).withHashes()
        SaveRig(store, source = SamplePacks { _, _ -> free to program }).use { rig ->
            val session = rig.open()
            session.intent(Intent.Unlock())
            rig.time.advance(free.manifest.pacing.bubbleGapMs)
            val before = session.state.value.director
            assertNotNull(before.draft)
            val posted = before.notices.single()
            assertEquals(before.revealed.inc(), posted.seq)
            rig.pauseAndClose(session)

            val restored = rig.open()
            val resumed = restored.state.value
            assertEquals(posted.seq, resumed.restoredThrough)
            assertEquals(before.revealed, resumed.view.revealed)
            assertNotNull(resumed.director.draft)
            assertEquals(before.notices, resumed.director.notices)
            val pill = Item.Pill(assertNotNull(posted.seq), null, draft.event)
            rig.time.advance(free.draft(next, pill).sumOf { it.durationMs }.dec())
            assertEquals(before.revealed, restored.state.value.view.revealed)
            rig.time.advance(TICK)
            assertEquals(posted.seq, restored.state.value.view.revealed)
            assertEquals(before.notices, restored.state.value.director.notices)
            rig.time.advanceUntilIdle()
            assertEquals(emptyList(), restored.state.value.director.notices)
            rig.close(restored)
        }
    }

    private companion object {
        const val HOLD_SECONDS = 2
        const val HOLD_MS = 2_000L
        const val NOW = 0L
        const val TICK = 1L
    }
}
