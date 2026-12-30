package studio.surfaces.bench

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.SemanticsProperties.LiveRegion
import androidx.compose.ui.semantics.SemanticsProperties.Selected
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.bench.Bench
import studio.script.model.ir.Target
import studio.script.model.story.SoundClock
import studio.script.model.story.SoundSide
import studio.script.model.story.SoundTable
import studio.surfaces.SpokenScreen
import studio.surfaces.activate
import studio.surfaces.clickable
import studio.surfaces.description
import studio.surfaces.label
import studio.surfaces.spokenScreen
import studio.ui.kit.components.LocalHapticPlayer
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The whole bench, moved by its own keys. One recording lies on it, and two hours are known. */
@Suppress("MagicNumber")
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class BenchScreenTest {
    private val bench = BenchFixture.bench
    private val audio = QuietAudio(BenchFixture.TONE)
    private val ticks = mutableListOf<Long>()
    private val desk = BenchDesk(bench, BenchFixture.TONE)
    private val said = mutableListOf<Target>()
    private val siren = knownHours.first()

    @Before fun aPhoneThatCanBeHeard() = loudPhone()

    @Test
    fun aFaderMovesPictureSoundAndWordsAndTheVoiceLiesOnTop() =
        screen(Bench.Form.MOMENT) {
            assertEquals(listOf("Voice", "Room", "Behind"), listOf("Behind", "Voice", "Room").sortedBy { top(it) })
            assertEquals(0, count("tone"), "nobody has asked for words")
            val lit = { nodes().single { it.description == "Show sounds in words" }.config.getOrNull(Selected) }
            assertEquals(false, lit())
            press("Show sounds in words")
            assertEquals(true, lit())
            assertEquals(listOf(1, 0), listOf("Something behind the voice", "tone").map { count(it) })
            press("Voice")
            assertEquals(listOf(0, 0), listOf(desk.hands.voice.toInt(), audio.mix.voice))
            assertEquals(listOf(0, 1), listOf("Something behind the voice", "tone").map { count(it) })
            press("Show sounds in words")
            assertEquals(0, count("tone"), "and sent away again")
        }

    @Test
    fun whoTurnedTheVoicesOfTheGameOffReadsThem() =
        screen(Bench.Form.MOMENT, silent = true) {
            assertEquals(listOf(1, 0), listOf("Something behind", "Show sounds in words").map { count(it) })
        }

    @Test
    fun aRecordingThatCannotBeHeardIsRead() =
        screen(Bench.Form.MOMENT) {
            assertEquals(listOf(0, 1), listOf("Something behind", "Play").map { count(it) })
            audio.run.value = BenchRun.BROKEN
            assertEquals(listOf(1, 0), listOf("Something behind", "Play").map { count(it) })
            assertEquals(0, count("Show sounds in words"), "there is nothing else to choose")
        }

    @Test
    fun theStripRunsWithTheSoundAndTheSoundEndsWithTheScreen() {
        screen(Bench.Form.MOMENT) {
            press("Play")
            audio.placeMs = 9_500L
            assertEquals(1, count("Pause"))
            assertEquals(BenchRun.RUNS to 9_500L, desk.run to desk.reel.placeMs)
        }
        assertEquals("closed", audio.told.last())
        assertEquals(BenchRun.RESTS to 9_500L, desk.run to desk.reel.placeMs)
        assertNull(desk.audio)
    }

    /** Without a sound the hand learns that there is something new to read. It learns nothing that the voice still covers. */
    @Test
    fun whoeverGoesByWordsFeelsNewOnesCome() {
        // In the pause before the second voice the hum lies open to every ear. Then the voice covers it again.
        val pause = listOf(5_500L, 6_100L)
        for ((voice, words) in listOf(100f to pause, 0f to listOf(8_000L, 10_600L))) {
            for (reads in listOf(true, false)) {
                desk.set(Hands(voice = voice))
                ticks.clear()
                screen(Bench.Form.MOMENT, silent = reads) {
                    press("Play")
                    for (at in 5_500L..12_000L step 100) {
                        audio.placeMs = at
                        nodes()
                    }
                    assertEquals(if (reads) words else emptyList(), ticks, "voice $voice")
                    press("Pause")
                    nodes()
                    assertEquals(if (reads) words else emptyList(), ticks, "it rests")
                }
            }
        }
    }

    @Test
    fun theKeyAnswersWithTheHourOnceASlipIsLaidAndMovesNoFader() =
        screen(Bench.Form.CLOCK) {
            val high = top("Voice")
            assertEquals(0, nodes().count { "This is it" in it.label })
            press("Factory siren, on the notice, 16:20")
            advance(MEANT)
            assertEquals(SoundClock(siren, BenchFixture.TONE), desk.clock)
            assertEquals(high, top("Voice"))
            assertEquals(1, count("Began 16:19, ended 16:20"))
            pick("This is it: 16:19")
            assertEquals(listOf<Target>(SoundClock(siren, BenchFixture.TONE).answer), said)
        }

    /** Known hours are at hand on every question, and in the way of none: only the one that asks for an hour has them on top. */
    @Test
    fun theSlipsStandBelowTheFadersWhereNobodyAsksForAnHour() {
        val slip = "Factory siren, on the notice, 16:20"
        val say = "Lay it where you hear it"
        for (form in listOf(Bench.Form.MOMENT, Bench.Form.SIDE)) {
            screen(form) {
                val order = listOf("Behind", slip, say)
                assertEquals(order, order.reversed().sortedBy { top(it) }, "$form")
                val high = order.dropLast(1).map { top(it) }
                press(slip)
                assertEquals(1, count("Began 16:19, ended 16:20"), "$form")
                assertEquals(high, order.dropLast(1).map { top(it) }, "$form: laying one moves nothing")
                assertEquals(0, count(say), "what came of it stands in the same place")
                press(slip)
            }
        }
        screen(Bench.Form.CLOCK) {
            assertEquals(listOf(say, slip, "Voice"), listOf("Voice", slip, say).sortedBy { top(it) })
        }
    }

    /** Nobody asked for them, so the recording does not grow small for them. */
    @Test
    fun onALowGlassTheSlipsWaitInTheEdgeUntilTheyArePulledUp() =
        screen(Bench.Form.MOMENT, glass = 490.dp to 1f) {
            val slip = { nodes().single { "Factory siren" in it.description }.boundsInRoot.height }
            val strip = { nodes().single { it.description == "Place in the recording" }.size.height }
            assertTrue(strip() > 150, "${strip()}")
            assertEquals(28f, slip())
            touch(listOf(396f, 370f, 320f, 250f).map { Offset(200f, it) })
            advance(1_000)
            assertTrue(slip() >= 48f, "${slip()}")
            assertEquals(Hands(), desk.hands, "a pull upwards moves no fader")
        }

    @Test
    fun theKeySaysTheSideTheHeadLooksTo() =
        screen(Bench.Form.SIDE) {
            for (turn in listOf(-100f, 100f)) {
                desk.set(desk.hands.turned(turn))
                nodes()
                advance(MEANT)
                pick(if (turn < 0) "From the left" else "From the right")
            }
            assertEquals(listOf(SoundSide.LEFT, SoundSide.RIGHT).map { Bench.side(bench.note, it) }, said)
        }

    /** The head belongs to the question about a side. Elsewhere nothing could bring it back. */
    @Test
    fun onlyTheQuestionAboutASideKeepsATurnedHead() {
        for ((form, turn) in listOf(Bench.Form.SIDE to -100, Bench.Form.MOMENT to 0)) {
            desk.set(Hands(turn = -100))
            screen(form) {
                nodes()
                assertEquals(turn, desk.hands.turn)
            }
        }
    }

    @Test
    fun theKeyAnswersWithTheMarkedPlace() =
        screen(Bench.Form.MOMENT) {
            pick("Mark here")
            nodes()
            advance(MEANT)
            press("This is it: Second 9")
            assertEquals(listOf(Bench.moment(bench.note, BenchFixture.TONE)), said)
        }

    /** While the strip runs, words stay as long as it takes to read them. At rest there is only what lies there. */
    @Test
    fun wordsStayUntilTheyAreReadAndOnlySpeakUpWhereNobodyHears() {
        val passed = "Iron wheels"
        for ((silent, aloud) in listOf(false to null, true to LiveRegionMode.Polite)) {
            desk.set(Hands(voice = 0f))
            screen(Bench.Form.MOMENT, silent, asked = true) {
                press("Play")
                audio.placeMs = 11_800L
                assertEquals(1, count(passed))
                audio.placeMs = 12_400L
                assertEquals(1, count(passed), "it is over and can still be read")
                assertEquals(aloud, nodes().single { passed in it.description }.config.getOrNull(LiveRegion))
                press("Pause")
                assertEquals(0, count(passed))
                val rests = nodes().single { "A low even hum" in it.description }
                assertEquals(LiveRegionMode.Polite, rests.config.getOrNull(LiveRegion))
            }
        }
    }

    @Test
    fun largeWordsLeaveTheStripTheTimeAndTheHeightOfASlip() {
        desk.set(Hands(voice = 0f))
        screen(Bench.Form.MOMENT, asked = true, glass = 460.dp to 2f) {
            val strip = nodes().single { it.description == "Place in the recording" }
            // A phone lets large lines grow less than the desk does, so the line is asked and not counted.
            val line = with(Density(1f, 2f)) { 20.sp.roundToPx() }
            assertEquals(line + line + 8, strip.size.height)
        }
    }

    private fun screen(
        form: Bench.Form,
        silent: Boolean = false,
        asked: Boolean = false,
        glass: Pair<Dp, Float> = 800.dp to 1f,
        play: SpokenScreen.() -> Unit,
    ) {
        val quiet = BenchFixture.phone({ _, _ -> audio }, wish = asked)
        val phone = BenchPhone(quiet.sounds, quiet.rooms, quiet.pictures, { silent }, quiet.words)
        val (high, letters) = glass
        spokenScreen({
            CompositionLocalProvider(
                LocalDensity provides Density(1f, letters),
                LocalHapticPlayer provides { ticks += audio.placeMs },
            ) {
                Box {
                    Box(Modifier.height(high)) {
                        benchWords { askedBench(desk, phone, form, SoundTable(emptyList(), knownHours)) { said += it } }
                    }
                }
            }
        }, play)
    }

    private fun SpokenScreen.press(name: String) = nodes().single { it.clickable && it.description == name }.activate()

    private fun SpokenScreen.count(words: String) = nodes().count { words in it.description }

    private fun SpokenScreen.top(name: String) =
        nodes().first { name == it.description || name == it.label }.boundsInRoot.top

    private companion object {
        const val MEANT = 500L
    }
}
