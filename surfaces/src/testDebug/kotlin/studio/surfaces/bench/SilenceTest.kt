package studio.surfaces.bench

import android.media.AudioManager
import android.provider.Settings
import android.view.accessibility.AccessibilityManager
import android.view.accessibility.CaptioningManager
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import studio.engine.bench.Bench
import studio.script.model.Words
import studio.script.model.story.SoundTable
import studio.script.model.words.P62Words
import studio.surfaces.label
import studio.surfaces.spokenScreen
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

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

    /** Without volume the running words are all there is, so the reader says each new one at once. */
    @Test
    fun aMutePhoneSaysNewWordsWhileTheRecordingRuns() {
        for (level in listOf(0, 5)) {
            volume(level)
            val audio = QuietAudio(BenchFixture.TONE)
            val desk = BenchDesk(BenchFixture.bench, BenchFixture.TONE)
            val asked = SoundTable(emptyList(), emptyList())
            spokenScreen({
                benchWords { askedBench(desk, BenchFixture.phone({ _, _ -> audio }), Bench.Form.MOMENT, asked) {} }
            }) {
                nodes()
                audio.run.value = BenchRun.RUNS
                val live = nodes().count { it.config.getOrNull(SemanticsProperties.LiveRegion) != null }
                assertEquals(if (level == 0) 1 else 0, live, "volume $level")
            }
        }
    }

    /** Files that are gone are told to everybody. A plug that was pulled is no news to who turned the sound off. */
    @Test
    fun whoeverWaitsForASoundIsToldWhyNoneComes() {
        val words = Words.of("en")
        for (level in listOf(5, 0)) {
            volume(level)
            val audio = QuietAudio(BenchFixture.TONE)
            val desk = BenchDesk(BenchFixture.bench, BenchFixture.TONE)
            val asked = SoundTable(emptyList(), emptyList())
            spokenScreen({
                benchWords { askedBench(desk, BenchFixture.phone({ _, _ -> audio }), Bench.Form.MOMENT, asked) {} }
            }) {
                fun told() =
                    nodes()
                        .filter { it.config.getOrNull(SemanticsProperties.LiveRegion) == LiveRegionMode.Polite }
                        .map { it.label }
                        .filter { line -> listOf(P62Words.MUTED, P62Words.GONE).any { words.text(it) == line } }
                assertEquals(emptyList(), told())
                audio.mute.value = true
                assertEquals(listOf(words.text(P62Words.MUTED)).filter { level > 0 }, told(), "volume $level")
                assertEquals(By.WORDS, desk.by)
                audio.mute.value = false
                assertEquals(emptyList(), told())
                assertEquals(if (level == 0) By.WORDS else By.BOTH, desk.by)
                audio.run.value = BenchRun.BROKEN
                assertEquals(listOf(words.text(P62Words.GONE)), told(), "volume $level")
            }
        }
    }

    /** The volume is up and he reads. The strip stays where he stops it, and the mark lies where the words began. */
    @Test
    fun whoReadsCaptionsWithALoudPhoneStopsWhereHeWillAndMarksWhereTheWordsBegan() {
        volume(5)
        shadowOf(phone.getSystemService(CaptioningManager::class.java)).setEnabled(true)
        val audio = QuietAudio(START)
        val desk = BenchDesk(BenchFixture.bench).apply { set(Hands(voice = Hands.NONE)) }
        val asked = SoundTable(emptyList(), emptyList())
        val phone = BenchFixture.phone({ _, _ -> audio }, wish = null)
        spokenScreen({ benchWords { askedBench(desk, phone, Bench.Form.MOMENT, asked) {} } }) {
            val words = Words.of("en")
            press(words.text(P62Words.PLAY))
            for (at in 7_000L..9_800L step 100) {
                audio.placeMs = at
                nodes()
            }
            press(words.text(P62Words.PAUSE))
            assertEquals(9_800L, desk.reel.placeMs)
            press(words.text(P62Words.MARK))
            assertTrue(checkNotNull(desk.mark.pinMs) in 8_000L..8_020L, "the tone is 26 signs long: ${desk.mark.pinMs}")
        }
    }

    /** A real phone writes the volume into its settings, and the bench listens there. */
    private fun volume(level: Int) {
        phone.getSystemService(AudioManager::class.java).setStreamVolume(AudioManager.STREAM_MUSIC, level, 0)
        phone.contentResolver.notifyChange(Settings.System.CONTENT_URI, null)
    }
}
