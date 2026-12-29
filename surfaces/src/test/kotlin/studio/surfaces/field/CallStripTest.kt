package studio.surfaces.field

import androidx.compose.runtime.LaunchedEffect
import kotlinx.coroutines.awaitCancellation
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.kernel.AssetId
import studio.script.model.Words
import studio.script.model.ir.Target
import studio.script.model.story.Degree
import studio.script.model.story.FieldScene
import studio.script.model.story.FieldTruth
import studio.script.model.story.Order
import studio.script.model.story.RadioCall
import studio.script.model.story.play
import studio.script.model.words.P65Words
import studio.surfaces.SpokenScreen
import studio.surfaces.ToolStorage
import studio.surfaces.activate
import studio.surfaces.clickable
import studio.surfaces.description
import studio.surfaces.label
import studio.surfaces.spokenScreen
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The calls: each at its step, once, and as long as it takes to read. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
@Suppress("MagicNumber") // Minutes, and milliseconds of a voice.
internal class CallStripTest {
    private val words = Words.of("en")
    private val order = HouseSample.late
    private val raid = fieldEvening(HouseSample.scene, order)
    private val calls = HouseSample.run(order).calls().map { it.words }

    @Test
    fun eachStepSetsOffItsOwnCallsOnceAndWithoutSoundNothingIsMissing() {
        val silent = heard { it.send(this, order) }
        assertEquals(calls, silent.map { it.second }.distinct())
        assertEquals(listOf(1, 3, 6), calls.map { call -> silent.first { it.second == call }.first })
        val loud =
            heard {
                it.voiceMs = 9_000
                it.send(this, order)
            }
        assertEquals(calls, loud.map { it.second }.distinct())
        assertTrue(loud.count { it.second == calls.last() } > silent.count { it.second == calls.last() } + 10)
        val quick =
            heard {
                it.send(this, order)
                pick(words.text(P65Words.FASTER))
            }
        assertEquals(silent.distinct(), quick.distinct())
    }

    @Test
    fun aLookIntoAChatAndANewStartTellNothingTwiceAndLoseNothing() {
        val storage = ToolStorage()
        raid.play(storage) { phone ->
            phone.send(this, order)
            while (said().isEmpty()) advance(LOOK)
            phone.open = false
            advance(60_000)
            phone.open = true
            assertEquals(calls.take(1), said())
            assertTrue(phone.sent.isEmpty())
        }
        assertEquals(calls, heard(storage) { it.settle(this) }.map { it.second }.distinct())
    }

    /** Coming back in the last moment of the last minute must not take the last words from him. */
    @Test
    fun aCallHeWalkedAwayFromGetsItsWholeTimeAgainAndNoSecondVoice() =
        raid.play { phone ->
            phone.send(this, order)
            while (said().firstOrNull() != calls.last()) advance(LOOK)
            advance(MOST)
            phone.open = false
            nodes()
            phone.open = true
            assertEquals(calls.asReversed(), said())
            advance(MOST)
            phone.settle(this)
            assertEquals(calls.asReversed() to listOf("six-gone"), said() to phone.voices)
            assertTrue(phone.sent.isEmpty())
            advance(MOST)
            phone.settle(this)
            assertEquals(listOf<Target>(order.target()), phone.sent)
        }

    @Test
    fun onTheSmallestPhoneWithLargeLettersNoneOfTheThreeIsCutOff() =
        spokenScreen({
            tightDesk {
                runStage(HouseSample.sent(order, minute = 6, said = 3), HouseSample.run(order), HouseSample.plan)
            }
        }) {
            val strip = nodes().filter { it.label in calls }
            assertEquals(calls.asReversed(), strip.map { it.label })
            for (line in strip) assertEquals(line.size.height.toFloat(), line.boundsInRoot.height, line.label)
        }

    @Test
    fun aLongLineStaysAsLongAsItsWordsNeedAndASlowVoiceIsNotCutOff() {
        val line = "Four. We are at the side door, and there is a lamp behind the glass. ".repeat(3)
        val long = RadioCall("reached.side", "Four", line, AssetId("four-side"))
        assertTrue(long.readMs > 10_000)
        assertStays(long, long.readMs) { }
        assertStays(long, 17_000) { stay(17_000) }
        assertStays(long, 20_000) { awaitCancellation() }
    }

