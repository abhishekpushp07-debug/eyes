package studio.engine.director

import studio.engine.query.callRoles
import studio.engine.vm.Block
import studio.engine.vm.Step
import studio.engine.vm.closesAt
import studio.kernel.StoryInstant

private const val SECOND_MS = 1_000L

/** The open question. Its [clock] stands until he has [seen] it, and calls out once. [rings]: he keeps it as a ring. */
private data class Fuse(
    val interaction: Int,
    val clock: Countdown,
    val rings: Boolean = false,
    val seen: Boolean = false,
    val called: Boolean = false,
)

/**
 * The only place where a player's time is spent: on the open question and on the stretch around it.
 * It never asks a clock itself. The reveal loop says what has passed.
 */
internal class ClockTrack {
    var policy: TimePolicy = TimePolicy.Standard
    var span: SpanRun? = null

    /** After hours away he reads first what has happened. No clock runs behind it. */
    var covered = false

    /** A page lies over the phone. A question that he has not seen waits behind it, and one that he has seen runs on. */
    var behind = false

    /** Something lies over the phone. The lines of a chat go on behind it, because they stay. A scene has no page to go back to. */
    val hides: Boolean get() = covered || behind

    /** An evening in real time stands with its clock. A story at his pace may go on behind the page. */
    val stands: Boolean get() = covered && keepsTime
    private var fuse: Fuse? = null
    var live = false
        private set
    private var asking = false

    /** The open question, also one without a clock, and whether he has stood before it since it was asked last. */
    private var open: Int? = null
    var met = false
        private set

    /** What a save has to know of a question that has no clock. */
    val metQuestion: Int? get() = open.takeIf { met }

    /** The end of the stretch, while it is one that comes by itself. */
    private val limit: Countdown? get() = span?.clock.takeIf { policy != TimePolicy.Untimed }

    /** No question inside can outlive it. Only a ring lasts as long as it was promised, whatever ends around it. */
    private val last: Countdown? get() = limit.takeUnless { fuse?.rings == true }

    /** Real time is running: what is due comes, whatever the player looks at. */
    val keepsTime: Boolean get() = limit != null

    /** The question on the screen goes on running while the story waits for the player to come back to it. */
    val seen: Boolean get() = fuse?.seen == true

    val nextDelayMs: Long
        get() {
            if (policy == TimePolicy.Untimed) return Long.MAX_VALUE
            val clocks = listOf(limit.takeIf { live }, fuse?.clock.takeIf { asking })
            return clocks.filterNotNull().filterNot { it.spent }.minOfOrNull { it.remaining(policy) } ?: Long.MAX_VALUE
        }

    /** The same question asked again after a hint keeps its clock. */
    fun ask(
        interaction: Int,
        ms: Long,
        rings: Boolean = false,
    ) {
        if (fuse?.interaction != interaction) fuse = Fuse(interaction, Countdown(ms), rings)
    }

    /** The phone was put away with this question in front of him. */
    fun resume(
        interaction: Int,
        clock: Countdown,
        rings: Boolean,
    ) {
        fuse = Fuse(interaction, clock, rings, seen = true)
    }

    /** What the open question will have left. One he has not seen has all its time and is nothing to keep. */
    fun left(ms: Long): Pair<Int, Countdown>? {
        val over = spentAt(ms) != null
        val open = fuse?.takeIf { it.seen || over } ?: return null
        val clock = if (asking) open.clock.spend(ms, policy) else open.clock
        return open.interaction to if (over) clock.endingAfter(NOW) else clock
    }

    /** At least [ms] of his time for a question that he has seen, and for the evening around it. Nobody gets more than he had. */
    fun leave(ms: Long) {
        val open = fuse?.takeIf { it.seen && !it.called } ?: return
        fuse = open.copy(clock = open.clock.atLeast(ms, policy))
        span = span?.let { it.copy(clock = it.clock?.atLeast(ms, policy)) }
    }

    /** Only a save brings back a question whose time is over and that has not called out. */
    val overdue: Boolean get() = fuse?.let { it.clock.spent && !it.called } == true

    /** A clock ends with its question. */
    fun keep(interaction: Int?) {
        if (fuse?.interaction != interaction) fuse = null
        open = interaction
        met = false
    }

    /** The question stays, and from now on it waits. */
    fun forget() {
        fuse = null
    }

    /** The phone was put away after he had stood before this question. */
    fun returnsTo(interaction: Int) {
        met = open == interaction
    }

    /** The rows of its last minute still belong to a spent stretch, also behind a question that ends with it. */
    fun closeSpent() {
        if (limit?.spent == true && fuse?.called != true) span = null
    }

    /** Whether the phone is in the player's hand, and whether the question stands in front of him. */
    fun run(
        live: Boolean,
        asked: Boolean,
    ) {
        this.live = live
        asking = live && asked
        met = met || asking
        if (asking) fuse = fuse?.let { if (it.seen) it else it.copy(seen = true, clock = it.clock.within(last)) }
    }

    fun elapse(ms: Long) {
        if (asking) fuse = fuse?.let { it.copy(clock = it.clock.spend(ms, policy)) }
        if (live) span = span?.let { it.copy(clock = it.clock?.spend(ms, policy)) }
    }

    /** The question whose time is over once [ms] more have passed. One he never saw dies with the stretch. */
    fun spentAt(ms: Long): Int? {
        val open = fuse ?: return null
        val own = if (asking) open.clock.spend(ms, policy) else open.clock
        val end = if (live) last?.spend(ms, policy) else last
        return open.interaction.takeIf { own.spent || end?.spent == true }
    }

