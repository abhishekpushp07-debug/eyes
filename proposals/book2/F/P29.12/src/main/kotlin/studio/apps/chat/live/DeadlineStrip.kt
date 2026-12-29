package studio.apps.chat.live

import studio.engine.query.OptionView
import studio.kernel.StoryInstant

internal typealias DeadlineConfirmation = (accepted: Boolean, body: String?, ownerClosed: Boolean) -> Unit

/** One per serial playback host. Navigation changes the visible route, never ownership. */
internal class DeadlineSlot {
    private var occurrence = 0L
    private var interaction = 0
    private var current: DeadlineStrip? = null
    private var route: Route? = null
    @Volatile
    private var surface: Surface? = null

    /** Called only on authoritative owner change, including a restore of the same visit. */
    fun replace(
        occurrence: Long,
        interaction: Int,
        totalMs: Long,
        remainingMs: Long,
        closesAt: StoryInstant?,
    ): DeadlineStrip {
        val next = DeadlineStrip(totalMs, remainingMs, closesAt) {
            route = null
            surface = null
            current = null
        }
        current?.retire()
        this.occurrence = occurrence
        this.interaction = interaction
        current = next
        return next
    }

    /** A hidden question supplies null even if the wait is still active. */
    fun visible(occurrence: Long, interaction: Int?): DeadlineStrip? =
        if (occurrence == this.occurrence && interaction == this.interaction) current else null

    /** Both the header and travelling bar may announce progress while mounted. */
    fun isPresented(expected: DeadlineStrip): Boolean = current === expected && surface != null

    /** Capture on authoritative navigation, before queuing any view work for this route. */
    fun route(expected: DeadlineStrip): Route? {
        if (current !== expected) return null
        surface = null
        return Route().also { route = it }
    }

    inner class Route {
        /** Only the newest route may publish, once. Hidden or mismatched questions stay hidden. */
        fun present(occurrence: Long, interaction: Int?, site: DeadlineStrip.Site): Surface? {
            if (route !== this || surface != null) return null
            val strip = visible(occurrence, interaction)
            if (strip == null) {
                dispose()
                return null
            }
            return Surface(strip, site).also { surface = it }
        }

        fun dispose() {
            if (route !== this) return
            route = null
            surface = null
        }
    }

    inner class Surface(private val strip: DeadlineStrip, private val site: DeadlineStrip.Site) {
        /** A synchronous announcement can replace either surface before publication returns. */
        fun isMounted(expected: DeadlineStrip): Boolean = surface === this && strip === expected && strip.live

        /** Only the question's own header may expose reply actions. */
        fun isCurrent(expected: DeadlineStrip): Boolean =
            isMounted(expected) && site == DeadlineStrip.Site.HEADER

        /** Recheck the captured tray at dispatch. Only the director can accept a pick or expire it. */
        fun reply(
            expected: DeadlineStrip,
            capturedRun: Any?,
            option: OptionView,
            submit: (Any, Int) -> Boolean,
        ): Boolean {
            if (!isCurrent(expected) || capturedRun == null || !strip.running(capturedRun)) return false
            if (option.tried || option.index < 0) return false
            return submit(capturedRun, option.index)
        }

        /** A boundary pick can lose to a committed timeout. Only a visible winner gets a reply flight. */
        fun acknowledge(
            expected: DeadlineStrip,
            choiceAccepted: Boolean,
            ownerClosed: Boolean,
            exit: () -> Unit,
        ): Boolean {
            if (strip !== expected || !ownerClosed) return false
            val reveal = choiceAccepted && isCurrent(expected)
            close(expected, exit)
            return reveal
        }

        val titleLabel: String?
            get() = if (isCurrent(strip)) strip.titleLabel else null

        fun draw(
            reduceMotion: Boolean,
            nowMs: () -> Long,
            hairline: (site: DeadlineStrip.Site, fraction: Float, alert: Boolean) -> Unit,
        ) {
            if (surface !== this) return
            strip.draw(site == DeadlineStrip.Site.HEADER, reduceMotion, nowMs) { at, fraction, alert ->
                // A synchronous clock read may navigate, lock or dispose the host.
                if (surface === this) hairline(at, fraction, alert)
            }
        }

        fun dispose() {
            if (surface === this) route?.dispose()
        }
    }

