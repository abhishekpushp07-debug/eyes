package studio.surfaces.bench

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.kernel.StoryClock
import studio.script.model.story.SoundClock
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** One dp is one pixel, 360 wide: the strip ends at 200, the map at 248, the slips begin below 280. */
@Suppress("MagicNumber")
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], qualifiers = "w360dp-h640dp-mdpi")
internal class HourRailTest {
    private val reel = Reel(9_000L)
    private var clock by mutableStateOf<SoundClock?>(null)
    private val siren = knownHours.first()
    private val lamps = knownHours.last()

    @Test
    fun oneHourLiesAtATimeAndTheSameSlipTakesItBack() {
        val first = null.pressed(siren, 9_000L)
        assertEquals(SoundClock(siren, 9_000L), first)
        assertEquals(SoundClock(lamps, 12_000L), first.pressed(lamps, 12_000L))
        assertEquals(null, first.pressed(siren, 12_000L), "wherever the line stands by then")
    }

    @Test
    fun aPressLaysTheSlipUnderTheLineAndItGoesWithItsSound() =
        bench {
            press(40f)
            assertEquals(SoundClock(siren, 9_000L), clock)
            reel.move(11_000L)
            pause(500)
            assertEquals(9_000L, clock?.laidAtMs, "a slip lies on a sound, not under the line")
            assertEquals(StoryClock(16 * 60 + 19), clock?.begins)
            press(340f)
            assertEquals(SoundClock(lamps, 11_000L), clock)
            press(340f)
            assertEquals(null, clock)
        }

    @Test
    fun theFingerOnALaidSlipStillMovesTheStrip() =
        bench {
            clock = SoundClock(siren, 9_000L)
            pause(500)
            down(190f, 190f)
            to(170f, 190f)
            to(120f, 190f)
            pause(300)
            up(120f, 190f)
            assertTrue(reel.placeMs > 9_800L, "${reel.placeMs}")
        }

    @Test
    fun theTimesRunOutFromTheSlipAndReachBothEnds() {
        for (from in listOf(0f, 90f, 360f)) {
            assertEquals(0f, reached(0f, from, 180f, 360f, 32f))
            for (end in listOf(0f, 360f)) assertEquals(1f, reached(1f, from, end, 360f, 32f))
        }
        val near = reached(0.4f, 90f, 0f, 360f, 32f)
        val far = reached(0.4f, 90f, 360f, 360f, 32f)
        assertTrue(near == 1f && far == 0f, "$near $far")
    }

    private fun bench(play: FingerScreen.() -> Unit) =
        fingerScreen(
            {
                val scene = benchScene()
                Column {
                    Box(Modifier.fillMaxWidth().height(200.dp)) {
                        strip(scene, reel, { Hands() }, Modifier.fillMaxSize())
                        laidHour(clock, reel, scene.lengthMs, Modifier.fillMaxSize())
                    }
                    stripMap(scene, reel, { Hands() })
                    hourAxis(clock, scene.lengthMs)
                    hourRail(
                        knownHours,
                        clock,
                        { clock = clock.pressed(it, reel.placeMs) },
                        Modifier.padding(top = 8.dp),
                    )
                }
            },
            play,
        )

    private fun FingerScreen.press(x: Float) {
        down(x, 300f)
        up(x, 300f)
        pause(400)
    }
}
