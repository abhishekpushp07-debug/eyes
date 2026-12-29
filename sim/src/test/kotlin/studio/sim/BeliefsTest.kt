package studio.sim

import org.junit.Test
import studio.engine.vm.Input
import studio.engine.world.SeasonState
import studio.engine.world.World
import studio.kernel.Rng
import studio.kernel.SeasonId
import studio.kernel.StoryDate
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.OptionDef
import studio.script.model.ir.PackHeader
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** Real evenings end in the question, robots answer it, and the counts are read from what the save would keep. */
internal class BeliefsTest {
    private val title = LocalSimulation.three.title
    private val packs = listOf(FIRST, FIRST.inc()).map(::evening)
    private val beliefs = Beliefs(packs)

    @Test
    fun fourAnswersShowNothingAndFiveShowOneLine() {
        val five = List(FIVE) { player(TARN) }
        assertEquals(emptyList(), beliefs.lines(five.drop(FIRST)))
        assertEquals(listOf("Episode 1: 5 answered. Tarn 5"), beliefs.lines(five))
    }

    /** Nine played on the first evening and four of them on the second. Nothing says that there was a second. */
    @Test
    fun anEveningThatTooFewAnsweredIsNotNamed() {
        val players = List(FOUR) { player(TARN, WICK) } + List(FOUR) { player(WICK) } + player(NOBODY)
        assertEquals(listOf("Episode 1: 9 answered. Tarn 4, Wick 4, Nobody yet 1"), beliefs.lines(players))
        val both = players + player(NOBODY, NOBODY)
        val second = beliefs.lines(both).last()
        assertEquals("Episode 2: 5 answered. Wick 4, Nobody yet 1", second)
    }

    /** The question before it is nobody's suspicion, and whoever was never asked is not among those who answered. */
    @Test
    fun onlyTheQuestionOfTheNightCounts() {
        val counts = beliefs.of(List(FIVE) { player(TARN) } + SeasonState()).getValue(FIRST)
        assertEquals(FIVE, counts.players)
        assertEquals(listOf("Tarn"), counts.answers)
        assertFalse(beliefs.lines(List(FIVE) { player(TARN) }).any { "Yes" in it })
    }

    @Test
    fun aHundredRobotsGiveOneLineAnEveningAndNoneOfThemIsInIt() {
        val seasons = List(ROBOTS) { seed -> player(Random(), Random(), seed = seed.toLong()) }
        val lines = beliefs.lines(seasons)
        assertEquals(packs.size, lines.size)
        for ((line, counts) in lines.zip(beliefs.of(seasons).values)) {
            assertEquals(ROBOTS, counts.answers.sumOf(counts::of), line)
            assertTrue(Regex("""Episode \d: 100 answered\. (\D+ \d+(, )?)+""").matches(line), line)
        }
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
    }
}
