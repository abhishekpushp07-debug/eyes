package studio.surfaces

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.vm.Block
import studio.engine.vm.Input
import studio.engine.vm.Step
import studio.engine.vm.Vm
import studio.engine.vm.WorldHash
import studio.engine.world.World
import studio.kernel.AssetId
import studio.kernel.PinId
import studio.script.model.ir.ChoiceResult
import studio.script.model.ir.ClaimId
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.PagePart
import studio.script.model.ir.Presentation
import studio.script.model.ir.Target
import studio.script.model.pack.PackCodec
import studio.script.model.pack.TitlePack
import studio.surfaces.compare.CompareAnswer
import studio.surfaces.compare.ImagePoint
import studio.surfaces.compare.SharedTransform
import studio.surfaces.compare.places
import studio.surfaces.cross.CrossState
import studio.testkit.Fixtures

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class MiniToolsTest {
    private val title = checkNotNull(TitlePack.decode(Fixtures.bytes("$ROOT/title.pack")).getOrNull())
    private val first = episode("e01")
    private val second = episode("e02")

    @Test
    fun allToolsUseBoundTargets() {
        for (pack in listOf(first, second)) {
            val tools = pack.interactions.filter { it.present == Presentation.TOOL }
            assertTrue(tools.isNotEmpty())
            for (option in tools.flatMap { it.options }) {
                assertTrue(option.targets.isNotEmpty())
                assertFalse(option.targets.any { it is Target.Pick })
            }
        }
    }

    @Test
    fun confirmBothRegionsAndLeaveAnOutsideTapUnsubmitted() {
        val index = first.interactions.indexOfFirst { it.tool == "compare" }
        val prompt = advance(first, World.start(title, first), index)
        val places = first.direction.values.flatMap { it.places() }
        val answer =
            CompareAnswer(AssetId("return-gate")) { asset, point ->
                places.singleOrNull { it.contains(point) }?.let { Target.Hotspot(asset, it.id) }
            }
        val journal = mutableListOf<Input.Submit>()
        val transform = SharedTransform(ONE, ZERO)
        var misses = NONE

        fun confirm(point: ImagePoint) {
            answer.place(point, transform)
            assertTrue(
                answer.confirm(checkNotNull(answer.ring), { journal.add(Input.Submit(index, it)) }, { misses++ }),
            )
        }
        confirm(ZERO)
        assertEquals(SINGLE, misses)
        assertTrue(journal.isEmpty())
        val options = listOf("hatch", "cart")
        assertEquals(first.interactions[index].options.size, options.size)
        options.forEachIndexed { option, id ->
            confirm(places.single { it.id == id }.center)
            assertPicked(first, prompt, journal.last(), option)
        }
        assertEquals(options.size, journal.size)
    }

    @Test
    fun bareAndOrderedAttachmentsReachBothOutcomesAndIncompleteCommitDoesNothing() {
        val finished = advance(first, World.start(title, first), null)
        val index = second.interactions.indexOfFirst { it.tool == "cross" }
        val start = World.start(title, second, checkNotNull(finished.world.result).carry)
        val prompt = advance(second, start, index)
        val claims = listOf("gate", "recorder", "machine").map(::ClaimId)
        val journal = mutableListOf<Input.Submit>()

        fun submit(
            claim: String,
            vararg pins: String,
        ) {
            val state = CrossState<ClaimId, Target>(claims, setOf(SINGLE, PAIR))
            assertTrue(state.choose(ClaimId(claim)))

            fun commit() =
                state.commit({ Target.Sequence(it) }, Target::Against) { journal.add(Input.Submit(index, it)) }
            val before = journal.size
            assertFalse(commit())
            assertEquals(before, journal.size)
            pins.forEachIndexed { position, id ->
                val pin = PinId(id)
                assertTrue(pin in prompt.world.inventory.pins)
                assertTrue(state.order.set(position, Target.Pin(pin)))
            }
            assertTrue(commit())
            assertEquals(before.inc(), journal.size)
        }
        submit("recorder", "P04")
        submit("gate", "P02")
        submit("machine", "P03", "P04")
        submit("machine", "P04", "P03")
        val count = second.interactions[index].options.size
        assertEquals(count * PAIR, journal.size)
        journal.forEachIndexed { number, input -> assertPicked(second, prompt, input, number % count) }
    }

    @Test
    fun mountedComparisonResolvesEachOptionAfterAnOutsideMiss() {
        val question = first.interactions.single { it.tool == "compare" }
        question.options.forEachIndexed { option, row ->
            ToolSession("mini").use { phone ->
                phone.reach("compare")
                val baseline = phone.step
                val input = phone.selectSpot(row.targets.single() as Target.Hotspot)
                assertPicked(first, baseline, input, option)
            }
        }
    }

    @Test
    fun mountedArgumentChecksEveryClaimAndOrderBeforeSubmission() {
        val question = second.interactions.single { it.tool == "cross" }
        val answers = question.options.flatMap { it.targets }.filterIsInstance<Target.Against>()
        val pins = answers.filter { it.target is Target.Pin }
        val wrong = pins.last().target
        check(Target.Against(pins.first().claim, wrong) !in answers)
        question.options.forEachIndexed { option, row ->
            for (target in row.targets) {
                ToolSession("mini").use { phone ->
                    phone.reach(null)
                    phone.nextEpisode()
                    phone.reach("cross")
                    val baseline = phone.step
                    val miss = wrong.takeIf { target == pins.first() }
                    val input = phone.attachClaim(target as Target.Against, miss)
                    assertPicked(second, baseline, input, option)
                }
            }
        }
    }

    private fun ToolSession.reach(tool: String?) {
        repeat(LIMIT) {
            if (tool == null && step.block == Block.Ended) return
            if (tool != null && state.interaction?.tool == tool) return
            val open = (step.block as? Block.NeedsChoice)?.interaction
            val index =
                step.world.pending.optional
                    .firstOrNull() ?: open
            play(next(pack, step, index))
        }
        error("Mini tool was not reached")
    }

    private fun assertPicked(
        pack: EpisodePack,
        prompt: Step,
        input: Input.Submit,
        option: Int,
    ) {
        val selected = checkNotNull(Vm.apply(pack, prompt.world, input).getOrNull())
        val expected = checkNotNull(Vm.apply(pack, prompt.world, Input.Choose(input.interaction, option)).getOrNull())
        assertEquals(WorldHash.of(expected.world), WorldHash.of(selected.world))
        assertEquals(expected.block, selected.block)
    }

    private fun advance(
        pack: EpisodePack,
        start: World,
        goal: Int?,
    ): Step {
        var step = Vm.run(pack, start)
        repeat(LIMIT) {
            val pending = step.world.pending
            val open = (step.block as? Block.NeedsChoice)?.interaction
            val reached = if (goal == null) step.block == Block.Ended else goal == open || goal in pending.optional
            if (reached) {
                return step
            }
            val input = next(pack, step, pending.optional.firstOrNull() ?: open)
            step = checkNotNull(Vm.apply(pack, step.world, input).getOrNull())
        }
        error("Mini episode did not reach the requested prompt")
    }

    private fun next(
        pack: EpisodePack,
        step: Step,
        index: Int?,
    ): Input {
        val pending = step.world.pending
        pending.offers.keys
            .firstOrNull()
            ?.let { return Input.PinIt(it) }
        if (index != null) {
            val options = pack.interactions[index].options
            val enabled = options.indices.filterNot { it in pending.attempt(index).tried }
            val chosen = enabled.firstOrNull { options[it].result == ChoiceResult.RIGHT } ?: enabled.first()
            return Input.Choose(index, chosen)
        }
        val block = step.block
        if (block is Block.NeedsPage) {
            val page = pack.pages[block.page]
            val blanks = page.lines.flatten().filterIsInstance<PagePart.Blank>()
            return Input.Fill(block.page, blanks.map { page.bank.indexOf(it.answer) })
        }
        check(block == Block.NeedsSend) { block }
        return Input.Send
    }

    private fun episode(id: String): EpisodePack =
        checkNotNull(PackCodec.V1.decode(Fixtures.bytes("$ROOT/s1/$id.pack")).getOrNull())

    private companion object {
        const val ROOT = "build/titles/mini"
        const val LIMIT = 256
        const val ONE = 1f
        const val NONE = 0
        const val SINGLE = 1
        const val PAIR = 2
        const val ORIGIN = 0f
        val ZERO = ImagePoint(ORIGIN, ORIGIN)
    }
}
