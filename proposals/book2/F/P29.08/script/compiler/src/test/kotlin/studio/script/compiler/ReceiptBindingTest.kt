package studio.script.compiler

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import studio.kernel.ContactId
import studio.kernel.FlagId
import studio.kernel.Outcome
import studio.kernel.Severity
import studio.kernel.SourceRef
import studio.kernel.StoryInstant
import studio.script.compiler.ast.Item
import studio.script.compiler.ast.Option
import studio.script.compiler.bind.ContinuationState
import studio.script.compiler.bind.DeadlineFields
import studio.script.compiler.bind.ReceiptBinding
import studio.script.compiler.bind.ReceiptBinding.Line
import studio.script.compiler.bind.ReceiptBinding.Receipt
import studio.script.compiler.bind.ReceiptBinding.State
import studio.script.compiler.parse.OptionKind
import studio.script.compiler.parse.OptionResult
import studio.script.model.ir.Body
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution

class ReceiptBindingTest {
    private val ref = SourceRef("sample", 1)
    private val player = ContactId("self")
    private val line = Line(player, "An outgoing message")

    @Test fun resolvedSpeechDistinguishesSkipSilenceAndZero() {
        val options = listOf(
            OptionDef("Send", say = "Send"),
            OptionDef("Silent"),
            OptionDef("Quote", say = "A different message"),
            OptionDef("Empty", say = " "),
        )
        fun selected(index: Int?) = ReceiptBinding.optionLine(player, options, index)
        assertEquals(Line(player, "Send"), selected(0))
        assertEquals(Line(player, "A different message"), selected(2))
        assertEquals(Outcome.Ok(Receipt(State.READ, 0)), ReceiptBinding.bind(ref, player, selected(0), true, "read"))
        for (index in listOf(null, -1, 1, 3, options.size, Int.MAX_VALUE)) {
            val absent = selected(index)
            assertNull(absent)
            assertEquals(Outcome.Ok(null), ReceiptBinding.bind(ref, player, absent, true, null))
            val result = ReceiptBinding.bind(ref, player, absent, true, "read")
            assertEquals("BIND_RECEIPT_NO_LINE", result.problemsOrEmpty().single().message)
        }
    }

    @Test fun quotedOptionUsesTheSameReceiptRulesAsMainSpeech() {
        val quoted = OptionDef("Reply", say = "Outgoing")
        val sent = ReceiptBinding.optionLine(player, listOf(quoted), 0)
        val result = ReceiptBinding.bind(ref, player, sent, false, "read")
        assertEquals("BIND_RECEIPT_NO_TICKS", result.problemsOrEmpty().single().message)
        val mismatch = ReceiptBinding.bind(
            ref, player, sent, true, "sent", 15, listOf("LEI\u0301DO."), mapOf("leído" to State.READ),
        )
        assertEquals(Receipt(State.SENT, 15), mismatch.getOrNull())
        assertEquals("BIND_RECEIPT_MISMATCH", mismatch.problemsOrEmpty().single().message)
    }

    @Test fun defaultsAndBoundStates() {
        assertEquals(Outcome.Ok(null), ReceiptBinding.bind(ref, player, null, false, null))
        for (state in State.entries) {
            val result = ReceiptBinding.bind(ref, player, line, true, state.name.lowercase(), 250)
            assertEquals(Outcome.Ok(Receipt(state, 250)), result)
        }
    }

    @Test fun missingSpeechAndIncomingMessagesAreRejected() {
        for (sent in listOf(null, Line(player, " "))) {
            val result = ReceiptBinding.bind(ref, player, sent, true, "read")
            assertEquals("BIND_RECEIPT_NO_LINE", result.problemsOrEmpty().single().message)
        }
        val incoming = Line(ContactId("peer"), "Incoming")
        val result = ReceiptBinding.bind(ref, player, incoming, true, "sent")
        assertEquals("BIND_RECEIPT_NOT_PLAYER", result.problemsOrEmpty().single().message)
    }

    @Test fun skinAndDelayChecksPrecedeEmission() {
        val result = ReceiptBinding.bind(ref, player, line, false, "read")
        assertEquals("BIND_RECEIPT_NO_TICKS", result.problemsOrEmpty().single().message)
        assertNull(ReceiptBinding.bind(ref, player, line, true, "sent", -1).getOrNull())
        assertNull(ReceiptBinding.bind(ref, player, line, true, "other").getOrNull())
    }

    @Test fun onlyAConflictingWholePhraseWarnsAndPreservesTheBinding() {
        fun check(text: String) = ReceiptBinding.bind(
            ref, player, line, true, "sent", narration = listOf(text),
            words = mapOf("read" to State.READ, "sent" to State.SENT),
        )
        assertEquals(Outcome.Ok(Receipt(State.SENT, 0)), check("Sent. Unread."))
        val result = check("READ.")
        assertEquals(Receipt(State.SENT, 0), result.getOrNull())
        val warning = result.problemsOrEmpty().single()
        assertEquals(Severity.WARNING, warning.severity)
        assertEquals(ref, warning.ref)
    }

