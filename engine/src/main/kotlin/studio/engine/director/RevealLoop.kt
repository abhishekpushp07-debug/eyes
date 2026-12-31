package studio.engine.director

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import studio.engine.vm.Step
import studio.engine.world.Ctx
import studio.engine.world.World
import studio.kernel.ThreadId
import studio.kernel.WallClock
import studio.script.model.PacingProfile
import studio.script.model.ir.EpisodePack
import studio.script.model.pack.TitlePack

internal const val ZERO_MS = 0L

/** A single mailbox owns the queue. A timer posts one wake-up and cannot drain later items. */
@OptIn(ExperimentalVersionOverloading::class)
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
    /** The time of this question is over. Called once, from the loop. */
    @IntroducedAt("1.1")
    expire: (Int) -> Unit = {},
    /** The operations of this episode that he has lived on an earlier road. They go by. */
    @IntroducedAt("1.2")
    lived: Set<Int> = emptySet(),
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
            expire,
            lived,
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

    override fun onStep(step: Step): Unit = onStep(step, null)

    /**
     * Whoever goes on playing has left the recap, also where no page of it was shown. Read marks belong to the session: the
     * director only asks whether what waited on a phone was read.
     */
    internal fun onStep(
        step: Step,
        read: Map<ThreadId, Int>?,
    ) {
        mailbox.trySend {
            read?.let { this.read = it }
            // A line that sends itself plays nothing.
            if (!composer.alone) leaveRecap()
            composer.alone = false
            enqueue(step)
        }
    }

    internal fun beginStep(
        step: Step,
        read: Map<ThreadId, Int>,
        recap: Boolean,
        attendedDraft: Int?,
    ) {
        mailbox.trySend {
            waitingForRecap = recap
            restoredDraft = attendedDraft
            this.read = read
            enqueue(step)
        }
    }

    internal fun dismissRecap() {
        mailbox.trySend {
            waitingForRecap = false
            leaveRecap()
        }
    }

    override fun focus(ctx: Ctx?) {
        mailbox.trySend {
            if (current.locked && !overTheLock(ctx)) return@trySend
            // Android can resume the visible route before the queued session wake-up.
            val pause = paused
            if (pause == null) changeFocus(ctx) else paused = pause.copy(focus = ctx)
        }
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

    /** Snapshot the draft and its row under the same lock as the disclosed prefix. */
    internal inline fun <T> checkpoint(build: (DirectorSnapshot, Boolean, Int?) -> T): T =
        synchronized(playback) {
            build(playback.capture(), playback.current.mode == DirectorMode.PAUSED, playback.dismissedDraft())
        }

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

    internal fun covered(on: Boolean) {
        mailbox.trySend { cover(on) }
    }

    internal fun readOn(slowly: Boolean) {
        mailbox.trySend { this.readOn(slowly) }
    }

    internal fun setTimePolicy(policy: TimePolicy) {
        mailbox.trySend { changeTimePolicy(policy) }
    }

    /** Asked under the loop's own lock, so that no race between a thumb and a timer can end the other way. */
    internal fun timedOut(interaction: Int): Boolean = synchronized(playback) { playback.timedOut(interaction) }

    /** The timeout led nowhere. The question stays, and from now on it waits. */
    internal fun forgetClock() {
        mailbox.trySend {
            interrupt()
            clocks.keep(null)
        }
    }

    override fun setPace(pace: Pace) {
        mailbox.trySend { changePace(pace) }
    }

    override fun hurry() {
        mailbox.trySend {
            leaveRecap()
            skipOne()
        }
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
