package studio.sim

import org.junit.Test
import studio.engine.world.Carry
import studio.script.model.ir.Op
import kotlin.test.assertEquals
import kotlin.test.assertTrue

internal class MiniExhaustiveGateTest {
    @Test
    fun everyMiniEpisodeCoversItsWholeDomain() {
        val data = LocalSimulation.mini
        var starts = setOf(Carry())
        val delivered = mutableSetOf<String>()
        val reports =
            data.episodes.map { pack ->
                val routes = MiniRoutes(data.title, pack)
                for (carry in starts) {
                    val exploration = routes.explore(carry)
                    assertEquals(setOf(Stop.ENDED), exploration.endings.keys)
                }
                assertEquals(setOf(Stop.ENDED), routes.stops)
                starts = routes.carries
                delivered.addAll(routes.delivered)
                routes.report()
            }

        val ops = data.episodes.flatMap { it.ops }
        val options = data.episodes.flatMap { it.interactions }.flatMap { it.options }
        val defaults = MiniRoutes.defaults()
        complete("ops", reports.sumOf { it.executed }, ops.size)
        complete(
            "branch sides",
            reports.sumOf { it.branches.values.sumOf { sides -> sides.size } },
            SIDES * ops.count { it is Op.JumpUnless },
        )
        complete("options", reports.sumOf { it.options.values.count { picks -> picks > ZERO } }, options.size)
        complete("default events", defaults.intersect(delivered).size, defaults.size, defaults - delivered)
        assertTrue(reports.all { it.full })

        // Lowering emits JumpUnless for authored guards. Jump is reserved for raw IR.
        val authored = Op::class.java.permittedSubclasses.toSet() - Op.Jump::class.java
        val used: Set<Class<*>> = (ops + options.flatMap { it.outcome }).map { it.javaClass }.toSet()
        assertTrue(used.containsAll(authored), "Mini misses ${authored - used}")
    }

    private fun complete(
        metric: String,
        reached: Int,
        total: Int,
        missing: Set<String> = emptySet(),
    ) {
        assertTrue(total > ZERO, "Empty mini domain for $metric")
        assertEquals(total, reached, "Mini $metric" + if (missing.isEmpty()) "" else " missing $missing")
        System.out.appendLine("Mini $metric 100% ($reached/$total)")
    }

    private companion object {
        const val ZERO = 0
        const val SIDES = 2
    }
}
