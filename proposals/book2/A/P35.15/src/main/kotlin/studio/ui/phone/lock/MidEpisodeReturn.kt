package studio.ui.phone.lock

import java.util.Collections

/** One presenter. The host supplies a passive monotonic clock and calls suspendPlay on foreground exit. */
internal class MidEpisodeReturn(snapshot: Saved, private val resumeLine: String, private val nowMs: () -> Long) {
    data class Notice(val id: Int, val seen: Boolean)
    data class Question(val gathered: List<Int>, val placed: List<Int?>)
    data class Page(val exhibits: List<Int?>, val fields: List<Int?>)
    data class Scene(val headingId: Int, val beatCount: Int, val revealedCount: Int) {
        init {
            require(revealedCount in 0..beatCount)
        }
    }

    data class Ring(val id: Int, val cycleMs: Long, val answerMs: Long) {
        init {
            require(cycleMs > 0 && answerMs > 0)
        }
    }

    // Durations survive suspension. The tone's playback offset deliberately does not.
    data class Windows(val deadlineMs: Long? = null, val spanMs: Long? = null, val ring: Ring? = null) {
        init {
            require((deadlineMs ?: 0) >= 0 && (spanMs ?: 0) >= 0)
        }

        val timed get() = (deadlineMs ?: 0) > 0 || (spanMs ?: 0) > 0
    }

    data class Saved(
        val notices: List<Notice> = emptyList(),
        val question: Question? = null,
        val page: Page? = null,
        val scene: Scene? = null,
        val windows: Windows = Windows(),
    )

    sealed interface Screen
    class Recap(val ids: List<Int>) : Screen
    class ResumeNotice(val line: String) : Screen {
        init {
            require(line.isNotBlank() && line.none { it in "\r\n\u000B\u000C\u0085\u2028\u2029" })
        }
    }
    class Heading(val id: Int) : Screen
    class Playing(val question: Question?, val page: Page?) : Screen
    data object Closed : Screen

    data class Live(val remaining: Windows, val toneOffsetMs: Long?)

    private fun <T> List<T>.snapshot(): List<T> = Collections.unmodifiableList(ArrayList(this))

    private val saved = snapshot.copy(
        notices = snapshot.notices.snapshot(),
        question = snapshot.question?.run { Question(gathered.snapshot(), placed.snapshot()) },
        page = snapshot.page?.run { Page(exhibits.snapshot(), fields.snapshot()) },
    )
    private var scene = saved.scene
    private var startedMs = 0L
    private var lastMs = 0L
    private val clocks = saved.windows
    private val needsTime = clocks.timed || clocks.ring != null
    private val notice = if (clocks.timed) ResumeNotice(resumeLine) else null
    private val heading = scene?.let { Heading(it.headingId) }

    var screen: Screen = Recap(saved.notices.filter { it.seen }.takeLast(3).map { it.id }.snapshot())
        private set

    // Bind dismissal to the actual screen, even across multiple returns to the same position.
    fun dismiss(shown: Screen): Boolean {
        if (shown !== screen) return false
        val next = when (shown) {
            is Recap -> notice ?: heading
            is ResumeNotice -> heading
            is Heading -> null
            is Playing, Closed -> return false
        }
        if (next == null && needsTime) {
            val start = nowMs()
            require(start >= 0)
            startedMs = start
            lastMs = start
        }
        screen = next ?: Playing(saved.question, saved.page)
        return true
    }

    /** Zero-based offset. An acknowledgement alone never consumes a beat. */
    fun revealNext(): Int? {
        val current = scene ?: return null
        if (screen !is Playing || current.revealedCount == current.beatCount) return null
        scene = current.copy(revealedCount = current.revealedCount + 1)
        return current.revealedCount
    }

    fun live(): Live? {
        if (screen !is Playing) return null
        if (!needsTime) return Live(clocks, null)
        val sample = nowMs()
        require(sample >= lastMs)
        lastMs = sample
        val elapsed = sample - startedMs
        val ring = clocks.ring?.takeIf { elapsed < it.answerMs }?.let { it.copy(answerMs = it.answerMs - elapsed) }
        val remaining = Windows(
            clocks.deadlineMs?.let { (it - elapsed).coerceAtLeast(0) },
            clocks.spanMs?.let { (it - elapsed).coerceAtLeast(0) },
            ring,
        )
        return Live(remaining, ring?.let { elapsed % it.cycleMs })
    }

    fun suspendPlay(): Saved? {
        if (screen === Closed) return null
        val result = live()?.let { saved.copy(scene = scene, windows = it.remaining) } ?: saved
        screen = Closed
        return result
    }
}
