package studio.script.compiler

import org.junit.Assert.*
import org.junit.Test
import studio.script.compiler.bind.ContinuesBinding
import studio.script.compiler.bind.ContinuesBinding.Site
import studio.script.compiler.bind.DeliveryOrder
import studio.script.compiler.bind.ListsBinding
import studio.script.compiler.bind.ListsBinding.Bound
import studio.script.compiler.bind.ListsBinding.Invalid
import studio.script.compiler.bind.ListsBinding.Kind
import studio.script.compiler.bind.ListsBinding.Row
import studio.script.compiler.bind.ListsBinding.Rows
import studio.script.compiler.bind.ListsBinding.Source

internal class ContinuesBindingTest {
    private val columns = List(3) { Source(Kind.LOG, "c$it") }

    private fun bound(order: List<Source> = columns): Bound<String> {
        val options = listOf(null, Rows(order.map { Row(it, 1) }), ListsBinding.Nothing)
        return ListsBinding.bind(order, options) { source -> mapOf(1 to source.id) } as Bound<String>
    }

    private val first = Site("a", 1, bound())
    private val next = Site("b", 2, bound())
    private val graph = requireNotNull(DeliveryOrder.build(0, listOf(listOf(1), listOf(2), emptyList())))

    @Test fun toolOrOptionListResolvesTheSamePreviousRows() {
        val previous = ContinuesBinding.bind(graph, listOf(first, next), "a", "b") as Bound<String>
        val tool = requireNotNull(previous.optionFor(setOf("c2", "c0", "c1")))
        assertEquals(1, tool)
        assertEquals(setOf("c0", "c1", "c2"), previous.options[tool])
        assertEquals(previous.options[1], previous.options[tool])
        assertNull(previous.options[0])
        assertEquals(emptySet<String>(), previous.options[2])
    }

    @Test fun reorderedOrDifferentColumnsAreInvalid() {
        for (other in listOf(columns.reversed(), columns.take(2))) {
            val sites = listOf(first, next.copy(lists = bound(other)))
            assertEquals(Invalid("BIND_CONTINUES_COLUMNS"), ContinuesBinding.bind(graph, sites, "a", "b"))
        }
    }

    @Test fun everyPathRequiresTheEarlierChoiceAndBothAnchorsMustBeUnique() {
        val bypass = requireNotNull(DeliveryOrder.build(0, listOf(listOf(1, 2), listOf(2), emptyList())))
        val sites = listOf(first, next)
        assertEquals(Invalid("BIND_CONTINUES_ORDER"), ContinuesBinding.bind(bypass, sites, "a", "b"))
        assertEquals(Invalid("BIND_CONTINUES_ORDER"), ContinuesBinding.bind(graph, sites, "b", "a"))
        assertEquals(Invalid("BIND_CONTINUES_ANCHOR"), ContinuesBinding.bind(graph, sites + first, "a", "b"))
        assertEquals(Invalid("BIND_CONTINUES_ANCHOR"), ContinuesBinding.bind(graph, sites, "x", "b"))
    }
}
