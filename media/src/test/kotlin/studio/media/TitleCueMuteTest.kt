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
import kotlin.test.assertFalse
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
    fun transientGainResumesEachCueAtZeroAndRestoresItsOriginalVolume() =
        withSound { pool ->
            update(Settings(interfaceVolume = HALF))
            val focus = focusListener()
            cue(LONG)
            val ordinary = pool.live.single()
            cue(SHORT, QUARTER)
            val preview = (pool.live - ordinary).single()
            val original = mapOf(ordinary to HALF, preview to QUARTER)
            assertEquals(original, pool.volumes)

            focus.onAudioFocusChange(AudioManager.AUDIOFOCUS_LOSS_TRANSIENT)
            focus.onAudioFocusChange(AudioManager.AUDIOFOCUS_GAIN)
            assertEquals(original.mapValues { SILENT_GAIN }, pool.resumedAt)
            assertEquals(pool.resumedAt, pool.volumes)

            update(Settings(interfaceVolume = HALF, voiceVolume = HALF))
            ShadowSystemClock.advanceBy(Duration.ofMillis(RECOVERY_HALF_MS))
            assertTrue(tick())
            assertEquals(original.mapValues { it.value * HALF }, pool.volumes)
            cue(SHORT, FULL)
            val fresh = (pool.live - original.keys).single()
            assertEquals(HALF, pool.volumes.getValue(fresh))

            ShadowSystemClock.advanceBy(Duration.ofMillis(RECOVERY_HALF_MS))
            assertFalse(tick())
            assertEquals(original + (fresh to FULL), pool.volumes)
        }

    @Test
    fun anotherLossRestartsTheEnvelopeAndPermanentLossStopsIt() =
        withSound { pool ->
            update(Settings())
            val focus = focusListener()
            cue(LONG, HALF)
            val stream = pool.live.single()
            focus.onAudioFocusChange(AudioManager.AUDIOFOCUS_LOSS_TRANSIENT)
            focus.onAudioFocusChange(AudioManager.AUDIOFOCUS_GAIN)
            ShadowSystemClock.advanceBy(Duration.ofMillis(RECOVERY_HALF_MS))
            assertTrue(tick())
            assertEquals(QUARTER, pool.volumes.getValue(stream))

            focus.onAudioFocusChange(AudioManager.AUDIOFOCUS_LOSS_TRANSIENT)
            assertTrue(pool.live.isEmpty())
            focus.onAudioFocusChange(AudioManager.AUDIOFOCUS_GAIN)
            assertEquals(SILENT_GAIN, pool.resumedAt.getValue(stream))
            ShadowSystemClock.advanceBy(Duration.ofMillis(RECOVERY_HALF_MS))
            assertTrue(tick())
            assertEquals(QUARTER, pool.volumes.getValue(stream))

            focus.onAudioFocusChange(AudioManager.AUDIOFOCUS_LOSS)
            assertTrue(pool.volumes.isEmpty())
            focus.onAudioFocusChange(AudioManager.AUDIOFOCUS_GAIN)
            ShadowSystemClock.advanceBy(Duration.ofMillis(RECOVERY_HALF_MS))
            assertFalse(tick())
            foreground(false)
            foreground(true)
            assertTrue(pool.live.isEmpty())
        }

    @Test
    fun zeroInterfaceVolumeDiscardsPausedCuesButRetainsExplicitPreviews() =
        withSound { pool ->
            update(Settings())
            val focus = focusListener()
            cue(LONG)
            val ordinary = pool.live.single()
            cue(SHORT, QUARTER)
            val preview = (pool.live - ordinary).single()

            focus.onAudioFocusChange(AudioManager.AUDIOFOCUS_LOSS_TRANSIENT)
            update(Settings(interfaceVolume = SILENT_GAIN))
            focus.onAudioFocusChange(AudioManager.AUDIOFOCUS_GAIN)
            assertEquals(setOf(preview), pool.live)
            assertEquals(mapOf(preview to SILENT_GAIN), pool.resumedAt)

            ShadowSystemClock.advanceBy(Duration.ofMillis(RECOVERY_HALF_MS))
            assertTrue(tick())
            cue(LONG)
            assertEquals(setOf(preview), pool.live)
            cue(LONG, HALF)
            val fresh = (pool.live - preview).single()
            assertEquals(QUARTER, pool.volumes.getValue(fresh))

            ShadowSystemClock.advanceBy(Duration.ofMillis(RECOVERY_HALF_MS))
            tick()
            assertEquals(mapOf(preview to QUARTER, fresh to HALF), pool.volumes)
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
    val volumes = mutableMapOf<Int, Float>()
    val resumedAt = mutableMapOf<Int, Float>()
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
        check(sample > INVALID_SAMPLE && left in SILENT_GAIN..FULL && right == left)
        check(priority == CUE_PRIORITY && loop == PLAY_ONCE && rate > STOPPED_RATE)
        val stream = next++
        live.add(stream)
        volumes[stream] = left
        return stream
    }

    @Implementation
    fun setVolume(
        stream: Int,
        left: Float,
        right: Float,
    ) {
        check(left in SILENT_GAIN..FULL && right == left)
        if (stream in live || stream in paused) volumes[stream] = left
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
        if (paused.remove(stream)) {
            resumedAt[stream] = volumes.getValue(stream)
            live.add(stream)
        }
    }

    @Implementation
    fun stop(stream: Int) {
        live.remove(stream)
        paused.remove(stream)
        volumes.remove(stream)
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
private const val RECOVERY_HALF_MS = 150L
private const val START = 0L
private const val FULL = 1f
private const val HALF = 0.5f
private const val QUARTER = 0.25f
private const val BYTES = 19_200L
