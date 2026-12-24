package studio.engine.session

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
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
    carry: Carry = Carry(),
    private val seed: Long = 0L,
    dispatcher: CoroutineDispatcher? = null,
    private val autoSend: Boolean = false,
    private val gate: Gate? = null,
    private val episodes: (Int) -> EpisodePack? = { n -> pack.takeIf { it.header.episode == n } },
    private val storage: SessionStorage? = null,
) {
    @get:JvmSynthetic
    internal var world: World = World.start(title, pack, carry, seed)
        private set

    @get:JvmSynthetic
    internal var journal: Journal = Journal()
        private set

    private var opening = world
    private var openingCarry = carry
    private var run = INITIAL
    private var saving: SessionSave? = null
    private var closing = false
    private val reader: Job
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
        reader =
            parent.launch(dispatcher ?: EmptyCoroutineContext) {
                try {
                    saving = storage?.let { SessionSave(this, it, title, clock, ::committed) }
                    begin(this, gate)
                    for (command in mailbox) {
                        command()
                        if (closing) break
                    }
                } finally {
                    mailbox.cancel()
                    active?.close()
                    saving?.close()
                    storage?.release?.invoke()
                    output.value = state.value.copy(status = SessionStatus.CLOSED)
                }
            }
    }

    public fun intent(intent: Intent) {
        mailbox.trySend { handle(intent) }
    }

    public suspend fun flush(): Boolean {
        val result = CompletableDeferred<Boolean>()
        val completion = reader.invokeOnCompletion { result.complete(false) }
        return try {
            val queued =
                mailbox.trySend {
                    save()
                    result.complete(saving?.flush() ?: true)
                }
            if (queued.isFailure) false else result.await()
        } finally {
            completion.dispose()
        }
    }

    private fun committed(
        owner: Int,
        count: Int,
    ) {
        mailbox.trySend {
            if (run == owner) output.value = state.value.copy(committedInputs = count)
        }
    }

    private suspend fun begin(
        scope: CoroutineScope,
        gate: Gate?,
    ) {
        val boot = storage?.boot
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
                restored = boot?.point,
                send = {
                    sends.trySend(Unit)
                    mailbox.trySend { if (owner === active?.scope) commitSend() }
                },
            )
        active = ActiveEpisode(owner, director, sends)
        active?.observe { command ->
            mailbox.trySend {
                if (owner !== active?.scope) return@trySend
                val paused = director.state.value.mode == DirectorMode.PAUSED
                if (command == null) publish() else bus.publish(command, paused)
            }
        }
        run++
        opening = world
        val step = boot?.step ?: Vm.run(episode, world)
        world = step.world
        journal = boot?.file?.current?.journal ?: Journal()
        director.onStep(step)
        director.sync()
        publish(restart = true)
        storage?.boot = null
    }

    private suspend fun handle(intent: Intent) {
        when (intent) {
            is Intent.Play -> {
                play(intent.input)
            }

            is Intent.StartEpisode -> {
                restart(intent.n)
            }

            is Intent.View -> {
                output.value = state.value.copy(viewState = intent.state, readThrough = intent.state.readThrough)
                save()
            }

            Intent.AcknowledgeNotice -> {
                output.value = state.value.copy(notice = null)
            }

            Intent.Close -> {
                save()
                saving?.flush()
                closing = true
            }

            else -> {
                loop.navigate(intent)
                loop.sync()
                publish()
                if (intent == Intent.Pause) saving?.flush()
            }
        }
    }

    private suspend fun restart(n: Int) {
        val pack = episodes(n) ?: storage?.source?.episode(world.episode.copy(episode = n))?.getOrNull()
        if (pack == null || pack.header.episode != n || pack.header.title != title.manifest.id) {
            reject("Episode is unavailable")
            return
        }
        val gate = loop.state.value.gate
        val nextCarry = if (n == episode.header.episode.inc()) world.result?.carry else null
        saving?.flush()
        active?.close()
        episode = pack
        openingCarry = nextCarry ?: openingCarry
        world = World.start(title, pack, openingCarry, seed)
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

    private suspend fun publish(
        restart: Boolean = false,
        accepted: Boolean = false,
    ) {
        val previous = state.value
        val screen = loop.state.value
        val visible = if (screen.gate == null) world else opening
        val next = previous.advance(screen, visible, episode, restart, accepted).restoring(storage?.boot)
        output.value = next
        save()
        if (next.status == SessionStatus.EPISODE_ENDED && previous.status != next.status) saving?.flush()
    }

    private fun save() {
        val writer = saving ?: return
        val paused = loop.state.value.mode == DirectorMode.PAUSED
        val point = Checkpoint(episode, world, journal, loop.snapshot(), openingCarry, seed, paused)
        writer.capture(point, state.value.viewState, run)
    }
}
