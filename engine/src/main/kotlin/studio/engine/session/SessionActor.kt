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
import studio.engine.director.Recap
import studio.engine.director.RevealLoop
import studio.engine.director.RevealedWorld
import studio.engine.director.Sleeper
import studio.engine.field.stopsClock
import studio.engine.files.SessionFileIndex
import studio.engine.phone.tried
import studio.engine.query.hasPinRoom
import studio.engine.vm.Input
import studio.engine.vm.Journal
import studio.engine.vm.Vm
import studio.engine.world.Carry
import studio.engine.world.EpisodeKey
import studio.engine.world.SeasonState
import studio.engine.world.World
import studio.kernel.WallClock
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.FileVisibility
import studio.script.model.ir.OpContext
import studio.script.model.pack.TitlePack
import kotlin.coroutines.ContinuationInterceptor
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.coroutines.coroutineContext

/** One reader serializes all VM changes, including automatic sends from the director. */
@Suppress("LongParameterList")
internal class SessionActor(
    scope: CoroutineScope,
    val title: TitlePack,
    pack: EpisodePack,
    private val clock: WallClock,
    sleeper: Sleeper,
    carry: Carry,
    seed: Long,
    dispatcher: CoroutineDispatcher?,
    autoSend: Boolean,
    gate: Gate?,
    val episodes: (Int) -> EpisodePack?,
    val storage: SessionStorage?,
    /** The finished evenings. Only they know what he has seen before. */
    private val archive: History,
) {
    @get:JvmSynthetic
    internal var world: World = World.start(title, pack, carry, seed)
        private set

    @get:JvmSynthetic
    internal var journal: Journal = Journal()
        private set

    val presenter = SessionDirector(title, clock, sleeper, autoSend, ::expire)
    var seed = seed
        private set
    private var opening = world
    var openingCarry = carry
        private set
    var run = INITIAL
        private set
    var saving: SessionSave? = null
        private set
    var closing = false
    val reader: Job
    var episode = pack
        private set

    // The next derived index is one more line of this kind.
    private val indexes = mutableListOf<SessionIndex>()
    val mediaOrigins = SessionMediaIndex().also(indexes::add)
    val files = SessionFileIndex(title).also(indexes::add)
    private val story = SessionStoryIndex().also(indexes::add)
    val mailbox = sessionMailbox()
    val output =
        SessionPublication(
            SessionState(RevealedWorld(world, world.seq, pack), DirectorState(gate = gate), SessionStatus.BOOTING),
            persistent = storage != null,
        )
    val state: StateFlow<SessionState> = output.state
    val cues: Flow<Cue> = output.cues
    var active: ActiveEpisode? = null
        private set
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
                    indexes.forEach(SessionIndex::clear)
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

    fun intent(intent: Intent) = mailbox.trySend { handle(intent) }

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
        val recap = boot?.recap(title, clock)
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
        for (index in indexes) index.begin(output.current.playback.inc(), step, boot)
        val season = episode.header.season
        files.keep(
            openingCarry.inventory.pins.keys
                .mapTo(mutableSetOf()) { FileVisibility.Granted(it, season) },
        )
        world = step.world
        journal = boot?.file?.current?.journal ?: Journal()
        val read = boot?.file?.view?.readThrough ?: emptyMap()
        loop.beginStep(step, read, recap != null, boot?.attendedDraft(title))
        loop.sync()
        publish(restart = true, restoredRecap = recap)
        storage?.boot = null
        keepFiles(next.scope)
    }

    /** What he held on earlier evenings he still has. The evening begins without waiting for the disk that knows it. */
    private fun keepFiles(scope: CoroutineScope) {
        val key = world.episode
        val season = saving?.season ?: return
        val lines = files.openedBefore(key).ifEmpty { return }
        val owner = run
        scope.launch(storage?.io ?: EmptyCoroutineContext) {
            val passed = archive.passed(key, season, lines).ifEmpty { return@launch }
            mailbox.trySend {
                if (run != owner) return@trySend
                files.keep(passed)
                publish(fresh = true)
            }
        }
    }

    suspend fun imported(boot: Restored) {
        val slot = checkNotNull(storage)
        active?.close()
        saving?.close()
        slot.boot = boot
        saving = SessionSave(CoroutineScope(coroutineContext), slot, title, clock, ::committed)
        seed = boot.seed
        enter(boot.pack, boot.carry, null)
    }

    /** The caller has closed the episode before this one. Without a new carry the last opening still counts. */
    suspend fun enter(
        pack: EpisodePack,
        carry: Carry?,
        gate: Gate?,
    ) {
        episode = pack
        openingCarry = carry ?: openingCarry
        world = World.start(title, pack, openingCarry, seed)
        begin(CoroutineScope(coroutineContext), gate)
    }

    suspend fun apply(
        asked: Input,
        outcome: OpContext? = null,
        beforeReveal: (suspend () -> Unit)? = null,
    ) {
        refusal(asked)?.let { return output.reject(it) }
        val input = kept(asked) ?: return
        val before = world
        val step = output.accepted(Vm.applyNow(episode, before, input), input, loop) ?: return
        update(tried(input))
        for (index in indexes) index.append(step)
        journal = journal.append(input, before, step)
        world = step.world
        if (world !== before && before.result == null) {
            beforeReveal?.invoke()
            if (outcome != null && outcome != OpContext.InScene) loop.focus(outcome)
            if (input.bookmarkSeq == null) loop.onStep(step, output.current.readThrough)
            loop.sync()
        }
        publish(accepted = true)
    }

    /** A line of an earlier evening brings the story's own pin for it. */
    private suspend fun kept(input: Input): Input? {
        if (input !is Input.SavePin) return input.takeUnless(output.current::stopsClock)
        val frame = output.current
        if (!frame.hasPinRoom(input.episode ?: frame.episode.episode)) {
            output.reject("Player pin limit reached")
            return null
        }
        if (input.episode == null) return input
        val found = archive.found(frame.episode, saving?.season ?: SeasonState(), input)
        if (found == null) output.reject("The player never had this line")
        return found
    }

    /** An equal frame tells nobody anything. [fresh] is for what has changed beside the rows: a list that lies open hears of it. */
    suspend fun publish(
        restart: Boolean = false,
        accepted: Boolean = false,
        restoredRecap: Recap? = null,
        fresh: Boolean = false,
    ) {
        val previous = output.current
        val screen = loop.state.value
        val visible = RevealedWorld(if (screen.gate == null) world else opening, screen.revealed, episode, story.rows)
        val same = previous.advance(screen, visible, restart, accepted).restoring(storage?.boot, restoredRecap)
        val next = if (fresh) same.copy(view = visible) else same
        val replacement = restart && storage != null && storage.boot == null && previous.status != SessionStatus.BOOTING
        if (restart) output.beginRun(replacement)
        output.offer(next, journal.inputs.size)
        save(replacement || storage?.boot?.notice == SessionNotice.RESTORED_FROM_BACKUP)
        if (replacement || next.justEnded(previous)) saving?.flush()
    }
}
