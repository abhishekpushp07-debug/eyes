package studio.apps.calls.sound

import android.media.AudioManager
import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.platform.ComposeView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.compose.LocalLifecycleOwner
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import studio.engine.session.CallState
import studio.kernel.ContactId
import studio.ui.kit.components.LocalHapticPlayer
import java.time.Duration
import kotlin.test.assertEquals

/** Both rings of a round are over and the next one has not begun. */
private const val ONE_ROUND = 2_900L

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
    private val phone = RuntimeEnvironment.getApplication().getSystemService(AudioManager::class.java)

    @Before
    fun loud() {
        phone.ringerMode = AudioManager.RINGER_MODE_NORMAL
    }

    private fun mount() {
        val activity = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
        val view = ComposeView(activity).also(activity::setContentView)
        heard.clear()
        view.setContent {
            CompositionLocalProvider(LocalLifecycleOwner provides app, LocalHapticPlayer provides { touches++ }) {
                rememberCallSound(call.value, heard::add)
            }
        }
    }

    private fun round(): List<String> {
        Snapshot.sendApplyNotifications()
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(ONE_ROUND))
        return heard.toList().also { heard.clear() }
    }

    @Test
    fun anotherAppInFrontIsNotRungOver() {
        mount()
        assertEquals(listOf("ui.ring", "ui.ring"), round())
        app.lifecycle.currentState = Lifecycle.State.STARTED
        assertEquals(emptyList(), round())
        assertEquals(emptyList(), round())
        app.lifecycle.currentState = Lifecycle.State.RESUMED
        assertEquals(listOf("ui.ring", "ui.ring"), round(), "The ring begins a new round")
    }

    @Test
    fun answeringEndsTheRingWithAClick() {
        mount()
        round()
        call.value = CallState.Connected(orla, 0, null)
        assertEquals(listOf("ui.unlock"), round())
        assertEquals(emptyList(), round())
        call.value = CallState.Ended(orla, 1, null)
        assertEquals(listOf("ui.lock"), round())
    }

    @Test
    fun aPhoneThatVibratesIsFeltAndNotHeard() {
        phone.ringerMode = AudioManager.RINGER_MODE_VIBRATE
        mount()
        assertEquals(emptyList(), round())
        assertEquals(2, touches)
        phone.ringerMode = AudioManager.RINGER_MODE_SILENT
        round()
        assertEquals(2, touches)
    }
}
