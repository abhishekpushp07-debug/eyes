package studio.script.compiler

import studio.kernel.Problem
import studio.script.compiler.bind.Anchors
import studio.script.compiler.bind.BindingFile
import studio.script.compiler.bind.fileDeclarations
import studio.script.compiler.check.SeasonInput
import studio.script.compiler.check.SittingCheck
import studio.script.compiler.emit.Emitter
import studio.script.compiler.lower.LoweredEpisode
import studio.script.compiler.read.ManifestReader
import studio.script.compiler.read.TitleSource
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Target
import studio.script.model.story.Sitting
import studio.script.model.story.Sittings
import java.nio.file.Files
import java.nio.file.Path
import kotlin.io.path.writeText
import kotlin.test.assertNotNull

/** One episode of a small title, compiled like any other. */
internal class Room(
    title: Path,
    number: Int = ONE,
) {
    private val source: TitleSource = assertNotNull(ManifestReader.read(title).getOrNull())
    private val season = checkSeason(source, source.manifest.seasons.single())
    val problems: List<Problem> = season.problems
    val episode: LoweredEpisode? = season.episodes.find { it.pack.header.episode == number }
    val pack: EpisodePack get() = assertNotNull(episode, "$problems").pack
    val sittings: Map<String, Sitting> get() = Sittings.TABLE.of(pack).orEmpty()
    val cast = source.cast
    private val script = season.tree.episodes.single { it.number == number }
    val anchors = Anchors(season.tree, script, source.fileDeclarations().getOrNull())
    val file: BindingFile = script.bindings.overrides.file ?: BindingFile.none

    /** What a release makes of these evenings. */
    val released: List<Problem>
        get() =
            Emitter
                .prepare(source, CompileOptions(release = true))
                .compilation.problems

    /** The place of the instruction that plays the first line with these words. */
    fun pc(words: String): Int {
        val lines = script.ast?.items.orEmpty()
        val line = lines.first { words in it.toString() }.ref
        return pack.ops.indices.first { pack.ops[it] !is Op.Enter && episode?.sources?.refs?.get(it) == line }
    }

    /** What the sittings are told when the first answer of the first question takes [target]. */
    fun taking(target: Target): List<Problem> {
        val table = pack.interactions.first()
        val first = with(table.options.first()) { OptionDef(label, say, result, pins, listOf(target), flags) }
        val options = table.options.drop(ONE) + first
        val asked = with(table) { InteractionDef(present, tool, resolve, prompt, anchor, options, closesAt) }
        val questions = listOf(asked) + pack.interactions.drop(ONE)
        val changed = with(pack) { EpisodePack(header, ops, questions, pages, pins, places, assets, direction) }
        val episodes = listOfNotNull(episode?.copy(pack = changed))
        return SittingCheck.check(SeasonInput(source, season.tree, episodes))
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
            episodes = [EPISODES]
            [[apps]]
            id = "chat"
            kind = "chat"
            label = "Chats"
            [[apps]]
            id = "notes"
            kind = "ledger"
            label = "Notes"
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
            id = "kit"
            written = "Kit"
            title = "Kit"
            kind = "CHAT"
            host = "chat"
            members = ["ash", "kit"]
            [[threads]]
            id = "old"
            written = "Old chat"
            title = "Old chat"
            kind = "ARCHIVE"
            host = "chat"
            members = ["nell", "kit"]
            [[threads]]
            id = "hidden"
            written = "Number withheld"
            title = "Number withheld"
            kind = "UNKNOWN_NUMBER"
            host = "chat"
            members = ["ash", "kit"]
            """.trimIndent()

        /** One episode, or the last of several. */
        fun of(
            folder: Path,
            story: String,
            binding: String,
            vararg later: Pair<String, String>,
        ): Room {
            val season = Files.createDirectories(folder.resolve("seasons/s1"))
            val episodes = listOf(story to binding) + later
            val rows =
                episodes.withIndex().joinToString { (index, episode) ->
                    val number = index + ONE
                    season.resolve("e$number.story").writeText(episode.first.trimIndent() + "\n")
                    season.resolve("e$number.bind.toml").writeText(episode.second.trimIndent())
                    """{ id = "e$number", number = $number, file = "e$number.story", name = "One" }"""
                }
            folder.resolve("title.toml").writeText(TITLE.replace("EPISODES", rows))
            folder.resolve("cast.toml").writeText(CAST)
            return Room(folder, episodes.size)
        }
    }
}
