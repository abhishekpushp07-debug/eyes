package studio.sim

import org.junit.Test
import studio.engine.vm.Block
import studio.engine.vm.Input
import studio.engine.vm.Step
import studio.engine.vm.Vm
import studio.engine.world.Carry
import studio.engine.world.Item
import studio.engine.world.World
import studio.kernel.AssetId
import studio.kernel.MeterId
import studio.kernel.Rng
import studio.script.model.ir.Body
import studio.script.model.ir.ChoiceResult
import studio.script.model.ir.FileVisibility
import studio.script.model.ir.LogRowTarget
import studio.script.model.ir.Target
import studio.script.model.story.LaneFact
import studio.script.model.story.LaneId
import studio.script.model.story.TimelineRow
import studio.script.model.story.TimelineTable
import studio.script.model.story.clashes
import studio.script.model.story.gaps
import studio.testkit.Fixtures
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The practice night: somebody lies, and his own two papers convict him once the gate clock is put right. */
internal class P67NightTest {
    @Test
    fun everyRoadEndsAndEveryLineIsPlayed() {
        val routes = MiniRoutes(night.title, pack)
        val found = routes.explore(Carry())
        assertEquals(setOf(Stop.ENDED), found.endings.keys)
        assertTrue(routes.report().full)
        assertEquals(
            ROADS,
            routes.carries
                .map { it.flags }
                .toSet()
                .size,
        )
    }

    /** By the gate's own clock he stands there in the middle of the silence, and the longest one is twelve minutes. */
    @Test
    fun theNineteenMinutesExistOnlyWithTheClockTurned() {
        assertEquals("20:24-20:31 20:31-20:43", silences(turned = false).text())
        assertEquals("20:24-20:43", silences(turned = true).text())
        assertEquals(SILENCE, silences(turned = true).single().minutes)
    }

    @Test
    fun hisTwoPapersDisagreeOnlyWithTheClockTurned() {
        assertTrue(facts(turned = false).clashes(table.ways).isEmpty())
        val clash = facts(turned = true).clashes(table.ways).single()
        assertEquals(listOf<Target>(SLIP, GATE), clash.sources)
    }

    /** Every wrong answer to the first question names a silence he sees while the clock is wrong, or none. */
    @Test
    fun theWrongAnswersAreTheSilencesOfTheWrongClock() {
        val labels = pack.interactions[question(SPAN)].options
        val seen = silences(turned = false).map { "${it.at.clock} to ${it.until.clock}" }
        for (stretch in seen) {
            assertEquals(ChoiceResult.WRONG, labels.single { stretch in it.label }.result, stretch)
        }
        val open = silences(turned = true).single()
        val right = labels.single { it.result == ChoiceResult.RIGHT }.label
        assertTrue("${open.at.clock} to ${open.until.clock}" in right, right)
    }

    @Test
    fun everythingWorthKeepingIsHereBeforeTheQuestion() {
        val sources = table.facts.map { it.source }
        assertEquals(CALLS, sources.count { it is LogRowTarget && it.file == CALL.file })
        assertEquals(WORTH_KEEPING + CALLS.dec(), sources.distinct().size)
        assertTrue(CALL in sources)
        for (seed in SEEDS) {
            val played = mutableSetOf<Int>()
            val world = ask(SPAN, Random(), Rng(seed)) { played.addAll(it.visited) }.world
            for (source in sources + checkNotNull(table.clocks.single().told)) {
                assertTrue(world.holds(source, played), "$source")
            }
        }
    }

    @Test
    fun aWrongAnswerCostsOnePointAndLeavesTheQuestionOpen() {
        for (prompt in listOf(SPAN, PAIR)) {
            val index = question(prompt)
            var step = ask(prompt, FirstRight(), Rng(SEEDS.first))
            val before = step.standing()
            val options = pack.interactions[index].options
            val wrong = options.indices.filter { options[it].result == ChoiceResult.WRONG }
            for (option in wrong) {
                step = step.play(Input.Choose(index, option))
                assertEquals(index, (step.block as Block.NeedsChoice).interaction)
            }
            assertEquals(before - wrong.size, step.standing())
            val right = options.indexOfFirst { it.result == ChoiceResult.RIGHT }
            assertEquals(before - wrong.size.dec(), step.play(Input.Choose(index, right)).standing())
        }
    }

    /** The step at which the question is first put, after a play by [policy]. */
    private fun ask(
        prompt: String,
        policy: Policy<Input>,
        rng: Rng,
        observe: (Step) -> Unit = {},
    ): Step {
        val index = question(prompt)
        var asked: Step? = null
        val run =
            VmRun(pack) { step ->
                if (asked == null) observe(step)
                if ((step.block as? Block.NeedsChoice)?.interaction == index) asked = asked ?: step
            }
        run.play(World.start(night.title, pack), policy, rng)
        return checkNotNull(asked)
    }

    private fun Step.play(input: Input): Step = checkNotNull(Vm.apply(pack, world, input).getOrNull())

    private fun Step.standing(): Int = world.meters.getValue(MeterId("standing"))
}

private const val SPAN = "For how long"
private const val PAIR = "Which two papers"
private const val RIGHT = 0
private const val SILENCE = 19
private const val WORTH_KEEPING = 8
private const val ROADS = 12
private const val SLIP_ROW = 4
private const val GATE_ROW = 4
private const val CALL_ROW = 10

/** The desk phone rang or was used eleven times that day. One call matters. */
private const val CALLS = 11
private const val FIRST_SEED = 1L
private const val LAST_SEED = 5L
private val SEEDS = FIRST_SEED..LAST_SEED
private val SLIP = LogRowTarget(AssetId("loans"), SLIP_ROW)
private val GATE = LogRowTarget(AssetId("gate"), GATE_ROW)
private val CALL = LogRowTarget(AssetId("desk-phone"), CALL_ROW)
private val TARUN = LaneId("tarun")
private val night by lazy {
    checkNotNull(CompiledInputs.read(Fixtures.repoRoot().resolve("build/titles/p67")).getOrNull())
}
private val pack get() = night.episodes.single()

/** What `book/timeline.toml` says, as it stands in the pack. */
private val table by lazy { checkNotNull(TimelineTable.TABLE.of(pack)) }

private fun facts(turned: Boolean): List<LaneFact> =
    table.facts.map { it.laid(if (turned && it.clock != null) table.clocks.single().offset else RIGHT) }

private fun silences(turned: Boolean) = facts(turned).gaps(table.shortest).filter { it.lane == TARUN }

private fun List<TimelineRow>.text() = joinToString(" ") { "${it.at.clock}-${it.until.clock}" }

private fun question(start: String): Int = pack.interactions.indexOfFirst { it.prompt.startsWith(start) }

private fun Body.words(): String = (this as? Body.Text)?.text.orEmpty()

/** A paper is there with the moment that brings it. */
private fun World.holds(
    source: Target,
    played: Set<Int>,
): Boolean =
    when (source) {
        is Target.Message -> {
            val sent = threads[source.thread]?.items.orEmpty().filterIsInstance<Item.Bubble>()
            sent.any { source.fragment in it.body.words() }
        }

        is LogRowTarget -> {
            val paper = checkNotNull(night.title.files).files.single { it.id == source.file }
            (paper.visibleFrom as FileVisibility.AtAnchor).pc in played
        }

        // It can be read as soon as the slip is his.
        is Target.Line -> {
            val slip = checkNotNull(night.title.files).files.single { it.id == source.file }
            (slip.visibleFrom as FileVisibility.Granted).pin in inventory
        }

        else -> {
            (source as Target.Pin).id in inventory
        }
    }
