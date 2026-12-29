package studio.surfaces.bench

import android.graphics.Bitmap
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageBitmapConfig
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import kotlinx.collections.immutable.persistentListOf
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import studio.engine.bench.Bench.Mix
import studio.engine.bench.clarity
import studio.kernel.AssetId
import studio.script.model.story.SoundBench
import studio.script.model.story.SoundMark
import studio.ui.kit.StudioTheme
import studio.ui.testkit.ViewFrames
import java.lang.ref.WeakReference
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue
import studio.testkit.Bench as Clock

/**
 * The longest recording that a bench may have, with forty marks, on the small screen of a weak phone. What only a phone can tell
 * stands open in phase-62-numbers.md.
 */
@Suppress("MagicNumber")
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], qualifiers = "w360dp-h640dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
internal class BenchBudgetTest {
    private val long =
        SoundBench(
            AssetId("long"),
            AssetId("long-layers"),
            SoundBench.MAX_MS,
            BenchFixture.bench.layers,
            List(40) { SoundMark("mark-$it", it * 15_000L, it * 15_000L + 9_000L, "What is heard there", it % 4) },
        ).also { check(it.valid()) }
    private val desk = BenchDesk(long)
    private var open by mutableStateOf(true)
    private var scene: StripScene? = null
    private val made = mutableListOf<WeakReference<ImageBitmap>>()
    private var most = 0
    private var place = 0L

    /** Pictures as large as those of the tools. They count what lies in memory while one more is made. */
    private val phone =
        BenchPhone(
            { BenchSounds { _, at -> QuietAudio(at) } },
            { RoomSounds { _, _, _, _ -> QuietTurns() } },
            { _, rows, shrink ->
                ImageBitmap(2_000 / shrink, rows.count() * 128 / shrink, ImageBitmapConfig.Alpha8).also {
                    made += WeakReference(it)
                    most = maxOf(most, held() + it.bytes())
                }
            },
            { false },
            { BenchWords(false, false) {} },
        )

    private fun ImageBitmap.bytes() = width * height

    private fun held() =
        scene?.inks.orEmpty().sumOf { ink ->
            (ink.whole?.bytes() ?: 0) + (0..14).sumOf { ink.sharp(it)?.bytes() ?: 0 }
        }

    @Composable
    private fun strips() {
        val shown = rememberScene(desk.bench, desk.reel, phone.pictures)
        SideEffect { scene = shown }
        strip(shown, desk.reel, { desk.hands }, Modifier.fillMaxSize())
    }

    @Test
    fun aWayThroughTheWholeRecordingHoldsThreeMegabytesAndLeavingGivesThemBack() {
        fingerScreen({ if (open) strips() }) {
            for (place in (0L..600_000L step 20_000L) + listOf(0L, 599_000L, 300_000L)) {
                desk.reel.jump(place)
                pause(50)
                assertTrue(held() <= 3_024_000, "$place")
            }
            assertEquals(3_024_000, most, "three small wholes and nine sharp rows, never 6 MB")
            assertTrue(made.size > 45, "all of them were read once: ${made.size}")
            open = false
            pause(50)
            scene = null
            assertEquals(0, left(), "nothing of it stays")
        }
    }

    private fun left(): Int {
        repeat(50) {
            System.gc()
            if (made.all { it.get() == null }) return 0
            Thread.sleep(10)
        }
        return made.count { it.get() != null }
    }

    @Test
    fun theFirstPictureOfTheWholeBenchStandsInATenthOfASecond() {
        val bitmap = Bitmap.createBitmap(720, 1_280, Bitmap.Config.ARGB_8888)
        val frames = ViewFrames()
        open = false
        frames.mount { view ->
            view.setContent {
                benchWords { StudioTheme(dark = true) { if (open) benchScreen(desk, phone, persistentListOf()) {} } }
            }
            val shown =
                Clock.ownMedianMs(warmup = 25) {
                    open = true
                    frames.advance(16)
                    view.draw(android.graphics.Canvas(bitmap))
                    assertNotEquals(0, bitmap.getPixel(360, 400))
                    open = false
                    frames.advance(16)
                    bitmap.eraseColor(0)
                }
            assertTrue(shown < 100, "$shown ms")
        }
    }

    /** Only the running time costs a frame some bytes: Compose makes them for every sign that it draws. */
    @Test
    fun aFingerThatDragsMakesNoGarbage() {
        val frames = ViewFrames()
        frames.mount { view ->
            view.setContent {
                benchWords {
                    StudioTheme(dark = true) { strips() }
                }
            }
            frames.advance(50)
            val tape = Tape.strip(3f, long.lengthMs)
            val map = Tape.map(1_080f, long.lengthMs)
            val picture = TapeBrush(checkNotNull(scene), tape, 3f, 48f)
            val whole = TapeBrush(checkNotNull(scene), map, 3f, 24f, 24f)
            val hands = Hands(voice = 40f)
            val mark = Mark(2_500L)
            val made =
                garbage {
                    val shift = 540 - tape.px(place)
                    with(picture) {
                        tape(shift, hands)
                        pin(shift, mark, Color.Red)
                        line(540f, Color.Red)
                    }
                    with(whole) {
                        tape(0f, hands)
                        pin(0f, mark, Color.Red)
                        sight(map.px(place), 60f, Color.Red)
                    }
                }
            assertTrue(made < 20, "less than one byte a draw is the counter itself: $made")
        }
    }

    /**
     * What twenty draws leave behind while a finger pulls, once everything is ready. The desktop now and then puts a lump of its
     * own between them, so the smallest of ten rounds counts. The rounds are short: after hundreds of draws its compiler takes
     * garbage away that a phone would keep.
     */
    private fun garbage(draw: DrawScope.() -> Unit): Long {
        val canvas = Canvas(ImageBitmap(1_080, 600))
        val scope = CanvasDrawScope()
        val density = Density(3f)

        fun all() {
            for (step in 0L until 20L) {
                place = step * 1_000L
                scope.draw(density, LayoutDirection.Ltr, canvas, Size(1_080f, 600f), draw)
            }
        }
        all()
        val counting = -allocated() + allocated()
        return LongArray(10) {
            val before = allocated()
            all()
            allocated() - before - counting
        }.min()
    }

    @Test
    fun whatFortyMarksSayIsKnownInATenthOfAMillisecond() {
        val mix = Mix(voice = 40, room = 80, behind = 90, turn = 30)
        val rule = Clock.ownMedianMs(warmup = 2_000, runs = 50) { for (mark in long.marks) long.clarity(mark, mix) }
        val caught = Caught(long)
        var at = 0L
        val page =
            Clock.ownMedianMs(warmup = 2_000, runs = 2_000) {
                caught.page(at, true, mix)
                at += 16L
            }
        assertTrue(rule < 0.1, "$rule ms")
        assertTrue(page < 1, "$page ms")
    }
}

/** By name, because the classes of Android do not know the memory counter of the desktop. */
private fun allocated(): Long {
    val threads = Class.forName("java.lang.management.ManagementFactory").getMethod("getThreadMXBean").invoke(null)
    val count = Class.forName("com.sun.management.ThreadMXBean").getMethod("getCurrentThreadAllocatedBytes")
    return count.invoke(threads) as Long
}
