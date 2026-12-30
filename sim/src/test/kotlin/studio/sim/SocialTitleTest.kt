package studio.sim

import org.junit.Rule
import org.junit.rules.TemporaryFolder
import studio.engine.vm.Block
import studio.engine.vm.Input
import studio.engine.vm.Vm
import studio.engine.world.Carry
import studio.engine.world.Item
import studio.engine.world.World
import studio.kernel.AssetId
import studio.kernel.PinId
import studio.kernel.ProblemCode
import studio.kernel.Rng
import studio.kernel.ThreadId
import studio.script.compiler.emit.Emitter
import studio.script.compiler.read.ManifestReader
import studio.script.model.ir.Body
import studio.script.model.ir.Moment
import studio.script.model.pack.TitlePack
import studio.testkit.Fixtures
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** The small title that lives in public, played by thousands who do as they like, by one who keeps nothing and by one who stops the clip. */
@Suppress("MagicNumber") // Frames and episodes of the small title.
internal class SocialTitleTest {
    @get:Rule
    val temp = TemporaryFolder()
    private val folder = Fixtures.repoRoot().resolve("titles/_fixtures/p63")
    private val episodes by lazy {
        val read = DevelopmentInputs.read(folder)
        assertNotNull(read.getOrNull(), read.problemsOrEmpty().toString())
    }
    private val title: TitlePack by lazy {
        val out = temp.newFolder().toPath()
        val emitted = Emitter.emit(assertNotNull(ManifestReader.read(folder).getOrNull()), out)
        val unknown = emitted.problemsOrEmpty().filter { it.code != ProblemCode.ASSET_MISSING }
        assertEquals(emptyList(), unknown.map { it.message }, "The clip is a placeholder, everything else is there")
        assertNotNull(CompiledInputs.read(out.resolve("p63")).getOrNull()).title
    }

    @Test
    fun everyRunEndsAndMeetsEveryAnswerRightAndWrong() {
        val result = Playtest(title, episodes, emptyList()).run(RUNS, SEED)
        val stops = result.report.stops.map { stops -> stops.filterValues { it > 0 } }
        assertEquals(List(episodes.size) { mapOf(Stop.ENDED to RUNS) }, stops)
        assertEquals(SimulationFailures(), result.failures)
        for ((episode, visits) in episodes.zip(result.report.visits)) {
            for ((question, def) in episode.pack.interactions.withIndex()) {
                val picked = def.options.indices.map { visits[OptionKey(question, it)] ?: 0 }
                assertTrue(picked.all { it >= OFTEN }, "${def.prompt} $picked")
                System.out.appendLine("${def.prompt} $picked")
            }
        }
        val asked = episodes.flatMap { it.pack.interactions }.filter { it.prompt != "Reply" }
        assertEquals(
            QUESTIONS,
            asked.count { def ->
                def.options
                    .map { it.result }
                    .toSet()
                    .size > 1
            },
        )
        for ((episode, reached) in episodes.zip(result.report.ops)) {
            assertEquals(
                emptyList(),
                episode.pack.ops.indices
                    .filterNot(reached::get),
                "Both endings are met",
            )
        }
    }

    @Test
    fun whoeverKeepsNothingAnswersAllThreeAndReachesTheEnd() {
        val played = season { _, _ -> null }
        assertEquals(setOf("P03", "P04", "P05"), played.last().held(), "The list went with the story")
        assertEquals(QUESTIONS, played.sumOf { it.right() }, "He can walk past a question, but he need not")
    }

    /** The question of the morning has the clock in the clip as its first answer. He has it from one picture and from nothing else. */
    @Test
    fun oneKeptPictureAnswersInTheMorning() {
        for ((frame, right) in listOf(283 to false, 284 to true, 292 to true, 293 to false)) {
            val shown = Input.Present(0, PinId("P07"))
            val played = season { world, moves -> world.stopped(frame) ?: shown.takeIf { it in moves } }
            val morning = played.last()
            assertEquals(right, "P07" in morning.held(), "$frame")
            assertEquals(right, shown in morning.journal, "$frame")
            assertEquals(QUESTIONS, played.sumOf { it.right() }, "$frame: without it the till roll says the same")
        }
    }

    private fun World.stopped(frame: Int): Input? {
        val page = ThreadId("page")
        val reel = threads[page]?.items?.find { (it as? Item.Bubble)?.body == Body.Text("Closing the counter.") }
        if (reel == null || inventory.playerPins.isNotEmpty() || episode.episode > 1) return null
        return Input.SavePin(page, reel.seq, Moment(AssetId("counter"), frame))
    }

    private fun Evening.right() = assertNotNull(world.result).stats.proofsRight

    private fun Evening.held() =
        world.inventory.pins.keys
            .map { it.value }
            .toSet()

    /** Both evenings by somebody who answers right and accepts no offer. [touch] is what he keeps by himself, which the robots never do. */
    private fun season(touch: (World, List<Input>) -> Input?): List<Evening> {
        var carry = Carry()
        return episodes.map { (pack) ->
            val journal = mutableListOf<Input>()
            var step = Vm.run(pack, World.start(title, pack, carry))
            while (step.block != Block.Ended) {
                val moves = VmMoves.valid(pack, step, Rng(SEED), title.manifest.vocab)
                val offered = moves.filter { it.kind != MoveKind.CLAIM }.ifEmpty { moves }
                val input =
                    touch(step.world, moves.map { it.input })
                        ?: FirstRight<Input>().choose(offered, journal, Rng(SEED)).input
                step = assertNotNull(Vm.apply(pack, step.world, input).getOrNull(), "$input after $journal")
                assertTrue(step.block != Block.Faulted && journal.size < RUNS, "$journal")
                journal += input
            }
            carry = assertNotNull(step.world.result).carry
            Evening(step.world, journal)
        }
    }

    private class Evening(
        val world: World,
        val journal: List<Input>,
    )

    private companion object {
        const val RUNS = 2000
        const val SEED = 63L
        const val OFTEN = 50
        const val QUESTIONS = 3
    }
}
