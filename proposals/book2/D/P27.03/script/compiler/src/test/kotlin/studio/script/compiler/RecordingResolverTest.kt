package studio.script.compiler

import kotlin.test.*
import studio.kernel.ThreadId
import studio.script.compiler.resolve.RecordingResolver as R
import studio.script.model.RecordingDef
import studio.script.model.SpeechProfile

class RecordingResolverTest {
    private val context = R.Context(ThreadId("r"), "Room")
    private val line = R.Line("A.", SpeechProfile())
    private val second = R.Line("B C", SpeechProfile(120, 350))

    @Test fun storyGapsAndSpeechScaleTogetherWhileSceneItemsKeepTheirPositions() {
        val steps = listOf(R.Line("before"), R.On, context, line, R.Gap(500), R.Notice(ThreadId("n")),
            second, R.Off(5), R.Line("after"), R.Line("after 2"), R.Line("after 3"),
            R.Notice(ThreadId("n")), R.Scene, R.Line("next"))
        val plan = assertIs<R.Plans>(R.resolve(steps))
        assertEquals(listOf(R.SceneItem(0, false), R.SceneItem(8, true), R.SceneItem(9, true),
            R.SceneItem(10, true), R.SceneItem(11, true), R.SceneItem(13, false)), plan.scene)
        assertEquals(listOf(R.TimingInfo(7, 2500, 5000)), plan.information)
        assertEquals(R.Take(RecordingDef(context.thread, "Room", 5), 1, 7, 5000,
            listOf(R.Mark(3, 0), R.Mark(5, 2300), R.Mark(6, 3000))), plan.takes.single())
    }

    @Test fun sequentialTakesResetTheirOwnPacingAndKeepIndependentMarks() {
        val next = R.Context(ThreadId("s"), "Hall")
        val plan = assertIs<R.Plans>(R.resolve(
            listOf(R.On, context, line, R.Off(), R.Line("after"), R.On, next, second, R.Off(1))))
        assertEquals(listOf(650L, 1000L), plan.takes.map { it.durationMs })
        assertEquals(listOf(R.Mark(2, 0), R.Mark(7, 0)), plan.takes.flatMap { it.marks })
        assertEquals(listOf(R.SceneItem(4, true)), plan.scene)
        assertTrue(plan.information.isEmpty())
    }

    @Test fun compressedStoryTimeDoesNotOverflowOrAdvanceATiedMark() {
        val plan = assertIs<R.Plans>(R.resolve(listOf(R.On, context, R.Gap(Long.MAX_VALUE - 650),
            R.Notice(ThreadId("n")), line, R.Off(1148))))
        val take = plan.takes.single()
        assertEquals(1_148_000L, take.durationMs)
        assertEquals(listOf(R.Mark(3, 1_147_999), R.Mark(4, 1_147_999)), take.marks)
        assertEquals(R.TimingInfo(5, Long.MAX_VALUE, 1_148_000), plan.information.single())
    }

    @Test fun invalidBranchesReturnOnlyTheDiagnosticAndItsOriginalPosition() {
        fun invalid(code: String, position: Int, vararg steps: R.Step) {
            assertEquals(R.Invalid("SEMANTIC_RECORDING_$code", position), R.resolve(steps.toList()))
        }
        invalid("NO_START", 0, context, line, R.Off())
        invalid("NEVER_STOPPED", 1, R.Scene, R.On, context, line)
        invalid("OVERLAP", 3, R.On, context, line, R.On)
        invalid("NO_CONTEXT", 1, R.On, line, R.Off())
        invalid("NOTICE", 2, R.On, context, R.Notice(context.thread))
        invalid("LENGTH", 3, R.On, context, R.Gap(Long.MAX_VALUE), line, R.Off())
        invalid("LENGTH", 2, R.On, context, R.Off(-1))
        invalid("NEVER_STOPPED", 4, R.On, context, line, R.Off(), R.On, context)
    }
}
