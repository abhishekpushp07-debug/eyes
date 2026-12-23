package studio.script.compiler

import studio.script.compiler.sem.Present
import studio.script.compiler.sem.ResolveMode
import kotlin.test.Test
import kotlin.test.assertEquals

internal class ResolveModeTest {
    @Test
    fun matchesEveryChoiceAndTheThreeStoryCases() {
        val data = ChoiceExamples()

        fun mode(example: Example): ResolveMode = ResolveMode.infer(example.choice, example.present, data.title.meters)
        data.compare("resolve") { mode(it).name.lowercase() }
        val totals = data.choices.groupingBy(::mode).eachCount()
        val expected = mapOf(ResolveMode.COMMIT to COMMIT, ResolveMode.RETRY to RETRY, ResolveMode.PATIENCE to PATIENCE)
        assertEquals(expected, totals)
        val console = data.choices.single { it.number == FIRST && it.present == Present.Tool("compare") }
        val cross = data.choices.first { it.number == THIRD && it.present == Present.Tool("cross") }
        val last = data.choices.last { it.number == FIFTH && it.present == Present.Proof }
        assertEquals(ResolveMode.COMMIT, mode(console))
        assertEquals(ResolveMode.RETRY, mode(cross))
        assertEquals(ResolveMode.COMMIT, mode(last))
    }

    private companion object {
        const val FIRST = 1
        const val THIRD = 3
        const val FIFTH = 5
        const val COMMIT = 56
        const val RETRY = 21
        const val PATIENCE = 13
    }
}
