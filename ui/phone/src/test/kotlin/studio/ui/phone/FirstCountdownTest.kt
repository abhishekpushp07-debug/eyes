package studio.ui.phone

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.director.DirectorState
import studio.engine.director.TimePolicy
import studio.script.model.Words
import studio.ui.kit.LocalStudioLexicon
import studio.ui.kit.StudioTheme
import studio.ui.phone.clock.FirstCountdown
import studio.ui.phone.clock.PlayerTime
import studio.ui.phone.clock.countdownMs
import kotlin.test.assertEquals
import kotlin.test.assertTrue

private const val WRITTEN_MS = 20_000L

@Suppress("MagicNumber") // Frames to wait and the lengths of a clock.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class FirstCountdownTest {
    private val time = mutableStateOf(PlayerTime())
    private val state = mutableStateOf(DirectorState())
    private val words = Words.of("en")
    private val running =
        DirectorState(deadline = TimePolicy.Deadline(interaction = 1, WRITTEN_MS, WRITTEN_MS, closesAt = null))

    /** The host writes what he said, for every title, and that this title has asked. */
    private fun choose(policy: TimePolicy) {
        time.value = time.value.copy(chosen = policy, met = true)
    }

    private fun phone(check: (ComposeView) -> Unit) =
        withShell({
            StudioTheme(dark = true) {
                CompositionLocalProvider(LocalStudioLexicon provides words) {
                    FirstCountdown(
                        time.value,
                        state.value.countdownMs,
                        ::choose,
                    ) {
                        Box(
                            androidx.compose.ui.Modifier
                                .fillMaxSize(),
                        )
                    }
                }
            }
        }, check)

    private fun ComposeView.ways(): List<String> =
        shellNodes()
            .filter { it.config.getOrNull(SemanticsProperties.Selected) != null }
            .map { node -> node.config[SemanticsProperties.Text].joinToString { it.text } }

    private fun ComposeView.take(way: String) {
        val chip =
            shellNodes().first { node ->
                node.config.getOrNull(SemanticsProperties.Text)?.any { it.text == way } ==
                    true
            }
        assertTrue(chip.config[SemanticsActions.OnClick].action?.invoke() == true)
        settleShell()
    }

    @Test
    fun theThreeChoicesStandBeforeTheFirstClockRunsAndOnlyOnce() =
        phone { screen ->
            assertEquals(emptyList(), screen.ways())
            assertEquals(TimePolicy.Standard, time.value.policy(counts = false), "A call does not wait for a tap")
            assertEquals(TimePolicy.Untimed, time.value.policy(counts = true), "Nothing runs before he has chosen")
            state.value = running
            screen.settleShell()
            assertEquals(
                listOf("As in the story: 20 seconds", "Three times as long: 60 seconds", "Without a clock"),
                screen.ways(),
            )
            screen.take("Three times as long: 60 seconds")
            assertEquals(TimePolicy.Extended, time.value.policy(counts = true))
            state.value = DirectorState()
            screen.settleShell()
            state.value = running
            screen.settleShell()
            assertEquals(emptyList(), screen.ways())
        }

    @Test
    fun aScreenReaderFindsTimeGivenAndTheWayBack() {
        time.value = PlayerTime(needsTime = true)
        phone { screen ->
            state.value = running
            screen.settleShell()
            assertTrue("No clock runs for you" in screen.shellText())
            assertEquals("Without a clock", screen.ways().first())
            assertEquals(3, screen.ways().size)
            screen.take("Without a clock")
            assertEquals(TimePolicy.Untimed, time.value.policy(counts = true))
        }
    }

    @Test
    fun closingTheSheetTakesWhatStandsFirst() =
        phone { screen ->
            state.value = running
            screen.settleShell(40)
            val close = screen.shellNodes().firstNotNullOf { it.config.getOrNull(SemanticsActions.Dismiss) }
            assertTrue(close.action?.invoke() == true)
            screen.settleShell(80)
            assertEquals(PlayerTime(TimePolicy.Standard, met = true), time.value)
        }

    @Test
    fun whatHeSaidInOneTitleHoldsInTheNext() {
        val next = PlayerTime(chosen = TimePolicy.Extended)
        assertEquals(TimePolicy.Extended, next.suggested)
        assertEquals(TimePolicy.Untimed, next.policy(counts = true))
        assertEquals(TimePolicy.Extended, next.copy(met = true).policy(counts = true))
    }

    /** He takes three times as long in every title. The next one still says what its story has written. */
    @Test
    fun theStoryKeepsItsOwnNumberWhenHeHasMoreTime() {
        time.value = PlayerTime(chosen = TimePolicy.Extended)
        val longer = running.deadline?.copy(totalMs = WRITTEN_MS * TimePolicy.Extended.allowance)
        state.value = running.copy(timePolicy = TimePolicy.Extended, deadline = longer)
        phone { screen ->
            assertEquals(
                listOf("Three times as long: 60 seconds", "As in the story: 20 seconds", "Without a clock"),
                screen.ways(),
            )
        }
    }

    @Test
    fun aLongClockSpeaksInMinutes() {
        state.value = running.copy(deadline = running.deadline?.copy(totalMs = 150_000))
        phone { screen ->
            assertEquals("As in the story: 2:30 minutes", screen.ways().first())
            assertEquals("Three times as long: 7:30 minutes", screen.ways()[1])
        }
    }
}
