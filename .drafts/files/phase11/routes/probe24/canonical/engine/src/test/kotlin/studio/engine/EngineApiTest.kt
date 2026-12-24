package studio.engine

import studio.testkit.Fixtures
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

internal class EngineApiTest {
    @Test
    fun playbackAndExecutionTypesStayInternal() {
        val dump = Fixtures.read("engine/api/engine.api")
        val symbols =
            Regex("""(?m)^public [^\n]*?class studio/engine/([^ ]+) """)
                .findAll(dump)
                .map { it.groupValues.last() }
                .toSet()
        val hidden =
            setOf(
                "director/ClockSleeper",
                "director/Director",
                "director/RevealLoop",
                "session/PackCache",
                "vm/CloseReason",
                "vm/ResolveActKt",
                "world/CarryKt",
                "world/EngineFault",
                "world/OutcomeFrame",
                "world/PageResult",
                "world/PinUse",
                "world/ProofAnchor",
                "world/ThreadState",
            )
        assertEquals(emptySet(), symbols.intersect(hidden))
        val events = symbols.filter { it.startsWith("vm/Emit\$") }
        assertEquals(listOf("vm/Emit\$ItemAdded"), events)
    }

    @Test
    fun publicTypesAreDocumentedWithoutExposingGradesOrMutableResults() {
        val dump = Fixtures.read("engine/api/engine.api")
        val classes =
            Regex("""(?m)^public [^\n]*?class (studio/engine/[^ ]+) """)
                .findAll(dump)
                .map { it.groupValues.last().replace('/', '.') }
                .toList()
        val documented =
            Fixtures
                .read("docs/engine-api.md")
                .lineSequence()
                .filter { it.startsWith("| `studio.engine.") }
                .map { it.substringAfter('`').substringBefore('`') }
                .toList()
        assertTrue(classes.isNotEmpty())
        assertEquals(classes.sorted(), documented.sorted())
        assertTrue("Lstudio/script/model/ir/ChoiceResult;" !in dump)
        val mutable = Regex("""\)Ljava/util/(List|Map|Set|Collection|ArrayList|HashSet|HashMap);""")
        assertTrue(dump.lineSequence().none(mutable::containsMatchIn))
    }
}
