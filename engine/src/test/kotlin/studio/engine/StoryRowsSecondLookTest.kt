package studio.engine

import kotlinx.collections.immutable.persistentSetOf
import kotlinx.collections.immutable.toPersistentList
import studio.engine.director.RevealedWorld
import studio.engine.save.AtomicStore
import studio.engine.session.Intent
import studio.engine.session.SessionState
import studio.engine.session.SessionStoryIndex
import studio.engine.vm.Block
import studio.engine.vm.Input
import studio.engine.vm.Journal
import studio.engine.vm.Replayer
import studio.engine.vm.StoryRows
import studio.engine.vm.Vm
import studio.engine.vm.history
import studio.engine.world.Carry
import studio.engine.world.Item
import studio.engine.world.World
import studio.kernel.FlagExpr
import studio.kernel.FlagId
import studio.script.model.ContactKind
import studio.script.model.ir.Body
import studio.script.model.ir.ChoiceResult
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Both roads of a branch, a wrong answer before the right one, lines the player sends, and frames cut in the middle. */
internal class StoryRowsSecondLookTest {
    private val fixture = sample()
    private val title = fixture.first
    private val thread =
        title.cast.threads
            .first()
    private val chat = OpContext.InThread(thread.id)
    private val me =
        title.cast.contacts
            .first { it.kind == ContactKind.ME }
            .id
    private val peer = thread.members.first { it != me }

    private fun say(text: String) = Op.Say(peer, Body.Text(text))

    private fun mine(text: String) = Op.Say(me, Body.Text(text))

    /** Line 3 is skipped with the flag, lines 5 and 6 without it. */
    private fun branch(): EpisodePack {
        val asked = checkNotNull(FlagExpr.parse(ASKED.value).getOrNull())
        val ops =
            listOf(
                Op.Enter(chat),
                say("Start"),
                Op.JumpUnless(asked, OTHER_ROAD),
                say("One road"),
                Op.Jump(MEET),
                say("Other road"),
                mine("My own line"),
                say("Meet"),
                Op.Lock("End", true),
            )
        return EpisodePack(fixture.second.header, ops)
    }

    @Test
    fun theRoadNotTakenHasNoRowAndTheOneTakenNamesItsOwnLines() {
        for (asked in listOf(true, false)) {
            val pack = branch()
            val carry = Carry(flags = if (asked) persistentSetOf(ASKED) else persistentSetOf())
            val (rows, world) = both(pack, World.start(title, pack, carry), emptyList())
            val view = RevealedWorld(world, world.seq, pack, rows)
            val taken = if (asked) listOf(FIRST, ONE_ROAD, MEET) else listOf(FIRST, OTHER_ROAD, OTHER_ROAD.inc(), MEET)
            assertEquals(taken, (FIRST..world.seq).map(view::pcOf))
            val skipped = if (asked) OTHER_ROAD..OTHER_ROAD.inc() else ONE_ROAD..ONE_ROAD.inc()
            for (pc in skipped) assertNull(view.playedAt(pc), "$asked $pc")
            for ((row, pc) in taken.withIndex()) assertEquals(row.inc(), view.playedAt(pc))
            assertEquals(MEET, view.reached)
            assertEquals(if (asked) NONE else null, view.setAt(ASKED))
        }
    }

    @Test
    fun aWrongAnswerAndTheRightOneKeepTheirOwnLinesAlsoThoseThePlayerSends() {
        val wrong = OptionDef("No", result = ChoiceResult.WRONG, outcome = listOf(say("Wrong")))
        val right =
            OptionDef("Yes", flags = listOf(ASKED), outcome = listOf(say("Good"), mine("I send this"), say("Thanks")))
        val ask = InteractionDef(Presentation.REPLY, null, Resolution.RETRY, "", null, listOf(wrong, right))
        val ops = listOf(Op.Enter(chat), say("Start"), Op.Ask(NONE), say("Meet"), Op.Lock("End", true))
        val pack = EpisodePack(fixture.second.header, ops, listOf(ask))
        val (rows, world) =
            both(
                pack,
                World.start(title, pack),
                listOf(Input.Choose(NONE, NONE), Input.Choose(NONE, FIRST)),
            )
        val view = RevealedWorld(world, world.seq, pack, rows)
        val owners =
            view.items(chat).associate { item ->
                val text = ((item as? Item.Bubble)?.body as? Body.Text)?.text ?: item.toString()
                text to (view.pcOf(item.seq) ?: view.answerOf(item.seq)?.option?.let { "option $it" })
            }
        assertEquals(FIRST, owners["Start"])
        assertEquals("option 0", owners["Wrong"])
        for (line in listOf("Good", "I send this", "Thanks")) assertEquals("option 1", owners[line], line)
        assertEquals(ops.lastIndex.dec(), owners["Meet"])
        val before = view.items(chat).last { view.answerOf(it.seq)?.option == NONE }
        assertEquals(before.seq, view.setAt(ASKED))
        assertNull(RevealedWorld(world, before.seq.dec(), pack, rows).setAt(ASKED))
    }

