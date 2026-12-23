package studio.ui.phone

import studio.ui.phone.shell.ShellCue
import studio.ui.phone.shell.ShellCues
import studio.ui.phone.shell.ShellEvent
import kotlin.test.Test
import kotlin.test.assertEquals

// Times are the stimulus for the burst and shared-token boundaries.
@Suppress("MagicNumber")
internal class ShellCuesTest {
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
