package studio.sim

import studio.engine.vm.Vm
import studio.engine.world.Carry
import studio.engine.world.World
import studio.kernel.Outcome
import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.Rng
import studio.kernel.Severity
import studio.script.compiler.bind.PointedAt
import studio.script.compiler.emit.AssetFile
import studio.script.compiler.emit.DraftTitle
import studio.script.compiler.emit.Emitter
import studio.script.compiler.lower.LoweredEpisode
import studio.script.compiler.read.ManifestReader
import studio.script.compiler.read.ManifestRules
import studio.script.compiler.read.TitleSource
import studio.script.model.pack.TitlePack
import java.nio.file.Files
import java.nio.file.Path

/** An episode on the writer's desk, compiled from the folder of its title as that stands now. */
public class DeskBook private constructor(
    private val source: TitleSource,
    draft: DraftTitle,
    private val place: Int,
    /** Begun as the earlier episodes leave it to somebody who gives the right answer wherever he has it in hand. */
    public val run: DeskRun,
    /** An earlier episode that comes to no end that way. Then this one begins as if he had always had everything. */
    public val stuck: Int?,
) {
    private val episode = run.header.episode
    private val season = run.header.season.value
    public val media: List<AssetFile> = draft.assets.files

    public val folder: Path get() = source.titleDir

    /** The file that says what each answer of the episode points at. It need not exist yet. */
    public val binding: Path = folder.resolve("seasons/$season/e$episode.bind.toml")

    /** Finds the words for that file. */
    public val hand: PointedAt = PointedAt(source, draft.tree(season), episode)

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
            val earlier = season.episodes.takeWhile { it.pack.header.episode != number }
            val lines = season.episodes[earlier.size].sources
            check(lines.refs.size == pack.ops.size) { "The steps of episode $number have lost their lines" }
            val script = Files.readAllLines(source.titleDir.resolve(lines.refs.first().file))
            val walked = inputs.title.eve(earlier)
            val eve = if (walked.stuck == null) walked else inputs.title.eve(earlier, holds = false)
            if (eve.stuck != null) return null
            val run = DeskRun(inputs.title, LoweredEpisode(pack, lines), eve.carry, script, eve.last?.hand)
            return DeskBook(source, draft, place, run, walked.stuck)
        }

        private fun DraftTitle.tree(season: String) = seasons.map { it.tree }.single { it.season.id.value == season }

        internal fun missing(words: String): Outcome.Err =
            Outcome.Err(listOf(Problem(ProblemCode.PACK_INVARIANT, Severity.ERROR, words)))
    }
}

/** How an evening begins: what the ones before it left. [stuck] is the one of them that came to no end. */
private class Eve(
    val carry: Carry = Carry(),
    val last: Evening? = null,
    val stuck: Int? = null,
)

/** Plays the evenings [before], right at once wherever he [holds] what the answer points at, or everywhere without that. */
private fun TitlePack.eve(
    before: List<LoweredEpisode>,
    holds: Boolean = true,
): Eve =
    before.fold(Eve()) { eve, episode ->
        if (eve.stuck != null) return eve
        val start = World.start(this, episode.pack, eve.carry)
        val evening = Evening(episode, Vm.hand(this, episode.pack, start, eve.last?.hand), eve.last)
        val robot =
            if (holds) VmRun(episode.pack, evening = evening) else VmRun(episode.pack, observe = evening::observe)
        val end = robot.play(start, FirstRight(), Rng(SEED)).world.result
        Eve(
            end?.carry ?: eve.carry,
            evening,
            episode.pack.header.episode
                .takeIf { end == null },
        )
    }

private const val SEED = 1L
