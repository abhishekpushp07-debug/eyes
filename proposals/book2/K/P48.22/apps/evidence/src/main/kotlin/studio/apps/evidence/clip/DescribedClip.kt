package studio.apps.evidence.clip

import studio.media.video.api.PlaybackState
import studio.script.model.ir.RegionId

internal data class ClipInstant(val frame: Int, val name: String)
internal data class NamedPoint(val name: String, val x: Float, val y: Float)
internal class ClipButton(val name: String, val activate: () -> Unit)

// One published menu per surface. Consume its callbacks before dispatch, including across reentry.
internal class ClipActions {
    private var current: Any? = null

    fun invalidate() {
        current = null
    }

    fun bind(describe: (add: (String, () -> Unit) -> Unit) -> Unit): List<ClipButton> {
        val token = Any()
        current = token
        val buttons = mutableListOf<ClipButton>()
        describe { name, run ->
            if (name.isNotBlank()) buttons += ClipButton(name) {
                if (current === token) {
                    invalidate()
                    run()
                }
            }
        }
        if (current !== token) return emptyList()
        val counts = buttons.groupingBy { it.name }.eachCount()
        return buttons.filter { counts[it.name] == 1 }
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
        queued = token
        return {
            if (queued !== token || answer.retired) null
            else {
                val request = revision + 1
                buttons(displayed, state).takeIf { !answer.retired && revision == request && queued == null }
            }
        }
    }

    // Rebind the semantics after each change. A requested seek is not a presented frame.
    fun buttons(displayed: Int, state: PlaybackState): List<ClipButton> {
        if (answer.retired || blockers.isNotEmpty()) return emptyList()
        queued = null
        val request = ++revision
        fun current() = !answer.retired && revision == request
        twins.rebind()
        answer.present(displayed, state)
        // Cancellation can synchronously cover and uncover the view before the menu exists.
        if (!current()) return emptyList()
        return twins.actions.bind { add ->
            fun button(name: String, bar: Boolean = false, run: () -> Unit) {
                add(name) {
                    queued = null
                    if (!bar) twins.cancel()
                    run()
                }
            }
            fun move(run: () -> Unit) {
                answer.leave()
                if (current()) run()
            }
            button(label(ClipAction.DESCRIPTION)) { expanded = !expanded }
            if (expanded) for (row in rows) {
                if (row.frame !in 0 until frameCount) continue
                button(row.name) { move { twins.open(row.frame) } }
            }
            button(label(ClipAction.PREVIOUS)) { move { twins.step(false) } }
            button(label(ClipAction.NEXT)) { move { twins.step(true) } }
            button(label(ClipAction.ZOOM_IN)) { twins.adjust(1.5f) }
            button(label(ClipAction.ZOOM_OUT)) { twins.adjust(1f / 1.5f) }
            button(label(ClipAction.LEFT)) { twins.adjust(x = -1) }
            button(label(ClipAction.RIGHT)) { twins.adjust(x = 1) }
            button(label(ClipAction.UP)) { twins.adjust(y = -1) }
            button(label(ClipAction.DOWN)) { twins.adjust(y = 1) }
            if (displayed !in 0 until frameCount) return@bind
            when (state) {
                PlaybackState.Ready -> if (displayed != 0) return@bind
                PlaybackState.Ended -> if (displayed != frameCount - 1) return@bind
                is PlaybackState.Paused -> if (displayed != state.frame) return@bind
                else -> return@bind
            }
            when (answer.form) {
                ClipForm.STRETCH -> {
                    button(label(ClipAction.FROM)) { answer.mark(Handle.FROM) }
                    button(label(ClipAction.TO)) { answer.mark(Handle.TO) }
                }
                ClipForm.REGION -> for (point in points(displayed)) {
                    button(point.name) { answer.touch(point.x, point.y, hit) }
                }
                ClipForm.MOMENT -> Unit
            }
            val shown = answer.preview ?: return@bind
            val second = twins.armedFor(shown)
            button(label(if (second) ClipAction.CONFIRM else ClipAction.ARM), bar = true) {
                if (answer.preview === shown) twins.press(shown, second, confirm)
            }
        }
    }

    override fun close() {
        queued = null
        blockers.clear()
        twins.cancel()
        answer.retire()
    }
}
