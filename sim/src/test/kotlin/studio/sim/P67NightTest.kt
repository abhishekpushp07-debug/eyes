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
import studio.kernel.ContactId
import studio.kernel.MeterId
import studio.kernel.PinId
import studio.kernel.PlaceId
import studio.kernel.Rng
import studio.kernel.StoryClock
import studio.kernel.StoryInstant
import studio.kernel.ThreadId
import studio.script.model.ir.Body
import studio.script.model.ir.ChoiceResult
import studio.script.model.ir.FileContent
import studio.script.model.ir.FileVisibility
import studio.script.model.ir.LogRowTarget
import studio.script.model.ir.Op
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
        assertEquals("20:24-20:31 20:31-20:43", facts(turned = false).gaps(SHORTEST).text())
        assertEquals("20:24-20:43", facts(turned = true).gaps(SHORTEST).text())
        assertEquals(SILENCE, facts(turned = true).gaps(SHORTEST).single().minutes)
    }

    @Test
    fun hisTwoPapersDisagreeOnlyWithTheClockTurned() {
        assertTrue(facts(turned = false).clashes().isEmpty())
        val clash = facts(turned = true).clashes().single()
        assertEquals(listOf<Target>(SLIP, GATE), clash.sources)
    }

    /** Every wrong answer to the first question names a silence he sees while the clock is wrong, or none. */
    @Test
    fun theWrongAnswersAreTheSilencesOfTheWrongClock() {
        val labels = pack.interactions[question(SPAN)].options
        val seen = facts(turned = false).gaps(SHORTEST).map { "${it.at.clock} to ${it.until.clock}" }
        for (stretch in seen) {
            assertEquals(ChoiceResult.WRONG, labels.single { stretch in it.label }.result, stretch)
        }
        val open = facts(turned = true).gaps(SHORTEST).single()
        val right = labels.single { it.result == ChoiceResult.RIGHT }.label
        assertTrue("${open.at.clock} to ${open.until.clock}" in right, right)
    }

    @Test
    fun everythingWorthKeepingIsHereBeforeTheQuestion() {
        assertEquals(
            WORTH_KEEPING,
            table.facts
                .map { it.source }
                .distinct()
                .size,
        )
        for (seed in SEEDS) {
            val played = mutableSetOf<Int>()
            val world = ask(SPAN, Random(), Rng(seed)) { played.addAll(it.visited) }.world
            for (source in table.facts.map { it.source } + checkNotNull(table.clocks.single().told)) {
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
private const val FAST = 7
private const val RIGHT = 0
private const val SILENCE = 19
private const val SHORTEST = 5
private const val WORTH_KEEPING = 7
private const val ROADS = 12
private const val SLIP_ROW = 4
private const val GATE_ROW = 4
private const val CALL_ROW = 10
private const val FIRST_SEED = 1L
private const val LAST_SEED = 5L
private val SEEDS = FIRST_SEED..LAST_SEED
private val TIME = Regex("""\d{2}:\d{2}""")
private val SLIP = LogRowTarget(AssetId("loans"), SLIP_ROW)
private val GATE = LogRowTarget(AssetId("gate"), GATE_ROW)
private val CALL = LogRowTarget(AssetId("desk-phone"), CALL_ROW)
private val EVENING = ThreadId("evening")
private val night by lazy {
    checkNotNull(CompiledInputs.read(Fixtures.repoRoot().resolve("build/titles/p67")).getOrNull())
}
private val pack get() = night.episodes.single()
private val clock =
    TimelineTable.Clock(
        "gate",
        "Gate register",
        -FAST,
        Target.Message(ThreadId("binod"), "सात मिनट आगे"),
    )
private val him = TimelineTable.Lane(LaneId("tarun"), contact = ContactId("tarun"))
private val phone = TimelineTable.Lane(LaneId("desk-phone"), name = "Desk phone")
private val sheet = TimelineTable.Lane(LaneId("sheet-14"), name = "Sheet 14")

/** What the seven things state. The times are read from the things themselves. */
private val table by lazy {
    TimelineTable(
        lanes = listOf(him, phone, sheet),
        facts =
            listOf(
                stated(Target.Message(EVENING, "Front desk pe hoon"), him, "desk"),
                stated(SLIP, him, "desk"),
                stated(GATE, him, "yard").copy(clock = clock.id),
                stated(CALL, phone, "mill-road"),
                stated(Target.Pin(PinId("P01")), sheet, "mill-road"),
                stated(Target.Pin(PinId("P02")), him, "hall"),
                stated(Target.Message(EVENING, "Reading room lamps"), him, "desk"),
            ),
        clocks = listOf(clock),
    )
}

private fun stated(
    source: Target,
    lane: TimelineTable.Lane,
    place: String,
) = TimelineTable.Fact(source, lane.id, source.shown(), place = PlaceId(place))

private fun facts(turned: Boolean): List<LaneFact> =
    table.facts.map { it.laid(if (turned && it.clock != null) clock.offset else RIGHT) }

private fun List<TimelineRow>.text() = joinToString(" ") { "${it.at.clock}-${it.until.clock}" }

private fun question(start: String): Int = pack.interactions.indexOfFirst { it.prompt.startsWith(start) }

/** The time printed on the thing itself. */
private fun Target.shown(): StoryInstant =
    when (this) {
        is Target.Message -> {
            checkNotNull(
                pack.ops
                    .filterIsInstance<Op.Say>()
                    .single { fragment in it.body.words() }
                    .at,
            )
        }

        is LogRowTarget -> {
            printed(register().rows[number.dec()].time)
        }

        is Target.Pin -> {
            printed(clockIn(pack.pins.single { it.id == id }.description))
        }

        else -> {
            error("$this")
        }
    }

private fun clockIn(words: String): StoryClock =
    checkNotNull(StoryClock.parse(checkNotNull(TIME.find(words)).value).getOrNull())

private fun printed(time: StoryClock) = StoryInstant(pack.header.date, time)

private fun LogRowTarget.register(): FileContent.Log.Table =
    checkNotNull(FileContent.Log.Table.read(pack.direction["log.$file"]))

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

        else -> {
            (source as Target.Pin).id in inventory
        }
    }
