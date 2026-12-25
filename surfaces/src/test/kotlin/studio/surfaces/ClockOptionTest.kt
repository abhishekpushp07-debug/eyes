package studio.surfaces

import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import studio.engine.query.submitAnswer
import studio.engine.vm.Input
import studio.script.model.ir.Target
import studio.surfaces.clock.ClockAnswers
import studio.surfaces.search.SearchFeedback
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertSame
import kotlin.test.assertTrue

internal class ClockOptionTest {
    @Test
    fun anEarnedClockOptionSubmitsTheNamedIntervalToTheActorOnlyOnce() {
        val rule =
            buildJsonObject {
                put("artifact", "info(${GROUP.value})")
                put("missLimit", TWO)
            }
        ClockFixture(Target.Time(FROM, TO), policy = ClockPolicy(binding = rule)).use { run ->
            val session = run.session
            val feedback = SearchFeedback(session).choices
            val page = checkNotNull(run.open(run.info, ClockAnswers(intervals = true)))
            val later = page.dots.map { it.at.clock }.filter { it.minuteOfDay > TO.minuteOfDay }
            val unrelated = Input.Submit(ZERO, Target.Time(later.first(), later.last()))
            val frame = session.state.value
            repeat(TWO) {
                assertTrue(feedback.options(frame).isEmpty())
                assertTrue(session.submitAnswer(frame, unrelated, feedback::missed))
                run.drain()
                assertSame(frame, session.state.value)
            }
            val option = feedback.options(frame).single()
            assertTrue(checkNotNull(frame.interaction).options.isEmpty())
            assertFalse(feedback.confirm(frame.copy(), option) { error("Retired frame") })
            assertFalse(feedback.confirm(frame, option.copy(index = ONE)) { error("Invented row") })
            val accepted = mutableListOf<Boolean>()
            assertTrue(feedback.confirm(frame, option, accepted::add))
            run.drain()
            assertTrue(accepted.single())
            assertTrue(session.state.value.lastRejection == null)
            assertTrue(session.state.value.view.ended)
            assertFalse(feedback.confirm(frame, option) { error("Repeated offer") })
            page.close()
        }
    }
}
