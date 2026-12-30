package studio.surfaces.bench

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.SemanticsProperties.LiveRegion
import androidx.compose.ui.semantics.SemanticsProperties.Selected
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import kotlinx.collections.immutable.persistentListOf
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.kernel.StoryClock
import studio.script.model.Words
import studio.script.model.story.SoundClock
import studio.script.model.story.SoundHour
import studio.script.model.words.P62Words
import studio.surfaces.activate
import studio.surfaces.clickable
import studio.surfaces.description
import studio.surfaces.label
import studio.surfaces.spokenScreen
import studio.ui.kit.Studio
import kotlin.math.abs
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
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

    /** Two minutes long, so that it ends at another minute than the one the siren stands for. */
    @Test
    fun theReaderHearsTheHourOfEachSlipAndWhatALaidOneIsGoodFor() =
        spokenScreen({
            benchWords {
                Column {
                    hourAxis(clock, 120_000L)
                    hourRail(knownHours, clock, { clock = clock.pressed(it, 9_000L) })
                }
            }
        }) {
            fun slips() = nodes().filter { it.clickable }.map { it.description to it.config.getOrNull(Selected) }
            val names = listOf("Factory siren, on the notice, 16:20", "Street lamps go on, 18:05")
            assertEquals(names.map { it to false }, slips())
            val written = nodes().filter { it.clickable }.map { it.label }
            assertEquals(listOf("Factory siren, on the notice, 16:20", "Street lamps go on, 18:05"), written, "the eye")
            assertEquals(1, nodes().count { it.label == "Lay it where you hear it" })
            nodes().first { it.clickable }.activate()
            assertEquals(names.map { it to (it == names.first()) }, slips())
            assertEquals(0, nodes().count { it.label == "Lay it where you hear it" })
            val times = nodes().single { it.description == "Began 16:19, ended 16:21" }
            assertEquals(LiveRegionMode.Polite, times.config.getOrNull(LiveRegion))
        }

    @Test
    fun whoKnowsNoHourSeesNoRail() {
        var high = -1
        fingerScreen({
            Box {
                Box(Modifier.onSizeChanged { high = it.height }) {
                    hourRail(persistentListOf(), null, {}, Modifier.padding(top = 8.dp))
                }
            }
        }) { assertTrue(high <= 0, "$high") }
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

    /** As wide as the map is on a phone of 360 dp, between the play key and "Aa". */
    @Test
    fun theTwoTimesNeverLieOverEachOther() {
        val seen = mutableListOf<Boolean>()
        for (language in listOf("en", "hi", "hi-Latn")) {
            for (letters in listOf(1f, 1.3f, 1.5f, 2f)) {
                fingerScreen({
                    val began = Words.of(language).text(P62Words.BEGAN, "time" to "16:19")
                    val measurer = rememberTextMeasurer()
                    val style = Studio.type.label
                    val size = Density(1f, letters)
                    val (first, last) = listOf(began, "16:20").map { measurer.measure(it, style, density = size) }
                    val ends = Ends(first, last, 232f, 8f)
                    assertTrue(ends.margin + first.size.width <= 232f, "$began at $letters")
                    val between = ends.lastPx - ends.margin - first.size.width
                    if (ends.last != null) assertTrue(between >= 8f, "$began at $letters")
                    if (letters == 1f) assertNotNull(ends.last)
                    seen += ends.last == null
                }) {}
            }
        }
        assertTrue(true in seen, "at 200 % there is no room for both")
    }

    /** "Began 16:19" is twice as wide as "16:21": only the beginning reaches as far as this from the left edge. */
    @Test
    fun theBeginningStandsOnTheLeftOfTheMapAndTheEndOnItsRight() {
        val seen =
            axis(SoundClock(siren, 9_000L)) { ink ->
                val written = ink.written()
                val stands = listOf(12, 60, 140, 215).map { x -> written.any { abs(it - x) < 6 } }
                assertEquals(listOf(true, true, false, true), stands, "$written")
                assertTrue(written.all { it in 8..224 }, "$written")
                val dot = (0 until 232).filter { ink.column(it, 1..2) }.average()
                assertEquals(17.4, dot, 1.0, "nine of 120 seconds")
                written
            }
        val later = SoundHour("later", "A minute later", StoryClock(16 * 60 + 21), siren.source)
        val same = axis(SoundClock(later, 75_000L)) { it.written() }
        assertEquals(seen, same, "it began at the same minute, whatever hour says so")
    }

    private fun Ink.written() = (0 until 232).filter { column(it, 12 until high) }

    private fun <T> axis(
        clock: SoundClock,
        read: (Ink) -> T,
    ): T {
        val ink = Ink()
        var seen: T? = null
        spokenScreen({ benchWords { Box { hourAxis(clock, 120_000L, Modifier.width(232.dp).then(ink.taken)) } } }) {
            nodes()
            seen = read(ink)
        }
        return checkNotNull(seen)
    }

    /** One that lay there already just lies there, a new one comes up. 48 pixels are a second. */
    @Test
    fun theFlagGoesWithItsSoundAndComesUpOnce() {
        val ink = Ink()
        val flag = { x: Int -> ink.runs(x, 0 until 200).size }
        clock = SoundClock(siren, 9_000L)
        fingerScreen({ flagged(ink) }) {
            fun after(ms: Long) {
                pause(ms)
                ink.again()
                pause(16)
            }
            val high = flag(190)
            assertTrue(high in 16..40 && flag(170) == 0, "it hangs on the right of its place: $high")
            reel.move(10_000L)
            after(16)
            assertEquals(listOf(high, 0), listOf(flag(142), flag(122)))
            reel.move(9_000L)
            clock = SoundClock(lamps, 9_000L)
            after(32)
            assertTrue(flag(190) < high, "a new one is on its way: ${flag(190)}")
            after(400)
            assertEquals(high, flag(190))
        }
    }

    /** Its own hour and not the one that comes of it: laid a minute later, the flag looks the same. */
    @Test
    fun theFlagSaysItsOwnHour() {
        val ink = Ink()
        val seen =
            listOf(9_000L, 75_000L).map { place ->
                clock = SoundClock(siren, place)
                reel.move(place)
                fingerScreen({ flagged(ink) }) {}
                (181..250).map { x -> (0 until 200).map { ink[x, it] } }
            }
        assertEquals(seen.first(), seen.last())
    }

    @Test
    fun whoWantsNoMotionHasTheFlagAtOnce() {
        val ink = Ink()
        spokenScreen({ flagged(ink) }) {
            nodes()
            clock = SoundClock(siren, 9_000L)
            advance(16)
            ink.again()
            advance(16)
            val first = ink.runs(190, 0 until 200).size
            advance(400)
            ink.again()
            advance(16)
            assertEquals(first, ink.runs(190, 0 until 200).size)
            assertTrue(first > 0)
        }
    }

    @Composable
    private fun flagged(ink: Ink) =
        benchWords {
            Box {
                Box(Modifier.width(360.dp).height(200.dp).then(ink.taken)) {
                    laidHour(clock, reel, 36_000L, Modifier.fillMaxSize())
                }
            }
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
