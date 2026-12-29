package studio.script.compiler

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import studio.engine.query.ThreadBirth
import studio.kernel.ContactId
import studio.kernel.SourceRef
import studio.kernel.ThreadId
import studio.script.compiler.ast.Item
import studio.script.compiler.ast.Option
import studio.script.compiler.bind.DeliverBinding
import studio.script.compiler.parse.OptionKind
import studio.script.compiler.parse.OptionResult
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

    private val first = Option(OptionKind.OK, emptyList(), OptionResult.RIGHT, "A", source, emptyList(), ref)
    private val choice = Item.Choice("?", listOf(first, first.copy(label = "B", outcome = "Local")), ref)

    private fun compile(vararg entries: Pair<Int, List<Request>>) = DeliverBinding.plan(
        choice, mapOf(*entries), ContactId("me"), mapOf("Peer" to peer)::get, members,
    )

    @Test
    fun firstOptionIsIndependentOfSkipAndUnboundOptions() {
        val plans = compile(0 to listOf(third), 1 to emptyList()).getOrNull()!!
        assertEquals(setOf(0), plans.keys)
        assertEquals(Step.Incoming(3, inbox, peer, text), plans.getValue(0)[2])
        assertEquals(emptyMap(), compile().getOrNull())
        assertEquals("BIND_DELIVER_OPTION", compile(-1 to listOf(third)).problemsOrEmpty().single().message)
    }

    @Test
    fun invalidSiblingWithholdsCompiledRoutes() {
        val bad = third.copy(ref = SourceRef("binding", 21))
        val result = compile(0 to listOf(third), 1 to listOf(bad))
        assertNull(result.getOrNull())
        assertEquals(bad.ref, result.problemsOrEmpty().single().ref)
        assertEquals("BIND_DELIVER_BEAT at beat 3", result.problemsOrEmpty().single().message)
        assertNull(compile(2 to emptyList()).getOrNull())
    }
}
