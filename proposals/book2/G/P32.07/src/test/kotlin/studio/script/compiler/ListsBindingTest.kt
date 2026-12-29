package studio.script.compiler

import org.junit.Assert.*
import org.junit.Test
import studio.script.compiler.bind.ListsBinding.Bound
import studio.script.compiler.bind.ListsBinding.Invalid
import studio.script.compiler.bind.ListsBinding.Kind
import studio.script.compiler.bind.ListsBinding.Nothing
import studio.script.compiler.bind.ListsBinding.Row
import studio.script.compiler.bind.ListsBinding.Rows
import studio.script.compiler.bind.ListsBinding.Source
import studio.script.compiler.bind.ListsBinding.bind

class ListsBindingTest {
    private val a = Source(Kind.LOG, "a")
    private val b = Source(Kind.DOC, "b")
    private val c = Source(Kind.LOG, "c")
    private val columns = listOf(a, b, c)
    private val ab = Rows(listOf(Row(a, 1), Row(b, 2)))
    private fun table(source: Source) = mapOf(1 to Row(source, 1), 2 to Row(source, 2))

    @Test fun fourOrderedOptionsWithMixedColumnKinds() {
        val triple = Rows(listOf(Row(c, 1)) + ab.members)
        val ac = Rows(listOf(Row(a, 1), Row(c, 2)))
        val bc = Rows(listOf(Row(b, 1), Row(c, 1)))
        val result = bind(columns, listOf(ab, triple, ac, bc), resolve = ::table) as Bound
        assertEquals(listOf(2, 3, 2, 2), result.options.map { it?.size })
        assertEquals(columns, result.options[1]!!.map { it.source })
        assertEquals(1, result.optionFor(triple.members.toSet()))
        assertEquals(0, result.optionFor(ab.members.toSet()))
        assertNull(result.optionFor(emptySet()))
    }

    @Test fun noBindingAndExplicitNothingStayDistinct() {
        val result = bind(columns, listOf(null, Nothing, ab, null), 2, ::table) as Bound
        assertEquals(2, result.ties)
        assertEquals(listOf(null, emptySet(), ab.members.toSet(), null), result.options)
        assertEquals(1, result.optionFor(emptySet()))
        assertEquals(Invalid("BIND_NOTHING_TWICE", 2), bind(columns, listOf(Nothing, null, Nothing), resolve = ::table))
    }

    @Test fun repeatedColumnAndUnorderedDuplicatesAreRejected() {
        val conflict = Rows(ab.members + Row(a, 2))
        assertEquals(Invalid("BIND_LISTS_SAME_COLUMN", 0), bind(columns, listOf(conflict), resolve = ::table))
        val reverse = Rows(ab.members.reversed())
        assertEquals(Invalid("BIND_TARGET_SHARED", 2), bind(columns, listOf(ab, null, reverse), resolve = ::table))
    }

    @Test fun requireTwoVisibleMembersWithDistinctIdentities() {
        for (number in listOf(0, 3)) {
            val bad = Rows(ab.members + Row(c, number))
            assertEquals(Invalid("BIND_LISTS_ROW", 0), bind(columns, listOf(bad), resolve = ::table))
        }
        assertEquals(Invalid("BIND_LISTS_ROW"), bind(columns, listOf(ab)) { mapOf(1 to "same") })
        val single = Rows(listOf(Row(a, 1)))
        assertEquals(Invalid("BIND_LISTS_SIZE", 0), bind(columns, listOf(single), resolve = ::table))
    }

    @Test fun columnAndTieLimits() {
        for (sources in listOf(listOf(a), listOf(a, a), columns + listOf(a, b))) {
            assertEquals(Invalid("BIND_LISTS_COLUMNS"), bind(sources, listOf(ab), resolve = ::table))
        }
        for (ties in listOf(0, 3)) {
            assertEquals(Invalid("BIND_LISTS_TIES"), bind(columns, listOf(ab), ties, ::table))
        }
        assertEquals(Invalid("BIND_LISTS_SOURCE"), bind(columns, listOf(ab)) { if (it == c) null else table(it) })
        assertEquals(Invalid("BIND_LISTS_SOURCE"), bind(columns, listOf(ab)) { emptyMap<Int, Row>() })
    }

    @Test fun resolvedChoicesSurviveInputReuse() {
        val sources = columns.toMutableList()
        val members = ab.members.toMutableList()
        val result = bind(sources, listOf(Rows(members)), resolve = ::table) as Bound
        sources.clear()
        members.clear()
        assertEquals(columns, result.columns)
        assertEquals(0, result.optionFor(ab.members.toSet()))
    }
}
