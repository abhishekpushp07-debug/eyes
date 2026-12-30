package studio.apps.calls

import androidx.activity.OnBackPressedDispatcher
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.dp
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import studio.kernel.ContactId
import studio.script.model.CallRole
import studio.script.model.Contact
import studio.script.model.ContactKind
import studio.ui.kit.StudioTheme
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** The room of a call for a hand that goes back, for an eye that needs large words, and for whoever is not Ravi. */
@Suppress("MagicNumber") // The sizes of the smallest phone.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class CallRoomEdgeTest {
    private var left = 0
    private var back: OnBackPressedDispatcher? = null
    private val ringing = Ring(CallSample.ravi, video = false, CallSample.offer, CallSample.halfGone)

    @Test
    fun backMakesARingSmallAndAnswersNothing() {
        val sent = mutableListOf<RingAct>()
        val hand = RingHand({}) { act, _ -> sent += act }.apply { offer(CallSample.offer) }
        onPhone({ mounted { sampleCall(ringing, hand) { left++ } } }) {
            advance(AWAKE_MS)
            goBack()
            assertEquals(1, left)
            assertEquals(emptyList(), sent)
        }
    }

    /** The largest thing on the screen is the receiver, so that is what a new player taps. It must not be dead. */
    @Test
    fun aTapOnTheReceiverShowsWhereItGoesAndTakesNothing() {
        val sent = mutableListOf<RingAct>()
        val felt = mutableListOf<String>()
        val hand = RingHand(felt::add) { act, _ -> sent += act }.apply { offer(CallSample.offer) }
        onPhone({ sampleCall(ringing, hand) }) {
            val between = { (node("Answer").boundsInRoot.bottom + node("Decline").boundsInRoot.top) / 2 }
            tap(between())
            assertEquals(listOf("tick"), felt)
            assertEquals(emptyList(), sent)
            push("Answer")
            tap(between())
            assertEquals(listOf("tick", "confirm"), felt, "Once he has taken it nothing moves any more")
            assertEquals(CallRole.Answer, sent.single().role)
        }
    }

    /** What was said before lies over the picture. Back takes that away first, and the next one makes the call small. */
    @Test
    fun backClosesTheWordsBeforeItLeavesTheCall() {
        val sent = mutableListOf<TalkAct>()
        val hand = TalkHand({}) { act, _ -> sent += act }
        onPhone({ mounted { sampleTalk(CallSample.speaks, hand, reduceMotion = true) { left++ } } }) {
            push("What was said before")
            assertTrue(hand.face.value.earlier)
            goBack()
            assertFalse(hand.face.value.earlier)
            assertEquals(0, left)
            goBack()
            assertEquals(1, left)
            assertEquals(emptyList(), sent)
        }
    }

    @Test
    fun whoeverIsCalledWithACameraIsToldSoBeforeHeAnswers() {
        val hand = RingHand({}) { _, _ -> }
        onPhone({ sampleCall(ringing.copy(video = true), hand) }) { assertTrue(reads("Video call")) }
        onPhone({ sampleTalk(Talk(CallSample.ravi, Talk.Phase.Open, video = true), TalkHand({}) { _, _ -> }) }) {
            val pane = nodes().firstNotNullOf { it.config.getOrNull(SemanticsProperties.PaneTitle) }
            assertEquals("Ravi, Video call", pane)
        }
    }

    @Test
    fun aStrangerCallsWithAMaskedNumberAndWithoutAFace() {
        val contact = Contact(ContactId("x"), "+91 98765 43242", kind = ContactKind.UNKNOWN_NUMBER)
        val caller = CallTale().title.caller(contact)
        assertEquals("••••", caller.contact.name)
        assertEquals(null, caller.photo)
    }

    /** Somebody else is in the room with her, and what the room itself did stands there when it is over. */
    @Test
    fun whoeverElseSpeaksIsNamedAndTheLastSoundStays() {
        val wim = Spoken(20, "Tell him about the pot.", Spoken.Voice.Hers, "Wim")
        val hand = TalkHand({}) { _, _ -> }
        onPhone({ sampleTalk(CallSample.speaks.copy(words = CallSample.lines + wim), hand) }) {
            assertTrue(reads("Wim"))
        }
        onPhone({ sampleTalk(CallSample.ended, hand) }) {
            assertTrue(reads("a clock strikes one"))
            for (key in listOf("Mute", "Keypad", "Speaker", "End")) {
                val node = nodes().single { it.words == key }
                assertTrue(SemanticsProperties.Disabled in node.config, "Nobody is on the line for \"$key\"")
            }
        }
    }

    /** The picture moves with the sound, and for whoever asked for no motion it does not move at all. */
    @Test
    fun theBreathFollowsTheRoundsAndStandsForWhoeverNeedsItStill() {
        for (still in listOf(false, true)) {
            val rounds = mutableIntStateOf(0)
            var rings = { 0f }
            var waits = { 0f }
            onPhone({
                StudioTheme(reduceMotion = still) {
                    rings = rememberBreath(rounds, alive = true)
                    waits = rememberWaiting(alive = true)
                }
            }) {
                advance(1_600)
                assertEquals(0f, rings(), "It has not rung yet")
                assertEquals(!still, waits() > 0f)
                rounds.intValue = 1
                advance(500)
                assertEquals(!still, rings() > 0f)
                advance(2_000)
                assertEquals(0f, rings(), "Between two rings it is quiet")
            }
        }
    }

    /** On the smallest phone with the largest words he sees who it is, and both ways, whole and with room for a thumb. */
    @Test
    fun aRingFitsTheSmallestPhoneWithTheLargestWords() =
        large {
            for (caller in listOf(CallSample.ravi, CallSample.longName, CallSample.stranger)) {
                val hand = RingHand({}) { _, _ -> }.apply { offer(CallSample.offer) }
                onPhone({ small { sampleCall(ringing.copy(caller = caller), hand) } }) {
                    for (word in listOf(caller.contact.name, "Voice call", "Answer", "Decline")) whole(word)
                    for (role in listOf(CallRole.Answer, CallRole.Decline)) {
                        val key = node(role.name).boundsInRoot
                        assertTrue(key.height >= THUMB && key.width >= THUMB, "$role $key")
                    }
                }
            }
        }

    /** Her newest words are the ones he has to read. What does not fit lies above them and not below. */
    @Test
    fun herNewestWordsAreInSightWithTheLargestLetters() =
        large {
            val hand = TalkHand({}) { _, _ -> }
            onPhone({ small { sampleTalk(CallSample.speaks, hand) } }) {
                val now = nodes().single { it.config.getOrNull(SemanticsProperties.LiveRegion) != null }
                val whole = assertNotNull(now.layout())
                val end = now.positionInRoot.y + whole.size.height
                assertTrue(
                    end <= now.boundsInRoot.bottom + 1f,
                    "The last line of $end stands below ${now.boundsInRoot}",
                )
            }
        }

    private fun CallPhone.whole(word: String) {
        val node = nodes().single { it.words == word }
        val text = assertNotNull(node.layout(), word)
        assertFalse(text.hasVisualOverflow, "\"$word\" is cut")
        val seen = node.boundsInRoot
        assertTrue(seen.top >= 0 && seen.bottom <= SMALL_HEIGHT && seen.height > 0, "\"$word\" at $seen")
        val lines = (0 until text.lineCount).map { word.substring(text.getLineStart(it), text.getLineEnd(it)).trim() }
        assertTrue(lines.all { line -> line.split(' ').all { it in word.split(' ') } }, "$lines breaks a word")
    }

    private fun SemanticsNode.layout(): TextLayoutResult? {
        val found = mutableListOf<TextLayoutResult>()
        config.getOrNull(SemanticsActions.GetTextLayoutResult)?.action?.invoke(found)
        return found.firstOrNull()
    }

    private fun CallPhone.reads(line: String) = nodes().any { it.words == line }

    private fun CallPhone.goBack() {
        assertNotNull(back).onBackPressed()
        advance(AWAKE_MS)
    }

    @Composable
    private fun mounted(room: @Composable () -> Unit) {
        val owner = LocalOnBackPressedDispatcherOwner.current
        SideEffect { back = owner?.onBackPressedDispatcher }
        room()
    }

    @Composable
    private fun small(room: @Composable () -> Unit) = Box(Modifier.size(SMALL_WIDTH.dp, SMALL_HEIGHT.dp)) { room() }

    private fun large(play: () -> Unit) {
        val before = RuntimeEnvironment.getFontScale()
        try {
            RuntimeEnvironment.setFontScale(LARGEST)
            play()
        } finally {
            RuntimeEnvironment.setFontScale(before)
        }
    }

    private companion object {
        const val AWAKE_MS = 480L
        const val SMALL_WIDTH = 360
        const val SMALL_HEIGHT = 568
        const val LARGEST = 2f
        const val THUMB = 48f
    }
}
