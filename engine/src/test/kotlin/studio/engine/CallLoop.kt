package studio.engine

import studio.engine.director.DirectorMode
import studio.engine.director.DirectorSnapshot
import studio.engine.director.DirectorState
import studio.engine.director.RevealLoop
import studio.engine.session.CallState
import studio.engine.vm.Input
import studio.engine.vm.Step
import studio.engine.world.Ctx
import studio.engine.world.World
import studio.script.model.ir.OpContext
import studio.testkit.TimedState

/** A story with calls in the hand of somebody who does nothing by himself. He is in [CallStory.home] when it begins. */
internal class CallLoop(
    private val story: CallStory,
    point: DirectorSnapshot? = null,
    var step: Step = CheckedVm.run(story.pack, World.start(story.title, story.pack)),
    locked: Boolean = false,
) : AutoCloseable {
    private val time = story.director(point, locked)
    val loop: RevealLoop get() = time.director
    val screen: DirectorState get() = loop.state.value
    val call: CallState get() = screen.call
    val nowMs: Long get() = time.nowMs
    val seen: List<TimedState<DirectorState>> get() = time.timeline()

    init {
        if (point == null) loop.focus(home)
        loop.onStep(step)
        pass(NOW)
    }

    fun pass(ms: Long) = time.advance(ms)

    fun now(change: RevealLoop.() -> Unit) {
        loop.change()
        pass(NOW)
    }

    /** Take the call, or come back to it. */
    fun answer() = now { focus(line) }

    fun play(input: Input) {
        step = checkNotNull(CheckedVm.apply(story.pack, step.world, input).getOrNull())
        now { onStep(step) }
    }

    /** How long it takes until this is so. */
    fun until(done: DirectorState.() -> Boolean): Long {
        val from = nowMs
        while (!screen.done()) {
            check(nowMs - from < LONGEST) { "Still ${screen.mode} at ${screen.revealed} in ${screen.call}" }
            pass(TICK)
        }
        return nowMs - from
    }

    fun untilRow(seq: Int): Long = until { revealed == seq }

    fun untilRinging(): Long = until { call is CallState.Ringing && mode == DirectorMode.WAITING_FOCUS }

    /** Read on to the end like somebody who taps, opens what the story waits for and says what stands ready. */
    fun finish(option: Int = FIRST): World {
        while (screen.mode != DirectorMode.ENDED) {
            now { hurry() }
            pass(TICK)
            when {
                screen.ready != null -> play(Input.Send)
                screen.mode == DirectorMode.IDLE -> play(Input.Choose(FIRST, option))
                screen.mode == DirectorMode.WAITING_FOCUS -> now { focus(screen.notices.last().context) }
            }
        }
        return step.world
    }

    override fun close() = time.close()

    companion object {
        const val TICK = 10L
        private const val NOW = 0L
        private const val FIRST = 0
        private const val LONGEST = 60_000L
        val line: Ctx = OpContext.InThread(CallStory.line.id)
        val home: Ctx = OpContext.InThread(CallStory.home.id)
        val chat: Ctx = OpContext.InThread(CallStory.chat.id)
    }
}
