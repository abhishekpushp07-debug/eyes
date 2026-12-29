package studio.sim

import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import studio.engine.vm.Input
import studio.engine.vm.Vm
import studio.engine.world.World
import studio.kernel.PinId
import studio.script.model.ir.Target
import studio.testkit.Fixtures
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The title that holds every form of answer as docs/bindings/targets.md shows it, played once for each of them. */
internal class EveryAnswerTest {
    @get:Rule val temporary = TemporaryFolder()

    @Test
    fun whatAnOptionNamesIsTakenWhenThePlayerGivesIt() {
        val root = Fixtures.repoRoot().resolve("titles/_fixtures/heads")
        val made = EmittedTitle(root, temporary.root.toPath()).inputs
        val pack = made.episodes.single()
        val waiting = Vm.run(pack, World.start(made.title, pack))
        val options = pack.interactions.single().options
        assertTrue(options.size > MANY)
        val taken =
            options.map { option ->
                val given = Input.Submit(FIRST, asThePlayer(option.targets.single()))
                val after = Vm.apply(pack, waiting.world, given).getOrNull()
                after
                    ?.world
                    ?.flags
                    .orEmpty()
                    .toList()
            }
        assertEquals(options.map { it.flags }, taken)
    }

    /** The star is the writer's word for "and anything after". A player gives the thing itself. */
    private fun asThePlayer(target: Target): Target =
        if (target is Target.Sequence && target.openTail) {
            Target.Sequence(target.items + Target.Pin(PinId("P02")))
        } else {
            target
        }

    private companion object {
        const val FIRST = 0
        const val MANY = 25
    }
}
