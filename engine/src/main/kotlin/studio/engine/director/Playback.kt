package studio.engine.director

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import studio.engine.vm.Block
import studio.engine.vm.Emit
import studio.engine.vm.Step
import studio.engine.world.Ctx
import studio.engine.world.Item
import studio.engine.world.storyTime
import studio.kernel.WallClock
import studio.script.model.ContactKind
import studio.script.model.PacingProfile
import studio.script.model.ThreadKind
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.OpContext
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
    private val expire: (Int) -> Unit = {},
) {
    val output = MutableStateFlow(initial)
    var current: DirectorState
        get() = output.value
        set(value) {
            output.value = value
        }

    private val archives: Set<Ctx> =
        title.cast.threads
            .filter { it.kind == ThreadKind.ARCHIVE }
            .mapTo(mutableSetOf()) { OpContext.InThread(it.id) }
    private val player =
        title.cast.contacts
            .first { it.kind == ContactKind.ME }
            .id
    val pacing = PacingMath(profile, title.cast)
    val holds = Holds(pacing)
    var fixed = false
    var readingScene = false
    var unreadMs = ZERO_MS
    var skipping = false
    var paused: Interruption? = null
    var waitingForRecap = false
    var restoredDraft: Int? = null
    var typingMs = ZERO_MS
    var midLock = false
    val cueBus = CueBus()
    var lastContext: Ctx? = null
    val composer = ComposerTrack()
    val receipts = ReceiptTrack(title.cast, pacing, initial.receipts)
    val presence = PresenceTrack(title.cast, pacing, title.manifest.phone.onlineLingerMs)
    val dots = TypingTrack(title.cast, pacing)
    val calls = CallTrack(title.cast, pack, pacing)
    val clocks = ClockTrack()
    var target: Ctx? = null
    var watching: Emit.ItemAdded? = null
    var nudgeIn: Long? = null
    val queue = ArrayDeque<Playback.() -> Unit>()
    var previous: Item? = null

    // Keep the authored duration separate from the running pause, gap or typing timer.
    private var paidHoldMs = ZERO_MS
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
        keepClock(step)
        resetComposer()
        holds.reset()
        unreadMs = ZERO_MS
        scheduleEmits(step)
        enqueueInput(step)
        queue.add { current = current.copy(mode = DirectorMode.IDLE) }
    }

    fun enqueueSilence(
        ctx: Ctx,
        minutes: Int,
    ) {
        queue.add {
            waitMs = holds.silence(minutes, current.pace)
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
            waitMs = pacing.scale(plan.skippableMs, current.pace)
        }
    }

    fun enqueueItem(
        event: Emit.ItemAdded,
        reply: ProofReply?,
    ) {
        val (ctx, item) = event
        if (ctx != OpContext.InScene || item is Item.SceneHeader) queue.add { readScene() }
        if (ctx != OpContext.InScene) queue.add { if (current.scene != null) current = current.copy(scene = null) }
        // A saved preview has already paid the hold, gap and typing time. It still counts against the hold budget.
        val hold = event.pc?.let { holds.before(pack, it) }
        if (restoredDraft != item.seq && current.notices.none { it.seq == item.seq && it.context == ctx }) {
            hold?.let(::enqueueHold)
            enqueueDelay(ctx, item, reply)
        }
        // Check the focus at delivery. The reader may have moved during the gap.
        queue.add {
            typingMs = ZERO_MS
            paidHoldMs = ZERO_MS
            attend(event)
        }
        enqueueDraft(ctx, item)
        enqueueSceneBeats(ctx, item)
        enqueueThreadBeats(ctx, item)
        queue.add { revealItem(event, reply) }
    }

    private fun enqueueDelay(
        ctx: Ctx,
        item: Item,
        reply: ProofReply?,
    ) {
        queue.add {
            waitMs =
                if (item is Item.Bubble && item.from == player) {
                    ZERO_MS
                } else {
                    val ordinary = pacing.gapBefore(item, previous, current.pace)
                    reply?.delay(ordinary, current.pace, pacing) ?: ordinary
                }
            val timed = item.storyTime != null && ctx !in archives
            waitMs = waitMs.coerceAtLeast(pacing.scale(unreadMs, current.pace))
            current =
                current.copy(
                    mode = DirectorMode.REVEALING,
                    clockWaitUntilMs = if (timed) clockWaitDeadline() else null,
                )
        }
        queue.add {
            waitMs = pacing.scale(dots.begin(ctx, item), current.pace, typing = true)
            typingMs = waitMs
            dots.active[ctx]?.let { receipts.typing(ctx, it.contact) }
            current = current.copy(typing = dots.active, receipts = receipts.states, clockWaitUntilMs = null)
        }
    }

    private fun revealItem(
        event: Emit.ItemAdded,
        reply: ProofReply?,
    ) {
        val (ctx, item) = event
        check(item.seq == current.revealed.inc())
        dots.reveal(ctx, item)
        receipts.reveal(ctx, item, current.pace)
        presence.reveal(ctx, item, current.pace)
        calls.reveal(ctx, item, current.pace) { event.pc }
        current =
            current.copy(
                revealed = item.seq,
                typing = dots.active,
                presence = presence.states,
                receipts = receipts.states,
                call = calls.state,
                callScript = calls.script,
                scene = current.scene?.completeBeats(),
                threadBeats = null,
            )
        previous = item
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
        val paid = if (current.pace == Pace.FAST) pacing.scale(paidHoldMs, Pace.FAST) else paidHoldMs
        // A restored recap can be saved again before fixedWait consumes the offset.
        return current.snapshot(maxOf(progress.offset, spent, paid), progress.completed)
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
        clocks.expired()?.let(expire)
        timer = null
        if (current.mode == DirectorMode.WAITING_FOCUS) {
            elapseNudge(duration)
        } else {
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
    }

    private fun drain() {
        while (queue.isNotEmpty() && waitMs == ZERO_MS) {
            if (midLock || current.mode == DirectorMode.ENDED || current.mode == DirectorMode.WAITING_FOCUS) break
            queue.removeFirst().invoke(this)
            if (skipping && !fixed) waitMs = ZERO_MS
        }
    }

    fun pump(
        scope: CoroutineScope,
        mailbox: Channel<Playback.() -> Unit>,
    ) {
        if (timer != null || current.mode == DirectorMode.PAUSED) return
        val gated = awaitingGate()
        if (waitingForRecap && !gated) return
        if (!gated) drain()
        skipping = false
        runClocks(live = !gated)
        val people = minOf(receipts.nextDelayMs ?: Long.MAX_VALUE, presence.nextDelayMs)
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
