package studio.engine

import studio.engine.query.infoAt
import studio.script.model.pack.PackCodec
import studio.script.model.pack.TitlePack
import studio.script.model.ir.InfoTarget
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

internal class BoundInfoTest {
    @Test
    fun verifyEveryPrefixOnTheCompiledBinding() {
        val dir = Path.of("..", "private-info")
        val pin = PinId(Files.readString(dir.resolve("pin-id")).trim())
        val catalog = checkNotNull(TitlePack.decode(Files.readAllBytes(dir.resolve("title.pack"))).getOrNull())
        val compiled = checkNotNull(PackCodec.V1.decode(Files.readAllBytes(dir.resolve("compiled.pack"))).getOrNull())
        val fixture = catalog to compiled
        val page = compiled.infoPages.single()
        val boundary = page.visibleFrom.toInt()
        val targets = listOf("created", "pinned-1", "pinned-2", "member-1", "member-2")
        val (title, pack) = fixture
        val grants = mutableListOf<Int>()

        fun walk(step: Step, depth: Int) {
            check(depth < 40)
            val world = step.world
            val grant = world.inventory.pins[pin]
            check(world.infoAt(pack, page.thread, boundary - 1) == null)
            if (grant == null) check(world.infoAt(pack, page.thread, world.seq) == null)
            if (grant != null) {
                check(grant.grantedSeq >= boundary)
                check(grant.source == "info(${page.thread.value})")
                check(world.infoAt(pack, page.thread, grant.grantedSeq - 1) == null)
                val view = checkNotNull(world.infoAt(pack, page.thread, grant.grantedSeq))
                for (row in targets) check(view.target(row) == InfoTarget(page.thread, row))
                check(view.target("missing") == null)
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
        check(grants.sorted() == Files.readAllLines(dir.resolve("reveals")).map(String::toInt))
    }
}
