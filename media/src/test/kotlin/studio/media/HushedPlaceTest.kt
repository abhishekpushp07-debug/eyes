package studio.media

import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowSystemClock
import studio.media.audio.TitleSound
import studio.platform.Settings
import java.time.Duration
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** The room goes quiet, and everything that plays in it with it. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class HushedPlaceTest {
    @Test
    fun theRoomSinksToNothingAndComesBackAsItWas() =
        inARoom {
            val before = bedLevel
            assertTrue(before > SILENT)
            hush(true, SINK_MS)
            listen(HALF_WAY_MS)
            assertEquals(before * HALF, bedLevel, "It sinks, it is not cut")
            listen(HALF_WAY_MS)
            assertEquals(SILENT, bedLevel)
            assertTrue(hushed)
            listen(LONG_MS)
            assertEquals(SILENT, bedLevel)
            hush(false, SINK_MS)
            listen(SINK_MS)
            assertEquals(before, bedLevel)
            assertFalse(hushed)
        }

    @Test
    fun whoSpeaksInTheQuietBringsNothingBack() =
        inARoom {
            hush(true, SINK_MS)
            listen(SINK_MS)
            speaking(true)
            listen(LONG_MS)
            speaking(false)
            listen(LONG_MS)
            assertEquals(SILENT, bedLevel)
            update(Settings(ambienceVolume = HALF))
            listen(LONG_MS)
            assertEquals(SILENT, bedLevel)
        }

    @Test
    fun aPhoneLaidAsideInTheQuietHearsTheRoomAgainAfterwards() =
        inARoom {
            val before = bedLevel
            hush(true, SINK_MS)
            listen(SINK_MS)
            foreground(false)
            hush(false, SINK_MS)
            foreground(true)
            listen(LONG_MS)
            assertEquals(before, bedLevel)
        }

    /** Two papers, one right after the other: the second quiet begins while the first still sinks. */
    @Test
    fun aSecondQuietInTheMiddleOfTheFirstLeavesNoSilenceBehind() =
        inARoom {
            val before = bedLevel
            hush(true, SINK_MS)
            listen(HALF_WAY_MS)
            hush(true, SINK_MS)
            listen(HALF_WAY_MS)
            hush(false, SINK_MS)
            listen(HALF_WAY_MS)
            hush(true, SINK_MS)
            hush(false, SINK_MS)
            listen(SINK_MS)
            assertEquals(before, bedLevel)
        }

    /** The room is gone, and the next page plays something else. */
    @Test
    fun theBedOfTheNextPageIsHeard() =
        inARoom {
            val before = bedLevel
            hush(true, SINK_MS)
            listen(SINK_MS)
            hush(false, SINK_MS)
            bed("crowd", SINK_MS)
            listen(LONG_MS)
            assertEquals(before, bedLevel)
        }

    private fun inARoom(play: TitleSound.() -> Unit) =
        TitleSound(RuntimeEnvironment.getApplication()).use { sound ->
            sound.update(Settings())
            sound.foreground(true)
            sound.bed("room-tone", SINK_MS)
            sound.listen(LONG_MS)
            sound.play()
        }

    private fun TitleSound.listen(ms: Int) {
        ShadowSystemClock.advanceBy(Duration.ofMillis(ms.toLong()))
        val _ = tick()
    }

    private companion object {
        const val SINK_MS = 120
        const val HALF_WAY_MS = 60
        const val LONG_MS = 1_200
        const val SILENT = 0f
        const val HALF = 0.5f
    }
}
