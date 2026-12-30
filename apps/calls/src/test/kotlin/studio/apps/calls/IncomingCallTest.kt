package studio.apps.calls

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.script.model.CallRole
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class IncomingCallTest {
    private val sent = mutableListOf<RingAct>()
    private var small = false

    private fun ringing(
        offer: RingOffer = CallSample.offer,
        reduceMotion: Boolean = false,
        time: CallTime = CallSample.halfGone,
        play: CallPhone.() -> Unit,
    ) {
        val hand = RingHand({}) { act, done -> done(sent.add(act)) }.apply { offer(offer) }
        val ring = Ring(CallSample.ravi, video = false, offer, time = time)
        onPhone({ sampleCall(ring, hand, reduceMotion = reduceMotion) { small = true } }, play)
    }

    @Test
    fun theWholeScreenWorksByItsNamesAlone() {
        for ((role, way) in listOf(
            CallRole.Answer to listOf("Answer"),
            CallRole.Decline to listOf("Decline"),
            CallRole.Message to listOf("Message", CallSample.BUSY),
        )) {
            ringing {
                advance(AWAKE_MS)
                assertEquals(
                    listOf("Answer", "Decline", "Message"),
                    nodes().filter { it.press != null }.map { it.words },
                )
                for (name in way) push(name)
                push("Answer")
                push("Decline")
            }
            assertEquals(listOf(role), sent.map { it.role })
            assertEquals(way.last(), sent.single().option?.label)
            sent.clear()
        }
    }

    @Test
    fun theFirstThingSaidIsWhoCallsAndNothingCountsDown() =
        ringing {
            val spoken = nodes().filter { it.words.isNotBlank() }.map { it.words }
            assertEquals(listOf("Ravi", "Voice call", "There is a clock here", "Answer", "Decline", "Message"), spoken)
            assertEquals(
                listOf("Ravi, Voice call"),
                nodes().mapNotNull { it.config.getOrNull(SemanticsProperties.PaneTitle) },
            )
            advance(AWAKE_MS)
            assertEquals(spoken, nodes().filter { it.words.isNotBlank() }.map { it.words })
            val name = nodes().first { it.words == "Ravi" }
            assertTrue(name.config.contains(SemanticsProperties.Heading))
            assertTrue(assertNotNull(name.config.getOrNull(SemanticsActions.CustomActions)).single().action())
            assertTrue(small)
            assertEquals(emptyList(), sent)
        }

    @Test
    fun whereNoClockRunsTheRingEndsByHisHand() =
        ringing(time = CallTime(waits = CallSample.halfGone.runs)) {
            advance(AWAKE_MS)
            assertTrue(nodes().none { it.words == "There is a clock here" })
            push("Let it pass")
            push("Let it pass")
            assertEquals(listOf(RingAct(CallRole.RingOut)), sent)
        }

    @Test
    fun aControlTheStoryDoesNotOfferSendsNothingAndSaysNotNow() =
        ringing(RingOffer()) {
            advance(AWAKE_MS)
            for (name in listOf("Answer", "Decline", "Message")) {
                assertEquals(null, node(name).state)
                push(name)
                assertEquals("Not now", node(name).state)
            }
            slide(MIDDLE_Y, MIDDLE_Y - WAY)
            assertEquals(emptyList(), sent)
        }

    @Test
    fun tenSecondsOfRingingComposeNothing() {
        for (reduceMotion in listOf(false, true)) {
            ringing(reduceMotion = reduceMotion) {
                advance(AWAKE_MS)
                val before = compositions
                advance(TEN_SECONDS)
                assertEquals(before, compositions)
                push("Message")
                assertTrue(compositions > before)
            }
        }
    }

    @Test
    fun theThumbAnswersUpwardsAndDeclinesDownwards() {
        for ((way, role) in listOf(-WAY to CallRole.Answer, WAY to CallRole.Decline)) {
            ringing {
                advance(AWAKE_MS)
                val y = (node("Answer").boundsInRoot.bottom + node("Decline").boundsInRoot.top) / HALF
                slide(y, y + way / HALF / HALF)
                assertEquals(emptyList(), sent)
                slide(y, y + way)
            }
            assertEquals(role, sent.single().role)
            sent.clear()
        }
    }

    @Test
    fun aThumbThatIsAlreadyMovingWhenItRingsTakesNothing() =
        ringing {
            assertTrue(assertNotNull(node("Decline").press)())
            // Longer than the rail is deaf: this thumb came down for something else.
            slide(MIDDLE_Y, MIDDLE_Y + WAY)
            advance(AWAKE_MS)
            assertEquals(emptyList(), sent)
        }

    private val SemanticsNode.state: String? get() = config.getOrNull(SemanticsProperties.StateDescription)

    private companion object {
        const val TEN_SECONDS = 10_000L
        const val AWAKE_MS = 480L
        const val MIDDLE_Y = 600f
        const val WAY = 80f
        const val HALF = 2f
    }
}
