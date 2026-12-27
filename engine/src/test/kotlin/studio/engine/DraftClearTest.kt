package studio.engine

import studio.engine.director.DirectorMode
import studio.engine.director.NoticeKind
import studio.engine.director.Recap
import studio.engine.director.draft
import studio.engine.save.AtomicStore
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
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

internal class DraftClearTest {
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
    private val first =
        OpContext.InThread(
            title.cast.threads
                .first()
                .id,
        )
    private val away =
        OpContext.InThread(
            title.cast.threads
                .first { it.id != first.id }
                .id,
        )
    private val draft = Op.Sys(SysEvent("draft.deleted", mapOf("text" to "Almost")))
    private val burst = Op.Sys(SysEvent("banners", mapOf("list" to "Unaddressed detail")))
    private val gap = manifest.pacing.bubbleGapMs

    private enum class Stop { BEFORE_GAP, STAY, LEAVE }

    private fun rig(vararg rows: Op): SaveRig {
        val script = listOf(Op.Enter(first), *rows, Op.Lock("End", true))
        val episode = EpisodePack(fixture.second.header, script).withHashes()
        return SaveRig(AtomicStore(MemoryFileSpace()), source = SamplePacks { _, _ -> title to episode })
    }

    private fun SaveRig.pause(session: TitleSession) {
        session.intent(Intent.Pause)
        time.advance(NOW)
        assertEquals(DirectorMode.PAUSED, session.state.value.director.mode)
    }

    private fun SaveRig.saved() = assertNotNull(store.load().getOrNull())

    private fun SaveRig.pauseAt(stop: Stop): TitleSession {
        val session = open()
        session.intent(Intent.Unlock())
        session.intent(Intent.Focus(away))
        time.advance(gap.dec())
        assertNull(session.state.value.director.draft)
        assertTrue(
            session.state.value.director.notices
                .isEmpty(),
        )
        if (stop != Stop.BEFORE_GAP) {
            time.advance(TICK)
            val posted = session.state.value.director
            assertEquals(NONE, posted.revealed)
            assertEquals(first, assertNotNull(posted.draft).context)
            assertEquals(FIRST, posted.notices.single().seq)
            session.intent(Intent.Focus(first))
            time.advance(NOW)
            assertTrue(
                session.state.value.director.notices
                    .isEmpty(),
            )
            if (stop == Stop.LEAVE) session.intent(Intent.Focus(away))
        }
        pause(session)
        val paused = session.state.value.director
        assertEquals(if (stop == Stop.STAY) first else away, paused.focus)
        assertTrue(paused.notices.isEmpty())
        assertTrue(
            session.state.value.viewState.player.dismissedNotices
                .isEmpty(),
        )
        return session
    }

    @Test
    fun savingBeforeTheGapStillAllowsTheFirstNotice() = checkDelivery(Stop.BEFORE_GAP)

    @Test
    fun stayingInTheDraftThreadKeepsTheNoticeCleared() = checkDelivery(Stop.STAY)

    @Test
    fun leavingTheDraftThreadKeepsTheNoticeCleared() = checkDelivery(Stop.LEAVE)

    private fun SaveRig.reopen(
        session: TitleSession,
        stop: Stop,
    ): TitleSession {
        close(session)
        val file = saved()
        val point = assertNotNull(file.current).director
        assertEquals(NONE, point.revealed)
        assertTrue(point.notices.isEmpty())
        val marker = if (stop == Stop.BEFORE_GAP) emptyList() else listOf(FIRST)
        assertEquals(marker, file.view.player.dismissedNotices)
        time.advance(TICK)
        val restored = open()
        assertTrue(
            restored.state.value.viewState.player.dismissedNotices
                .isEmpty(),
        )
        assertTrue(
            restored.state.value.director.notices
                .isEmpty(),
        )
        return restored
    }

    private fun checkDelivery(stop: Stop) {
        checkDelivery(stop, reopen = false)
        checkDelivery(stop, reopen = true)
    }

    private fun checkDelivery(
        stop: Stop,
        reopen: Boolean,
    ) {
        rig(draft).use { rig ->
            val paused = rig.pauseAt(stop)
            val session = if (reopen) rig.reopen(paused, stop) else paused.apply { intent(Intent.Resume) }
            if (stop == Stop.BEFORE_GAP) {
                rig.time.advance(if (reopen) gap.dec() else NOW)
                assertNull(session.state.value.director.draft)
                assertTrue(
                    session.state.value.director.notices
                        .isEmpty(),
                )
                rig.time.advance(TICK)
            } else {
                rig.time.advance(gap)
            }
            val active = session.state.value.director
            assertEquals(NONE, active.revealed)
            assertEquals(first, assertNotNull(active.draft).context)
            val expected = if (stop == Stop.BEFORE_GAP) listOf(FIRST) else emptyList()
            assertEquals(expected, active.notices.map { it.seq }, "stop=$stop reopen=$reopen")
            assertTrue(
                session.state.value.viewState.player.dismissedNotices
                    .isEmpty(),
            )
            rig.close(session)
        }
    }

