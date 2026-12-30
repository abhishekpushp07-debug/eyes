package studio.surfaces.bench

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.bench.Bench
import studio.script.model.Words
import studio.script.model.story.LayerKind
import studio.script.model.story.SoundBench
import studio.script.model.story.SoundMark
import studio.script.model.story.SoundTable
import studio.script.model.words.P62Words
import studio.surfaces.SpokenScreen
import studio.surfaces.description
import studio.surfaces.label
import studio.surfaces.spokenScreen
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** What each instrument tells the reader, on the bench as it is composed. */
@Suppress("MagicNumber")
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class SpokenBenchTest {
    private val words = Words.of("en")
    private val audio = QuietAudio(BenchFixture.TONE)
    private val desk = BenchDesk(BenchFixture.bench, BenchFixture.TONE)

    private val bench = BenchFixture.bench

    private fun bench(
        titleSilent: Boolean = false,
        play: SpokenScreen.() -> Unit,
    ) {
        loudPhone()
        val phone = BenchFixture.phone({ _, _ -> audio }, silent = titleSilent)
        spokenScreen({
            benchWords { askedBench(desk, phone, Bench.Form.MOMENT, SoundTable(emptyList(), emptyList())) {} }
        }, play)
    }

    private val SemanticsNode.state get() = config.getOrNull(SemanticsProperties.StateDescription)

    private fun SpokenScreen.named(key: String) = nodes().single { it.description == words.text(key) }

    private fun SpokenScreen.move(
        key: String,
        to: Float,
    ) = check(named(key).config[SemanticsActions.SetProgress].action?.invoke(to) == true)

    /** Over a sound that somebody hears the reader is silent. Otherwise the words are all there is. */
    @Test
    fun newWordsAreSaidAtOnceUnlessTheRecordingIsHeard() {
        fun SpokenScreen.live() =
            nodes()
                .single { words.text(P62Words.SOMETHING) in it.description }
                .config
                .getOrNull(SemanticsProperties.LiveRegion) != null
        for (silent in listOf(false, true)) {
            audio.run.value = BenchRun.RESTS
            bench(titleSilent = silent) {
                assertTrue(live(), "at rest")
                audio.run.value = BenchRun.RUNS
                assertEquals(silent, live(), "it runs, and the title is silent: $silent")
            }
        }
    }

    @Test
    fun theBarOfSomethingHiddenStandsAmongTheWords() {
        val high =
            listOf(false, true).map { something ->
                val scroll = ScrollState(0)
                val page = Page(BenchFixture.bench.marks.take(1), something)
                spokenScreen({
                    benchWords {
                        // The first box gets the size of the screen, whatever it asks for.
                        Box {
                            Box(Modifier.height(8.dp)) { writtenSound(BenchFixture.bench, page, true, scroll = scroll) }
                        }
                    }
                }) { nodes() }
                scroll.maxValue
            }
        assertTrue(high.last() - high.first() >= 16, "with something hidden there is one line more: $high")
    }

    /** With large letters the last line may have no room, and it is usually the one that answers. */
    @Test
    fun wordsThatGoOnBeyondAnEdgeSaySoThere() {
        for ((lines, all) in listOf(6 to false, 1 to true)) {
            val rain = SoundMark("rain", 0L, 1_000L, List(lines) { "Rain" }.joinToString("\n"), 0)
            val ink = Ink()
            val scroll = ScrollState(0)
            spokenScreen({
                benchWords {
                    Box {
                        Box(Modifier.size(300.dp, 48.dp).then(ink.taken)) {
                            writtenSound(BenchFixture.bench, Page(listOf(rain)), true, scroll = scroll)
                        }
                    }
                }
            }) {
                fun signs(): List<Boolean> {
                    ink.again()
                    nodes()
                    // The words stand on the left. In the middle there is nothing but the sign.
                    val last = ink.high - 1
                    return listOf(0..12, last - 12..last).map { ink.column(150, it) }
                }
                assertEquals(listOf(false, !all), signs(), "$lines lines")
                scroll.dispatchRawDelta(4_000f)
                assertEquals(listOf(!all, false), signs(), "$lines lines, at the end")
            }
        }
    }

    @Test
    fun eachFaderSaysItsLevelAndFollowsTheReader() =
        bench {
            for (kind in LayerKind.entries) {
                fun level(level: Int) = words.text(P62Words.LEVEL, "level" to level.toString())
                val name = P62Words.of(kind)
                assertEquals(level(100), named(name).state)
                val stops = nodes().filter { words.text(name) in listOf(it.description, it.label) }
                assertEquals(1, stops.size, "one fader is one stop")
                move(name, 28f)
                assertEquals(level(30), named(name).state, "in steps of ten")
                assertEquals(30f, desk.hands.level(kind))
                for ((says, left) in listOf(P62Words.MUTE to 0f, P62Words.BRING_BACK to 30f)) {
                    val press = named(name).config[SemanticsActions.OnClick]
                    assertEquals(words.text(says), press.label, "what a double tap will do")
                    assertEquals(true, press.action?.invoke())
                    assertEquals(left, desk.hands.level(kind))
                }
            }
        }

    /** From loud to silent in ten swipes, and he hears each of them. */
    @Test
    fun aSwipeOnAFaderIsATenth() =
        bench {
            val name = words.text(P62Words.of(LayerKind.VOICE))
            val levels =
                List(10) {
                    swipe(name, up = false)
                    named(P62Words.of(LayerKind.VOICE)).state
                }
            assertEquals((90 downTo 0 step 10).map { words.text(P62Words.LEVEL, "level" to it.toString()) }, levels)
        }

    /** A recording without a room has no plate for one: he would pull it and nothing would change. */
    @Test
    fun aLayerThatIsNotThereHasNoPlate() {
        val two = bench.layers.filter { it.kind != LayerKind.ROOM }
        val less = BenchDesk(SoundBench(bench.note, bench.file, bench.lengthMs, two, emptyList()))
        spokenScreen({ benchWords { benchFaders(less, PullCoach.Over, reader = false) } }) {
            val names = listOf(LayerKind.VOICE, LayerKind.BEHIND).map { words.text(P62Words.of(it)) }
            assertEquals(names, nodes().map { it.description }.filter { it.isNotEmpty() })
        }
    }

    /** A title may name its layers in any order. With large letters a plate is lower, and a thumb still finds it. */
    @Test
    fun theVoiceLiesOnTopAndEachPlateIsHighEnoughForAThumb() {
        val turned = with(BenchFixture.bench) { SoundBench(note, file, lengthMs, layers.reversed(), marks) }
        val other = BenchDesk(turned)
        val names = LayerKind.entries.map { words.text(P62Words.of(it)) }
        for (letters in listOf(1f, 1.5f, 2f)) {
            spokenScreen({
                CompositionLocalProvider(LocalDensity provides Density(1f, letters)) {
                    benchWords { benchFaders(other, PullCoach.Over, reader = false) }
                }
            }) {
                val plates = nodes().filter { it.description in names }.sortedBy { it.boundsInRoot.top }
                assertEquals(names, plates.map { it.description })
                assertTrue(plates.all { it.size.height >= 48 }, "at $letters: ${plates.map { it.size.height }}")
            }
        }
    }

    /** The break lasts four tenths of a second, and a swipe is a second long. */
    @Test
    fun aShortSoundIsSaidToWhoeverSwipesOverIt() =
        bench {
            move(P62Words.of(LayerKind.VOICE), 0f)
            desk.reel.jump(14_900L)
            move(P62Words.PLACE, 15.9f)
            assertEquals(BenchFixture.CUT, desk.reel.placeMs)
            assertTrue(nodes().any { "The hum breaks off" in it.description })
        }

    /** What lies behind the voice stops no swipe and is no next sound: its place alone would give it away. */
    @Test
    fun noSwipeAndNoKeyStopsWhereSomethingIsHidden() =
        bench {
            desk.reel.jump(14_500L)
            swipe(words.text(P62Words.PLACE), up = true)
            assertEquals(15_500L, desk.reel.placeMs, "the break of the hum lies on the way")
            desk.reel.jump(9_000L)
            custom(words.text(P62Words.NEXT_SOUND))
            assertEquals(13_000L, desk.reel.placeMs, "the wheels begin at 10.6 and nobody hears them")
        }

    /** Ten places a second over a sound that he wants to hear. He asks where he is by stopping, or by a swipe. */
    @Test
    fun whileTheStripRunsTheReaderDoesNotTalkOverIt() =
        bench {
            fun place() = named(P62Words.PLACE).state

            fun runs(toMs: Long) {
                audio.placeMs = toMs
                nodes()
                assertEquals(toMs, desk.reel.placeMs)
            }
            audio.run.value = BenchRun.RUNS
            runs(16_200L)
            assertEquals(words.spokenPlace(9_000L), place())
            swipe(words.text(P62Words.PLACE), up = true)
            assertEquals(
                words.spokenPlace(17_200L),
                place(),
                "a second on from where it is, not from where he heard it last",
            )
            assertEquals("off", audio.told.last(), "his hand is off again, and what ran runs on")
            runs(18_700L)
            assertEquals(words.spokenPlace(17_200L), place())
            audio.run.value = BenchRun.RESTS
            assertEquals(words.spokenPlace(18_700L), place())
        }

    /** The place that was told stands still while it runs. Told at the beginning, it must not say that there is no way back. */
    @Test
    fun aRunningStripCanBeSteppedBothWaysFromWhereverItBegan() {
        val end = BenchFixture.bench.lengthMs
        for ((from, up, there) in listOf(Triple(0L, false, 4_000L..4_999L), Triple(end, true, 5_001L..6_000L))) {
            desk.reel.jump(from)
            audio.placeMs = from
            bench {
                audio.run.value = BenchRun.RUNS
                audio.placeMs = 5_000L
                nodes()
                swipe(words.text(P62Words.PLACE), up)
                assertTrue(
                    desk.reel.placeMs in there,
                    "from $from to ${desk.reel.placeMs}, a second or as far as the words stay",
                )
                audio.run.value = BenchRun.RESTS
            }
        }
    }

    @Test
    fun theReaderHearsThePlaceToWhichTheStripWasMoved() =
        bench {
            assertEquals(words.spokenPlace(9_000L), named(P62Words.PLACE).state)
            desk.pin()
            desk.nudge(-1)
            assertEquals(words.spokenPlace(8_900L), named(P62Words.PLACE).state, "by the key of the pin")
            move(P62Words.PLACE, 23.4f)
            assertEquals(words.spokenPlace(23_400L), named(P62Words.PLACE).state)
        }
}
