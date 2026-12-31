package studio.script.compiler.emit

import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.SeasonId
import studio.kernel.Severity
import studio.kernel.SourceRef
import studio.script.compiler.CheckedSeason
import studio.script.compiler.CompileOptions
import studio.script.compiler.bind.FileEntry
import studio.script.compiler.bind.PictureCuts
import studio.script.compiler.bind.StoryTables
import studio.script.compiler.bind.opensIn
import studio.script.compiler.check.ActionCheck
import studio.script.compiler.check.KnownFindings
import studio.script.compiler.read.TitleSource
import studio.script.compiler.resolve.SeasonAssembler
import studio.script.compiler.resolve.SeasonTree
import studio.script.model.ir.PackHeader

/**
 * Where the build of a round ends. What only a later episode shows is cut out of it, so no rule of a release may ask for
 * it yet. Every other release ends with the title.
 */
internal class RoundEnd(
    private val source: TitleSource,
    options: CompileOptions,
) {
    private val round = options.round
    private val release = options.release

    /** The last episode of each season in the build. */
    val last: Map<SeasonId, Int> = round.last(source.manifest)

    /** What the phone and the episodes of the build ask for. Null for the whole title. */
    private val named by lazy { if (round.season == null) null else source.names(last) }

    /** Whether somebody comes to the names of those who made it. They stand at the end of a season. */
    val names: Boolean =
        release &&
            source.manifest.seasons.any { season -> season.episodes.all { it.number <= last.getValue(season.id) } }

    fun holds(header: PackHeader): Boolean = holds(header.season, header.episode)

    fun holds(need: Need): Boolean = need.season != null && holds(need.season, need.episode)

    private fun holds(
        season: SeasonId,
        episode: Int,
    ) = episode <= last.getValue(season)

    /** Whether it is said of an episode that is cut away. The place of a problem names the file and not the season. */
    private fun SeasonTree.isLater(ref: SourceRef?): Boolean {
        val episode = EPISODE.find(ref?.file.orEmpty())?.groupValues?.last() ?: return false
        return !holds(season.id, episode.toInt())
    }

    fun through(season: CheckedSeason): Int = last.getValue(season.tree.season.id)

    /** A release passes what stood in finished chapters before it looked (decision 127). */
    fun judged(season: CheckedSeason): List<Problem> {
        if (!release) return season.problems
        val known = KnownFindings(source)
        return season.problems.flatMap { problem ->
            when {
                season.tree.isLater(problem.ref) -> listOf(problem)
                problem.code in HELD -> listOf(known.held(problem))
                else -> listOf(problem)
            }
        }
    }

    /** The places on a picture that is a new one. In an episode that is cut away they may wait. */
    fun drawnAnew(seasons: List<SeasonTree>): List<Problem> {
        val cuts = PictureCuts(source.titleDir)
        return seasons.flatMap { season ->
            val found = cuts.changed(listOf(season), release)
            found.map { if (season.isLater(it.ref)) it.copy(severity = Severity.WARNING) else it }
        }
    }

    /**
     * What keeps this release from being built. A wallpaper that a later episode sends as a photo is a need of the round,
     * but what the line of that photo lacks is not.
     */
    fun stops(
        needs: List<Need>,
        seasons: List<CheckedSeason>,
        files: List<AssetFile>,
    ): List<Problem> {
        val met =
            needs.mapNotNull { need ->
                val file = files.firstOrNull { it.kind == need.kind && it.matches(need.id) }
                when {
                    holds(need) -> need
                    if (file == null) asks(need.id) else asks(file) -> need.copy(lacks = need.lacks - Lack.ofItsLine)
                    else -> null
                }
            }
        val idle =
            seasons.map { it.tree }.flatMap { tree ->
                ActionCheck.stops(tree).filterNot { tree.isLater(it.ref) }
            }
        return met.stops(round, files) + idle
    }

    /** What a release says of the files. The faults that are [said] already are not said again. */
    fun problems(
        assets: AssetManifest,
        said: List<Problem>,
    ): List<Problem> {
        val seen = said.filter { it.code == ProblemCode.ASSET_MISSING }.map { it.message.substringAfterLast(' ') }
        val large =
            assets.files.filter { it.large && asks(it) }.map {
                val message = "A release cannot hold a large film: nothing brings it to the phone yet"
                Problem(ProblemCode.ASSET_TOO_LARGE, Severity.ERROR, message, SourceRef(it.path, FIRST_LINE))
            }
        return large +
            assets.problems.mapNotNull {
                when {
                    it.unopened() -> it.copy(severity = Severity.ERROR)
                    it.code != ProblemCode.ASSET_MISSING -> it
                    it.message.substringAfterLast(' ') in seen -> null
                    !asks(it.message.substringAfterLast(' ')) -> it
                    else -> it.copy(severity = Severity.ERROR)
                }
            }
    }

    private fun asks(name: String) = named?.contains(name) ?: true

    private fun asks(file: AssetFile) = named?.any(file::serves) ?: true

    /** Five channels and their pictures lie in every installation, whether somebody can open them or not. */
    private fun Problem.unopened() = code == ProblemCode.ASSET_UNUSED && ref?.file.orEmpty().startsWith(BENCH)

    private companion object {
        /**
         * The one list of what a draft may keep and a release may not (decisions 157 and 158): a film in a message that
         * runs too long, a question that somebody cannot answer on his road, a reader whom he could not notice, and
         * whatever the studio had to stop counting. STORY_RULE_FAILED never comes in here, a long logline has it too.
         */
        val HELD =
            setOf(
                ProblemCode.BIND_CLIP_INVALID,
                ProblemCode.STORY_ANSWER_ABSENT,
                ProblemCode.STORY_ANSWER_CHANGED,
                ProblemCode.STORY_ANSWER_UNCHECKED,
                ProblemCode.STORY_WATCH_UNFAIR,
                ProblemCode.STORY_NOT_CHECKED,
            )

        /** The script of an episode or its bindings. */
        val EPISODE = Regex("""(?:^|/)e(\d+)\.(?:story|bind\.toml)$""")
        const val BENCH = "assets/audio/bench/"
        const val FIRST_LINE = 1
    }
}

/** What the title itself and its episodes ask for, those of each season up to its [last] one. */
private fun TitleSource.names(last: Map<SeasonId, Int>): Set<String> {
    val later =
        manifest.seasons.flatMapTo(mutableSetOf()) { season ->
            season.episodes
                .filter { it.number > last.getValue(season.id) }
                .map { titleDir.resolve("seasons/${season.id}/e${it.number}.bind.toml") }
        }
    val asking = bindings - later
    val seasons by lazy { manifest.seasons.map { SeasonAssembler.assemble(this, it) } }
    val opens = { file: FileEntry ->
        seasons.any { season -> file.opensIn(season, phones)?.let { it <= last.getValue(season.season.id) } == true }
    }
    return references(this, mutableListOf(), asking, opens) + named(this, StoryTables.all, asking).map { it.id }
}
