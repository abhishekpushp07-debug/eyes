package studio.engine

import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentSetOf
import kotlinx.collections.immutable.toPersistentList
import studio.engine.director.DirectorSnapshot
import studio.engine.director.RevealedWorld
import studio.engine.save.AtomicStore
import studio.engine.save.CurrentEpisode
import studio.engine.save.SaveFile
import studio.engine.session.Intent
import studio.engine.session.SessionStoryIndex
import studio.engine.session.rebuild
import studio.engine.vm.Input
import studio.engine.vm.Journal
import studio.engine.vm.Replayer
import studio.engine.vm.Step
import studio.engine.vm.StoryRows
import studio.engine.vm.Vm
import studio.engine.vm.history
import studio.engine.world.Carry
import studio.engine.world.Item
import studio.engine.world.World
import studio.kernel.FlagId
import studio.script.model.ir.Body
import studio.script.model.ir.ChoiceResult
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.pack.TitlePack
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

internal class SessionStoryIndexTest {
    /** The episode as it is played, one entry for the opening and one for every input. */
    private class Walk(
        val title: TitlePack,
        val pack: EpisodePack,
        val inputs: List<Input>,
    ) {
        val start = World.start(title, pack)

        fun each(check: (journal: Journal, step: Step, rows: StoryRows) -> Unit): StoryRows {
            val index = SessionStoryIndex()
            var step = Vm.run(pack, start)
            var journal = Journal()
            index.begin(PLAYBACK, step, null)
            check(journal, step, index.rows)
            for (input in inputs) {
                val before = step.world
                step = assertNotNull(Vm.applyRecorded(pack, before, input).getOrNull())
                journal = journal.append(input, before, step)
                index.append(step)
                check(journal, step, index.rows)
            }
            return index.rows
        }
    }

    @Test
    fun liveRowsAndReplayedRowsAgreeAtEveryStep() {
        var steps = NONE
        for (walk in routes()) {
            val header = walk.pack.header
            val live =
                walk.each { journal, step, rows ->
                    val point =
                        DirectorSnapshot(revealed = step.world.seq, completedEmits = step.emits.size, locked = false)
                    val current =
                        CurrentEpisode(
                            walk.start.episode,
                            header.contentHash,
                            header.structureHash,
                            journal = journal,
                            director = point,
                        )
                    val file = SaveFile(header.title, walk.title.manifest.version, current = current)
                    val boot = assertNotNull(rebuild(walk.title, walk.pack, file, CLOCK).getOrNull())
                    val index = SessionStoryIndex()
                    index.begin(PLAYBACK, boot.step, boot)
                    assertEquals(rows.all(walk.pack, step.world), index.rows.all(walk.pack, step.world))
                    steps++
                }
            val finished = StoryRows.Builder()
            val end =
                assertNotNull(
                    Replayer.history(walk.pack, walk.start, Journal(walk.inputs.toPersistentList()), finished),
                )
            assertEquals(live.all(walk.pack, end), finished.build().all(walk.pack, end))
        }
        System.out.appendLine("Compared $steps restores")
    }

    @Test
    fun everyRowLeadsBackToWhatWroteIt() {
        var own = NONE
        var answered = NONE
        for (walk in routes()) {
            walk.each { _, step, rows ->
                val view = RevealedWorld(step.world, step.world.seq, walk.pack, rows)
                for (item in step.world.live()) {
                    val pc = view.pcOf(item.seq)
                    val answer = view.answerOf(item.seq)
                    if (pc != null) {
                        assertTrue(walk.pack.ops[pc].wrote(item), "$item")
                        assertTrue(assertNotNull(view.playedAt(pc)) <= item.seq)
                        assertNull(answer)
                        own++
                    } else if (answer != null) {
                        val option = walk.pack.interactions[answer.interaction].options[answer.option]
                        assertTrue(item is Item.PlayerAction || option.outcome.any { it.wrote(item) }, "$item")
                        answered++
                    }
                }
            }
        }
        assertTrue(own > NONE && answered > NONE)
    }

    @Test
    fun aReaderNeverSeesARowBeforeThePlayerDoes() {
        val walk = routes().first()
        val rows = walk.each { _, _, _ -> }
        var world = walk.start
        walk.each { _, step, _ -> world = step.world }
        for (revealed in NONE..world.seq) {
            val view = RevealedWorld(world, revealed, walk.pack, rows)
            assertNull(view.pcOf(revealed.inc()))
            assertNull(view.answerOf(revealed.inc()))
            assertNull(view.pcOf(NONE))
            assertNull(view.pcOf(SEED))
            assertEquals((ONE..revealed).mapNotNull(view::pcOf).lastOrNull(), view.reached)
            for (pc in walk.pack.ops.indices) {
                val first = (ONE..revealed).firstOrNull { view.pcOf(it) == pc }
                if (first != null) assertEquals(first, view.playedAt(pc))
                assertTrue((view.playedAt(pc) ?: revealed) <= revealed)
            }
            val pills = world.live().filterIsInstance<Item.Pill>().filter { it.seq <= revealed }
            assertEquals(pills.groupBy { it.event.kind }, pills.map { it.event.kind }.associateWith(view::pills))
        }
        assertNull(RevealedWorld(world, world.seq, walk.pack).pcOf(world.seq))
    }

