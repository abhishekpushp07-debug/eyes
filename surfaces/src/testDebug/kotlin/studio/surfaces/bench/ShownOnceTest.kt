package studio.surfaces.bench

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.bench.Bench.Mix
import studio.script.model.story.LayerKind
import studio.ui.kit.StudioTheme
import kotlin.math.abs
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** What a player is told once: that a fader moves, and that the head turns. Whoever has done it is never told again. */
@Suppress("MagicNumber")
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], qualifiers = "w360dp-h640dp-mdpi")
internal class ShownOnceTest {
    private val bench = BenchFixture.bench
    private val audio = QuietAudio(BenchFixture.TONE)
    private val desk = BenchDesk(bench, BenchFixture.TONE)
    private val ink = Ink()
    private var due by mutableStateOf(true)
    private var open by mutableStateOf(true)
    private var known = 0

    @Test
    fun theVoiceGoesALittleDownAndComesBackOnceAndUncoversNothing() =
        plates {
            pause(600)
            assertEquals(Mix(), audio.mix, "a page that has just come is left alone")
            val way =
                List(100) {
                    pause(16)
                    assertEquals(desk.hands.mix(), audio.mix, "the ear has what the plate shows")
                    assertFalse(desk.hands.changed, "no hand has changed anything, so there is nothing to put back")
                    audio.mix.voice
                }
            assertTrue(way.min() in 70..80, "$way")
            assertEquals(100 to 1, way.last() to known)
            for (voice in way.distinct()) {
                for (mark in bench.marks) {
                    val page = bench.page(mark.fromMs, Mix())
                    assertEquals(page, bench.page(mark.fromMs, Mix(voice = voice)), "${mark.id}, the voice at $voice")
                }
            }
            assertFalse(words(PLATE), "it has shown it and does not say it too")
            due = true
            desk.set(Hands(room = 40f))
            pause(3_000)
            assertEquals(
                Mix(room = 40) to 1,
                audio.mix to known,
                "nothing moved, so nothing was shown, and nothing is spent",
            )
        }

    @Test
    fun aFingerTakesTheMovingPlateAndNothingJumpsUnderIt() =
        plates {
            pause(1_100)
            down(200f, 28f)
            to(180f, 28f)
            val held = desk.hands.level(LayerKind.VOICE)
            assertTrue(held < 95f, "it was on its way: $held")
            to(178f, 28f)
            assertTrue(abs(desk.hands.voice - held) < 3f, "$held, then ${desk.hands.voice}")
            to(100f, 28f)
            up(100f, 28f)
            val left = desk.hands
            assertTrue(left.voice in 30f..70f, "${left.voice}")
            pause(3_000)
            assertEquals(left, desk.hands)
            assertEquals(false to 1, due to known)
        }

    @Test
    fun aDoubleTapOnTheMovingPlateBringsTheWholeVoiceBack() =
        plates {
            pause(1_100)
            assertTrue(desk.hands.level(LayerKind.VOICE) < 95)
            desk.set(desk.hands.toggled(LayerKind.VOICE))
            assertEquals(0f, desk.hands.voice)
            desk.set(desk.hands.toggled(LayerKind.VOICE))
            assertEquals(100f, desk.hands.voice)
        }

    @Test
    fun aHandOnAnotherPlateSendsTheVoiceHome() =
        plates {
            pause(1_100)
            assertTrue(audio.mix.voice < 95)
            desk.set(desk.hands.moved(LayerKind.ROOM, 60f))
            pause(16)
            assertEquals(Mix(room = 60), audio.mix)
        }

    @Test
    fun whoeverLeavesBeforeItIsOverHasSeenNothing() =
        plates {
            pause(1_100)
            open = false
            pause(50)
            assertEquals(100f to 0, desk.hands.level(LayerKind.VOICE) to known)
            open = true
            pause(3_000)
            assertEquals(100f to 1, desk.hands.level(LayerKind.VOICE) to known)
        }

    @Test
    fun withStillPicturesThePlateSaysItUntilOneWasMovedAndAReaderHasStepsInstead() {
        for ((still, reader) in listOf(true to false, false to true, true to true)) {
            due = true
            desk.set(Hands())
            val before = known
            plates(still, reader) {
                pause(3_000)
                assertEquals(Mix() to before, audio.mix to known, "nothing moves by itself")
                val says = listOf(PLATE, 68..116).map { words(it) }
                assertEquals(
                    listOf(!reader, false),
                    says,
                    "on the voice alone, and never where a slide moves the reader",
                )
                down(200f, 92f)
                to(180f, 92f)
                to(150f, 92f)
                up(150f, 92f)
                assertEquals(before + 1, known, "any of them will do")
                assertFalse(words(PLATE))
            }
        }
    }

    @Test
    fun whoKnowsItIsLeftAlone() {
        due = false
        for (still in listOf(true, false)) {
            plates(still) {
                val way = List(60) { pause(50).let { audio.mix } }
                assertEquals(setOf(Mix()), way.toSet())
                assertFalse(words(PLATE))
            }
        }
    }

    /** They stand where a key will stand, so the first turn takes them away for good, and nothing on the page moves. */
    @Test
    fun theWordsBesideTheHeadGoWithTheFirstTurn() {
        for (scale in listOf(1f, 1.5f, 2f)) {
            for (language in listOf("en", "hi", "hi-Latn")) {
                due = true
                desk.set(Hands())
                fingerScreen({
                    CompositionLocalProvider(LocalDensity provides Density(1f, scale)) {
                        benchWords(language) {
                            // A window stretches its outermost box to its own size.
                            Box { Box(Modifier.width(328.dp).then(ink.taken)) { askedSide(desk, coach()) {} } }
                        }
                    }
                }) {
                    val seen = "$language at $scale"
                    val before = known
                    assertEquals(listOf(true, false), sides(), "$seen: looking ahead")
                    val high = ink.high
                    down(164f, 36f)
                    to(140f, 36f)
                    to(115f, 36f)
                    up(115f, 36f)
                    assertTrue(desk.hands.turn in -49..-10, "$seen: ${desk.hands.turn}")
                    assertEquals(listOf(false, false), sides(), "$seen: a little turned")
                    down(164f, 36f)
                    up(164f, 36f)
                    pause(400)
                    assertEquals(0 to before + 1, desk.hands.turn to known, seen)
                    assertEquals(listOf(false, false), sides(), "$seen: ahead again")
                    assertEquals(high, ink.high, seen)
                }
            }
        }
    }

    private fun FingerScreen.words(rows: IntRange): Boolean {
        ink.again()
        pause(32)
        return (190..300).any { ink.runs(it, rows).isNotEmpty() }
    }

    private fun FingerScreen.sides(): List<Boolean> {
        ink.again()
        pause(32)
        return listOf(0..124, 204..327).map { side -> side.any { ink.column(it, 0..<ink.high) } }
    }

    @Composable
    private fun coach() =
        remember(due) {
            PullCoach(due) {
                due = false
                known++
            }
        }

    /** Three plates of 56 with 8 between them. */
    private fun plates(
        still: Boolean = false,
        reader: Boolean = false,
        play: FingerScreen.() -> Unit,
    ) {
        desk.open { _, _ -> audio }
        fingerScreen({
            StudioTheme(dark = true, reduceMotion = still) {
                Box {
                    Box(Modifier.size(328.dp, 184.dp).then(ink.taken)) { if (open) benchFaders(desk, coach(), reader) }
                }
            }
        }, play)
    }

    private companion object {
        val PLATE = 4..52
    }
}
