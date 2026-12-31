package studio.sim

import kotlinx.coroutines.CoroutineDispatcher
import org.junit.Rule
import org.junit.rules.TemporaryFolder
import studio.engine.director.Pace
import studio.engine.query.FilmQuestion.Ask
import studio.engine.query.argumentMessage
import studio.engine.query.filmQuestion
import studio.engine.session.Intent
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.engine.vm.Block
import studio.engine.vm.Emit
import studio.engine.vm.Input
import studio.engine.vm.Step
import studio.engine.vm.Vm
import studio.engine.vm.WorldHash
import studio.engine.world.Carry
import studio.engine.world.Status
import studio.engine.world.World
import studio.kernel.AssetId
import studio.kernel.Rng
import studio.script.compiler.emit.AssetManifest
import studio.script.compiler.emit.Emitter
import studio.script.compiler.read.ManifestReader
import studio.script.model.ir.ChoiceResult
import studio.script.model.ir.Moment
import studio.script.model.ir.RegionAt
import studio.script.model.ir.SpanTarget
import studio.script.model.ir.Stretch
import studio.script.model.ir.Target
import studio.script.model.story.FilmTable
import studio.script.model.story.WallClock
import studio.script.model.story.WallLanes
import studio.script.model.story.WallTable
import studio.script.model.story.gap
import studio.testkit.Fixtures
import studio.testkit.VirtualDirector
import kotlin.coroutines.ContinuationInterceptor
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** The practice title of phase 54: every answer of every question, and the list for whoever finds none. */
@Suppress("MagicNumber") // Minutes, frames and rounds of the title below.
internal class P54FixtureTest {
    @get:Rule
    val temp = TemporaryFolder()

    private val yard = AssetId("yard")
    private val source by lazy {
        assertNotNull(ManifestReader.read(Fixtures.repoRoot().resolve("titles/_fixtures/p54")).getOrNull())
    }
    private val inputs by lazy {
        val out = temp.newFolder().toPath()
        assertEquals(emptyList(), Emitter.emit(source, out).problemsOrEmpty().map { it.message })
        assertNotNull(CompiledInputs.read(out.resolve("p54")).getOrNull())
    }
    private val pack by lazy { inputs.episodes.single() }

    @Test
    fun everyRoadEndsAndEveryOptionIsTaken() {
        val routes = MiniRoutes(inputs.title, pack)
        routes.explore(Carry())
        assertEquals(setOf(Stop.ENDED), routes.stops)
        val report = routes.report()
        assertEquals(emptySet(), report.options.filterValues { it == NEVER }.keys)
        assertTrue(report.full, "lines nobody reads ${report.unreachable}, ${report.branches}")
    }

    @Test
    fun threeMissesOpenTheListAndTheStoryGoesOn() {
        val ends = List(OPTIONS) { option -> listOf(missing(option), missing(option)).distinct().single() }
        assertEquals(ends.distinct(), ends, "another answer is another story")
    }

    /** Four films and four still pictures of the wall. A poster and a sheet of stills are parts of their film. */
    @Test
    fun aFilmCountsOnceForTheStandard() {
        val files = AssetManifest.collect(source).files
        val numbers = assertNotNull(inputs.numbers(1, files))
        assertEquals(8, numbers.pictures)
        assertEquals(files.sumOf { it.size }, numbers.bytes)
    }

    /** Misses each question three times, takes this option from the list, and gives the hash of the end. */
    private fun missing(option: Int): String {
        var asked = 0
        val end =
            walk { step, question ->
                asked++
                var world = step.world
                val offered =
                    List(MISSES) {
                        val next = apply(world, Input.Submit(question, Moment(AssetId("street"), 1)))
                        world = next.world
                        next.emits
                            .filterIsInstance<Emit.ToolMiss>()
                            .single()
                            .offerOptions
                    }
                assertEquals(listOf(false, false, true), offered, asked(question))
                apply(world, Input.Choose(question, option))
            }
        assertEquals(pack.interactions.size, asked)
        return WorldHash.of(end)
    }

    @Test
    fun everyDeclaredAnswerIsItselfAndNoOther() {
        walk { step, question ->
            val options = pack.interactions[question].options
            assertEquals(listOf(ChoiceResult.RIGHT, ChoiceResult.WRONG), options.map { it.result }, asked(question))
            for ((index, option) in options.withIndex()) {
                assertTrue(option.targets.isNotEmpty() && option.targets.none { it is Target.Pick }, option.label)
                for (target in option.targets) {
                    val after = apply(step.world, Input.Submit(question, target)).world.pending.attempt(question)
                    assertEquals(setOf(index) to 0, after.tried.toSet() to after.misses, "$target")
                }
            }
            apply(step.world, Input.Submit(question, options.first().targets.first()))
        }
    }

