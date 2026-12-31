package studio.script.compiler.bind

import java.nio.file.Path
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test
import studio.kernel.*
import studio.script.compiler.ast.EpisodeAst
import studio.script.compiler.ast.Item
import studio.script.compiler.read.TomlSource
import studio.script.compiler.resolve.*

class GrantTest {
    private val ref = SourceRef("paper.toml", 7)
    private val pin = Item.Pin(PinId("p"), "sample", "“one” “two” “three”", SourceRef("sample", 3))
    private val event = Item.Event("start", SourceRef("sample", 2))
    private val open = Item.BranchOpen(FlagExpr(emptyList()), "flag", SourceRef("sample", 1))
    private val close = Item.BranchClose(SourceRef("sample", 4))

    private fun episode(vararg items: Item): SeasonEpisode {
        val ast = EpisodeAst(1, "sample", StoryDate(2001, 1, 1), "", items.toList())
        val branches = BranchBlocks.build(ast, FlagRegistry())
        check(branches.problems.isEmpty())
        return SeasonEpisode(1, ast, branches.blocks)
    }

    private fun read(
        ep: SeasonEpisode,
        grant: String = "manual",
        sources: List<String> = listOf("a", "b", "c"),
        scalar: String? = null,
    ): Outcome<PinBinding> {
        val source = if (scalar == null) "sources" to JsonArray(sources.map { JsonPrimitive("file($it)") })
            else "source" to JsonPrimitive(scalar)
        val row = JsonObject(mapOf("id" to JsonPrimitive("p"), "grant" to JsonPrimitive(grant), source))
        TomlSource.input = TomlSource(JsonObject(mapOf("pin" to JsonArray(listOf(row)))), mapOf("pin[0]" to 7))
        val file = requireNotNull(BindingFile.readWithPinSources(Path.of("paper.toml")).getOrNull())
        val directory = FileDeclarations(listOf("a", "b", "c").associate {
            val gate = if (it == "b") FileGate.Point(1, "event(\"start\")") else FileGate.Always
            requireNotNull(AssetId.of(it).getOrNull()) to FileEntry(gate)
        })
        return PinBinding.read(Anchors(SeasonTree(listOf(ep)), ep, directory), file.blocks("pin").single())
    }

    @Test fun manualInsideSameBranch() {
        val binding = requireNotNull(read(episode(open, event, pin, close)).getOrNull())
        assertSame(pin, binding.pin)
        assertEquals(listOf("file(a)", "file(b)", "file(c)"), binding.block.strings("sources"))
    }

    @Test fun grantOutsideBranchOrBeforeOriginRejectsMiddleFile() {
        for (ep in listOf(episode(open, event, close, pin), episode(pin, event))) {
            val problem = read(ep).problemsOrEmpty().single()
            assertEquals(ref, problem.ref)
            assertEquals(ProblemCode.BIND_PIN_SOURCE_UNREACHABLE, problem.code)
            assertTrue(problem.message.contains("file(b)"))
            assertNotNull(read(ep, "auto").getOrNull())
        }
    }

    @Test fun autoStillNeedsEveryDeclaration() {
        val problem = read(episode(pin), "auto", listOf("a", "missing", "c")).problemsOrEmpty().single()
        assertEquals(ProblemCode.BIND_FILE_TARGET_MISSING, problem.code)
        assertEquals(ref, problem.ref)
        assertTrue(problem.message.contains("file(missing)"))
    }

    @Test fun repeatedFileWinsOverPrecedenceFailure() {
        val problem = read(episode(pin), sources = listOf("b", "c", " b ")).problemsOrEmpty().single()
        assertTrue(problem.message.contains("BIND_PIN_SOURCE_TWICE"))
    }

    @Test fun scalarModesStillUseOriginalRules() {
        val ep = episode(pin, event)
        assertEquals("scene", read(ep, scalar = "scene").getOrNull()?.source)
        assertNull(read(ep, scalar = "file(b)").getOrNull())
        assertNotNull(read(ep, "auto", scalar = "file(b)").getOrNull())
    }
}
