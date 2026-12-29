package studio.script.compiler

import java.nio.file.Path
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test
import studio.kernel.SourceRef
import studio.script.compiler.bind.*
import studio.script.compiler.bind.WhileViewingBinding as V
import studio.script.compiler.read.TomlSource
import studio.script.model.ir.ViewKey
import studio.script.model.ir.ViewKind

internal class ViewingStageTest {
    private val path = Path.of("paper.toml")
    private val order = DeliveryOrder.build(0, listOf(listOf(1, 2), listOf(3), listOf(3), emptyList()))!!
    private val site = V.Site(false, false, false, false)
    private val pin = ViewKey(ViewKind.PIN, "a")
    private val at = mapOf("at" to JsonPrimitive("anchor"))
    private val stage = at + ("whileViewing" to JsonPrimitive("pin(a)"))

    private fun read(vararg rows: Map<String, JsonElement>, grants: Set<Int> = setOf(1, 2), flags: V.Site = site) =
        run {
            val root = JsonObject(mapOf("stage" to JsonArray(rows.map { JsonObject(it) })))
            TomlSource.input = TomlSource(root, rows.indices.associate { "stage[$it]" to 11 + 7 * it })
            readViewingStages(path, order, mapOf(3 to flags), mapOf(pin to grants)) {
                if (it == "anchor" || it == "alias") 3 else null
            }
        }

    @Test fun ordinaryStagesAndDefaultsStaySeparate() {
        val bound = read(at, stage).getOrNull()!!
        assertEquals(listOf("pc=3 whileViewing=pin(a) fallback=20s"), bound.coverage())
        assertEquals(2, bound.cues.getValue(3).settle)
        assertTrue(BindingFile.read(path).problemsOrEmpty().isNotEmpty())
        assertTrue(BindingFile.readWithLists(path).problemsOrEmpty().isNotEmpty())
    }

    @Test fun explicitWholeSecondsAndNoCoercion() {
        val row = stage + ("settle" to JsonPrimitive("5", false)) + ("fallback" to JsonPrimitive("8", false))
        val cue = read(row).getOrNull()!!.cues.getValue(3)
        assertEquals(5, cue.settle)
        assertEquals(8, cue.fallback)
        for (bad in listOf(JsonPrimitive("2"), JsonPrimitive("2.0", false), JsonArray(emptyList()))) {
            assertEquals("BIND_VIEWING_SETTLE_RANGE",
                read(stage + ("settle" to bad)).problemsOrEmpty().single().message)
        }
    }

    @Test fun positionedFallbackAndReachability() {
        val bad = stage + ("fallback" to JsonPrimitive("120", false))
        val problem = read(at, bad).problemsOrEmpty().single()
        assertEquals(SourceRef("paper.toml", 18), problem.ref)
        assertEquals("BIND_VIEWING_FALLBACK_RANGE", problem.message)
        for (grants in listOf(setOf(1), setOf(3))) {
            val p = read(at, stage, grants = grants).problemsOrEmpty().single()
            assertEquals(18, p.ref?.line)
            assertEquals("BIND_VIEWING_UNREACHABLE", p.message)
        }
    }

    @Test fun aliasReportsSecondBlock() {
        val p = read(stage, stage + ("at" to JsonPrimitive("alias"))).problemsOrEmpty().single()
        assertEquals("BIND_VIEWING_DUPLICATE", p.message)
        assertEquals(18, p.ref?.line)
    }

    @Test fun timingNeedsTargetAndKnownAnchor() {
        assertEquals("BIND_VIEWING_TARGET",
            read(at + ("settle" to JsonPrimitive("2", false))).problemsOrEmpty().single().message)
        assertEquals("BIND_VIEWING_SITE",
            read(stage + ("at" to JsonPrimitive("other"))).problemsOrEmpty().single().message)
        assertTrue(read(stage + ("typo" to JsonPrimitive("other"))).problemsOrEmpty().isNotEmpty())
    }

    @Test fun unsafeSiteHasNoPartialCoverage() {
        assertEquals("BIND_VIEWING_TIMED",
            read(stage, flags = site.copy(realTime = true)).problemsOrEmpty().single().message)
        assertEquals("BIND_VIEWING_OUTCOME",
            read(stage, flags = site.copy(outcome = true)).problemsOrEmpty().single().message)
    }
}
