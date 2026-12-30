package studio.engine.bench

import org.junit.Test
import studio.engine.EngineFixture
import studio.engine.SessionClock
import studio.engine.bench.BenchStory.bench
import studio.engine.bench.BenchStory.chat
import studio.engine.bench.BenchStory.hour
import studio.engine.bench.BenchStory.text
import studio.engine.bench.BenchStory.voice
import studio.engine.director.Pace
import studio.engine.perform
import studio.engine.session.Intent
import studio.engine.sessionClock
import studio.engine.vm.matches
import studio.kernel.AssetId
import studio.kernel.StoryClock
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.LogRowTarget
import studio.script.model.ir.Moment
import studio.script.model.ir.Op
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.ir.Target
import studio.script.model.story.SoundClock
import studio.script.model.story.SoundSide
import studio.script.model.story.SoundTable
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

@Suppress("MagicNumber")
class BenchAnswerTest {
    private val note = AssetId("one")
    private val later = AssetId("later")
    private val gong = hour("gong", LogRowTarget(BenchStory.register, 1))
    private val sound = SoundTable(listOf(bench("one"), bench("later")), listOf(gong))

    private fun ask(
        tool: String,
        target: Target,
    ): EngineFixture {
        val options = listOf(OptionDef("Yes", targets = listOf(target)))
        val question = InteractionDef(Presentation.TOOL, tool, Resolution.RETRY, "Which?", null, options)
        val ops = listOf(voice("one"), text("Later"), Op.Ask(0), voice("later"), text("The register is open"))
        return BenchStory.story(ops, listOf(question), sound, registerAt = 5)
    }

    private fun EngineFixture.play(look: SessionClock.() -> Unit) =
        sessionClock().use { time ->
            for (intent in listOf(
                Intent.SetPace(Pace.INSTANT),
                Intent.Unlock(),
                Intent.Focus(chat),
            )) {
                time.perform(intent)
            }
            time.look()
        }

    @Test
    fun aMarkHalfASecondOffIsRightAndOneStepFurtherIsNot() {
        val cut = Moment(note, 250, within = 25)
        val right = (4_400L..5_600L).filter { cut.matches(Bench.moment(note, it)) }
        assertEquals(
            4_500L..5_519L,
            right.first()..right.last(),
            "500 ms off in whole steps of 20 ms, and 520 is a miss",
        )
        assertEquals(1_020, right.size)
        assertFalse(cut.matches(Bench.moment(later, 5_000)))
    }

    @Test
    fun theOtherAnswersAreTheTargetsAWriterDeclares() {
        assertEquals(Target.Hotspot(note, "left"), Bench.side(note, SoundSide.LEFT))
        assertEquals(Target.Hotspot(note, "right"), Bench.side(note, SoundSide.RIGHT))
        val began = Target.Time(StoryClock(970), StoryClock(970))
        assertEquals(began, SoundClock(gong, 100_000).answer)
    }

    @Test
    fun whatHasNotBeenShownCannotBeNamed() {
        ask("bench", Target.File(later)).play {
            val frame = director.state.value
            for (shown in listOf(Bench.moment(note, 0), Bench.side(note, SoundSide.LEFT), Target.File(note))) {
                assertTrue(director.visibleSound(frame, shown), "$shown")
            }
            val hidden = listOf(Bench.moment(later, 0), Bench.side(later, SoundSide.LEFT), Target.File(later))
            for (
            target in hidden +
                Target.Pin(
                    BenchStory.ticket,
                )
            ) {
                assertFalse(director.visibleSound(frame, target), "$target")
            }
            assertFalse(director.visibleSound(frame, SoundClock(gong, 0).answer), "No hour is known yet")
        }
        val question = ask("bench", Target.File(note)).second.interactions
        val ops = listOf(voice("one"), text("The register is open"), Op.Ask(0))
        BenchStory.story(ops, question, sound, registerAt = 2).play {
            assertTrue(director.visibleSound(director.state.value, SoundClock(gong, 0).answer))
        }
    }

    @Test
    fun aQuestionTellsItsKindAndNothingElse() {
        val forms =
            mapOf(
                Moment(note, 250, 25) to Bench.Form.MOMENT,
                Target.Hotspot(note, "left") to Bench.Form.SIDE,
                Target.Time(StoryClock(1), StoryClock(3)) to Bench.Form.CLOCK,
                Target.File(later) to Bench.Form.ROOMS,
                Target.Pick(0) to null,
            )
        for ((target, form) in forms) {
            ask("bench", target).play {
                val frame = director.state.value
                assertEquals(form, Bench.form(director, frame))
                assertNull(Bench.form(director, frame.copy()), "Only the newest frame has a question")
                director.intent(Intent.Pause)
                advanceUntilIdle()
                assertNull(Bench.form(director, director.state.value), "A phone that is put away asks nothing")
            }
        }
        ask(
            "clock",
            Target.Time(StoryClock(1), StoryClock(3)),
        ).play { assertNull(Bench.form(director, director.state.value)) }
    }
}