    @Test
    fun aDraftFirstSeenInFocusDropsOnlyItsOwnDismissalOnReveal() {
        rig(burst, draft, draft).use { rig ->
            val prior = rig.saveFocusedDraft()
            rig.time.advance(TICK)
            val restored = rig.open()
            assertEquals(listOf(FIRST), restored.state.value.viewState.player.dismissedNotices)
            assertEquals(prior.director.notices, restored.state.value.director.notices)
            assertNotNull(restored.state.value.director.draft)
            assertEquals(prior.director.notices, restored.state.value.director.notices)
            val pill = Item.Pill(SECOND, null, draft.event)
            rig.time.advance(title.draft(first, pill).sumOf { it.durationMs })
            assertEquals(SECOND, restored.state.value.view.revealed)
            assertEquals(prior.director.notices, restored.state.value.director.notices)
            rig.pause(restored)
            rig.close(restored)
            val revealed = rig.saved()
            assertEquals(SECOND, assertNotNull(revealed.current).director.revealed)
            assertEquals(listOf(FIRST), revealed.view.player.dismissedNotices)

            val next = rig.open()
            rig.time.advance(gap)
            assertNotNull(next.state.value.director.draft)
            assertEquals(
                listOf(FIRST, THIRD),
                next.state.value.director.notices
                    .map { it.seq },
            )
            assertEquals(listOf(FIRST), next.state.value.viewState.player.dismissedNotices)
            rig.close(next)
            assertEquals(
                listOf(FIRST),
                rig
                    .saved()
                    .view.player.dismissedNotices,
            )
        }
    }

    @Test
    fun aDismissedDraftSurvivesClosingAnUndismissedRecap() {
        rig(burst, draft).use { rig ->
            val prior = rig.saveFocusedDraft()
            rig.time.setEpochMs(rig.saved().updatedMs + Recap.RETURN_AFTER_MS + TICK)
            val recap = rig.open()
            assertNotNull(recap.state.value.restoredRecap)
            assertNull(recap.state.value.director.draft)
            rig.pause(recap)
            rig.close(recap)
            val saved = rig.saved()
            assertEquals(listOf(FIRST, SECOND), saved.view.player.dismissedNotices)
            rig.time.setEpochMs(saved.updatedMs + Recap.RETURN_AFTER_MS + TICK)
            val next = rig.open()
            assertNotNull(next.state.value.restoredRecap)
            next.intent(Intent.DismissRecap(next.state.value.playback))
            rig.time.advance(NOW)
            assertNotNull(next.state.value.director.draft)
            assertEquals(prior.director.notices, next.state.value.director.notices)
            assertEquals(listOf(FIRST), next.state.value.viewState.player.dismissedNotices)
            rig.close(next)
        }
    }

    @Test
    fun aFinishedEpisodeKeepsItsPriorDismissals() {
        rig(burst).use { rig ->
            val session = rig.open()
            session.intent(Intent.Unlock())
            session.intent(Intent.Focus(first))
            rig.time.advance(gap)
            session.intent(Intent.DismissNotice(session.state.value.playback, FIRST))
            rig.time.advanceUntilIdle()
            rig.close(session)
            val saved = rig.saved()
            assertNull(saved.current)
            assertEquals(listOf(FIRST), saved.view.player.dismissedNotices)
            val next = rig.open()
            assertEquals(saved.view.player.dismissedNotices, next.state.value.viewState.player.dismissedNotices)
            rig.close(next)
        }
    }

    private fun SaveRig.saveFocusedDraft(): SessionState {
        val session = open()
        session.intent(Intent.Unlock())
        session.intent(Intent.Focus(first))
        time.advance(gap)
        val prior = session.state.value
        assertEquals(FIRST, prior.view.revealed)
        assertEquals(
            NoticeKind.BURST,
            prior.director.notices
                .single()
                .kind,
        )
        session.intent(Intent.DismissNotice(prior.playback, FIRST))
        time.advance(gap)
        assertEquals(first, assertNotNull(session.state.value.director.draft).context)
        session.intent(Intent.Focus(away))
        pause(session)
        assertEquals(away, session.state.value.director.focus)
        assertEquals(listOf(FIRST), session.state.value.viewState.player.dismissedNotices)
        assertEquals(prior.director.notices, session.state.value.director.notices)
        close(session)
        assertEquals(listOf(FIRST, SECOND), saved().view.player.dismissedNotices)

        return prior
    }

    private companion object {
        const val NONE = 0
        const val FIRST = 1
        const val SECOND = 2
        const val THIRD = 3
        const val NOW = 0L
        const val TICK = 1L
    }
}
