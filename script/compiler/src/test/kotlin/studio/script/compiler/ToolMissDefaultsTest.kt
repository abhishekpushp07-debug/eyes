package studio.script.compiler

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import studio.script.compiler.lower.PackTimeline
import studio.script.compiler.lower.missDefaults
import studio.script.model.ToolMisses
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertSame

internal class ToolMissDefaultsTest {
    @Test
    fun choiceWinsOneFieldAtATimeAndUnboundPromptsStayUnchanged() {
        val bound = bindingFile("[[choice]]\nat='Look'\nmissLine='Try again'").blocks("choice").single().data
        val early = JsonObject(mapOf("missLimit" to JsonPrimitive(1)))
        val original = mapOf("choice.0" to bound, "choice.1" to early)
        val questions =
            listOf("search", "compare", "cross").map {
                InteractionDef(Presentation.TOOL, it, Resolution.COMMIT, "Look", null, emptyList())
            }
        val timeline = PackTimeline(questions.indices.map { Op.Ask(it) }, questions, emptyList(), original)
        assertSame(original, timeline.missDefaults(ToolMisses()))
        val compare = ToolMisses.Rule("Look closer", 2)
        val search = ToolMisses.Rule("Choose a message", 2)
        val result = timeline.missDefaults(ToolMisses(compare, compare, search))
        assertEquals(setOf("choice.0", "choice.1"), result.keys)
        assertEquals(JsonPrimitive("Try again"), result.getValue("choice.0")["missLine"])
        assertEquals(JsonPrimitive(2), result.getValue("choice.0")["missLimit"])
        assertEquals(JsonPrimitive("Look closer"), result.getValue("choice.1")["missLine"])
        assertEquals(JsonPrimitive(1), result.getValue("choice.1")["missLimit"])
        assertEquals(early, original.getValue("choice.1"))
    }
}
