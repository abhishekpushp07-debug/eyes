package studio.script.compiler.bind

import java.nio.file.Path
import kotlinx.serialization.json.*
import org.junit.Assert.assertEquals
import org.junit.Test
import studio.kernel.*
import studio.script.compiler.ast.Item
import studio.script.compiler.lower.*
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
    private val items = listOf(
        Item.Message("11:00", "a", "ab", false, first),
        Item.Message("day", "b", "ab", false, at),
        Item.Event("ev", other),
    )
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
        val duplicate = items + Item.Message("day", "b", "ac", false, at)
        assertEquals("BIND_VIEWING_SITE", bind("""message(b,"a")""", duplicate).problemsOrEmpty().single().message)
    }

    @Test fun invalidClockMustNotSelectADatedMessage() {
        for (anchor in listOf("""message(b,99:99,"ab")""", """message(b,11:00,"ab")""", """message(b,"")""")) {
            val problem = bind(anchor).problemsOrEmpty().single()
            assertEquals("BIND_VIEWING_SITE", problem.message)
            assertEquals(SourceRef("paper.toml", 8), problem.ref)
        }
        val timed = items.dropLast(2) + Item.Message("11:00", "b", "ab", false, at)
        assertEquals(setOf(3), bind("""message(b,11:00,"ab")""", timed).getOrNull()!!.cues.keys)
    }

    @Test fun eventRequiresCompleteSyntaxAndMatchingInstruction() {
        val event = listOf(Item.Event("ev", at))
        val sys = ops.dropLast(1) + Op.Sys(SysEvent("card"))
        assertEquals(setOf(3), bind("""event("ev")""", event, program = sys).getOrNull()!!.cues.keys)
        assertEquals("BIND_VIEWING_SITE", bind("""event("ev""", event, program = sys).problemsOrEmpty().single().message)
        assertEquals("BIND_VIEWING_SITE", bind("""event("ev")""", event).problemsOrEmpty().single().message)
        assertEquals("BIND_VIEWING_SITE", bind("""message(b,"ab")""", program = sys).problemsOrEmpty().single().message)
    }

    @Test fun bindTheDirectedMessageAndNeverItsSuppressedNeighbourOrSplitCaption() {
        val hidden = at.copy(column = 7)
        val archive = Item.Message("day", "b", "ab", false, hidden)
        val live = Item.Message("day", "b", "ab", false, at)
        val tree = SeasonTree(Resolved(contexts + (hidden to Context.InThread(ThreadId("history")))))
        fun read(thread: String, split: Boolean = false, prior: Boolean = true): Outcome<WhileViewingBinding.Bound> {
            val stage = JsonObject(mapOf(
                "at" to JsonPrimitive("""message($thread,"ab")"""),
                "whileViewing" to JsonPrimitive("pin(a)"),
                "lockKeeps" to JsonPrimitive("true", false),
            ))
            TomlSource.input = TomlSource(JsonObject(mapOf("stage" to JsonArray(listOf(stage)))), mapOf("stage[0]" to 8))
            val entry = Entry(BindingBlock(stage, SourceRef("paper.toml", 8)))
            val overrides = Overrides(mapOf((if (thread == "b") at else hidden) to entry))
            val target = if (split) live.copy(text = "ab [forwarded: copy]") else live
            val anchors = Anchors(tree, SeasonEpisode(Ast(listOf(archive, target))))
            val media = MediaTags.extract(target).value
            // An archive message is present in Anchors but has neither an op nor a source-map entry.
            val emitted = lowerMessage(target, ContactId("b"), media, null)
            val mapping = refs.take(3) + emitted.map { at }
            val timeline = PackTimeline(ops.take(3) + emitted, emptyList(), emptyList())
                .direct(overrides, mapping, ContactId("a"))
            assertEquals(if (split) 5 else 4, timeline.ops.size)
            assertEquals(thread == "b", (timeline.ops[3] as Op.Say).meta.lockKeeps)
            assertEquals(false, "stage.2" in timeline.direction)
            val episode = LoweredEpisode(EpisodePack(timeline.ops), OpSourceMap(mapping))
            return episode.readViewingStages(
                Path.of("paper.toml"), anchors, mapOf(3 to WhileViewingBinding.Site(false, false, false, false)),
                if (prior) setOf(first, at) else setOf(at), setOf(1), emptyMap(),
            )
        }
        assertEquals(listOf("pc=3 whileViewing=pin(a) fallback=20s"), read("b").getOrNull()?.coverage())
        assertEquals("BIND_VIEWING_FIRST", read("b", prior = false).problemsOrEmpty().single().message)
        for (result in listOf(read("history"), read("b", split = true))) {
            val error = result.problemsOrEmpty().single()
            assertEquals("BIND_VIEWING_SITE", error.message)
            assertEquals(SourceRef("paper.toml", 8), error.ref)
        }
    }

    @Test fun aSkippedArmCannotBorrowExposureFromASplitOrDelayedOpening() {
        val stage = JsonObject(mapOf(
            "at" to JsonPrimitive("""message(b,"ab")"""),
            "whileViewing" to JsonPrimitive("pin(a)"),
        ))
        TomlSource.input = TomlSource(JsonObject(mapOf("stage" to JsonArray(listOf(stage)))), mapOf("stage[0]" to 8))
        val anchors = Anchors(SeasonTree(Resolved(contexts)), SeasonEpisode(Ast(items)))
        val arm = first.copy(line = 5)
        val branch = Branches().apply {
            open(2)
            close(4)
        }
        val jump = Op.JumpUnless(FlagExpr.parse("OK").getOrNull()!!, 2)
        val enter = ops[2]
        fun read(opening: Op, before: Op): Outcome<WhileViewingBinding.Bound> {
            val program = branch.resolve(listOf(opening, before, jump, say, ops[1], enter, say))
            val mapping = listOf(first, first, other, arm, other, at, at)
            val episode = LoweredEpisode(EpisodePack(program), OpSourceMap(mapping))
            return episode.readViewingStages(
                Path.of("paper.toml"), anchors, mapOf(6 to WhileViewingBinding.Site(false, false, false, false)),
                setOf(first, arm, at), setOf(4), emptyMap(),
            )
        }
        assertEquals(setOf(6), read(enter, say).getOrNull()?.cues?.keys)
        for (result in listOf(read(say, say), read(enter, say.copy(meta = SayMeta(delayedStoryMinutes = 2))))) {
            val error = result.problemsOrEmpty().single()
            assertEquals("BIND_VIEWING_FIRST", error.message)
            assertEquals(SourceRef("paper.toml", 8), error.ref)
        }
    }
}
