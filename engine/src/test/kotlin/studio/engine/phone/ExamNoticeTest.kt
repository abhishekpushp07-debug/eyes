package studio.engine.phone

import studio.engine.MemoryFileSpace
import studio.engine.SamplePacks
import studio.engine.SaveRig
import studio.engine.SessionClock
import studio.engine.director.DirectorMode
import studio.engine.director.Pace
import studio.engine.perform
import studio.engine.save.AtomicStore
import studio.engine.session.Intent
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.engine.sessionClock
import studio.engine.vm.Input
import studio.kernel.PhoneId
import studio.script.model.AttentionMode
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.OpContext
import studio.script.model.story.Exam
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

/** Two people write to the phone while it is examined. To open one of their chats costs him minutes, so nothing asks him to. */
@Suppress("MagicNumber") // Minutes and options of the sample, written where they are read.
internal class ExamNoticeTest {
    private val sample = ExamSample
    private val nell = OpContext.InThread(sample.chat.id)
    private val desk = OpContext.InThread(sample.group.id)
    private val mine = OpContext.InThread(sample.foreign.id)

    private val SessionState.waiting get() = director.mode == DirectorMode.WAITING_FOCUS
    private val SessionState.rung get() = director.notices.mapTo(mutableSetOf()) { it.context }

    /** Reads what came on his own phone, takes up the other one, and touches nothing on it. */
    private fun held(
        pack: EpisodePack,
        pace: Pace = Pace.INSTANT,
        look: SessionClock.() -> Unit,
    ) {
        assertEquals(AttentionMode.FOLLOW, sample.title.manifest.attention, "The story waits for its reader elsewhere")
        (sample.title to pack).sessionClock().use { time ->
            time.perform(Intent.SetPace(pace))
            time.perform(Intent.Unlock())
            assertEquals(
                true to setOf<OpContext>(mine),
                time.director.state.value
                    .run { waiting to rung },
            )
            time.perform(Intent.Focus(mine))
            time.perform(Intent.Unlock())
            time.look()
        }
    }

    private fun TitleSession.exam() = assertNotNull(examination(state.value, sample.title))

    @Test
    fun theQuestionComesAndBothMessagesStand() {
        for (pace in listOf(Pace.NORMAL, Pace.INSTANT)) {
            held(sample.episode(again = true), pace) {
                val frame = director.state.value
                assertEquals(DirectorMode.IDLE, frame.director.mode)
                assertEquals(0, frame.interaction?.index)
                assertEquals(setOf<OpContext>(nell, desk), frame.rung)
                assertEquals(0 to 40, director.exam().run { looks.size to left })
                assertEquals(OpContext.InScene, frame.decisionContext, "Nothing leads him into the chat it came with")
            }
        }
    }

    @Test
    fun whoeverOpensOneHimselfReadsItAndTheOtherStands() =
        held(sample.episode(again = true)) {
            perform(Intent.Focus(nell))
            assertEquals(setOf<OpContext>(desk), director.state.value.rung)
            assertEquals(
                0,
                director.state.value.interaction
                    ?.index,
            )
        }

    @Test
    fun onHisOwnPhoneTheStoryWaitsForHimAgain() =
        held(sample.episode()) {
            perform(Intent.Play(Input.Choose(0, 0)))
            perform(Intent.Unlock())
            assertEquals(true to setOf<OpContext>(mine), director.state.value.run { waiting to rung })
        }

    @Test
    fun aPhoneThatNobodyExaminesWaitsAsEver() =
        held(sample.episode(Exam(PhoneId("third")))) {
            assertEquals(true to setOf<OpContext>(nell), director.state.value.run { waiting to rung })
        }

    @Test
    fun bothStandWithTheirWordsWhenTheAppComesBack() {
        val pack = sample.episode(again = true)
        val packs = SamplePacks { _, _ -> sample.title to pack }
        SaveRig(AtomicStore(MemoryFileSpace()), sample.title.manifest.id, packs).use { rig ->
            val first = rig.open()
            for (intent in listOf(Intent.SetPace(Pace.INSTANT), Intent.Unlock(), Intent.Focus(mine), Intent.Unlock())) {
                first.intent(intent)
                rig.time.advance(60_000)
            }
            val before = first.state.value.director.notices
            assertEquals(setOf<OpContext>(nell, desk), first.state.value.rung)
            rig.close(first)
            val second = rig.open()
            rig.time.advance(60_000)
            assertEquals(before, second.state.value.director.notices)
            assertEquals(
                0 to 0,
                second.state.value.interaction
                    ?.index to second.exam().looks.size,
            )
        }
    }
}
