package studio.script.compiler

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import studio.script.compiler.resolve.CallResolver.CallPlan
import studio.script.compiler.resolve.CallResolver.Context
import studio.script.compiler.resolve.CallResolver.End
import studio.script.compiler.resolve.CallResolver.Invalid
import studio.script.compiler.resolve.CallResolver.Kind
import studio.script.compiler.resolve.CallResolver.Line
import studio.script.compiler.resolve.CallResolver.Missed
import studio.script.compiler.resolve.CallResolver.Open
import studio.script.compiler.resolve.CallResolver.Plans
import studio.script.compiler.resolve.CallResolver.Scene
import studio.script.compiler.resolve.CallResolver.Spoken
import studio.script.compiler.resolve.CallResolver.Step
import studio.script.compiler.resolve.CallResolver.resolve
import studio.script.model.SpeechProfile

internal class CallResolverTest {
    private val dial = Open("a", incoming = false)
    private val ring = Open("b", incoming = true)
    private val context = Context("a", oneToOne = true)
    private val end = End("a", 8, "n")
    private fun plans(vararg steps: Step) = assertIs<Plans>(resolve(steps.toList())).calls

    @Test
    fun episodeBoundariesDoNotJoinAnOrdinalToAnEarlierRing() {
        val calls = plans(Missed("a"), Missed("b", 3)) + plans(dial) + plans(End("a", 400, ordinal = true))
        assertEquals(listOf(Kind.Missed, Kind.Missed, Kind.Dialing, Kind.Connected), calls.map { it.kind })
        assertEquals(3, calls[1].count)
        assertEquals(CallPlan(0, "a", Kind.Connected, end = 0, seconds = 400), calls.last())
        assertEquals(true, calls.all { it.lines.isEmpty() })
        assertEquals(listOf(Kind.Dialing, Kind.Incoming), plans(dial, Scene, ring).map { it.kind })
    }

    @Test
    fun speechUsesTheNextSpeakersPauseAndResetsAfterHangup() {
        val first = Line("a", "A B.", SpeechProfile())
        val second = Line("me", "C", SpeechProfile(wordsPerMinute = 120, answerPauseMs = 350))
        val calls = plans(dial, context, first, second, first, end, ring, End("b", 2))
        assertEquals(listOf(Spoken(2, 0), Spoken(3, 1400), Spoken(4, 2400)), calls[0].lines)
        assertEquals("n", calls[0].note)
        assertEquals(8, calls[0].seconds)
        assertEquals(CallPlan(6, "b", Kind.Connected, end = 7, seconds = 2), calls[1])
    }

    @Test
    fun connectedCallMustCloseEvenWhenThereIsNoSpeech() {
        for (steps in listOf(listOf(dial, context), listOf(dial, context, Scene, end))) {
            assertEquals(Invalid("SEMANTIC_CALL_NEVER_ENDED", 0), resolve(steps))
        }
    }

    @Test
    fun badPathsYieldOneDiagnosticAndNoPartialPlan() {
        assertEquals(Invalid("SEMANTIC_CALL_OVERLAP", 1), resolve(listOf(dial, ring)))
        assertEquals(Invalid("SEMANTIC_CALL_OVERLAP", 1), resolve(listOf(ring, Missed("a"))))
        assertEquals(Invalid("SEMANTIC_CALL_THREAD", 1), resolve(listOf(dial, context.copy(oneToOne = false))))
        assertEquals(Invalid("SEMANTIC_CALL_CONTACT", 1), resolve(listOf(ring, context)))
        assertEquals(Invalid("SEMANTIC_CALL_CONTACT", 1), resolve(listOf(ring, end.copy(ordinal = true))))
        assertEquals(Invalid("SEMANTIC_CALL_NO_START", 0), resolve(listOf(end)))
        assertEquals(Invalid("SEMANTIC_CALL_NO_START", 0), resolve(listOf(context)))
        assertEquals(Invalid("SEMANTIC_CALL_COUNT", 0), resolve(listOf(Missed("a", 0))))
        assertEquals(Invalid("SEMANTIC_CALL_LENGTH", 1), resolve(listOf(dial, end.copy(seconds = -1))))
        val line = Line("a", "A", SpeechProfile())
        assertEquals(Invalid("SEMANTIC_CALL_NO_CONTEXT", 1), resolve(listOf(dial, line)))
    }
}