    /** The second call waits [until] the first has had its time, whatever the player of the voice does. */
    private fun assertStays(
        first: RadioCall,
        until: Long,
        speak: Speak,
    ) {
        val voices = Voices()
        val both = listOf(first, RadioCall("held.side", "Four", "Come."))
        spokenScreen({
            LaunchedEffect(voices) { voices.say(both, speak) }
            fieldDesk { callStrip(both.take(voices.said)) }
        }) {
            advance(until - 200)
            assertEquals(first, voices.now(both))
            assertEquals(listOf(first.words), nodes().map { it.label }.filter(String::isNotEmpty))
            advance(400)
            assertEquals(both.asReversed().map { it.words }, nodes().map { it.label }.filter(String::isNotEmpty))
            advance(both.last().readMs)
            assertNull(voices.now(both))
        }
    }

    @Test
    fun theLastThreeStayReadable() {
        val many = List(5) { RadioCall("reached.$it", "Two", "Call $it") }
        spokenScreen({ fieldDesk { callStrip(many) } }) {
            assertEquals(
                listOf("Two: Call 4", "Two: Call 3", "Two: Call 2"),
                nodes().map { it.label }.filter(String::isNotEmpty),
            )
        }
    }

    @Test
    fun aWalkTalksOnTheWayAndTheEndWaitsForTheLastWord() {
        val lost = StreetSample.lost
        val steps = checkNotNull(StreetSample.scene.play(lost)).steps
        val talk = listOf("Where did he go?", "Come back, all of you.")
        val first = RadioCall(steps.first().name, "Desk", talk.first(), AssetId("one"))
        val last = RadioCall(steps.last().name, "Desk", talk.last(), AssetId("two"))
        val storage = ToolStorage()
        val street = fieldEvening(StreetSample.scene.copy(calls = listOf(first, last)), lost)
        street.play(storage) { phone ->
            go("Into the cloth market")
            phone.settle(this)
            assertTrue(nodes().any { it.label == first.words })
            assertEquals(listOf("one"), phone.voices)
        }
        street.play(storage) { phone ->
            assertTrue(nodes().any { it.label == first.words })
            go("Over the bridge")
            pick(words.text(P65Words.ON))
            phone.settle(this)
            assertEquals(listOf("two"), phone.voices)
            assertTrue(nodes().any { it.label == last.words } && phone.sent.isEmpty())
            advance(last.readMs)
            phone.settle(this)
            assertEquals(listOf<Target>(lost.target()), phone.sent)
        }
    }

    @Test
    fun afterAWatchTheCallsStandWhereTheButtonsWere() {
        val sight = GateSample.watch.sights.first()
        val truth = FieldTruth.Watch(listOf(FieldTruth.Window(sight.frame, sight.frame, Degree.CLEAN)))
        val call = RadioCall("kept.${GateSample.watch.clip.value}", "Desk", "That is the one we need.")
        val kept = Order(listOf(Order.Move(GateSample.watch.clip.value, sight.frame.toString())))
        fieldEvening(FieldScene(GateSample.watch, truth, listOf(call)), kept).play { phone ->
            nodes().single { it.description == words.text(P65Words.KEEP) }.activate()
            pick(words.text(P65Words.DOWN))
            pick(words.text(P65Words.YES))
            phone.settle(this)
            assertTrue(nodes().any { it.label == call.words })
            assertTrue(nodes().none { it.clickable && !it.choosesForm && it.label.isNotEmpty() })
            assertTrue(phone.sent.isEmpty())
            advance(call.readMs)
            phone.settle(this)
            assertEquals(listOf<Target>(kept.target()), phone.sent)
        }
    }

    private fun SpokenScreen.go(way: String) =
        listOf(way, words.text(P65Words.NEAR), words.text(P65Words.GO)).forEach(::pick)

    /** What stands on top of the strip in each look at the run, with its minute. The voice of the last call is asked for once. */
    private fun heard(
        storage: ToolStorage = ToolStorage(),
        begin: SpokenScreen.(FieldPhone) -> Unit,
    ): List<Pair<Int, String>> =
        buildList {
            raid.play(storage) { phone ->
                begin(phone)
                repeat(LOOKS) {
                    val look = nodes().map { it.label }
                    val minute = (0..9).singleOrNull { words.minutes(it) in look }
                    look.firstOrNull { it in calls }?.let { if (minute != null) add(minute to it) }
                    advance(LOOK)
                }
                phone.settle(this)
                assertEquals(listOf("six-gone"), phone.voices)
                assertEquals(listOf<Target>(order.target()), phone.sent)
            }
        }

    private fun SpokenScreen.said(): List<String> = nodes().map { it.label }.filter { it in calls }

    private companion object {
        const val LOOK = 250L

        /** Most of a minute, and most of what the last call needs to be read. */
        const val MOST = 2_200L
        const val LOOKS = 200
    }
}
