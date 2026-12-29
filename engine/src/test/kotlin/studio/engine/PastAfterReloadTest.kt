package studio.engine

import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.launch
import studio.engine.director.RevealedWorld
import studio.engine.save.AtomicStore
import studio.engine.session.Intent
import studio.engine.session.SessionStatus
import studio.engine.session.TitleSession
import studio.engine.session.rebuild
import studio.engine.vm.Input
import studio.engine.world.SeasonState
import studio.script.model.ContactKind
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

/** Whoever reads the whole story asks the past and the running frame. A reload may not take an episode from both. */
internal class PastAfterReloadTest {
    private val fixture = sample()
    private val title = fixture.first
    private val thread =
        title.cast.threads
            .first()
    private val chat = OpContext.InThread(thread.id)
    private val me =
        title.cast.contacts
            .first { it.kind == ContactKind.ME }
            .id
    private val peer = thread.members.first { it != me }

    private fun say(text: String) = Op.Say(peer, Body.Text(text))

    @Test
    fun aFinishedEpisodeStillLeadsBackAfterAReload() {
        val pack = EpisodePack(fixture.second.header, listOf(Op.Enter(chat), say("Start"), Op.Lock("End", true)))
        val source = SamplePacks { _, _ -> title to pack.withHashes() }
        SaveRig(AtomicStore(MemoryFileSpace()), source = source).use { rig ->
            val session = rig.open()
            session.intent(Intent.Unlock())
            session.intent(Intent.Focus(chat))
            rig.time.advanceUntilIdle()
            assertEquals(SessionStatus.EPISODE_ENDED, session.state.value.status)
            assertEquals(listOf(FIRST), written(rig, session))
            rig.close(session)
            val again = rig.open()
            assertEquals(listOf(FIRST), written(rig, again))
            again.intent(Intent.StartEpisode(FIRST.inc()))
            rig.time.advance(NOW)
            assertEquals(listOf(FIRST), written(rig, again))
            rig.close(again)
        }
    }

    @Test
    fun aPlayedEpisodeReopensInTheWorldItEndedIn() {
        val prior = finishedEpisode(title.manifest.id.value, SECONDS)
        val result =
            prior.after.season.results
                .single()
        val store = AtomicStore(MemoryFileSpace())
        checkNotNull(store.save(prior.after).getOrNull())
        SaveRig(store).use { rig ->
            val session = rig.open()
            val frame = session.state.value
            assertEquals(prior.world.copy(result = result), frame.view.raw)
            assertEquals(prior.world.seq, frame.view.revealed)
            assertEquals(prior.world.seq, frame.restoredThrough)
            assertEquals(SessionStatus.EPISODE_ENDED, frame.status)
            assertTrue((FIRST..frame.view.revealed).any { frame.view.answerOf(it) != null })
            val (id, thread) =
                prior.world.threads.entries
                    .first { it.value.items.isNotEmpty() }
            session.intent(Intent.Play(Input.SavePin(id, thread.items.last().seq)))
            rig.time.advance(NOW)
            assertSame(frame.view.raw, session.world)
            rig.close(session)
            assertEquals(prior.after.season, store.load().getOrNull()?.season)
        }
    }

    /** An update can make an old journal unplayable. The player still stands behind the episode he finished. */
    @Test
    fun anEpisodeThatNoLongerPlaysKeepsItsRecordedResult() {
        val prior = finishedEpisode(title.manifest.id.value, SECONDS)
        val result =
            prior.after.season.results
                .single()
        val broken = result.copy(replay = result.replay.copy(codes = persistentListOf(Int.MAX_VALUE)))
        val file = prior.after.copy(season = SeasonState().record(broken))
        val boot = assertNotNull(rebuild(title, fixture.second, file, SEED).getOrNull())
        assertEquals(broken, boot.step.world.result)
        assertEquals(broken.carry.flags, boot.step.world.flags)
        assertEquals(NONE, boot.point?.revealed)
        assertNull(boot.story)
    }

    /** What a reader of the whole story gets: every past episode, then the running one. */
    private fun written(
        rig: SaveRig,
        session: TitleSession,
    ): List<Int?> {
        val frame = session.state.value
        var past = emptyList<RevealedWorld>()
        rig.time.scope.launch { past = session.pastEpisodes(frame) }
        rig.time.advance(NOW)
        return (past + frame.view).flatMap { view -> (FIRST..view.revealed).map(view::pcOf) }
    }

    private companion object {
        const val NOW = 0L
        const val NONE = 0
        const val FIRST = 1
        const val SECONDS = 70L
        const val SEED = 0L
    }
}
