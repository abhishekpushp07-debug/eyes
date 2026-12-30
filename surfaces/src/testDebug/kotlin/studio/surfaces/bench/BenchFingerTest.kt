package studio.surfaces.bench

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.unit.dp
import kotlinx.collections.immutable.toPersistentList
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.script.model.story.LayerKind
import studio.script.model.story.SoundBench
import studio.ui.kit.StudioTheme
import studio.ui.kit.components.LocalHapticPlayer
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** A real finger on the strip, the map and the faders, 360 dp wide. One dp is one pixel, 24 of them are half a second. */
@Suppress("MagicNumber")
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], qualifiers = "w360dp-h640dp-mdpi")
internal class BenchFingerTest {
    private var runs = true
    private val heard = mutableListOf<Long>()
    private var offs = 0
    private val reel = Reel(9_000L, { runs }, { heard += it }) { offs++ }

    private var hands by mutableStateOf(Hands())
    private var ticks = 0

    @Test
    fun aRunningStripIsCaughtAtOnceAndARestingOneWaitsUntilTheFingerMeansIt() =
        strip {
            down(200f, 100f)
            assertEquals(listOf(9_000L), heard, "the player stands where it was touched")
            runs = false
            to(176f, 100f)
            assertEquals(9_500L, reel.placeMs)
            rest(176f)
            assertEquals(9_500L to 1, reel.placeMs to offs, "a held finger lets go without a run")
            down(200f, 100f)
            to(196f, 100f)
            assertEquals(9_500L, reel.placeMs)
            to(152f, 100f)
            assertTrue(reel.placeMs in 9_800L..10_500L, "${reel.placeMs}")
            rest(152f)
        }

    @Test
    fun aFlingRunsOnUntilTheNextTouch() =
        strip {
            runs = false
            down(300f, 100f)
            for (step in 1..6) to(300f - step * 20, 100f)
            val left = reel.placeMs
            up(180f, 100f)
            pause(200)
            val on = reel.placeMs
            assertTrue(on > left + 500, "$left $on")
            down(180f, 100f)
            val held = reel.placeMs
            pause(200)
            assertEquals(held, reel.placeMs)
            up(180f, 100f)
            assertEquals(1, offs, "a caught fling is one visit of the hand")
        }

    @Test
    fun theMapGoesThereAtOnceAndNeverPastTheEnd() =
        strip {
            down(90f, 224f)
            assertEquals(9_000L, reel.placeMs)
            to(359f, 224f)
            assertTrue(reel.placeMs > 35_800L)
            to(500f, 224f)
            up(500f, 224f)
            assertEquals(listOf(36_000L, 36_000L), listOf(reel.placeMs, heard.last()))
        }

    /** What was playing waits for the finger to go, and a fling that still runs gives way to it. */
    @Test
    fun theMapTakesTheStripFromAFlingAndGivesItBackToTheSound() =
        strip {
            runs = false
            down(300f, 100f)
            for (step in 1..6) to(300f - step * 20, 100f)
            up(180f, 100f)
            pause(48)
            down(90f, 224f)
            pause(200)
            assertEquals(9_000L to 0, reel.placeMs to offs, "the finger holds it there")
            up(90f, 224f)
            assertEquals(9_000L to 1, reel.placeMs to offs, "and lets go once")
        }

    @Test
    fun thePicturesAreReadSmallFirstAndThenAroundTheLine() {
        val asked = mutableListOf<Triple<String, IntRange, Int>>()
        val pictures =
            BenchPictures { picture, rows, shrink ->
                asked += Triple(picture.value, rows, shrink)
                ImageBitmap(2_000 / shrink, rows.count() * 128 / shrink)
            }
        val long = with(BenchFixture.bench) { SoundBench(note, file, 600_000L, layers, marks) }
        val names = long.layers.map { it.picture.value }
        val place = Reel(125_000L)
        lateinit var inks: List<LayerInk>
        fingerScreen({ inks = rememberInks(long, place, pictures) }) {
            pause(100)
            assertEquals(names.map { Triple(it, 0..14, 4) }, asked.take(3))
            assertEquals(listOf(3, 2, 4).flatMap { row -> names.map { Triple(it, row..row, 1) } }, asked.drop(3))
            asked.clear()
            place.move(600_000L)
            pause(100)
            assertEquals(listOf(14, 13).flatMap { row -> names.map { Triple(it, row..row, 1) } }, asked)
            for (ink in inks) {
                assertEquals(
                    listOf(13, 14),
                    (0..14).filter { ink.sharp(it) != null },
                    "the rest is given back",
                )
            }
            asked.clear()
            place.move(540_000L)
            pause(100)
            assertEquals(names.map { Triple(it, 12..12, 1) }, asked, "what is there already is not read again")
        }
    }

