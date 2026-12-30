package studio.engine

import kotlinx.collections.immutable.toPersistentMap
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import studio.engine.director.Cue
import studio.engine.director.DirectorMode
import studio.engine.director.DirectorSnapshot
import studio.engine.director.DirectorState
import studio.engine.director.Gate
import studio.engine.director.RevealLoop
import studio.engine.director.RevealedWorld
import studio.engine.director.restore
import studio.engine.director.snapshot
import studio.engine.vm.Input
import studio.engine.vm.Journal
import studio.engine.vm.ReplayResult
import studio.engine.vm.Replayer
import studio.engine.vm.WorldHash
import studio.engine.world.World
import studio.kernel.Rng
import studio.script.model.CanonicalJson
import studio.script.model.PacingProfile
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.SysEvent
import studio.testkit.TimedState
import studio.testkit.VirtualDirector
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

internal class DirectorSnapshotTest {
    private val fixture = sample()
    private val title = fixture.first
    private val pack = fixture.second
    private val start = World.start(title, pack)

    /** An older save has no clocks, and one without a running clock does not mention them. */
    @Test
    fun aClockIsWrittenOnlyWhileItRuns() {
        val quiet = CanonicalJson.encode(DirectorSnapshot.serializer(), DirectorSnapshot()).decodeToString()
        assertFalse("clocks" in quiet, quiet)
        val running = DirectorSnapshot(clocks = DirectorSnapshot.Clocks(question = COUNT, questionMs = SEED))
        val bytes = CanonicalJson.encode(DirectorSnapshot.serializer(), running)
        assertEquals(running, Json.decodeFromString(DirectorSnapshot.serializer(), bytes.decodeToString()))
        assertEquals(DirectorSnapshot(), Json.decodeFromString(DirectorSnapshot.serializer(), quiet))
    }

    @Test
    fun fiftyRestartsPreserveTheVisiblePrefixAndRemainingOrder() {
        val control =
            Walk().use { path ->
                path.play()
                Control(path.time.timeline(), path.cues.toList(), WorldHash.of(path.step.world))
            }
        var rng = Rng(SEED)
        repeat(COUNT) {
            val (instant, next) =
                rng.nextInt(
                    control.timeline
                        .last()
                        .atMs
                        .toInt(),
                )
            rng = next
            Walk().use { path ->
                path.play(instant.toLong())
                val expected = path.visible()
                val revealed = path.state.revealed
                path.time.director.pause()
                path.time.advance(NOW)
                val point = path.time.director.snapshot()
                Walk(path.journal, point).use { restored ->
                    assertEquals(revealed, restored.state.revealed)
                    compareViews(expected, restored.visible(), path.step.world)
                    restored.play()
                    assertEquals(control.finalHash, WorldHash.of(restored.step.world))
                    assertEquals(control.cues.drop(path.cues.size), restored.cues)
                    val resumed = restored.time.timeline()
                    val actual = resumed.zipWithNext().filter { (a, b) -> a.state.revealed != b.state.revealed }
                    assertEquals(
                        (revealed.inc()..restored.step.world.seq).toList(),
                        actual.map { it.second.state.revealed },
                    )
                    compareRemaining(control.timeline.remaining(revealed), resumed.remaining(revealed))
                }
            }
        }
    }

    // The interrupted skippable wait starts over. From the next reveal, compare all presentation
    // changes and their relative timing, excluding the player's own polling delay at a decision.
    private fun List<TimedState<DirectorState>>.remaining(revealed: Int): List<TimedState<DirectorState>> {
        // That he has read is said once before a tool, and sooner after a break. It is no change of the story.
        val told =
            filterIndexed { index, event ->
                getOrNull(index.dec())?.let { event.state.onlyRead(it.state) } !=
                    true
            }
        val tail = told.dropWhile { it.state.revealed <= revealed && it.state.mode != DirectorMode.ENDED }
        return tail.mapIndexed { index, event ->
            val previous = tail.getOrNull(index.dec())
            val delay =
                when (previous?.state?.mode) {
                    null, DirectorMode.IDLE, DirectorMode.WAITING_FOCUS -> NOW
                    else -> event.atMs - previous.atMs
                }
            val state = event.state
            val dots = state.typing.filter { (ctx, active) -> previous?.state?.typing?.get(ctx) != active }
            // An already active typing indicator is transient and is not stored in a save.
            val starts = if (previous == null) emptyMap() else dots
            // Each walk has a clock of its own. What is left of the wait is the same.
            val wait = state.clockWaitUntilMs?.minus(event.atMs)
            val reads = (state.readUntilMs - event.atMs).coerceAtLeast(NOW)
            TimedState(
                delay,
                state.copy(typing = starts.toPersistentMap(), clockWaitUntilMs = wait, readUntilMs = reads),
            )
        }
    }

    private fun DirectorState.onlyRead(before: DirectorState) =
        readUntilMs == NOW && before.readUntilMs != NOW && before.copy(readUntilMs = NOW) == this

    private fun compareRemaining(
        expected: List<TimedState<DirectorState>>,
        actual: List<TimedState<DirectorState>>,
    ) {
        assertEquals(expected.size, actual.size)
        for ((index, event) in expected.withIndex()) {
            val other = actual[index]
            val message = "Change $index at seq ${event.state.revealed}, ${event.atMs}ms vs ${other.atMs}ms"
            // He had the whole break to read what came before it: he owes less than without one, never more.
            assertTrue(other.state.readUntilMs <= event.state.readUntilMs, message)
            assertTrue(event.copy(state = event.state.copy(readUntilMs = other.state.readUntilMs)) == other, message)
        }
    }

