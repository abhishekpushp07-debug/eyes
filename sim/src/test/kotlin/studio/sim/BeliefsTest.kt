package studio.sim

import org.junit.Test
import studio.engine.vm.Input
import studio.engine.world.SeasonState
import studio.engine.world.World
import studio.kernel.Rng
import studio.kernel.SeasonId
import studio.kernel.SourceRef
import studio.kernel.StoryDate
import studio.script.compiler.lower.LoweredEpisode
import studio.script.compiler.lower.OpSourceMap
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.OptionDef
import studio.script.model.ir.PackHeader
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

/** Real evenings end in the question, robots answer it, and the counts are read from what the save would keep. */
internal class BeliefsTest {
    private val title = LocalSimulation.three.title
    private val packs = listOf(FIRST, FIRST.inc()).map(::evening)

    @Test
    fun fourAnswersShowNothingAndFiveShowOneLine() {
        val five = List(FIVE) { player(TARN) }
        assertEquals(listOf(null, null), lines(five.drop(FIRST)))
        assertEquals(listOf("5 answered. Tarn 5", null), lines(five))
    }

    /** Nine played on the first evening and four of them on the second. Nothing says so on the second. */
    @Test
    fun anEveningThatTooFewAnsweredIsNotNamed() {
        val players = List(FOUR) { player(TARN, WICK) } + List(FOUR) { player(WICK) } + player(NOBODY)
        assertEquals(listOf("9 answered. Tarn 4, Wick 4, Nobody yet 1", null), lines(players))
        assertEquals("5 answered. Wick 4, Nobody yet 1", lines(players + player(NOBODY, NOBODY)).last())
    }

    /** The question before it is nobody's suspicion, and whoever was never asked is not among those who answered. */
    @Test
    fun onlyTheQuestionOfTheNightCounts() {
        assertEquals("5 answered. Tarn 5", lines(List(FIVE) { player(TARN) } + SeasonState()).first())
    }

    @Test
    fun aHundredRobotsGiveTheWriterOneLineAnEveningAndNoneOfThemIsInIt() {
        val episodes =
            packs.map {
                LoweredEpisode(
                    it,
                    OpSourceMap(it.ops.map { SourceRef("night.txt", FIRST, FIRST) }),
                )
            }
        val page =
            SimReport.markdown(
                Playtest(title, episodes, emptyList()).run(ROBOTS, SEED),
                SimRequest(title.manifest.id.value, ROBOTS, SEED, episode = null),
                packs.indices.toList(),
            )
        val lines = page.lines().filter { "suspect" in it }
        assertEquals(packs.size, lines.size)
        for (line in lines) {
            val counts = checkNotNull(LINE.matchEntire(line)) { line }.groupValues[FIRST]
            assertEquals(ROBOTS, counts.split(", ").sumOf { it.substringAfterLast(' ').toInt() }, line)
        }
    }

    private fun lines(players: List<SeasonState>): List<String?> =
        packs.mapIndexed { index, pack ->
            Beliefs(pack).also { evening -> players.forEach { evening.record(it.results.getOrNull(index)) } }.line()
        }

    private fun player(vararg names: Int): SeasonState =
        player(*names.map { name -> Naming(name) }.toTypedArray(), seed = SEED)

    private fun player(
        vararg evenings: Policy<Input>,
        seed: Long,
    ): SeasonState =
        evenings.foldIndexed(SeasonState()) { index, season, policy ->
            val pack = packs[index]
            val start = World.start(title, pack, season.carryFor(index.inc()), seed)
            val run = VmRun(pack).play(start, policy, Rng(seed).fork("$index"))
            season.record(assertNotNull(run.world.result))
        }

    private fun evening(episode: Int): EpisodePack {
        val chat =
            OpContext.InThread(
                title.cast.threads
                    .first()
                    .id,
            )
        val names = listOf("Tarn", "Wick", "Nobody yet").map { OptionDef(it) }
        val questions =
            listOf(
                InteractionDef(Presentation.CARD, null, Resolution.COMMIT, "Tired?", null, listOf(OptionDef("Yes"))),
                InteractionDef(Presentation.CARD, "night", Resolution.COMMIT, "Whom?", null, names),
            )
        val ops = listOf(Op.Enter(chat)) + questions.indices.map { Op.Ask(it) } + Op.Lock("End", true)
        val date = StoryDate(YEAR, episode, episode)
        return EpisodePack(PackHeader(title.manifest.id, SeasonId("s1"), episode, "", date, ""), ops, questions)
    }

    /** Whoever plays knows whom he names. The other question has only one way. */
    private class Naming(
        private val name: Int,
    ) : Policy<Input> {
        override fun choose(
            moves: List<Move<Input>>,
            history: List<Input>,
            rng: Rng,
        ): Move<Input> = moves.firstOrNull { it.input == Input.Choose(FIRST, name) } ?: moves.single()
    }

    private companion object {
        const val TARN = 0
        const val WICK = 1
        const val NOBODY = 2
        const val FIRST = 1
        const val FOUR = 4
        const val FIVE = 5
        const val ROBOTS = 100
        const val YEAR = 2030
        const val SEED = 1L
        val LINE = Regex("""- \*\*Whom they suspect\*\* 100 answered\. ((\D+ \d+(, )?)+)""")
    }
}
