package studio.media

import android.media.AudioManager
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowSystemClock
import studio.media.audio.ClipPhase
import studio.media.audio.TitleSound
import studio.media.image.PackKey
import studio.platform.Settings
import java.time.Duration
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class TitleSoundFocusTest {
    @Test
    fun speechNotificationCannotCutShortAResumedNote() = checkRecovery(changeSettings = false)

    @Test
    fun shorterSettingsFadeCannotCutShortAResumedNote() = checkRecovery(changeSettings = true)

    @Test
    fun aNewSelectionDuringACallCancelsTheOldNote() {
        val note = VoiceBusTest.Voice()
        TitleSound(RuntimeEnvironment.getApplication()).use { sound ->
            sound.voice.attach(note) {}
            val focus = sound.interrupt(note)
            assertFalse(sound.prepareVoice(VoiceBusTest.Voice()))
            assertTrue(sound.voice.inUse)
            assertFalse(sound.prepareVoice(note))
            focus.onAudioFocusChange(AudioManager.AUDIOFOCUS_GAIN)
            assertEquals(ClipPhase.PAUSED, note.state.value.phase)
            assertFalse(sound.voice.inUse)
        }
    }

    private fun TitleSound.interrupt(note: VoiceBusTest.Voice): AudioManager.OnAudioFocusChangeListener {
        val manager = shadowOf(checkNotNull(app.getSystemService(AudioManager::class.java)))
        update(Settings())
        foreground(true)
        assertTrue(prepareVoice(note))
        note.play(checkNotNull(PackKey.parse("pack://mini/note")))
        speaking(true)
        ShadowSystemClock.advanceBy(Duration.ofMillis(RECOVERY_MS))
        val focus = manager.lastAudioFocusRequest.listener
        focus.onAudioFocusChange(AudioManager.AUDIOFOCUS_LOSS_TRANSIENT)
        assertEquals(ClipPhase.PAUSED, note.state.value.phase)
        speaking(false)
        return focus
    }

    private fun checkRecovery(changeSettings: Boolean) {
        val note = VoiceBusTest.Voice()
        var volume = FULL
        TitleSound(RuntimeEnvironment.getApplication()).use { sound ->
            sound.voice.attach(note) { volume = it }
            val focus = sound.interrupt(note)
            focus.onAudioFocusChange(AudioManager.AUDIOFOCUS_GAIN)
            assertEquals(ClipPhase.PLAYING, note.state.value.phase)
            assertEquals(SILENT, volume)
            sound.speaking(true)
            if (changeSettings) sound.update(Settings(voiceVolume = HALF))

            // As in Feedback.render, no other track or animation is keeping this loop awake.
            var elapsed = START_MS
            while (sound.tick()) {
                assertTrue(elapsed < RECOVERY_MS)
                ShadowSystemClock.advanceBy(Duration.ofMillis(STEP_MS))
                elapsed += STEP_MS
            }
            assertEquals(RECOVERY_MS, elapsed)
            assertEquals(if (changeSettings) HALF else FULL, volume)
        }
    }

    private companion object {
        const val START_MS = 0L
        const val RECOVERY_MS = 300L
        const val STEP_MS = 20L
        const val FULL = 1f
        const val HALF = 0.5f
        const val SILENT = 0f
    }
}
