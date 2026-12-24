package studio.engine

import kotlinx.coroutines.launch
import studio.engine.director.DirectorMode
import studio.engine.save.AtomicStore
import studio.engine.session.Intent
import studio.engine.session.SessionState
import studio.engine.session.SessionStatus
import studio.engine.session.TitleSession
import studio.engine.vm.Input
import studio.engine.vm.WorldHash
import studio.engine.world.Carry
import studio.engine.world.World
import studio.kernel.Rng
import studio.script.model.ir.OpContext
import studio.testkit.FaultyFileSpace
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

internal class SaveLoadLoopTest {
    @Test
    fun aSeededPlayerCanDropEverySessionAndFinishBothEpisodes() {
        val uninterrupted = run(reload = false, failures = false)
        assertEquals(uninterrupted, run(reload = true, failures = false))
        assertEquals(uninterrupted, run(reload = true, failures = true))
    }

    @Test
    fun anAbruptKillKeepsTheLastInputAndEveryRevealAtLeastTwoSecondsOld() {
        val disk = MemoryFileSpace()
        val store = AtomicStore(disk)
        val (floor, before) =
            SaveRig(store).use { rig ->
                ReloadPlayer(rig, reload = false).playPastDirtyReveal()
            }
        disk.kill()
        SaveRig(store).use { rig ->
            val after = rig.open().state.value
            assertEquals(before.committedInputs, after.committedInputs)
            assertEquals(WorldHash.of(before.view.raw), WorldHash.of(after.view.raw))
            assertTrue(after.director.revealed in floor..before.director.revealed)
        }
    }

    private fun run(
        reload: Boolean,
        failures: Boolean,
    ): List<String> {
        val faults = FaultyFileSpace(failWrite = { failures && it % FREQUENCY == NONE })
        val store = AtomicStore(faultyFiles(MemoryFileSpace(), faults))
        return SaveRig(store).use { rig ->
            val play = ReloadPlayer(rig, reload)
            val hashes = listOf(play.episode(FIRST), play.episode(SECOND))
            val count = play.matches
            if (reload) {
                assertEquals(DROPS, count)
                if (failures) assertTrue(faults.writes >= FREQUENCY)
                System.out.appendLine(
                    "Matched $count/$DROPS reopens, failures enabled $failures, ${faults.writes} writes",
                )
            }
            hashes
        }
    }
}

/** Input selection and interruption timing have separate streams, so a reload cannot change the route. */
private class ReloadPlayer(
    private val rig: SaveRig,
    private val reload: Boolean,
) {
    private val time = rig.time
    private var current: TitleSession? = rig.open()
    private val session: TitleSession get() = checkNotNull(current)
    private var carry = Carry()
    private var timing = Rng(SEED).fork("reload-instants")
    var matches: Int = NONE
        private set

    fun episode(number: Int): String {
        if (number != FIRST) post(Intent.StartEpisode(number))
        val (title, pack) = sample(episode = number)
        val origin = World.start(title, pack, carry)
        val route = randomPlay(pack, origin, SEED + number)
        assertTrue(route.isNotEmpty())
        val stops = IntArray(route.size)
        if (reload) repeat(DROPS / SECOND) { stops[draw(route.size)]++ }
        route.forEachIndexed { index, input ->
            repeat(stops[index]) { interrupt() }
            awaitInput(input)
            post(Intent.Play(input))
        }
        finish()
        assertEquals(SessionStatus.EPISODE_ENDED, session.state.value.status)
        assertEquals(route.size, session.journal.inputs.size)
        carry = assertNotNull(session.world.result).carry
        return WorldHash.of(session.world)
    }

    fun playPastDirtyReveal(): Pair<Int, SessionState> {
        val store = rig.store
        val (title, pack) = sample()
        val route = randomPlay(pack, World.start(title, pack), SEED + FIRST)
        for (input in route) {
            awaitInput(input)
            post(Intent.Play(input))
            val deadline = time.nowMs + MAX_DELAY
            while (time.nowMs < deadline) {
                time.advance(SAMPLE_MS)
                val state = session.state.value
                val screen = state.director
                val saved = assertNotNull(store.load().getOrNull()?.current)
                if (state.committedInputs > NONE && screen.revealed > saved.director.revealed) {
                    time.advance(REVEAL_INTERVAL)
                    return screen.revealed to session.state.value
                }
                if (screen.mode == DirectorMode.WAITING_FOCUS || screen.locked) attend()
            }
        }
        error("The route never exposed an unsaved reveal")
    }

    private fun finish() {
        repeat(LIMIT) {
            time.advanceUntilIdle()
            val state = session.state.value
            val screen = state.director
            if (state.status == SessionStatus.EPISODE_ENDED) return
            check(screen.mode == DirectorMode.WAITING_FOCUS || screen.locked) {
                "Stalled at episode ${session.world.episode.episode} in ${screen.mode} after ${session.journal.inputs.size}"
            }
            attend()
        }
        error("Ending lock did not settle")
    }

    private fun interrupt() {
        val screen = session.state.value.director
        if (screen.mode == DirectorMode.WAITING_FOCUS && draw(SECOND) == NONE) attend()
        time.advance(draw(MAX_DELAY).inc().toLong())
        post(Intent.Pause)
        val before = session.state.value
        var written = false
        time.scope.launch { written = session.flush() }
        time.advance(NOW)
        assertTrue(written)
        rig.close(session)
        current = null
        current = rig.open()
        compare(before, session.state.value)
        matches++
    }

    private fun awaitInput(input: Input) {
        repeat(LIMIT) {
            time.advanceUntilIdle()
            val screen = session.state.value.director
            when {
                screen.mode == DirectorMode.WAITING_FOCUS || screen.locked -> attend()
                screen.mode == DirectorMode.IDLE && (input != Input.Send || screen.ready != null) -> return
                else -> error("No playable input at reveal ${screen.revealed}")
            }
        }
        error("Focus did not settle")
    }

    private fun attend() {
        val screen = session.state.value.director
        val notice = screen.notices.lastOrNull()
        if (screen.locked) post(Intent.Unlock(notice)) else post(Intent.Focus(assertNotNull(notice).context))
    }

    private fun post(intent: Intent) {
        session.intent(intent)
        time.advance(NOW)
        assertNull(session.state.value.lastRejection)
    }

    private fun draw(bound: Int): Int {
        val (value, next) = timing.nextInt(bound)
        timing = next
        return value
    }
}

private fun compare(
    before: SessionState,
    after: SessionState,
) {
    val old = before.view
    val now = after.view
    val contexts =
        old.raw.threads.keys
            .map { OpContext.InThread(it) } + old.raw.timelines.keys
    assertEquals(old.revealed, now.revealed)
    assertEquals(old.storyClock, now.storyClock)
    assertEquals(old.interaction, now.interaction)
    assertEquals(old.offers, now.offers)
    for (context in contexts) assertEquals(old.items(context), now.items(context))
    assertEquals(before.viewState, after.viewState)
    assertEquals(before.director.focus, after.director.focus)
    assertEquals(before.director.locked, after.director.locked)
    assertEquals(before.director.notices, after.director.notices)
    assertEquals(before.director.receipts, after.director.receipts)
    assertEquals(WorldHash.of(old.raw), WorldHash.of(now.raw))
}

private const val SEED = 19_981L
private const val MAX_DELAY = 3_500
private const val LIMIT = 100
private const val DROPS = 200
private const val FREQUENCY = 10
private const val FIRST = 1
private const val SECOND = 2
private const val NOW = 0L
private const val NONE = 0
private const val REVEAL_INTERVAL = 2_000L
private const val SAMPLE_MS = 50L
