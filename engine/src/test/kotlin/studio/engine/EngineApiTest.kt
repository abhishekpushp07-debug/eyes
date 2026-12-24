package studio.engine

import studio.testkit.Fixtures
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

private const val MAX_PUBLIC_TYPES = 90

internal class EngineApiTest {
    @Test
    fun schedulingAndExecutionTypesStayInternal() {
        val dump = Fixtures.read("engine/api/engine.api")
        val symbols =
            Regex("""(?m)^public [^\n]*?class studio/engine/([^ ]+) """)
                .findAll(dump)
                .map { it.groupValues.last() }
                .toSet()
        val hidden =
            setOf(
                "director/ClockSleeper",
                "session/PackCache",
                "vm/ResolveActKt",
                "world/CarryKt",
                "world/OutcomeFrame",
                "world/PageResult",
                "world/PinUse",
                "world/ProofAnchor",
            )
        assertEquals(emptySet(), symbols.intersect(hidden))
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
        val decision =
            Fixtures
                .read("docs/decisions/ADR-0006-engine-api-v1.md")
                .lineSequence()
                .filter { it.startsWith("- `studio.engine.") }
                .map { it.substringAfter('`').substringBefore('`') }
                .toList()
        assertEquals(classes.sorted(), decision.sorted())
        assertTrue("Lstudio/script/model/ir/ChoiceResult;" !in dump)
        val mutable = Regex("""\)Ljava/util/(List|Map|Set|Collection|ArrayList|HashSet|HashMap);""")
        assertTrue(dump.lineSequence().none(mutable::containsMatchIn))
    }

    @Test
    fun publicSourceTypesFitTheBudget() {
        val dump = Fixtures.read("engine/api/engine.api")
        val topLevel =
            Regex("""(?m)^public [^\n]*?class (studio/engine/[^ $]+) """)
                .findAll(dump)
                .map { it.groupValues.last().replace('/', '.') }
                .toSet()
        val aliases = mutableSetOf<String>()
        val facades = mutableSetOf<String>()
        val source = Fixtures.repoRoot().resolve("engine/src/main/kotlin").toFile()
        source.walkTopDown().filter { it.extension == "kt" }.forEach { file ->
            val code = file.readText()
            val namespace =
                code
                    .lineSequence()
                    .first { it.startsWith("package ") }
                    .removePrefix("package ")
                    .trim()
            val facade = "${file.nameWithoutExtension}Kt"
            if (!Regex("""(?m)^public .*\b$facade\b""").containsMatchIn(code)) facades += "$namespace.$facade"
            Regex("""(?m)^public\s+typealias\s+(\w+)""").findAll(code).forEach {
                aliases += "$namespace.${it.groupValues.last()}"
            }
        }
        val charged = (topLevel - facades) + aliases
        assertTrue(charged.isNotEmpty())
        assertTrue(charged.size <= MAX_PUBLIC_TYPES, "Public engine types: ${charged.size} > $MAX_PUBLIC_TYPES")
    }
}
