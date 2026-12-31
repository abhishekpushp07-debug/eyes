package studio.surfaces

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.getOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.session.Intent
import studio.engine.session.SessionState
import studio.engine.vm.Input
import studio.script.model.ir.Target
import studio.surfaces.search.SearchFeedback
import studio.ui.phone.plugin.SurfaceRequest
import studio.ui.phone.shell.LocalAnswerMiss
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertSame
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class ClockDeliveryTest {
    private val binding =
        buildJsonObject {
            put("artifact", "info(${GROUP.value})")
            put("missLine", HINT)
            put("missLimit", ONE)
        }

    @Test
    fun aMissKeepsTheClockOpenForACorrectedIntervalWithoutCreatingAStoryInput() {
        val answer = Target.Time(FROM, TO)
        ClockFixture(answer, policy = ClockPolicy(binding = binding)).use { run ->
            val first = run.session.state.value
            val plugin = run.plugin()
            val mounted = run.mount()
            mounted.start()
            val receiver = checkNotNull(mounted.present { it is Target.Time })
            val request = SurfaceRequest(plugin.kind, checkNotNull(first.interaction))
            val feedback = SearchFeedback(run.session).choices
            val lines = mutableListOf<String?>()
            val miss: (SessionState) -> Unit = {
                feedback.missed(it)
                lines.add(it.toolMissLine)
            }
            spokenScreen({
                CompositionLocalProvider(LocalAnswerMiss provides miss) { plugin.Surface(request, receiver) }
            }) {
                assertTrue(feedback.options(first).isEmpty())
                interval(correct = false)
                run.drain()
                assertSame(first, run.session.state.value)
                assertTrue(run.inputs.isEmpty())
                assertEquals(HINT, lines.single())
                assertEquals(mapOf(ZERO to ONE), feedback.statistics(first))
                assertEquals(ONE, feedback.options(first).size)
                run.session.intent(Intent.CoachSeen(first.playback, ZERO, plugin.kind))
                run.drain()
                assertFalse(action(TO.format(), "Select as end")())
                interval(correct = true)
                run.assertOnly(Input.Submit(ZERO, answer))
                assertEquals(ONE, lines.size)
            }
        }
    }

    @Test
    fun visibleCoachPublicationPreservesOnlyTheCurrentIntervalStart() {
        val answer = Target.Time(FROM, TO)
        ClockFixture(answer, policy = ClockPolicy(binding = binding)).use { run ->
            val first = run.session.state.value
            val plugin = run.plugin()
            val mounted = run.mount()
            mounted.start()
            val receiver = checkNotNull(mounted.present { it is Target.Time })
            val request = SurfaceRequest(plugin.kind, checkNotNull(first.interaction))
            spokenScreen({ plugin.Surface(request, receiver) }) {
                val previousEnd = action(TO.format(), "Select as end")
                assertTrue(action(FROM.format(), "Select as start")())
                run.session.intent(Intent.CoachSeen(first.playback, ZERO, plugin.kind))
                run.drain()
                val current = run.session.state.value
                assertTrue(plugin.kind in current.viewState.coached)
                assertSame(first.view, current.view)
                val end = action(TO.format(), "Select as end")
                assertTrue(run.inputs.isEmpty())
                assertTrue(previousEnd(), "The coach has taken the touch of a finger that was already down")
                assertFalse(end())
                run.assertOnly(Input.Submit(ZERO, answer))
                for (kept in listOf(
                    previousEnd,
                    end,
                )) {
                    assertFalse(kept(), "The story has gone on since that press began")
                }
                run.assertOnly(Input.Submit(ZERO, answer))
            }
        }
    }

    /** Somebody asks about last evening's register. He has it still, so the clock has its rows. */
    @Test
    fun aRegisterOfAnEarlierEveningIsReadByTheClock() {
        val answer = Target.Time(FROM, TO)
        val register =
            buildJsonObject {
                put("artifact", "log(${LOG.value})")
                put("clockIntervals", true)
            }
        for (evening in listOf(ONE, TWO)) {
            val policy = ClockPolicy(binding = register, visibleLog = true, evening = evening)
            ClockFixture(answer, policy = policy).use { run ->
                val plugin = run.plugin()
                val mounted = run.mount()
                mounted.start()
                val receiver = checkNotNull(mounted.present { it is Target.Time })
                val request = SurfaceRequest(plugin.kind, checkNotNull(run.session.state.value.interaction))
                spokenScreen({ plugin.Surface(request, receiver) }) {
                    assertTrue(action(FROM.format(), "Select as start")(), "Evening $evening")
                    assertTrue(action(TO.format(), "Select as end")())
                    run.assertOnly(Input.Submit(ZERO, answer))
                }
            }
        }
    }

    private fun SpokenScreen.action(
        time: String,
        label: String,
    ): () -> Boolean =
        nodes()
            .single { it.label == time && it.config.getOrNull(SemanticsActions.CustomActions) != null }
            .config[SemanticsActions.CustomActions]
            .single { it.label == label }
            .action

    private fun SpokenScreen.interval(correct: Boolean) {
        val controls = nodes().filter { it.config.getOrNull(SemanticsActions.CustomActions) != null }
        val later = controls.filter { it.label > TO.format() }.sortedBy { it.label }
        val start = if (correct) controls.single { it.label == FROM.format() } else later.first()
        val end = if (correct) controls.single { it.label == TO.format() } else later[ONE]
        start.act("Select as start")
        end.act("Select as end")
    }

    private fun SemanticsNode.act(label: String) {
        val action = config[SemanticsActions.CustomActions].single { it.label == label }
        assertTrue(action.action())
    }

    private companion object {
        const val HINT = "Check the end of the first shift"
    }
}
