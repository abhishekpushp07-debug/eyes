package studio.engine.session

import studio.engine.vm.Journal
import studio.engine.world.Carry
import studio.engine.world.EpisodeKey
import studio.engine.world.EpisodeResult
import studio.engine.world.SeasonFacts
import studio.engine.world.World

internal sealed interface Next {
    data class Episode(val key: EpisodeKey, val carry: Carry, val facts: SeasonFacts) : Next
    data class None(val reason: NoNextReason) : Next
}

internal enum class NoNextReason { SeasonComplete, PackMissing, EngineTooOld }

/** Single session writer. Replace must commit the entire checkpoint against the selected prior revision or throw. */
internal class SeasonFlow(
    initial: Checkpoint,
    private val episodeCount: Int,
    private val pack: (EpisodeKey) -> Pack,
    private val opening: (Next.Episode) -> World,
    private val replace: (Checkpoint, Checkpoint) -> Unit,
) {
    enum class Pack { Ready, Missing, TooNew }

    data class Stored(val key: EpisodeKey, val result: EpisodeResult, val facts: SeasonFacts)
    data class Active(val key: EpisodeKey, val journal: Journal)
    class Checkpoint(val selection: Long, val revision: Long, val current: Active?, records: List<Stored>) {
        val results = buildList { addAll(records) }
        val between: Boolean get() = current == null
    }

    /** Bind the compact result and facts to the exact active snapshot that produced them. */
    data class Finish(val source: Checkpoint, val stored: Stored)

    var checkpoint: Checkpoint = initial
        get() {
            check(!uncertain)
            return field
        }
        private set
    private var busy = false
    private var uncertain = false

    init {
        val last = requireNotNull(initial.current?.key ?: initial.results.lastOrNull()?.key)
        require(initial.selection > 0 && initial.revision >= 0 && last.episode in 1..episodeCount)
        require(last.episode == initial.results.size + if (initial.between) 0 else 1)
        initial.results.forEachIndexed { index, stored -> require(stored.key == last.copy(episode = index + 1)) }
    }

    fun finish(result: Finish): Next = transition {
        val active = checkNotNull(checkpoint.current)
        require(result.source === checkpoint && result.stored.key == active.key)
        // Dropping Active removes the journal in the same write that appends its compact result.
        commit(null, checkpoint.results + result.stored)
        resolve()
    }

    fun next(): Next = transition { resolve() }

    fun start(key: EpisodeKey): World? = transition {
        if (!checkpoint.between) return@transition null
        val episode = resolve() as? Next.Episode ?: return@transition null
        if (episode.key != key) return@transition null
        val world = opening(episode)
        check(world.episode == key)
        if (pack(key) != Pack.Ready) return@transition null
        commit(Active(key, Journal()), checkpoint.results)
        world
    }

    private fun resolve(): Next {
        check(checkpoint.between)
        val last = checkpoint.results.last()
        if (last.key.episode == episodeCount) return Next.None(NoNextReason.SeasonComplete)
        val key = last.key.copy(episode = last.key.episode + 1)
        return when (pack(key)) {
            Pack.Missing -> Next.None(NoNextReason.PackMissing)
            Pack.TooNew -> Next.None(NoNextReason.EngineTooOld)
            Pack.Ready -> Next.Episode(key, last.result.carry, last.facts)
        }
    }

    private fun commit(active: Active?, records: List<Stored>) {
        val prior = checkpoint
        val updated = Checkpoint(prior.selection, Math.incrementExact(prior.revision), active, records)
        // A lost reply may follow a successful write. Only a fresh restore may decide which revision survived.
        uncertain = true
        replace(prior, updated)
        checkpoint = updated
        uncertain = false
    }

    private inline fun <T> transition(block: () -> T): T {
        check(!busy && !uncertain)
        busy = true
        try {
            return block()
        } finally {
            busy = false
        }
    }
}
