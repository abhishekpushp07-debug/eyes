package studio.engine.world

import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.PersistentMap
import kotlinx.collections.immutable.PersistentSet
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentMapOf
import kotlinx.collections.immutable.persistentSetOf
import studio.kernel.ContactId
import studio.kernel.PinId
import studio.kernel.ThreadId
import studio.script.model.ir.Presentation

public data class ProofAnchor(
    val thread: ThreadId,
    val seq: Int?,
    val contact: ContactId,
)

public enum class AttemptState { OPEN, RESOLVED, EXHAUSTED, EXPIRED, TIMED_OUT }

@Suppress("LongParameterList")
public data class Attempt(
    val tries: Int = 0,
    val tried: PersistentSet<Int> = persistentSetOf(),
    val dismissed: Boolean = false,
    val pins: PersistentList<PinId> = persistentListOf(),
    val hints: Int = 0,
    val misses: Int = 0,
    val settled: Int? = null,
    val anchor: ProofAnchor? = null,
    val presentation: Presentation? = null,
    val state: AttemptState = AttemptState.OPEN,
)

public data class Pending(
    val interaction: Int? = null,
    val page: Int? = null,
    val optional: PersistentSet<Int> = persistentSetOf(),
    val offers: PersistentMap<PinId, PinOffer> = persistentMapOf(),
    val attempts: PersistentMap<Int, Attempt> = persistentMapOf(),
) {
    public fun attempt(index: Int): Attempt = attempts[index] ?: Attempt()

    internal fun update(
        index: Int,
        attempt: Attempt,
    ): Pending = copy(attempts = attempts.putting(index, attempt))
}
