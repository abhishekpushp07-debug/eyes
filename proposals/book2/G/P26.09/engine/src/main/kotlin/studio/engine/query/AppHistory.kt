package studio.engine.query

import studio.engine.session.SessionState
import studio.engine.vm.Emit
import studio.engine.vm.Input
import studio.engine.vm.Step
import studio.engine.world.Item
import studio.engine.world.World
import studio.kernel.StoryInstant

/** Written only by the session actor. The director cursor counts every emit, including non-items. */
internal class AppHistory {
    private class Published(val frame: SessionState, val rows: List<AppReveal>)

    @Volatile private var published: Published? = null
    private var rows = emptyList<AppReveal>()
    private var pending: List<Emit>? = null
    private var completed = 0
    private var choice: Input.Choose? = null
    private var decidedAt: StoryInstant? = null

    fun begin(step: Step, restoring: Boolean) {
        published = null
        rows = emptyList()
        // A restored last step cannot prove what happened earlier in the saved run.
        pending = if (restoring) null else step.emits
        completed = 0
        choice = null
        decidedAt = null
    }

    fun append(step: Step, input: Input, before: World) {
        val previous = pending ?: return
        // Never infer a skipped close, reinstall or request from a later step.
        if (completed != previous.size) {
            pending = null
            published = null
            return
        }
        pending = step.emits
        completed = 0
        choice = input as? Input.Choose
        decidedAt = before.clock
    }

    fun publish(frame: SessionState, through: Int) {
        val emits = pending ?: return
        if (through !in completed..emits.size) {
            pending = null
            published = null
            return
        }
        while (completed < through) {
            val emit = emits[completed++]
            val index = rows.size.toLong() + 1
            when (emit) {
                is Emit.ItemAdded -> {
                    val pill = emit.item as? Item.Pill ?: continue
                    if (pill.event.kind != "app.notice" && pill.event.kind != "perm.request") continue
                }
                is Emit.Opened -> Unit
                is Emit.Closed -> if (emit.interaction == choice?.interaction) {
                    rows = rows + AppReveal(index, emit, choice, decidedAt)
                    choice = null
                    continue
                }
                else -> continue
            }
            rows = rows + AppReveal(index, emit)
        }
        published = Published(frame, rows)
    }

    /** Save acknowledgements may copy the frame. Never join a different view, director or playback. */
    fun read(frame: SessionState): List<AppReveal>? {
        val snapshot = published ?: return null
        val original = snapshot.frame
        if (frame.playback != original.playback || frame.view !== original.view || frame.director !== original.director) {
            return null
        }
        return snapshot.rows
    }
}
