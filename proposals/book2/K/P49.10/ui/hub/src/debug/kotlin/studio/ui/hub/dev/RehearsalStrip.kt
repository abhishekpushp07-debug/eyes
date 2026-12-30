package studio.ui.hub.dev

import java.io.IOException

/** Serialized debug overlay. Select by live occurrence identity before reading any frame or map. */
public class RehearsalStrip<P : Any>(
    private val selected: () -> P?,
    private val frame: (P) -> Frame?,
    private val lookup: (P, Int) -> Int?,
    private val hurryWait: (P) -> Boolean,
    private val send: (P, Request) -> Boolean,
) {
    /** One entry per ordered row, including nulls for rows with no originating instruction. */
    public class Frame(
        public val version: Int,
        public val contentHash: String,
        public val lastReloadMs: Long?,
        shown: Int,
        instructions: List<Int?>,
    ) {
        internal val instruction = if (shown in 1..instructions.size) instructions[shown - 1] else null
    }

    public class Panel internal constructor(frame: Frame, public val line: Int?) {
        public val version: Int = frame.version
        public val contentHash: String = frame.contentHash
        public val lastReloadMs: Long? = frame.lastReloadMs
    }

    public sealed interface Request {
        public data class Jump(public val line: Int) : Request
        public data object Reload : Request
        public data object Restart : Request
        public data class Tier(public val name: String) : Request
        public data class Language(public val tag: String) : Request
        public data class Window(public val widthDp: Int, public val heightDp: Int) : Request
        public data class Inspect(public val enabled: Boolean) : Request
    }

    private var visible: Panel? = null
    private var pin: P? = null

    // Observe a change even when the read throws, before the host can restore its previous selection.
    private inline fun <T> read(block: () -> T): T = try {
        block()
    } catch (failure: Throwable) {
        try {
            selected().let { Unit }
        } catch (other: Throwable) {
            if (failure is IOException && other !is IOException) {
                other.addSuppressed(failure)
                throw other
            }
            if (other !== failure) failure.addSuppressed(other)
        }
        throw failure
    }

    /** Render no overlay or touch target on null. Each call retires the previous panel. */
    public fun panel(open: Boolean, golden: Boolean): Panel? {
        visible = null
        pin = null
        if (!open || golden) return null
        val current = selected() ?: return null
        val view = read { frame(current) }
        if (selected() !== current || view == null || view.contentHash.isBlank()) return null
        val instruction = view.instruction
        val line = if (instruction == null || instruction < 0) null else read { lookup(current, instruction) }
        if (selected() !== current) return null
        pin = current
        return Panel(view, line?.takeIf { it > 0 }).also { visible = it }
    }

    private fun active(panel: Panel): P? {
        if (visible !== panel) return null
        val current = pin ?: return null
        pin = null
        if (selected() !== current) return null
        pin = current
        return current
    }

    /** Only the director decides whether its current wait can finish early. */
    public fun hurry(panel: Panel): Boolean = active(panel)?.let(hurryWait) ?: false

    /** The host checks episode bounds, supported options and effective resource limits. */
    public fun request(panel: Panel, action: Request): Boolean {
        val current = active(panel) ?: return false
        val valid = when (action) {
            is Request.Jump -> action.line > 0
            is Request.Language -> action.tag.isNotBlank()
            is Request.Tier -> action.name.isNotBlank()
            is Request.Window -> action.widthDp > 0 && action.heightDp > 0
            Request.Reload, Request.Restart, is Request.Inspect -> true
        }
        return valid && send(current, action)
    }
}
