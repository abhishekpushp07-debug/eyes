package studio.engine.phone

import studio.engine.MemoryFileSpace
import studio.engine.SamplePacks
import studio.engine.SaveRig
import studio.engine.director.Pace
import studio.engine.perform
import studio.engine.query.localToolOptions
import studio.engine.query.lockView
import studio.engine.query.recordedToolMisses
import studio.engine.save.AtomicStore
import studio.engine.session.Intent
import studio.engine.session.TitleSession
import studio.engine.vm.Input
import studio.engine.world.Item
import studio.script.model.ir.OpContext
import studio.script.model.ir.Target
import studio.script.model.story.ExamTable
import studio.script.model.story.LockDef
import studio.script.model.story.PhoneTurns
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The whole road in a running session: what a finger does, what the save keeps, what the story hears. */
@Suppress("MagicNumber") // Story minutes written where they are read.
internal class ExamSessionTest {
    private val sample = ExamSample

    private fun TitleSession.look(target: Target) = intent(Intent.Look(state.value.playback, target))

    private fun TitleSession.exam() = examination(state.value, sample.title)

    @Test
    fun aFirstLookTakesItsMinutesAndASecondOneNone() {
        sample.open(sample.episode()).use { time ->
            val session = time.director
            val playback = session.state.value.playback
            for (thing in listOf(sample.chat, sample.chat, sample.foreign, sample.paper)) {
                time.perform(Intent.Look(playback, thing))
            }
            time.perform(Intent.Look(playback.dec(), sample.sheet))
            val exam = assertNotNull(session.exam())
            assertEquals(listOf(sample.chat to 540, sample.paper to 543), exam.looks.map { it.target to minute(it) })
            assertEquals(35, exam.left)
            assertTrue(session.journal.inputs.none { it is Input.Timeout })
        }
    }

    @Test
    fun aWrongTryOutlivesTheAppAndTheRightCodeIsNotHeld() {
        val episode = sample.episode(lock = sample.lock())
        SaveRig(
            AtomicStore(MemoryFileSpace()),
            sample.title.manifest.id,
            SamplePacks {
                _,
                _,
                ->
                sample.title to episode
            },
        ).use { rig ->
            val first = rig.atTheLock()
            for (code in listOf("0000", "0000", "0001", ExamSample.RIGHT)) first.look(Target.Text(code))
            rig.time.advance(0)
            val before = assertNotNull(first.lockView(first.state.value))
            assertEquals(listOf("0000", "0001"), before.tried.toList())
            rig.close(first)
            val second = rig.atTheLock()
            assertEquals(before, second.lockView(second.state.value))
            assertEquals(
                2,
                second.state.value
                    .recordedToolMisses()
                    .values
                    .single(),
            )
            assertEquals(8, second.exam()?.spent)
        }
    }

    @Test
    fun aWrongCodeThatTheWriterHasAnAnswerForCostsTheSame() {
        for (way in listOf(Input.Submit(LOCK, Target.Text(ExamSample.GUESS)), Input.Choose(LOCK, GUESSED))) {
            sample.open(sample.episode(lock = sample.lock())).use { time ->
                val session = time.director
                val before = session.journal.inputs.size
                session.playFrom(session.state.value, way) { taken, _ -> assertTrue(taken) }
                time.advanceUntilIdle()
                val tried =
                    session.state.value.looks
                        .map { it.target.triedAt(sample.lock()) }
                assertEquals(listOf<String?>(ExamSample.GUESS), tried, "$way")
                assertEquals(before + 1, session.journal.inputs.size)
            }
        }
    }

    /** One mistake, two spellings of it: the reason in the list is the same that he has typed already. */
    @Test
    fun whoeverHasTypedACodeDoesNotPayForItsReasonAgain() {
        sample.open(sample.episode(lock = sample.lock())).use { time ->
            val session = time.director
            time.perform(Intent.Look(session.state.value.playback, Target.Text(ExamSample.OTHER_GUESS)))
            session.playFrom(session.state.value, Input.Choose(LOCK, GUESSED)) { taken, _ -> assertTrue(taken) }
            time.advanceUntilIdle()
            assertEquals(1, session.state.value.looks.size)
        }
    }