    @Test
    fun interruptedFixedHoldResumesOnceAndTheSecondHoldRunsInFull() {
        checkRestart(FIXED_SECONDS, NOW, ELAPSED)
    }

    @Test
    fun interruptedSkippableGapStartsFromTheBeginning() {
        checkRestart(NO_HOLD, SECOND_MS, NOW)
    }

    private fun checkRestart(
        holdSeconds: Int,
        gapMs: Long,
        expectedSaved: Long,
    ) {
        val thread = title.cast.threads.first()
        val context = OpContext.InThread(thread.id)
        val item = Op.Sys(SysEvent("ledger.open"))
        val ops = listOf(Op.Enter(context), item, item, Op.Ask(FIRST_CHOICE))
        val hold = buildJsonObject { put("hold", holdSeconds) }
        val stages = mapOf("stage.1" to hold, "stage.2" to hold)
        val program = EpisodePack(pack.header, ops, pack.interactions, direction = stages)
        val profile = PacingProfile(bubbleGapMs = gapMs)
        val duration = holdSeconds * SECOND_MS + gapMs

        fun load(point: DirectorSnapshot? = null) =
            VirtualDirector(
                { scope, clock ->
                    RevealLoop(scope, title, program, clock, locked = false, profile = profile, restored = point)
                },
                { it.state },
            ).also { v ->
                if (point == null) v.director.focus(context)
                v.director.onStep(CheckedVm.run(program, World.start(title, program)))
                v.advance(NOW)
            }

        val saved =
            load().use { v ->
                v.advance(ELAPSED)
                v.director.pause()
                v.advance(NOW)
                v.director.snapshot()
            }
        assertEquals(expectedSaved, saved.elapsedHoldMs)
        load(saved).use { v ->
            if (holdSeconds != NO_HOLD) v.director.hurry()
            v.advanceUntilIdle()
            val first = duration - expectedSaved
            val reveals = v.timeline().zipWithNext().filter { (a, b) -> a.state.revealed < b.state.revealed }
            assertEquals(listOf(first, first + duration), reveals.map { it.second.atMs })
        }
    }

    @Test
    fun gateAndFixedWaitSurviveWithoutCopyingTransitoryIndicators() {
        val gate = Gate(HOUR, "Schedule")
        val point = DirectorState(gate = gate).snapshot(elapsedHoldMs = ELAPSED)
        assertEquals(ELAPSED, point.elapsedHoldMs)
        assertEquals(gate, point.restore().gate)
        assertTrue(point.restore().typing.isEmpty())
    }

    private fun compareViews(
        expected: RevealedWorld,
        actual: RevealedWorld,
        world: World,
    ) {
        val contexts = world.threads.keys.map { OpContext.InThread(it) } + world.timelines.keys
        for (context in contexts) assertEquals(expected.items(context), actual.items(context))
        assertEquals(expected.interaction, actual.interaction)
        assertEquals(expected.storyClock, actual.storyClock)
        assertEquals(expected.offers, actual.offers)
        assertEquals(expected.ended, actual.ended)
    }

    private data class Control(
        val timeline: List<TimedState<DirectorState>>,
        val cues: List<Pair<Int, Cue>>,
        val finalHash: String,
    )

    private inner class Walk(
        var journal: Journal = Journal(),
        restored: DirectorSnapshot? = null,
    ) : AutoCloseable {
        var step = assertIs<ReplayResult.Finished>(Replayer.replay(pack, start, journal)).step
        val time =
            VirtualDirector(
                { scope, clock -> RevealLoop(scope, title, pack, clock, restored = restored) },
                { it.state },
            )
        val state get() = time.director.state.value
        val cues = mutableListOf<Pair<Int, Cue>>()

        init {
            time.observe(time.director.cues) { cues.add(state.revealed to it) }
            time.director.onStep(step)
            time.advance(NOW)
        }

        fun visible() = RevealedWorld(step.world, state.revealed, pack)

        fun play(until: Long = Long.MAX_VALUE) {
            repeat(MAX_TICKS) {
                if (time.nowMs >= until || state.mode == DirectorMode.ENDED) return
                val loop = time.director
                when {
                    state.locked && state.ending == null -> loop.unlock(state.notices.lastOrNull())
                    state.mode == DirectorMode.WAITING_FOCUS -> loop.focus(state.notices.last().context)
                    state.mode == DirectorMode.IDLE || state.ready != null -> answer()
                }
                time.advance(minOf(TICK, until - time.nowMs))
            }
            error("No ending at ${step.world.cursor.pc} in ${state.mode}")
        }

        private fun answer() {
            val input = FirstRight(fixture, step) ?: return
            if (input == Input.Send && state.ready == null) return
            val before = step.world
            step = validStep(pack, before, input)
            journal = journal.append(input, before, step)
            time.director.onStep(step)
        }

        override fun close() = time.close()
    }

    private companion object {
        const val FIRST_CHOICE = 0
        const val NO_HOLD = 0
        const val FIXED_SECONDS = 2
        const val SECOND_MS = 1_000L
        const val SEED = 9_020L
        const val COUNT = 50
        const val MAX_TICKS = 10_000
        const val TICK = 250L
        const val NOW = 0L
        const val HOUR = 3_600_000L
        const val ELAPSED = 740L
    }
}
