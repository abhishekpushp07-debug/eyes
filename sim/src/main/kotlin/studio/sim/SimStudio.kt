package studio.sim

import kotlinx.collections.immutable.toPersistentList
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import studio.engine.vm.Dump
import studio.engine.vm.Input
import studio.engine.vm.Journal
import studio.engine.vm.ReplayResult
import studio.engine.vm.Replayer
import studio.engine.vm.Step
import studio.engine.world.Carry
import studio.engine.world.World
import studio.kernel.Outcome
import studio.kernel.Rng
import studio.kernel.TitleId
import studio.script.compiler.check.SimulationExpectations
import studio.script.compiler.check.SimulationRules
import studio.script.compiler.emit.AssetManifest
import studio.script.compiler.lower.LoweredEpisode
import studio.script.compiler.read.ManifestReader
import studio.script.model.story.EpisodeStandard
import studio.script.model.story.PhoneTurns
import java.nio.file.Files
import java.nio.file.Path

/** Only the interactive writer command calls this renderer. The batch command returns numeric summaries. */
public class StepFrame internal constructor(
    public val delivery: String,
    public val dump: String,
    public val moves: List<String>,
)

/** What a round of testers waits for: the [seasons], the same ones interrupted, and what the choices are good for later. */
public class RoundSeasons(
    public val seasons: ThroughEpisode,
    public val putDown: PutDown,
    public val carried: CarriedOver,
)

public class SimStudio(
    private val root: Path,
) {
    private val compiled = root.toAbsolutePath().normalize().resolve("build/titles")
    private val cache = mutableMapOf<String, CompiledInputs>()

    public fun run(
        request: SimRequest,
        directory: Path? = null,
    ): SimSummary {
        val staged = stage(request) ?: return SimSummary(ZERO, request.runs, FIRST, ZERO)
        val result = staged.playtest.run(request.runs, request.seed)
        val title = staged.inputs.title.manifest.id.value
        val report = directory ?: root.resolve("build/reports/sim").resolve(title)
        result.write(report, request)
        val summary = result.summary(request)
        val broken = summary.failures.rules + staged.torn(request.seed)
        return summary.copy(failures = summary.failures.copy(rules = broken))
    }

    /**
     * Whole seasons up to the episode of [request]: what keeps them from being finished, or null when the title cannot
     * be read. [closed] are places shut on purpose, as `s1.e4:120`. Those of later episodes wait for their turn.
     */
    public fun through(
        request: SimRequest,
        closed: Set<String> = emptySet(),
    ): List<String>? = seasons(request, closed)?.unfinished

    /** The same seasons, episode by episode. Whichever got stuck is played again from its seed alone. */
    public fun seasons(
        request: SimRequest,
        closed: Set<String> = emptySet(),
    ): ThroughEpisode? =
        stage(request)?.run { RobotRound(inputs.title, episodes, playtest).play(request, closed, torn(request.seed)) }

    /**
     * The one season that [StuckSeason.seed] or [WentApart.seed] names, which is here the seed of [request]. Its answers go
     * to [journal] in the form that [step] reads.
     */
    public fun again(
        request: SimRequest,
        journal: Path,
    ): SeasonAgain? =
        stage(request)?.run {
            val apart = PutDownRun(inputs.title, episodes).again(request.seed)
            playtest.again(request.seed, episodes, apart, journal)
        }

    /** [seasons] and everything else a round asks, in one reading of the title. Null also while a later episode is not compiled. */
    public fun round(
        request: SimRequest,
        closed: Set<String> = emptySet(),
    ): RoundSeasons? =
        stage(request)?.run {
            val written = whole ?: return null
            RoundSeasons(
                RobotRound(inputs.title, episodes, playtest).play(request, closed, torn(request.seed)),
                PutDownRun(inputs.title, episodes).play(request.runs, request.seed),
                carriedOver(inputs.title, written, episodes.size),
            )
        }

    private class Staged(
        val inputs: CompiledInputs,
        val episodes: List<LoweredEpisode>,
        val playtest: Playtest,
        /** With the episodes that are not played. Null when one of them is not the compiled one. */
        val whole: List<LoweredEpisode>?,
    ) {
        /** Episodes in which it matters which phone he takes up first. */
        fun torn(seed: Long): Int = episodes.indices.count { !inputs.agree(it.inc(), Rng(seed)) }
    }

    private fun stage(request: SimRequest): Staged? {
        val inputs = input(request.title) ?: return null
        val id = inputs.title.manifest.id.value
        val author = source(id)
        val written = traced(inputs, author) ?: return null
        val rules = expectations(author, inputs.episodes.size) ?: return null
        val end = request.episode ?: inputs.episodes.size
        if (end !in FIRST..inputs.episodes.size) return null
        val selected = written.take(end).map { it ?: return null }
        val playtest = Playtest(inputs.title, selected, EndingRules.from(rules.endings), rules.season)
        return Staged(inputs, selected, playtest, written.filterNotNull().takeIf { it.size == written.size })
    }

    /** Every episode in numbers beside the standard of its title. Null when the title is not compiled or has a fault. */
    public fun standard(title: String): StandardReport? {
        val inputs = input(title) ?: return null
        val author = source(inputs.title.manifest.id.value)
        val lines = DevelopmentInputs.read(author).getOrNull()?.map { it.sources.refs } ?: return null
        val files =
            ManifestReader
                .read(author)
                .getOrNull()
                ?.let(AssetManifest::collect)
                ?.files ?: return null
        if (lines.size != inputs.episodes.size) return null
        val episodes = lines.indices.map { inputs.numbers(it.inc(), files) }
        return StandardReport(EpisodeStandard.TABLE.of(inputs.title) ?: EpisodeStandard(), episodes, lines)
    }

    public fun step(
        title: String,
        episode: Int,
        journal: List<String>,
    ): StepFrame? {
        val inputs = input(title) ?: return null
        val pack = inputs.episodes.getOrNull(episode.dec()) ?: return null
        val header = journal.firstOrNull()?.takeIf { it.startsWith("{\"episode\":") }
        val earlier = header?.let { runCatching { readEarlier(it, episode) }.getOrNull() ?: return null }
        val start = inputs.start(episode, earlier) ?: return null
        val lines = if (header == null) journal else journal.drop(FIRST)
        val decoded = lines.map { parse(it) ?: return null }.toPersistentList()
        val replay = Replayer.replay(pack, start, Journal(decoded))
        if (replay !is ReplayResult.Finished) return null
        val step = replay.step
        val available = VmMoves.valid(pack, step, Rng(DEFAULT_SEED), inputs.title.manifest.vocab)
        return StepFrame(
            describe(step),
            Dump.world(step.world),
            available.map { Json.encodeToString(Input.serializer(), it.input) },
        )
    }

    /** An episode of a title for the writer's desk. */
    public fun desk(
        title: String,
        episode: Int,
    ): Outcome<DeskBook> = TitleId.of(title).flatMap { DeskBook.open(source(it.value), episode) }

    /** Compiled packs with the lines of their source. Null stands for one that does not come from the script of today. */
    private fun traced(
        inputs: CompiledInputs,
        author: Path,
    ): List<LoweredEpisode?>? {
        val source = DevelopmentInputs.read(author).getOrNull() ?: return null
        if (source.size != inputs.episodes.size) return null
        return inputs.episodes.zip(source) { pack, origin ->
            LoweredEpisode(pack, origin.sources).takeIf { origin.sources.refs.size == pack.ops.size }
        }
    }

    public fun label(token: String): String = parse(token)?.toString().orEmpty()

    private fun expectations(
        author: Path,
        episodes: Int,
    ): SimulationExpectations? {
        val rules = SimulationRules.readAll(author.resolve("rules.toml")).getOrNull() ?: return null
        return rules.takeUnless { it.season.any { rule -> (rule.episode ?: FIRST) > episodes } }
    }

    private fun parse(token: String): Input? =
        try {
            Json.decodeFromString(Input.serializer(), token)
        } catch (_: SerializationException) {
            null
        } catch (_: IllegalArgumentException) {
            null
        }

    private fun describe(step: Step): String =
        buildString {
            val text = Dump.transcript(step.world)
            val lines = step.emits.count { it is studio.engine.vm.Emit.ItemAdded }
            if (lines > ZERO) appendLine(text.lines().takeLast(lines).joinToString("\n"))
            append(step.block)
        }

    private fun input(value: String): CompiledInputs? {
        val path = Path.of(value)
        val slug = if (path.isAbsolute) path.fileName?.toString() ?: return null else value
        val id = TitleId.of(slug).getOrNull() ?: return null
        val directory = compiled.resolve(id.value)
        if (path.isAbsolute && path.normalize() != directory) return null
        return cache.getOrPut(id.value) {
            val loaded = CompiledInputs.read(directory).getOrNull() ?: return null
            if (loaded.title.manifest.id != id) return null
            loaded
        }
    }

    /** The folder in which the script of a title lies. */
    public fun script(title: String): Path = source(title)

    private fun source(id: String): Path {
        val title = root.resolve("titles").resolve(id)
        return if (Files.isRegularFile(
                title.resolve("title.toml"),
            )
        ) {
            title
        } else {
            root.resolve("titles/_fixtures").resolve(id)
        }
    }
}

