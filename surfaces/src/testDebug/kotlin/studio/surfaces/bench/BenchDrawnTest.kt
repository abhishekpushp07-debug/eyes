package studio.surfaces.bench

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import kotlinx.collections.immutable.persistentListOf
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.script.model.story.LayerKind
import studio.surfaces.spokenScreen
import studio.ui.kit.Studio
import studio.ui.kit.StudioTheme
import kotlin.math.abs
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

/** What only the eye is told, read from the pixels: no word, no number and no reader would miss it. One dp is one pixel. */
@Suppress("MagicNumber")
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], qualifiers = "w360dp-h640dp-mdpi")
internal class BenchDrawnTest {
    private val bench = BenchFixture.bench
    private val ink = Ink()
    private val reel = Reel(BenchFixture.TONE)
    private var hands by mutableStateOf(Hands())
    private var mark by mutableStateOf(Mark())
    private var page by mutableStateOf(Page())
    private var accent = Color.Unspecified

    /** The tone begins at eight seconds. 48 pixels are a second, and the line stands at 180. */
    @Test
    fun underTheLineStandsWhatSoundsThere() =
        strip {
            hands = Hands(voice = 0f, room = 0f)
            for (place in listOf(7_000L, 8_000L, 9_000L)) {
                reel.jump(place)
                again()
                val begins = at(8_000L)
                assertEquals(listOf(false, true), listOf(begins - 6, begins + 6).map(::sounds), "the line at $place")
            }
        }

    @Test
    fun everyTenthSecondHasTheLongStroke() =
        strip {
            hands = Hands(voice = 0f, room = 0f)
            reel.jump(28_500L)
            again()
            val strokes =
                listOf(193, 198).map { y ->
                    (29_000L..31_000L step 1_000L).map { ink[at(it), y] != ink[240, y] }
                }
            assertEquals(listOf(listOf(false, true, false), listOf(true, true, true)), strokes)
        }

    /** Drawn without the voice itself, to see what it leaves of the hum: little where somebody speaks, all of it in a pause. */
    @Test
    fun whereSomebodySpeaksTheHumLiesInFog() =
        strip(LayerKind.ROOM) {
            reel.jump(20_500L)
            val (loud, gone) =
                listOf(100f, 0f).map { voice ->
                    hands = Hands(voice = voice)
                    again()
                    listOf(19_000L, 21_000L).map { ink.clear(at(it), 40 until 185) }
                }
            assertTrue(loud.first() < loud.last() * 0.4f, "speech, then a pause: $loud")
            assertEquals(gone.last(), loud.last(), "in the pause it is as clear as without any voice")
            assertEquals(gone.first(), gone.last(), "and without a voice it is the same everywhere")
        }

    /** The map shows the whole recording from the first moment. What lies in fog on the strip must not stand clear on it. */
    @Test
    fun theMapHidesWhatTheStripHides() =
        drawn(Modifier.size(360.dp, 48.dp), { stripMap(sceneOf(LayerKind.BEHIND), reel, { hands }) }) {
            val (loud, gone) = clearWith(Hands(), Hands(voice = 0f), columns = 82..102, rows = 12 until 36)
            assertTrue(gone > 0.3f && loud < gone * 0.4f, "the tone between 8.2 and 10.2 s: $loud, then $gone")
        }

    /** The hum is free, the tone below it is not: each lies in as much fog as the ear has of it. */
    @Test
    fun aFaintSoundLiesInItsOwnFogBelowAClearOne() =
        strip(LayerKind.BEHIND) {
            val low = Hands(voice = 50f, behind = 20f)
            val (hidden, free) = clearWith(low, low.copy(voice = 0f), columns = 170..190, rows = 40 until 185)
            assertTrue(free > 0.1f && hidden < free * 0.4f, "$hidden, then $free")
        }

    private fun FingerScreen.clearWith(
        vararg set: Hands,
        columns: IntRange,
        rows: IntRange,
    ) = set.map { next ->
        hands = next
        again()
        columns.maxOf { ink.clear(it, rows) }
    }

    @Test
    fun aTurnedHeadLeavesTheVoiceOfItsSideInThePicture() =
        strip {
            reel.jump(5_600L)
            for ((turn, seen) in mapOf(
                -100 to listOf(true, false),
                0 to listOf(true, true),
                100 to listOf(false, true),
            )) {
                hands = Hands(room = 0f, behind = 0f, turn = turn)
                again()
                assertEquals(seen, listOf(4_500L, 7_000L).map { sounds(at(it)) }, "left, then right, turned by $turn")
            }
        }

    @Test
    fun thePinGoesWithItsSoundAndIsHollowWhereItWasWrong() =
        strip {
            mark = Mark().set(15_000L, bench.lengthMs)
            reel.jump(14_000L)
            again()
            val pin = at(15_000L)
            val rows = (0 until 60).filter { ink[pin - 5, it] == accent && ink[pin + 5, it] == accent }
            assertTrue(rows.isNotEmpty(), "its head stands above its place")
            val middle = rows.average().toInt()
            assertEquals(accent, ink[pin, middle])
            mark = mark.missed()
            again()
            assertNotEquals(accent, ink[pin, middle], "hollow")
            assertEquals(accent, ink[pin - 6, middle], "and still there")
            reel.jump(16_000L)
            again()
            assertEquals(listOf(false, true), listOf(pin, at(15_000L)).map { ink[it - 6, middle] == accent })
        }

