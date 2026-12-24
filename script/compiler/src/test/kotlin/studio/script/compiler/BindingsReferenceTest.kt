package studio.script.compiler

import studio.kernel.ProblemCode
import studio.script.compiler.bind.BindingFile
import studio.testkit.Fixtures
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals

class BindingsReferenceTest {
    @Test
    fun writerGuideCoversEveryAcceptedBindingKeyAndDiagnostic() {
        val text = Fixtures.read("docs/bindings.md")
        val row = Regex("""\| `([A-Za-z.]+)` \| `([A-Za-z]+)` \|.+""")
        val guide =
            text
                .lineSequence()
                .mapNotNull { row.matchEntire(it)?.destructured }
                .groupBy({ (block, _) -> block }, { (_, key) -> key })
                .mapValues { (_, keys) -> keys.toSet() }
        assertEquals(BindingFile.keys, guide)
        for (code in ProblemCode.entries.filter { it.name.startsWith("BIND_") }) assertContains(text, "`${code.name}`")
    }
}