    @Test
    fun aFaderGoesWithTheThumbAndTicksOnceAtSilence() =
        faders {
            down(180f, 28f)
            to(160f, 28f)
            assertEquals(Hands(), hands, "touching is not pulling")
            to(88f, 28f)
            val half = hands.voice
            assertTrue(half in 45f..55f, "$half")
            to(16f, 28f)
            to(1f, 60f)
            assertEquals(0f to 1, hands.voice to ticks)
            to(88f, 28f)
            assertEquals(half, hands.voice, "the same thumb brings it back")
            up(88f, 28f)
        }

    @Test
    fun aDoubleTapTurnsOneLayerOffAndBringsItBack() =
        faders {
            tap(200f, 92f)
            tap(200f, 92f)
            assertEquals(listOf(100f, 0f, 100f), LayerKind.entries.map(hands::level))
            assertEquals(1, ticks)
            pause(640)
            tap(200f, 92f)
            tap(200f, 92f)
            assertEquals(listOf(100f, 100f, 100f), LayerKind.entries.map(hands::level))
            pause(640)
            tap(200f, 156f)
            pause(640)
            assertEquals(100f, hands.behind, "one tap does nothing")
        }

    /** Whoever wants no motion has the head turned at once. Everybody else sees it go, and a finger takes it on its way. */
    @Test
    fun aPressTurnsTheHeadAllTheWayAndAFingerTakesItOnItsWay() {
        for (still in listOf(true, false)) {
            hands = Hands()
            head(still) {
                down(320f, 36f)
                up(320f, 36f)
                assertEquals(still, hands.turn == 100, "still pictures: $still, turned by ${hands.turn}")
                down(200f, 36f)
                to(180f, 36f)
                to(4f, 36f)
                pause(320)
                assertEquals(-100, hands.turn, "the finger has it")
                up(4f, 36f)
            }
        }
    }

    /** One tick where the key comes, on either side, and none on the way back. */
    @Test
    fun theHandFeelsWhenTheHeadLooksToASide() =
        head {
            val felt =
                listOf(40f, 180f, 320f, 40f).map { x ->
                    tap(x, 36f)
                    pause(480)
                    hands.turn to ticks
                }
            assertEquals(listOf(-100 to 1, 0 to 1, 100 to 2, -100 to 3), felt)
        }

    private fun head(
        still: Boolean = false,
        play: FingerScreen.() -> Unit,
    ) = fingerScreen(
        {
            StudioTheme(dark = true, reduceMotion = still) {
                CompositionLocalProvider(LocalHapticPlayer provides { ticks++ }) { turnBar({ hands }, { hands = it }) }
            }
        },
        play,
    )

    private fun strip(play: FingerScreen.() -> Unit) =
        fingerScreen(
            {
                val scene = benchScene()
                Column {
                    strip(scene, reel, { Hands() }, Modifier.fillMaxWidth().height(200.dp))
                    stripMap(scene, reel, { Hands() })
                }
            },
            play,
        )

    private fun faders(play: FingerScreen.() -> Unit) =
        fingerScreen(
            {
                CompositionLocalProvider(LocalHapticPlayer provides { ticks++ }) {
                    val kinds = LayerKind.entries.toPersistentList()
                    faders(kinds, { hands }, { hands = it }, Modifier.padding(horizontal = 16.dp))
                }
            },
            play,
        )

    /** A phone says nothing at all about a finger that lies still. The next thing it says is that the finger has gone. */
    private fun FingerScreen.rest(x: Float) {
        pause(320)
        up(x, 100f)
        pause(80)
    }

    private fun FingerScreen.tap(
        x: Float,
        y: Float,
    ) {
        down(x, y)
        up(x, y)
        pause(60)
    }
}
