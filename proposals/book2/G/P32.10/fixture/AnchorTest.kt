package studio.script.compiler.bind

import java.nio.file.Path
import kotlinx.serialization.json.*
import org.junit.Assert.assertEquals
import org.junit.Test
import studio.kernel.*
import studio.script.compiler.ast.Item
import studio.script.compiler.read.TomlSource
import studio.script.compiler.resolve.*
import studio.script.model.ir.*

internal class FileDeclarations

internal class AnchorTest {
    private val first = SourceRef("input", 4, 1)
    private val at = SourceRef("input", 4, 8)
    private val other = SourceRef("other", 4, 8)
    private val say = Op.Say(ContactId("a"), Body.Text("ab"))
    private val ops = listOf(say, Op.Grant(PinId("a")), Op.Enter(OpContext.InThread(ThreadId("b"))), say)
    private val refs = listOf(first, other, at, at)
    private val items = listOf(Item.Message(first, "11:00", "ab"), Item.Message(at, null, "ab"), Item.Event(other, "ev"))
    private val contexts = mapOf(first to Context.InThread(ThreadId("a")), at to Context.InThread(ThreadId("b")))

    private fun bind(
        anchor: String,
        authored: List<Item> = items,
        mapping: List<SourceRef> = refs,
        program: List<Op> = ops,
    ): Outcome<WhileViewingBinding.Bound> {
        val stage = JsonObject(mapOf("at" to JsonPrimitive(anchor), "whileViewing" to JsonPrimitive("pin(a)")))
        TomlSource.input = TomlSource(JsonObject(mapOf("stage" to JsonArray(listOf(stage)))), mapOf("stage[0]" to 8))
        val anchors = Anchors(SeasonTree(Resolved(contexts)), SeasonEpisode(Ast(authored)))
        return readAnchoredViewingStages(
            Path.of("paper.toml"), anchors, program, mapping,
            mapOf(3 to WhileViewingBinding.Site(false, false, false, false)), setOf(0, 3), setOf(1), emptyMap(),
        )
    }

    @Test fun resolveThreadBeforeMatchingAnEmittedItem() {
        assertEquals(setOf(3), bind("""message(b,"a")""").getOrNull()!!.cues.keys)
        for (wrong in listOf(first, other, at.copy(column = null))) {
            assertEquals("BIND_VIEWING_SITE", bind("""message(b,"a")""", mapping = refs.take(3) + wrong)
                .problemsOrEmpty().single().message)
        }
        val duplicate = items + Item.Message(at, null, "ac")
        assertEquals("BIND_VIEWING_SITE", bind("""message(b,"a")""", duplicate).problemsOrEmpty().single().message)
    }

    @Test fun invalidClockMustNotSelectAnUntimedMessage() {
        for (anchor in listOf("""message(b,99:99,"ab")""", """message(b,11:00,"ab")""", """message(b,"")""")) {
            val problem = bind(anchor).problemsOrEmpty().single()
            assertEquals("BIND_VIEWING_SITE", problem.message)
            assertEquals(SourceRef("paper.toml", 8), problem.ref)
        }
        val timed = items.dropLast(2) + Item.Message(at, "11:00", "ab")
        assertEquals(setOf(3), bind("""message(b,11:00,"ab")""", timed).getOrNull()!!.cues.keys)
    }

    @Test fun eventRequiresCompleteSyntaxAndMatchingInstruction() {
        val event = listOf(Item.Event(at, "ev"))
        val sys = ops.dropLast(1) + Op.Sys(SysEvent("card"))
        assertEquals(setOf(3), bind("""event("ev")""", event, program = sys).getOrNull()!!.cues.keys)
        assertEquals("BIND_VIEWING_SITE", bind("""event("ev""", event, program = sys).problemsOrEmpty().single().message)
        assertEquals("BIND_VIEWING_SITE", bind("""event("ev")""", event).problemsOrEmpty().single().message)
        assertEquals("BIND_VIEWING_SITE", bind("""message(b,"ab")""", program = sys).problemsOrEmpty().single().message)
    }
}
