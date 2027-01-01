package studio.engine.director

import kotlinx.serialization.Serializable
import studio.engine.vm.Emit
import studio.engine.vm.Step
import studio.engine.world.EpisodeKey
import studio.script.model.ir.OutcomePoint
import java.security.MessageDigest

/** Only an accepted wake at the current boundary needs saving. Never persist text or clock readings. */
@Serializable
public data class OutcomeWake(
    val episode: EpisodeKey,
    val journalPosition: Int,
    val count: Int,
    val interaction: Int,
    val option: Int,
    val lastIndex: Int,
    val resumePc: Int,
    val revision: String = "",
)

/** One live step or its replay. Replace the whole instance and its queue together. */
internal class OutcomePlayback(
    private val step: Step,
    private val journalPosition: Int,
    schedule: Map<OutcomePoint, Long>,
    restored: DirectorSnapshot,
    titleContentHash: String,
    episodeContentHash: String,
) {
    // Both hashes must come from the installed, decoded packs, never the save.
    private val delays = schedule.toMap()
    private val sleep = StageSleep(delays)
    private val revision by lazy(LazyThreadSafetyMode.NONE) {
        val key = buildString {
            append("outcome-v1:$titleContentHash:$episodeContentHash")
            for ((point, delay) in delays.entries.sortedBy { it.key.address() }) {
                append(";${point.address()}:$delay")
            }
        }
        MessageDigest.getInstance("SHA-256").digest(key.encodeToByteArray()).toHexString()
    }

    private fun OutcomePoint.address() = "$interaction:$option:$lastIndex:$resumePc"

    private var completed = restored.completedEmits
    private val revealed = restored.revealed
    private var pending: OutcomeWake? = null
    private var accepted = restored.outcomeWake
    private var scheduled = false

    init {
        require(journalPosition >= 0 && completed in 0..step.emits.size)
        require(delays.values.all { it >= 0 })
        require(titleContentHash.isPackHash() && episodeContentHash.isPackHash())
        var previous = 0
        for ((count, _) in step.deliveries) {
            require(count > previous && count <= step.emits.size)
            previous = count
        }
        val boundary = step.deliveries.singleOrNull { it.emittedCount == completed }
        if (boundary == null || !sleep.scheduled(boundary.point) ||
            accepted == null || accepted != receipt(completed, boundary.point)
        ) accepted = null
    }

    private fun String.isPackHash() = length == 64 && all { it in '0'..'9' || it in 'a'..'f' }

    private fun receipt(count: Int, point: OutcomePoint) = with(point) {
        OutcomeWake(step.world.episode, journalPosition, count, interaction, option, lastIndex, resumePc, revision)
    }

    private var outstanding = 0
    val awaitingWake: Boolean get() = outstanding > 0

    val canReveal: Boolean get() = sleep.canReveal

    fun capture(state: DirectorSnapshot): DirectorSnapshot =
        state.copy(completedEmits = completed, outcomeWake = accepted)

    fun dark(token: StageSleep.Opening, now: Long): Boolean = sleep.dark(token, now)

    fun wake(token: StageSleep.Opening, now: Long): Boolean {
        if (!sleep.wake(token, now)) return false
        outstanding--
        accepted = checkNotNull(pending)
        pending = null
        return true
    }

    /** Visit every event for context and hold bookkeeping. Enqueue its actions only when !played.
     * Append input last. Drain the same FIFO only while canReveal, including after a restore. */
    fun schedule(
        visit: (index: Int, event: Emit, played: Boolean) -> Unit,
        enqueue: (() -> Unit) -> Unit,
        lock: (StageSleep.Opening) -> Unit,
    ) {
        check(!scheduled)
        scheduled = true
        val skip = completed
        val points = step.deliveries.associate { it.emittedCount to it.point }
        for ((index, event) in step.emits.withIndex()) {
            val count = index + 1
            visit(index, event, count <= skip || event is Emit.ItemAdded && event.item.seq <= revealed)
            if (count < skip) continue
            val point = points[count]?.takeIf(sleep::scheduled)
            if (count == skip && (point == null || accepted != null)) continue
            if (point != null) outstanding++
            enqueue {
                check(canReveal)
                completed = count
                accepted = null
                if (point != null) {
                    pending = receipt(count, point)
                    lock(checkNotNull(sleep.afterItem(point)))
                }
            }
        }
    }
}
