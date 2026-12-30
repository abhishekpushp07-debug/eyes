package studio.ui.phone.plugin

import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import studio.engine.director.DirectorMode
import studio.engine.query.argumentFiles
import studio.engine.query.argumentMessage
import studio.engine.query.argumentView
import studio.engine.query.roaming
import studio.engine.session.SessionState
import studio.engine.session.SessionStatus
import studio.engine.session.TitleSession
import studio.kernel.ThreadId
import studio.script.model.ir.Target

/** A row can offer an attachment. It cannot submit the board or inspect the expected result. */
@Stable
public interface ArgumentOffers {
    public fun offer(target: Target): (() -> Boolean)?

    public fun message(
        thread: ThreadId,
        seq: Int,
    ): (() -> Boolean)? = null

    public fun find(
        frame: SessionState,
        attach: (Target) -> Boolean,
    ): AutoCloseable? = null
}

public val LocalArgumentLinks: ProvidableCompositionLocal<ArgumentOffers?> = staticCompositionLocalOf { null }

/**
 * One pending slot for the mounted board. A retained action cannot satisfy its successor. A line that he saves on his
 * way, or a file that comes a moment later, makes another picture of the same question, and the slot goes on waiting.
 */
@Stable
public class ArgumentLinks internal constructor(
    private val session: TitleSession,
    private val pin: (Boolean) -> Unit,
    private val pinned: () -> Boolean,
) : ArgumentOffers {
    private class Request(
        val frame: SessionState,
        val allowed: Set<Target>,
        val attach: (Target) -> Boolean,
    )

    private var pending by mutableStateOf<Request?>(null)

    override fun find(
        frame: SessionState,
        attach: (Target) -> Boolean,
    ): AutoCloseable? {
        val prompt = frame.roaming ?: return null
        if (frame !== session.state.value) return null
        val view = session.argumentView(frame, prompt) ?: return null
        val allowed = view.evidence.mapTo(mutableSetOf()) { it.first }
        for (entry in session.argumentFiles(frame)) {
            allowed.add(Target.File(entry.file.id))
            entry.passages.mapTo(allowed) { it.first }
        }
        val request = Request(frame, allowed, attach)
        pending = request
        pin(true)
        if (!pinned()) {
            pending = null
            return null
        }
        return AutoCloseable { if (pending === request) pending = null }
    }

    override fun offer(target: Target): (() -> Boolean)? {
        val request = pending ?: return null
        if (target !in request.allowed || !current(request)) return null
        return {
            if (pending === request && current(request) && request.attach(target)) resume() else false
        }
    }

    override fun message(
        thread: ThreadId,
        seq: Int,
    ): (() -> Boolean)? {
        val request = pending ?: return null
        if (!current(request)) return null
        return session.argumentMessage(session.state.value, thread, seq)?.let(::offer)
    }

    /** Return to the board's local picker. The player can discard the request there. */
    public fun resume(): Boolean {
        if (pending == null || !pinned()) return false
        pending = null
        pin(false)
        return true
    }

    private fun current(request: Request): Boolean {
        val frame = session.state.value
        val screen = frame.director
        return pinned() && frame.playback == request.frame.playback &&
            frame.interaction == request.frame.interaction && frame.status == SessionStatus.PLAYING &&
            !screen.locked && screen.gate == null && screen.mode == DirectorMode.IDLE
    }
}
