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
import studio.kernel.Rng
import studio.kernel.TitleId
import studio.script.compiler.check.SimulationExpectations
import studio.script.compiler.check.SimulationRules
import studio.script.compiler.emit.AssetManifest
import studio.script.compiler.lower.LoweredEpisode
import studio.script.compiler.read.ManifestReader
import studio.script.model.story.EpisodeStandard
import java.nio.file.Files
import java.nio.file.Path

/** Only the interactive writer command calls this renderer. The batch command returns numeric summaries. */
public class StepFrame internal constructor(
    public val delivery: String,
    public val dump: String,
    public val moves: List<String>,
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
        val invalid = SimSummary(ZERO, request.runs, FIRST, ZERO)
        val inputs = input(request.title) ?: return invalid
        val id = inputs.title.manifest.id.value
        val author = source(id)
        val source = DevelopmentInputs.read(author).getOrNull() ?: return invalid
        val rules = expectations(author, inputs.episodes.size) ?: return invalid
        val end = request.episode ?: inputs.episodes.size
        if (end !in FIRST..inputs.episodes.size || source.size != inputs.episodes.size) return invalid
        val selected = mutableListOf<LoweredEpisode>()
        for (index in ZERO until end) {
            val pack = inputs.episodes[index]
            val origins = source[index].sources
            if (origins.refs.size != pack.ops.size) return invalid
            selected.add(LoweredEpisode(pack, origins))
        }
        val playtest = Playtest(inputs.title, selected, EndingRules.from(rules.endings), rules.season)
        val result = playtest.run(request.runs, request.seed)
        val report = directory ?: root.resolve("build/reports/sim").resolve(id)
        result.write(report, request)
        return result.summary(request)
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
