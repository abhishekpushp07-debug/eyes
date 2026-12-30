package studio.engine

import kotlinx.collections.immutable.persistentListOf
import studio.engine.director.DirectorMode
import studio.engine.director.RevealLoop
import studio.engine.director.notice
import studio.engine.vm.Block
import studio.engine.vm.Emit
import studio.engine.vm.Step
import studio.engine.world.Item
import studio.engine.world.World
import studio.script.model.AttentionMode
import studio.script.model.ir.Body
import studio.script.model.ir.OpContext
import studio.script.model.ir.SysEvent
import studio.script.model.story.Edit
import studio.testkit.VirtualDirector
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

internal class ReminderAttentionTest {
    private val fixture = sample(referenceId)
    private val title = fixture.first
    private val pack = fixture.second
    private val start = World.start(title, pack)
    private val thread = OpContext.InThread(start.threads.keys.first())

    @Test
    fun remindersAdvanceWithoutRoutingOrDuplicatingThePill() =
        passesInSilence(SysEvent("reminder", mapOf("label" to "Return")))

    /** He finds the other words himself. A line beside them would say where to look. */
    @Test
    fun whoChangesOrTakesDownAMessageDoesNotAnnounceIt() {
        passesInSilence(SysEvent(Edit.EDITED, mapOf(Edit.WORDS to "Home by eleven")))
        passesInSilence(SysEvent(Edit.DELETED))
    }

    private fun passesInSilence(event: SysEvent) {
        assertEquals(AttentionMode.FOLLOW, title.manifest.attention)
        val pill = Item.Pill(start.nextSeq, null, event)
        val emit = Emit.ItemAdded(thread, pill)
        val step = Step(start.copy(seq = pill.seq), persistentListOf(emit), Block.NeedsChoice(FIRST))
        for (focus in listOf(thread, OpContext.InScene, null)) {
            val simulation =
                VirtualDirector(
                    { scope, clock -> RevealLoop(scope, title, pack, clock, locked = false) },
                    { it.state },
                )
            simulation.use { time ->
                val loop = time.director
                loop.focus(focus)
                loop.onStep(step)
                time.advanceUntilIdle()
                val final = loop.state.value
                assertEquals(DirectorMode.IDLE, final.mode)
                assertEquals(focus, final.focus)
                assertEquals(pill.seq, final.revealed)
                assertTrue(
                    time.timeline().all {
                        it.state.notices.isEmpty() &&
                            it.state.mode != DirectorMode.WAITING_FOCUS
                    },
                )
            }
        }
    }

    @Test
    fun identicalPreviewsHaveDifferentOccurrencesWithoutRevealingACaption() {
        val first = Item.Bubble(start.nextSeq, null, start.player, Body.Media("photo", caption = "Hidden"))
        val next = first.copy(seq = first.seq.inc())
        val a = title.notice(thread, first)
        val b = title.notice(thread, next)
        assertEquals(a.preview, b.preview)
        assertTrue("Hidden" !in b.preview)
        assertEquals(first.seq, a.seq)
        assertNotEquals(a, b)
    }

    private companion object {
        const val FIRST = 0
    }
}
