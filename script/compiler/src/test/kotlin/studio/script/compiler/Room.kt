package studio.script.compiler

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import studio.kernel.Outcome
import studio.kernel.SourceRef
import studio.script.compiler.bind.Anchors
import studio.script.compiler.bind.Binder
import studio.script.compiler.bind.BindingBlock
import studio.script.compiler.bind.BindingFile
import studio.script.compiler.bind.BoundSitting
import studio.script.compiler.bind.SittingScope
import studio.script.compiler.bind.fileDeclarations
import studio.script.compiler.bind.readSitting
import studio.script.compiler.lower.LoweredEpisode
import studio.script.compiler.lower.Lowering
import studio.script.compiler.read.ManifestReader
import studio.script.compiler.read.TitleSource
import studio.script.compiler.read.TomlSource
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Target
import java.nio.file.Files
import java.nio.file.Path
import kotlin.io.path.name
import kotlin.io.path.writeText
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

/** One episode, bound and lowered like any other. Its `[[sitting]]` blocks stand in a file of their own. */
internal class Room(
    title: Path,
    number: Int = ONE,
) {
    val source: TitleSource = assertNotNull(ManifestReader.read(title).getOrNull())
    private val tree = Binder.bind(source, storyTree(source))
    private val part = tree.episodes.single { it.number == number }
    private val folder = title.resolve("seasons/${tree.season.id}")
    val episode: LoweredEpisode = assertNotNull(Lowering.lower(source, tree, part).getOrNull(), "${tree.problems}")
    val scope: SittingScope =
        SittingScope(
            Anchors(tree, part, source.fileDeclarations().getOrNull()),
            assertNotNull(BindingFile.read(folder.resolve("e$number.bind.toml")).getOrNull()),
            source.cast,
            episode,
        )
    val blocks: List<BindingBlock> = sittingBlocks(folder.resolve("e$number.sitting.toml"))

    init {
        assertEquals(emptyList(), tree.problems.map { it.message })
    }

    fun read(block: BindingBlock = blocks.single()): Outcome<BoundSitting> = scope.readSitting(block)

    /** The same episode, with [target] as what the first answer of the first question takes. */
    fun taking(target: Target): SittingScope {
        val pack = episode.pack
        val table = pack.interactions.first()
        val first = with(table.options.first()) { OptionDef(label, say, result, pins, listOf(target), flags) }
        val options = table.options.drop(ONE) + first
        val asked = with(table) { InteractionDef(present, tool, resolve, prompt, anchor, options, closesAt) }
        val questions = listOf(asked) + pack.interactions.drop(ONE)
        val changed = with(pack) { EpisodePack(header, ops, questions, pages, pins, places, assets, direction) }
        return SittingScope(scope.anchors, scope.file, scope.cast, episode.copy(pack = changed))
    }

    companion object {
        private const val ONE = 1
        private val TITLE =
            """
            id = "room"
            name = "Room"
            version = 1
            engineApi = 1
            locale = "en"
            [[seasons]]
            id = "s1"
            name = "One"
            episodes = [{ id = "e1", number = 1, file = "e1.story", name = "One" }]
            [[apps]]
            id = "chat"
            kind = "chat"
            label = "Chats"
            """.trimIndent()
        private val CAST =
            """
            [[contacts]]
            id = "ash"
            name = "Ash"
            kind = "ME"
            [[contacts]]
            id = "nell"
            name = "Nell"
            aliases = ["Miss N"]
            [[contacts]]
            id = "kit"
            name = "Kit"
            [[contacts]]
            id = "caller"
            name = "+44 001"
            kind = "UNKNOWN_NUMBER"
            [[threads]]
            id = "nell"
            written = "Nell"
            title = "Nell"
            kind = "CHAT"
            host = "chat"
            members = ["ash", "nell"]
            [[threads]]
            id = "caller-line"
            written = "+44 001"
            title = "+44 001"
            kind = "CHAT"
            host = "chat"
            members = ["ash", "caller"]
            [[threads]]
            id = "hidden"
            written = "Number withheld"
            title = "Number withheld"
            kind = "UNKNOWN_NUMBER"
            host = "chat"
            members = ["ash", "kit"]
            """.trimIndent()

        fun of(
            folder: Path,
            story: String,
            sitting: String,
            binding: String = "",
        ): Room {
            val season = Files.createDirectories(folder.resolve("seasons/s1"))
            folder.resolve("title.toml").writeText(TITLE)
            folder.resolve("cast.toml").writeText(CAST)
            season.resolve("e1.story").writeText(story.trimIndent() + "\n")
            season.resolve("e1.bind.toml").writeText(binding.trimIndent())
            season.resolve("e1.sitting.toml").writeText(sitting.trimIndent())
            return Room(folder)
        }

        /** Until the binding reader knows the table, its blocks are taken straight from the parsed file. */
        fun sittingBlocks(path: Path): List<BindingBlock> {
            val source = assertNotNull(TomlSource.read(path).getOrNull(), path.name)
            return (source.data["sitting"] as? JsonArray).orEmpty().filterIsInstance<JsonObject>().mapIndexed {
                i,
                row,
                ->
                BindingBlock(row, SourceRef(path.name, source.line("sitting[$i]")))
            }
        }
    }
}
