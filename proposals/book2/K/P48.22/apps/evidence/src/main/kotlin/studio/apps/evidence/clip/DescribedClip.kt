package studio.apps.evidence.clip

import studio.media.video.api.PlaybackState
import studio.script.model.ir.RegionId

internal data class ClipInstant(val frame: Int, val name: String)
internal data class NamedPoint(val name: String, val x: Float, val y: Float)
internal class ClipButton(val name: String, val activate: () -> Unit)

// One published menu per surface. Consume its callbacks before dispatch, including across reentry.
internal class ClipActions {
    private var current: Any? = null
    private var queued: Any? = null

    fun invalidate() {
        current = null
        queued = null
    }

    // Capture the request now. A late draw must not read or unbind a replacement surface.
    fun queue(describe: (add: (String, () -> Unit) -> Unit) -> Unit): () -> List<ClipButton>? {
        val request = Any()
        queued = request
        return { if (queued === request) publish(describe) else null }
    }

    fun bind(describe: (add: (String, () -> Unit) -> Unit) -> Unit) = publish(describe).orEmpty()

    private fun publish(describe: (add: (String, () -> Unit) -> Unit) -> Unit): List<ClipButton>? {
        // Consume the request now. Keep the displayed menu until this one can actually publish.
        val token = Any()
        queued = token
        val buttons = mutableListOf<ClipButton>()
        describe { name, run ->
            if (name.isNotBlank()) buttons += ClipButton(name) {
                if (current === token) {
                    invalidate()
                    run()
                }
            }
        }
        if (queued !== token) return null
        val counts = buttons.groupingBy { it.name }.eachCount()
        val unique = buttons.filter { counts[it.name] == 1 }
        queued = null
        current = token
        return unique
    }
}

internal enum class ClipAction {
    DESCRIPTION, PREVIOUS, NEXT, FROM, TO, ZOOM_IN, ZOOM_OUT, LEFT, RIGHT, UP, DOWN, ARM, CONFIRM,
}

// The writer names instants and visible points. The question's answer options never enter this list.
internal class DescribedClip(
    private val answer: ClipAnswer,
    private val twins: ClipTwins,
    private val frameCount: Int,
    private val rows: List<ClipInstant>,
    private val points: (Int) -> List<NamedPoint>,
    private val hit: (Int, Float, Float) -> RegionId?,
    private val label: (ClipAction) -> String,
    private val confirm: (ClipPreview) -> Unit,
) : AutoCloseable {
    private var expanded = false
    private var queued: Any? = null
    private var revision = 0L
    private val blockers = mutableSetOf<Any>()

    // Give each cover its own dismissal. A delayed dismissal cannot uncover a later visit or cover.
    fun block(): () -> Unit {
        if (answer.retired) return {}
        val token = Any()
        blockers.add(token)
        queued = null
        revision++
        // Playing and poster frames can have navigation buttons even when leave() has nothing to clear.
        twins.cancel()
        answer.leave()
        return { blockers.remove(token) }
    }

    // A new visit can retire this answer before close. Null leaves the replacement menu untouched.
    fun queueButtons(displayed: Int, state: PlaybackState): () -> List<ClipButton>? {
        if (answer.retired || blockers.isNotEmpty()) return { null }
        val token = Any()
        // Playing a stretch withdraws the preview through the bar, even without a cover.
        val binding = twins.revision
        queued = token
        return {
            if (queued !== token || twins.revision != binding) null else draw(displayed, state)
        }
    }

    // Rebind the semantics after each change. A requested seek is not a presented frame.
    fun buttons(displayed: Int, state: PlaybackState) = draw(displayed, state).orEmpty()

    private fun draw(displayed: Int, state: PlaybackState): List<ClipButton>? {
        if (answer.retired || blockers.isNotEmpty()) return null
        queued = null
        val request = ++revision
        // A replacement can be queued during a lazy read without entering buttons() yet.
        fun active() = !answer.retired && revision == request && queued == null
        twins.rebind()
        answer.present(displayed, state)
        if (!active()) return null
        // Presentation can cancel the bar itself. A later cancellation interrupts the draw.
        val binding = twins.revision
        fun current() = active() && twins.revision == binding
        return twins.actions.bind { add ->
            fun button(name: String, bar: Boolean = false, run: () -> Unit) {
                add(name) {
                    queued = null
                    if (!bar) twins.cancel()
                    run()
                }
            }
            // A lookup can switch visits and release the outgoing host's labels and points.
            fun control(action: ClipAction, bar: Boolean = false, run: () -> Unit) {
                if (current()) button(label(action), bar, run)
            }
            fun move(run: () -> Unit) {
                answer.leave()
                if (active()) run()
            }
            // A lazy list can retire its host during either size or item access.
            fun <T> bindRows(items: List<T>, bindRow: (T) -> Unit) {
                if (!current()) return
                val count = items.size
                if (!current()) return
                for (index in 0 until count) {
                    val item = items[index]
                    if (!current()) return
                    bindRow(item)
                }
            }
            control(ClipAction.DESCRIPTION) { expanded = !expanded }
            if (expanded) bindRows(rows) { row ->
                if (row.frame in 0 until frameCount) button(row.name) { move { twins.open(row.frame) } }
            }
            if (!current()) return@bind
            control(ClipAction.PREVIOUS) { move { twins.step(false) } }
            control(ClipAction.NEXT) { move { twins.step(true) } }
            control(ClipAction.ZOOM_IN) { twins.adjust(1.5f) }
            control(ClipAction.ZOOM_OUT) { twins.adjust(1f / 1.5f) }
            control(ClipAction.LEFT) { twins.adjust(x = -1) }
            control(ClipAction.RIGHT) { twins.adjust(x = 1) }
            control(ClipAction.UP) { twins.adjust(y = -1) }
            control(ClipAction.DOWN) { twins.adjust(y = 1) }
            if (!current() || displayed !in 0 until frameCount) return@bind
            when (state) {
                PlaybackState.Ready -> if (displayed != 0) return@bind
                PlaybackState.Ended -> if (displayed != frameCount - 1) return@bind
                is PlaybackState.Paused -> if (displayed != state.frame) return@bind
                else -> return@bind
            }
            when (answer.form) {
                ClipForm.STRETCH -> {
                    control(ClipAction.FROM) { answer.mark(Handle.FROM) }
                    control(ClipAction.TO) { answer.mark(Handle.TO) }
                }
                ClipForm.REGION -> bindRows(points(displayed)) { point ->
                    button(point.name) { answer.touch(point.x, point.y, hit) }
                }
                ClipForm.MOMENT -> Unit
            }
            if (!current()) return@bind
            val shown = answer.preview ?: return@bind
            val second = twins.armedFor(shown)
            control(if (second) ClipAction.CONFIRM else ClipAction.ARM, bar = true) {
                if (answer.preview === shown) twins.press(shown, second, confirm)
            }
        }.takeIf { current() }
    }

    override fun close() {
        queued = null
        blockers.clear()
        twins.cancel()
        answer.retire()
    }
}
