package studio.media

import android.media.AudioManager
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowSystemClock
import studio.media.audio.ClipPhase
import studio.media.audio.MIX_RAMP_MS
import studio.media.audio.TitleSound
import studio.media.bench.audible
import studio.media.image.PackKey
import studio.platform.Settings
import java.time.Duration
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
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

    @Test
    fun mutedBedWaitsForVolumeAndReleasesAtTheEndOfItsOwnFade() = checkLayer { bed("room-tone", MIX_RAMP_MS) }

    @Test
    fun mutedPressureWaitsForVolumeAndReleasesAtTheEndOfItsOwnFade() = checkLayer { tension(HALF) }

    private fun checkLayer(select: TitleSound.() -> Unit) {
        val muted = Settings(ambienceVolume = SILENT)
        TitleSound(RuntimeEnvironment.getApplication()).use { sound ->
            val manager = sound.manager
            sound.update(muted)
            sound.foreground(true)
            sound.select()
            assertNull(manager.lastAudioFocusRequest)
            advance(RECOVERY_MS)
            sound.update(muted.copy(haptics = false))
            assertFalse(sound.tick())

            sound.update(Settings(ambienceVolume = HALF))
            assertNotNull(manager.lastAudioFocusRequest)
            advance(RECOVERY_MS)
            assertTrue(sound.tick())
            sound.update(muted)
            advance(MIX_RAMP_MS - STEP_MS)
            assertTrue(sound.tick())
            assertNull(manager.lastAbandonedAudioFocusRequest)
            sound.update(muted)
            sound.speaking(true)
            advance(STEP_MS)
            sound.tick()
            assertNotNull(manager.lastAbandonedAudioFocusRequest)
        }
    }

    /** Whoever waits for a voice learns that it would be heard again, without taking the slot to find out. */
    @Test
    fun aPlugThatIsBackAndVoicesThatAreOnAgainCanBeAskedFor() {
        TitleSound(RuntimeEnvironment.getApplication()).use { sound ->
            val told = { sound.audible }
            assertFalse(told())
            sound.update(Settings())
            sound.foreground(true)
            assertTrue(told())
            sound.unplug()
            assertFalse(told())
            sound.headphones()
            assertTrue(told())
            sound.update(Settings(voiceVolume = SILENT))
            assertFalse(told())
            sound.update(Settings())
            assertTrue(told())
            sound.foreground(false)
            assertFalse(told())
        }
    }

    @Test
    fun rapidUnmuteSurvivesAndDeferredUnmuteWaitsForFocusGain() {
        val muted = Settings(ambienceVolume = SILENT)
        TitleSound(RuntimeEnvironment.getApplication()).use { sound ->
            sound.update(Settings())
            sound.foreground(true)
            sound.tension(FULL)
            val manager = sound.manager
            val focus = manager.lastAudioFocusRequest.listener
            sound.update(muted)
            advance(STEP_MS)
            sound.update(Settings())
            advance(RECOVERY_MS)
            assertTrue(sound.tick())
            assertNull(manager.lastAbandonedAudioFocusRequest)

            focus.onAudioFocusChange(AudioManager.AUDIOFOCUS_LOSS_TRANSIENT)
            sound.update(muted)
            advance(RECOVERY_MS)
            assertFalse(sound.tick())
            sound.update(Settings())
            advance(RECOVERY_MS)
            assertFalse(sound.tick())
            assertNull(manager.lastAbandonedAudioFocusRequest)
            focus.onAudioFocusChange(AudioManager.AUDIOFOCUS_GAIN)
            advance(RECOVERY_MS)
            assertTrue(sound.tick())
        }
    }

    @Test
    fun aPendingBedWaitsForBothForegroundAndHeadphones() {
        TitleSound(RuntimeEnvironment.getApplication()).use { sound ->
            val manager = sound.manager
            sound.update(Settings(ambienceVolume = SILENT))
            sound.foreground(true)
            sound.bed("room-tone", MIX_RAMP_MS)
            sound.foreground(false)
            sound.update(Settings())
            assertNull(manager.lastAudioFocusRequest)
            sound.unplug()
            sound.foreground(true)
            assertNull(manager.lastAudioFocusRequest)
            sound.headphones()
            assertNotNull(manager.lastAudioFocusRequest)
            sound.update(Settings(soundEnabled = false))
            advance(RECOVERY_MS)
            assertFalse(sound.tick())
            assertNotNull(manager.lastAbandonedAudioFocusRequest)
        }
    }

    @Test
    fun aMutedNoteCannotTakeFocusAndAnAudibleNoteCanKeepItWithoutAtmosphere() {
        val note = VoiceBusTest.Voice()
        TitleSound(RuntimeEnvironment.getApplication()).use { sound ->
            val manager = sound.manager
            sound.voice.attach(note) {}
            sound.update(Settings(voiceVolume = SILENT))
            sound.foreground(true)
            assertFalse(sound.prepareVoice(note))
            assertNull(manager.lastAudioFocusRequest)
            sound.bed("room-tone", MIX_RAMP_MS)
            advance(RECOVERY_MS)
            assertTrue(sound.tick())
            assertNull(manager.lastAbandonedAudioFocusRequest)

            sound.update(Settings())
            assertTrue(sound.prepareVoice(note))
            note.play(checkNotNull(PackKey.parse("pack://mini/note")))
            sound.update(Settings(ambienceVolume = SILENT))
            advance(RECOVERY_MS)
            assertFalse(sound.tick())
            assertTrue(sound.voice.inUse)
            assertNull(manager.lastAbandonedAudioFocusRequest)
            sound.update(Settings(ambienceVolume = SILENT, voiceVolume = SILENT))
            advance(RECOVERY_MS)
            assertFalse(sound.tick())
            assertEquals(ClipPhase.PAUSED, note.state.value.phase)
            assertNotNull(manager.lastAbandonedAudioFocusRequest)
        }
    }

    private val TitleSound.manager get() = shadowOf(checkNotNull(app.getSystemService(AudioManager::class.java)))

    private fun advance(ms: Long) = ShadowSystemClock.advanceBy(Duration.ofMillis(ms))

    private fun TitleSound.interrupt(note: VoiceBusTest.Voice): AudioManager.OnAudioFocusChangeListener {
        update(Settings())
        foreground(true)
        assertTrue(prepareVoice(note))
        note.play(checkNotNull(PackKey.parse("pack://mini/note")))
        speaking(true)
        advance(RECOVERY_MS)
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
                advance(STEP_MS)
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
