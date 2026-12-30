package studio.surfaces.bench

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.script.model.Words
import studio.script.model.words.P62Words
import studio.surfaces.SpokenScreen
import studio.surfaces.description
import studio.surfaces.label
import studio.surfaces.spokenScreen
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** The keys that set the pin and answer with it, 328 dp wide: earlier, the answer, later, round and round. */
@Suppress("MagicNumber")
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], qualifiers = "w360dp-h640dp-mdpi")
internal class MarkKeysTest {
    private val audio = QuietAudio(15_000L)
    private val desk = BenchDesk(BenchFixture.bench, 15_000L).also { it.open { _, _ -> audio } }
    private val said = mutableListOf<Long>()

    @Test
    fun earlierLiesOnTheLeftAlsoWhereTheAppIsWrittenFromTheRight() =
        keys {
            desk.pin()
            pause(100)
            tap(ROUND)
            assertTrue(desk.mark.round)
            tap(ROUND)
            assertFalse(desk.mark.round)
            tap(EARLIER)
            assertEquals(14_900L, desk.mark.pinMs)
            repeat(2) { tap(LATER) }
            assertEquals(15_100L, desk.mark.pinMs)
        }

    @Test
    fun theKeyAnswersWithThePinAndNeverInTheTouchThatBroughtIt() =
        keys {
            tap(ANSWER)
            tap(ANSWER)
            assertEquals(listOf<Any?>(15_000L, 0), listOf(desk.mark.pinMs, said.size), "a double tap only sets the pin")
            pause(MEANT)
            desk.goRound()
            desk.reel.follow(14_500L)
            tap(ANSWER)
            assertEquals(listOf(15_000L), said, "in a round the pin is meant, not the place the ear is at")
        }

    @Test
    fun whoeverLooksElsewhereSetsThePinAnew() =
        keys {
            desk.pin()
            pause(MEANT)
            desk.reel.move(20_000L)
            pause(MEANT)
            tap(120f)
            assertEquals(listOf<Any?>(20_000L, 0), listOf(desk.mark.pinMs, said.size))
        }

    @Test
    fun theReaderSaysThePlaceInWordsAndWhetherItGoesRound() =
        spokenScreen({ benchWords { markBar(desk, { said += it }) } }) {
            assertEquals(listOf(MARK), nodes().map { it.label }.filter { it.isNotEmpty() })
            assertEquals(0, count(P62Words.ROUND), "nothing to go round without a pin")
            desk.pin()
            val answer = nodes().single { "This is it" in it.description }
            assertEquals("This is it: Second 15" to "This is it: 0:15.0", answer.description to answer.label)
            val steps = listOf(P62Words.EARLIER, P62Words.LATER).map { Words.of("en").text(it) }
            assertEquals(
                listOf("−0.1", "+0.1"),
                steps.map { key -> nodes().single { it.description == key }.label },
                "what the eye reads on them",
            )
            assertEquals(false, round())
            desk.goRound()
            assertEquals(true, round())
        }

    @Test
    fun aBrokenSoundHasNoKeyThatGoesRound() =
        spokenScreen({
            LaunchedEffect(Unit) { desk.follow(audio) }
            benchWords { markBar(desk, {}) }
        }) {
            desk.pin()
            assertEquals(1, count(P62Words.ROUND))
            audio.run.value = BenchRun.BROKEN
            assertEquals(listOf(0, 1), listOf(P62Words.ROUND, P62Words.LATER).map { count(it) })
        }

    private fun keys(play: FingerScreen.() -> Unit) =
        fingerScreen(
            {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    Box(Modifier.fillMaxWidth()) { Box(Modifier.width(328.dp)) { markBar(desk, { said += it }) } }
                }
            },
            play,
        )

    /** The bar lies on the right as everything does there, and ends 32 dp before the left edge. */
    private fun FingerScreen.tap(x: Float) {
        down(32f + x, 24f)
        up(32f + x, 24f)
        pause(50)
    }

    private fun SpokenScreen.count(key: String) = nodes().count { it.description == Words.of("en").text(key) }

    private fun SpokenScreen.round() =
        nodes().single { it.description == "Round and round" }.config.getOrNull(SemanticsProperties.Selected)

    private companion object {
        const val MEANT = 500L
        const val EARLIER = 23f
        const val ANSWER = 136f
        const val LATER = 247f
        const val ROUND = 304f
        const val MARK = "Mark here"
    }
}