    /** The plate goes with the thumb: it is filled as far as its layer is loud. A name whose sound is gone steps back. */
    @Test
    fun aPlateIsFilledAsFarAsItsLayerIsLoud() =
        fingerScreen({
            Box {
                Box(Modifier.size(328.dp, 56.dp).then(ink.taken)) {
                    faders(persistentListOf(LayerKind.VOICE), { hands }, { hands = it })
                }
            }
        }) {
            for (level in listOf(80, 40)) {
                hands = Hands(voice = level.toFloat())
                again()
                val end = 328 * level / 100
                assertNotEquals(ink[end - 12, 50], ink[end + 8, 50], "at $level it ends at $end")
                assertEquals(ink[end + 8, 50], ink[300, 50], "at $level nothing is filled beyond")
            }
            val (up, gone) =
                listOf(5f, 0f).map { level ->
                    hands = Hands(voice = level)
                    again()
                    (20..60).maxOf { ink.clear(it, 12..44) }
                }
            assertTrue(gone < up * 0.8f, "$up, then $gone")
        }

    /** The nose is the only thing in the colour of the line. */
    @Test
    fun theHeadLooksWhereItIsTurned() =
        fingerScreen({
            accent = Studio.colors.accent
            Box { Box(Modifier.size(328.dp, 72.dp).then(ink.taken)) { turnBar({ hands }, { hands = it }) } }
        }) {
            val noses =
                listOf(-100, 0, 100).map { turn ->
                    hands = Hands(turn = turn)
                    again()
                    (0 until 328).filter { x -> (0 until 72).any { ink[x, it] == accent } }.average()
                }
            assertTrue(noses.first() < 155 && abs(noses[1] - 164) < 2 && noses.last() > 173, "$noses")
        }

    /** A stroke at the edge shows the ear, and the words lean on it. The voice stands on top and what lies behind at the bottom. */
    @Test
    fun theWordsStandOnTheirSideAndInTheHeightOfTheirLayer() =
        spokenScreen({
            benchWords { Box { Box(Modifier.width(328.dp).then(ink.taken)) { writtenSound(bench, page, true) } } }
        }) {
            fun drawn(id: String): Pair<List<Boolean>, Int> {
                page = Page(bench.marks.filter { it.id == id })
                nodes()
                ink.again()
                nodes()
                val top = (0 until ink.high).first { y -> (0 until 328).any { ink[it, y].alpha > 0.3f } }
                return listOf(1, 326).map { ink.column(it, 0 until ink.high) } to top
            }
            assertEquals(listOf(true, false), drawn("said-0").first, "from the left")
            assertEquals(listOf(false, true), drawn("said-1").first, "from the right")
            assertEquals(listOf(false, false), drawn("tone").first, "from both")
            val tops = listOf("said-0", "hum", "tone").map { drawn(it).second }
            assertTrue(tops.zipWithNext().all { (one, next) -> next > one + 8 }, "$tops")
        }

    /** They stand up in less than a quarter of a second, and at once where nothing may move. */
    @Test
    fun whatTheVoiceUncoversStandsUpInAMoment() {
        for (still in listOf(false, true)) {
            page = Page(something = true)
            fingerScreen({
                StudioTheme(dark = true, reduceMotion = still) {
                    Box { Box(Modifier.width(328.dp).then(ink.taken)) { writtenSound(bench, page, true) } }
                }
            }) {
                pause(400)
                page = Page(bench.marks.filter { it.id == "tone" })
                val seen =
                    listOf(32L, 200L, 1_000L).map { ms ->
                        pause(ms)
                        again()
                        (0 until 328).map { x -> (0 until ink.high).map { ink[x, it] } }
                    }
                assertEquals(listOf(still, true), seen.dropLast(1).map { it == seen.last() }, "still pictures: $still")
            }
        }
    }

    private fun at(ms: Long) = 180 + ((ms - reel.placeMs) * 48 / 1_000).toInt()

    /** Between the figures above and the strokes below. */
    private fun sounds(x: Int) = ink.runs(x, 40 until 185).isNotEmpty()

    /** What has changed is composed first and painted with the next frame. Asked sooner, a colour is read as it was. */
    private fun FingerScreen.again() {
        pause(16)
        ink.again()
        pause(32)
    }

    private fun strip(
        vararg only: LayerKind,
        play: FingerScreen.() -> Unit,
    ) = drawn(Modifier.size(360.dp, 200.dp), {
        accent = Studio.colors.accent
        strip(sceneOf(*only), reel, { hands }, Modifier.fillMaxSize()) { mark }
    }, play)

    @Composable
    private fun sceneOf(vararg only: LayerKind): StripScene {
        val all = benchScene()
        return remember(all) {
            val inks = all.inks.filter { only.isEmpty() || it.kind in only }
            StripScene(all.bench, inks, all.ground, all.tick)
        }
    }

    /** A window stretches its outermost box to its own size. */
    private fun drawn(
        size: Modifier,
        content: @Composable () -> Unit,
        play: FingerScreen.() -> Unit,
    ) = fingerScreen({ Box { Box(size.then(ink.taken)) { content() } } }, play)
}
