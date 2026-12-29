package studio.apps.calls

import kotlin.test.*
import studio.apps.calls.RealInterruptions.*
import studio.apps.calls.screen.*
import studio.engine.query.Kind
import studio.engine.session.CallFact.*
import studio.engine.session.CallSelector
import studio.engine.session.CallState.*
import studio.media.call.*
import studio.script.compiler.bind.CallChoiceBinding.Node
import studio.script.compiler.bind.CallChoiceBinding.Option
import studio.script.compiler.bind.CallChoiceBinding.Ring
import studio.script.compiler.bind.CallChoiceBinding.bind
import studio.script.compiler.resolve.CallResolver.Context

/** Isolated harness. The app receives resolved indices and timing, never a compiler dependency. */
internal class BoundRecoveryTest {
    private val open = Open("r", "c", 42, Kind.Incoming, staged = true)
    private val mixes = mutableListOf<CallMix>()
    private val audio = CallAudio(VoicePath(), mixes::add)
    private val call = CallOccurrence(true, "tone").also { audio.select(it) }
    private var now = 1234L
    private val commits = mutableListOf<Int>()

    private fun writer(selected: CallSelector, bound: Ring) =
        RealInterruptions(selected, { if (it == null) audio.pause(call) else audio.resumeRing(call) }) { id, input ->
            assertEquals(open.id, id)
            commits += when (input) {
                is Input.Choose -> input.option.toInt()
                Input.Timeout -> assertNotNull(bound.onTimeout)
                else -> fail()
            }
        }

    @Test fun fiveDeadlinesKeepOriginalIndicesAndResumeWithAnEntireCycle() {
        val options = listOf(
            Option("a", listOf("decline")), Option("b", listOf("ringout")),
            Option("c", listOf("message"), say = "c"), Option("d", listOf("answer"), target = 0),
        )
        for (seconds in 6..18 step 3) for (expected in options.indices) {
            commits.clear()
            mixes.clear()
            val bound = assertIs<Ring>(bind("call", "c", options, seconds, listOf(Node(Context("c", true)))))
            val offer = Offer.Choice(bound.answer?.toString(), bound.decline?.toString(),
                bound.message?.toString(), assertNotNull(bound.durationMs))
            val key = Key(10L * seconds + expected, open, offer, bound.onTimeout)
            val frame = Save(open, Ringing("c"), null, 0)
            val journal = object : Journal {
                var value = Receipt(key, frame)
                override fun selected() = value
                override fun replace(previous: Receipt, next: Receipt): Boolean {
                    if (previous != value) return false
                    value = next
                    return true
                }
            }
            fun restore(save: Save) = writer(CallSelector().apply { accept(open.copy()) }, bound)
                .recover(key, save, journal) { now }
            val first = assertNotNull(restore(frame))
            assertTrue(first.gain())
            now += 134
            assertEquals("2", first.sample(Control.Message))
            now += 3000
            first.loss()
            val checkpoint = journal.value.frame.copy()
            assertEquals(3134L, checkpoint.activeMs)
            assertEquals(Ringing("c"), checkpoint.state)
            assertEquals(CallMix(), mixes.last())
            now += 90000
            first.confirm()
            assertNull(restore(frame))
            val next = assertNotNull(restore(checkpoint))
            assertTrue(next.gain())
            assertEquals(CallMix(cueLoop = "tone", ringHaptic = true), mixes.last())
            assertEquals(2, mixes.count { it.ringHaptic })
            now += seconds * 1000L - 3135
            next.sample()
            assertTrue(commits.isEmpty())
            when (expected) {
                0 -> next.sample(Control.Decline)
                1 -> {
                    now++
                    next.sample(Control.Answer)
                }
                2 -> {
                    assertEquals("2", next.sample(Control.Message))
                    next.confirm()
                }
                3 -> next.sample(Control.Answer)
            }
            assertEquals(Status.Spent, journal.value.status)
            assertNull(restore(checkpoint.copy()))
            next.sample(Control.Answer)
            assertEquals(listOf(expected), commits)
            assertEquals(CallMix(), mixes.last())
        }
    }
}
