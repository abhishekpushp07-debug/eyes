package studio.script.compiler

import studio.script.compiler.bind.Binder
import studio.script.compiler.report.Coverage
import kotlin.test.Test
import kotlin.test.assertEquals

internal class TareekhE1BindingTest {
    @Test
    fun explicitDecisionsCoverTheWholeFirstEpisode() {
        val source = storySource()
        val bound = Binder.bind(source, storyTree(source))
        assertEquals(emptyList(), afterKnownClocks(bound.problems).map { it.code to it.ref?.line })
        val first = Coverage.measure(bound).first()
        assertEquals(FULL, first.choices)
        assertEquals(FULL, first.targets)
        assertEquals(FULL, first.pins)
        assertEquals(FULL, first.assets)
    }

    private companion object {
        const val FULL = 100
    }
}
