package studio.surfaces

import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import studio.engine.query.OptionView
import studio.engine.query.confirmLocalToolOption
import studio.kernel.StoryClock
import studio.script.model.ir.Target
import studio.surfaces.search.SearchFeedback
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

internal class ClockOptionVisibilityTest {
    private val interval = Target.Time(FROM, TO)
    private val info = rule("info(${GROUP.value})")

    @Test
    fun aLockedGroupAndAMultiDayClockCannotSupplyAnInterval() {
        ClockFixture(interval, reveal = ONE.toLong(), policy = ClockPolicy(binding = info)).use { it.unavailable() }
        ClockFixture(interval, last = DAY, policy = ClockPolicy(binding = info)).use { it.unavailable() }
    }

    @Test
    fun bothEndpointsMustBeShownInChronologicalOrder() {
        val absent = StoryClock(FROM.minuteOfDay.inc())
        ClockFixture(Target.Time(FROM, absent), policy = ClockPolicy(binding = info)).use { it.unavailable() }
        ClockFixture(Target.Time(TO, FROM), policy = ClockPolicy(binding = info)).use { it.unavailable() }
        ClockFixture(Target.Time(FROM, FROM), policy = ClockPolicy(binding = info)).use { it.unavailable() }
    }

    @Test
    fun onlyTheBoundRegisterCanProvideItsVisibleTimes() {
        ClockFixture(interval, policy = ClockPolicy(binding = rule("log(unknown)"))).use { it.unavailable() }
        ClockFixture(interval, policy = ClockPolicy(binding = rule("doc(${DOCUMENT.value})"))).use { it.unavailable() }
        val binding = rule("log(${LOG.value})")
        ClockFixture(interval, policy = ClockPolicy(binding = binding)).use { it.unavailable() }
        ClockFixture(interval, policy = ClockPolicy(binding = binding, visibleLog = true)).use { run ->
            val tools = SearchFeedback(run.session).choices
            val frame = run.session.state.value
            tools.missed(frame)
            val option = tools.options(frame).single()
            var accepted = false
            assertTrue(tools.confirm(frame, option) { accepted = it })
            run.drain()
            assertTrue(accepted && run.session.state.value.view.ended)
        }
    }

    private fun ClockFixture.unavailable() {
        val tools = SearchFeedback(session).choices
        val frame = session.state.value
        tools.missed(frame)
        assertTrue(tools.options(frame).isEmpty())
        val row = OptionView(ZERO, "A", false)
        assertFalse(session.confirmLocalToolOption(frame, row, ONE, ZERO.toLong()) { error("Hidden interval") })
        drain()
        assertTrue(frame === session.state.value)
    }

    private fun rule(source: String) =
        buildJsonObject {
            put("artifact", source)
            put("missLimit", ONE)
        }
}
