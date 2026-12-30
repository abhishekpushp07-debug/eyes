package studio.script.compiler.check

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Test
import studio.kernel.ContactId
import studio.kernel.FlagExpr
import studio.kernel.FlagId
import studio.kernel.PinId
import studio.kernel.ProblemCode
import studio.kernel.Rng
import studio.kernel.SeasonId
import studio.kernel.StoryDate
import studio.kernel.TitleId
import studio.script.model.ir.Body
import studio.script.model.ir.ChoiceResult
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.GrantMode
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.OptionDef
import studio.script.model.ir.PackHeader
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.story.EndingTable
import studio.script.model.story.FieldBrief
import studio.script.model.story.FieldScene
import studio.script.model.story.FieldTable
import studio.script.model.story.FieldTruth
import studio.script.model.story.Order
import studio.testkit.Props
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

private val player = ContactId("me")
private val other = ContactId("one")

private class Dice(
    private var rng: Rng,
) {
    fun below(bound: Int): Int = rng.nextInt(bound).let { (value, next) -> value.also { rng = next } }

    fun <T> of(items: List<T>): T = items[below(items.size)]
}

private fun pack(
    episode: Int,
    ops: List<Op>,
    questions: List<InteractionDef>,
    direction: Map<String, JsonObject> = emptyMap(),
    tables: Map<String, JsonObject> = emptyMap(),
) = EpisodePack(
    PackHeader(TitleId("small"), SeasonId("s1"), episode, "Small", StoryDate(YEAR, FIRST, FIRST), "Small"),
    ops,
    questions,
    direction = direction,
    tables = tables,
)

/** Two or three flat branches, one or two questions of every kind, pins that come or lie there, in no sensible order. */
private class Draw(
    private val dice: Dice,
    private val episode: Int,
) {
    private val ops = mutableListOf<Op>(Op.Enter(OpContext.InScene))
    private val questions = mutableListOf<InteractionDef>()
    private val direction = mutableMapOf<String, JsonObject>()

    fun season(): EpisodePack {
        repeat(PARTS) {
            if (dice.below(PAIR) == NONE) line() else branch()
        }
        ops.add(end)
        val closing =
            questions.map {
                with(
                    it,
                ) { InteractionDef(present, tool, resolve, prompt, anchor, options, until(it)) }
            }
        return pack(episode, ops.toList(), closing, direction)
    }

    private fun until(def: InteractionDef): Int? {
        if (def.resolve != Resolution.OPTIONAL && def.resolve != Resolution.PATIENCE) return null
        val at = ops.indexOfFirst { it is Op.Ask && questions[it.interaction] === def }
        return (at + FIRST + dice.below(ops.size - at)).takeIf { it < ops.size }
    }

    private fun branch() {
        val flags = FLAGS.filter { dice.below(PAIR) == NONE }.ifEmpty { FLAGS.take(FIRST) }.take(PAIR)
        val expr = FlagExpr(flags.map { FlagExpr.Term(it, dice.below(PAIR) == NONE) })
        val at = ops.size
        ops.add(Op.JumpUnless(expr, at))
        repeat(FIRST + dice.below(PAIR)) { line() }
        ops[at] = Op.JumpUnless(expr, ops.size)
    }

    private fun line() {
        when (dice.below(LINES)) {
            NONE -> ops.add(Op.Say(other, Body.Text("A line")))
            FIRST -> ops.add(Op.Say(player, Body.Text("His line")))
            PAIR -> grant()
            else -> ask()
        }
    }

    private fun grant() {
        val mode = dice.of(GrantMode.entries)
        if (mode == GrantMode.MANUAL && dice.below(PAIR) == NONE) {
            direction["pin.${ops.size}"] =
                JsonObject(mapOf("until" to JsonPrimitive(ops.size + FIRST + dice.below(PARTS))))
        }
        ops.add(Op.Grant(dice.of(PINS), mode))
    }

    private fun ask() {
        if (questions.size == PAIR) return
        val present = dice.of(listOf(Presentation.CARD, Presentation.PROOF))
        val options =
            List(PAIR + dice.below(PAIR)) { number ->
                val result = if (number == NONE) ChoiceResult.RIGHT else dice.of(ChoiceResult.entries)
                val flags = FLAGS.filter { dice.below(FLAGS.size) == NONE }
                OptionDef("Option $number", result = result, flags = flags)
            }
        ops.add(Op.Ask(questions.size))
        questions.add(InteractionDef(present, null, dice.of(Resolution.entries), "Question", null, options))
    }
}

