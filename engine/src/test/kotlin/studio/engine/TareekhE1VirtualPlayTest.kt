package studio.engine

import kotlinx.coroutines.CoroutineDispatcher
import studio.engine.director.DirectorMode
import studio.engine.director.DirectorState
import studio.engine.director.Pace
import studio.engine.session.Intent
import studio.engine.session.SessionState
import studio.engine.session.SessionStatus
import studio.engine.session.TitleSession
import studio.engine.vm.Emit
import studio.engine.vm.Input
import studio.engine.vm.WorldHash
import studio.engine.world.Ctx
import studio.kernel.Rng
import studio.script.model.ir.OpContext
import studio.testkit.EngineDriver
import studio.testkit.VirtualDirector
import kotlin.coroutines.ContinuationInterceptor
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

internal class TareekhE1VirtualPlayTest {
    private val route = Route()

    @Test
    fun scriptedPlayStaysWithinTheDurationBudget() {
        val normal = Playthrough(route).run(Pace.NORMAL)
        val fast = Playthrough(route).run(Pace.FAST)
        assertEquals(normal.hash, fast.hash)
        assertEquals(WorldHash.of(playEpisodeOne(E1Route.BEST).world), normal.hash)
        val issues = mutableListOf<String>()
        for (run in listOf(normal, fast)) {
            val wait = checkNotNull(run.longest)
            if (wait.ms > MAX_WAIT) issues.add("Wait exceeds $MAX_WAIT ms at $wait")
            // Offscreen typing stays silent until delivery: what counts there is how long nothing moves.
            if (run.quiet > MAX_QUIET) issues.add("Nothing moves for ${run.quiet} ms")
            if ("focus" !in wait.causes && wait.causes.none { it in INTENDED }) issues.add("Unexplained wait at $wait")
        }
        if (normal.ms !in MIN..MAX) issues.add("NORMAL took ${normal.ms} ms outside $MIN..$MAX")
        if (fast.ms > normal.ms * FAST_SHARE) issues.add("FAST took ${fast.ms} ms of ${normal.ms} ms")
        assertTrue(issues.isEmpty(), issues.joinToString())
    }

    @Test
    fun wanderingBetweenChatsAndHomePreservesOrderAndTheWorld() {
        val expected = Playthrough(route).run(Pace.NORMAL).hash
        repeat(PATTERNS) { seed ->
            val actual = Playthrough(route, FocusRng(seed)).run(Pace.FAST)
            assertEquals(expected, actual.hash, "Focus seed $seed")
        }
        System.out.appendLine("$PATTERNS random focus patterns ended in order with the scripted world hash")
    }

    private companion object {
        const val MIN = 600_000L
        const val MAX_WAIT = 15_000L
        const val MAX_QUIET = 7_000L
        val INTENDED = setOf("silence", "hold", "draft", "composing", "send")
        const val MAX = 1_320_000L
        const val FAST_SHARE = 0.60
        const val PATTERNS = 500
    }
}

/** Resolve the route once. Each playthrough still has to submit every input through the actor. */
private class Route {
    val inputs = mutableListOf<Input>()
    val items = mutableMapOf<Int, Emit.ItemAdded>()
    val fixture: EngineFixture

    init {
        val driver =
            EngineDriver.forTitle(referenceId) { step, input ->
                if (input != null) inputs.add(input)
                step.emits.filterIsInstance<Emit.ItemAdded>().forEach { items[it.item.seq] = it }
            }
        driver.start(FIRST)
        driver.runPolicy(FirstRight)
        fixture = driver.fixture
    }

    private companion object {
        const val FIRST = 1
    }
}

private data class RunResult(
    val hash: String,
    val ms: Long,
    val longest: Wait?,
    val quiet: Long,
)

