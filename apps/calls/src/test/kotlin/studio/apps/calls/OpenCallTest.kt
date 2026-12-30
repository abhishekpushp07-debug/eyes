package studio.apps.calls

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.unit.IntSize
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.kernel.AssetId
import studio.kernel.ContactId
import studio.script.model.Contact
import studio.script.model.ir.AssetRef
import studio.ui.phone.call.CallErrand
import studio.ui.phone.plugin.ImageSlot
import studio.ui.phone.plugin.PhoneImage
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class OpenCallTest {
    private val sent = mutableListOf<TalkAct>()
    private val hand = TalkHand({}) { act, _ -> sent += act }
    private var time = TalkClock()
    private var talk by mutableStateOf(CallSample.speaks)
    private var small = false
    private val pictures = Pictures()
    private var errand: CallErrand? = null

    @Test
    fun aReaderHearsEachOfHerLinesPolitelyAndOnceAndHisOwnNotAgain() =
        open {
            val spoken = mutableListOf<String>()
            for (count in CallSample.lines.indices) {
                talk = talk.copy(words = CallSample.lines.take(count.inc()))
                advance(AWAKE_MS)
                val live = nodes().filter { it.config.getOrNull(SemanticsProperties.LiveRegion) != null }
                assertTrue(live.all { it.config.getOrNull(SemanticsProperties.LiveRegion) == LiveRegionMode.Polite })
                spoken += live.map { it.words }
            }
            assertEquals(CallSample.lines.filter { it.voice == Spoken.Voice.Hers }.map { it.text }, spoken)
        }

    @Test
    fun hisLineWaitsForOneTapAndIsSaidOnce() =
        open {
            assertEquals(null, nodes().firstOrNull { "Tap to say" in it.words })
            talk = CallSample.waits
            advance(AWAKE_MS)
            val line = "Tap to say, On the porch. My key is inside."
            repeat(TIMES) { push(line) }
            assertEquals(listOf<TalkAct>(TalkAct.Say), sent)
        }

    @Test
    fun aChoiceIsGivenOnceAndNoOtherKeyDoesAnything() =
        open {
            talk = CallSample.asks
            advance(AWAKE_MS)
            for (key in listOf("Mute", "Keypad", "Speaker", "End")) push(key)
            assertEquals(emptyList(), sent)
            repeat(TIMES) { push(CallSample.ONE) }
            push(CallSample.NEVER)
            val asked = CallSample.asks.turn as Turn.Choose
            assertEquals(listOf<TalkAct>(TalkAct.Choose(asked.question, asked.options.last().index)), sent)
        }

    @Test
    fun withoutAClockHeMayLeaveHerWithoutAnAnswer() {
        val waits = CallTime(waits = CallSample.halfGone.runs)
        for (asked in listOf(CallSample.asks, CallSample.wants)) {
            sent.clear()
            open {
                talk = asked.copy(answerIn = waits)
                advance(AWAKE_MS)
                assertFalse(reads(CLOCK))
                repeat(TIMES) { push("Let it pass") }
                assertEquals(listOf<TalkAct>(TalkAct.LetPass), sent)
                talk = asked.copy(answerIn = CallSample.halfGone)
                advance(AWAKE_MS)
                assertTrue(reads(CLOCK))
                assertFalse(reads("Let it pass"))
            }
        }
    }

    /** The word of the tool stands on the button. A tool without one is looked at all the same. */
    @Test
    fun heIsSentToLookAsOftenAsHeLikesAndNoTapForHerLastLineSendsHim() {
        for ((word, button) in listOf("TAPE" to "TAPE", null to "Take a look")) {
            var gone = 0
            errand = CallErrand("Where does it stop?", word) { gone++ }
            val fresh = TalkHand({}) { act, _ -> sent += act }
            onPhone({ sampleTalk(talk, fresh, time, errand = errand) }) {
                talk = CallSample.sends
                advance(NEXT_FRAMES_MS)
                assertTrue(assertNotNull(node(button).press)())
                assertEquals(NOTHING, gone, "That tap was for her last line")
                advance(AWAKE_MS)
                assertTrue(reads("Where does it stop?"))
                repeat(TIMES) { push(button) }
                push("End")
                tap(PICTURE_Y)
                assertEquals(TIMES, gone)
                assertEquals(emptyList(), sent)
            }
            talk = CallSample.speaks
        }
    }

    /** Whoever calls without a camera still wants to know what he has. */
    @Test
    fun aThingIsShownOnceAndNeverTheOneThatSheHasSeen() =
        open {
            talk = CallSample.wants
            advance(AWAKE_MS)
            push(CallSample.note.name)
            push(CallSample.key.name)
            repeat(TIMES) { push("Describe it") }
            val asked = CallSample.wants.turn as Turn.Show
            assertEquals(listOf<TalkAct>(TalkAct.Show(asked.question, CallSample.key.pin)), sent)
        }

    /** Her picture is where he holds it up. On a film she is everywhere. */
    @Test
    fun oneDragShowsItWithAndWithoutAFilm() {
        for (film in listOf<CallFilmSlot?>(null, { Box(Modifier.fillMaxSize()) })) {
            sent.clear()
            val fresh = TalkHand({}) { act, _ -> sent += act }
            onPhone({ sampleTalk(CallSample.wants.copy(video = true), fresh, time, film = film) }) {
                advance(AWAKE_MS)
                val card = nodes().single { it.words == CallSample.key.name }.boundsInRoot.center
                slide(card.y, PICTURE_Y, card.x)
                val asked = CallSample.wants.turn as Turn.Show
                assertEquals(listOf<TalkAct>(TalkAct.Show(asked.question, CallSample.key.pin)), sent)
            }
        }
    }

    @Test
    fun aRunningClockComposesNothingAndNeverSpeaks() {
        for (reduceMotion in listOf(false, true)) {
            time = TalkClock()
            talk = CallSample.speaks.copy(time = CallSample.speaks.time.copy(overMs = TEN_SECONDS))
            open(reduceMotion) {
                val before = compositions
                val from = time.seconds
                advance(TEN_SECONDS)
                assertEquals(CallSample.speaks.time.seconds, time.seconds)
                assertTrue(time.seconds > from)
                assertEquals(before, compositions)
                val clock = nodes().single { it.words == "0:21" }
                assertEquals(null, clock.config.getOrNull(SemanticsProperties.LiveRegion))
            }
        }
    }

    /** She waits for him with a slow breath, and that is drawn and not composed either. */
    @Test
    fun whileSheWaitsNothingIsComposed() {
        talk = CallSample.waits
        open {
            advance(AWAKE_MS)
            val before = compositions
            advance(TEN_SECONDS)
            assertEquals(before, compositions)
        }
    }

    @Test
    fun aLapseRunsThroughManyTimesAndLandsOnTheWrittenOne() {
        talk = CallSample.lapses
        open {
            val shown = mutableListOf(time.seconds)
            repeat((LAPSE_MS / FRAME_MS).toInt()) {
                advance(FRAME_MS)
                if (shown.last() != time.seconds) shown += time.seconds
            }
            assertTrue(shown.size >= MANY, "$shown")
            assertEquals(shown.sorted(), shown)
            assertEquals(CallSample.lapses.time.seconds, shown.last())
        }
    }

    /** A pause is not a jump: the clock goes on where it stood. */
    @Test
    fun aPhoneThatIsPutAwayStopsTheClockWhereItIs() =
        open {
            talk = talk.copy(time = talk.time.copy(stands = true))
            advance(AWAKE_MS)
            val stood = time.seconds
            advance(TEN_SECONDS)
            assertEquals(stood, time.seconds)
            talk = CallSample.speaks
            advance(AWAKE_MS)
            assertTrue(time.seconds in stood..stood.inc())
        }

    @Test
    fun aLineThatHasGoneIsPulledDownAndReadAgain() =
        open {
            val gone = CallSample.lines.first().text
            assertFalse(reads(gone))
            push(EARLIER)
            assertTrue(reads(gone))
            push(EARLIER)
            assertFalse(reads(gone))
            slide(PICTURE_Y, PICTURE_Y + WAY)
            advance(AWAKE_MS)
            assertTrue(reads(gone))
            // At the last word the thumb pushes the sheet up again.
            slide(PICTURE_Y + WAY, PICTURE_Y)
            advance(AWAKE_MS)
            assertFalse(reads(gone))
            assertEquals(emptyList(), sent)
        }

    @Test
    fun aTapAnywhereGoesOnButNeverIntoHisAnswer() =
        open {
            tap(PICTURE_Y)
            assertEquals(listOf<TalkAct>(TalkAct.GoOn), sent)
            val line = nodes().single { it.config.getOrNull(SemanticsProperties.LiveRegion) != null }
            assertTrue(assertNotNull(line.config.getOrNull(SemanticsActions.CustomActions)).single().action())
            assertEquals(TIMES.dec(), sent.size)
            talk = CallSample.waits
            advance(AWAKE_MS)
            tap(PICTURE_Y)
            assertEquals(TIMES.dec(), sent.size)
        }

    @Test
    fun withoutAClockAWordSaysHowItGoesOn() =
        open {
            assertEquals(null, nodes().firstOrNull { it.words == "Go on" })
            talk = talk.copy(untimed = true)
            advance(AWAKE_MS)
            push("Go on")
            assertEquals(listOf<TalkAct>(TalkAct.GoOn), sent)
        }

    @Test
    fun theNameAndThePictureStayWhereTheyAreFromTheFirstToneToTheEnd() =
        open(reduceMotion = true) {
            val face = PhoneImage(AssetRef("face", "image", false, hash = "face"))
            val ravi = Caller(Contact(ContactId("ravi"), "Ravi", avatar = AssetId("face")), face)
            val calls = Talk(ravi, Talk.Phase.Calling)
            val states = with(CallSample) { listOf(calls, speaks, waits, asks, lapses, ended) }
            val places =
                states.map { state ->
                    talk = state.copy(caller = ravi)
                    advance(AWAKE_MS)
                    nodes().single { it.words == "Ravi" }.boundsInRoot to pictures.top
                }
            assertTrue(places.first().second > places.first().first.bottom)
            assertEquals(states.map { places.first() }, places)
            assertTrue(nodes().any { it.words == "Call ended · 6:40" })
            val name = nodes().single { it.words == "Ravi" }
            assertTrue(assertNotNull(name.config.getOrNull(SemanticsActions.CustomActions)).single().action())
            assertTrue(small)
        }

    private fun CallPhone.reads(line: String) = nodes().any { it.words == line }

    private fun open(
        reduceMotion: Boolean = false,
        play: CallPhone.() -> Unit,
    ) = onPhone({ sampleTalk(talk, hand, time, reduceMotion, images = pictures) { small = true } }, play)

    /** Knows where on the screen the picture of the caller stands. */
    private class Pictures : ImageSlot {
        var top = Float.NaN

        @Composable
        override fun Image(
            asset: PhoneImage,
            sizePx: IntSize,
            modifier: Modifier,
            contentDescription: String?,
        ) = Spacer(modifier.onGloballyPositioned { top = it.positionInRoot().y })

        override fun prefetch(
            asset: AssetRef,
            sizePx: IntSize,
        ) = Unit
    }

    private companion object {
        const val EARLIER = "What was said before"
        const val AWAKE_MS = 640L
        const val NEXT_FRAMES_MS = 48L
        const val NOTHING = 0
        const val TEN_SECONDS = 10_000L
        const val LAPSE_MS = 4_800L
        const val FRAME_MS = 16L
        const val MANY = 10
        const val CLOCK = "There is a clock here"
        const val TIMES = 3
        const val PICTURE_Y = 330f
        const val WAY = 220f
    }
}
