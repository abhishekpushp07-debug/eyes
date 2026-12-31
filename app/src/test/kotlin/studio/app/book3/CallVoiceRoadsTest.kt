package studio.app.book3

import android.app.Application
import android.media.AudioManager
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import studio.engine.session.CallState
import studio.engine.session.call
import studio.media.audio.TitleSound
import studio.platform.Settings
import kotlin.random.Random
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Whatever takes the sound from a call, and in whatever order: one voice at a time, and the line is free afterwards. */
@Suppress("MagicNumber") // Every second road, and half a second.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], application = Application::class)
internal class CallVoiceRoadsTest : CallVoicePhone() {
    private val manager = RuntimeEnvironment.getApplication().getSystemService(AudioManager::class.java)
    private val focus get() = shadowOf(manager).lastAudioFocusRequest.listener

    private val gone: Map<String, TitleSound.() -> Unit> =
        mapOf(
            "another app" to { focus.onAudioFocusChange(AudioManager.AUDIOFOCUS_LOSS_TRANSIENT) },
            "the plug" to { unplug() },
            "the switch" to { update(Settings(soundEnabled = false)) },
            "the background" to { foreground(false) },
        )
    private val back: Map<String, TitleSound.() -> Unit> =
        mapOf(
            "another app again" to { focus.onAudioFocusChange(AudioManager.AUDIOFOCUS_GAIN) },
            "the plug again" to { headphones() },
            "the switch again" to { update(Settings()) },
            "the background again" to { foreground(true) },
        )

    @Test
    fun onEveryRoadTheCallHasOneVoiceAndGivesItBack() {
        for (seed in 0 until ROADS) {
            val dice = Random(seed)
            val road = List(STEPS) { (gone.keys + back.keys + FILM).random(dice) }
            phone { walk(road, dice, ends = seed % 2 == 0) }
        }
    }

    /** [ends]: she hangs up while the phone is still mute. */
    private fun Phone.walk(
        road: List<String>,
        dice: Random,
        ends: Boolean,
    ) {
        var film = false
        ring()
        choose(ANSWER)
        for (step in road) {
            if (step == FILM) film = sound.lease({ film = false }, {}) != null || film
            (gone + back)[step]?.invoke(sound)
            frames.advance(listOf(FRAME, SECOND / 2, SECOND).random(dice))
        }
        if (!ends) {
            back.values.forEach { sound.it() }
            frames.advance(SECOND)
            assertFalse(free(), "The call has no voice: $road")
            assertFalse(film, "A film speaks into the call: $road")
        }
        pass { state.call == CallState.Idle }
        back.values.forEach { sound.it() }
        frames.advance(SECOND)
        assertTrue(free(), "The line is never given back: $road")
    }

    private companion object {
        const val ROADS = 40
        const val STEPS = 12
        const val FILM = "a film"
    }
}
