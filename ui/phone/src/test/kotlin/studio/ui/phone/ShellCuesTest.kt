package studio.ui.phone

import studio.kernel.AppId
import studio.ui.phone.shell.PhoneAction
import studio.ui.phone.shell.PhoneReducer
import studio.ui.phone.shell.PhoneUiState
import studio.ui.phone.shell.ShellCue
import studio.ui.phone.shell.ShellCueOverrides
import studio.ui.phone.shell.ShellCues
import studio.ui.phone.shell.ShellEvent
import studio.ui.phone.shell.transition
import kotlin.test.Test
import kotlin.test.assertEquals

// Times are the stimulus for the burst and shared-token boundaries.
@Suppress("MagicNumber")
internal class ShellCuesTest {
    @Test
    fun titleOverridesOnlyTheNamedChannelsAndInnerRoutesStayQuiet() {
        val overrides =
            ShellCueOverrides(
                mapOf("open" to "ui.card", "unlock" to "", "lock" to "unknown"),
                mapOf("home" to "confirm", "unlock" to "tick"),
            )
        val events = mutableListOf<String>()
        val cues = ShellCues(overrides.entries) { events.add(it) }
        val home = PhoneUiState<String>(locked = false)
        val app = PhoneReducer.reduce(home, PhoneAction.OpenApp(AppId("inbox"), "list"))
        val inner = PhoneReducer.reduce(app, PhoneAction.Push("thread"))
        cues.transition(home.copy(locked = true), home, 0L)
        cues.transition(home, app, 100L)
        cues.transition(app, inner, 200L)
        cues.transition(inner, home, 300L)
        cues.transition(home, home.copy(locked = true), 400L)
        assertEquals(listOf("tick", "ui.card", "confirm", "ui.lock", "soft"), events)
    }

    @Test
    fun tenEventsInOneHundredMillisecondsAndOneOverride() {
        val events = mutableListOf<String>()
        val cues = ShellCues(mapOf(ShellEvent.Dialog to ShellCue("bell", "soft"))) { events.add(it) }
        repeat(10) { cues.play(ShellEvent.Unlock, it * 10L) }
        assertEquals(listOf("ui.unlock", "soft", "ui.unlock", "soft"), events)
        cues.play(ShellEvent.Dialog, 100)
        cues.play(ShellEvent.Open, 110)
        cues.play(ShellEvent.Close, 120)
        cues.play(ShellEvent.Shade, 160)
        assertEquals(listOf("bell", "soft"), events.drop(4))
    }
}
