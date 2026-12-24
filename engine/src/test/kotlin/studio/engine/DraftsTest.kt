package studio.engine

import studio.engine.director.DraftPhase
import studio.engine.director.RevealLoop
import studio.engine.director.draft
import studio.engine.vm.Emit
import studio.engine.world.Item
import studio.engine.world.World
import studio.kernel.Graphemes
import studio.script.model.ContactKind
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.testkit.VirtualDirector
import kotlin.math.ceil
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

internal class DraftsTest {
    private val fixture = sample(referenceId)
    private val title = fixture.first
    private val source = fixture.second.ops
    private val at = source.indexOfFirst { it is Op.Sys && it.event.kind == "draft.deleted" }
    private val enter = source.take(at).filterIsInstance<Op.Enter>().last()
    private val sender =
        title.cast.contacts
            .first { it.kind == ContactKind.PERSON }
            .id
    private val reply = Op.Say(sender, Body.Text("Reply"))
    private val pack = EpisodePack(fixture.second.header, listOf(enter, source[at], reply, Op.Lock("End", true)))
    private val step = CheckedVm.run(pack, World.start(title, pack))
    private val pill =
        step.emits
            .filterIsInstance<Emit.ItemAdded>()
            .first()
            .item as Item.Pill

    @Test
    fun theDeletedDraftTypesRestsAndErasesAtTripleSpeed() {
        val text = pill.event.fields.getValue("text")
        val count = Graphemes.count(text)
        val player = title.cast.contacts.first { it.kind == ContactKind.ME }
        val duration = ceil(count * SECOND_MS / player.typing.cps).toLong()
        val (typing, rest, delete) = title.draft(enter.context, pill)
        assertEquals(DraftPhase.TYPE, typing.ghost.phase)
        assertEquals(duration, typing.durationMs)
        assertEquals(count, typing.at(duration).typedGraphemes)
        assertEquals(DraftPhase.REST, rest.ghost.phase)
        assertEquals(count, rest.at(rest.durationMs).typedGraphemes)
        assertEquals(DraftPhase.DELETE, delete.ghost.phase)
        assertEquals(duration / TRIPLE, delete.durationMs)
        assertEquals(EMPTY, delete.at(delete.durationMs).typedGraphemes)
    }

    @Test
    fun thePillAndFollowingItemWaitForTheEmptyComposer() {
        val live = VirtualDirector({ s, c -> RevealLoop(s, title, pack, c, locked = false) }, { it.state })
        live.use { time ->
            time.director.focus(enter.context)
            time.director.onStep(step)
            time.advanceUntilIdle()
            val history = time.timeline()
            val phases = history.mapNotNull { it.state.draft?.phase }.distinct()
            assertEquals(DraftPhase.entries.toList(), phases)
            val started = history.first { it.state.draft != null }.atMs
            val shown = history.first { it.state.revealed == pill.seq }
            val span = title.draft(enter.context, pill).sumOf { it.durationMs }
            assertEquals(started + span, shown.atMs)
            assertTrue(history.none { it.state.draft != null && it.state.revealed >= pill.seq })
            assertTrue(history.last().state.revealed > pill.seq)
        }
    }

    private companion object {
        const val SECOND_MS = 1_000.0
        const val EMPTY = 0
        const val TRIPLE = 3L
    }
}
