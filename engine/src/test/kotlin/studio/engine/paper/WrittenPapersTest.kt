package studio.engine.paper

import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import studio.engine.MemoryFileSpace
import studio.engine.SamplePacks
import studio.engine.SaveRig
import studio.engine.director.Pace
import studio.engine.save.AtomicStore
import studio.engine.session.Intent
import studio.engine.session.PackSource
import studio.engine.session.TitleSession
import studio.engine.sitting.Room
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
import studio.engine.world.EpisodeKey
import studio.kernel.Outcome
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.ir.Target
import studio.script.model.story.Sitting
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotSame

/** The files app may ask at any time: while the sitting runs, behind a locked screen, and evenings later. */
internal class WrittenPapersTest {
    private val put = "Register, “Closed at eight” · put to “I closed at six.”"
    private val proof = Target.Against(closed, Target.Line(register, SECOND_LINE))
    private val ops =
        listOf(
            enter(desk),
            says(chair, "Sit down.", "10:00"),
            says(nell, "I closed at six.", "10:01"),
            Op.Ask(ASK),
            says(chair, "Go on.", "10:05"),
            Op.Lock("End", true),
        )
    private val exhibit =
        InteractionDef(
            Presentation.TOOL,
            "exhibit",
            Resolution.COMMIT,
            "Which?",
            null,
            listOf(OptionDef("Shown", targets = listOf(proof))),
        )
    private val asked = ops.indexOf(Op.Ask(ASK))
    private val room =
        Room(
            ops,
            listOf(exhibit),
            notes = mapOf("choice.$asked" to claimNotes),
            sittings =
                mapOf(
                    "first" to
                        sitting(FIRST, ops.lastIndex, listOf(Sitting.Move(line(asked), Sitting.MoveKind.EXHIBIT))),
                ),
        )

    /** Every evening has a sitting of its own. */
    private val packs =
        SamplePacks { _, episode ->
            val header = room.pack.header.copy(episode = episode)
            room.title to EpisodePack(header, ops, room.pack.interactions, direction = room.pack.direction).withHashes()
        }

    private fun List<WrittenPaper>.words() =
        map { paper ->
            paper.episode.episode to
                paper.lines.map { listOf(it.mark, it.by, it.at, it.text) }
        }

    private fun SaveRig.sitDown(session: TitleSession) {
        for (intent in listOf(
            Intent.Unlock(),
            Intent.SetPace(Pace.INSTANT),
            Intent.Focus(OpContext.InThread(desk)),
        )) {
            session.intent(intent)
        }
        time.advanceUntilIdle()
    }

    private fun SaveRig.lay(session: TitleSession) {
        session.intent(Intent.Play(Input.Submit(ASK, proof)))
        time.advanceUntilIdle()
    }

    private fun SaveRig.earlier(session: TitleSession): List<WrittenPaper> {
        var papers = emptyList<WrittenPaper>()
        time.scope.launch { papers = WrittenPapers(session).earlier(session.state.value) }
        time.advance(NOW)
        return papers
    }

    @Test
    fun theRecordLiesInTheFilesFromItsFirstLineAndBehindALockedScreen() =
        SaveRig(AtomicStore(MemoryFileSpace()), source = packs).use { rig ->
            val session = rig.open()
            val papers = WrittenPapers(session)
            assertEquals(emptyList(), papers.now(session.state.value))
            rig.sitDown(session)
            assertEquals(
                listOf("Sit down.", "I closed at six."),
                papers
                    .now(session.state.value)
                    .single()
                    .lines
                    .map { it.text },
            )
            rig.lay(session)
            val seen = papers.now(session.state.value).words()
            assertEquals(
                put,
                seen
                    .single()
                    .second
                    .first { it.first() != null }
                    .last(),
            )
            rig.close(session)
            val again = rig.open()
            assertEquals(seen, WrittenPapers(again).now(again.state.value).words())
            assertEquals(emptyList(), rig.earlier(again))
            rig.close(again)
        }

    @Test
    fun everyFinishedEveningKeepsItsRecordTheNewestFirst() =
        SaveRig(AtomicStore(MemoryFileSpace()), source = packs).use { rig ->
            val seen =
                listOf(FIRST, SECOND).map { episode ->
                    val session = rig.open()
                    if (episode > FIRST) session.intent(Intent.StartEpisode(episode))
                    rig.sitDown(session)
                    rig.lay(session)
                    WrittenPapers(session).now(session.state.value).also { rig.close(session) }
                }
            val third = rig.open()
            third.intent(Intent.StartEpisode(THIRD))
            rig.sitDown(third)
            assertEquals(listOf(THIRD), WrittenPapers(third).now(third.state.value).map { it.episode.episode })
            assertEquals(seen.reversed().flatten().words(), rig.earlier(third).words())
            rig.close(third)
        }

    /** He opens a chat while the phone is still reading what he wrote on the evenings before. */
    @Test
    fun theStoryMovesOnWhileTheSaveIsRead() {
        var whileReading: suspend () -> Unit = {}
        val slow =
            object : PackSource by packs {
                override suspend fun episode(key: EpisodeKey): Outcome<EpisodePack> {
                    if (key.episode == FIRST) whileReading()
                    return packs.episode(key)
                }
            }
        SaveRig(AtomicStore(MemoryFileSpace()), source = slow).use { rig ->
            val first = rig.open()
            rig.sitDown(first)
            rig.lay(first)
            val old = first.state.value
            val seen = WrittenPapers(first).now(old)
            rig.close(first)
            val second = rig.open()
            second.intent(Intent.StartEpisode(SECOND))
            rig.time.advance(NOW)
            val before = second.state.value
            whileReading = {
                whileReading = {}
                second.intent(Intent.Unlock())
                while (second.state.value === before) delay(A_MOMENT)
            }
            val papers = WrittenPapers(second)
            var found = emptyList<WrittenPaper>()
            rig.time.scope.launch { found = papers.earlier(before) }
            rig.time.advanceUntilIdle()
            assertNotSame(before, second.state.value)
            assertEquals(seen.words(), found.words())
            rig.time.scope.launch { found = WrittenPapers(second).earlier(old) }
            rig.time.advanceUntilIdle()
            assertEquals(emptyList(), found, "a frame of another evening asks for nothing")
            rig.close(second)
        }
    }

    private companion object {
        const val A_MOMENT = 1L
        const val ASK = 0
        const val FIRST = 1
        const val SECOND = 2
        const val THIRD = 3
        const val SECOND_LINE = 2
        const val NOW = 0L
    }
}
