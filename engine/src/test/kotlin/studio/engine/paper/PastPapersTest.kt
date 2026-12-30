package studio.engine.paper

import kotlinx.coroutines.launch
import studio.engine.MemoryFileSpace
import studio.engine.SamplePacks
import studio.engine.SaveRig
import studio.engine.director.Pace
import studio.engine.save.AtomicStore
import studio.engine.session.Intent
import studio.engine.session.SessionStatus
import studio.engine.session.TitleSession
import studio.engine.sitting.Room
import studio.engine.sitting.SittingReader
import studio.engine.sitting.chair
import studio.engine.sitting.claimNotes
import studio.engine.sitting.closed
import studio.engine.sitting.desk
import studio.engine.sitting.enter
import studio.engine.sitting.line
import studio.engine.sitting.nell
import studio.engine.sitting.register
import studio.engine.sitting.says
import studio.engine.sitting.sitting
import studio.engine.vm.Input
import studio.kernel.PinId
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.FileDirectory
import studio.script.model.ir.FileOrigin
import studio.script.model.ir.FileVisibility
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.OptionDef
import studio.script.model.ir.PinDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.ir.Target
import studio.script.model.story.Sitting
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** A finished episode is kept without its operations, pins and notes. Its papers are written before those go. */
internal class PastPapersTest {
    private val pin = PinId("P01")
    private val ticket = PinId("P02")
    private val ops =
        listOf(
            enter(desk),
            says(nell, "I will be there.", "09:00"),
            Op.Grant(pin),
            says(nell, "I closed at six.", "10:01"),
            says(chair, "Look at this.", "10:02"),
            Op.Ask(ASK),
            says(chair, "Go on.", "10:05"),
            Op.Ask(ASK_AGAIN),
            says(chair, "Enough.", "10:06"),
            Op.Lock("End", true),
        )
    private val cut = Target.Against(closed, Target.Pin(pin))
    private val shown = Target.Against(closed, Target.Line(register, SECOND_LINE))
    private val exhibit =
        InteractionDef(
            Presentation.TOOL,
            "exhibit",
            Resolution.COMMIT,
            "Which?",
            null,
            listOf(OptionDef("Shown", targets = listOf(cut, shown))),
        )
    private val moves =
        listOf(
            ASK,
            ASK_AGAIN,
        ).map { Sitting.Move(line(ops.indexOf(Op.Ask(it))), Sitting.MoveKind.EXHIBIT) }
    private val room =
        Room(
            ops,
            listOf(exhibit, exhibit),
            notes = listOf(ASK, ASK_AGAIN).associate { "choice.${ops.indexOf(Op.Ask(it))}" to claimNotes },
            pins = mapOf(pin.value to "message(desk, 09:00, \"I will\")"),
            sittings = mapOf("first" to sitting(FROM, ops.lastIndex, moves)),
        )

    /** Two more evenings on which nothing is written. */
    private val packs =
        SamplePacks { _, episode ->
            val header = room.pack.header.copy(episode = episode)
            val quiet = EpisodePack(header, listOf(enter(desk), says(chair, "Another day."), Op.Lock("End", true)))
            room.title to (if (episode == FIRST) room.pack else quiet).withHashes()
        }

    private fun WrittenPaper.words() = lines.map { listOf(it.mark, it.by, it.called, it.at, it.struck, it.text) }

    private fun SaveRig.play(
        session: TitleSession,
        vararg answers: Input,
    ) {
        for (intent in listOf(
            Intent.Unlock(),
            Intent.SetPace(Pace.INSTANT),
            Intent.Focus(OpContext.InThread(desk)),
        )) {
            session.intent(intent)
        }
        time.advanceUntilIdle()
        for (answer in answers) {
            session.intent(Intent.Play(answer))
            time.advanceUntilIdle()
        }
        assertEquals(SessionStatus.EPISODE_ENDED, session.state.value.status)
    }

    private fun SaveRig.past(session: TitleSession): List<WrittenPaper> {
        var papers = emptyList<WrittenPaper>()
        time.scope.launch { papers = session.pastPapers(session.state.value) }
        time.advance(NOW)
        return papers
    }

