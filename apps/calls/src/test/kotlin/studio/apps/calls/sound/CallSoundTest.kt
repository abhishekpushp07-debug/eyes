package studio.apps.calls.sound

import android.media.AudioManager
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.compose.LocalLifecycleOwner
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import studio.apps.calls.CallPhone
import studio.apps.calls.onPhone
import studio.engine.session.CallState
import studio.kernel.ContactId
import studio.ui.kit.components.LocalHapticPlayer
import studio.ui.phone.call.LocalOnHold
import kotlin.test.assertEquals

/** Both rings of a round are over and the next one has not begun. */
private const val ONE_ROUND = 2_800L
private const val BETWEEN = 300L
private const val QUIET = 1_000L

@Suppress("MagicNumber") // The lengths of a call and the count of its rings.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class CallSoundTest {
    private class Phone : LifecycleOwner {
        override val lifecycle = LifecycleRegistry(this).apply { currentState = Lifecycle.State.RESUMED }
    }

    private val orla = ContactId("orla")
    private val app = Phone()
    private val call = mutableStateOf<CallState>(CallState.Ringing(orla))
    private val heard = mutableListOf<String>()
    private var touches = 0
    private val held = mutableStateOf(false)
    private val phone = RuntimeEnvironment.getApplication().getSystemService(AudioManager::class.java)

    @Before
    fun loud() {
        phone.ringerMode = AudioManager.RINGER_MODE_NORMAL
    }

    private fun sounds(play: CallPhone.() -> Unit) =
        onPhone({
            CompositionLocalProvider(
                LocalLifecycleOwner provides app,
                LocalHapticPlayer provides { touches++ },
                LocalOnHold provides held.value,
            ) {
                rememberCallSound(call.value, heard::add)
            }
        }, play)

    private fun CallPhone.round(ms: Long = ONE_ROUND): List<String> {
        advance(ms)
        return heard.toList().also { heard.clear() }
    }

    @Test
    fun anotherAppInFrontIsNotRungOver() =
        sounds {
            assertEquals(listOf("ui.ring", "ui.ring"), round())
            app.lifecycle.currentState = Lifecycle.State.STARTED
            assertEquals(emptyList(), round())
            assertEquals(emptyList(), round())
            app.lifecycle.currentState = Lifecycle.State.RESUMED
            assertEquals(listOf("ui.ring", "ui.ring"), round(), "The ring begins a new round")
        }

    /** Two phones that ring in one hand cannot be told apart. Ours is on hold, and stands. */
    @Test
    fun whileSomebodyReallyCallsHimOursDoesNotRing() =
        sounds {
            assertEquals(listOf("ui.ring", "ui.ring"), round())
            held.value = true
            touches = 0
            assertEquals(emptyList(), round())
            assertEquals(emptyList(), round())
            assertEquals(0, touches)
            held.value = false
            assertEquals(listOf("ui.ring", "ui.ring"), round(), "The ring begins a new round")
        }

    @Test
    fun whoeverComesBackBetweenTheTwoRingsHearsBoth() =
        sounds {
            assertEquals(listOf("ui.ring"), round(BETWEEN))
            app.lifecycle.currentState = Lifecycle.State.STARTED
            assertEquals(emptyList(), round())
            app.lifecycle.currentState = Lifecycle.State.RESUMED
            assertEquals(listOf("ui.ring", "ui.ring"), round())
        }

    @Test
    fun theNextCallerRingsFromTheBeginning() =
        sounds {
            assertEquals(listOf("ui.ring", "ui.ring"), round(QUIET))
            call.value = CallState.Ringing(ContactId("wim"))
            assertEquals(listOf("ui.ring"), round(BETWEEN))
            assertEquals(listOf("ui.ring"), round(ONE_ROUND - BETWEEN))
        }

    @Test
    fun aQuietPhoneAndOneBehindAnotherAppDoNotClick() =
        sounds {
            phone.ringerMode = AudioManager.RINGER_MODE_VIBRATE
            round()
            call.value = CallState.Connected(orla, 0, null)
            assertEquals(emptyList(), round())
            phone.ringerMode = AudioManager.RINGER_MODE_NORMAL
            app.lifecycle.currentState = Lifecycle.State.STARTED
            call.value = CallState.Ended(orla, 1, null)
            assertEquals(emptyList(), round())
            app.lifecycle.currentState = Lifecycle.State.RESUMED
            assertEquals(emptyList(), round(), "Nor when he comes back")
        }

    @Test
    fun aRestoredCallIsOnTheLineWithoutAClick() {
        call.value = CallState.Connected(orla, 3_000, orla)
        sounds { assertEquals(emptyList(), round()) }
    }

    @Test
    fun answeringEndsTheRingWithAClick() =
        sounds {
            round()
            call.value = CallState.Connected(orla, 0, null)
            assertEquals(listOf("ui.unlock"), round())
            call.value = CallState.Connected(orla, 3_000, orla)
            assertEquals(emptyList(), round())
            call.value = CallState.Ended(orla, 1, null)
            assertEquals(listOf("ui.lock"), round())
        }

    @Test
    fun aPhoneThatVibratesIsFeltAndNotHeard() {
        phone.ringerMode = AudioManager.RINGER_MODE_VIBRATE
        sounds {
            assertEquals(emptyList(), round())
            assertEquals(2, touches)
            phone.ringerMode = AudioManager.RINGER_MODE_SILENT
            round()
            assertEquals(2, touches)
        }
    }
}
