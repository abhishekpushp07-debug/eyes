package studio.engine.director

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import studio.engine.vm.Block
import studio.engine.vm.Emit
import studio.engine.vm.Step
import studio.engine.world.Ctx
import studio.engine.world.Item
import studio.engine.world.World
import studio.kernel.WallClock
import studio.script.model.PacingProfile
import studio.script.model.ir.EpisodePack
import studio.script.model.pack.TitlePack

internal const val ZERO_MS = 0L

/** A single mailbox owns the queue. A timer posts one wake-up and cannot drain later items. */
@Suppress("LongParameterList")
public class RevealLoop(
    scope: CoroutineScope,
    title: TitlePack,
    pack: EpisodePack,
    clock: WallClock,
    sleeper: Sleeper = ClockSleeper(clock),
    locked: Boolean = true,
    autoSend: Boolean = false,
    send: () -> Unit = {},
    profile: PacingProfile = title.manifest.pacing,
    gate: Gate? = null,
    restored: DirectorSnapshot? = null,
) : Director,
    AutoCloseable {
    private val mailbox = Channel<Playback.() -> Unit>(Channel.UNLIMITED)
    private val playback =
        Playback(
            title,
            pack,
            clock,
            sleeper,
            restored?.restore() ?: DirectorState(locked = locked, gate = gate),
            autoSend,
            send,
            profile,
            Progress(restored),
        )
    override val state: StateFlow<DirectorState> = playback.output.asStateFlow()
    public val cues: Flow<Cue> = playback.cueBus.events
    private val reader =
        scope.launch {
            for (command in mailbox) {
                synchronized(playback) {
                    playback.command()
                    playback.pump(this, mailbox)
                }
            }
        }

    override fun onStep(step: Step) {
        mailbox.trySend { enqueue(step) }
    }

    override fun focus(ctx: Ctx?) {
        mailbox.trySend { if (!current.locked && paused == null) changeFocus(ctx) }
    }

    public fun unlock(notice: Notice? = null) {
        mailbox.trySend {
            if (current.ending != null || paused != null) return@trySend
            midLock = false
            current = current.copy(locked = false, lockText = null)
            changeFocus(notice?.context)
        }
    }

    internal suspend fun sync() {
        val barrier = CompletableDeferred<Unit>(reader)
        mailbox.send { barrier.complete(Unit) }
        barrier.await()
    }

    public fun snapshot(): DirectorSnapshot = synchronized(playback) { playback.capture() }

    public fun clearGate() {
        mailbox.trySend {
            if (current.gate != null) {
                cancelWait()
                current = current.copy(gate = null)
            }
        }
    }

    /** Check in this mailbox too. A timer can finish typing between a UI tap and delivery. */
    internal suspend fun tapMounted(expected: DirectorState): Boolean {
        val result = CompletableDeferred<Boolean>(reader)
        mailbox.send { result.complete(tapIfCurrent(expected)) }
        return result.await()
    }

    public fun tapSend() {
        mailbox.trySend { this.tapSend() }
    }

    internal fun restoreSend(before: World) {
        mailbox.trySend { restoreComposer(before) }
    }

    internal fun setAutoSend(enabled: Boolean) {
        mailbox.trySend { changeAutoSend(enabled) }
    }

    override fun setPace(pace: Pace) {
        mailbox.trySend { changePace(pace) }
    }

    override fun hurry() {
        mailbox.trySend { skipOne() }
    }

    override fun pause() {
        mailbox.trySend { freeze() }
    }

    override fun resume() {
        mailbox.trySend { thaw() }
    }

    override fun close() {
        mailbox.close()
        reader.cancel()
    }
}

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
) {
    val output = MutableStateFlow(initial)
    var current: DirectorState
        get() = output.value
        set(value) {
            output.value = value
        }

    val pacing = PacingMath(profile, title.cast)
    val holds = Holds(pacing)
    var fixed = false
    var skipping = false
    var paused: Interruption? = null
    var typingMs = ZERO_MS
    var midLock = false
    val cueBus = CueBus()
    var lastContext: Ctx? = null
    val composer = ComposerTrack()
    val receipts = ReceiptTrack(title.cast, pacing, initial.receipts)
    val dots = TypingTrack(title.cast, pacing)
    var target: Ctx? = null
    var watching: Emit.ItemAdded? = null
    var nudgeIn: Long? = null
    val queue = ArrayDeque<Playback.() -> Unit>()
    var previous: Item? = null
    private var timer: Job? = null
    private var started = ZERO_MS
    var waitMs = ZERO_MS

    fun enqueue(step: Step) {
        interrupt()
        resetComposer()
        holds.reset()
        scheduleEmits(step)
        if (step.block == Block.NeedsSend) enqueueComposer(step)
        queue.add { current = current.copy(mode = DirectorMode.IDLE) }
    }

    fun enqueueSilence(
        ctx: Ctx,
        minutes: Int,
    ) {
        queue.add {
            waitMs = holds.silence(minutes, current.pace)
            current = current.copy(mode = DirectorMode.HOLDING, silence = Silence(ctx, waitMs))
        }
        queue.add { current = current.copy(silence = null) }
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
            waitMs = pacing.scale(plan.skippableMs, current.pace)
        }
    }

    fun enqueueItem(
        event: Emit.ItemAdded,
        reply: ProofReply?,
    ) {
        val (ctx, item) = event
        enqueueSceneExit(ctx, item)
        queue.add { attend(event) }
        event.pc?.let { pc -> enqueueHold(holds.before(pack, pc)) }
        queue.add {
            current = current.copy(mode = DirectorMode.REVEALING)
            val ordinary = pacing.gapBefore(item, previous, current.pace)
            waitMs = reply?.delay(ordinary, current.pace, pacing) ?: ordinary
        }
        enqueueDraft(ctx, item)
        queue.add {
            waitMs = pacing.scale(dots.begin(ctx, item), current.pace, typing = true)
            typingMs = waitMs
            dots.active[ctx]?.let { receipts.typing(ctx, it.contact) }
            current = current.copy(typing = dots.active, receipts = receipts.states)
        }
        enqueueSceneBeats(ctx, item)
        queue.add {
            check(item.seq == current.revealed.inc())
            typingMs = ZERO_MS
            dots.reveal(ctx, item)
            receipts.reveal(ctx, item, current.pace)
            current =
                current.copy(
                    revealed = item.seq,
                    typing = dots.active,
                    receipts = receipts.states,
                    scene = current.scene?.completeBeats(),
                )
            previous = item
            watching = null
            target = null
            publishItem(event, reply)
            skipping = false
        }
    }

    fun capture(): DirectorSnapshot {
        val elapsed = if (timer == null) ZERO_MS else clock.monotonicMs() - started
        val remaining = (waitMs - elapsed).coerceAtLeast(ZERO_MS)
        val spent = (progress.hold - remaining).coerceAtLeast(ZERO_MS)
        return current.snapshot(spent, progress.completed)
    }

    fun cancelWait() {
        interrupt()
        waitMs = ZERO_MS
    }

    fun interrupt() {
        val job = timer ?: return
        job.cancel()
        elapse((clock.monotonicMs() - started).coerceAtLeast(ZERO_MS))
    }

    private fun elapse(duration: Long) {
        timer = null
        if (current.mode == DirectorMode.WAITING_FOCUS) {
            elapseNudge(duration)
        } else {
            waitMs = (waitMs - duration).coerceAtLeast(ZERO_MS)
        }
        receipts.elapse(duration)
        current = current.copy(receipts = receipts.states, silence = current.silence?.copy(remainingMs = waitMs))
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
        if (!awaitingGate()) drain()
        skipping = false
        val delay = nextWait()
        val duration = minOf(delay, receipts.nextDelayMs ?: Long.MAX_VALUE)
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
