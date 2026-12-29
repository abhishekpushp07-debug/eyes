package studio.sim

import org.junit.Test
import studio.engine.world.Carry
import studio.script.compiler.sem.EventKinds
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
        delivered.addAll(ring())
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

    /** Mini is older than a ringing phone. The small title of the calls brings the ring, and only that. */
    private fun ring(): Set<String> {
        val data = LocalSimulation.calls
        val routes = MiniRoutes(data.title, data.episodes.first())
        assertEquals(setOf(Stop.ENDED), routes.explore(Carry()).endings.keys)
        return routes.delivered.intersect(setOf(EventKinds.CALL_INCOMING))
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
