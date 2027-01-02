package studio.script.compiler

import org.junit.Rule
import org.junit.rules.TemporaryFolder
import studio.kernel.*
import studio.script.compiler.ast.*
import studio.script.compiler.bind.*
import studio.script.compiler.lower.Lowering
import studio.script.compiler.parse.OptionKind
import studio.script.compiler.parse.OptionResult
import studio.script.compiler.read.TitleSource
import studio.script.compiler.read.TitleWalker
import studio.script.compiler.resolve.*
import studio.script.model.*
import studio.script.model.ir.Op
import studio.script.model.ir.Target
import studio.script.model.pack.PackCodec
import java.nio.file.Files
import kotlin.test.*

class SceneToolsTest {
    @get:Rule val temp = TemporaryFolder()
    private val rows = listOf("north", "south", "east")
    private val entry = EpisodeRef(EpisodeId("sample"), 1, "sample.story")
    private val season = SeasonDef(SeasonId("sample"), "Test", listOf(entry))
    private val manifest = TitleManifest(TitleId("sample"), "Test", 1, 1, seasons = listOf(season))
    private val cast = Cast(listOf(Contact(ContactId("self"), "Self", kind = ContactKind.ME)))
    private val place = PlaceDef(PlaceId("room"), "Room", AssetId("wall"))

    private fun ref(line: Int) = SourceRef(entry.file, line)
    private fun question(name: String, line: Int) = Item.Choice(name, rows.mapIndexed { i, label ->
        Option(OptionKind.OK, emptyList(), OptionResult.RIGHT, label, "", emptyList(), ref(line + i + 1))
    }, ref(line))

    private fun verify(first: Int, mode: String, stale: Boolean = false): Outcome<List<SceneBinding.Run>> {
        val root = temp.newFolder().toPath()
        val path = root.resolve("e1.bind.toml")
        Files.writeString(path, """
            [[choice]]
            at='First'
            route='scene'
            present='card'
            [[choice]]
            at='Second'
            route='scene'
            present='tool'
            tool='focus'
        """.trimIndent())
        val source = TitleSource(root, manifest, cast, emptyMap(), TitleWalker.files(root))
        val items = listOf(Item.Event("Start", ref(1)), question("First", 2), Item.Event("Next", ref(6)),
            question("Second", 7), Item.Notif("End", ref(11)))
        val ast = EpisodeAst(1, "Test", StoryDate(2026, 1, 1), "", items)
        val all = listOf(ast)
        val resolved = ResolveEpisodes.resolve(all, manifest, cast)
        val tables = SeasonRegistries(PinRegistry.build(all, resolved.contexts), FlagRegistry.build(all, emptyList()))
        val tree = SeasonTree(season, listOf(SeasonEpisode(entry, ast, emptyList())), resolved, tables, emptyList())
        val bound = Binder.apply(tree, mapOf(1 to BindingFile.read(path).valueOrFail()))
        check(bound.problems.isEmpty()) { bound.problems }
        val episode = bound.episodes.single()
        val lowered = Lowering.lower(source, bound, episode).valueOrFail()
        val decoded = PackCodec.V1.decode(PackCodec.V1.encode(lowered.pack)).valueOrFail()
        val asks = decoded.ops.filterIsInstance<Op.Ask>()
        assertEquals(listOf(0, 1), asks.map { it.interaction })
        assertEquals(listOf(null, "focus"), decoded.interactions.map { it.tool })
        val scene = SceneBinding(first, first + 1, place.id, null, mode, "free", "none", ref(1))
        val pack = if (stale) {
            Files.writeString(path, Files.readString(path).replace("focus", "compare"))
            val changed = Binder.apply(tree, mapOf(1 to BindingFile.read(path).valueOrFail()))
            check(changed.problems.isEmpty()) { changed.problems }
            val other = Lowering.lower(source, changed, changed.episodes.single()).valueOrFail()
            PackCodec.V1.decode(PackCodec.V1.encode(other.pack)).valueOrFail()
        } else decoded
        return listOf(scene).bindVerified(source, bound, episode, pack, mapOf(place.id to place), emptyMap()) { null }
    }

    private fun <T> Outcome<T>.valueOrFail(): T = getOrNull() ?: error(problemsOrEmpty())

    @Test fun ordinaryCardAtToolOperandRemainsLegal() {
        assertEquals(0..1, verify(0, "away").valueOrFail().single().span)
    }

    @Test fun actualToolAtItemThreeIsBlocked() {
        val expected = Problem(ProblemCode.BIND_INVALID, Severity.ERROR, "BIND_SCENE_AWAY_TOOL", ref(7))
        assertEquals(listOf(expected), verify(2, "away").problemsOrEmpty())
    }

    @Test fun inHandRetainsTheTool() {
        assertEquals(setOf(3), verify(2, "in-hand").valueOrFail().single().choices.keys)
    }

    @Test fun changedPackIsNotEvidenceForThisEpisode() {
        val expected = Problem(ProblemCode.BIND_INVALID, Severity.ERROR, "BIND_SCENE_TOOL_MAP", ref(1))
        assertEquals(listOf(expected), verify(0, "away", stale = true).problemsOrEmpty())
    }
}
