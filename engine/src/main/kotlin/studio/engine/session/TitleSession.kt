package studio.engine.session

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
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
import studio.engine.query.replyLine
import studio.engine.vm.Input
import studio.engine.vm.Journal
import studio.engine.vm.Vm
import studio.engine.world.Carry
import studio.engine.world.World
import studio.kernel.Outcome
import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.kernel.WallClock
import studio.script.model.ir.EpisodePack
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

    @get:JvmSynthetic
    internal val mediaOrigins = SessionMediaIndex()

    private var opening = world
    private var episode = pack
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
                mediaOrigins.clear()
                active?.close()
                output.value = state.value.copy(status = SessionStatus.CLOSED)
            }
        }
    }

    public fun intent(intent: Intent) {
        mailbox.trySend { handle(intent) }
    }

    /**
     * Submit a mounted control against its original publication. The callback runs on the session
     * dispatcher, and only a committed reply can carry words. A first tap can just finish typing.
     */
    public fun playFrom(
        expected: SessionState,
        input: Input,
        completed: (Boolean, String?) -> Unit,
    ) {
        val queued =
            mailbox.trySend {
                val screen = loop.state.value
                when {
                    !state.value.allows(expected, screen, input) -> {
                        completed(false, null)
                    }

                    input == Input.Send -> {
                        completed(tapMounted(expected.director), null)
                    }

                    else -> {
                        val before = world
                        apply(input)
                        val accepted = before !== world
                        val line =
                            if (accepted && input is Input.Choose) {
                                before.replyLine(episode, input.interaction, input.option)
                            } else {
                                null
                            }
                        completed(accepted, line)
                    }
                }
            }
        if (queued.isFailure) completed(false, null)
    }

    private suspend fun tapMounted(expected: DirectorState): Boolean {
        if (!loop.tapMounted(expected)) return false
        loop.sync()
        if (expected.ready != null) return commitSend()
        publish(accepted = true)
        return true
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
        val step = Vm.run(episode, world)
        mediaOrigins.begin(state.value.playback.inc(), step)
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

            is Intent.View -> {
                output.value = state.value.withReadMark(intent, loop.state.value)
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
        mediaOrigins.clear()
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
                mediaOrigins.append(step)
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
        val screen = loop.state.value
        val visible = if (screen.gate == null) world else opening
        output.value = state.value.next(screen, visible, episode, restart, accepted)
    }
}