    /** Hands over a spent question once. */
    fun expired(): Int? {
        val index = spentAt(NOW).takeIf { fuse?.called == false }
        if (index != null) fuse = fuse?.let { it.copy(clock = it.clock.endingAfter(NOW), called = true) }
        return index
    }

    fun deadline(
        now: Long,
        closesAt: (Int) -> StoryInstant?,
    ): TimePolicy.Deadline? {
        val open = fuse?.takeIf { it.seen } ?: return null
        val clock = open.clock.copy(left = minOf(open.clock.left, last?.left ?: open.clock.left))
        val left = clock.remaining(policy)
        return TimePolicy.Deadline(
            open.interaction,
            clock.total(policy),
            left,
            closesAt(open.interaction),
            now.end(left, asking),
        )
    }

    fun stretch(now: Long): TimePolicy.Span? {
        val run = span ?: return null
        val left = run.clock?.remaining(policy) ?: NOW
        val total = run.clock?.total(policy) ?: NOW
        return TimePolicy.Span(total, left, run.until, run.from, now.end(left, live && keepsTime))
    }

    private fun Long.end(
        left: Long,
        running: Boolean,
    ): Long? = if (running && policy != TimePolicy.Untimed) this + left else null

    private companion object {
        const val NOW = 0L
    }
}

/** A fuse starts full: his time is what he has when he sees the question. */
private fun Countdown.within(limit: Countdown?): Countdown =
    if (limit == null || limit.left >= left) this else Countdown(limit.remaining(TimePolicy.Standard), limit.left)

/** Registered when the last row before it has been shown. */
internal fun Playback.enqueueDeadline(interaction: Int) {
    val seconds = secondsFor(interaction) ?: return
    queue.add { clocks.ask(interaction, seconds * SECOND_MS, lastsAsTheRing(interaction)) }
}

/** Behind a ring he sees no question before he takes the call. The evening may end meanwhile, and his time does not. */
internal fun Playback.lastsAsTheRing(interaction: Int): Boolean =
    pack.callRoles(interaction).isNotEmpty() || (calls.asksBehindTheRing && calls.waitsForHim)

internal fun Playback.keepClock(step: Step) = clocks.keep((step.block as? Block.NeedsChoice)?.interaction)

/** Called whenever the queue rests. Nothing but the question itself may stand in front of the player. */
internal fun Playback.runClocks(live: Boolean) {
    if (current.mode == DirectorMode.ENDED) clocks.span = null
    val seen = live && !clocks.covered
    if (seen && clocks.overdue) endClocks()
    // What was due while it rang still comes as a row of that evening: at once, and without waiting for his eyes.
    if (!calls.ringsOut) clocks.closeSpent()
    val asked = if (current.mode == DirectorMode.IDLE) queue.isEmpty() && !hidden else awaitsReturn()
    clocks.run(seen && inHand, asked)
    showClocks()
}

/** A call stands over a locked phone. Over a lock screen of the story it does not: nothing goes on behind that one. */
private val Playback.inHand: Boolean get() = !current.locked || (calls.line != null && !midLock)

/** Something lies over the question, and he has not seen it yet. */
private val Playback.hidden: Boolean
    get() = (calls.asksBehindTheRing && calls.waits) || (clocks.behind && !clocks.seen)

/** A sheet takes the focus from the chat, and a hint then waits for it. The question is still in his hand. */
private fun Playback.awaitsReturn(): Boolean =
    current.mode == DirectorMode.WAITING_FOCUS && watching == null && clocks.seen

/** The page comes or goes in the middle of another wait. */
internal fun Playback.cover(behind: Boolean) {
    if (clocks.behind == behind) return
    interrupt()
    clocks.behind = behind
}

/** Seen or not, nobody needs to come back for a question whose time is over. */
internal fun Playback.endClocks() {
    val index = clocks.expired() ?: return
    val asked = target
    if (current.mode == DirectorMode.WAITING_FOCUS && asked != null) {
        current = current.copy(notices = current.notices.removing(title.inputNotice(asked)))
    }
    expire(index)
}

/** The screen moves its clocks by itself. It is told only what it cannot know. */
internal fun Playback.showClocks() {
    val now = clock.monotonicMs()
    val deadline = current.deadline.unless(clocks.deadline(now, pack::closesAt)) { copy(remainingMs = it.remainingMs) }
    val span = current.span.unless(clocks.stretch(now)) { copy(remainingMs = it.remainingMs) }
    if (deadline === current.deadline && span === current.span && clocks.policy == current.timePolicy) return
    current = current.copy(timePolicy = clocks.policy, deadline = deadline, span = span)
}

/** A running clock that only has less left is the one the screen already shows. */
private fun <T> T?.unless(
    next: T?,
    asShown: T.(T) -> T,
): T? = if (this != null && next?.asShown(this) == this) this else next

internal fun Playback.changeTimePolicy(policy: TimePolicy) {
    if (clocks.policy == policy) return
    interrupt()
    clocks.policy = policy
    if (clocks.span?.clock != null || calls.speech.speaks) {
        rewait?.let { waitMs = it() }
        if (typingMs > ZERO_MS) typingMs = waitMs
        current = current.copy(clockWaitUntilMs = current.clockWaitUntilMs?.let { clockWaitDeadline() })
    }
    comeAnyway()
    showClocks()
}
