package studio.script.compiler

import org.junit.Assert.*
import org.junit.Test
import studio.script.compiler.bind.CaseBinding as C

internal class CaseBindingTest {
    private val tray = listOf(1, 2, 3, 4)
    private val path = C.Path(tray.toSet(), setOf(5))
    private val rules = listOf(
        C.Option(listOf(1, 2), true), C.Option(listOf(2, 1, 3)),
        C.Option(listOf(3, 2), true), C.Option(listOf(4, 2)),
    )
    private fun bind(
        data: List<C.Option<Int>> = rules, paths: List<C.Path<Int>> = listOf(path), demand: String = "m",
    ) = C.bind(demand, setOf("m"), tray, paths, data)

    @Test fun everyArrangementUpToLengthThreeWithFourOptions() {
        val result = bind() as C.Bound
        val rows = result.report().toList()
        assertEquals(40, rows.size)
        assertEquals(40, rows.map { it.items }.distinct().size)
        assertEquals(mapOf(1 to 4, 2 to 12, 3 to 24), rows.groupingBy { it.items.size }.eachCount())
        for ((items, index) in rows) {
            assertEquals(items.distinct(), items)
            assertTrue(tray.containsAll(items))
            val expected = when {
                items.take(2) == listOf(1, 2) -> 0
                items == listOf(2, 1, 3) -> 1
                items.take(2) == listOf(3, 2) -> 2
                items == listOf(4, 2) -> 3
                else -> null
            }
            assertEquals(expected, index)
        }
    }

    @Test fun openPrefixCannotCaptureAnExactOptionInEitherOrder() {
        val collision = listOf(rules[0], C.Option(listOf(1, 2, 3)))
        for (options in listOf(collision, collision.reversed(), listOf(rules[0], rules[0]))) {
            assertEquals(C.Invalid("BIND_SEQUENCE_SHADOWED"), bind(options))
        }
    }

    @Test fun singleSubmissionIsALegalMissWhileAuthoredSequencesKeepTheMinimum() {
        val result = bind() as C.Bound
        assertNull(result.resolve(listOf(1)))
        assertEquals(C.Invalid("SEQUENCE_TOO_SHORT"), bind(listOf(C.Option(listOf(1)))))
        assertNull(result.resolve(listOf(1, 2, 2)))
        assertNull(result.resolve(listOf(1, 2, 6)))
        assertEquals(0, result.resolve(listOf(1, 2, 5)))
    }

    @Test fun aMissingExhibitOnOnePathAndAnUnknownMessageBothFail() {
        assertEquals(C.Invalid("BIND_CASE_EXHIBITS"), bind(paths = listOf(path, path.copy(visibleOrHeld = setOf(1)))))
        assertEquals(C.Invalid("BIND_CASE_EXHIBITS"), bind(paths = emptyList()))
        assertEquals(C.Invalid("BIND_CLAIM_NOT_IN_SCRIPT"), bind(demand = "x"))
    }

    @Test fun gatherabilityMustHoldAcrossPathsAndInputsAreSnapshotted() {
        val ids = mutableListOf(5, 1)
        val options = listOf(C.Option(ids))
        assertEquals(C.Invalid("BIND_CASE_UNREACHABLE"), bind(options, listOf(path, path.copy(gatherable = setOf()))))
        val result = bind(options) as C.Bound
        ids.clear()
        assertEquals(0, result.resolve(listOf(5, 1)))
        assertTrue(result.report().all { 5 !in it.items })
    }

    @Test fun anOpenTailMayUseAnExtraItemFromTheCurrentPathOnly() {
        val result = bind(paths = listOf(path, path.copy(gatherable = setOf(6)))) as C.Bound
        val submitted = listOf(1, 2, 5)
        assertEquals(0, result.resolve(submitted, 0))
        assertNull(result.resolve(submitted, 1))
        assertNull(result.resolve(submitted, -1))
        assertNull(result.resolve(submitted))
        assertEquals(0, result.resolve(listOf(1, 2, 6), 1))
    }

    @Test fun largeTableCanBeConsumedIncrementally() {
        val items = (1..50).toList()
        val result = C.bind("m", setOf("m"), items, listOf(C.Path(items.toSet(), emptySet())),
            listOf(C.Option(items))) as C.Bound
        assertEquals(50, result.report().take(50).last().items.size)
    }
}
