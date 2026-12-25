package studio.media

import android.media.AudioManager
import android.media.SoundPool
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.Implementation
import org.robolectric.annotation.Implements
import org.robolectric.shadows.ShadowSoundPool
import org.robolectric.shadows.ShadowSystemClock
import studio.media.audio.SoundFile
import studio.media.audio.SoundSet
import studio.media.audio.TitleSound
import studio.platform.Settings
import java.io.File
import java.time.Duration
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], shadows = [TapPool::class])
internal class TitleCueMuteTest {
    @Test
    fun masterOffCutsAPreviewBeforeTheMixerHasOpened() =
        withSound { pool ->
            cue(LONG, FULL)
            assertTrue(pool.live.isEmpty())
            update(Settings(soundEnabled = false))
            update(Settings())
            cue(LONG, FULL)
            val preview = pool.live.single()
            speaking(true)
            speaking(false)
            assertEquals(setOf(preview), pool.live)
            update(Settings(soundEnabled = false))
            assertTrue(pool.live.isEmpty())
            update(Settings())
            cue(SHORT, FULL)
            assertTrue(pool.live.single() != preview)
            foreground(false)
            assertTrue(pool.live.isEmpty())
            foreground(true)
            assertTrue(pool.live.isEmpty())
        }

    @Test
    fun transientLossCanResumeATapUnlessMutedWhilePaused() =
        withSound { pool ->
            update(Settings())
            val focus = focusListener()
            cue(LONG)
            val initial = pool.live.single()
            focus.onAudioFocusChange(AudioManager.AUDIOFOCUS_LOSS_TRANSIENT)
            assertTrue(pool.live.isEmpty())
            focus.onAudioFocusChange(AudioManager.AUDIOFOCUS_GAIN)
            assertEquals(setOf(initial), pool.live)
            focus.onAudioFocusChange(AudioManager.AUDIOFOCUS_LOSS_TRANSIENT)
            update(Settings(soundEnabled = false))
            update(Settings())
            focus.onAudioFocusChange(AudioManager.AUDIOFOCUS_GAIN)
            assertTrue(pool.live.isEmpty())
        }

    @Test
    fun aLongTapOutlivesBriefTapsButCannotReturnAfterMute() =
        withSound { pool ->
            update(Settings())
            val focus = focusListener()
            cue(LONG)
            val oldest = pool.live.single()
            repeat(STREAMS) {
                cue(SHORT, FULL)
                pool.live.remove(pool.live.single { it != oldest })
                ShadowSystemClock.advanceBy(Duration.ofMillis(TAP_MS))
            }
            assertEquals(setOf(oldest), pool.live)
            focus.onAudioFocusChange(AudioManager.AUDIOFOCUS_LOSS_TRANSIENT)
            assertTrue(pool.live.isEmpty())
            focus.onAudioFocusChange(AudioManager.AUDIOFOCUS_GAIN)
            assertEquals(setOf(oldest), pool.live)
            update(Settings(soundEnabled = false))
            assertTrue(pool.live.isEmpty())
            update(Settings())
            cue(SHORT, FULL)
            val fresh = pool.live.single()
            focus.onAudioFocusChange(AudioManager.AUDIOFOCUS_LOSS_TRANSIENT)
            focus.onAudioFocusChange(AudioManager.AUDIOFOCUS_GAIN)
            assertEquals(setOf(fresh), pool.live)
        }

    private fun TitleSound.focusListener(): AudioManager.OnAudioFocusChangeListener {
        val note = VoiceBusTest.Voice()
        voice.attach(note) {}
        assertTrue(prepareVoice(note))
        return shadowOf(checkNotNull(app.getSystemService(AudioManager::class.java))).lastAudioFocusRequest.listener
    }

    private fun withSound(block: TitleSound.(TapPool) -> Unit) {
        val cues =
            listOf(LONG, SHORT).associateWith {
                SoundFile(File(it), FULL, START, START, START, BYTES)
            }
        TitleSound(RuntimeEnvironment.getApplication(), SoundSet(cues = cues)).use { sound ->
            sound.preload()
            val pool = checkNotNull(TapPool.current)
            cues.values.forEach { pool.notifyPathLoaded(it.file.absolutePath, true) }
            sound.foreground(true)
            sound.block(pool)
        }
    }
}

/** Distinct stream IDs let the test separate simultaneous plays of the same loaded sample. */
@Implements(SoundPool::class)
internal class TapPool : ShadowSoundPool() {
    val live = mutableSetOf<Int>()
    private val paused = mutableSetOf<Int>()
    private var next = FIRST_STREAM

    @Implementation
    override fun setOnLoadCompleteListener(value: SoundPool.OnLoadCompleteListener?) {
        current = if (value == null) null else this
        super.setOnLoadCompleteListener(value)
    }

    @Implementation
    @Suppress("LongParameterList")
    fun play(
        sample: Int,
        left: Float,
        right: Float,
        priority: Int,
        loop: Int,
        rate: Float,
    ): Int {
        check(sample > INVALID_SAMPLE && left > SILENT_GAIN && right == left)
        check(priority == CUE_PRIORITY && loop == PLAY_ONCE && rate > STOPPED_RATE)
        val stream = next++
        live.add(stream)
        return stream
    }

    @Implementation
    fun autoPause() {
        paused.addAll(live)
        live.clear()
    }

    @Implementation
    fun autoResume() {
        live.addAll(paused)
        paused.clear()
    }

    @Implementation
    fun resume(stream: Int) {
        if (paused.remove(stream)) live.add(stream)
    }

    @Implementation
    fun stop(stream: Int) {
        live.remove(stream)
        paused.remove(stream)
    }

    companion object {
        var current: TapPool? = null
            private set
    }
}

private const val LONG = "long-tap"
private const val SHORT = "short-tap"
private const val FIRST_STREAM = 100
private const val INVALID_SAMPLE = 0
private const val SILENT_GAIN = 0f
private const val CUE_PRIORITY = 1
private const val PLAY_ONCE = 0
private const val STOPPED_RATE = 0f
private const val STREAMS = 6
private const val TAP_MS = 60L
private const val START = 0L
private const val FULL = 1f
private const val BYTES = 19_200L
