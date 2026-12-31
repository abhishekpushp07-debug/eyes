package studio.engine.query

import kotlinx.collections.immutable.persistentMapOf
import studio.engine.perform
import studio.engine.phone.ExamSample
import studio.engine.phone.Look
import studio.engine.phone.examination
import studio.engine.phone.looked
import studio.engine.phone.opened
import studio.engine.phone.wrongTry
import studio.engine.session.Intent
import studio.engine.session.SessionState
import studio.engine.vm.Input
import studio.script.model.ir.Target
import studio.script.model.story.Exam
import studio.script.model.story.LockDef
import studio.script.model.story.LockPad
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@Suppress("MagicNumber") // Story minutes and counts written where they are read.
internal class LockViewTest {
    private val sample = ExamSample
    private val lock = sample.lock()

    private fun SessionState.tried(vararg codes: String): List<Look> =
        codes.map { sample.look(this, lock.wrongTry(it)) }

    @Test
    fun theLockShowsHowToTypeAndWhatWasWrong() {
        sample.open(sample.episode(lock = lock)).use { time ->
            val frame = time.director.state.value
            val view = assertNotNull(frame.lockView(frame.tried("0000", "4321", "0000")))
            assertEquals(lock.pad, view.pad)
            assertEquals(4, view.minutes)
            assertEquals(listOf("0000", "4321"), view.tried.toList())
            assertEquals(2, view.misses)
            assertEquals(LockDef.Door.Phone(sample.spare), view.before)
        }
    }

    @Test
    fun neitherTheViewNorItsTextHoldsACode() {
        sample.open(sample.episode(lock = lock)).use { time ->
            val frame = time.director.state.value
            val view = assertNotNull(frame.lockView(frame.tried("0000")))
            assertFalse(ExamSample.RIGHT in view.tried)
            for (code in listOf(ExamSample.RIGHT, ExamSample.GUESS, "0000")) assertFalse(code in view.toString())
        }
    }

    @Test
    fun aPatternNeverSaysHowLongItIs() {
        val drawn = lock.copy(pad = LockPad(LockPad.Kind.PATTERN, 7, emptyList()))
        sample.open(sample.episode(lock = drawn)).use { time ->
            val pad =
                assertNotNull(
                    time.director.state.value
                        .lockView(emptyList()),
                ).pad
            assertEquals(LockPad.SHORTEST, pad.length)
            assertTrue(pad.takes("1236547"))
        }
    }

    @Test
    fun anotherLockAndAnotherEpisodeCountTheirOwnTries() {
        sample.open(sample.episode(lock = lock)).use { time ->
            val frame = time.director.state.value
            val elsewhere = sample.look(frame, lock.copy(id = "drawer").wrongTry("0000"))
            val earlier = sample.look(frame, lock.wrongTry("0000")).copy(episode = 7)
            assertEquals(0, frame.lockView(listOf(elsewhere, earlier))?.misses)
        }
    }

    /** The count comes out of the save, so three misses are three misses, whatever happened to the app between them. */
    @Test
    fun theTriesInTheSaveCountForTheListOfReasons() {
        sample.open(sample.episode(lock = lock)).use { time ->
            val frame = time.director.state.value
            val none = persistentMapOf<Int, Int>()
            assertEquals(none, none.withTries(frame, emptyList()))
            assertEquals(mapOf(0 to 2), none.withTries(frame, frame.tried("0000", "4321")))
            assertEquals(mapOf(0 to 3), persistentMapOf(0 to 1).withTries(frame, frame.tried("0000", "4321")))
        }
    }

    /** The pad says what a mistake costs. Where the clock takes nothing it must not say that it does. */
    @Test
    fun aTryHasAPriceOnlyWhereSomebodyCountsTheMinutes() {
        val prices =
            listOf(sample.exam(minutes = 40), sample.exam(minutes = null), Exam(sample.own, 40)).map { exam ->
                sample.open(sample.episode(exam, lock)).use { time ->
                    time.director.state.value
                        .lockView(emptyList())
                        ?.minutes
                }
            }
        assertEquals(listOf<Int?>(4, 0, 0), prices)
    }

    /** A folder on the player's own phone. Nobody counts his minutes there, but his tries are kept. */
    @Test
    fun aLockWithoutAnExaminationKeepsItsTriesToo() {
        val folder = sample.lock(before = LockDef.Door.Folder("zip"))
        val mine = sample.episode(Exam(sample.own), folder)
        sample.open(mine).use { time ->
            val frame = time.director.state.value
            assertNull(frame.examination(sample.title, emptyList()))
            val typed = Target.Text("0000")
            val wrong = assertNotNull(sample.contents(frame).looked(emptyList(), typed))
            val kept = listOf(sample.look(frame, wrong))
            assertNull(sample.contents(frame).looked(kept, typed))
            assertEquals(1, frame.lockView(kept)?.misses)
        }
    }

    @Test
    fun onlyTheWaitingQuestionOfALockHasAPad() {
        sample.open(sample.episode(lock = null)).use {
            assertNull(
                it.director.state.value
                    .lockView(emptyList()),
            )
        }
        sample.open(sample.episode(lock = lock)).use { time ->
            val session = time.director
            val frame = session.state.value
            assertNotNull(session.lockView(frame))
            assertNull(session.lockView(frame.copy()))
            time.perform(Intent.Play(Input.Choose(0, 0)))
            assertNull(session.lockView(session.state.value))
        }
    }

    /** The third miss opens the list. Each line names a reason, and only the lines that type a code can be chosen. */
    @Test
    fun afterThreeMissesTheReasonsAppear() {
        sample.open(sample.episode(lock = lock)).use { time ->
            val session = time.director
            val frame = session.state.value
            assertTrue(session.localToolOptions(frame, 2, 0).isEmpty())
            val rows = session.localToolOptions(frame, 3, 0)
            assertEquals(listOf("Down the middle", "Four times one"), rows.map { it.label })
            val receipts = mutableListOf<Boolean>()
            assertTrue(session.confirmLocalToolOption(frame, rows.first(), 3, 0, receipts::add))
            time.advanceUntilIdle()
            assertEquals(listOf(true), receipts)
            assertTrue(session.state.value.opened(lock))
        }
    }

    /** A line of the list that this pad cannot type would be a key without a lock. */
    @Test
    fun onlyWhatThePadCanTypeIsACode() {
        sample.open(sample.episode(lock = lock)).use { time ->
            val frame = time.director.state.value
            val typed = listOf(ExamSample.RIGHT, "0000", "25", "25800", "abcd").map(Target::Text)
            assertEquals(listOf(true, true, false, false, false), typed.map(frame::acceptsCode))
            assertFalse(frame.acceptsCode(sample.paper))
        }
    }

    /** The journal keeps the option. What the player typed is nowhere in it. */
    @Test
    fun aTypedCodeOpensTheLockAndAWrongOneIsHandedToTheScreen() {
        sample.open(sample.episode(lock = lock)).use { time ->
            val session = time.director
            val missed = mutableListOf<SessionState>()

            fun type(code: String) =
                session.submitAnswer(session.state.value, Input.Submit(0, Target.Text(code)), missed::add)
            assertTrue(type("0000"))
            time.advanceUntilIdle()
            assertEquals(1, missed.size)
            assertTrue(session.journal.inputs.isEmpty())
            assertTrue(type(ExamSample.RIGHT))
            time.advanceUntilIdle()
            assertTrue(session.state.value.opened(lock))
            assertFalse(ExamSample.RIGHT in session.state.value.toString())
        }
    }
}
