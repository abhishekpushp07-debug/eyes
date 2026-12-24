package studio.apps.chat

import studio.apps.chat.proof.ProofAttachment
import studio.apps.chat.proof.ProofFlow
import studio.apps.evidence.picker.ProofPicker
import studio.apps.evidence.picker.ProofPin
import studio.engine.query.Pins
import studio.engine.query.selectors
import studio.engine.session.Intent
import studio.engine.session.TitleSession
import studio.engine.vm.Block
import studio.engine.vm.Emit
import studio.engine.vm.Input
import studio.engine.vm.Step
import studio.engine.vm.Vm
import studio.engine.vm.WorldHash
import studio.engine.world.Item
import studio.engine.world.World
import studio.kernel.ThreadId
import studio.script.model.ir.ChoiceResult
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.PagePart
import studio.script.model.ir.Presentation
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

internal class E1ProofUiTest {
    private val packs = ProofPacks()
    private val pack = packs.episode
    private val proofs = pack.interactions.indices.filter { pack.interactions[it].present == Presentation.PROOF }
    private val first = proofs.first()
    private val second = proofs[1]
    private val start get() = Vm.run(pack, World.start(packs.title, pack))

    @Test
    fun fiveProofBranchesMatchIndependentEngineRuns() {
        val opening = routeTo(start, first)
        val question = advance(start, opening)
        val held = question.world.inventory.pins.keys
        val options = pack.interactions[first].options
        val right = options.first { it.result == ChoiceResult.RIGHT }.pins.first { it in held }
        val near = options.first { it.result != ChoiceResult.RIGHT }.pins.first { it in held }
        val accepted = opening + Input.Present(first, right)
        run("accepted", accepted)
        run("declined", opening + Input.Present(first, near))
        val (thread, bubble) =
            question.world.threads.entries.firstNotNullOf { (id, rows) ->
                rows.items
                    .filterIsInstance<Item.Bubble>()
                    .firstOrNull()
                    ?.let { id to it }
            }
        val save = Input.SavePin(thread, bubble.seq)
        val saved =
            apply(question, save)
                .world.inventory.playerPins
                .single()
        run("unlisted", opening + save + Input.Present(first, saved))
        val continued = advance(start, accepted)
        val (ask, show) = branches(continued)
        val later = advance(continued, ask)
        val pin =
            pack.interactions[second]
                .options
                .first { it.result == ChoiceResult.RIGHT }
                .pins
                .first { it in later.world.inventory }
        val contact = run("later", accepted + ask + Input.Present(second, pin))
        run("bypass", accepted + show, assertNotNull(contact))
    }

    private fun run(
        case: String,
        inputs: List<Input>,
        bypass: ThreadId? = null,
    ): ThreadId? {
        var lastThread: ThreadId? = null
        packs.play { session ->
            lateinit var visible: Pins
            observe(session.selectors.pins) { visible = it }
            var sawSecond = false
            observe(session.state) { if (it.interaction?.index == second) sawSecond = true }
            val owner = ProofAttachment.Owner(session) { visible }
            var expected = start
            for ((index, input) in inputs.withIndex()) {
                val before = session.state.value
                if (input is Input.Present) {
                    lastThread = pick(session, owner, expected.world, visible, input)
                } else {
                    session.intent(Intent.Play(input))
                }
                expected = apply(expected, input)
                settle(session)
                val after = session.state.value
                assertEquals(index.inc(), after.committedInputs)
                assertEquals(expected.world.seq, after.view.revealed)
                if (input is Input.Present && index == inputs.lastIndex) {
                    checkResponse(case, before.interaction?.patienceLeft, session, input, expected)
                }
            }
            if (bypass != null) {
                check(!sawSecond)
                noProof(session, owner, bypass, expected.world)
            }
            assertEquals(inputs.count { it is Input.Present }.toLong(), owner.receipts.value)
            owner.retire()
            val hash = assertNotNull(session.debugHash())
            assertEquals(WorldHash.of(expected.world), hash)
            println("Proof $case inputs=${inputs.size} hash=$hash")
        }
        return lastThread
    }

    private fun ProofTime.pick(
        session: TitleSession,
        owner: ProofAttachment.Owner,
        world: World,
        pins: Pins,
        input: Input.Present,
    ): ThreadId {
        val view = assertNotNull(session.state.value.interaction)
        check(view.index == input.interaction && view.options.isEmpty())
        val line = assertNotNull(view.anchor)
        val thread = OpContext.InThread(line.thread)
        if (session.state.value.director.focus != thread) {
            session.intent(Intent.Focus(thread))
            settle(session)
        }
        val state = session.state.value
        val bubbles = state.view.items(thread).filterIsInstance<Item.Bubble>()
        val target = bubbles.single { it.seq == line.seq }
        val controller = assertNotNull(owner.open())
        val other = bubbles.first { it.seq != line.seq }
        mountedSwipe(state, line.thread, other, other.from == world.player, controller)
        var explanations = 0
        check(!controller.select(input.pin.value, nowMs) { explanations++ })
        check(explanations == 1 && !controller.advance(nowMs + ProofFlow.SEND_MS))
        mountedSwipe(state, line.thread, target, target.from == world.player, controller)
        val held =
            pins.held.map { id ->
                val def = pack.pins.single { it.id == id }
                ProofPin(id.value, def.title, line.thread.value, def.description)
            }
        val saved =
            pins.saved.map {
                ProofPin(Input.Present(view.index, it).pin.value, "Saved", it.thread.value, player = true)
            }
        val picker =
            ProofPicker((held + saved).asReversed(), emptySet(), emptyList(), { owner.open() === controller }) {
                check(controller.select(it, nowMs) { error("Stale quote") })
            }
        val inventory = world.inventory
        val keys =
            inventory.pins.keys.map { it.value } + inventory.playerPins.map { Input.Present(view.index, it).pin.value }
        assertEquals(keys.sorted(), picker.keys.sorted())
        check(picker.choose(input.pin.value) && !picker.choose(input.pin.value))
        advance(ProofFlow.SEND_MS.dec())
        check(!controller.advance(nowMs))
        assertEquals(state.committedInputs, session.state.value.committedInputs)
        advance(1)
        check(controller.advance(nowMs) && !controller.advance(nowMs))
        return line.thread
    }

