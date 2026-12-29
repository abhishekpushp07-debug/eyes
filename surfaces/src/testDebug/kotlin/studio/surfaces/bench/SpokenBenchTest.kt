package studio.surfaces.bench

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.unit.dp
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.bench.Bench
import studio.script.model.Words
import studio.script.model.story.LayerKind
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
                            Box(
                                Modifier.height(24.dp),
                            ) { writtenSound(BenchFixture.bench, page, true, scroll = scroll) }
                        }
                    }
                }) { nodes() }
                scroll.maxValue
            }
        assertEquals(0, high.first(), "one line and nothing else")
        assertTrue(high.last() >= 24, "with something hidden there is one more: $high")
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

    @Test
    fun theReaderHearsThePlaceToWhichTheStripWasMoved() =
        bench {
            assertEquals(words.spokenPlace(9_000L), named(P62Words.PLACE).state)
            move(P62Words.PLACE, 23.4f)
            assertEquals(words.spokenPlace(23_400L), named(P62Words.PLACE).state)
        }
}
