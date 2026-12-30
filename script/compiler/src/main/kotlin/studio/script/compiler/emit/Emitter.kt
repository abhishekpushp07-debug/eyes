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
import studio.script.compiler.bind.PictureCuts
import studio.script.compiler.bind.SecondYes
import studio.script.compiler.bind.SeedBinding
import studio.script.compiler.bind.bindFiles
import studio.script.compiler.bind.creditProblems
import studio.script.compiler.bind.over
import studio.script.compiler.bindSeason
import studio.script.compiler.book.TimelineStep
import studio.script.compiler.check.ActionCheck
import studio.script.compiler.check.KnownFindings
import studio.script.compiler.check.WaitsFor
import studio.script.compiler.check.appKinds
import studio.script.compiler.check.heldFor
import studio.script.compiler.checkBoundSeason
import studio.script.compiler.lower.player
import studio.script.compiler.read.LexiconReader
import studio.script.compiler.read.TitleSource
import studio.script.compiler.report.filmReport
import studio.script.compiler.report.media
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

/** A title compiled in memory: the files of the game, what they were made from, and the media that lies ready for them. */
public data class DraftTitle(
    val files: Map<String, ByteArray>,
    val seasons: List<CheckedSeason>,
    val assets: AssetManifest,
)

/** What the title shows and plays and what each of it still lacks. */
public class Look internal constructor(
    private val source: TitleSource,
    private val prepared: PreparedTitle,
) {
    public val needs: List<Need> get() = prepared.needs

    /** Of every file that `index.json` names when these sources are compiled. */
    public val digests: Set<String> by lazy {
        packs(source, prepared).values.mapTo(mutableSetOf(), ::digest) + prepared.assets.installed.map { it.sha256 }
    }
}

public object Emitter {
    /** The title as it stands in its folder now. Nothing is written. */
    public fun draft(source: TitleSource): Outcome<DraftTitle> {
        val prepared = prepare(source, CompileOptions())
        val problems = prepared.compilation.problems
        if (problems.any { it.severity == Severity.ERROR }) return Outcome.Err(problems)
        return Outcome.Ok(DraftTitle(prepared.files, prepared.seasons, prepared.assets), problems)
    }

    /** A look at the title as it would be compiled, or why nobody can take one. */
    public fun look(
        source: TitleSource,
        release: Boolean = false,
    ): Outcome<Look> {
        val prepared = prepare(source, CompileOptions(release = release))
        val faults = prepared.compilation.problems.filter { it.severity == Severity.ERROR && it.code !in Missing.told }
        return if (faults.isEmpty()) Outcome.Ok(Look(source, prepared)) else Outcome.Err(faults)
    }

    public fun emit(
        source: TitleSource,
        out: Path,
        options: CompileOptions = CompileOptions(),
    ): Outcome<Path> =
        try {
            val prepared = prepare(source, options)
            val stops = if (options.release) prepared.stops() else emptyList()
            // The list names every missing file with its place and in the order of the story, so nothing says it twice.
            val said = stops.mapTo(mutableSetOf()) { it.ref to it.message }
            val others =
                prepared.compilation.problems.filterNot { problem ->
                    problem.ref to problem.message in said ||
                        (stops.isNotEmpty() && problem.code == ProblemCode.ASSET_MISSING)
                }
            val diagnostics = stops + others + prepared.media(options.release)
            if (diagnostics.any { it.severity == Severity.ERROR }) {
                Outcome.Err(diagnostics)
            } else {
                Outcome.Ok(writeTitle(source, out, prepared), diagnostics)
            }
        } catch (_: IOException) {
            Outcome.Err(listOf(Problem(ProblemCode.IO_PACK_WRITE, Severity.ERROR, "Cannot write compiled title")))
        }

    private fun PreparedTitle.stops() = needs.stops() + seasons.flatMap { ActionCheck.stops(it.tree) }

