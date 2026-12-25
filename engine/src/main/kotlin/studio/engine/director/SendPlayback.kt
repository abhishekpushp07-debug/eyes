package studio.engine.director

import studio.engine.vm.Block
import studio.engine.vm.Step
import studio.engine.world.World
import studio.engine.world.current
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.Presentation

/** A generation invalidates the single outstanding continuation on a tap or focus change. */
internal class ComposerTrack {
    var active: Composer? = null
    var typed = NONE
    var generation = NONE
}

internal fun Playback.enqueueInput(step: Step) {
    when (val block = step.block) {
        Block.NeedsSend -> {
            enqueueComposer(step)
        }

        is Block.NeedsChoice -> {
            val question = step.world.pending.attempt(block.interaction)
            if (question.context == OpContext.InScene && question.presentation == Presentation.TOOL) {
                // The phone hosts the tool. Keep its current app focus on a retry or a later restore.
                queue.add { readScene() }
                queue.add { if (current.scene != null) current = current.copy(scene = null, focus = null) }
            } else {
                if (question.context == OpContext.InScene) queue.add { readScene() }
                enqueueFocus(question.context)
            }
        }

        is Block.NeedsPage -> {
            enqueueFocus(step.world.context)
        }

        Block.Faulted, Block.Ended -> {
            return
        }
    }
}

private fun Playback.enqueueFocus(ctx: OpContext) {
    if (ctx != OpContext.InScene) queue.add { requireFocus(ctx, title.inputNotice(ctx)) }
}

private fun Playback.enqueueComposer(step: Step) {
    val op = step.world.cursor.current(pack) as? Op.Say ?: return
    val line = title.composer(step.world.context, op)
    queue.add {
        composer.active = line
        composer.typed = NONE
        advanceComposer(line)
    }
}

internal fun Playback.resetComposer() {
    if (composer.active == null && current.mode != DirectorMode.WAITING_FOCUS) return
    cancelWait()
    composer.generation++
    composer.active = null
    target = null
    nudgeIn = null
    current = current.copy(mode = DirectorMode.IDLE, composing = null, ready = null, nudge = null)
}

/** A failed send remains ready. Do not schedule another automatic attempt at a broken step. */
internal fun Playback.restoreComposer(before: World) {
    val op = before.cursor.current(pack) as? Op.Say ?: return
    val line = title.composer(before.context, op)
    composer.active = line
    composer.typed = line.count
    current = current.copy(composing = null, ready = line.ready)
}

/** Invalidate just the pending send. A paused composer is rescheduled only when playback resumes. */
internal fun Playback.changeAutoSend(enabled: Boolean) {
    if (autoSend == enabled) return
    autoSend = enabled
    val line = composer.active ?: return
    if (current.ready == null) return
    cancelWait()
    val generation = ++composer.generation
    if (enabled) {
        queue.addFirst { if (composer.generation == generation) advanceComposer(line) }
    } else {
        current = current.copy(ready = line.ready)
    }
}

internal fun Playback.tapSend() {
    val line = composer.active ?: return
    if (current.mode == DirectorMode.PAUSED || current.focus != line.context) return
    if (line.tap(composer.typed) == null) {
        cancelWait()
        composer.generation++
        composer.typed = line.count
        advanceComposer(line)
    } else {
        resetComposer()
        send()
    }
}

internal fun Playback.composerFocusChanged() {
    val line = composer.active ?: return
    if (line.context == current.focus || current.mode == DirectorMode.WAITING_FOCUS) return
    cancelWait()
    composer.generation++
    advanceComposer(line)
}

private fun Playback.advanceComposer(line: Composer) {
    val token = composer.generation
    when {
        line.context != current.focus -> {
            current = current.copy(composing = null, ready = null)
            queue.addFirst { if (composer.generation == token) advanceComposer(line) }
            requireFocus(line.context, title.inputNotice(line.context))
        }

        composer.typed == line.count -> {
            val delay = if (autoSend) pacing.scale(profile.autoSendMs, current.pace) else null
            val ready = if (delay == null) line.ready else line.ready.copy(autoSendRemainingMs = delay)
            current = current.copy(mode = DirectorMode.IDLE, composing = null, ready = ready)
            if (delay != null) {
                waitMs = delay
                queue.addFirst { if (composer.generation == token) tapSend() }
            }
        }

        else -> {
            val typed = composer.typed
            val visible = Composing(line.context, line.text, typed)
            current = current.copy(mode = DirectorMode.REVEALING, composing = visible, ready = null)
            val duration = pacing.scale(line.durationMs, current.pace, typing = true)
            waitMs = componentDelay(typed, line.count, duration)
            queue.addFirst {
                if (composer.generation == token) {
                    composer.typed++
                    advanceComposer(line)
                }
            }
        }
    }
}

/** Adjacent cumulative deadlines keep sub-millisecond rounding errors out of the total. */
internal fun componentDelay(
    index: Int,
    count: Int,
    durationMs: Long,
): Long = durationMs * index.inc() / count - durationMs * index / count

private const val NONE = 0