    /** What he saw when the first episode ended, and what is found of it two episodes and two restarts later. */
    private fun remembered(vararg answers: Input): Pair<WrittenPaper, WrittenPaper> =
        SaveRig(AtomicStore(MemoryFileSpace()), source = packs).use { rig ->
            val first = rig.open()
            // The phone tells the names of the files only while he plays, so the reader is there from the beginning.
            val reader = SittingReader(first)
            first.intent(Intent.Unlock())
            rig.time.advance(NOW)
            reader.papers(first.state.value)
            rig.play(first, *answers)
            val seen = reader.papers(first.state.value).single()
            assertNull(first.revealedFiles(first.state.value))
            assertEquals(room.title.files, first.filesAt(first.state.value.view))
            rig.close(first)
            val second = rig.open()
            second.intent(Intent.StartEpisode(FIRST.inc()))
            rig.play(second)
            rig.close(second)
            val third = rig.open()
            third.intent(Intent.StartEpisode(FIRST.inc().inc()))
            rig.play(third)
            val found = rig.past(third).single()
            rig.close(third)
            seen to found
        }

    @Test
    fun aRecordOfAFinishedEpisodeKeepsEveryWordAfterARestart() {
        val (seen, found) = remembered(Input.Submit(ASK, shown), Input.Submit(ASK_AGAIN, cut))
        val put = listOf("Register, “Closed at eight”", "Pin P01").map { "$it · put to “I closed at six.”" }
        assertEquals(listOf("D-1", "D-2").zip(put), found.lines.filter { it.mark != null }.map { it.mark to it.text })
        assertEquals(seen.words(), found.words())
        assertEquals(seen.episode to seen.title, found.episode to found.title)
    }

    /** Such a save says which option he took and not which of its papers. The first one stands in its place. */
    @Test
    fun aSaveThatKnowsOnlyTheOptionGivesARecordToo() {
        val (seen, found) = remembered(Input.Choose(ASK, ASK), Input.Submit(ASK_AGAIN, shown))
        assertEquals("Pin P01 · put to “I closed at six.”", found.lines.first { it.mark != null }.text)
        assertEquals(seen.words(), found.words())
    }

    /** On the first evening a line brings him the register, or a pin does. On the second he lays it before the bench. */
    @Test
    fun aPaperOfAnEarlierEveningKeepsItsNameInTheRecord() {
        val season = room.pack.header.season
        val line = FileVisibility.AtAnchor(FileOrigin(season, FIRST), FIRST)
        for (brought in listOf(line, FileVisibility.Granted(ticket, season))) {
            SaveRig(AtomicStore(MemoryFileSpace()), source = hearingOnTheSecond(brought)).use { rig ->
                val session = rig.open()
                val reader = SittingReader(session)
                rig.play(session)
                session.intent(Intent.StartEpisode(FIRST.inc()))
                rig.play(session, Input.Submit(ASK, shown), Input.Submit(ASK_AGAIN, cut))
                val seen = reader.papers(session.state.value).single()
                val put = "Register, “Closed at eight” · put to “I closed at six.”"
                assertEquals(put, seen.lines.first { it.mark != null }.text, "when the evening has ended, $brought")
                session.intent(Intent.StartEpisode(FIRST.inc().inc()))
                rig.time.advance(NOW)
                assertEquals(seen.words(), rig.past(session).single().words(), "on the next, $brought")
            }
        }
    }

    private fun hearingOnTheSecond(brought: FileVisibility): SamplePacks {
        val directory = checkNotNull(room.title.files)
        val files = directory.files.map { it.copy(visibleFrom = brought) }
        val title = room.title.copy(files = FileDirectory(directory.folders, files))
        val home = "doc.${room.pack.header.season.value}.$FIRST."
        val direction = room.pack.direction.mapKeys { (key) -> key.replace("doc.", home) }
        val gift = listOf(enter(desk), says(chair, "Another day."), Op.Grant(ticket), Op.Lock("End", true))
        return SamplePacks { _, episode ->
            val header = room.pack.header.copy(episode = episode)
            val pins = room.pack.pins + PinDef(ticket, "", "")
            val quiet = EpisodePack(header, gift, pins = pins)
            val hearing = room.pack.run { EpisodePack(header, ops, interactions, pins = pins, direction = direction) }
            title to (if (episode == FIRST) quiet else hearing).withHashes()
        }
    }

    private companion object {
        const val NOW = 0L
        const val FIRST = 1
        const val ASK = 0
        const val ASK_AGAIN = 1
        const val SECOND_LINE = 2
        const val FROM = 3
    }
}
