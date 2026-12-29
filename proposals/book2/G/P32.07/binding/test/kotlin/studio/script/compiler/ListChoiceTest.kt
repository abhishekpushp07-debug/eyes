package studio.script.compiler

import java.nio.file.Path
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test
import studio.script.compiler.bind.BindingFile
import studio.script.compiler.bind.ListsBinding as L
import studio.script.compiler.bind.listChoice
import studio.script.compiler.read.TomlSource

internal class ListChoiceTest {
    private val path = Path.of("paper.toml")
    private val ab = "set(row(a,1), row(b,2))"

    private fun bind(
        vararg options: String,
        ids: List<String> = listOf("log(a)", "doc(b)", "log(c)"),
        ties: JsonPrimitive = JsonPrimitive("2", false),
        extra: String? = null,
    ) = run {
        val fields = mutableMapOf(
            "present" to JsonPrimitive("tool"), "kind" to JsonPrimitive("compare"), "form" to JsonPrimitive("lists"),
            "columns" to JsonArray(ids.map { JsonPrimitive(it) }), "ties" to ties,
            "option" to JsonArray(options.map {
                JsonObject(if (it.isEmpty()) emptyMap() else mapOf("targets" to JsonArray(listOf(JsonPrimitive(it)))))
            }),
        )
        if (extra != null) fields[extra] = JsonPrimitive("x")
        val root = JsonObject(mapOf("choice" to JsonArray(listOf(JsonObject(fields)))))
        TomlSource.input = TomlSource(root, mapOf("choice[0]" to 123))
        BindingFile.readWithLists(path).flatMap { file ->
            file.blocks("choice").single().listChoice { source -> mapOf(1 to L.Row(source, 1), 2 to L.Row(source, 2)) }
        }
    }

    @Test fun noKeywordRequiredAndColumnOrderBeatsAuthoredOrder() {
        val lists = bind(ab, "set(row(c,1),row(a,2),row(b,1))", "set(row(a,2),row(c,1))", "set(row(b,1),row(c,1))")
            .getOrNull()!!
        assertEquals(listOf(2, 3, 2, 2), lists.options.map { it?.size })
        assertEquals(lists.columns, lists.options[1]!!.map { it.source })
        assertEquals(0, lists.optionFor(lists.options.first()!!))
        assertEquals(2, lists.ties)
        assertTrue(BindingFile.read(path).problemsOrEmpty().isNotEmpty())
    }

    @Test fun distinctNoAnswerAndEmptyTie() {
        val lists = bind("", "nothing()", ab).getOrNull()!!
        assertNull(lists.options.first())
        assertEquals(1, lists.optionFor(emptySet()))
    }

    @Test fun rejectDuplicateColumnAndEquivalentSetAtChoiceLine() {
        val error = bind("set(row(a,1),row(a,2))").problemsOrEmpty().single()
        assertEquals(123, error.ref?.line)
        assertEquals("BIND_LISTS_SAME_COLUMN", error.message)
        assertEquals("BIND_TARGET_SHARED", bind(ab, "set(row(b,2),row(a,1))").problemsOrEmpty().single().message)
    }

    @Test fun refuseAmbiguousFilesUnknownRowsAndPartialExpressions() {
        assertEquals("BIND_LISTS_COLUMNS", bind(ab, ids = listOf("log(a)", "doc(a)")).problemsOrEmpty().single().message)
        for (bad in listOf("set(row(a,3),row(b,1))", "set(row(d,1),row(b,2))", "set(row(a,1),)", ab + "x",
            "set(row(a,1) row(b,2))", "nothing(1)", "set(row(a,1),row(b,9999999999999))")) {
            assertTrue(bad, bind(bad).problemsOrEmpty().isNotEmpty())
        }
    }

    @Test fun schemaChecksTiesAndPreservesOtherChoiceValidation() {
        assertTrue(bind(ab, ties = JsonPrimitive("2")).problemsOrEmpty().isNotEmpty())
        assertTrue(bind(ab, ties = JsonPrimitive("3", false)).problemsOrEmpty().isNotEmpty())
        for (key in listOf("tool", "artifact", "compare", "other")) {
            assertTrue(key, bind(ab, extra = key).problemsOrEmpty().isNotEmpty())
        }
    }

    @Test fun clockArtifactCannotBypassListsSchema() {
        val fields = mapOf(
            "present" to JsonPrimitive("tool"), "tool" to JsonPrimitive("clock"),
            "form" to JsonPrimitive("lists"), "artifact" to JsonArray(listOf(JsonPrimitive("log(a)"))),
        )
        val root = JsonObject(mapOf("choice" to JsonArray(listOf(JsonObject(fields)))))
        TomlSource.input = TomlSource(root, mapOf("choice[0]" to 123))
        assertEquals("BIND_CLOCK_PRESENTATION", BindingFile.readWithLists(path).problemsOrEmpty().single().message)
    }
}
