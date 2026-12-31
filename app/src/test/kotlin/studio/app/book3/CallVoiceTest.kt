package studio.app.book3

import android.app.Application
import android.media.AudioManager
import androidx.lifecycle.Lifecycle
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import studio.engine.session.CallState
import studio.engine.session.call
import studio.media.audio.ClipPhase
import studio.media.audio.TitleSound
import studio.platform.Settings
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

/** One phone has one voice, and from the ring to the end the call has it. */
@Suppress("MagicNumber") // Three seconds.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], application = Application::class)
internal class CallVoiceTest : CallVoicePhone() {
    @Test
    fun aNoteThatSpeaksStopsWhenThePhoneRingsAndStaysQuietAfterwards() =
        phone {
            note { note ->
                note.toggle(NOTE, FULL)
                assertEquals(ClipPhase.LOADING, note.phase())
                ring()
                assertEquals(ClipPhase.PAUSED, note.phase())
                note.toggle(NOTE, FULL)
                assertEquals(ClipPhase.PAUSED, note.phase())
                choose(DECLINE)
                assertEquals(ClipPhase.PAUSED, note.phase())
            }
        }

    @Test
    fun notNowGivesTheVoiceBack() =
        phone {
            assertTrue(free())
            ring()
            assertFalse(free())
            choose(DECLINE)
            assertTrue(free())
        }

    @Test
    fun theEndOfACallGivesTheVoiceBack() =
        phone {
            ring()
            choose(ANSWER)
            pass { state.call is CallState.Connected }
            assertFalse(free())
            pass { state.call == CallState.Idle }
            assertTrue(free())
        }

    @Test
    fun aTitleThatIsClosedInTheMiddleGivesTheVoiceBack() =
        phone {
            ring()
            choose(ANSWER)
            pass { state.call is CallState.Connected }
            assertFalse(free())
            here = false
            frames.advance(SECOND)
            assertTrue(free())
        }

    /** The background takes the voice away. The sound wakes a moment after the phone, and the call asks again. */
    @Test
    fun aPhoneThatComesBackTakesTheVoiceAgain() =
        phone {
            ring()
            sound.foreground(false)
            lifecycle.currentState = Lifecycle.State.STARTED
            frames.advance(SECOND)
            lifecycle.currentState = Lifecycle.State.RESUMED
            frames.advance(FRAME)
            sound.foreground(true)
            frames.advance(SECOND)
            assertFalse(free())
        }

    /** A real call that he declines, a plug, the switch in the settings. She is still on the line, and nobody speaks into it. */
    @Test
    fun whateverTakesTheSoundTheCallHasItAgainAfterwards() {
        val manager = RuntimeEnvironment.getApplication().getSystemService(AudioManager::class.java)
        val focus = { shadowOf(manager).lastAudioFocusRequest.listener }
        val roads: Map<String, Pair<TitleSound.() -> Unit, TitleSound.() -> Unit>> =
            mapOf(
                "another app" to
                    Pair(
                        { focus().onAudioFocusChange(AudioManager.AUDIOFOCUS_LOSS_TRANSIENT) },
                        { focus().onAudioFocusChange(AudioManager.AUDIOFOCUS_GAIN) },
                    ),
                "a plug" to Pair({ unplug() }, { headphones() }),
                "the switch" to Pair({ update(Settings(soundEnabled = false)) }, { update(Settings()) }),
            )
        for ((name, road) in roads) {
            phone {
                ring()
                choose(ANSWER)
                assertFalse(free(), name)
                val (gone, back) = road
                sound.gone()
                frames.advance(SECOND)
                sound.back()
                frames.advance(SECOND)
                assertIs<CallState.Connected>(state.call)
                assertFalse(free(), "$name: a note could speak into the call")
                pass { state.call == CallState.Idle }
                assertTrue(free(), name)
            }
        }
    }

    /** He switches the sound on in the middle of a call. */
    @Test
    fun aCallThatBeganWithoutSoundHasTheVoiceToo() =
        phone {
            sound.update(Settings(soundEnabled = false))
            ring()
            frames.advance(SECOND * 3)
            sound.update(Settings())
            frames.advance(SECOND)
            assertFalse(free())
        }
}