    /** Nobody hands a phone over in such a title, and still the third wrong code must bring the reasons. */
    @Test
    fun threeWrongCodesBringTheReasonsOnTheOnlyPhoneToo() {
        val folder = sample.episode(lock = sample.lock(before = LockDef.Door.Folder("zip")))
        val plain = folder.withTables(folder.tables - PhoneTurns.TABLE.name - ExamTable.TABLE.name)
        val title = sample.title.copy(tables = emptyMap())
        SaveRig(AtomicStore(MemoryFileSpace()), title.manifest.id, SamplePacks { _, _ -> title to plain }).use { rig ->
            val first = rig.atTheLock()
            for (code in listOf("0000", "0000", "0001")) first.look(Target.Text(code))
            rig.time.advance(0)
            assertEquals(emptyList(), first.reasons())
            rig.close(first)
            val second = rig.atTheLock()
            assertEquals(2, second.lockView(second.state.value)?.misses)
            second.look(Target.Text("0002"))
            rig.time.advance(0)
            assertEquals(listOf("Down the middle", "Four times one"), second.reasons())
        }
    }

    private fun TitleSession.reasons(): List<String> {
        val frame = state.value
        return localToolOptions(frame, frame.recordedToolMisses()[LOCK] ?: 0, 0).map { it.label }
    }

    /** Yesterday's wrong code is a wrong code again: it takes its minutes and counts, although the save knows it. */
    @Test
    fun theSameWrongCodeCountsAgainInTheNextEpisode() {
        val packs = SamplePacks { _, number -> sample.title to sample.episode(lock = sample.lock(), number = number) }
        SaveRig(AtomicStore(MemoryFileSpace()), sample.title.manifest.id, packs).use { rig ->
            val session = rig.atTheLock()
            for (number in listOf(1, 2)) {
                assertEquals(number, session.state.value.episode.episode)
                val before = session.state.value.looks.size
                session.intent(Intent.Play(Input.Choose(LOCK, GUESSED)))
                rig.goOn(session)
                val looks =
                    session.state.value.looks
                        .drop(before)
                assertEquals(
                    listOf(number to sample.lock().wrongTry(ExamSample.GUESS)),
                    looks.map {
                        it.episode to
                            it.target
                    },
                )
                session.intent(Intent.Play(Input.Choose(LOCK.inc(), 0)))
                rig.goOn(session)
                session.intent(Intent.StartEpisode(number.inc()))
                rig.goOn(session)
            }
        }
    }

    @Test
    fun nothingThatTheOwnerCouldNoticeIsTaken() {
        sample.open(sample.episode()).use { time ->
            val session = time.director
            val frame = session.state.value
            val chat = OpContext.InThread(sample.chat.id)
            val last = frame.view.items(chat).last { it is Item.Bubble }
            time.perform(Intent.Focus(chat))
            time.perform(Intent.Read(chat.id, last.seq, frame.playback))
            assertNull(session.state.value.readThrough[chat.id])
        }
    }

    @Test
    fun theStoryHearsOfTheTimeOnlyWhenItIsOver() {
        sample.open(sample.episode(sample.exam(minutes = 3))).use { time ->
            val session = time.director
            val answers = mutableListOf<Boolean>()
            val end = Input.Timeout(assertNotNull(session.state.value.interaction).index)

            fun finish() {
                session.playFrom(session.state.value, end) { taken, _ -> answers += taken }
                time.advanceUntilIdle()
            }
            finish()
            time.perform(Intent.Look(session.state.value.playback, sample.chat))
            assertTrue(assertNotNull(session.exam()).over)
            finish()
            assertEquals(listOf(false, true), answers)
            assertEquals(1, session.journal.inputs.count { it is Input.Timeout })
        }
    }

    private fun SaveRig.atTheLock(): TitleSession =
        open().also { session ->
            session.intent(Intent.SetPace(Pace.INSTANT))
            goOn(session)
        }

    private fun minute(entry: Examination.Seen) = (entry.at.epochMinute - sample.at(0).epochMinute).toInt()

    private companion object {
        const val LOCK = 0
        const val GUESSED = 1
    }
}
