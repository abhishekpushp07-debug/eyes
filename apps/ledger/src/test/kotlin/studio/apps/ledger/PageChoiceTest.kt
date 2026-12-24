package studio.apps.ledger

import kotlinx.collections.immutable.toPersistentList
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import studio.apps.ledger.page.PageChoice
import studio.apps.ledger.page.PageReply
import studio.apps.ledger.page.onPage
import studio.engine.query.InteractionView
import studio.engine.query.interactionView
import studio.engine.vm.Block
import studio.engine.vm.Emit
import studio.engine.vm.Input
import studio.engine.vm.Step
import studio.engine.vm.Vm
import studio.engine.world.Carry
import studio.engine.world.World
import studio.script.model.ir.ChoiceResult
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.OpContext
import studio.script.model.ir.PagePart
import studio.script.model.pack.PackCodec
import studio.script.model.pack.TitlePack
import studio.testkit.Fixtures

internal class PageChoiceTest {
    /** ContextResolverTest identifies line 172 as the choice in this episode's ledger. */
    @Test
    fun episodeThreeLine172ChoosesAtTheFootOfTheSignedPage() {
        val id = Fixtures.read("script/model/src/test/fixtures/catalog-ids.txt").lineSequence().first()
        val root = "build/titles/$id"
        val title = checkNotNull(TitlePack.decode(Fixtures.bytes("$root/title.pack")).getOrNull())
        val pack = episode(root, "03")
        val ledger =
            OpContext.InApp(
                title.manifest.apps
                    .single { it.kind == "ledger" }
                    .id,
            )
        val first = throughPage(title, episode(root, "01"), Carry())
        val second = throughPage(title, episode(root, "02"), checkNotNull(first.world.result).carry)
        val world = throughPage(title, pack, checkNotNull(second.world.result).carry, ledger).world
        val index = checkNotNull(world.pending.interaction)
        val choice = checkNotNull(world.interactionView(pack, index))
        val expected = pack.interactions[index]
        check(choice.options.isNotEmpty())
        val sent = mutableListOf<Input.Choose>()
        val card = choice.onPage(sent::add)
        check(card.prompt == expected.prompt)
        check(card.rows.map { it.option.label } == expected.options.map { it.label })
        val row = card.rows.first { !it.struckThrough }
        card.activate(row.option)
        card.activate(row.option)
        val input = sent.single()
        assertEquals(Input.Choose(index, row.option.index), input)
        val next = checkNotNull(Vm.apply(pack, world, input).getOrNull())
        check(next.world.pending.interaction != index)
        verifyOutcome(choice, world.seq)
    }

    private fun verifyOutcome(
        choice: InteractionView,
        after: Int,
    ) {
        val reply = PageReply(choice, after)
        val outcome = "A revealed line"
        val sent = mutableListOf<Input.Choose>()
        val closed = reply.present(null, outcome, sent::add)
        check(closed.readOnly && closed.narration == outcome)
        closed.activate(closed.rows.first().option)
        val options = choice.options
        val tried = options.first().copy(tried = true)
        val retry = choice.copy(options = options.map { if (it.index == tried.index) tried else it }.toPersistentList())
        val live = reply.present(retry, outcome, sent::add)
        check(!live.readOnly && live.rows.first().struckThrough && live.narration == outcome)
        live.activate(tried)
        check(sent.isEmpty())
        val following = reply.present(choice.copy(index = choice.index.inc()), outcome, sent::add)
        check(following.narration == null)
    }

    @Test
    fun aConsumerCannotRestoreAStruckChoice() {
        val taps = mutableListOf<String>()
        val card = PageChoice("?", listOf("a", "b"), setOf("a"), null) { taps.add(it) }
        assertThrows(UnsupportedOperationException::class.java) {
            (card.rows as MutableList).add(PageChoice.Row("a", false))
        }
        card.activate("a")
        assertEquals(emptyList<String>(), taps)
    }

    @Test
    fun tapsAreOneShotUntilTheDecisionOwnerSuppliesANewSnapshot() {
        val taps = mutableListOf<String>()
        val options = listOf("a", "b")
        val first = PageChoice("?", options, emptySet(), null) { taps.add(it) }
        first.activate("a")
        first.activate("a")
        first.activate("b")
        assertEquals(listOf("a"), taps)
        val retry = PageChoice("?", options, setOf("a"), null) { taps.add(it) }
        retry.activate("b")
        assertEquals(options, taps)
    }

    @Test
    fun retryKeepsOptionsInPlaceAndForwardsOnlySelectableTaps() {
        val taps = mutableListOf<String>()
        val card = PageChoice("?", listOf("a", "b"), setOf("a"), "…") { taps.add(it) }
        assertEquals(listOf("a", "b"), card.rows.map { it.option })
        assertEquals(listOf(true, false), card.rows.map { it.struckThrough })
        card.activate("a")
        card.activate("c")
        card.activate("b")
        assertEquals(listOf("b"), taps)
        assertEquals("…", card.narration)
    }
}

private fun episode(
    root: String,
    number: String,
): EpisodePack = checkNotNull(PackCodec.V1.decode(Fixtures.bytes("$root/s1/e$number.pack")).getOrNull())

private fun throughPage(
    title: TitlePack,
    pack: EpisodePack,
    carry: Carry,
    ledger: OpContext.InApp? = null,
): Step {
    var step = Vm.run(pack, World.start(title, pack, carry))
    var context: OpContext? = null
    var signed = false
    repeat(INPUT_LIMIT) {
        for (event in step.emits) {
            if (event is Emit.ContextEntered) context = event.context
        }
        if (ledger == null && step.block == Block.Ended) return step
        if (ledger != null && context == ledger && step.block is Block.NeedsChoice) {
            check(signed)
            return step
        }
        val input = pack.beforePageChoice(step)
        val result = Vm.apply(pack, step.world, input)
        step = checkNotNull(result.getOrNull()) { "Rejected step $it (${input::class.simpleName}), ${step.block}" }
        if (input is Input.Fill) signed = true
    }
    error("The episode did not reach its notebook decision")
}

private fun EpisodePack.beforePageChoice(step: Step): Input {
    step.world.pending.offers.keys
        .firstOrNull()
        ?.let { return Input.PinIt(it) }
    step.world.pending.optional
        .firstOrNull()
        ?.let { return chooseAvailable(it) }
    return when (val block = step.block) {
        Block.NeedsSend -> {
            Input.Send
        }

        is Block.NeedsChoice -> {
            chooseAvailable(block.interaction)
        }

        is Block.NeedsPage -> {
            val page = pages[block.page]
            val parts = page.lines.flatten().filterIsInstance<PagePart.Blank>()
            Input.Fill(block.page, parts.map { page.bank.indexOf(it.answer) })
        }

        else -> {
            error("The notebook decision was not reached")
        }
    }
}

private fun EpisodePack.chooseAvailable(index: Int): Input.Choose {
    val options = interactions[index].options
    val selected =
        options.indices.firstOrNull { options[it].result == ChoiceResult.RIGHT }
            ?: options.indices.first { options[it].result == ChoiceResult.PARTIAL }
    return Input.Choose(index, selected)
}

private const val INPUT_LIMIT = 256