    internal fun prepare(
        source: TitleSource,
        options: CompileOptions,
        assets: AssetManifest = AssetManifest.collect(source),
        authorRules: Path? = null,
        secondLook: Boolean = true,
    ): PreparedTitle {
        val times = TimelineStep.of(source, source.manifest.seasons.map { bindSeason(source, it, options.strict) })
        val seeds = SeedBinding.compileTitle(source, times.trees)
        val seasons = times.finish { checkBoundSeason(source, it, seeds) }
        val lexicon = LexiconReader.read(source.titleDir)
        val problems = seasons.found(source, options.release).toMutableList()
        problems.addAll(lexicon.problemsOrEmpty() + seeds.problemsOrEmpty())
        val cast = times.trees.fold(initialGroupCast(source, seasons, problems), Cast::withCalls)
        val episodes =
            seasons.flatMap { season ->
                val shown = Placeholders.resolve(source, season, assets, options.release)
                val result = if (secondLook) shown.flatMap(SecondYes.of(season.books)::over) else shown
                problems.addAll(result.problemsOrEmpty())
                result.getOrNull().orEmpty()
            }
        problems.addAll(assetProblems(assets, options, problems))
        problems.addAll(PictureCuts(source.titleDir).changed(times.trees, options.release))
        val waits = WaitsFor(source, seasons).problems(options.release)
        problems.addAll(waits + appKinds(source, seasons, options.release))
        val media = mediaIndex(assets, problems)
        val directory = source.bindFiles(seasons, assets, options.release)
        problems.addAll(directory.problemsOrEmpty() + seasons.creditProblems(assets.files, options.release))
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
        val packs = files.minus("title.pack").values.toList()
        val needs = lacking(source, seasons, assets, episodes.takeUnless { options.release })
        return PreparedTitle(Compilation(packs, problems.distinct(), reports), files, assets, seasons, needs)
    }

    /** A release passes what stood in finished chapters before it looked (decision 127). */
    private fun List<CheckedSeason>.found(
        source: TitleSource,
        release: Boolean,
    ): List<Problem> {
        val found = flatMap { it.problems }.map { it.judged(release) }
        return if (release) found.heldFor(KnownFindings(source)) else found
    }

    /**
     * What a draft may keep and a release may not: a message with a film that runs too long, and a question that nobody can
     * answer who did not keep the words from before a change.
     */
    private fun Problem.judged(release: Boolean): Problem =
        if (release && code in HELD) copy(severity = Severity.ERROR) else this

    private fun List<CheckedSeason>.phones(source: TitleSource): Map<String, JsonObject> {
        val table = source.phones?.table(firstOrNull()?.books?.of(PhonesTable.TABLE)?.value) ?: return emptyMap()
        return mapOf(PhonesTable.TABLE.name to PhonesTable.TABLE.encode(table))
    }

    /** Every season has read the same files of the title. */
    private fun List<CheckedSeason>.tables() = firstOrNull()?.books?.packed.orEmpty()

    /** A release has no pack for an episode that lacks a file, and its other lacks shall be seen all the same. */
    private fun lacking(
        source: TitleSource,
        seasons: List<CheckedSeason>,
        assets: AssetManifest,
        ready: List<EpisodePack>?,
    ): List<Need> {
        val packs = ready ?: seasons.flatMap { Placeholders.resolve(source, it, assets).getOrNull().orEmpty() }
        return Missing(assets, Missing.lines(source), Missing.records(source.titleDir)).needs(seasons, packs)
    }

    private fun assetProblems(
        assets: AssetManifest,
        options: CompileOptions,
        problems: List<Problem>,
    ): List<Problem> {
        if (!options.release) return assets.problems
        val seen = problems.filter { it.code == ProblemCode.ASSET_MISSING }.map { it.message.substringAfterLast(' ') }
        val large =
            assets.files.filter { it.large }.map {
                val message = "A release cannot hold a large film: nothing brings it to the phone yet"
                Problem(ProblemCode.ASSET_TOO_LARGE, Severity.ERROR, message, SourceRef(it.path, FIRST_LINE))
            }
        return large +
            assets.problems.mapNotNull {
                when {
                    it.unopened() -> it.copy(severity = Severity.ERROR)
                    it.code != ProblemCode.ASSET_MISSING -> it
                    it.message.substringAfterLast(' ') in seen -> null
                    else -> it.copy(severity = Severity.ERROR)
                }
            }
    }

    /** Five channels and their pictures lie in every installation, whether somebody can open them or not. */
    private fun Problem.unopened() = code == ProblemCode.ASSET_UNUSED && ref?.file.orEmpty().startsWith(BENCH)

    // The player looks up every kind and episode by the same title-wide ID.
    private fun mediaIndex(
        assets: AssetManifest,
        problems: MutableList<Problem>,
    ): Map<String, String> =
        buildMap {
            for (file in assets.installed) {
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

    private const val BENCH = "assets/audio/bench/"
    private const val FIRST_LINE = 1
    private const val DIGITS = 2
    private val HELD = setOf(ProblemCode.BIND_CLIP_INVALID, ProblemCode.STORY_ANSWER_CHANGED)
}
