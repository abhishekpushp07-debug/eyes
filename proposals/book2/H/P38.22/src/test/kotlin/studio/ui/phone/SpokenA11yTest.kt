package studio.ui.phone

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import studio.ui.phone.speech.SpokenA11y
import studio.ui.phone.speech.SpokenA11y.Command
import studio.ui.phone.speech.SpokenA11y.Display
import studio.ui.phone.speech.SpokenA11y.Line
import studio.ui.phone.speech.SpokenA11y.Part
import studio.ui.phone.speech.SpokenA11y.PlayVoice
import studio.ui.phone.speech.SpokenA11y.Playback
import studio.ui.phone.speech.SpokenA11y.ReadPolitely
import studio.ui.phone.speech.SpokenA11y.Stop

class SpokenA11yTest {
    private val policy = SpokenA11y(readerOn = true, soundOn = true)
    private val line = Line(1, "caption", voiced = true)
    private val described = line.copy(sounds = listOf("bell"))

    // The fake reader holds the audio path until an explicit completion. Any overlap fails immediately.
    private var speaking: Playback? = null
    private val events = mutableListOf<String>()

    private fun apply(commands: List<Command>) {
        for (command in commands) {
            when (command) {
                is Display -> events.add("show ${command.text}")
                is Playback -> {
                    assertNull(speaking)
                    speaking = command
                    when (command) {
                        is PlayVoice -> events.add("voice ${command.occurrence}")
                        is ReadPolitely -> events.add("polite ${command.text}")
                    }
                }
                is Stop -> {
                    assertSame(speaking, command.playback)
                    speaking = null
                    events.add("stop")
                }
            }
        }
    }

    private fun finish(): Playback {
        val completed = checkNotNull(speaking)
        speaking = null
        apply(policy.finished(completed))
        return completed
    }

    @Test
    fun playingVoiceKeepsCaptionVisibleAndSilentAcrossFocusRecomposition() {
        apply(policy.present(line))
        val voice = speaking as PlayVoice
        repeat(3) { apply(policy.present(line)) }
        assertSame(voice, speaking)
        finish()
        apply(policy.output(readerOn = true, soundOn = false))
        assertEquals(listOf("show caption", "voice 1"), events)
    }

    @Test
    fun silentAndUnvoicedLinesReadOncePerOccurrence() {
        apply(policy.output(readerOn = true, soundOn = false))
        apply(policy.present(line))
        apply(policy.present(line))
        finish()
        apply(policy.output(readerOn = true, soundOn = true))
        apply(policy.present(line.copy(occurrence = 2, voiced = false)))
        finish()
        assertEquals(listOf("show caption", "polite caption", "show caption", "polite caption"), events)
    }

    @Test
    fun describedSoundFinishesBeforeVoiceEvenOnDuplicateCallbacks() {
        apply(policy.present(described))
        assertEquals(listOf("show bell", "polite bell"), events)
        val old = finish()
        apply(policy.finished(old))
        apply(policy.present(described))
        assertEquals(listOf("show bell", "polite bell", "show caption", "voice 1"), events)
    }

    @Test
    fun mutedDuringDescriptionAnnouncesSoundsThenLineWithoutPlayback() {
        val sounds = mutableListOf("bell", "chime")
        apply(policy.present(line.copy(sounds = sounds)))
        sounds.clear()
        apply(policy.output(readerOn = true, soundOn = false))
        val first = finish()
        apply(policy.finished(first))
        finish()
        assertEquals(
            listOf("show bell", "polite bell", "show chime", "polite chime", "show caption", "polite caption"),
            events,
        )
        assertEquals(Part.LINE, (speaking as ReadPolitely).part)
    }

    @Test
    fun muteStopsVoiceBeforeCaptionAndUnmuteCannotRestartIt() {
        apply(policy.present(line))
        val voice = speaking as PlayVoice
        repeat(2) { apply(policy.output(readerOn = true, soundOn = false)) }
        apply(policy.finished(voice))
        apply(policy.output(readerOn = true, soundOn = true))
        assertEquals(listOf("show caption", "voice 1", "stop", "polite caption"), events)
    }

    @Test
    fun failedVoiceFallsBackExactlyOnce() {
        apply(policy.present(line))
        val voice = speaking as PlayVoice
        repeat(2) { apply(policy.voiceUnavailable(voice)) }
        assertEquals(listOf("show caption", "voice 1", "stop", "polite caption"), events)
    }

    @Test
    fun skipDuringEitherPlaybackCannotRestartTheLine() {
        for (item in listOf(line, described.copy(occurrence = 2))) {
            apply(policy.present(item))
            val token = checkNotNull(speaking)
            repeat(2) { apply(policy.skip(item.occurrence)) }
            apply(policy.finished(token))
            apply(policy.present(item))
            assertNull(speaking)
        }
        assertEquals(listOf("show caption", "voice 1", "stop", "show bell", "polite bell", "stop"), events)
    }

    @Test
    fun newerLineRejectsStaleSkipPresentationAndReaderCompletion() {
        apply(policy.present(described))
        val old = checkNotNull(speaking)
        apply(policy.present(line.copy(occurrence = 3)))
        apply(policy.skip(1))
        apply(policy.present(line.copy(occurrence = 2)))
        apply(policy.finished(old))
        assertEquals(listOf("show bell", "polite bell", "stop", "show caption", "voice 3"), events)
    }

    @Test
    fun readerOffShowsDescriptionsAndCaptionsWithoutAnnouncements() {
        apply(policy.output(readerOn = false, soundOn = true))
        apply(policy.present(described))
        finish()
        apply(policy.output(readerOn = false, soundOn = false))
        apply(policy.present(described.copy(occurrence = 2)))
        assertEquals(listOf("show bell", "show caption", "voice 1", "show bell", "show caption"), events)
    }

    @Test
    fun disablingReaderDuringSoundCancelsBeforeVoiceAndIgnoresLateCompletion() {
        apply(policy.present(described))
        val token = checkNotNull(speaking)
        apply(policy.output(readerOn = false, soundOn = true))
        apply(policy.output(readerOn = true, soundOn = true))
        assertTrue(policy.finished(token).isEmpty())
        assertEquals(listOf("show bell", "polite bell", "stop", "show caption", "voice 1"), events)
    }

    @Test
    fun invalidNextLineLeavesTheCurrentPlaybackIntact() {
        apply(policy.present(line))
        assertThrows(IllegalArgumentException::class.java) {
            policy.present(line.copy(occurrence = 2, sounds = listOf(" ")))
        }
        assertEquals(listOf(Stop(speaking!!)), policy.skip(1))
    }
}