/** One question whose options set one flag each. An empty name sets nothing. */
private fun question(vararg flags: String): InteractionDef {
    val options = flags.map { OptionDef("Take $it", flags = listOf(it).filter(String::isNotEmpty).map(::FlagId)) }
    return InteractionDef(Presentation.CARD, null, Resolution.COMMIT, "Which?", null, options)
}

internal class RoadsTest {
    private fun roads(
        season: List<EpisodePack>,
        watched: Collection<Fact>,
    ): Roads = assertNotNull(Roads.of(season, watched, player).getOrNull())

    private fun compare(dice: Dice): Int {
        val season = List(PAIR) { Draw(dice, it.inc()).season() }
        val places = season.flatMap { pack -> pack.ops.indices.map { Fact.Passed(pack.header.episode, it) } }
        val options =
            season.flatMap { pack ->
                pack.interactions.flatMapIndexed {
                    question,
                    def,
                    ->
                    def.options.indices.map { Fact.Chose(EndingTable.Settled(pack.header.episode, question, it)) }
                }
            }
        val facts = FLAGS.map(Fact::Flagged) + PINS.map(Fact::Held) + places + options
        val watched = List(WATCHED) { dice.of(facts) }.toSet()
        val roads = roads(season, watched)
        val hand = HandWalk(season, player).run()
        for (place in watched.filterIsInstance<Fact.Passed>()) {
            val expected =
                hand.seen[place.episode to place.op]
                    .orEmpty()
                    .map { it.facts(watched) }
                    .toSet()
            assertEquals(expected, roads.at(place).map { it.facts }.toSet(), "before $place of $season")
        }
        val ends = roads.end
        assertEquals(hand.ends.map { it.facts(watched) }.toSet(), ends.map { it.facts }.toSet(), "at the end")
        assertEquals(ends.size, ends.distinctBy { it.facts }.size)
        for (road in ends) {
            val told = HandWalk(season, player, road.turns).run().ends.map { it.facts(watched) }
            assertTrue(road.facts in told, "$road is not a road of $season")
        }
        return ends.size
    }

    @Test
    fun theWalkFindsExactlyTheRoadsThatARecursionFinds() {
        var several = NONE
        Props.forAll(runs = SEASONS) { rng -> if (compare(Dice(rng)) > PAIR) several++ }
        assertTrue(several > SEASONS / LINES, "only $several seasons had three roads or more")
    }

    @Test
    fun aRoadThatNoAnswerOpensIsNotInvented() {
        val branch = FlagExpr(listOf(FlagExpr.Term(FlagId("A"), false)))
        val season =
            listOf(
                pack(FIRST, listOf(Op.Ask(NONE), end), listOf(question("A", "B"))),
                pack(PAIR, listOf(Op.JumpUnless(branch, PAIR), Op.Ask(NONE), end), listOf(question("C"))),
            )
        val roads = roads(season, FLAGS.map(Fact::Flagged)).end
        val named = roads.associate { road -> road.facts.map { (it as Fact.Flagged).flag.value } to road.turns }
        val first = Turn(FIRST, NONE, NONE)
        assertEquals(mapOf(listOf("A", "C") to listOf(first), listOf("B") to listOf(first.copy(option = FIRST))), named)
        assertEquals(branch, season.guards(Fact.Flagged(FlagId("C"))).single())
        assertEquals(listOf(null, branch, null), season.last().let { pack -> pack.ops.indices.map(pack::guard) })
    }