    /** Close and open again while lines are still being typed. Whatever a reader may ask must be as it was. */
    @Test
    fun aSessionClosedAtAnyMomentAnswersTheSameAgain() {
        SaveRig(AtomicStore(MemoryFileSpace())).use { rig ->
            var session = rig.open()
            var unfinished = NONE
            session.intent(Intent.Unlock())
            repeat(RELOADS) { round ->
                val notice =
                    session.state.value.director.notices
                        .lastOrNull()
                if (notice != null) session.intent(Intent.Focus(notice.context))
                rig.time.advance(TICK * round)
                val before = session.state.value
                if (before.view.revealed in FIRST until before.view.raw.seq) unfinished++
                rig.close(session)
                session = rig.open()
                assertEquals(before.answers(), session.state.value.answers(), "round $round")
                session.intent(Intent.Resume)
            }
            assertTrue(unfinished > NONE)
            rig.close(session)
        }
    }

    private fun SessionState.answers(): List<Any?> {
        val rows = (NONE..view.revealed + AHEAD).map { listOf(view.pcOf(it), view.answerOf(it)) }
        val pills =
            view.raw.threads.values
                .flatMap { it.items }
                .filterIsInstance<Item.Pill>()
        val kinds = pills.map { it.event.kind }.toSet()
        for (ahead in FIRST..AHEAD) assertNull(view.pcOf(view.revealed + ahead) ?: view.answerOf(view.revealed + ahead))
        for (kind in kinds) assertTrue(view.pills(kind).all { it.seq <= view.revealed })
        return rows + view.reached + view.raw.flags.map { it to view.setAt(it) } + kinds.map { view.pills(it) }
    }

    /** Live play and the replay of a finished episode must build the same rows. */
    private fun both(
        pack: EpisodePack,
        start: World,
        answers: List<Input>,
    ): Pair<StoryRows, World> {
        val index = SessionStoryIndex()
        var step = Vm.run(pack, start)
        index.begin(PLAYBACK, step, null)
        val waiting = ArrayDeque(answers)
        val inputs = mutableListOf<Input>()
        while (step.block == Block.NeedsSend || waiting.isNotEmpty()) {
            val input = if (step.block == Block.NeedsSend) Input.Send else waiting.removeFirst()
            step = assertNotNull(Vm.applyRecorded(pack, step.world, input).getOrNull(), "$input")
            index.append(step)
            inputs.add(input)
        }
        val finished = StoryRows.Builder()
        val end = assertNotNull(Replayer.history(pack, start, Journal(inputs.toPersistentList()), finished))
        val again = finished.build()
        for (seq in NONE..end.seq.inc()) {
            assertEquals(index.rows.pcOf(seq), again.pcOf(seq), "row $seq")
            assertEquals(index.rows.answerOf(seq), again.answerOf(seq), "row $seq")
            assertEquals(index.rows.reached(seq), again.reached(seq), "row $seq")
        }
        for (pc in pack.ops.indices) assertEquals(index.rows.playedAt(pc), again.playedAt(pc), "line $pc")
        return index.rows to end
    }

    private companion object {
        const val PLAYBACK = 1L
        const val NONE = 0
        const val FIRST = 1
        const val ONE_ROAD = 3
        const val OTHER_ROAD = 5
        const val MEET = 7
        const val RELOADS = 24
        const val TICK = 211L
        const val AHEAD = 6
        val ASKED = FlagId("ASKED")
    }
}