    /** One line, a question whose only option sets [SAID] and answers with a line, and one last line. */
    private fun question(): Pair<TitlePack, EpisodePack> {
        val (title, sample) = sample()
        val thread =
            title.cast.threads
                .first()
        val peer = thread.members.first { it != World.start(title, sample).player }
        val say = { text: String -> Op.Say(peer, Body.Text(text)) }
        val yes = OptionDef("Yes", result = ChoiceResult.RIGHT, flags = listOf(SAID), outcome = listOf(say("Two")))
        val ask = InteractionDef(Presentation.REPLY, null, Resolution.COMMIT, "", null, listOf(yes))
        val ops =
            listOf(Op.Enter(OpContext.InThread(thread.id)), say("One"), Op.Ask(NONE), say("Three"), Op.Lock("", true))
        return title to EpisodePack(sample.header, ops, listOf(ask))
    }

    @Test
    fun aFlagCountsAfterTheRowThatCameBeforeTheAnswer() {
        val (title, pack) = question()
        val index = SessionStoryIndex()
        val opening = Vm.run(pack, World.start(title, pack, Carry(flags = persistentSetOf(CARRIED))))
        index.begin(PLAYBACK, opening, null)
        assertNull(RevealedWorld(opening.world, ONE, pack, index.rows).setAt(SAID))
        val end = assertNotNull(Vm.apply(pack, opening.world, Input.Choose(NONE, NONE)).getOrNull()).also(index::append)
        val view = RevealedWorld(end.world, end.world.seq, pack, index.rows)
        assertEquals(ONE, view.setAt(SAID))
        assertEquals(NONE, view.setAt(CARRIED))
        assertNull(view.setAt(FlagId("NEVER")))
        assertNull(RevealedWorld(end.world, NONE, pack, index.rows).setAt(SAID))
        // The last visible row here comes from the option. The script itself had come as far as the row before it.
        val lines = (ONE..end.world.seq).filter { view.answerOf(it) != null }
        assertEquals(setOf(Input.Choose(NONE, NONE)), lines.map(view::answerOf).toSet())
        val inside = RevealedWorld(end.world, lines.last(), pack, index.rows)
        assertNull(inside.pcOf(lines.last()))
        assertEquals(ONE, inside.reached)
        assertEquals(LAST, view.reached)
        // The question itself writes no row. It counts from the first row after it, once that is visible.
        assertNull(RevealedWorld(opening.world, ONE, pack, index.rows).playedAt(LAST.dec()))
        assertEquals(ONE.inc(), view.playedAt(LAST.dec()))
        assertEquals(end.world.seq, view.playedAt(LAST))
        assertNull(view.playedAt(pack.ops.size))
    }

    @Test
    fun everyFrameOfASessionBringsItsRowsAndAReopenedOneBringsTheSame() {
        SaveRig(AtomicStore(MemoryFileSpace())).use { rig ->
            val session = rig.open()
            rig.time.observe(session.state) { frame ->
                assertNull(frame.view.pcOf(frame.view.revealed.inc()))
            }
            repeat(ATTEND) {
                rig.time.advanceUntilIdle()
                val screen = session.state.value.director
                val notice = screen.notices.lastOrNull()
                if (screen.locked) {
                    session.intent(Intent.Unlock(notice))
                } else if (notice != null) {
                    session.intent(Intent.Focus(notice.context))
                }
            }
            rig.time.advanceUntilIdle()
            val before = session.state.value.view
            val pcs = (ONE..before.revealed).map(before::pcOf)
            assertTrue(pcs.any { it != null })
            assertEquals(pcs.last { it != null }, before.reached)
            rig.close(session)
            val again = rig.open()
            val after = again.state.value.view
            assertEquals(pcs, (ONE..after.revealed).map(after::pcOf))
            rig.close(again)
        }
    }

    private fun routes(): List<Walk> =
        listOf(ONE, ONE.inc()).flatMap { episode ->
            val (title, pack) = sample(episode = episode)
            val start = World.start(title, pack)
            List(ROUTES) { Walk(title, pack, randomPlay(pack, start, it.toLong())) }
        }

    private fun World.live(): List<Item> =
        (threads.values.flatMap { it.items } + timelines.values.flatten())
            .filter { it.seq > NONE }
            .sortedBy { it.seq }

    private fun Op.wrote(item: Item): Boolean =
        when (this) {
            is Op.Say -> (item as? Item.Bubble)?.body == body
            is Op.Sys -> item is Item.CardEarned || (item as? Item.Pill)?.event == event
            is Op.Narrate -> (item as? Item.Narration)?.beats == beats
            is Op.Scene -> (item as? Item.Narration)?.beats == beats || (item as? Item.SceneHeader)?.place == place
            is Op.Grant -> (item as? Item.PinDrop)?.pin == pin
            else -> false
        }

    /** Everything that the rows can say, one entry past both ends included. */
    private fun StoryRows.all(
        pack: EpisodePack,
        world: World,
    ): List<Any?> =
        persistentListOf<Any?>().addingAll(
            (SEED..world.seq.inc()).map { listOf(pcOf(it), reached(it), answerOf(it)) },
        ) + pack.ops.indices.map(::playedAt) + world.flags.map(::setAt) +
            world.live().filterIsInstance<Item.Pill>().map { pills(it.event.kind) }

    private companion object {
        const val PLAYBACK = 1L
        const val CLOCK = 0L
        const val ROUTES = 8
        const val ATTEND = 4
        const val SEED = -1
        const val NONE = 0
        const val ONE = 1
        const val LAST = 3
        val SAID = FlagId("SAID")
        val CARRIED = FlagId("CARRIED")
    }
}
