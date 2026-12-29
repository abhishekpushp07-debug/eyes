package studio.script.compiler.road

import studio.kernel.FlagId
import studio.kernel.Rng
import studio.script.model.ir.EpisodePack
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

/** A script line is one operation: `ask` with its options, `if A-B > 4`, `go 7`, `end` or `-`. */
internal class RoadsTest {
    @Test
    fun aRoadNamesOnlyTheAnswersThatMatter() {
        val season = season("ask A | -, ask X | Y, if X > 4, -, if A > 6, ask B | -, end")
        val road = season.find(facts("B")) { it.size == ONE }
        assertEquals("1.0=0 1.2=0", road.text())
    }

    @Test
    fun whatOneAnswerDeniesNoRoadHas() {
        val season = season("ask A | B, ask C | -, end", "if A > 2, ask D | -, end")
        assertEquals("nowhere", season.find(facts("A", "B")) { it.size == PAIR }.text())
        assertEquals("nowhere", season.find(facts("B", "D")) { it.size == PAIR }.text())
        assertEquals("1.0=0 2.0=0", season.find(facts("A", "D")) { it.size == PAIR }.text())
        assertEquals("1.0=0 2.0=1", season.find(facts("A", "D")) { it == facts("A") }.text())
    }

    @Test
    fun aQuestionThatMayBeLeftIsLeftWhenThatIsTheRoad() {
        val season = season("optional A | B, -, ask C | D, end")
        assertEquals("1.0=", season.find(facts("A", "B")) { it.isEmpty() }.text())
        assertEquals("nowhere", season("ask A | B, end").find(facts("A", "B")) { it.isEmpty() }.text())
    }

    /** It is answered after the guard that would have taken him past the second question. */
    @Test
    fun anAnswerCanComeLate() {
        val season = season("optional A | -, if -A > 3, ask B | -, end")
        assertEquals("1.0= 1.0=0@2 1.1=0", season.find(facts("A", "B")) { it.size == PAIR }.text())
    }

    @Test
    fun whatWasSetAsideIsAnsweredOnceAndNotAfterItsTime() {
        assertEquals("nowhere", season("optional A | B, -, end").find(facts("A", "B")) { it.size == PAIR }.text())
        val late = "if -A > 3, ask B | -, end"
        assertEquals("nowhere", season("optional A | - ~2, $late").find(facts("A", "B")) { it.size == PAIR }.text())
        assertEquals(
            "1.0= 1.0=0@2 1.1=0",
            season("optional A | - ~3, $late").find(facts("A", "B")) { it.size == PAIR }.text(),
        )
    }

    /** Twenty questions about one thing, all over, leave two states and not a million. */
    @Test
    fun whatIsOverLeavesNoTrace() {
        val script = List(MANY) { "optional A | - ~${it.inc()}" }.joinToString() + ", ask B | -, end"
        val goal = Goal(ONE, facts = facts("A", "B")) { it == facts("B") }
        assertIs<Finding.Road>(Roads(season(script), limit = MANY * FEW).find(goal))
    }

    @Test
    fun aMissLeavesItsMarkBeforeTheRightAnswer() {
        val season = season("retry !A | !B | C, end")
        assertEquals("1.0=0,1,2", season.find(facts("A", "B", "C")) { it.size == ONE + PAIR }.text())
        assertEquals("nowhere", season.find(facts("A", "C")) { it == facts("A") }.text())
    }

    /** Every search is held against a player who tries everything, in seasons nobody would write. */
    @Test
    fun theProofAgreesWithTryingEverything() {
        var random = Rng(SEED)

        fun draw(bound: Int): Int = random.nextInt(bound).also { random = it.second }.first
        var found = NONE
        repeat(ROUNDS) {
            val packs = List(PAIR) { episode -> scribble(episode.inc(), ::draw) }
            val wanted = FLAGS.filter { draw(PAIR) == NONE }.mapTo(mutableSetOf<Fact>()) { Fact.Holds(it) }
            val inside = draw(packs.last().ops.size)
            val passed = Fact.Passed(ONE, draw(packs.first().ops.size))
            val truth = wanted.filterTo(mutableSetOf()) { draw(PAIR) == NONE }
            if (draw(PAIR) == NONE) truth += passed
            val goal =
                Goal(PAIR, inside.takeIf { draw(PAIR) == NONE }, wanted + passed) { it == truth }
            val everything = Player(packs, goal).roads()
            when (val finding = Roads(packs).find(goal)) {
                is Finding.Road -> {
                    found++
                    val same = everything.filter { it.follows(finding.picks) }
                    assertTrue(same.isNotEmpty() && same.all { it.reaches }, "$finding")
                }

                else -> {
                    assertEquals(Finding.Nowhere, finding)
                    assertTrue(everything.none { it.reaches })
                }
            }
        }
        assertTrue(found in ROUNDS / FEW..ROUNDS - ROUNDS / FEW, "$found of $ROUNDS")
    }

    @Test
    fun aSearchThatIsCutOffSaysSo() {
        val pack = pack(ONE, "ask A | -, ask B | -, ask C | -, end")
        val goal = Goal(ONE, facts = facts("A", "B", "C")) { it.size == ONE }
        assertEquals(Finding.Unknown, Roads(listOf(pack), limit = PAIR).find(goal))
        assertIs<Finding.Road>(Roads(listOf(pack)).find(goal))
    }

    private fun Finding.text(): String =
        when (this) {
            is Finding.Road -> {
                picks.joinToString(" ") { pick ->
                    val late = picks.first { it.interaction == pick.interaction && it.episode == pick.episode } != pick
                    "${pick.episode}.${pick.interaction}=${pick.options.joinToString(",")}" +
                        if (late) "@${pick.at}" else ""
                }
            }

            else -> {
                toString().lowercase()
            }
        }

    private fun season(vararg scripts: String) = scripts.mapIndexed { index, script -> pack(index.inc(), script) }

    private fun List<EpisodePack>.find(
        facts: Set<Fact>,
        test: (Set<Fact>) -> Boolean,
    ) = Roads(this).find(Goal(size, facts = facts, test = test))

    private fun facts(vararg flags: String): Set<Fact> = flags.mapTo(mutableSetOf()) { Fact.Holds(FlagId(it)) }
}

/** Six lines nobody would write: guards and jumps of any reach, two questions of any kind, flags of four names. */
private fun scribble(
    episode: Int,
    draw: (Int) -> Int,
): EpisodePack {
    val asks = setOf(draw(LINES), draw(LINES))

    fun flag() = FLAGS[draw(FLAGS.size)].value

    fun line(at: Int): String {
        val ahead = at + ONE + draw(LINES - at)
        val until = listOf("", " ~$ahead")[draw(PAIR)]
        val questions =
            listOf(
                "ask ${flag()} | ${flag()} | -",
                "timed ${flag()} | ${flag()}",
                "optional ${flag()} | ${flag()}$until",
                "retry !${flag()} | !- | ${flag()} | -",
                "proof !- | ${flag()}$until",
            )
        val others =
            listOf("if ${flag()} > $ahead", "if -${flag()} > $ahead", "if -${flag()} > $ahead", "go $ahead", "end", "-")
        return if (at in asks) questions[draw(questions.size)] else others[draw(others.size)]
    }
    return pack(episode, List(LINES, ::line).joinToString() + ", end")
}

private const val NONE = 0
private const val ONE = 1
private const val PAIR = 2
private const val FEW = 20
private const val MANY = 20
private const val SEED = 74L
private const val ROUNDS = 1_500
private const val LINES = 6
private val FLAGS = listOf("A", "B", "C", "D").map(::FlagId)
