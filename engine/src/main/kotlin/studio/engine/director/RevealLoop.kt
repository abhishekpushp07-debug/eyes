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

    /** Read marks belong to the session. The director only asks whether what waited on a phone was read. */
    internal fun onStep(
        step: Step,
        read: Map<ThreadId, Int>,
    ) {
        mailbox.trySend {
            this.read = read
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
        mailbox.trySend { waitingForRecap = false }
    }

    override fun focus(ctx: Ctx?) {
        mailbox.trySend {
            if (current.locked) return@trySend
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