    private fun checkResponse(
        case: String,
        patience: Int?,
        session: TitleSession,
        input: Input.Present,
        expected: Step,
    ) {
        val after = session.state.value.interaction
        when (case) {
            "declined" -> assertEquals(patience, assertNotNull(after).patienceLeft)
            "unlisted" -> assertEquals(assertNotNull(patience).dec(), assertNotNull(after).patienceLeft)
            else -> check(after?.index != input.interaction)
        }
        val added = expected.emits.filterIsInstance<Emit.ItemAdded>().map { it.item }
        val option = pack.interactions[input.interaction].options.singleOrNull { input.pin in it.pins }
        val replies = option?.outcome.orEmpty().filterIsInstance<Op.Say>()
        val messages = added.filterIsInstance<Item.Bubble>().filter { it.from != expected.world.player }
        check(messages.isNotEmpty())
        assertEquals(replies.map { it.from to it.body }, messages.take(replies.size).map { it.from to it.body })
        if (case == "later") {
            val beat = assertNotNull(option).outcome.filterIsInstance<Op.Narrate>().single()
            val position = added.indexOfFirst { it is Item.Narration && it.beats == beat.beats }
            check(position >= 0 && replies.size == REPLIES)
            assertEquals(
                messages.take(REPLIES),
                added.drop(position.inc()).filterIsInstance<Item.Bubble>().take(REPLIES),
            )
        }
    }

    private fun noProof(
        session: TitleSession,
        owner: ProofAttachment.Owner,
        thread: ThreadId,
        world: World,
    ) {
        val state = session.state.value
        val lines = state.view.items(OpContext.InThread(thread)).filterIsInstance<Item.Bubble>()
        assertTrue(lines.any { it.from != world.player && it.at?.clock?.minuteOfDay == MINUTE })
        for (line in lines) {
            assertNull(owner.open())
            mountedSwipe(state, thread, line, line.from == world.player, null)
        }
        assertEquals(state.committedInputs, session.state.value.committedInputs)
    }

    private fun branches(base: Step): Pair<List<Input>, List<Input>> {
        var current = base
        val prefix = mutableListOf<Input>()
        repeat(MAX_INPUTS) {
            val input = next(current)
            if (input is Input.Choose && input.interaction < second) {
                val trials =
                    pack.interactions[input.interaction].options.indices.map { index ->
                        val choice = input.copy(option = index)
                        val tail = routeTo(apply(current, choice), second)
                        val route = prefix + choice + tail
                        (advance(base, route).block == Block.Ended) to route
                    }
                val ask = trials.firstOrNull { !it.first }
                val show = trials.firstOrNull { it.first }
                if (ask != null && show != null) return ask.second to show.second
            }
            current = apply(current, input)
            prefix.add(input)
        }
        error("Missing second proof branch")
    }

    private fun routeTo(
        initial: Step,
        target: Int,
    ): List<Input> {
        var step = initial
        val path = mutableListOf<Input>()
        repeat(MAX_INPUTS) {
            val open = step.world.pending
            if (step.block == Block.Ended || target == open.interaction || target in open.optional) return path
            val input = next(step)
            path.add(input)
            step = apply(step, input)
        }
        error("No progress toward proof")
    }

    private fun next(step: Step): Input {
        val pending = step.world.pending
        pending.offers.keys
            .firstOrNull()
            ?.let { return Input.PinIt(it) }
        val index = pending.optional.firstOrNull() ?: (step.block as? Block.NeedsChoice)?.interaction
        if (index != null) {
            val options = pack.interactions[index].options
            val enabled = options.indices.filterNot { it in pending.attempt(index).tried }
            val chosen =
                enabled.firstOrNull { options[it].result == ChoiceResult.RIGHT }
                    ?: enabled.first { options[it].result == ChoiceResult.PARTIAL }
            return Input.Choose(index, chosen)
        }
        val block = step.block
        if (block is Block.NeedsPage) {
            val page = pack.pages[block.page]
            val blanks = page.lines.flatten().filterIsInstance<PagePart.Blank>()
            return Input.Fill(block.page, blanks.map { page.bank.indexOf(it.answer) })
        }
        check(block == Block.NeedsSend)
        return Input.Send
    }

    private fun advance(
        step: Step,
        inputs: List<Input>,
    ) = inputs.fold(step, ::apply)

    private fun apply(
        step: Step,
        input: Input,
    ) = checkNotNull(Vm.apply(pack, step.world, input).getOrNull()).also { check(it.block != Block.Faulted) }

    private companion object {
        const val MAX_INPUTS = 256
        const val REPLIES = 4
        const val MINUTE = 628
    }
}