    /** Somebody who is nearly right is asked again. The other option of a question lies too far off to show that. */
    @Test
    fun whatLiesBesideTheRightAnswerIsAMiss() {
        walk { step, question ->
            val right =
                pack.interactions[question]
                    .options
                    .first()
                    .targets
                    .first()
            for (near in right.beside()) {
                val after = apply(step.world, Input.Submit(question, near)).world.pending.attempt(question)
                assertEquals(emptySet<Int>() to 1, after.tried.toSet() to after.misses, "$near")
            }
            apply(step.world, Input.Submit(question, right))
        }
    }

    /** One end a little too far, the same place in another film, half a way, a way too long and one as long as his. */
    private fun Target.beside(): List<Target> =
        when (this) {
            is Moment -> listOf(copy(frame = frame - within - 1), copy(frame = frame + within + 1), copy(clip = yard))
            is Stretch -> listOf(copy(from = from - within - 1), copy(to = to + within + 1), copy(clip = yard))
            is RegionAt -> listOf(copy(clip = yard))
            is SpanTarget -> listOf(copy(from = from + -1), copy(to = to + 1))
            is Target.Sequence -> ways(items.dropLast(1), items + items.first(), items.reversed())
            is Target.Message -> listOf(copy(fragment = "One of the clocks is wrong"))
            is Target.Against -> target.beside().map { copy(target = it) }
            else -> error("no answer of this title: $this")
        }

    private fun ways(vararg ways: List<Target>) = ways.map { Target.Sequence(it) }

    @Test
    fun theHoleIsHiddenUntilTheClockIsRight() {
        val films = assertNotNull(FilmTable.TABLE.of(pack))
        val wall = assertNotNull(WallTable.TABLE.of(pack)).walls.single()
        val clock = WallClock(wall, films)
        assertEquals(listOf("store"), wall.feeds.filter { it.camera.fastMs != 0L }.map { it.id })
        assertEquals(emptyList(), WallLanes(clock).holes)
        val hole = wall.gap(WallLanes(clock.right()).holes.single())
        assertEquals(wall.span.starts.let { SpanTarget(it + 10, it + 14, wall.id) }, hole)
        val asked =
            pack.interactions.single { question ->
                question.options.all { option -> option.targets.all { it is SpanTarget } }
            }
        val won = asked.options.single { it.result == ChoiceResult.RIGHT }
        assertEquals(listOf<Target>(hole), won.targets, asked.prompt)
    }

    /** What a page may show is there at every question, in the same frame that asks it. */
    @Test
    fun aSessionFindsEveryPageReady() {
        val asks = mutableSetOf<Ask>()
        for (seed in 1L..SEEDS) asks += session(seed)
        assertEquals(setOf(Ask.MOMENT, Ask.STRETCH, Ask.THING, Ask.WAY, Ask.GAP), asks)
    }

    private fun session(seed: Long): Set<Ask> {
        val asks = mutableSetOf<Ask>()
        val time =
            VirtualDirector<TitleSession, SessionState>(
                { scope, clock ->
                    val dispatcher = scope.coroutineContext[ContinuationInterceptor] as CoroutineDispatcher
                    TitleSession(scope, inputs.title, pack, clock, dispatcher = dispatcher)
                },
                { it.state },
            )
        time.use {
            val session = time.director
            session.intent(Intent.SetPace(Pace.INSTANT))
            val bot =
                LiveSession(session, inputs.title, pack, time::advance) { input ->
                    val question = (input as? Input.Submit)?.interaction ?: return@LiveSession
                    when (pack.interactions[question].tool) {
                        "film" -> {
                            asks += assertNotNull(session.filmQuestion(session.state.value), asked(question)).asks
                        }

                        "exhibit" -> {
                            session.layable(question)
                        }
                    }
                }
            assertEquals(Stop.ENDED, bot.run(Random(), Rng(seed)).stop)
            session.intent(Intent.Close)
            time.advance(0)
        }
        return asks
    }

    /** The table takes papers and messages from his phone. A film he kept has no way onto it. */
    private fun TitleSession.layable(question: Int) {
        val frame = state.value
        for (option in pack.interactions[question].options) {
            val laid = (option.targets.single() as Target.Against).target
            assertTrue(laid is Target.Message, "${option.label}: no hand lays down $laid")
            val found = (0..LINES).mapNotNull { argumentMessage(frame, laid.thread, it) }
            assertEquals(1, found.count { laid.fragment in it.fragment }, "${option.label}: he has to find $laid")
        }
    }

    private fun walk(answer: (Step, Int) -> Step): World {
        var step = Vm.run(pack, World.start(inputs.title, pack))
        while (step.world.status == Status.RUNNING) {
            val block = step.block
            step = if (block is Block.NeedsChoice) answer(step, block.interaction) else apply(step.world, Input.Send)
        }
        assertEquals(Status.ENDED, step.world.status)
        return step.world
    }

    private fun apply(
        world: World,
        input: Input,
    ): Step = assertNotNull(Vm.apply(pack, world, input).getOrNull(), "$input")

    private fun asked(question: Int): String = pack.interactions[question].prompt

    private companion object {
        const val NEVER = 0
        const val OPTIONS = 2
        const val MISSES = 3
        const val SEEDS = 5L
        const val LINES = 99
    }
}
