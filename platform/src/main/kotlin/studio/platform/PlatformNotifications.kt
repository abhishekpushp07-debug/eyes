package studio.platform

import kotlinx.coroutines.flow.takeWhile
import studio.engine.director.DirectorState
import studio.engine.session.SessionStatus
import studio.engine.session.TitleSession
import studio.kernel.TitleId
import studio.kernel.WallClock

/** Title-scoped platform binding. The production graph intentionally supplies the inert port. */
public class PlatformNotifications internal constructor(
    private val notifier: SystemNotifier,
) {
    public constructor() : this(NoOpSystemNotifier())

    /** Collect once for the session lifetime. The caller supplies a localized, neutral fallback. */
    public suspend fun bind(
        title: TitleId,
        session: TitleSession,
        clock: WallClock,
        neutralReminder: String,
    ) {
        val binding = GateReminder(title, notifier, neutralReminder)
        try {
            session.state.takeWhile { it.status != SessionStatus.CLOSED }.collect {
                if (it.director.gate == null) binding.close() else binding.update(it.director, clock.epochMs())
            }
        } finally {
            binding.close()
        }
    }
}

internal class GateReminder(
    private val title: TitleId,
    private val notifier: SystemNotifier,
    private val neutral: String,
) : AutoCloseable {
    private var scheduled: Long? = null

    fun update(
        state: DirectorState,
        now: Long,
    ) {
        val next = state.gate?.untilEpochMs?.takeIf { it > now }
        if (scheduled == next) return
        close()
        if (next == null) return
        // Gate.reason is never display copy. A lock line is eligible only while it is already on screen.
        val line = state.lockText?.takeIf { state.locked && it.isNotBlank() } ?: neutral
        if (line.isBlank()) return
        notifier.schedule(title, next, line)
        scheduled = next
    }

    override fun close() {
        if (scheduled == null) return
        notifier.cancel(title)
        scheduled = null
    }
}
