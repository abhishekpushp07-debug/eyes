package studio.engine

import studio.testkit.Fixtures
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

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
        val decision =
            Fixtures
                .read("docs/decisions/ADR-0006-engine-api-v1.md")
                .lineSequence()
                .filter { it.startsWith("- `studio.engine.") }
                .map { it.substringAfter('`').substringBefore('`') }
                .toList()
        assertTrue(classes.isNotEmpty())
        assertEquals(classes.sorted(), decision.sorted())
        checkPublicTypeBudget(classes)
        assertEquals(classes.sorted(), documented.sorted())
        assertTrue("Lstudio/script/model/ir/ChoiceResult;" !in dump)
        val mutable = Regex("""\)Ljava/util/(List|Map|Set|Collection|ArrayList|HashSet|HashMap);""")
        assertTrue(dump.lineSequence().none(mutable::containsMatchIn))
    }

    private fun checkPublicTypeBudget(classes: List<String>) {
        // The dump also includes nested classes, generated serializers and Kotlin file facades.
        val facades =
            setOf(
                "studio.engine.query.InteractionViewKt",
                "studio.engine.query.MediaPreviewQueryKt",
                "studio.engine.query.ReplyLineKt",
                "studio.engine.query.RevealedMessagesKt",
                "studio.engine.query.SelectorsKt",
                "studio.engine.world.ProofAnchorKt",
                "studio.engine.session.PackSourceKt",
                "studio.engine.vm.ResolveToolKt",
            )
        for (name in facades) {
            val facade = Class.forName(name, false, javaClass.classLoader)
            assertEquals(FILE_FACADE, facade.getAnnotation(Metadata::class.java)?.kind, name)
        }
        val handwritten = classes.filterNot { '$' in it || it in facades }
        assertTrue(handwritten.size <= MAX_TYPES, "Public top-level types ${handwritten.size} exceed $MAX_TYPES")
    }

    private companion object {
        const val MAX_TYPES = 120
        const val FILE_FACADE = 2
    }
}
