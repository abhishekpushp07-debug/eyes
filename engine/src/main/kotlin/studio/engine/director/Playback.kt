package studio.engine.director

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import studio.engine.phone.onPhoneAt
import studio.engine.vm.Block
import studio.engine.vm.Emit
import studio.engine.vm.Step
import studio.engine.world.Ctx
import studio.engine.world.Item
import studio.kernel.StoryInstant
import studio.kernel.ThreadId
import studio.kernel.WallClock
import studio.script.model.ContactKind
import studio.script.model.PacingProfile
import studio.script.model.ThreadKind
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.OpContext
import studio.script.model.ir.Presentation
import studio.script.model.pack.TitlePack

@Suppress("LongParameterList")
internal class Playback(
    val title: TitlePack,
    val pack: EpisodePack,
    val clock: WallClock,
    val sleeper: Sleeper,
    initial: DirectorState,
    var autoSend: Boolean,
    val send: () -> Unit,
    val profile: PacingProfile,
    val progress: Progress,
    val expire: (Int) -> Unit = {},
    val lived: Set<Int> = emptySet(),
) {
    val output = MutableStateFlow(initial)
    var current: DirectorState
        get() = output.value
        set(value) {
            output.value = value
        }

    val archives: Set<Ctx> =
        title.cast.threads
            .filter { it.kind == ThreadKind.ARCHIVE }
            .mapTo(mutableSetOf()) { OpContext.InThread(it.id) }
    val player =
        title.cast.contacts
            .first { it.kind == ContactKind.ME }
            .id
    val pacing = PacingMath(profile, title.cast)
    val holds = Holds(pacing)
    var fixed = false
    var readingScene = false
    var unreadMs = ZERO_MS

    /** What came where he does not look, and how long he needs for it once he opens it. */
    val unseen = mutableMapOf<Ctx, Long>()

    /** Only the introduction of a tool waits for the reader, so only then somebody has to say that he has read. */
    var asksWithATool = false
    var skipping = false
    var known = false

    /** The room waits for a paper, and he may look for it in his phone. */
    var roams = false
    var paused: Interruption? = null
    var waitingForRecap = false
    var restoredDraft: Int? = null
    var typingMs = ZERO_MS
    var midLock = false

    /** The next in the queue belongs to a scene. */
    var sceneNext = false

    /** No beat begins and none runs out where he cannot see it. It goes on when nothing lies over the phone any more. */
    val unseenScene: Boolean get() = clocks.hides && (sceneNext || current.scene != null)
    var examined: (Int) -> Boolean = { false }
    val cueBus = CueBus()
    var lastContext: Ctx? = null
    val composer = ComposerTrack()
    val receipts = ReceiptTrack(title.cast, pacing, initial.receipts)
    val presence = PresenceTrack(title.cast, pacing, title.manifest.phone.onlineLingerMs)
    val dots = TypingTrack(title.cast, pacing)
    val clocks = ClockTrack()
    val calls = CallTrack(title, pack, pacing, clocks, clock::monotonicMs)
    var target: Ctx? = null
    var watching: Emit.ItemAdded? = null
    var nudgeIn: Long? = null
    val queue = ArrayDeque<Playback.() -> Unit>()
    var previous: Item? = null
    var read: Map<ThreadId, Int> = emptyMap()

    /** The rows of this step that move the evening on, and the minute it has reached. */
    val ahead = ArrayDeque<Item>()
    var storyNow: StoryInstant? = null

    /** The minute at which the next phone is taken up, until a row on it brings a later one. */
    var turnedAt: StoryInstant? = null

    /** Whether a conversation lies on the phone in hand. */
    var here: (ThreadId) -> Boolean = { true }

    /** The current wait, asked again when the player changes the policy in the middle of it. */
    var rewait: (() -> Long)? = null

    // Keep the authored duration separate from the running pause, gap or typing timer.
    var paidHoldMs = ZERO_MS
    private var timer: Job? = null
    private var started = ZERO_MS
    var waitMs = ZERO_MS

    fun enqueue(step: Step) {
        // A bookmark advances the journal, but has no playback of its own.
        if (composer.active != null && step.block == Block.NeedsSend && step.emits.isEmpty()) {
            progress.completed = step.emits.size
            return
        }
        interrupt()
        here = RevealedWorld(step.world, current.revealed, pack).run { onPhoneAt(revealed) }
        keepClock(step)
        resetComposer()
        holds.reset()
        unreadMs = ZERO_MS
        asksWithATool = step.world.pending.interaction
            ?.let { pack.interactions[it].present } == Presentation.TOOL
        scheduleEmits(step)
        enqueueInput(step)
        queue.add { current = current.copy(mode = DirectorMode.IDLE) }
    }

    fun enqueueSilence(
        ctx: Ctx,
        minutes: Int,
    ) {
        queue.add {
            waitMs = fitted(holds.silence(minutes, rhythm))
            current =
                current.copy(
                    mode = DirectorMode.HOLDING,
                    silence = Silence(ctx, waitMs),
                    clockWaitUntilMs = if (ctx !in archives) clockWaitDeadline() else null,
                )
        }
        queue.add { current = current.copy(silence = null, clockWaitUntilMs = null) }
    }

    private fun enqueueHold(plan: HoldPlan) {
        if (plan.fixedMs == ZERO_MS && plan.skippableMs == ZERO_MS) return
        queue.add {
            current = current.copy(mode = DirectorMode.HOLDING)
            fixedWait(plan.fixedMs)
        }
        queue.add {
            fixed = false
            progress.hold = ZERO_MS
            paidHoldMs = plan.fixedMs
            waitMs = pacing.scale(plan.skippableMs, rhythm)
        }
    }

    fun enqueueItem(
        event: Emit.ItemAdded,
        reply: ProofReply?,
    ) {
        val (ctx, item) = event
        expect(ctx, item)
        if (ctx != OpContext.InScene || item is Item.SceneHeader) queue.add { readScene() }
        if (ctx != OpContext.InScene) queue.add { if (current.scene != null) current = current.copy(scene = null) }
        queue.add { meet(event.pc) }
        // A saved preview has already paid the hold, gap and typing time. It still counts against the hold budget.
        val hold = event.pc?.let { holds.before(pack, it) }
        if (restoredDraft != item.seq && current.notices.none { it.seq == item.seq && it.context == ctx }) {
            enqueueCall(event)
            hold?.let(::enqueueHold)
            enqueueArrival(event, reply)
        }
        if (ctx == OpContext.InScene) queue.add { sceneNext = true }
        // Check the focus at delivery. The reader may have moved during the gap.
        queue.add {
            sceneNext = false
            typingMs = ZERO_MS
            paidHoldMs = ZERO_MS
            attend(event)
        }
        enqueueDraft(ctx, item)
        enqueueSceneBeats(ctx, item)
        enqueueThreadBeats(ctx, item)
        queue.add { revealItem(event, reply) }
        enqueueHangUp()
    }

    private fun revealItem(
        event: Emit.ItemAdded,
        reply: ProofReply?,
    ) {
        val (ctx, item) = event
        check(item.seq == current.revealed.inc())
        dots.reveal(ctx, item)
        receipts.reveal(ctx, item, paceNow())
        presence.reveal(ctx, item, paceNow())
        calls.reveal(ctx, item, rhythm) { event.pc }
        owe(ctx, item)
        current =
            current.copy(
                revealed = item.seq,
                typing = dots.active,
                presence = presence.states,
                receipts = receipts.states,
                call = calls.state,
                callScript = calls.script,
                callPiece = calls.piece,
                scene = current.scene?.completeBeats(),
                threadBeats = null,
                readUntilMs = if (ctx == current.focus) readUntil(ctx) else current.readUntilMs,
            )
        previous = item
        passMoment(event)
        if (ctx == OpContext.InScene) unreadMs = readingAfter(item)
        restoredDraft = null
        watching = null
        target = null
        publishItem(event, reply)
        skipping = false
    }

    fun clockWaitDeadline(): Long? = waitMs.takeIf { it > ZERO_MS }?.let { clock.monotonicMs() + it }

    fun capture(): DirectorSnapshot {
        val remaining = (waitMs - sinceWake()).coerceAtLeast(ZERO_MS)
        // A scene's skippable reading time can follow a completed, mandatory lock hold.
        val spent = if (readingScene) progress.hold else (progress.hold - remaining).coerceAtLeast(ZERO_MS)
        // Instant can be reversed while paused. Only Fast changes the saved duration of a completed hold.
        val paid = if (rhythm == Pace.FAST) pacing.scale(paidHoldMs, Pace.FAST) else paidHoldMs
        // A restored recap can be saved again before fixedWait consumes the offset.
        val screen = current.snapshot(maxOf(progress.offset, spent, paid), progress.completed)
        return screen.copy(clocks = clocks.snapshot(sinceWake()))
    }

    fun cancelWait() {
        interrupt()
        waitMs = ZERO_MS
    }

    fun interrupt() {
        val job = timer ?: return
        job.cancel()
        elapse(sinceWake())
    }

    private fun sinceWake(): Long =
        if (timer == null) ZERO_MS else (clock.monotonicMs() - started).coerceAtLeast(ZERO_MS)

    /** An answer in the millisecond in which its time runs out is too late, whichever of the two comes first. */
    fun timedOut(interaction: Int): Boolean = clocks.spentAt(sinceWake()) == interaction

    private fun elapse(duration: Long) {
        // A late wake-up may not give a story wait more than it asked for, but the player's time has passed.
        clocks.elapse(sinceWake())
        timer = null
        if (current.mode == DirectorMode.WAITING_FOCUS) {
            elapseNudge(duration)
        } else if (!unseenScene) {
            waitMs = (waitMs - duration).coerceAtLeast(ZERO_MS)
        }
        receipts.elapse(duration)
        presence.elapse(duration)
        current =
            current.copy(
                receipts = receipts.states,
                presence = presence.states,
                silence = current.silence?.copy(remainingMs = waitMs),
            )
        endClocks()
        endReading()
    }

    private fun drain() {
        waitMs = fitted(waitMs)
        while (queue.isNotEmpty() && waitMs == ZERO_MS) {
            if (midLock || unseenScene) break
            if (current.mode == DirectorMode.ENDED || current.mode == DirectorMode.WAITING_FOCUS) break
            rewait = null
            queue.removeFirst().invoke(this)
            waitMs = if (skipping && !fixed) ZERO_MS else fitted(waitMs)
        }
    }

    fun pump(
        scope: CoroutineScope,
        mailbox: Channel<Playback.() -> Unit>,
    ) {
        if (timer != null || current.mode == DirectorMode.PAUSED) return
        val gated = awaitingGate()
        if ((waitingForRecap || clocks.stands) && !gated) return
        if (!gated) drain()
        skipping = false
        runClocks(live = !gated)
        val people = minOf(receipts.nextDelayMs ?: Long.MAX_VALUE, presence.nextDelayMs, readingLeft())
        val duration = minOf(nextWait(), people, clocks.nextDelayMs)
        if (duration == Long.MAX_VALUE) return
        started = clock.monotonicMs()
        timer =
            scope.launch {
                val wake = coroutineContext[Job]
                sleeper.sleep(duration)
                mailbox.trySend { if (wake === timer) elapse(duration) }
            }
    }
}
