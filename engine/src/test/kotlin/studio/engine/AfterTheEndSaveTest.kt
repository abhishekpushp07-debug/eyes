package studio.engine

import kotlinx.coroutines.CoroutineDispatcher
import studio.engine.save.AtomicStore
import studio.engine.save.SaveFile
import studio.engine.session.Checkpoint
import studio.engine.session.Intent
import studio.engine.session.SessionSave
import studio.engine.session.SessionStatus
import studio.engine.session.SessionStorage
import studio.engine.session.ViewState
import studio.engine.session.rebuild
import studio.engine.vm.Journal
import studio.engine.world.SeasonState
import studio.engine.world.World
import kotlin.coroutines.ContinuationInterceptor
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The last episode is over and its result stands. What the player opens after it is kept like everything before. */
internal class AfterTheEndSaveTest {
    private val fixture = sample()
    private val space = MemoryFileSpace()
    private val store = AtomicStore(space)

    init {
        val (title, pack) = fixture
        val season = SeasonState().record(World.start(title, pack).finish())
        checkNotNull(store.save(SaveFile(title.manifest.id, title.manifest.version, season)).getOrNull())
    }

    @Test
    fun whatIsOpenedAfterTheEndIsThereAgain() {
        val before = file()
        SaveRig(store).use { rig ->
            val session = rig.open()
            assertEquals(SessionStatus.EPISODE_ENDED, session.state.value.status)
            session.intent(Intent.View(ViewState(route = "app/later")))
            rig.close(session)
            val again = rig.open()
            assertEquals("app/later", again.state.value.viewState.route)
            assertEquals(SessionStatus.EPISODE_ENDED, again.state.value.status)
            rig.close(again)
        }
        assertEquals(before.season, file().season)
        assertNull(file().current)
    }

    @Test
    fun nothingIsWrittenWhenNothingChanged() {
        val written = bytes()
        SaveRig(store).use { rig ->
            val session = rig.open()
            rig.time.advance(MINUTE_MS)
            session.intent(Intent.View(session.state.value.viewState))
            rig.time.advance(MINUTE_MS)
            rig.close(session)
            assertEquals(written, bytes())
            rig.close(rig.open().also { it.intent(Intent.View(ViewState(route = "app/later"))) })
            assertNotEquals(written, bytes())
        }
    }

    /** No intent sets the mark yet: the phase that shows the names brings its own. The road to the disk is open. */
    @Test
    fun theNamesAfterTheLastEpisodeAreSeenOnlyOnce() {
        SaveRig(store).use { rig ->
            val session = rig.open()
            val frame = session.state.value
            rig.close(session)
            val dispatcher = assertIs<CoroutineDispatcher>(rig.time.scope.coroutineContext[ContinuationInterceptor])
            val boot = assertNotNull(rebuild(fixture.first, fixture.second, file(), SEED).getOrNull())
            val storage = SessionStorage(store, dispatcher).also { it.boot = boot }
            val save = SessionSave(rig.time.scope, storage, fixture.first, rig.time.clock) { _, _, _, _ -> }
            val state = Checkpoint(boot.pack, boot.step.world, Journal(), assertNotNull(boot.point), boot.carry, SEED)
            val seen = frame.copy(viewState = ViewState(ViewState.Player(creditsSeen = true)))
            save.capture(state, seen, RUN, false)
            rig.time.advanceUntilIdle()
            val again = rig.open()
            assertTrue(again.state.value.viewState.player.creditsSeen)
            rig.close(again)
        }
    }

    private fun file(): SaveFile = assertNotNull(store.load().getOrNull())

    private fun bytes(): Map<String, List<Byte>> = space.files.mapValues { it.value.toList() }

    private companion object {
        const val SEED = 0L
        const val RUN = 1
        const val MINUTE_MS = 60_000L
    }
}
