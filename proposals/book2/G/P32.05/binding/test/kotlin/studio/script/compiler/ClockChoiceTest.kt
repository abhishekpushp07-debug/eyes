package studio.script.compiler

import java.nio.file.Path
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test
import studio.kernel.StoryInstant
import studio.script.compiler.bind.BindingFile
import studio.script.compiler.bind.ClockLanesBinding as C
import studio.script.compiler.bind.clockChoice
import studio.script.compiler.read.TomlSource

internal class ClockChoiceTest {
    private val path = Path.of("paper.toml")
    private val log = JsonObject(mapOf("source" to JsonPrimitive("log(a)"), "label" to JsonPrimitive("lane.a")))
    private val message = "message(t, \"a, b\")"
    private val photo = JsonPrimitive("photo($message, \"sent\")")
    private val pair = JsonArray(listOf(log, photo))
    private val a = StoryInstant(10)
    private val b = StoryInstant(20)
    private val c = StoryInstant(30)

    private fun read(
        artifact: JsonElement = pair,
        targets: List<String> = emptyList(),
        span: String? = null,
        tool: String = "clock",
    ) = run {
        val options = targets.map {
            JsonObject(if (it.isEmpty()) emptyMap() else mapOf("targets" to JsonArray(listOf(JsonPrimitive(it)))))
        }
        val data = mutableMapOf(
            "artifact" to artifact, "tool" to JsonPrimitive(tool), "present" to JsonPrimitive("tool"),
            "option" to JsonArray(options),
        )
        if (span != null) data["span"] = JsonPrimitive(span)
        val root = JsonObject(mapOf("choice" to JsonArray(listOf(JsonObject(data)))))
        TomlSource.input = TomlSource(root, mapOf("choice[0]" to 19))
        BindingFile.readWithLanes(path)
    }

    private fun resolve(source: C.Source) = when (source) {
        C.Source(C.Kind.LOG, "a") -> listOf(C.Mark(1, a), C.Mark(3, b))
        C.Source(C.Kind.PHOTO_SENT, message) -> listOf(C.Mark(null, c))
        else -> null
    }

    private fun bind(vararg targets: String, sources: JsonElement = pair) =
        read(sources, targets.toList()).getOrNull()!!.blocks("choice").single().clockChoice(::resolve)

    @Test fun listKeepsOptionBoundariesAcrossSourcesAndDeduction() {
        val bound = bind("time(0:10,0:20)", "time(0:10,0:30)", "time(0:20,0:30)", "time(0.30)", "", "row(a,3)")
            .getOrNull()!!
        assertEquals("lane.a", bound.lanes.first().request.labelKey)
        assertEquals(listOf(C.Time(a, b), C.Time(a, c), C.Time(b, c), C.Time(c), C.Row(C.Source(C.Kind.LOG, "a"), 3)),
            bound.options.flatten())
        assertTrue(bound.options[4].isEmpty())
        assertFalse(bound.deduction)
        assertTrue(bind("", "").getOrNull()!!.deduction)
    }

    @Test fun missingDotAndUntimedRowReportTheChoice() {
        val problem = bind("time(0:10,0:29)").problemsOrEmpty().single()
        assertEquals("BIND_TIME_NOT_ON_AXIS", problem.message)
        assertEquals(19, problem.ref?.line)
        assertEquals("BIND_ROW_NOT_ON_AXIS", bind("row(a,2)").problemsOrEmpty().single().message)
        assertEquals("BIND_CLOCK_RANGE", bind("time(0:30,0:10)").problemsOrEmpty().single().message)
        assertEquals("BIND_CLOCK_TARGET", bind("time(0:10,0:20,0:30)").problemsOrEmpty().single().message)
    }

    @Test fun limitBeforeDecodingAndUnknownLabelFieldRejected() {
        val bad = JsonObject(mapOf("source" to photo, "lable" to JsonPrimitive("key")))
        val five = JsonArray(List(5) { bad })
        assertEquals("BIND_CLOCK_TOO_MANY_LANES", bind(sources = five).problemsOrEmpty().single().message)
        assertEquals("BIND_CLOCK_SOURCE", bind(sources = JsonArray(listOf(bad))).problemsOrEmpty().single().message)
        assertTrue(read(span = "day").problemsOrEmpty().isNotEmpty())
        assertTrue(read(tool = "other").problemsOrEmpty().isNotEmpty())
    }

    @Test fun scalarDelegatesAndOldReaderCannotDropTheList() {
        val legacy = bind(sources = JsonPrimitive("info(t)"))
        assertTrue(legacy.problemsOrEmpty().isEmpty())
        assertNull(legacy.getOrNull())
        assertTrue(BindingFile.read(path).problemsOrEmpty().isEmpty())
        read()
        assertTrue(BindingFile.read(path).problemsOrEmpty().isNotEmpty())
    }

    @Test fun sameMinuteOnDifferentDaysCannotSelectAnArbitraryDot() {
        val sources = JsonArray(listOf(JsonPrimitive("pin(a)"), JsonPrimitive("doc(b)")))
        fun attempt(span: String?, target: String) =
            read(sources, listOf(target), span).getOrNull()!!.blocks("choice").single().clockChoice {
                if (it.kind == C.Kind.PIN) listOf(C.Mark(null, a)) else listOf(C.Mark(1, a + 1440L))
            }
        assertEquals("BIND_CLOCK_SPAN", attempt(null, "time(0:10)").problemsOrEmpty().single().message)
        assertEquals("BIND_TIME_NOT_ON_AXIS", attempt("days", "time(0:10)").problemsOrEmpty().single().message)
        assertNotNull(attempt("days", "row(b,1)").getOrNull())
    }

    @Test fun sentAndTakenAndMessageUseDistinctCatalogueKeys() {
        val taken = JsonPrimitive("photo($message, \"taken\")")
        val sources = JsonArray(listOf(photo, taken, JsonPrimitive(message)))
        val block = read(sources).getOrNull()!!.blocks("choice").single()
        val keys = mutableListOf<C.Source>()
        assertNotNull(block.clockChoice {
            keys.add(it)
            listOf(C.Mark(null, a))
        }.getOrNull())
        assertEquals(listOf(C.Kind.PHOTO_SENT, C.Kind.PHOTO_TAKEN, C.Kind.MESSAGE), keys.map { it.kind })
        assertTrue(keys.all { it.id == message })
        assertEquals("BIND_CLOCK_NO_TIME", block.clockChoice(::resolve).problemsOrEmpty().single().message)
    }
}