    /** The flags at every end of one evening with one question. */
    private fun ends(
        asked: InteractionDef,
        vararg clock: Pair<String, Int>,
        scene: FieldScene? = null,
    ): Set<String> {
        val fields = FieldTable(listOfNotNull(scene).associateBy { NONE })
        val tables = mapOf(FieldTable.TABLE.name to FieldTable.TABLE.encode(fields)).filter { scene != null }
        return ends(pack(FIRST, listOf(Op.Ask(NONE), end), listOf(asked), clock(*clock), tables))
    }

    private fun ends(evening: EpisodePack): Set<String> =
        roads(listOf(evening), FLAGS.map(Fact::Flagged)).end.mapTo(mutableSetOf()) { road ->
            road.facts.joinToString("") { (it as Fact.Flagged).flag.value }
        }

    private fun clock(vararg fields: Pair<String, Int>) =
        mapOf("choice.0" to JsonObject(fields.associate { (key, at) -> key to JsonPrimitive(at) }))

    /** One option that is right and sets A, one that is wrong and sets B. */
    private fun rightOrWrong(
        present: Presentation,
        resolve: Resolution,
    ): InteractionDef {
        val results = listOf(ChoiceResult.RIGHT, ChoiceResult.WRONG)
        val options =
            question("A", "B").options.zip(results) { option, result ->
                OptionDef(option.label, result = result, flags = option.flags)
            }
        return InteractionDef(present, null, resolve, "Which?", null, options)
    }

    /** The engine takes the option that the clock names and closes the question, though a miss is asked again otherwise. */
    @Test
    fun aMissThatTheClockTakesIsTheLastWord() {
        val asked = rightOrWrong(Presentation.CARD, Resolution.RETRY)
        val clock = "deadline" to LIMIT
        assertEquals(setOf("A", "AB"), ends(asked))
        assertEquals(setOf("A", "AB"), ends(asked, clock, "onTimeout" to NONE))
        assertEquals(setOf("A", "AB", "B"), ends(asked, clock, "onTimeout" to FIRST))
        assertEquals(setOf("A", "AB", "B", ""), ends(asked, clock))
        // An examined phone is taken away when its minutes are spent. No deadline stands at the question (P58.17).
        assertEquals(setOf("A", "AB", "B"), ends(asked, "onTimeout" to FIRST))
    }

    /** The engine starts no clock without a second on it, so nothing ends such a question but he himself. */
    @Test
    fun aClockWithoutASecondNeverRuns() {
        val asked = rightOrWrong(Presentation.CARD, Resolution.RETRY)
        for (seconds in listOf(NONE, -FIRST)) assertEquals(setOf("A", "AB"), ends(asked, "deadline" to seconds))
    }

    /** With a proof the wrong paper leaves no flag, but the clock takes the option itself, with all that it sets. */
    @Test
    fun theClockTakesTheWrongPaperToo() {
        val asked = rightOrWrong(Presentation.PROOF, Resolution.RETRY)
        assertEquals(setOf("A", ""), ends(asked))
        assertEquals(setOf("A", ""), ends(asked, "deadline" to LIMIT))
        assertEquals(setOf("A", "B", ""), ends(asked, "deadline" to LIMIT, "onTimeout" to FIRST))
        assertEquals(setOf("A", "B", ""), ends(asked, "onTimeout" to FIRST))
    }

    /** The session lets time run out only for the question that the story waits for. */
    @Test
    fun aQuestionThatNobodyWaitsForHasNoClock() {
        val asked = rightOrWrong(Presentation.PROOF, Resolution.OPTIONAL)
        val evening = pack(FIRST, listOf(Op.Ask(NONE), Op.Say(player, Body.Text("His line")), end), listOf(asked))
        assertEquals(setOf("A", ""), ends(evening))
        val late = clock("deadline" to LIMIT, "onTimeout" to FIRST)
        assertEquals(setOf("A", ""), ends(pack(FIRST, evening.ops, evening.interactions, late)))
    }

