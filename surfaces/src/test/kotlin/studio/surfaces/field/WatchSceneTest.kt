package studio.surfaces.field

import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.semantics.SemanticsNode
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.script.model.Words
import studio.script.model.story.FieldBrief
import studio.script.model.story.Order
import studio.script.model.words.P65Words
import studio.surfaces.SpokenScreen
import studio.surfaces.activate
import studio.surfaces.clickable
import studio.surfaces.description
import studio.surfaces.label
import studio.surfaces.spokenScreen
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
@Suppress("MagicNumber") // The moments of a watch and the places of a roll.
internal class WatchSceneTest {
    private val felt = mutableListOf<Roll.Reply>()
    private val sights = GateSample.watch.sights

    @Test
    fun aTouchKeepsThePictureOnTheScreenAndNotTheNextOne() =
        play(GateSample.scene(elapsedMs = VAN - ALMOST)) { watch ->
            press()
            assertEquals(listOf(sights.first().frame), watch.roll.kept)
            advance(ALMOST + ALMOST)
            assertEquals(sights[1], watch.sight)
            assertEquals(listOf(sights.first().frame), watch.roll.kept)
            press()
            assertEquals(sights.take(2).map { it.frame }, watch.roll.kept)
            assertEquals(listOf(Roll.Reply.KEPT, Roll.Reply.KEPT), felt)
        }

    /** The finger comes down on one picture and goes up over the next one: the first is the one he meant. */
    @Test
    fun aFingerThatRestsKeepsWhatWasThereWhenItCameDown() =
        play(GateSample.scene(elapsedMs = VAN - ALMOST)) { watch ->
            val shutter = initialNodes().single { it.description == word(P65Words.KEEP) }.boundsInRoot
            touch(listOf(shutter.center), restMs = ALMOST + ALMOST)
            assertEquals(sights[1], watch.sight)
            assertEquals(listOf(sights.first().frame), watch.roll.kept)
            assertEquals(listOf(Roll.Reply.KEPT), felt)
        }

    @Test
    fun aFullRollRefusesWithAWordAndTheSamePictureCostsNothing() =
        play(GateSample.scene(kept = sights.take(2).map { it.frame }, elapsedMs = VAN)) { watch ->
            press()
            assertEquals(Roll.Reply.TWICE, felt.single())
            assertSays(P65Words.TWICE)
            assertEquals(1, watch.roll.left)
            advance(DOOR - VAN)
            assertSays(P65Words.LEFT_ONE)
            press()
            assertSays(P65Words.FULL)
            advance(AGAIN - DOOR)
            press()
            assertEquals(Roll.Reply.FULL, felt.last())
            assertEquals(sights.take(watch.roll.shots).map { it.frame }, watch.roll.kept)
        }

    @Test
    fun theEndOfTheWatchIsSaidAndTheLastPictureCanStillBeKept() =
        play(GateSample.scene(elapsedMs = AGAIN)) { watch ->
            assertSays(P65Words.LEFT, "count" to watch.roll.shots.toString())
            advance(AGAIN - DOOR)
            assertSays(P65Words.OVER)
            press()
            assertEquals(listOf(sights.last().frame), watch.roll.kept)
        }

    @Test
    fun theFilmSaysHowLongASecondIs() {
        val slow = Watch.open(GateSample.watch.copy(fps = SECOND / 2), null)
        assertEquals(listOf("00:00", "00:40", "01:20", "02:00"), sights.map(slow.line::clock))
        assertEquals("00:20", Watch.open(GateSample.watch, null).line.clock(sights[1]))
    }

    @Test
    fun layingDownAsksOnceAndAnswersOnce() =
        play(GateSample.scene(kept = listOf(0), elapsedMs = VAN)) { watch ->
            pick(word(P65Words.DOWN))
            assertSays(P65Words.ENOUGH)
            assertNull(watch.given)
            pick(word(P65Words.WATCH))
            nodes()
            press()
            pick(word(P65Words.DOWN))
            pick(word(P65Words.YES))
            val clip = GateSample.watch.clip.value
            val answer = Order(sights.take(2).map { Order.Move(clip, it.frame.toString()) })
            assertEquals(answer, watch.given)
            advance(DOOR - VAN)
            assertNull(watch.press())
            watch.give()
            assertEquals(answer, watch.given)
        }

    @Test
    fun aKeptPictureCanBeLookedAtWhileTheWatchGoesOn() =
        play(GateSample.scene(kept = listOf(0), elapsedMs = VAN)) { watch ->
            val time = watch.time
            clicks().single { it.description == word(P65Words.KEPT, "time" to "21:40:00") }.activate()
            advance(DOOR - VAN)
            assertEquals(sights.first(), watch.opened)
            assertEquals(sights[2], watch.sight)
            assertTrue(watch.time > time)
            press()
            assertEquals(listOf(sights[0], sights[2]).map { it.frame }, watch.roll.kept)
            clicks().single { word(P65Words.CLOSE) in it.description }.activate()
            assertNull(watch.opened)
        }

    @Test
    fun withoutAStillTheLineOfTheMomentStandsThere() {
        val bare = GateSample.watch.sights.map { FieldBrief.Sight(it.frame, it.line) }
        val watch = Watch(GateSample.watch.clip, WatchLine(bare, null, SECOND), Roll(1))
        play(watch) { assertTrue(nodes().any { it.label == bare.first().line }) }
        assertEquals("00:20", watch.line.clock(bare[1]))
    }

    @Test
    fun everySightStaysLongEnoughForAnyHand() {
        val close = List(3) { FieldBrief.Sight(it * 30, "Moment $it") }
        val line = WatchLine(close, null, SECOND)
        assertEquals(listOf(0, 0, 30, 30, 60), listOf(0L, 3_999L, 4_000L, 7_999L, 8_000L).map { line.at(it)?.frame })
        assertEquals("00:08", line.clock(close.last()))
        val late = WatchLine(listOf(FieldBrief.Sight(300, "Moment"), FieldBrief.Sight(600, "Moment")), null, SECOND)
        assertEquals(listOf(0L, 20_000L), listOf(late.next(-1), late.next(0)))
    }

    private fun play(
        watch: Watch,
        play: SpokenScreen.(Watch) -> Unit,
    ) = spokenScreen({
        LaunchedEffect(watch) { watch.run() }
        fieldDesk { watchScene(watch, "Who comes?", GateSample.stills, hands = Hands(feel = felt::add)) }
    }) { play(watch) }

    private fun SpokenScreen.press() {
        initialNodes().single { it.description == word(P65Words.KEEP) }.activate()
    }

    private fun SpokenScreen.clicks(): List<SemanticsNode> = nodes().filter { it.clickable }

    private fun SpokenScreen.assertSays(
        key: String,
        vararg values: Pair<String, String>,
    ) {
        assertTrue(nodes().any { it.label == word(key, *values) }, "${nodes().map { it.label }}")
    }

    private fun word(
        key: String,
        vararg values: Pair<String, String>,
    ): String = Words.of("en").text(key, *values)

    private companion object {
        /** When each sight opens, at thirty frames a second. */
        const val VAN = 20_000L
        const val DOOR = 40_000L
        const val AGAIN = 60_000L
        const val ALMOST = 200L

        /** Frames in a second. */
        const val SECOND = 30
    }
}
