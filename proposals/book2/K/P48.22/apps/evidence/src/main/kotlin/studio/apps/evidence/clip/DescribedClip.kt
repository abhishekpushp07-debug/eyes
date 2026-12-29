package studio.apps.evidence.clip

import studio.media.video.api.PlaybackState
import studio.script.model.ir.RegionId

internal data class ClipInstant(val frame: Int, val name: String)
internal data class NamedPoint(val name: String, val x: Float, val y: Float)
internal class ClipButton(val name: String, val activate: () -> Unit)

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
    private var closed = false
    private var current: Any? = null

    // Rebind the semantics after each change. A requested seek is not a presented frame.
    fun buttons(displayed: Int, state: PlaybackState): List<ClipButton> {
        if (closed) return emptyList()
        answer.present(displayed, state)
        val token = Any()
        current = token
        val buttons = buildList {
            fun button(name: String, bar: Boolean = false, run: () -> Unit) {
                if (name.isBlank()) return
                add(ClipButton(name) {
                    if (current === token) {
                        current = null
                        if (!bar) twins.cancel()
                        run()
                    }
                })
            }
            fun move(run: () -> Unit) {
                answer.leave()
                run()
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
            if (displayed !in 0 until frameCount) return@buildList
            when (state) {
                PlaybackState.Ready -> if (displayed != 0) return@buildList
                PlaybackState.Ended -> if (displayed != frameCount - 1) return@buildList
                is PlaybackState.Paused -> if (displayed != state.frame) return@buildList
                else -> return@buildList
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
            val shown = answer.preview ?: return@buildList
            val second = twins.armedFor(shown)
            button(label(if (second) ClipAction.CONFIRM else ClipAction.ARM), bar = true) {
                if (answer.preview === shown) twins.press(shown, second, confirm)
            }
        }
        val counts = buttons.groupingBy { it.name }.eachCount()
        return buttons.filter { counts[it.name] == 1 }
    }

    override fun close() {
        current = null
        closed = true
        twins.cancel()
        answer.retire()
    }
}
