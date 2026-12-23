package studio.engine

import studio.engine.vm.Block
import studio.engine.vm.Dump
import studio.engine.vm.Input
import studio.engine.vm.Invariants
import studio.engine.vm.Step
import studio.engine.vm.Vm
import studio.engine.world.Carry
import studio.engine.world.Status
import studio.engine.world.World
import studio.script.model.ir.ChoiceResult
import studio.script.model.ir.EpisodePack
import studio.script.model.pack.TitlePack
import studio.testkit.EngineAdapter
import studio.testkit.EngineDriver
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

internal typealias EngineFixture = Pair<TitlePack, EpisodePack>
internal typealias StoryDriver = EngineDriver<EngineFixture, Step, World, Block, Input>

internal fun EngineDriver.Companion.forTitle(
    id: String,
    compile: (String, Int) -> EngineFixture = ::sample,
    observe: (Step, Input?) -> Unit = { _, _ -> },
): StoryDriver = forTitle(id, compile, StoryAdapter, observe)

private object StoryAdapter : EngineAdapter<EngineFixture, Step, World, Block, Input> {
    override fun start(
        fixture: EngineFixture,
        previous: Step?,
    ): Step {
        val (title, pack) = fixture
        val before = previous?.world
        val carry =
            before
                ?.takeIf {
                    it.episode.season == pack.header.season && it.episode.episode.inc() == pack.header.episode
                }?.result
                ?.carry ?: Carry()
        return Vm.run(pack, World.start(title, pack, carry))
    }

    override fun apply(
        fixture: EngineFixture,
        world: World,
        input: Input,
    ): Step = validStep(fixture.second, world, input)

    override fun world(step: Step): World = step.world

    override fun block(step: Step): Block = step.block

    override fun check(
        fixture: EngineFixture,
        world: World,
    ): List<String> = Invariants.check(fixture.second, world)

    override fun transcript(
        world: World,
        redact: Boolean,
    ): String = Dump.transcript(world, redact)
}

internal object FirstRight : (EngineFixture, Step) -> Input? {
    override fun invoke(
        fixture: EngineFixture,
        step: Step,
    ): Input? {
        val world = step.world
        if (world.status != Status.RUNNING) return null
        val pending = world.pending
        pending.offers.keys
            .firstOrNull()
            ?.let { return Input.PinIt(it) }
        val interaction = pending.optional.firstOrNull() ?: (step.block as? Block.NeedsChoice)?.interaction
        val pack = fixture.second
        if (interaction == null) return firstRightInput(pack, step.block)
        val options = pack.interactions[interaction].options
        val available = options.indices.filterNot { it in pending.used[interaction].orEmpty() }
        val option =
            available.firstOrNull { options[it].result == ChoiceResult.RIGHT }
                ?: available.firstOrNull { options[it].result == ChoiceResult.PARTIAL }
                ?: error("No available non-wrong option for interaction $interaction")
        return Input.Choose(interaction, option)
    }
}

internal class EngineDriverTest {
    @Test fun firstRightReachesBothEndingLocksWithNoBrokenInvariants() {
        var starts = ZERO
        var accepted = ZERO
        val driver =
            EngineDriver.forTitle("mini") { _, input ->
                if (input == null) starts++ else accepted++
            }
        for (episode in FIRST..SECOND) {
            driver.start(episode)
            driver.runPolicy(FirstRight)
            assertEquals(Block.Ended, driver.block)
            assertEquals(Status.ENDED, driver.world.status)
            assertTrue(driver.transcript(redact = true).isNotEmpty())
        }
        assertEquals(SECOND, starts)
        assertTrue(accepted > ZERO)
    }

    private companion object {
        const val ZERO = 0
        const val FIRST = 1
        const val SECOND = 2
    }
}
