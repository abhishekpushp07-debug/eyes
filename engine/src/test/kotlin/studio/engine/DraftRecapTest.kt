package studio.engine

import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import studio.engine.director.DirectorMode
import studio.engine.director.Recap
import studio.engine.director.draft
import studio.engine.save.AtomicStore
import studio.engine.save.SaveFile
import studio.engine.session.Intent
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.engine.world.Item
import studio.script.model.AttentionMode
import studio.script.model.TitleManifest
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.SysEvent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull

internal class DraftRecapTest {
    private val fixture = sample()
    private val manifest =
        fixture.first.manifest.run {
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
    private val title = fixture.first.copy(manifest = manifest)
    private val threads = title.cast.threads
    private val first = OpContext.InThread(threads.first().id)
    private val away = OpContext.InThread(threads.first { it.id != first.id }.id)
    private val burst = Op.Sys(SysEvent("banners", mapOf("list" to "Unaddressed detail")))
    private val draft = Op.Sys(SysEvent("draft.deleted", mapOf("text" to "Almost")))
    private val ops = listOf(Op.Enter(first), burst, draft, draft, Op.Lock("End", true))
    private val direction = mapOf("stage.2" to buildJsonObject { put("hold", HOLD_SECONDS) })
    private val episode = EpisodePack(fixture.second.header, ops, direction = direction).withHashes()
    private val gap = manifest.pacing.bubbleGapMs

    @Test
    fun clearedDraftStaysSilentAfterRecap() = checkDraft(clear = true, reopen = false, prior = false)

    @Test
    fun clearedDraftStaysSilentAfterReopen() = checkDraft(clear = true, reopen = true, prior = false)

    @Test
    fun clearedDraftKeepsPriorDismissalAfterRecap() = checkDraft(clear = true, reopen = false, prior = true)

    @Test
    fun clearedDraftKeepsPriorDismissalAfterReopen() = checkDraft(clear = true, reopen = true, prior = true)

    @Test
    fun liveDraftStaysPostedAfterRecap() = checkDraft(clear = false, reopen = false, prior = false)

    @Test
    fun liveDraftStaysPostedAfterReopen() = checkDraft(clear = false, reopen = true, prior = false)

    @Test
    fun liveDraftKeepsPriorDismissalAfterRecap() = checkDraft(clear = false, reopen = false, prior = true)

    @Test
    fun liveDraftKeepsPriorDismissalAfterReopen() = checkDraft(clear = false, reopen = true, prior = true)

    private fun checkDraft(
        clear: Boolean,
        reopen: Boolean,
        prior: Boolean,
    ) {
        val dismissed = if (prior) listOf(FIRST) else emptyList()
        val notices = if (clear) listOf(FIRST) else listOf(FIRST, SECOND)
        val source = SamplePacks { _, _ -> title to episode }
        SaveRig(AtomicStore(MemoryFileSpace()), source = source).use { rig ->
            val recap = rig.openRecap(dismissed)
            if (clear) {
                for (focus in listOf(first, away)) {
                    recap.intent(Intent.Focus(focus))
                    rig.time.advance(NOW)
                    val frame = recap.state.value
                    assertNotNull(frame.restoredRecap)
                    assertEquals(focus, frame.director.focus)
                    assertNull(frame.director.draft)
                    frame.checkRow(FIRST, notices, dismissed)
                }
            }
            val session =
                if (reopen) {
                    val file = rig.pauseAndClose(recap)
                    assertEquals(if (clear) dismissed + SECOND else dismissed, file.view.player.dismissedNotices)
                    rig.time.setEpochMs(file.updatedMs + TICK)
                    rig.open()
                } else {
                    recap.intent(Intent.DismissRecap(recap.state.value.playback))
                    rig.time.advance(NOW)
                    recap
                }
            assertEquals(if (reopen && clear) FIRST else SECOND, session.state.value.restoredThrough)
            rig.verifyDelivery(session, notices, dismissed)
        }
    }

    private fun SaveRig.openRecap(dismissed: List<Int>): TitleSession {
        val start = open()
        start.intent(Intent.Unlock())
        start.intent(Intent.Focus(away))
        time.advance(gap)
        assertEquals(DirectorMode.HOLDING, start.state.value.director.mode)
        if (dismissed.isNotEmpty()) start.intent(Intent.DismissNotice(start.state.value.playback, FIRST))
        time.advance(HOLD_MS + gap)
        val posted = start.state.value
        val notices = listOf(FIRST, SECOND)
        posted.checkRow(FIRST, notices, dismissed)
        assertEquals(first, assertNotNull(posted.director.draft).context)
        assertEquals(
            first,
            posted.director.notices
                .last()
                .context,
        )
        val file = pauseAndClose(start)
        assertEquals(dismissed, file.view.player.dismissedNotices)
        time.setEpochMs(file.updatedMs + Recap.RETURN_AFTER_MS + TICK)
        val recap = open()
        val frame = recap.state.value
        assertNotNull(frame.restoredRecap)
        assertFalse(frame.director.locked)
        assertEquals(away, frame.director.focus)
        assertNull(frame.director.draft)
        assertEquals(SECOND, frame.restoredThrough)
        frame.checkRow(FIRST, notices, dismissed)
        return recap
    }

    private fun SaveRig.verifyDelivery(
        session: TitleSession,
        notices: List<Int>,
        dismissed: List<Int>,
    ) {
        val active = session.state.value
        assertNull(active.restoredRecap)
        assertEquals(away, active.director.focus)
        active.checkRow(FIRST, notices, dismissed)
        assertEquals(first, assertNotNull(active.director.draft).context)
        val pill = Item.Pill(SECOND, null, draft.event)
        time.advance(title.draft(first, pill).sumOf { it.durationMs })
        session.state.value.checkRow(SECOND, notices, dismissed)
        time.advance(gap.dec())
        assertNull(session.state.value.director.draft)
        session.state.value.checkRow(SECOND, notices, dismissed)
        time.advance(TICK)
        assertEquals(first, assertNotNull(session.state.value.director.draft).context)
        session.state.value.checkRow(SECOND, notices + THIRD, dismissed)
        val file = pauseAndClose(session)
        assertEquals(dismissed, file.view.player.dismissedNotices)
    }

    private fun SessionState.checkRow(
        revealed: Int,
        notices: List<Int>,
        dismissed: List<Int>,
    ) {
        assertEquals(revealed, view.revealed)
        assertEquals(revealed, director.revealed)
        assertEquals(notices, director.notices.map { it.seq })
        assertEquals(dismissed, viewState.player.dismissedNotices)
    }

    private fun SaveRig.pauseAndClose(session: TitleSession): SaveFile {
        val before = session.state.value
        session.intent(Intent.Pause)
        time.advance(NOW)
        assertEquals(DirectorMode.PAUSED, session.state.value.director.mode)
        close(session)
        val file = assertNotNull(store.load().getOrNull())
        val point = assertNotNull(file.current).director
        assertEquals(before.view.revealed, point.revealed)
        assertEquals(before.director.notices.map { it.seq }, point.notices.map { it.seq })
        assertEquals(NOW, point.elapsedHoldMs)
        return file
    }

    private companion object {
        const val FIRST = 1
        const val SECOND = 2
        const val THIRD = 3
        const val HOLD_SECONDS = 2
        const val HOLD_MS = 2_000L
        const val NOW = 0L
        const val TICK = 1L
    }
}
