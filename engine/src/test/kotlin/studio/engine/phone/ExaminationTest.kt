package studio.engine.phone

import kotlinx.collections.immutable.persistentListOf
import studio.engine.director.TimePolicy
import studio.engine.perform
import studio.engine.session.Intent
import studio.engine.session.SessionState
import studio.engine.vm.Input
import studio.kernel.StoryClock
import studio.kernel.StoryInstant
import studio.script.model.ir.Target
import studio.script.model.story.Exam
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@Suppress("MagicNumber") // Story minutes written where they are read.
internal class ExaminationTest {
    private val sample = ExamSample
    private val since = StoryInstant(1_000)

    private fun terms(
        given: Int?,
        spent: Int,
    ) = Examination(Exam(sample.spare), since, given, spent, persistentListOf(), locked = false)

    private fun SessionState.after(vararg things: Target): Examination? =
        examination(sample.title, things.map { sample.look(this, it) })

    @Test
    fun theClockOnTheTableWalksWithTheLooksAndThePurseNeverOwes() {
        val open = terms(40, 39)
        assertEquals(1, open.left)
        assertFalse(open.over)
        assertEquals(StoryInstant(1_039), open.now)
        val last = terms(40, 42)
        assertEquals(0, last.left)
        assertTrue(last.over)
        assertNull(terms(null, 500).left)
        assertFalse(terms(null, 500).over)
    }

    @Test
    fun looksAndWrongTriesComeOutOfOnePurse() {
        val lock = sample.lock(minutes = 9)
        sample.open(sample.episode(sample.exam(minutes = 12), lock)).use { time ->
            val frame = time.director.state.value
            val fresh = assertNotNull(frame.after())
            assertEquals(
                listOf<Any?>(sample.at(540), 12, 0, true),
                listOf(fresh.since, fresh.given, fresh.spent, fresh.locked),
            )
            val used = assertNotNull(frame.after(lock.wrongTry("0000"), sample.picture))
            assertEquals(listOf(10, 2), listOf(used.spent, used.left))
            assertEquals(sample.at(550), used.now)
            val gone = assertNotNull(frame.after(lock.wrongTry("0000"), sample.picture, sample.chat))
            assertEquals(listOf(13, 0), listOf(gone.spent, gone.left))
            assertTrue(gone.over)
        }
    }

    @Test
    fun aSlowerPaceGivesThreeTimesTheMinutesAndNoPaceNeverEndsIt() {
        sample.open(sample.episode(sample.exam(minutes = 40))).use { time ->
            val frame = time.director.state.value

            fun given(pace: TimePolicy) = frame.copy(director = frame.director.copy(timePolicy = pace)).after()?.given
            assertEquals(listOf(40, 40, 40), TimePolicy.entries.map(::given), "Looks spend it, not time")
        }
        sample.open(sample.episode(sample.exam(minutes = null))).use { time ->
            assertNull(
                assertNotNull(
                    time.director.state.value
                        .after(sample.chat),
                ).left,
            )
        }
    }

    @Test
    fun theLastMinuteAnswersTheWaitingQuestionOnce() {
        sample.open(sample.episode(sample.exam(minutes = 3))).use { time ->
            val frame = time.director.state.value
            assertNull(frame.examTimeout(frame.after()))
            assertNull(frame.examTimeout(null))
            assertEquals(Input.Timeout(0), frame.examTimeout(frame.after(sample.chat)))
        }
        val unmarked = sample.episode(sample.exam(minutes = 3), fields = emptyMap())
        sample.open(unmarked).use { time ->
            val frame = time.director.state.value
            assertNull(frame.examTimeout(frame.after(sample.chat)), "The writer lets this question wait")
        }
    }

    /** The own phone comes back with a question of its own. Nothing of the examination is left but the log. */
    @Test
    fun itBeginsAndEndsWithThePhoneAndTheNextOneHasItsOwnPurse() {
        sample.open(sample.episode()).use { time ->
            val before = time.director.state.value
            val log = listOf(sample.look(before, sample.chat))
            assertEquals(3, before.examination(sample.title, log)?.spent)
            time.perform(Intent.Play(Input.Choose(0, 0)))
            val after = time.director.state.value
            assertEquals(sample.own, Phones.inHand(after)?.phone)
            assertNull(after.examination(sample.title, log))
            assertNull(after.examTimeout(after.examination(sample.title, log)))
        }
        sample.open(sample.episode()).use { time ->
            val frame = time.director.state.value
            val earlier = sample.look(frame, sample.chat).copy(since = 1)
            val yesterday = sample.look(frame, sample.chat).copy(episode = 7)
            assertEquals(0, frame.examination(sample.title, listOf(earlier, yesterday))?.spent)
        }
    }

    /** No row says since when a phone lies in his hand that he had when the evening began. The first minute of the evening does. */
    @Test
    fun aPhoneThatWasThereFromTheBeginningHasTheHourOfTheEvening() {
        for ((written, minute) in listOf(StoryClock(525) to 525, null to 0)) {
            sample.open(sample.episode().withFirstAuthoredTime(written)).use { time ->
                val view = time.director.state.value.view
                assertEquals(sample.at(minute), view.start(Phones.hands(view).first()))
            }
        }
    }

    @Test
    fun theDoorOpensForTheRightCodeOnly() {
        val lock = sample.lock()
        for ((option, open) in listOf(0 to true, 1 to false)) {
            sample.open(sample.episode(lock = lock)).use { time ->
                assertFalse(
                    time.director.state.value
                        .opened(lock),
                )
                time.perform(Intent.Play(Input.Choose(0, option)))
                assertEquals(
                    open,
                    time.director.state.value
                        .opened(lock),
                )
            }
        }
    }

    @Test
    fun aPhoneWithoutTermsIsNoExamination() {
        val other = sample.episode(Exam(sample.own, minutes = 5))
        sample.open(other).use {
            assertNull(
                it.director.state.value
                    .after(),
            )
        }
    }
}
