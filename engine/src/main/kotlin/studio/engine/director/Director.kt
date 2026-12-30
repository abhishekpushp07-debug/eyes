package studio.engine.director

import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.PersistentMap
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentMapOf
import kotlinx.coroutines.flow.StateFlow
import kotlinx.serialization.Serializable
import studio.engine.session.CallState
import studio.engine.vm.Step
import studio.engine.world.Ctx
import studio.kernel.ContactId
import studio.kernel.ThreadId
import studio.script.model.story.CallScript

public interface Director {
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

@OptIn(ExperimentalVersionOverloading::class)
public data class Typing(
    val context: Ctx,
    val contact: ContactId,
    @IntroducedAt("1.1")
    val second: ContactId? = null,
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
    /** How long the phone lay there untouched, in real time and not in the story's. */
    val awayMs: Long,
) {
    /** So long that a page tells him what has happened. The clocks stand behind it until he leaves it. */
    public val page: Boolean get() = awayMs > RETURN_AFTER_MS

    public companion object {
        public const val RETURN_AFTER_MS: Long = 21_600_000L
    }
}

@OptIn(ExperimentalVersionOverloading::class)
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
    @IntroducedAt("1.1")
    val threadBeats: ThreadBeats? = null,
    @IntroducedAt("1.2")
    val presence: PersistentMap<ThreadId, PeerStatus> = persistentMapOf(),
    /** Monotonic deadline for the current wait that can advance the visible clock. */
    @IntroducedAt("1.3")
    val clockWaitUntilMs: Long? = null,
    @IntroducedAt("1.4")
    val timePolicy: TimePolicy = TimePolicy.Standard,
    @IntroducedAt("1.4")
    val deadline: TimePolicy.Deadline? = null,
    @IntroducedAt("1.4")
    val span: TimePolicy.Span? = null,
    @IntroducedAt("1.4")
    val call: CallState = CallState.Idle,
    /** Where the words of [call] stand in the pack. Null when it has none. */
    @IntroducedAt("1.4")
    internal val callScript: CallScript? = null,
    /** Where the piece of film stands that began last in this call. */
    @IntroducedAt("1.4")
    internal val callPiece: Int? = null,
    /**
     * Until when he reads what came, at his pace. Monotonic, like [clockWaitUntilMs]. Zero when he owes nothing, and as soon
     * as he has read before the question of a tool.
     */
    @IntroducedAt("1.4")
    val readUntilMs: Long = 0,
) {
    public data class PeerStatus(
        public val online: Boolean,
        public val lastSeen: String?,
    )

    /** A transient prefix only. The final beat publishes the complete narration as one revealed item. */
    public class ThreadBeats internal constructor(
        public val thread: ThreadId,
        public val released: PersistentList<String>,
    )
}
