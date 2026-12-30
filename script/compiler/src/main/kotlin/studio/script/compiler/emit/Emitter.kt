package studio.script.compiler.emit

import kotlinx.serialization.json.JsonObject
import studio.kernel.Outcome
import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.kernel.SourceRef
import studio.script.compiler.CheckedSeason
import studio.script.compiler.Compilation
import studio.script.compiler.CompileOptions
import studio.script.compiler.RoundRelease
import studio.script.compiler.bind.SecondYes
import studio.script.compiler.bind.SeedBinding
import studio.script.compiler.bind.bindFiles
import studio.script.compiler.bind.over
import studio.script.compiler.bindSeason
import studio.script.compiler.checkBoundSeason
import studio.script.compiler.finishSeasons
import studio.script.compiler.lower.player
import studio.script.compiler.read.LexiconReader
import studio.script.compiler.read.TitleSource
import studio.script.compiler.report.filmReport
import studio.script.compiler.resolve.withCalls
import studio.script.model.Cast
import studio.script.model.CatalogEntry
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.SeedHistory
import studio.script.model.pack.PackCodec
import studio.script.model.pack.TitlePack
import studio.script.model.story.PhonesTable
import java.io.IOException
import java.nio.file.Path

internal data class PreparedTitle(
    val compilation: Compilation,
    val files: Map<String, ByteArray>,
    val assets: AssetManifest,
    val seasons: List<CheckedSeason>,
    val needs: List<Need>,
)

public object Emitter {
    /** What the title shows and plays and what each of it still lacks, or why nobody can say. */
    public fun needs(source: TitleSource): Outcome<List<Need>> {
        val prepared = prepare(source, CompileOptions())
        val faults = prepared.compilation.problems.filter { it.severity == Severity.ERROR && it.code !in Missing.told }
        return if (faults.isEmpty()) Outcome.Ok(prepared.needs) else Outcome.Err(faults)
    }

    public fun emit(
        source: TitleSource,
        out: Path,
        options: CompileOptions = CompileOptions(),
    ): Outcome<Path> =
        try {
            val prepared = prepare(source, options)
            val stops = if (options.release) prepared.stops(source, options.round) else emptyList()
            val diagnostics = prepared.compilation.problems + stops
            if (diagnostics.any { it.severity == Severity.ERROR }) {
                Outcome.Err(diagnostics)
            } else {
                Outcome.Ok(writeTitle(source, out, prepared), diagnostics)
            }
        } catch (_: IOException) {
            Outcome.Err(listOf(Problem(ProblemCode.IO_PACK_WRITE, Severity.ERROR, "Cannot write compiled title")))
        }

    internal fun prepare(
        source: TitleSource,
        options: CompileOptions,
        assets: AssetManifest = AssetManifest.collect(source),
        authorRules: Path? = null,
        secondLook: Boolean = true,
    ): PreparedTitle {
        val last = options.round.last(source.manifest)
        val trees = source.manifest.seasons.map { bindSeason(source, it, options.strict) }
        val seeds = SeedBinding.compileTitle(source, trees)
        val seasons = finishSeasons(source, trees.map { checkBoundSeason(source, it, seeds) })
        val lexicon = LexiconReader.read(source.titleDir)
        val problems = seasons.flatMap { it.problems }.toMutableList()
        problems.addAll(lexicon.problemsOrEmpty() + seeds.problemsOrEmpty())
        val cast = trees.fold(initialGroupCast(source, seasons, problems), Cast::withCalls)
        val episodes =
            seasons.flatMap { season ->
                val through = last.getValue(season.tree.season.id)
                val shown = Placeholders.resolve(source, season, assets, options.release, through)
                val result = if (secondLook) shown.flatMap(SecondYes.of(season.books)::over) else shown
                problems.addAll(result.problemsOrEmpty())
                result.getOrNull().orEmpty()
            }
        problems.addAll(assetProblems(source, assets, options, problems))
        val media = mediaIndex(assets, problems)
        val directory = source.bindFiles(seasons, assets, options.release, last)
        problems.addAll(directory.problemsOrEmpty())
        val files = linkedMapOf<String, ByteArray>()
        if (problems.none { it.severity == Severity.ERROR }) {
            val words = checkNotNull(lexicon.getOrNull()).snapshot()
            val history = seeds.getOrNull()?.takeUnless { it.entries.isEmpty() && it.earlier.isEmpty() }
            val title = titlePack(source, cast, words, episodes, media, options.release, history)
            files["title.pack"] =
                title.copy(files = directory.getOrNull(), tables = seasons.tables() + seasons.phones(source)).encode()
            episodes.forEach { files[episodeName(it)] = PackCodec.V1.encode(it) }
        }
        if (files.isNotEmpty()) {
            val leaks = SpoilerScan.check(source, seasons, files, options.release, authorRules)
            if (problems.addAll(leaks)) files.clear()
        }
        val reports = report(seasons, options) + filmReport(cast, source.player, seasons)
        val packs = files.filterKeys { it != "title.pack" }.values.toList()
        val needs = Missing(assets, Missing.records(source.titleDir)).needs(seasons, episodes)
        return PreparedTitle(Compilation(packs, problems.distinct(), reports), files, assets, seasons, needs)
    }

