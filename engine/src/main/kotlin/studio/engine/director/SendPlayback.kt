package studio.engine.director

import studio.engine.phone.standsIn
import studio.engine.vm.Block
import studio.engine.vm.Step
import studio.engine.vm.ToolKinds
import studio.engine.world.Ctx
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

    /** The line went by itself, as he wished. He has done nothing. */
    var alone = false
}

internal fun Playback.enqueueInput(step: Step) {
    enqueueTurn(step)
    // What was asked before is answered. Only a question below lets him go again.
    roams = false
    when (val block = step.block) {
        Block.NeedsSend -> {
            enqueueComposer(step)
        }

        is Block.NeedsChoice -> {
            enqueueDeadline(block.interaction)
            val question = step.world.pending.attempt(block.interaction)
            val tool = pack.interactions[block.interaction].tool
            val onPhone = question.presentation == Presentation.TOOL && tool !in ToolKinds.inRoom
            enqueueDecision(step.world, question.context, onPhone, block.interaction)
            val waiting =
                step.world.pending.optional
                    .map { pack.interactions[it].tool } + tool
            queue.add { roams = waiting.any { it in ToolKinds.inRoom && it in ToolKinds.roaming } }
        }

        is Block.NeedsPage -> {
            enqueueDecision(step.world, step.world.context, onPhone = true)
        }

        Block.Faulted, Block.Ended -> {
            return
        }
    }
}

private fun Playback.enqueueDecision(
    world: World,
    context: OpContext,
    onPhone: Boolean,
    interaction: Int? = null,
) {
    val ctx = world.standsIn(context, pack)
    if (ctx != OpContext.InScene) {
        val calls = { !asksAboutTheRing(interaction, ctx) && !findsOpen(ctx) }
        queue.add { if (calls()) requireFocus(ctx, title.inputNotice(ctx)) }
        return
    }
    queue.add { readScene() }
    // The phone hosts tools and notebook pages. A restored editor may already own focus.
    if (onPhone) queue.add { if (current.scene != null) current = current.copy(scene = null, focus = null) }
}

/** Only a restore asks what he has stood before. It is open where he left it, unless the story was calling him back. */
private fun Playback.findsOpen(ctx: Ctx): Boolean =
    clocks.met && current.notices.none { it.context == ctx && it.seq == null }

private fun Playback.enqueueComposer(step: Step) {
    val op = step.world.cursor.current(pack) as? Op.Say ?: return
    val line = title.composer(step.world.context, op)
    queue.add {
        meet(step.world.cursor.pc)
        composer.active = line
        // On the phone nothing is typed. His line stands there, ready to be said.
        composer.typed = if (calls.book.onTheLine(line.context) == null) NONE else line.count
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

internal fun Playback.tapSend(alone: Boolean = false) {
    val line = composer.active ?: return
    if (current.mode == DirectorMode.PAUSED || current.focus != line.context) return
    if (line.tap(composer.typed) == null) {
        cancelWait()
        composer.generation++
        composer.typed = line.count
        advanceComposer(line)
    } else {
        resetComposer()
        composer.alone = alone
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
            val delay = if (autoSend) pacing.scale(profile.autoSendMs, rhythm) else null
            val ready = if (delay == null) line.ready else line.ready.copy(autoSendRemainingMs = delay)
            current = current.copy(mode = DirectorMode.IDLE, composing = null, ready = ready)
            if (delay != null) {
                waitMs = delay
                queue.addFirst { if (composer.generation == token) tapSend(alone = true) }
            }
        }

        else -> {
            val typed = composer.typed
            val visible = Composing(line.context, line.text, typed)
            current = current.copy(mode = DirectorMode.REVEALING, composing = visible, ready = null)
            val duration = pacing.scale(line.durationMs, rhythm, typing = true)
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
