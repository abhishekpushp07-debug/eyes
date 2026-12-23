package studio.engine.director

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import studio.engine.vm.Emit
import studio.engine.vm.Step
import studio.engine.world.Ctx
import studio.engine.world.Item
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
) : Director,
    AutoCloseable {
    private val mailbox = Channel<Playback.() -> Unit>(Channel.UNLIMITED)
    private val playback =
        Playback(title, pack, clock, sleeper, DirectorState(locked = locked), autoSend, send, profile)
    override val state: StateFlow<DirectorState> = playback.output.asStateFlow()
    private val reader =
        scope.launch {
            for (command in mailbox) {
                playback.command()
                playback.pump(this, mailbox)
            }
        }

    override fun onStep(step: Step) {
        mailbox.trySend { enqueue(step) }
    }

    override fun focus(ctx: Ctx?) {
        mailbox.trySend { current = current.copy(focus = ctx) }
    }

    public fun unlock(notice: Notice? = null) {
        mailbox.trySend { current = current.copy(locked = false, focus = notice?.context) }
    }

    override fun setPace(pace: Pace) {
        mailbox.trySend { current = current.copy(pace = pace) }
    }

    override fun hurry() {
        mailbox.trySend { cancelWait() }
    }

    override fun pause() {
        mailbox.trySend { current = current.copy(mode = DirectorMode.PAUSED) }
    }

    override fun resume() {
        mailbox.trySend { current = current.copy(mode = DirectorMode.IDLE) }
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
    val autoSend: Boolean,
    val send: () -> Unit,
    val profile: PacingProfile,
) {
    val output = MutableStateFlow(initial)
    var current: DirectorState
        get() = output.value
        set(value) {
            output.value = value
        }

    val pacing = PacingMath(profile, title.cast)
    val queue = ArrayDeque<Playback.() -> Unit>()
    private var previous: Item? = null
    private var timer: Job? = null
    private var waitMs = ZERO_MS

    fun enqueue(step: Step) {
        step.emits.filterIsInstance<Emit.ItemAdded>().forEach { enqueueItem(it) }
        queue.add { current = current.copy(mode = DirectorMode.IDLE) }
    }

    private fun enqueueItem(event: Emit.ItemAdded) {
        val (ctx, item) = event
        queue.add {
            current = current.copy(mode = DirectorMode.REVEALING)
            waitMs = pacing.gapBefore(item, previous, current.pace)
        }
        queue.add {
            if (item is Item.Bubble) {
                waitMs = pacing.typingFor(item, current.pace)
                if (waitMs >
                    ZERO_MS
                ) {
                    current = current.copy(typing = current.typing.putting(ctx, Typing(ctx, item.from)))
                }
            }
        }
        queue.add {
            check(item.seq == current.revealed.inc())
            current = current.copy(revealed = item.seq, typing = current.typing.removing(ctx))
            previous = item
        }
    }

    fun cancelWait() {
        timer?.cancel()
        timer = null
        waitMs = ZERO_MS
    }

    fun pump(
        scope: CoroutineScope,
        mailbox: Channel<Playback.() -> Unit>,
    ) {
        if (timer != null || current.mode == DirectorMode.PAUSED) return
        while (queue.isNotEmpty() && waitMs == ZERO_MS) queue.removeFirst().invoke(this)
        if (waitMs > ZERO_MS) {
            val duration = waitMs
            timer =
                scope.launch {
                    val wake = coroutineContext[Job]
                    sleeper.sleep(duration)
                    mailbox.trySend { if (wake === timer) cancelWait() }
                }
        }
    }
}
