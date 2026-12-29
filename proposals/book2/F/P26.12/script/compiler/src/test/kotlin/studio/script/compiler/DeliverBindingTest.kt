package studio.script.compiler

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import studio.engine.query.ThreadBirth
import studio.kernel.ContactId
import studio.kernel.SourceRef
import studio.kernel.ThreadId
import studio.script.compiler.bind.DeliverBinding
import studio.script.compiler.bind.DeliverBinding.Request
import studio.script.compiler.bind.DeliverBinding.Step

internal class DeliverBindingTest {
    private val origin = ThreadId("origin")
    private val inbox = ThreadId("inbox")
    private val peer = ContactId("peer")
    private val ref = SourceRef("sample", 12)
    private val third = Request(3, inbox, ref)
    private val text = "  A · B  é…  "
    private val source = """First · Second · Peer: "$text" aside · Local: "next"""".trimEnd()
    private val members = mapOf(inbox to setOf(peer), origin to emptySet())

    private fun plan(vararg requests: Request, raw: String = source) =
        DeliverBinding.lower(raw, requests.toList(), ContactId("me"), mapOf("Peer" to peer)::get, members)

    @Test
    fun onlyNamedSpeechMoves() {
        assertEquals(
            listOf(
                Step.Here(1, "First"), Step.Here(2, "Second"), Step.Incoming(3, inbox, peer, text),
                Step.Here(3, "aside"), Step.Here(4, "Local: \"next\""),
            ),
            plan(third).getOrNull(),
        )
    }

    @Test
    fun replayOfCommittedReplyKeepsTheNoticeAtItsOwnPosition() {
        val reveals = plan(third).getOrNull()!!.mapIndexed { index, step ->
            ThreadBirth.Reveal(ThreadBirth.Position(1, index), origin, (step as? Step.Incoming)?.thread)
        }
        var state = ThreadBirth.resume().getOrNull()!!
        val notices = reveals.mapNotNull { reveal ->
            val emission = state.reveal(reveal).getOrNull()!!
            state = emission.next
            emission.notice
        }
        assertEquals(listOf(ThreadBirth.NoticeRoute(inbox, ThreadBirth.Position(1, 2))), notices)
        val restored = ThreadBirth.resume(reveals.take(3)).getOrNull()!!
        assertEquals(studio.kernel.Outcome.Ok(null), restored.reveal(reveals[2]))
        val next = restored.reveal(reveals[3]).getOrNull()!!
        assertNull(next.notice)
        assertEquals(origin, next.rows.first().id)
        assertEquals(state.rows, next.next.reveal(reveals.last()).getOrNull()!!.next.rows)
    }

    @Test
    fun laterBadMemberWithholdsWholeOption() {
        val failure = plan(third, Request(4, origin, ref), raw = source + " · Peer: \"other\"")
        val rejected = plan(third, Request(5, origin, ref), raw = source + " · Peer: \"other\"")
        assertEquals("BIND_DELIVER_NOT_MEMBER at beat 5", rejected.problemsOrEmpty().single().message)
        assertEquals(ref, rejected.problemsOrEmpty().single().ref)
        assertEquals("BIND_DELIVER_SPEAKER at beat 4", failure.problemsOrEmpty().single().message)
        assertNull(rejected.getOrNull())
    }

    @Test
    fun malformedOrAmbiguousRequestsCannotMoveAnotherBeat() {
        assertNull(plan(third.copy(beat = 0)).getOrNull())
        assertNull(plan(third, third).getOrNull())
        assertNull(plan(third.copy(thread = ThreadId("missing"))).getOrNull())
        assertNull(plan(third, raw = "a · b · Peer: \"unfinished").getOrNull())
    }

    @Test
    fun unboundLevelZeroRemainsLocal() {
        assertEquals(Step.Here(3, "Peer: \"$text\" aside"), plan().getOrNull()!![2])
    }

    @Test
    fun cannotRouteOnlyTheFirstOfTwoQuotesOrAnAttachedSuffix() {
        for (suffix in listOf(" and \"second\"", "joined", "\tnote")) {
            val raw = "first · second · Peer: \"one\"$suffix"
            val error = plan(third, raw = raw).problemsOrEmpty().single()
            assertEquals("BIND_DELIVER_BEAT at beat 3", error.message)
            assertEquals(ref, error.ref)
            assertEquals(Step.Here(3, raw.substringAfterLast(" · ")), plan(raw = raw).getOrNull()!!.last())
        }
    }
}
