package studio.engine.world

import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.PersistentMap
import kotlinx.collections.immutable.PersistentSet
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentMapOf
import kotlinx.collections.immutable.persistentSetOf
import studio.kernel.ContactId
import studio.kernel.PinId
import studio.kernel.StoryInstant
import studio.kernel.ThreadId
import studio.script.model.ir.OpContext
import studio.script.model.ir.Presentation
import studio.script.model.ir.Target

@OptIn(ExperimentalVersionOverloading::class)
public data class PinOffer(
    val source: String? = null,
    val until: Int? = null,
    @IntroducedAt("1.1")
    val context: Ctx = OpContext.InScene,
)

internal data class ProofAnchor(
    val thread: ThreadId,
    val seq: Int?,
    val contact: ContactId,
)

/**
 * One accepted answer and where in the story it fell. [given] is as in [Attempt.answer]. A [late] one came from the clock
 * and not from him.
 */
internal data class Answered(
    val option: Int,
    val given: Target?,
    val seq: Int,
    val clock: StoryInstant?,
    val late: Boolean = false,
)

public enum class AttemptState { OPEN, RESOLVED, EXHAUSTED, EXPIRED, TIMED_OUT }

@Suppress("LongParameterList")
@ConsistentCopyVisibility
public data class Attempt internal constructor(
    internal val context: Ctx = OpContext.InScene,
    internal val tries: Int = 0,
    val tried: PersistentSet<Int> = persistentSetOf(),
    internal val dismissed: Boolean = false,
    val pins: PersistentList<PinId> = persistentListOf(),
    internal val hints: Int = 0,
    val misses: Int = 0,
    internal val settled: Int? = null,
    internal val anchor: ProofAnchor? = null,
    internal val presentation: Presentation? = null,
    internal val state: AttemptState = AttemptState.OPEN,
    internal val answers: PersistentList<Answered> = persistentListOf(),
    /** The option to which the last proof fell. Null when it was on no list. */
    internal val fell: Int? = null,
) {
    /** The composed paper, or a [Target.Pick] where several things fit one option. Null when the option says it all. */
    internal val answer: Target? get() = answers.lastOrNull()?.given
}

@ConsistentCopyVisibility
public data class Pending internal constructor(
    val interaction: Int? = null,
    internal val page: Int? = null,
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