    @Test fun equivalentUnicodeSpellingsMatchInEitherDirectionWithoutStrippingAccents() {
        fun warnings(phrase: String, beat: String) = ReceiptBinding.bind(
            ref, player, line, true, "sent", narration = listOf(beat), words = mapOf(phrase to State.READ),
        ).problemsOrEmpty().map { it.message }

        val mismatch = listOf("BIND_RECEIPT_MISMATCH")
        assertEquals(mismatch, warnings("leído", "LEI\u0301do."))
        assertEquals(mismatch, warnings("lei\u0301do", "Leído."))
        assertEquals(emptyList(), warnings("leído", "leido."))
        assertEquals(emptyList(), warnings("leído", "lei\u0301dox"))
    }

    @Test fun supplementaryLettersAndDigitsAreNotWordBreaks() {
        fun warnings(prefix: String) = ReceiptBinding.bind(
            ref, player, line, true, "sent",
            narration = listOf(prefix + "e\u0301"), words = mapOf("é" to State.READ),
        ).problemsOrEmpty().size

        assertEquals(0, warnings("\uD801\uDC00"))
        assertEquals(0, warnings("\uD835\uDFCE"))
        assertEquals(1, warnings("\uD83D\uDE00"))
    }

    private val spoken = OptionDef("First", say = "Overridden")
    private val silent = OptionDef("Second", outcome = listOf(Op.Say(player, Body.Text("Later"))))
    private val source = Item.Choice("Pick", listOf(spoken, silent).mapIndexed { i, option ->
        Option(OptionKind.OK, emptyList(), OptionResult.RIGHT, option.label, "", emptyList(), ref.copy(line = i + 2))
    }, ref)
    private val program = listOf(Op.Hold(1), Op.Enter(OpContext.InScene), Op.Ask(1), Op.Lock("Done", true))
    private val refs = listOf(ref.copy(line = 10), ref, ref, ref.copy(line = 4))
    private fun select(
        prefix: String,
        options: List<OptionDef> = listOf(spoken, silent),
        choice: Item.Choice = source,
        ops: List<Op> = program,
        sources: List<SourceRef> = refs,
        flags: Set<FlagId> = emptySet(),
        state: ContinuationState = ContinuationState(0),
    ): Outcome<ReceiptBinding.OptionAnchor?> {
        fun entry(values: List<OptionDef>) =
            InteractionDef(Presentation.REPLY, null, Resolution.COMMIT, "Pick", null, values)
        val decoy = entry(listOf(OptionDef("First", say = "Unrelated"), silent))
        return ReceiptBinding.timeoutAnchor(
            player, choice, DeadlineFields(5, prefix), ops, sources, listOf(decoy, entry(options)),
            StoryInstant(10), null, flags, state,
        )
    }

    @Test fun passAndZeroKeepDifferentSourceAnchors() {
        assertEquals(Outcome.Ok(null), select("none"))
        val anchor = ReceiptBinding.OptionAnchor(ref.copy(line = 2), Line(player, "Overridden"))
        assertEquals(Outcome.Ok(anchor), select("Fir"))
        val result = ReceiptBinding.bind(anchor.ref, player, anchor.line, true, "read")
        assertEquals(Outcome.Ok(Receipt(State.READ, 0)), result)
    }

    @Test fun laterSpeechCannotTurnSilentSelectionIntoAReceipt() {
        val anchor = checkNotNull(select("Sec").getOrNull())
        assertEquals(ref.copy(line = 3), anchor.ref)
        assertNull(anchor.line)
        val problem = ReceiptBinding.bind(anchor.ref, player, anchor.line, true, "read").problemsOrEmpty().single()
        assertEquals(anchor.ref, problem.ref)
        assertEquals("BIND_RECEIPT_NO_LINE", problem.message)
    }

    @Test fun invalidSelectionIsNeverAValidPass() {
        assertEquals("BIND_TIMEOUT_OPTION", select("Absent").problemsOrEmpty().single().message)
        val expr = checkNotNull(studio.kernel.FlagExpr.parse("A").getOrNull())
        val ops = program.dropLast(1) + listOf(Op.JumpUnless(expr, 5), program.last(), Op.Hold(1))
        val sources = refs + listOf(ref.copy(line = 5), ref.copy(line = 6))
        fun pass(flags: Set<FlagId>) = select("none", ops = ops, sources = sources, flags = flags)
        assertEquals("BIND_TIMEOUT_NO_PATH", pass(emptySet()).problemsOrEmpty().single().message)
        assertEquals(Outcome.Ok(null), pass(setOf(FlagId("A"))))
    }

    @Test fun rejectMisalignedOrAmbiguousSourceTables() {
        val duplicate = source.options.last().copy(ref = source.options.first().ref)
        val failures = listOf(
            select("Fir", listOf(silent, spoken)),
            select("Fir", choice = source.copy(options = listOf(source.options.first(), duplicate))),
            select("Fir", sources = refs.dropLast(1)),
            select("Fir", ops = listOf(program.first(), Op.Ask(0), Op.Ask(1), program.last())),
        )
        for (failure in failures) assertEquals("BIND_RECEIPT_ANCHOR", failure.problemsOrEmpty().single().message)
    }

    @Test fun aSkippedPageCannotProduceASuccessfulPassAtEndOfProgram() {
        val ops = program.dropLast(1) + Op.Page(0)
        val fresh = ContinuationState(1)
        assertEquals(Outcome.Ok(null), select("none", ops = ops, state = fresh))
        val seen = fresh.copy(completedPages = setOf(0))
        val rejected = select("none", ops = ops, state = seen)
        assertEquals("BIND_TIMEOUT_NO_PATH", rejected.problemsOrEmpty().single().message)
    }
}
