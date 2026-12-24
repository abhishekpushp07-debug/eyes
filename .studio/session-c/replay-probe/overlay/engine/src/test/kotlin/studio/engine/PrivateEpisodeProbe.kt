package studio.engine

import studio.engine.vm.Block
import studio.engine.vm.Input
import studio.engine.vm.Journal
import studio.engine.vm.ReplayResult
import studio.engine.vm.Replayer
import studio.engine.vm.Step
import studio.engine.vm.WorldHash
import studio.engine.world.World
import studio.script.model.ir.OpContext
import studio.script.model.pack.PackCodec
import studio.testkit.EngineDriver
import studio.testkit.Fixtures

internal const val REQUIRED_INPUTS = 40
private const val EPISODE = 1
private const val TARGET_LINE = 97
private const val MISSING = -1
private const val START = 0
private const val MAX_TAIL = 3
private const val EPISODE_FIELD = 0
private const val KEY_FIELD = 1
private const val LINE_FIELD = 2
private const val SOURCES = "script/compiler/build/fixtures/engine-level-zero"

/** No choices, names, titles, text, asset references or raw journal leave the process. */
internal class PrefixRun(
    val world: World,
    val evidence: List<String>,
    val summary: List<String>,
)

/** Use the compiler's own unbound fixture to interpret visited operations, never an item sequence. */
private class SourceCoverage(
    fixture: EngineFixture,
) {
    private val raw = checkNotNull(PackCodec.V1.decode(Fixtures.bytes("$SOURCES/e$EPISODE.pack")).getOrNull())
    private val source = EngineDriver.forTitle(referenceId, { _, _ -> fixture.first to raw })
    private val lines =
        Fixtures
            .read("$SOURCES/source.tsv")
            .lineSequence()
            .filter { it.isNotBlank() }
            .map { it.split('\t') }
            .filter { it[EPISODE_FIELD].toInt() == EPISODE }
            .groupBy({ it[KEY_FIELD] }, { it[LINE_FIELD].toInt() })
    private var aligned = true
    private var furthest = START
    private var targeted = false
    var targetTouchedAt = MISSING
        private set
    var crossedAt = MISSING
        private set
    var exactAt = MISSING
        private set

    val line: Int get() = if (aligned) furthest else MISSING

    fun observe(
        bound: Step,
        decision: Input?,
    ) {
        if (!aligned) return
        if (decision != null && FirstRight(source.fixture, source.step) != decision) {
            aligned = false
            return
        }
        val step = if (decision == null) source.start(EPISODE) else source.apply(decision)
        aligned = step.block == bound.block && step.visited == bound.visited
        if (!aligned) return
        if (decision == null) mark("header")
        step.visited.forEach { mark("op:$it") }
        if (decision is Input.Choose) mark("option:${decision.interaction}:${decision.option}")
        updateBoundary(bound.world.stats.inputs)
    }

    private fun updateBoundary(accepted: Int) {
        if (targeted && targetTouchedAt == MISSING) targetTouchedAt = accepted
        if (crossedAt == MISSING && furthest >= TARGET_LINE) crossedAt = accepted
        if (exactAt == MISSING && furthest == TARGET_LINE) exactAt = accepted
    }

    private fun mark(key: String) {
        val mapped = lines[key] ?: return
        if (TARGET_LINE in mapped) targeted = true
        mapped.maxOrNull()?.let { furthest = maxOf(it, furthest) }
    }
}

internal fun firstEpisodeProbe(): PrefixRun {
    val driver = EngineDriver.forTitle(referenceId)
    val start = driver.start(EPISODE)
    val source = SourceCoverage(driver.fixture)
    source.observe(start, null)
    val points = mutableListOf<String>()
    var journal = Journal()
    while (journal.inputs.size < REQUIRED_INPUTS) {
        val input = FirstRight(driver.fixture, driver.step) ?: break
        val step = driver.apply(input)
        journal = journal.append(input)
        check(step.world.stats.inputs == journal.inputs.size)
        source.observe(step, input)
        points.add(verifiedCheckpoint(driver, journal, source.line))
    }
    val prefix = driver.world
    val complete = driver.runPolicy(FirstRight)
    check(complete.block == Block.Ended)
    val summary =
        listOf(
            "prefix_accepted=${journal.inputs.size}",
            "whole_episode_accepted=${complete.world.stats.inputs}",
            "matched_engine_checkpoints=${points.size}",
            "mapped_source_line_at_prefix=${source.line}",
            "first_input_at_or_past_97=${source.crossedAt}",
            "first_input_ending_at_97=${source.exactAt}",
            "first_input_including_97=${source.targetTouchedAt}",
            "prefix_world_hash=${WorldHash.of(prefix)}",
        )
    return PrefixRun(prefix, points, summary)
}

private fun verifiedCheckpoint(
    driver: StoryDriver,
    journal: Journal,
    line: Int,
): String {
    val (title, pack) = driver.fixture
    val replay = Replayer.replay(pack, World.start(title, pack), journal)
    check(replay is ReplayResult.Finished)
    val live = driver.world
    val actual = replay.step.world
    val liveHash = WorldHash.of(live)
    val replayHash = WorldHash.of(actual)
    check(live == actual && liveHash == replayHash && replay.step.block == driver.block)
    val owner = (live.context as? OpContext.InThread)?.id
    val tail =
        live.threads[owner]
            ?.items
            ?.size
            ?.coerceAtMost(MAX_TAIL) ?: MISSING
    val threadRows = live.threads.values.sumOf { it.items.size }
    return listOf(journal.inputs.size, liveHash, replayHash, line, threadRows, tail).joinToString("\t")
}