    /** Bind once to the displayed frame. The mailbox samples the owner and reports both facts together. */
    inner class Replies(
        private val source: DeadlineStrip,
        private val header: Surface,
        private val run: Any?,
        private val exit: () -> Unit,
        private val post: (Any, Int, () -> Boolean, DeadlineConfirmation) -> Boolean,
    ) {
        /** A captured surface may have moved or restarted before its host accepts it. */
        fun mounted(): Boolean = header.isMounted(source) && source.matchesRun(run)

        fun dispose() = header.dispose()

        fun submit(
            prompt: Int,
            option: OptionView,
            mounted: () -> Boolean,
            complete: DeadlineConfirmation,
        ): Boolean =
            prompt == interaction && header.reply(source, run, option) { token, physical ->
                post(token, physical, { mounted() && surface === header }, complete)
            }

        fun acknowledge(accepted: Boolean, closed: Boolean): Boolean =
            header.acknowledge(source, accepted, closed, exit)
    }

    /** Capture the view at registration. A delayed close cannot retire a replacement. */
    fun close(expected: DeadlineStrip, exit: () -> Unit = {}) {
        if (current === expected) expected.retire(exit)
    }
}

/** UI thread, one instance per wait. Both surfaces draw the same anchor. */
internal class DeadlineStrip(
    private val totalMs: Long,
    remainingMs: Long,
    closesAt: StoryInstant?,
    private var detach: (() -> Unit)? = null,
) {
    enum class Site { HEADER, QUESTION_BAR }

    var live = true
        private set
    private var run: Any? = null
    private var origin = Long.MIN_VALUE
    private var budget = remainingMs
    private var confirmed = remainingMs
    private val label = closesAt?.clock?.format()

    init {
        require(remainingMs in 0..totalMs)
    }

    /** Static label slot beside the title. A seconds-only wait has no story clock label. */
    val titleLabel: String?
        get() = if (live) label else null

    fun running(capturedRun: Any): Boolean = run === capturedRun && confirmed > 0

    fun matchesRun(capturedRun: Any?): Boolean =
        live && if (capturedRun == null) run == null else running(capturedRun)

    /** Initial publication, pause or resume. The saved position is silent, even at a tick. */
    fun anchor(nowMs: Long, remainingMs: Long, capturedRun: Any?) {
        if (!live || nowMs < origin || remainingMs !in 0..confirmed) return
        origin = nowMs
        budget = remainingMs
        confirmed = remainingMs
        run = capturedRun
    }

    /** Use the active owner's committed progress at a tick boundary. Never vibrate from draw. */
    fun checkpoint(capturedRun: Any?, remainingMs: Long): String? {
        if (capturedRun == null || capturedRun !== run || remainingMs !in 0..confirmed) return null
        val before = confirmed
        confirmed = remainingMs
        if (remainingMs == 0L) return null
        val crossed = totalMs / 5 in remainingMs until before || totalMs / 10 in remainingMs until before
        return if (crossed) "tick" else null
    }

    /** Call inside the draw pass. Invalidate this layer alone while running. */
    inline fun draw(
        inQuestionThread: Boolean,
        reduceMotion: Boolean,
        nowMs: () -> Long,
        hairline: (site: Site, fraction: Float, alert: Boolean) -> Unit,
    ) {
        if (!live) return
        val active = run
        val now = if (active == null) origin else nowMs()
        if (!live || run !== active) return
        val elapsed = if (now <= origin) 0L else now - origin
        val left = if (elapsed < 0 || elapsed >= budget) 0L else minOf(confirmed, budget - elapsed)
        val fraction = when {
            left == 0L -> 0f
            reduceMotion -> {
                // Round up so the line never empties early. Split before multiplying to avoid overflow.
                val tenths = (1..10).first { left <= totalMs / 10 * it + totalMs % 10 * it / 10 }
                tenths / 10f
            }
            else -> (left.toDouble() / totalMs).toFloat()
        }
        hairline(if (inQuestionThread) Site.HEADER else Site.QUESTION_BAR, fraction, left <= totalMs / 5)
    }

    /** Discard stale callbacks silently on replacement. Supply the standard exit on committed close. */
    fun retire(onExit: () -> Unit = {}) {
        if (!live) return
        live = false
        run = null
        detach?.invoke()
        detach = null
        onExit()
    }
}
