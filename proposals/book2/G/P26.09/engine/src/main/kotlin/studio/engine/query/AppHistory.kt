package studio.engine.query

import studio.engine.session.SessionState
import studio.engine.vm.Emit
import studio.engine.vm.Input
import studio.engine.vm.Step
import studio.engine.world.Item
import studio.engine.world.World
import studio.kernel.StoryInstant

/** One immutable prefix per publication. Navigation and save copies can share it. */
internal class AppDisclosure(val run: Any, val rows: List<AppReveal>)

/** Written only by the session actor. The director cursor counts every emit, including non-items. */
internal class AppHistory {
    @Volatile private var run: Any? = null
    private var rows = emptyList<AppReveal>()
    private var pending: List<Emit>? = null
    private var completed = 0
    private var choice: Input.Choose? = null
    private var decidedAt: StoryInstant? = null

    fun begin(step: Step, restoring: Boolean) {
        run = if (restoring) null else Any()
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
            run = null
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
            run = null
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
        frame.appDisclosure = AppDisclosure(checkNotNull(run), rows)
    }

    /** A previous run or a broken reveal cursor invalidates even a still-visible snapshot. */
    fun read(frame: SessionState): List<AppReveal>? = frame.appDisclosure?.takeIf { it.run === run }?.rows
}
