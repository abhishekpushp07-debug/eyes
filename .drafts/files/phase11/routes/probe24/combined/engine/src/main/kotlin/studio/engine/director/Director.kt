package studio.engine.director

import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.PersistentMap
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentMapOf
import kotlinx.coroutines.flow.StateFlow
import kotlinx.serialization.Serializable
import studio.engine.vm.Step
import studio.engine.world.Ctx
import studio.kernel.ContactId

internal interface Director {
    public val state: StateFlow<DirectorState>

    public fun onStep(step: Step)

    public fun focus(ctx: Ctx?)

    public fun hurry()

    public fun setPace(pace: Pace)

    public fun pause()

    public fun resume()
}

public enum class DirectorMode { IDLE, REVEALING, WAITING_FOCUS, HOLDING, PAUSED, ENDED }

public enum class Pace { NORMAL, FAST, INSTANT }

public enum class Receipt { SENT, DELIVERED, READ }

public data class Typing(
    val context: Ctx,
    val contact: ContactId,
)

public data class Silence(
    val context: Ctx,
    val remainingMs: Long,
)

@Serializable
public data class Gate(
    val untilEpochMs: Long,
    val reason: String,
)

public data class Recap(
    val lastNotices: PersistentList<Notice>,
)

@Suppress("LongParameterList")
public data class DirectorState(
    val mode: DirectorMode = DirectorMode.IDLE,
    val revealed: Int = 0,
    val focus: Ctx? = null,
    val pace: Pace = Pace.NORMAL,
    val typing: PersistentMap<Ctx, Typing> = persistentMapOf(),
    val silence: Silence? = null,
    val locked: Boolean = true,
    val notices: PersistentList<Notice> = persistentListOf(),
    val composing: Composing? = null,
    val ready: ReadyToSend? = null,
    val draft: DraftGhost? = null,
    val ending: EpisodeEnding? = null,
    val lockText: String? = null,
    val receipts: PersistentMap<Int, Receipt> = persistentMapOf(),
    val scene: SceneStarts? = null,
    val tension: Tension? = null,
    val ambient: Ambient? = null,
    val nudge: Nudge? = null,
    val gate: Gate? = null,
    val recap: Recap? = null,
)
