package studio.engine.session

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import studio.engine.director.Cue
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
import studio.kernel.WallClock
import studio.script.model.ir.EpisodePack
import studio.script.model.pack.TitlePack
import kotlin.coroutines.ContinuationInterceptor
import kotlin.coroutines.EmptyCoroutineContext

/** One reader serializes all VM changes, including automatic sends from the director. */
@Suppress("LongParameterList")
internal class SessionActor(
    scope: CoroutineScope,
    private val title: TitlePack,
    pack: EpisodePack,
    private val clock: WallClock,
    sleeper: Sleeper,
    carry: Carry,
    seed: Long,
    dispatcher: CoroutineDispatcher?,
    autoSend: Boolean,
    gate: Gate?,
    private val episodes: (Int) -> EpisodePack?,
    private val storage: SessionStorage?,
) {
    @get:JvmSynthetic
    internal var world: World = World.start(title, pack, carry, seed)
        private set

    @get:JvmSynthetic
    internal var journal: Journal = Journal()
        private set

    val presenter = SessionDirector(title, clock, sleeper, autoSend)
    private var seed = seed
    private var opening = world
    private var openingCarry = carry
    private var run = INITIAL
    var saving: SessionSave? = null
        private set
    private var closing = false
    val reader: Job
    private var episode = pack
    val mediaOrigins = SessionMediaIndex()
    val mailbox = sessionMailbox()
    private val output =
        SessionPublication(
            SessionState(RevealedWorld(world, world.seq, pack), DirectorState(gate = gate), SessionStatus.BOOTING),
            persistent = storage != null,
        )
    val state: StateFlow<SessionState> = output.state
    val cues: Flow<Cue> = output.cues
    private var active: ActiveEpisode? = null
    val loop: RevealLoop get() = checkNotNull(active).loop

    init {
        require(pack.header.title == title.manifest.id)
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
                    mediaOrigins.clear()
                    active?.close()
                    saving?.close()
                }
            }
        // The flush may time out during a blocking write. Retain the lease until every child has stopped.
        reader.invokeOnCompletion {
            mailbox.cancel()
            storage?.release?.invoke()
            output.close()
        }
    }

    fun intent(intent: Intent) {
        mailbox.trySend { handle(intent) }
    }

    /**
     * Submit a mounted control against its original publication. Undelivered taps are rejected,
     * even during shutdown. Only a committed reply can carry words. A first tap can just finish typing.
     */
    fun playFrom(
        expected: SessionState,
        input: Input,
        completed: (Boolean, String?) -> Unit,
    ) {
        mailbox.queueControl(completed) {
            val screen = loop.state.value
            when {
                !output.current.allows(expected, screen, input) -> {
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
    }

    private suspend fun tapMounted(expected: DirectorState): Boolean {
        if (!loop.tapMounted(expected)) return false
        loop.sync()
        if (expected.ready != null) return commitSend()
        publish(accepted = true)
        return true
    }

    suspend fun flush(): Boolean = mailbox.barrier(reader) { saveAndFlush() }

    private fun committed(
        owner: Int,
        count: Int,
        frame: SessionState,
        health: SaveHealth,
    ) {
        mailbox.trySend {
            if (run != owner) return@trySend
            // A forced retry can succeed while the first failure callback is still in the mailbox.
            if (health is SaveHealth.FAILING && health != saving?.health) return@trySend
            output.acknowledge(frame, count, health)
        }
    }

    private suspend fun begin(
        scope: CoroutineScope,
        gate: Gate?,
    ) {
        val boot = storage?.boot
        val next =
            presenter.start(scope, episode, gate, boot) { owner ->
                mailbox.trySend { if (owner === active?.scope) commitSend() }
            }
        active = next
        next.observe { command ->
            mailbox.trySend {
                if (next !== active) return@trySend
                val paused = loop.state.value.mode == DirectorMode.PAUSED
                if (command == null) publish() else output.cue(command, paused)
            }
        }
        run++
        opening = world
        val step = boot?.step ?: Vm.run(episode, world)
        mediaOrigins.begin(output.current.playback.inc(), step)
        world = step.world
        journal = boot?.file?.current?.journal ?: Journal()
        loop.onStep(step)
        loop.sync()
        publish(restart = true)
        storage?.boot = null
    }

    private suspend fun handle(intent: Intent) {
        when (intent) {
            is Intent.Play -> play(intent.input)
            is Intent.StartEpisode -> restart(intent.n)
            is Intent.Slot -> slot(intent)
            is Intent.View -> update(intent.state)
            is Intent.Read -> markRead(intent)
            Intent.AcknowledgeNotice -> output.offer(output.current.copy(notice = null))
            Intent.Close -> close()
            else -> navigate(intent)
        }
    }

    private fun markRead(intent: Intent.Read) {
        val current = output.current
        val marked = current.withReadMark(intent, loop.state.value)
        if (marked !== current) {
            output.offer(marked)
            save()
        }
    }

    private fun update(view: ViewState) {
        output.offer(output.current.copy(viewState = view, readThrough = view.readThrough))
        save()
    }

    private suspend fun close() {
        saveAndFlush()
        closing = true
    }

    private suspend fun saveAndFlush(): Boolean {
        val writer = saving ?: return true
        save()
        val ok = writer.flush()
        // Close may finish the actor before the worker's queued acknowledgement is read.
        if (ok) output.acknowledge(output.current, journal.inputs.size, SaveHealth.OK)
        return ok
    }

    private suspend fun navigate(intent: Intent) {
        loop.navigate(intent)
        loop.sync()
        publish()
        if (intent == Intent.Pause) saving?.flush()
    }

    private suspend fun slot(intent: Intent.Slot) {
        if (intent == Intent.RestartEpisode) {
            if (!output.current.permitsRestart()) return output.reject("Open the title page first")
            return restart(episode.header.episode, true)
        }
        save()
        val action = if (storage != null && saving?.flush() == true) storage.perform(intent, title, seed) else denied()
        when (action) {
            is Outcome.Err -> {
                if (intent is Intent.ExportSave) intent.reply.complete(action)
                output.offer(output.current.copy(lastRejection = action.problems.first()))
            }

            is Outcome.Ok -> {
                if (intent is Intent.ResetTitle) closing = true
                action.value?.let { imported(it) }
            }
        }
    }

    private suspend fun imported(boot: Restored) {
        val scope = CoroutineScope(kotlin.coroutines.coroutineContext)
        val slot = checkNotNull(storage)
        active?.close()
        saving?.close()
        slot.boot = boot
        saving = SessionSave(scope, slot, title, clock, ::committed)
        episode = boot.pack
        openingCarry = boot.carry
        seed = boot.seed
        world = World.start(title, episode, openingCarry, seed)
        begin(scope, null)
    }

    private suspend fun restart(
        n: Int,
        requested: Boolean = false,
    ) {
        if (!requested && storage != null && !output.current.canAdvance(n)) return output.reject("Cannot rewind")
        val pack = episodes(n) ?: storage?.source?.episode(world.episode.copy(episode = n))?.getOrNull()
        if (pack == null || pack.header.episode != n || pack.header.title != title.manifest.id) {
            output.reject("Episode is unavailable")
            return
        }
        val gate = loop.state.value.gate
        val nextCarry = if (n == episode.header.episode.inc()) world.result?.carry else null
        saving?.flush()
        active?.close()
        episode = pack
        openingCarry = nextCarry ?: openingCarry
        world = World.start(title, pack, openingCarry, seed)
        begin(CoroutineScope(kotlin.coroutines.coroutineContext), gate)
    }

    private suspend fun play(input: Input) {
        val screen = loop.state.value
        val typing = screen.composing != null && screen.mode == DirectorMode.REVEALING
        if (input == Input.Send && (typing || screen.accepts(input, world.seq))) {
            loop.tapSend()
            loop.sync()
            if (!commitSend()) publish(accepted = true)
        } else if (screen.accepts(input, world.seq)) {
            apply(input)
        } else if (input != Input.Send || !commitSend()) {
            output.reject("Wait for the current reveal")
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
        val result = Vm.apply(episode, before, input)
        if (result is Outcome.Err) {
            output.offer(output.current.copy(lastRejection = result.problems.first()))
            return
        }
        val step = checkNotNull(result.getOrNull())
        mediaOrigins.append(step)
        journal = journal.append(input, before, step)
        world = step.world
        if (world !== before) {
            loop.onStep(step)
            loop.sync()
        }
        publish(accepted = true)
    }

    private suspend fun publish(
        restart: Boolean = false,
        accepted: Boolean = false,
    ) {
        val previous = output.current
        val screen = loop.state.value
        val visible = if (screen.gate == null) world else opening
        val next = previous.advance(screen, visible, episode, restart, accepted).restoring(storage?.boot)
        val replacement = restart && storage != null && storage.boot == null && previous.status != SessionStatus.BOOTING
        if (restart) output.beginRun(replacement)
        output.offer(next, journal.inputs.size)
        save(replacement)
        val ended = next.status == SessionStatus.EPISODE_ENDED && previous.status != next.status
        if (replacement || ended) saving?.flush()
    }

    private fun save(replacement: Boolean = false) {
        val writer = saving ?: return
        val paused = loop.state.value.mode == DirectorMode.PAUSED
        val point = Checkpoint(episode, world, journal, loop.snapshot(), openingCarry, seed, paused)
        writer.capture(point, output.current, run, replacement)
    }
}