private class Playthrough(
    private val route: Route,
    private val random: FocusRng? = null,
) {
    private val virtual: VirtualDirector<TitleSession, SessionState> =
        VirtualDirector(
            { scope, clock ->
                val (title, pack) = route.fixture
                val dispatcher = scope.coroutineContext[ContinuationInterceptor] as CoroutineDispatcher
                TitleSession(scope, title, pack, clock, dispatcher = dispatcher)
            },
            { it.state },
        )
    private val session = virtual.director
    private var busy = false
    private var next = ZERO
    private var revealed = ZERO
    private var lastVisit = ZERO
    private val observations = Measurements(route)

    fun run(pace: Pace): RunResult =
        virtual.use { v ->
            v.observe(session.state) { state ->
                check(state.lastRejection == null) { "Rejected input $next at seq $revealed" }
                track(state.director)
                if (state.status == SessionStatus.PLAYING && !busy) react(state)
            }
            session.intent(Intent.SetPace(pace))
            v.advanceUntilIdle()
            val final = session.state.value
            assertEquals(
                SessionStatus.EPISODE_ENDED,
                final.status,
                "Stalled at $revealed, $next, ${final.director.mode}",
            )
            assertEquals(route.items.size, revealed)
            assertEquals(route.inputs.size, next)
            assertEquals(session.world.seq, revealed)
            val duration = v.timeline().first { it.state.status == SessionStatus.EPISODE_ENDED }.atMs
            val longest = if (random == null) observations.report(pace, duration) else null
            session.intent(Intent.Close)
            v.advance(ZERO.toLong())
            RunResult(WorldHash.of(final.view.raw), duration, longest, observations.quiet)
        }

    private fun track(state: DirectorState) {
        if (state.revealed != revealed) {
            check(state.revealed == revealed.inc()) { "Reveal jumped from $revealed to ${state.revealed}" }
            revealed = state.revealed
            val event = route.items.getValue(revealed)
            assertEquals(event.context, state.focus, "Wrong focus at item $revealed")
            check(!state.locked) { "Locked at item $revealed" }
        }
        if (random == null) observations.record(virtual.nowMs, state)
    }

    private fun react(state: SessionState) {
        val screen = state.director
        if (screen.mode == DirectorMode.WAITING_FOCUS) {
            val notice = screen.notices.lastOrNull() ?: return
            if (!screen.locked) wander(notice.context)
            post(FOLLOW, if (screen.locked) Intent.Unlock(notice) else Intent.Focus(notice.context))
        } else if (screen.mode == DirectorMode.IDLE && state.view.raw.seq == revealed) {
            play(state)
        } else if (screen.mode == DirectorMode.REVEALING && screen.typing.isNotEmpty()) {
            visitHome()
        }
    }

    private fun visitHome() {
        val rng = random ?: return
        if (lastVisit == revealed) return
        lastVisit = revealed
        if (rng.nextBoolean()) session.intent(Intent.Focus(null))
    }

    private fun play(state: SessionState) {
        val input = route.inputs.getOrNull(next) ?: return
        if (state.view.raw.stats.inputs != next) return
        if (input == Input.Send && state.director.ready == null) return
        post(if (input == Input.Send) SEND else PICK, Intent.Play(input))
    }

    private fun post(
        ms: Long,
        intent: Intent,
    ) {
        busy = true
        virtual.after(ms) {
            busy = false
            if (intent is Intent.Play) next++
            session.intent(intent)
        }
    }

    /** Wander before following each notice. A wrong chat must never let another item overtake the queue. */
    private fun wander(target: Ctx) {
        val rng = random ?: return
        val threads = route.fixture.first.cast.threads
        repeat(rng.nextInt(FIRST, MAX_VISITS)) {
            val chat = OpContext.InThread(threads[rng.nextInt(ZERO, threads.size)].id)
            val focus = if (chat != target && rng.nextBoolean()) chat else null
            virtual.after(rng.nextInt(FIRST, FOLLOW.toInt()).toLong()) { session.intent(Intent.Focus(focus)) }
        }
    }

    private companion object {
        const val FIRST = 1
        const val ZERO = 0
        const val FOLLOW = 1_000L
        const val SEND = 1_000L
        const val PICK = 2_000L
        const val MAX_VISITS = 6
    }
}

private data class Wait(
    val ms: Long,
    val through: Int,
    val pc: Int?,
    val causes: Set<String>,
)

private class Measurements(
    private val route: Route,
) {
    private var notices = NONE
    private var chats = NONE
    private var previous = DirectorState()
    private var lastChat: Ctx? = null
    private var lastItem = START
    private val causes = mutableSetOf<String>()
    private val waits = mutableListOf<Wait>()
    private var stillSince = START
    var quiet = START

    fun record(
        now: Long,
        screen: DirectorState,
    ) {
        if (previous.revealed != screen.revealed) {
            val item = route.items.getValue(screen.revealed)
            waits.add(Wait(now - lastItem, screen.revealed, item.pc, causes.toSet()))
            lastItem = now
            causes.clear()
        }
        if (previous.revealed != screen.revealed || previous.scene != null) stillSince = now
        if (screen.mode == DirectorMode.WAITING_FOCUS) quiet = maxOf(quiet, now - stillSince).also { stillSince = now }
        notices += screen.notices.count { it !in previous.notices }
        val chat = screen.focus as? OpContext.InThread
        if (chat != null && lastChat != chat) {
            if (lastChat != null) chats++
            lastChat = chat
        }
        causes(screen)
        previous = screen
    }

    private fun causes(screen: DirectorState) {
        if (screen.mode == DirectorMode.HOLDING) causes.add("hold")
        if (screen.silence != null) causes.add("silence")
        if (screen.draft != null) causes.add("draft")
        if (screen.composing != null) causes.add("composing")
        if (screen.ready != null) causes.add("send")
        if (screen.typing.isNotEmpty()) causes.add("typing")
        if (screen.mode == DirectorMode.WAITING_FOCUS) causes.add("focus")
        if (screen.mode == DirectorMode.IDLE) causes.add("input")
    }

    fun report(
        pace: Pace,
        duration: Long,
    ): Wait {
        val longest = waits.sortedByDescending(Wait::ms).take(TOP)
        System.out.appendLine("$pace ${duration}ms, $notices notices, $chats chat changes, ${waits.size} items")
        longest.forEach { System.out.appendLine(it.toString()) }
        return longest.first()
    }

    private companion object {
        const val START = 0L
        const val TOP = 5
    }
}

/** Reproduce a focus schedule using the same deterministic generator as the engine. */
private class FocusRng(
    seed: Int,
) {
    private var source = Rng(seed.toLong())

    fun nextInt(
        from: Int,
        until: Int,
    ): Int {
        val (value, next) = source.nextInt(until - from)
        source = next
        return from + value
    }

    fun nextBoolean(): Boolean = nextInt(NONE, SIDES) == NONE
}

private const val NONE = 0
private const val SIDES = 2
