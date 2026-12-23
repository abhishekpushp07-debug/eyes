package studio.engine

import studio.engine.director.DirectorMode
import studio.engine.director.DirectorState
import studio.engine.director.RevealLoop
import studio.engine.vm.Block
import studio.engine.vm.Emit
import studio.engine.vm.Input
import studio.engine.vm.Step
import studio.engine.world.Ctx
import studio.script.model.PacingProfile
import studio.script.model.ir.OpContext
import studio.testkit.EngineDriver
import studio.testkit.Golden
import studio.testkit.VirtualDirector
import kotlin.test.Test
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

internal class TareekhOpeningTimelineTest {
    @Test
    fun openingMinuteMatchesThePublishedEvents() {
        val normal = PacingProfile()
        val baseline = Opening(normal).record()
        Golden.assertText("e1-opening.timeline.txt", baseline)
        val slower = normal.copy(maxTypingMs = normal.maxTypingMs + normal.maxTypingMs / TENTH)
        assertNotEquals(baseline, Opening(slower).record())
    }

    private companion object {
        const val TENTH = 10L
    }
}

/** Unlock once, then follow notices and submit the first valid reply. Never store message text. */
private class Opening(
    profile: PacingProfile,
) {
    private val driver = EngineDriver.forTitle(referenceId)
    private val start = driver.start(FIRST)
    private val contexts = mutableMapOf<Int, Ctx>()
    private val rows = StringBuilder()
    private var previous = DirectorState()
    private var busy = false
    private val virtual: VirtualDirector<RevealLoop, DirectorState> =
        VirtualDirector(
            { scope, clock ->
                val (title, pack) = driver.fixture
                RevealLoop(scope, title, pack, clock, profile = profile, send = { play(Input.Send) })
            },
            { it.state },
        )

    fun record(): String =
        virtual.use { v ->
            val loop = v.director
            v.observe(loop.cues) { event("cue", it.context) }
            v.observe(loop.state) { state ->
                recordChanges(state)
                react(state)
            }
            submit(start)
            v.advance(MINUTE)
            assertTrue(previous.revealed > start.world.seq, "The opening never crossed the first send")
            rows.toString()
        }

    private fun submit(step: Step) {
        for (emit in step.emits) {
            if (emit is Emit.ItemAdded) contexts[emit.item.seq] = emit.context
        }
        virtual.director.onStep(step)
    }

    private fun play(input: Input) = submit(driver.apply(input))

    private fun react(state: DirectorState) {
        if (busy) return
        val loop = virtual.director
        val notice = state.notices.lastOrNull()
        val visible = state.revealed == driver.world.seq
        when {
            notice != null && state.mode == DirectorMode.WAITING_FOCUS -> {
                after(if (state.locked) UNLOCK else FOLLOW) {
                    if (state.locked) loop.unlock(notice) else loop.focus(notice.context)
                }
            }

            state.ready != null -> {
                after(SEND) { loop.tapSend() }
            }

            state.mode == DirectorMode.IDLE && visible && driver.block is Block.NeedsChoice -> {
                after(PICK) { play(checkNotNull(FirstRight(driver.fixture, driver.step))) }
            }
        }
    }

    private fun after(
        ms: Long,
        action: () -> Unit,
    ) {
        busy = true
        virtual.after(ms) {
            busy = false
            action()
        }
    }

    private fun recordChanges(state: DirectorState) {
        val before = previous
        previous = state
        for (notice in state.notices) {
            if (notice !in before.notices) event("notice", notice.context)
        }
        for ((context, typing) in state.typing) {
            if (before.typing[context] != typing) event("typing", context)
        }
        if (state.revealed != before.revealed) {
            check(state.revealed == before.revealed.inc())
            event("reveal", contexts.getValue(state.revealed))
        }
        if (state.composing != before.composing) state.composing?.let { event("composing", it.context) }
        if (state.ready != before.ready) state.ready?.let { event("ready", it.context) }
    }

    private fun event(
        kind: String,
        context: Ctx,
    ) {
        val id =
            when (context) {
                is OpContext.InThread -> context.id.value
                is OpContext.InApp -> context.id.value
                OpContext.InScene -> "scene"
            }
        rows.appendLine("${virtual.nowMs}\t$kind\t$id")
    }

    private companion object {
        const val FIRST = 1
        const val MINUTE = 60_000L
        const val UNLOCK = 2_000L
        const val FOLLOW = 1_000L
        const val SEND = 1_000L
        const val PICK = 2_000L
    }
}
