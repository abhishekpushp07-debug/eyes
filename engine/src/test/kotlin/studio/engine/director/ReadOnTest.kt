package studio.engine.director

import studio.engine.CheckedVm
import studio.engine.referenceId
import studio.engine.sample
import studio.engine.world.World
import studio.script.model.ContactKind
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.testkit.VirtualDirector
import kotlin.test.Test
import kotlin.test.assertEquals

/** A question comes with the last line. Until he can have read what came, nothing may lie over it. */
@Suppress("MagicNumber") // Rows are counted from one.
internal class ReadOnTest {
    private val title = sample(referenceId).first
    private val chat = title.cast.threads.first()
    private val other =
        title.cast.contacts
            .first { it.kind != ContactKind.ME && it.id in chat.members }
            .id
    private val pack =
        EpisodePack(
            sample(referenceId).second.header,
            listOf(Op.Enter(OpContext.InThread(chat.id))) +
                listOf(LONG, SHORT).map { Op.Say(other, Body.Text(it)) } + Op.Lock("Finish", true),
        )
    private val step = CheckedVm.run(pack, World.start(title, pack))

    @Test
    fun aShortLineRightAfterALongOneLeavesHimTheTimeForBoth() {
        director().use { time ->
            val loop = time.director
            loop.focus(OpContext.InThread(chat.id))
            loop.onStep(step)
            val shown = mutableListOf<Pair<Long, Long>>()
            for (row in 1..2) {
                while (loop.state.value.revealed < row) time.advance(STEP)
                shown += time.nowMs to loop.state.value.readUntilMs - time.nowMs
            }
            val (first, second) = shown
            assertEquals(reading(LONG), first.second)
            assertEquals(first.first + reading(LONG) + reading(SHORT), second.first + second.second)
        }
    }

    @Test
    fun whoHurriesHasReadAndARestoredPhoneAsksForNoTime() {
        director().use { time ->
            val loop = time.director
            loop.focus(OpContext.InThread(chat.id))
            loop.onStep(step)
            while (loop.state.value.revealed < 1) time.advance(STEP)
            loop.hurry()
            time.advance(0)
            assertEquals(2, loop.state.value.revealed)
            assertEquals(time.nowMs + reading(SHORT), loop.state.value.readUntilMs)
            val point = loop.snapshot()
            VirtualDirector({ scope, clock -> RevealLoop(scope, title, pack, clock, restored = point) }, { it.state })
                .use {
                    it.director.onStep(step)
                    assertEquals(0, it.director.state.value.readUntilMs)
                }
        }
    }

    private fun director() =
        VirtualDirector({ scope, clock -> RevealLoop(scope, title, pack, clock, locked = false) }, { it.state })

    private fun reading(line: String): Long = PacingMath(title.manifest.pacing, title.cast).readingFor(line)

    private companion object {
        const val STEP = 1L
        const val SHORT = "Look at it."
        val LONG = "The bill says ten past nine and the gate was shut at nine. ".repeat(3)
    }
}