    /** He may set a proof aside and give it later. No clock runs there: what silence brings comes at once or never. */
    @Test
    fun aProofThatHeSetAsideHasNoClockAnyMore() {
        val asked = rightOrWrong(Presentation.PROOF, Resolution.PATIENCE)
        val silent = FlagExpr(listOf(FlagExpr.Term(FlagId("B"), negated = true)))
        val ops =
            listOf(
                Op.Ask(NONE),
                Op.JumpUnless(silent, PAIR.inc()),
                Op.Ask(FIRST),
                Op.Say(player, Body.Text("His line")),
                end,
            )
        val late = clock("deadline" to LIMIT, "onTimeout" to FIRST)
        assertEquals(setOf("AC", "B", "C"), ends(pack(FIRST, ops, listOf(asked, question("C")), late)))
    }

    /** Whoever sends nobody to the gate has decided too: the option of silence, and never a road without any flag. */
    @Test
    fun inAFieldSilenceIsAnOrder() {
        val brief = FieldBrief.Raid("yard", mapOf("gate" to "Gate"), listOf(unit))
        val scene = FieldScene(brief, FieldTruth.Raid(listOf(FieldTruth.Runner("He", FIRST, listOf("gate"), FIRST))))
        val orders = mapOf("A" to listOf(Order.Move("gate", unit.id)), "B" to emptyList())
        val options =
            orders.map { (flag, moves) ->
                OptionDef("Take $flag", targets = listOf(Order(moves).target()), flags = listOf(FlagId(flag)))
            }
        val asked = InteractionDef(Presentation.CARD, null, Resolution.COMMIT, "Where?", null, options)
        assertEquals(setOf("A", "B"), ends(asked, "deadline" to LIMIT, scene = scene))
        assertEquals(setOf("A", "B", ""), ends(asked, "deadline" to LIMIT), "an ordinary question may pass")
        // The option that the writer names goes before the order that nobody gave.
        val again = InteractionDef(asked.present, null, Resolution.RETRY, "Where?", null, options.map(::wrongWithB))
        assertEquals(setOf("A", "AB", "B"), ends(again, "deadline" to LIMIT, scene = scene))
        assertEquals(setOf("A", "AB"), ends(again, "deadline" to LIMIT, "onTimeout" to NONE, scene = scene))
    }

    private fun wrongWithB(option: OptionDef): OptionDef {
        val result = if (FlagId("B") in option.flags) ChoiceResult.WRONG else ChoiceResult.RIGHT
        return OptionDef(option.label, targets = option.targets, result = result, flags = option.flags)
    }

    @Test
    fun tooManyRoadsAreSaidAloud() {
        val free = List(LIMIT) { question("F$it", "") }
        val season = listOf(pack(FIRST, free.indices.map(Op::Ask) + end, free))
        val watched = free.indices.map { Fact.Flagged(FlagId("F$it")) }
        val problem = Roads.of(season, watched, player, limit = LIMIT).problemsOrEmpty().single()
        assertEquals(ProblemCode.STORY_RULE_FAILED, problem.code)
        assertTrue("Not proven" in problem.message)
        assertEquals(FIRST shl LIMIT, roads(season, watched).end.size)
    }
}

private val end = Op.Lock("End", true)
private val FLAGS = listOf("A", "B", "C", "D").map(::FlagId)
private val unit = FieldBrief.Unit("one", "One", FIRST, mapOf("gate" to FIRST))
private val PINS = listOf("P1", "P2").map(::PinId)
private const val YEAR = 2030
private const val NONE = 0
private const val FIRST = 1
private const val PAIR = 2
private const val PARTS = 5
private const val LINES = 5
private const val WATCHED = 7
private const val SEASONS = 600
private const val LIMIT = 6
