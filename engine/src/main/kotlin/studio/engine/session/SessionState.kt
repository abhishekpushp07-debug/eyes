package studio.engine.session

import kotlinx.collections.immutable.PersistentMap
import kotlinx.collections.immutable.persistentMapOf
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.intOrNull
import studio.engine.director.DirectorMode
import studio.engine.director.DirectorState
import studio.engine.director.ItemsPrefix
import studio.engine.director.Recap
import studio.engine.director.RevealedWorld
import studio.engine.phone.holds
import studio.engine.phone.inHand
import studio.engine.phone.takingUp
import studio.engine.query.InteractionView
import studio.engine.query.visibleArrival
import studio.engine.vm.choiceDirection
import studio.engine.world.EpisodeKey
import studio.engine.world.Item
import studio.engine.world.Status
import studio.engine.world.World
import studio.kernel.PinId
import studio.kernel.Problem
import studio.kernel.StoryInstant
import studio.kernel.ThreadId
import studio.script.model.ir.OpContext

public enum class SessionStatus { BOOTING, PLAYING, EPISODE_ENDED, FAULTED, CLOSED }

/** A single publication pairs a reveal boundary with the world that produced it. */
@OptIn(ExperimentalVersionOverloading::class)
@Suppress("LongParameterList")
public data class SessionState(
    val view: RevealedWorld,
    val director: DirectorState,
    val status: SessionStatus,
    val readThrough: PersistentMap<ThreadId, Int> = persistentMapOf(),
    val lastRejection: Problem? = null,
    val committedInputs: Int = 0,
    val notice: SessionNotice? = null,
    val saveHealth: SaveHealth = SaveHealth.OK,
    val viewState: ViewState = ViewState(readThrough = readThrough),
    /** Different on each start, even when the same pack is replayed. */
    @IntroducedAt("1.1")
    val playback: Long = 0L,
    /** Notices already present in the saved playback remain in the shade without ringing again. */
    @IntroducedAt("1.2")
    val restoredThrough: Int = 0,
    /** A long absence from a saved episode. This is cleared when the player resumes their route. */
    @IntroducedAt("1.3")
    val restoredRecap: Recap? = null,
) {
    public val episode: EpisodeKey get() = view.raw.episode
    public val interaction: InteractionView? get() = view.interaction

    /** A tool that stays open beside the question he is asked. */
    public val window: InteractionView? get() = view.window

    /** Whatever he may answer now, by its number. */
    internal fun question(index: Int): InteractionView? =
        listOfNotNull(interaction, window).firstOrNull { it.index == index }

    public class PinArrival internal constructor(
        public val rows: ItemsPrefix,
        public val row: Item.PinDrop,
        public val group: ThreadId?,
    )

    /** Only the displayed grant row can start a pin flight. Offers are never arrivals. */
    public fun pinArrival(id: PinId): PinArrival? = visibleArrival(id)

    /** A pending optional question keeps its own origin while a different chat waits for its send. */
    public val decisionContext: OpContext?
        get() {
            if (status != SessionStatus.PLAYING || director.locked || director.gate != null) return null
            if (view.revealed != director.revealed) return null
            val question = interaction ?: return null
            val waiting = director.mode == DirectorMode.WAITING_FOCUS && question.index in view.raw.pending.optional
            return question.context.takeIf { (waiting || director.mode == DirectorMode.IDLE) && view.holds(it) }
        }

    /**
     * Whether this question is still the open one. It is also while a line is told that came after it, and while he is away,
     * although no answer is taken then.
     */
    public fun stillAsks(question: Int): Boolean {
        val pending = view.raw.pending
        if (status != SessionStatus.PLAYING || (interaction?.index ?: question) != question) return false
        return pending.interaction == question || question in pending.optional
    }

    /** A bound tool may replace its generic miss message only while the player can see its question. */
    public val toolMissLine: String?
        get() {
            val prompt = interaction ?: return null
            if (prompt.tool == null || decisionContext == null) return null
            val fields = view.pack?.choiceDirection(prompt.index) ?: return null
            val value = fields["missLine"] as? JsonPrimitive ?: return null
            return value.content.takeIf { value.isString && it.isNotBlank() }
        }

    /** Cost in the writer's units for a visible prompt or a previously recorded miss. */
    public fun toolMissCost(index: Int): Int {
        val current = interaction?.takeIf { it.index == index && it.tool != null }
        if (current == null || decisionContext == null) {
            if (view.revealed != view.raw.seq || director.revealed != view.revealed) return INITIAL
            if (view.raw.pending
                    .attempt(index)
                    .misses <= INITIAL
            ) {
                return INITIAL
            }
        }
        val fields = view.pack?.choiceDirection(index) ?: return INITIAL
        val cost = (fields["missCost"] as? JsonPrimitive)?.intOrNull ?: return INITIAL
        return cost.coerceAtLeast(INITIAL)
    }

    /** Only the active question can request a timer. It never contains a target or result. */
    public val toolOptionDelayMs: Long?
        get() {
            val prompt = interaction ?: return null
            if (prompt.tool == null || decisionContext == null) return null
            val choice = view.pack?.choiceDirection(prompt.index) ?: return null
            val value = (choice["optionDelayMs"] as? JsonPrimitive)?.intOrNull ?: return null
            return value.takeIf { it > INITIAL }?.toLong()
        }

    public val storyClock: StoryInstant? get() = view.storyClock
}

internal const val INITIAL = 0

internal fun SessionState.advance(
    played: DirectorState,
    visible: RevealedWorld,
    restart: Boolean,
    accepted: Boolean,
): SessionState {
    if (status == SessionStatus.FAULTED && !restart) return copy(director = view.inHand(played))
    val screen = visible.inHand(played)
    // An equal frame keeps the projections that readers have already made from it.
    val view = this.view.takeIf { it.raw === visible.raw && it.revealed == visible.revealed } ?: visible
    val status = view.raw.status(screen)
    val activeView = viewState.following(this.view, view, restart).naming(view.raw.inventory)
    return copy(
        view = view,
        director = screen,
        status = status,
        readThrough = activeView.readThrough,
        viewState = activeView,
        playback = if (restart) playback.inc() else playback,
        restoredThrough = if (restart) INITIAL else restoredThrough,
        restoredRecap = restoredRecap.takeUnless { restart },
        lastRejection = this.lastRejection.takeUnless { accepted || restart },
        committedInputs = if (restart) INITIAL else this.committedInputs,
    )
}

private fun ViewState.following(
    before: RevealedWorld,
    after: RevealedWorld,
    restart: Boolean,
): ViewState {
    if (restart) return starting(after.raw.episode)
    val draft = draft?.takeUnless { it.page in after.raw.pages }
    val laid = player.laid.stillOpen(after.raw.pending)
    val same = draft == this.draft && laid === player.laid
    val view = if (same) this else copy(player = player.copy(draft = draft, laid = laid))
    return view.takingUp(before, after)
}

private fun World.status(screen: DirectorState): SessionStatus =
    when {
        status == Status.FAULTED -> SessionStatus.FAULTED
        screen.mode == DirectorMode.ENDED -> SessionStatus.EPISODE_ENDED
        else -> SessionStatus.PLAYING
    }

internal fun SessionState.justEnded(previous: SessionState): Boolean =
    status == SessionStatus.EPISODE_ENDED && previous.status != status
