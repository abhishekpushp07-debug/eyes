package studio.engine

import kotlinx.collections.immutable.persistentListOf
import studio.engine.director.DirectorSnapshot
import studio.engine.director.Pace
import studio.engine.save.AtomicStore
import studio.engine.save.CurrentEpisode
import studio.engine.save.SaveFile
import studio.engine.session.SessionNotice
import studio.engine.session.SessionStatus
import studio.engine.session.ViewState
import studio.engine.vm.Input
import studio.engine.vm.Journal
import studio.engine.vm.Vm
import studio.engine.world.World
import studio.kernel.ContactId
import studio.kernel.Outcome
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

internal class RevealUpdateTest {
    @Test
    fun aShorterReplayWithTheSamePackHashRestartsOnceInsteadOfLockingOutThePlayer() {
        val file = miniSave()
        val episode = assertNotNull(file.current)
        val point = episode.director
        val ahead = episode.copy(director = point.copy(revealed = point.revealed.inc()))
        val store = AtomicStore(MemoryFileSpace())
        assertIs<Outcome.Ok<Unit>>(store.save(file.copy(current = ahead)))
        SaveRig(store).use { rig ->
            val session = rig.open()
            assertEquals(SessionStatus.PLAYING, session.state.value.status)
            assertEquals(SessionNotice.EPISODE_RESTARTED_BY_UPDATE, session.state.value.notice)
            assertTrue(session.journal.inputs.isEmpty())
            rig.close(session)
            val reopened = rig.open()
            assertNull(reopened.state.value.notice)
            assertTrue(reopened.journal.inputs.isEmpty())
            rig.close(reopened)
        }
    }

    @Test
    fun showingAnEarlierActionRestartsInsteadOfRevealingOutOfOrder() {
        val (title, base) = sample()
        assertTrue(title.manifest.showActions)
        val start = World.start(title, base).copy(showActions = false)
        val contact =
            start.cast.contacts
                .first { it.id != start.player }
                .id
        val chat =
            OpContext.InThread(
                start.cast.threads
                    .first { contact in it.members }
                    .id,
            )
        val pack = actionPack(base, chat, start.player, contact)
        val choose = Input.Choose(FIRST, FIRST)
        val chosen = validStep(pack, Vm.run(pack, start).world, choose)
        val sent = validStep(pack, chosen.world, Input.Send)
        val point = DirectorSnapshot(revealed = chosen.world.seq, focus = chat, locked = false, pace = Pace.INSTANT)
        val finished = point.copy(revealed = sent.world.seq, completedEmits = sent.emits.size)
        val journal = Journal().append(choose).append(Input.Send)
        val episode =
            CurrentEpisode(start.episode, pack.header.contentHash, pack.header.structureHash, journal = journal)
        val store = AtomicStore(MemoryFileSpace())
        SaveRig(store, source = SamplePacks { _, _ -> title to pack }).use { rig ->
            for (cursor in listOf(point, finished)) {
                val file =
                    SaveFile(title.manifest.id, title.manifest.version, current = episode.copy(director = cursor))
                assertIs<Outcome.Ok<Unit>>(store.save(file))
                val session = rig.open()
                assertEquals(SessionStatus.PLAYING, session.state.value.status)
                assertEquals(SessionNotice.EPISODE_RESTARTED_BY_UPDATE, session.state.value.notice)
                assertTrue(session.journal.inputs.isEmpty())
                rig.close(session)
            }
        }
    }

    private fun actionPack(
        base: EpisodePack,
        chat: OpContext.InThread,
        player: ContactId,
        contact: ContactId,
    ): EpisodePack {
        val ops =
            listOf(
                Op.Enter(chat),
                Op.Ask(FIRST),
                Op.Say(player, Body.Text("Ask")),
                Op.Say(contact, Body.Text("Reply")),
                Op.Say(player, Body.Text("Continue")),
                Op.Lock("End", true),
            )
        val ask = InteractionDef(Presentation.CARD, null, Resolution.COMMIT, "Pick", null, listOf(OptionDef("Open")))
        return EpisodePack(base.header, ops, listOf(ask)).withHashes()
    }

    @Test
    fun restartingAnUpdatedEpisodeKeepsNotebookPagesFromThePreviousEpisode() {
        val (title, pack) = sample(episode = SECOND_EPISODE)
        val key = World.start(title, pack).episode
        val current = CurrentEpisode(key, "previous content", "previous structure")
        val priorPage = ViewState.PagePin(key.season.value, key.episode.dec(), FIRST)
        val view =
            ViewState(
                player =
                    ViewState.Player(
                        coached = persistentListOf("compare"),
                        pagePins = persistentListOf(priorPage, priorPage.copy(episode = key.episode)),
                    ),
            )
        val store = AtomicStore(MemoryFileSpace())
        val file = SaveFile(title.manifest.id, title.manifest.version, current = current, view = view)
        assertIs<Outcome.Ok<Unit>>(store.save(file))
        SaveRig(store).use { rig ->
            val session = rig.open()
            val state = session.state.value
            assertEquals(SessionNotice.EPISODE_RESTARTED_BY_UPDATE, state.notice)
            assertEquals(listOf(priorPage), state.viewState.pagePins)
            assertEquals(view.coached, state.viewState.coached)
            rig.close(session)
        }
        val persisted = assertNotNull(store.load().getOrNull())
        assertEquals(listOf(priorPage), persisted.view.pagePins)
    }

    private companion object {
        const val FIRST = 0
        const val SECOND_EPISODE = 2
    }
}
