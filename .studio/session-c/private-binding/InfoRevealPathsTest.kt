package studio.engine

import studio.engine.vm.Input
import studio.engine.vm.Step
import studio.engine.vm.Vm
import studio.engine.world.Carry
import studio.engine.world.World
import studio.kernel.PinId
import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertTrue

internal class InfoRevealPathsTest {
    @Test
    fun enumerateChoicePrefixesToTheFirstGrant() {
        val dir = Path.of("..", "private-info")
        val pin = PinId(Files.readString(dir.resolve("pin-id")).trim())
        val fixture = sample(referenceId)
        val (title, pack) = fixture
        val grants = mutableListOf<Int>()

        fun walk(step: Step, depth: Int) {
            check(depth < 40)
            val world = step.world
            val grant = world.inventory.pins[pin]
            if (grant != null) {
                grants.add(grant.grantedSeq)
                check(grant.grantedSeq > 0 && grant.grantedSeq <= world.seq)
                return
            }
            val next = checkNotNull(FirstRight(fixture, step))
            if (next is Input.Choose) {
                val tried = world.pending.attempt(next.interaction).tried
                for (index in pack.interactions[next.interaction].options.indices) {
                    if (index !in tried) walk(validStep(pack, world, next.copy(option = index)), depth + 1)
                }
            } else {
                check(next is Input.Send)
                walk(validStep(pack, world, next), depth + 1)
            }
        }

        walk(Vm.run(pack, World.start(title, pack, Carry())), 0)
        assertTrue(grants.size >= 12)
        Files.writeString(dir.resolve("reveals"), grants.sorted().joinToString("\n"))
    }
}
