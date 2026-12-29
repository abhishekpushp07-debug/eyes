package studio.surfaces.bench

import android.media.AudioManager
import android.provider.Settings
import android.view.accessibility.AccessibilityManager
import android.view.accessibility.CaptioningManager
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import kotlin.test.Test
import kotlin.test.assertEquals

/** The three reasons that only a phone can give, each turned on and off while the bench is open. */
@Suppress("MagicNumber")
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class SilenceTest {
    private val phone = RuntimeEnvironment.getApplication()
    private var now = WordReasons()

    @Test
    fun captionsReaderAndVolumeCountFromTheMomentTheyChange() {
        volume(5)
        fingerScreen({ now = rememberWordReasons(false, BenchWords(null, false) {}) }) {
            assertEquals(WordReasons(), now)
            val captions = shadowOf(phone.getSystemService(CaptioningManager::class.java))
            captions.setEnabled(true)
            pause(50)
            assertEquals(WordReasons(phone = PhoneSays(captions = true)), now)
            captions.setEnabled(false)
            val reader = shadowOf(phone.getSystemService(AccessibilityManager::class.java))
            reader.setTouchExplorationEnabled(true)
            pause(50)
            assertEquals(WordReasons(phone = PhoneSays(reader = true)), now)
            reader.setTouchExplorationEnabled(false)
            volume(0)
            pause(50)
            assertEquals(WordReasons(phone = PhoneSays(silent = true)), now)
            volume(5)
            pause(50)
            assertEquals(WordReasons(), now)
        }
    }

    /** A real phone writes the volume into its settings, and the bench listens there. */
    private fun volume(level: Int) {
        phone.getSystemService(AudioManager::class.java).setStreamVolume(AudioManager.STREAM_MUSIC, level, 0)
        phone.contentResolver.notifyChange(Settings.System.CONTENT_URI, null)
    }
}