/** Whichever phone the player takes up first, he knows the same at the end of the episode. */
private fun CompiledInputs.agree(
    episode: Int,
    seed: Rng,
): Boolean {
    val pack = episodes[episode.dec()]
    if (PhoneTurns.TABLE.of(pack) == null) return true
    return start(episode)?.let { PhoneOrders(title, pack, it, seed).agree() } ?: false
}

internal fun CompiledInputs.start(
    episode: Int,
    earlier: List<List<Input>>? = null,
): World? = carryInto(episode, earlier)?.let { World.start(title, episodes[episode.dec()], it) }

/** What the episodes before this one leave behind, played by somebody who is right at once or as [earlier] says. */
internal fun CompiledInputs.carryInto(
    episode: Int,
    earlier: List<List<Input>>? = null,
): Carry? {
    val current = episodes.getOrNull(episode.dec()) ?: return null
    var carry = Carry()
    for ((index, prior) in episodes.take(episode.dec()).withIndex()) {
        if (prior.header.season != current.header.season) continue
        val before = World.start(title, prior, carry)
        val after =
            if (earlier == null) {
                Bot.play(prior, before, FirstRight(), Rng(DEFAULT_SEED)).world
            } else {
                val journal = Journal(earlier[index].toPersistentList())
                val replay = Replayer.replay(prior, before, journal) as? ReplayResult.Finished ?: return null
                replay.step.world
            }
        carry = after.result?.carry ?: return null
    }
    return carry
}

private const val DEFAULT_SEED = 1L
private const val ZERO = 0
private const val FIRST = 1