    private fun List<CheckedSeason>.phones(source: TitleSource): Map<String, JsonObject> {
        val table = source.phones?.table(firstOrNull()?.books?.of(PhonesTable.TABLE)?.value) ?: return emptyMap()
        return mapOf(PhonesTable.TABLE.name to PhonesTable.TABLE.encode(table))
    }

    /** Every season has read the same files of the title. */
    private fun List<CheckedSeason>.tables() = firstOrNull()?.books?.packed.orEmpty()

    /**
     * What only an episode after the round shows is no need of the round. A wallpaper that a later one sends as a photo
     * is, but the words of that photo are not.
     */
    private fun PreparedTitle.stops(
        source: TitleSource,
        round: RoundRelease,
    ): List<Problem> {
        if (round.season == null) return needs.stops(round, assets.files)
        val last = round.last(source.manifest)
        val named = source.names(last)
        val met =
            needs.mapNotNull { need ->
                val file = assets.files.firstOrNull { it.kind == need.kind && it.matches(need.id) }
                val asked = if (file == null) need.id in named else named.any(file::serves)
                when {
                    need.season != null && need.episode <= last.getValue(need.season) -> need
                    asked -> need.copy(lacks = need.lacks - Lack.WORDS)
                    else -> null
                }
            }
        return met.stops(round, assets.files)
    }

    private fun assetProblems(
        source: TitleSource,
        assets: AssetManifest,
        options: CompileOptions,
        problems: List<Problem>,
    ): List<Problem> {
        if (!options.release) return assets.problems
        val seen = problems.filter { it.code == ProblemCode.ASSET_MISSING }.map { it.message.substringAfterLast(' ') }
        val round = options.round
        val named = if (round.season == null) assets.missing else source.names(round.last(source.manifest))
        return assets.problems.mapNotNull {
            when {
                it.code != ProblemCode.ASSET_MISSING -> it
                it.message.substringAfterLast(' ') in seen -> null
                it.message.substringAfterLast(' ') !in named -> it
                else -> it.copy(severity = Severity.ERROR)
            }
        }
    }

    // The player looks up every kind and episode by the same title-wide ID.
    private fun mediaIndex(
        assets: AssetManifest,
        problems: MutableList<Problem>,
    ): Map<String, String> =
        buildMap {
            for (file in assets.files) {
                val previous = putIfAbsent(file.id, file.sha256)
                if (previous != null && previous != file.sha256) {
                    val message = "Asset ID resolves to different files: ${file.id}"
                    val ref = SourceRef(file.path, FIRST_LINE)
                    problems.add(Problem(ProblemCode.ASSET_DUPLICATE, Severity.ERROR, message, ref))
                }
            }
        }

    @Suppress("LongParameterList")
    private fun titlePack(
        source: TitleSource,
        cast: Cast,
        words: Map<String, String>,
        episodes: List<EpisodePack>,
        media: Map<String, String>,
        release: Boolean,
        seeds: SeedHistory?,
    ): TitlePack {
        val places = episodes.flatMap { pack -> pack.places.map { (id, name) -> id.value to name } }.toMap()
        return TitlePack(
            source.manifest,
            cast,
            words,
            CatalogEntry.from(source.manifest),
            places,
            media,
            release,
            seeds = seeds,
        )
    }

    private fun episodeName(pack: EpisodePack): String {
        val number =
            pack.header.episode
                .toString()
                .padStart(DIGITS, '0')
        return "${pack.header.season}/e$number.pack"
    }

    private fun report(
        seasons: List<CheckedSeason>,
        options: CompileOptions,
    ): Map<String, String> =
        mapOf(
            "strict" to options.strict.toString(),
            "release" to options.release.toString(),
            "seasons" to seasons.size.toString(),
            "episodes" to seasons.sumOf { it.tree.episodes.size }.toString(),
            "checks" to seasons.sumOf { it.report.results.size }.toString(),
            "failures" to seasons.sumOf { it.report.failed }.toString(),
        )

    private const val FIRST_LINE = 1
    private const val DIGITS = 2
}
