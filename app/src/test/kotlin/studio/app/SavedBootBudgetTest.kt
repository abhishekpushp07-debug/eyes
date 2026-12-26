package studio.app

import kotlinx.coroutines.test.runTest
import org.junit.Test
import studio.engine.director.DirectorSnapshot
import studio.engine.save.CurrentEpisode
import studio.engine.save.SaveFile
import studio.engine.vm.Block
import studio.engine.vm.Input
import studio.engine.vm.Journal
import studio.engine.vm.Step
import studio.engine.vm.Vm
import studio.engine.vm.WorldHash
import studio.engine.world.EpisodeKey
import studio.engine.world.World
import studio.kernel.Outcome
import studio.script.model.ir.ChoiceResult
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.PagePart
import studio.script.model.pack.TitlePack
import studio.testkit.TestDispatchers
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.TimeSource

/** Include both pack decoders, slot parsing, replay and reader startup in every measured run. */
internal class SavedBootBudgetTest {
    @Test
    fun verifiedMidpointBootFitsTheJvmBudget() =
        runTest {
            val id = referenceId()
            val source = TestPacks(listOf(id))
            val graph = TestGraph(TestDispatchers(testScheduler).dispatchers, source).graph
            val title = source.installed(id)
            val season = title.manifest.seasons.first()
            val key = EpisodeKey(id, season.id, season.episodes.first().number)
            val episode = checkNotNull(source.episode(key).getOrNull())
            val (slot, expectedHash) = midpoint(title, episode)
            val holder = SessionHolder(graph, this)
            val times =
                List(WARMUP + TRIALS) {
                    assertIs<Outcome.Ok<Unit>>(graph.store(id).save(slot))
                    val start = TimeSource.Monotonic.markNow()
                    val result = holder.open(id)
                    val elapsed = start.elapsedNow()
                    try {
                        val session = assertIs<BootResult.Ready>(result).session
                        assertNull(session.state.value.notice)
                        assertEquals(expectedHash, session.debugHash())
                        assertEquals(
                            slot.current
                                ?.journal
                                ?.inputs
                                ?.size,
                            session.state.value.committedInputs,
                        )
                    } finally {
                        holder.close()
                    }
                    elapsed
                }
            val median = times.drop(WARMUP).sorted()[TRIALS / HALF]
            System.out.appendLine("Midpoint boot median $median over $TRIALS reads")
            assertTrue(median.inWholeNanoseconds < LIMIT_NANOS, "Midpoint boot took $median")
        }
}

private fun midpoint(
    title: TitlePack,
    pack: EpisodePack,
): Pair<SaveFile, String> {
    var journal = Journal()
    var step = Vm.run(pack, World.start(title, pack))
    while (step.world.cursor.pc < pack.ops.size / HALF) {
        val input = step.progress(pack)
        val next =
            checkNotNull(Vm.apply(pack, step.world, input).getOrNull()) {
                "Rejected ${input.javaClass.simpleName} at op ${step.world.cursor.pc}"
            }
        journal = journal.append(input, step.world, next)
        check(step.world !== next.world && journal.inputs.size <= MAX_ACTIONS)
        step = next
    }
    check(journal.inputs.isNotEmpty() && step.block != Block.Ended && step.block != Block.Faulted)
    val current =
        CurrentEpisode(
            key = step.world.episode,
            contentHash = pack.header.contentHash,
            structureHash = pack.header.structureHash,
            journal = journal,
            // This fixture saves at a settled decision. A zero reveal cursor describes the opening instead.
            director = DirectorSnapshot(revealed = step.world.seq, completedEmits = step.emits.size, locked = false),
            opIndex = step.world.cursor.pc,
            totalOps = pack.ops.size,
        )
    val slot = SaveFile(title.manifest.id, title.manifest.version, current = current)
    val position = step.world.cursor.pc
    check(position in (pack.ops.size / HALF) until pack.ops.size)
    System.out.appendLine("Saved at op $position of ${pack.ops.size} after ${journal.inputs.size} inputs")
    return slot to WorldHash.of(step.world)
}

private fun Step.progress(pack: EpisodePack): Input {
    world.pending.offers.keys
        .minByOrNull { it.value }
        ?.let { return Input.PinIt(it) }
    // Some optional actions offer evidence required by a later prompt. Take them before advancing.
    world.pending.optional
        .minOrNull()
        ?.let { return choose(pack, it) }
    return when (val waiting = block) {
        Block.NeedsSend -> {
            Input.Send
        }

        is Block.NeedsChoice -> {
            choose(pack, waiting.interaction)
        }

        is Block.NeedsPage -> {
            val page = pack.pages[waiting.page]
            val blanks = page.lines.flatten().filterIsInstance<PagePart.Blank>()
            Input.Fill(waiting.page, blanks.map { page.bank.indexOf(it.answer) })
        }

        Block.Faulted, Block.Ended -> {
            error("No midpoint in this episode")
        }
    }
}

private fun Step.choose(
    pack: EpisodePack,
    index: Int,
): Input.Choose {
    val answers = pack.interactions[index].options
    val tried = world.pending.attempt(index).tried
    val right = answers.indices.first { it !in tried && answers[it].result == ChoiceResult.RIGHT }
    return Input.Choose(index, right)
}

private const val WARMUP = 3
private const val TRIALS = 9
private const val HALF = 2
private const val MAX_ACTIONS = 5000
private const val LIMIT_NANOS = 120_000_000L
