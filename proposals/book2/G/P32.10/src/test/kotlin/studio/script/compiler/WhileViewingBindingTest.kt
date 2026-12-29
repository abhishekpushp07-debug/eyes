package studio.script.compiler

import org.junit.Assert.*
import org.junit.Test
import studio.script.compiler.bind.DeliveryOrder
import studio.script.compiler.bind.WhileViewingBinding as Bind
import studio.script.compiler.bind.WhileViewingBinding.Stage
import studio.script.model.ir.ViewKey
import studio.script.model.ir.ViewKind

internal class WhileViewingBindingTest {
    private val graph = requireNotNull(DeliveryOrder.build(0, listOf(listOf(1, 2), listOf(3), listOf(3), listOf(4), emptyList())))
    private val normal = Bind.Site(first = false, outcome = false, deadline = false, realTime = false)
    private val item = Stage(3, "pin(a)")
    private val pin = ViewKey(ViewKind.PIN, "a")
    private val available = mapOf(
        pin to setOf(1, 2),
        ViewKey(ViewKind.THREAD, "a") to setOf(0),
        ViewKey(ViewKind.FILE, "b") to setOf(3),
    )

    private fun bind(
        stage: Stage = item,
        site: Bind.Site = normal,
        grants: Map<ViewKey, Set<Int>> = available,
        extra: List<Stage> = emptyList(),
    ) = Bind.bind(graph, mapOf(3 to site, 4 to normal), grants, listOf(stage) + extra)

    private fun code(result: Bind.Result) = (result as Bind.Invalid).code

    @Test fun coverageAndDefaults() {
        val result = bind(extra = listOf(Stage(4, "file(b)", 5, 45))) as Bind.Bound
        assertEquals(2, result.cues.getValue(3).settle)
        assertEquals(listOf("pc=3 whileViewing=pin(a) fallback=20s", "pc=4 whileViewing=file(b) fallback=45s"),
            result.coverage())
        assertTrue(bind(Stage(3, "thread(a)", 1, 8)) is Bind.Bound)
    }

    @Test fun grantsMustCoverEveryRouteBeforeItem() {
        for (nodes in listOf(setOf(1), setOf(2, 3), setOf(4), emptySet())) {
            assertEquals("BIND_VIEWING_UNREACHABLE", code(bind(grants = mapOf(pin to nodes))))
        }
    }

    @Test fun exactTargetIdentity() {
        assertEquals("BIND_VIEWING_UNKNOWN", code(bind(Stage(3, "file(a)"))))
        for (text in listOf("pin()", "pin(a)extra", "app(a)", "pin(a,b)", "pin(\u00a0)")) {
            assertEquals("BIND_VIEWING_TARGET", code(bind(Stage(3, text))))
        }
    }

    @Test fun bounds() {
        for (seconds in listOf(7, 46, 120)) {
            assertEquals("BIND_VIEWING_FALLBACK_RANGE", code(bind(item.copy(fallback = seconds))))
        }
        for (seconds in listOf(0, 6)) {
            assertEquals("BIND_VIEWING_SETTLE_RANGE", code(bind(item.copy(settle = seconds))))
        }
    }

    @Test fun illegalSites() {
        assertEquals("BIND_VIEWING_FIRST", code(bind(site = normal.copy(first = true))))
        assertEquals("BIND_VIEWING_OUTCOME", code(bind(site = normal.copy(outcome = true))))
        assertEquals("BIND_VIEWING_TIMED", code(bind(site = normal.copy(realTime = true))))
        assertEquals("BIND_VIEWING_TIMED", code(bind(site = normal.copy(deadline = true))))
        assertEquals("BIND_VIEWING_SITE", code(bind(item.copy(pc = 9))))
    }

    @Test fun ambiguousStagesRejected() {
        assertEquals("BIND_VIEWING_DUPLICATE", code(bind(extra = listOf(item.copy(fallback = 12)))))
    }
}
