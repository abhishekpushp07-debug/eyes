package studio.engine.session

import kotlinx.collections.immutable.persistentMapOf
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import studio.engine.director.ClockSleeper
import studio.engine.director.Cue
import studio.engine.director.CueBus
import studio.engine.director.DirectorMode
import studio.engine.director.DirectorState
import studio.engine.director.Gate
import studio.engine.director.RevealLoop
import studio.engine.director.RevealedWorld
import studio.engine.director.Sleeper
import studio.engine.vm.Input
import studio.engine.vm.Journal
import studio.engine.vm.Vm
import studio.engine.world.Carry
import studio.engine.world.Status
import studio.engine.world.World
import studio.kernel.Outcome
import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.kernel.WallClock
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.OpContext
import studio.script.model.pack.TitlePack
import kotlin.coroutines.ContinuationInterceptor
import kotlin.coroutines.EmptyCoroutineContext

/** One reader serializes all VM changes, including automatic sends from the director. */
@Suppress("LongParameterList")
public class TitleSession(
    scope: CoroutineScope,
    private val title: TitlePack,
    pack: EpisodePack,
    private val clock: WallClock,
    private val sleeper: Sleeper = ClockSleeper(clock),
    private val carry: Carry = Carry(),
    private val seed: Long = 0L,
    dispatcher: CoroutineDispatcher? = null,
    private val autoSend: Boolean = false,
    private val gate: Gate? = null,
    private val episodes: (Int) -> EpisodePack? = { n -> pack.takeIf { it.header.episode == n } },
) {
    @get:JvmSynthetic
    internal var world: World = World.start(title, pack, carry, seed)
        private set

    @get:JvmSynthetic
    internal var journal: Journal = Journal()
        private set

    private var episode = pack
    private var opening = world
    private val mailbox = Channel<suspend () -> Unit>(Channel.UNLIMITED)
    private val output =
        MutableStateFlow(
            SessionState(RevealedWorld(world, world.seq, pack), DirectorState(gate = gate), SessionStatus.BOOTING),
        )
    private val bus = CueBus()
    public val state: StateFlow<SessionState> = output.asStateFlow()
    public val cues: Flow<Cue> = bus.events
    private var active: ActiveEpisode? = null
    private val loop: RevealLoop get() = checkNotNull(active).loop

    init {
        require(pack.header.title == title.manifest.id)
        // Retain structured cancellation. With no injected dispatcher, launch supplies the coroutine default.
        val parent = CoroutineScope(scope.coroutineContext.minusKey(ContinuationInterceptor))
        parent.launch(dispatcher ?: EmptyCoroutineContext) {
            try {
                begin(this, gate)
                for (command in mailbox) {
                    command()
                    if (state.value.status == SessionStatus.CLOSED) break
                }
            } finally {
                mailbox.cancel()
                active?.close()
                output.value = state.value.copy(status = SessionStatus.CLOSED)
            }
        }
    }

    public fun intent(intent: Intent) {
        mailbox.trySend { handle(intent) }
    }

    private suspend fun begin(
        scope: CoroutineScope,
        gate: Gate?,
    ) {
        val owner = CoroutineScope(scope.coroutineContext + Job(scope.coroutineContext[Job]))
        val sends = Channel<Unit>(Channel.CONFLATED)
        val director =
            RevealLoop(
                scope = owner,
                title = title,
                pack = episode,
                clock = clock,
                sleeper = sleeper,
                autoSend = autoSend,
                gate = gate,
                send = {
                    sends.trySend(Unit)
                    mailbox.trySend { if (owner === active?.scope) commitSend() }
                },
            )
        active = ActiveEpisode(owner, director, sends)
        owner.launch(start = CoroutineStart.UNDISPATCHED) {
            director.state.collect { mailbox.trySend { if (owner === active?.scope) publish() } }
        }
        owner.launch(start = CoroutineStart.UNDISPATCHED) {
            director.cues.collect { cue ->
                mailbox.trySend {
                    if (owner ===
                        active?.scope
                    ) {
                        bus.publish(cue, paused = director.state.value.mode == DirectorMode.PAUSED)
                    }
                }
            }
        }
        opening = world
        val step = Vm.run(episode, opening)
        world = step.world
        director.onStep(step)
        director.sync()
        publish(restart = true)
    }

    private suspend fun handle(intent: Intent) {
        when (intent) {
            is Intent.Play -> {
                play(intent.input)
            }

            is Intent.StartEpisode -> {
                restart(intent.n)
            }

            Intent.Close -> {
                output.value = state.value.copy(status = SessionStatus.CLOSED)
            }

            else -> {
                loop.navigate(intent)
                loop.sync()
                publish()
            }
        }
    }

    private suspend fun restart(n: Int) {
        val pack = episodes(n)
        if (pack == null || pack.header.episode != n || pack.header.title != title.manifest.id) {
            reject("Episode is unavailable")
            return
        }
        val gate = loop.state.value.gate
        val nextCarry = if (n == episode.header.episode.inc()) world.result?.carry else null
        active?.close()
        episode = pack
        world = World.start(title, pack, nextCarry ?: carry, seed)
        journal = Journal()
        begin(CoroutineScope(kotlin.coroutines.coroutineContext), gate)
    }

    private suspend fun play(input: Input) {
        val screen = loop.state.value
        val typing = screen.composing != null && screen.mode == DirectorMode.REVEALING
        when {
            input == Input.Send && (typing || screen.accepts(input, world.seq)) -> {
                loop.tapSend()
                loop.sync()
                if (!commitSend()) publish(accepted = true)
            }

            input == Input.Send && commitSend() -> {
                return
            }

            !screen.accepts(input, world.seq) -> {
                reject("Wait for the current reveal")
            }

            else -> {
                apply(input)
            }
        }
    }

    /** A tap and a timer can race. Only the director can authorize a send, once per ready line. */
    private suspend fun commitSend(): Boolean {
        if (!checkNotNull(active).sends.tryReceive().isSuccess) return false
        apply(Input.Send)
        return true
    }

    private suspend fun apply(input: Input) {
        val before = world
        when (val result = Vm.apply(episode, before, input)) {
            is Outcome.Err -> {
                output.value = state.value.copy(lastRejection = result.problems.first())
            }

            is Outcome.Ok -> {
                val step = result.value
                journal = journal.append(input, before, step)
                world = step.world
                if (world !== before) {
                    loop.onStep(step)
                    loop.sync()
                }
                publish(accepted = true)
            }
        }
    }

    private fun reject(reason: String) {
        output.value =
            state.value.copy(lastRejection = Problem(ProblemCode.ENGINE_INPUT_INVALID, Severity.ERROR, reason))
    }

    private fun publish(
        restart: Boolean = false,
        accepted: Boolean = false,
    ) {
        val previous = state.value
        val screen = loop.state.value
        // A VM step can stop at an immediate choice without emitting a single item.
        val visible = if (screen.gate == null) world else opening
        val view =
            previous.view.takeIf { it.raw === visible && it.revealed == screen.revealed }
                ?: RevealedWorld(visible, screen.revealed, episode)
        val status = status(screen)
        val thread = screen.focus as? OpContext.InThread
        val read = if (restart) persistentMapOf() else previous.readThrough
        val markers =
            if (!screen.locked && thread != null) {
                view.items(thread).lastOrNull()?.let { read.putting(thread.id, it.seq) } ?: read
            } else {
                read
            }
        output.value =
            SessionState(view, screen, status, markers, previous.lastRejection.takeUnless { accepted || restart })
    }

    private fun status(screen: DirectorState): SessionStatus =
        when {
            world.status == Status.FAULTED -> SessionStatus.FAULTED
            screen.mode == DirectorMode.ENDED -> SessionStatus.EPISODE_ENDED
            else -> SessionStatus.PLAYING
        }
}

private class ActiveEpisode(
    val scope: CoroutineScope,
    val loop: RevealLoop,
    val sends: Channel<Unit>,
) {
    fun close() {
        loop.close()
        scope.cancel()
        sends.cancel()
    }
}

private fun DirectorState.accepts(
    input: Input,
    seq: Int,
): Boolean =
    !locked && gate == null && mode == DirectorMode.IDLE && revealed == seq && (input != Input.Send || ready != null)

private fun RevealLoop.navigate(intent: Intent) {
    when (intent) {
        is Intent.Focus -> focus(intent.ctx)
        is Intent.Unlock -> unlock(intent.notice)
        is Intent.SetPace -> setPace(intent.pace)
        Intent.Hurry -> hurry()
        Intent.Resume -> resume()
        Intent.Pause -> pause()
        Intent.ClearGate -> clearGate()
        else -> error("Expected a playback command")
    }
}
