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

class ScenePackTest {
    @get:Rule val temp = TemporaryFolder()
    private val rows = listOf("north", "south", "east")
    private val entry = EpisodeRef(EpisodeId("sample"), 1, "sample.story")
    private val season = SeasonDef(SeasonId("sample"), "Test", listOf(entry))
    private val manifest = TitleManifest(TitleId("sample"), "Test", 1, 1, seasons = listOf(season))
    private val cast = Cast(listOf(Contact(ContactId("self"), "Self", kind = ContactKind.ME)))
    private val place = PlaceDef(PlaceId("room"), "Room", AssetId("wall"))

    private fun ref(line: Int) = SourceRef(entry.file, line)
    private val question = Item.Choice("Locate", rows.mapIndexed { i, label ->
        Option(OptionKind.OK, emptyList(), OptionResult.RIGHT, label, "", emptyList(), ref(i + 3))
    }, ref(2))
    private val items = listOf(Item.Pin(PinId("P1"), "Map", "Map", ref(1)), question, Item.Notif("End", ref(6)))

    private fun compile(order: List<Int>, names: List<String> = rows, drawn: PlaceDef = place): ByteArray {
        val root = temp.newFolder().toPath()
        val path = root.resolve("e1.bind.toml")
        Files.writeString(path, buildString {
            appendLine("[[art]]\nat='pin(P1)'\nassets=['wall']")
            rows.forEachIndexed { i, name ->
                appendLine("[[art.regions]]\nid='$name'\ncoords=[0.$i,0.1,0.08,0.2]")
            }
            appendLine("[[choice]]\nat='Locate'\nroute='scene'\npresent='card'\nresolve='commit'")
            for (i in order) {
                appendLine("[[choice.option]]\nat='${rows[i]}'\ntargets=['hotspot(wall, ${names[i]})']")
            }
        })
        val source = TitleSource(root, manifest, cast, emptyMap(), TitleWalker.files(root))
        val ast = EpisodeAst(1, "Test", StoryDate(2026, 1, 1), "", items)
        val all = listOf(ast)
        val resolved = ResolveEpisodes.resolve(all, manifest, cast)
        val tables = SeasonRegistries(PinRegistry.build(all, resolved.contexts), FlagRegistry.build(all, emptyList()))
        val tree = SeasonTree(season, listOf(SeasonEpisode(entry, ast, emptyList())), resolved, tables, emptyList())
        val file = BindingFile.read(path).valueOrFail()
        val bound = Binder.apply(tree, mapOf(1 to file))
        check(bound.problems.isEmpty()) { bound.problems }
        val episode = bound.episodes.single()
        val data = episode.bindings.overrides
        val media = data.art.values.single()
        val regions = media.assets.associate { AssetId(it) to media.regions.map { r -> r.id } }
        val scene = SceneBinding(0, 1, drawn.id, null, "in-hand", "free", "none", ref(1))
        val run = SceneBinding.bind(items, mapOf(drawn.id to drawn), listOf(scene), emptyMap()) { null }
            .valueOrFail().single()
        val mapping = SceneTargetBinding.bind(run, items, data.choices.getValue(question.ref).item, drawn, null,
            data.targets, regions, emptySet(), question.ref).valueOrFail()
        assertTrue(mapping.artOwed)
        assertEquals(names.withIndex().associate { it.value to it.index }, mapping.byRegion)
        val lowered = Lowering.lower(source, bound, episode).valueOrFail()
        val bytes = PackCodec.V1.encode(lowered.pack)
        val pack = PackCodec.V1.decode(bytes).valueOrFail()
        val pc = pack.ops.indices.single { pack.ops[it] is Op.Ask }
        assertEquals(question.ref, lowered.sources.refs[pc])
        val options = pack.interactions[(pack.ops[pc] as Op.Ask).interaction].options
        assertEquals(rows, options.map { it.label })
        assertEquals(names.map { Target.Hotspot(AssetId("wall"), it) }, options.map { it.targets.single() })
        return bytes
    }

    private fun <T> Outcome<T>.valueOrFail(): T = getOrNull() ?: error(problemsOrEmpty())

    @Test fun reversedDeclarationsKeepDecodedRows() {
        assertContentEquals(compile(listOf(0, 1, 2)), compile(listOf(2, 1, 0)))
    }
    @Test fun changedTargetsUseNewBinding() {
        compile(listOf(1, 2, 0), listOf("east", "north", "south"))
    }
    @Test fun missingRowMustNotFallBackToPick() {
        assertTrue(assertFailsWith<IllegalStateException> { compile(listOf(1, 2)) }.message!!.contains("BIND_SCENE_TARGET_COUNT"))
    }
    @Test fun wrongBackdropStopsBeforeLowering() {
        val other = PlaceDef(place.id, "Room", AssetId("other"))
        assertTrue(assertFailsWith<IllegalStateException> { compile(listOf(2, 1, 0), drawn = other) }
            .message!!.contains("BIND_SCENE_HOTSPOT_ASSET"))
    }
}
