package studio.sim

import studio.kernel.Outcome
import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.script.compiler.bind.PointedAt
import studio.script.compiler.emit.AssetFile
import studio.script.compiler.emit.DraftTitle
import studio.script.compiler.emit.Emitter
import studio.script.compiler.lower.LoweredEpisode
import studio.script.compiler.read.ManifestReader
import studio.script.compiler.read.ManifestRules
import studio.script.compiler.read.TitleSource
import studio.script.compiler.resolve.SeasonTree
import java.nio.file.Files
import java.nio.file.Path

/** An episode on the writer's desk, compiled from the folder of its title as that stands now. */
public class DeskBook private constructor(
    private val source: TitleSource,
    tree: SeasonTree,
    private val place: Int,
    /** Begun as the shortest right play of the earlier episodes leaves it. */
    public val run: DeskRun,
    public val media: List<AssetFile>,
) {
    private val episode = run.header.episode

    public val folder: Path get() = source.titleDir

    /** The file that says what each answer of the episode points at. It need not exist yet. */
    public val binding: Path = folder.resolve("seasons/${tree.season.id.value}/e$episode.bind.toml")

    /** Finds the words for that file. */
    public val hand: PointedAt = PointedAt(source, tree, episode)

    /** The same episode as its folder has it by now, played as far as this one was. */
    public fun again(): Outcome<DeskBook> = open(folder, place).map { it.also { book -> book.run.follow(run) } }

    public companion object {
        /** [episode] counts through all seasons of the title in [folder]. */
        public fun open(
            folder: Path,
            episode: Int,
        ): Outcome<DeskBook> =
            ManifestReader.read(folder).flatMap(ManifestRules::validate).flatMap { source ->
                Emitter.draft(source).flatMap { draft ->
                    val book = book(source, draft, episode)
                    if (book == null) missing("This title has no episode $episode that can begin") else Outcome.Ok(book)
                }
            }

        private fun book(
            source: TitleSource,
            draft: DraftTitle,
            place: Int,
        ): DeskBook? {
            val inputs = CompiledInputs.read(source.manifest.id) { draft.files[it] }.getOrNull() ?: return null
            val pack = inputs.episodes.getOrNull(place.dec()) ?: return null
            val number = pack.header.episode
            val season = draft.seasons.single { it.tree.season.id.value == pack.header.season.value }
            val lines = season.episodes.single { it.pack.header.episode == number }.sources
            check(lines.refs.size == pack.ops.size) { "The steps of episode $number have lost their lines" }
            val script = Files.readAllLines(source.titleDir.resolve(lines.refs.first().file))
            val carry = inputs.carryInto(place) ?: return null
            val run = DeskRun(inputs.title, LoweredEpisode(pack, lines), carry, script)
            return DeskBook(source, season.tree, place, run, draft.assets.files)
        }

        internal fun missing(words: String): Outcome.Err =
            Outcome.Err(listOf(Problem(ProblemCode.PACK_INVARIANT, Severity.ERROR, words)))
    }
}
