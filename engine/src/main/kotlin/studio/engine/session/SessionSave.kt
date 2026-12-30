package studio.engine.session

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import studio.engine.director.DirectorSnapshot
import studio.engine.director.RevealedWorld
import studio.engine.phone.takingUp
import studio.engine.save.AtomicStore
import studio.engine.save.CurrentEpisode
import studio.engine.save.SaveFile
import studio.engine.vm.Journal
import studio.engine.world.Carry
import studio.engine.world.SeasonState
import studio.engine.world.World
import studio.kernel.Outcome
import studio.kernel.WallClock
import studio.script.model.ir.EpisodePack
import studio.script.model.pack.TitlePack

public class SessionStorage(
    @get:JvmSynthetic internal val store: AtomicStore,
    @get:JvmSynthetic internal val io: CoroutineDispatcher,
) {
    internal var boot: Restored? = null
    internal var source: PackSource? = null
    internal var release: (() -> Unit)? = null
    internal var debug = false
}

@Suppress("LongParameterList")
internal data class Checkpoint(
    val pack: EpisodePack,
    val world: World,
    val journal: Journal,
    val point: DirectorSnapshot,
    val carry: Carry,
    val seed: Long,
    val paused: Boolean = false,
    val dismissedDraft: Int? = null,
)

private data class Revision(
    val file: SaveFile,
    val run: Int,
    val inputs: Int,
    val frame: SessionState,
)

/** The VM actor alone constructs checkpoints. The IO worker only receives finished immutable values. */
internal class SessionSave(
    scope: CoroutineScope,
    storage: SessionStorage,
    private val title: TitlePack,
    private val clock: WallClock,
    committed: (Int, Int, SessionState, SaveHealth) -> Unit,
) {
    private var latest =
        storage.boot?.file?.copy(titleVersion = title.manifest.version)
            ?: SaveFile(title.manifest.id, title.manifest.version, createdMs = clock.epochMs())
    val season: SeasonState get() = latest.season
    private val packs = storage.source as? CachedPacks
    private var reportedOp: Int? = null
    private val playTime = SessionTime(clock, latest)
    private val reported = MutableStateFlow<SaveHealth>(SaveHealth.OK)
    val health: SaveHealth get() = reported.value
    private val writer =
        Autosave<Revision>(
            scope,
            storage.io,
            clock,
            report = { revision, health ->
                reported.value = health
                committed(revision.run, revision.inputs, revision.frame, health)
            },
        ) { revision ->
            storage.store.save(revision.file) is Outcome.Ok
        }

    fun capture(
        state: Checkpoint,
        frame: SessionState,
        run: Int,
        replacement: Boolean,
    ) {
        // The director may be ahead of the last frame. The view that is saved belongs to the same phone as the point.
        val shown = RevealedWorld(state.world, state.point.revealed, state.pack)
        val view = frame.viewState.takingUp(frame.view, shown).withDraftDismissal(state.dismissedDraft)
        val previous = latest.current
        if (previous == null && latest.season.results.size >= state.world.episode.episode) {
            val opened = keep(view)
            // Repair a missing primary from its compacted backup without making the episode playable again.
            if (replacement || opened) {
                writer.offer(Revision(latest, run, state.journal.inputs.size, frame), replacement)
            }
            return
        }
        val current = state.episode(playTime.elapsed(state.world.episode, state.paused || state.point.ended))
        reportProgress(current)
        if (!replacement && previous == current && view == latest.view) return
        val credited = previous?.takeIf { it.key == current.key }?.playSeconds ?: ZERO_SECONDS
        latest =
            latest
                .copy(
                    current = current,
                    view = view,
                    updatedMs = clock.epochMs(),
                    playSeconds = latest.playSeconds + current.playSeconds - credited,
                ).compact(title, state.pack, state.world)
        val input = previous?.journal !== current.journal
        writer.offer(Revision(latest, run, state.journal.inputs.size, frame), input)
    }

    /** The result of the episode stands. What the player opens after the end belongs to the view alone. */
    private fun keep(view: ViewState): Boolean {
        if (view == latest.view) return false
        latest = latest.copy(view = view, updatedMs = clock.epochMs())
        return true
    }

    /** A restored episode may already be past the prefetch threshold on its first frame. */
    private fun reportProgress(current: CurrentEpisode) {
        if (packs == null || (latest.current?.key == current.key && reportedOp == current.opIndex)) return
        packs.progress(current.key, current.opIndex, current.totalOps)
        reportedOp = current.opIndex
    }

    suspend fun flush(): Boolean = writer.flush()

    fun close() {
        writer.close()
    }
}

private const val ZERO_SECONDS = 0L

private fun Checkpoint.episode(seconds: Long): CurrentEpisode =
    CurrentEpisode(
        key = world.episode,
        contentHash = pack.header.contentHash,
        structureHash = pack.header.structureHash,
        carry = carry,
        seed = seed,
        journal = journal,
        director = point,
        opIndex = world.cursor.pc,
        totalOps = pack.ops.size,
        playSeconds = seconds,
    )

internal fun SessionActor.save(replacement: Boolean = false) {
    val writer = saving ?: return
    val point =
        loop.checkpoint { screen, paused, dismissed ->
            Checkpoint(episode, world, journal, screen, openingCarry, seed, paused, dismissed)
        }
    writer.capture(point, output.current, run, replacement)
}

internal suspend fun SessionActor.saveAndFlush(): Boolean {
    val writer = saving ?: return true
    save()
    val ok = writer.flush()
    // Close may finish the actor before the worker's queued acknowledgement is read.
    val health = writer.health
    if (ok || health is SaveHealth.FAILING) output.acknowledge(output.current, journal.inputs.size, health)
    return ok
}
