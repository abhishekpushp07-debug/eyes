package studio.sim

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import studio.engine.world.Carry
import studio.engine.world.World
import studio.kernel.FlagExpr
import studio.kernel.FlagId
import studio.kernel.Rng
import studio.script.compiler.lower.LoweredEpisode
import studio.script.compiler.lower.OpSourceMap
import studio.script.compiler.report.BranchMap
import studio.script.compiler.report.Road
import studio.script.model.ir.Body
import studio.script.model.ir.ChoiceResult
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The map is worked out from the script alone. Here the engine plays, and the two must agree. */
@Suppress("MagicNumber")
internal class BranchRoadsTest {
    private val data = LocalSimulation.mini
    private val player = World.start(data.title, data.episodes.first()).player

    @Test
    fun ofRandomSmallSeasonsTheOpenRoadsAreExactlyThoseTheEngineFinds() {
        var closed = 0
        repeat(300) { seed ->
            val dice = Dice(Rng(seed.toLong()))
            val season = LocalPacks.mini.map { Draft(dice, it).episode() }
            val map = BranchMap.of(season, player = player)
            assertEquals(played(season), map.roads.filter { it.open }.mapTo(mutableSetOf(), ::key), "seed $seed")
            closed += map.roads.count { !it.open }
        }
        assertTrue(closed > 100, "too few closed roads to prove anything: $closed")
    }

    /** Questions that stay open, proofs that are put aside, and clocks that run out with an answer or without one. */
    @Test
    fun soTheyAreWhereNobodyHasToAnswerInTime() {
        val asked = mutableMapOf<String, Int>()
        repeat(600) { seed ->
            val dice = Dice(Rng(seed.toLong()))
            val season = LocalPacks.mini.map { Draft(dice, it, plain = false).episode() }
            val map = BranchMap.of(season, player = player)
            assertEquals(played(season), map.roads.filter { it.open }.mapTo(mutableSetOf(), ::key), "seed $seed")
            season.flatMap { it.pack.interactions }.forEach { ask ->
                asked.merge("${ask.present} ${ask.resolve}${if (ask.closesAt == null) "" else " closes"}", 1, Int::plus)
            }
            season.flatMap { it.pack.direction.values }.forEach { asked.merge("${it.keys}", 1, Int::plus) }
        }
        assertEquals(8, asked.size, "$asked")
        assertTrue(asked.values.all { it > 100 }, "too few of a kind to prove anything: $asked")
    }

    @Test
    fun everyRoadOfMiniIsOpen() {
        val map = BranchMap.of(LocalPacks.mini)
        assertEquals(played(LocalPacks.mini), map.roads.mapTo(mutableSetOf(), ::key))
        assertTrue(map.roads.all { it.open })
    }

    @Test
    fun noRoadThatTheRobotPlaysInALongSeasonIsCalledClosed() {
        val season = LocalPacks.season
        val map = BranchMap.of(season)
        val open = map.roads.filter { it.open }.mapTo(mutableSetOf(), ::key)
        val roads = roads(Playtest(LocalSimulation.reference.title, season, emptyList()).run(400, 1L))
        assertEquals(emptySet(), roads - open)
        System.out.appendLine("Roads: ${map.roads.size}, open ${open.size}, played ${roads.size}")
    }

    @Test
    fun theRobotPlaysEveryRoadThatIsOpenInTheLongestChapterAndNoOther() {
        val season = LocalPacks.big
        val title = LocalSimulation.load("big").title
        val map = BranchMap.of(season, player = World.start(title, season.first().pack).player)
        val seen = Playtest(title, season, emptyList()).run(400, 1L)
        assertEquals(season.map { mapOf(Stop.ENDED to 400) }, seen.report.stops)
        val open = map.roads.filter { it.open }.mapTo(mutableSetOf(), ::key)
        assertEquals(open, roads(seen))
        System.out.appendLine("Roads of big: ${map.roads.size}, open and played ${open.size}")
    }

    private fun roads(seen: PlaytestResult) =
        seen.episodes
            .flatMapIndexed { index, episode ->
                episode.coverage.branches.flatMap { (pc, sides) -> sides.map { Triple(index.inc(), pc, it) } }
            }.toSet()

    private fun key(road: Road) = Triple(road.at.episode, road.at.pc, road.taken)

    /** The mistakes that are over count too: they used up somebody's patience. */
    private fun standing(world: World): Any =
        MiniRoutes.standing(world) to
            world.pending.attempts.values
                .sumOf { it.misses }

    private fun played(season: List<LoweredEpisode>): Set<Triple<Int, Int, Boolean>> {
        var starts = setOf(Carry())
        return season.flatMapTo(mutableSetOf()) { episode ->
            val routes = MiniRoutes(data.title, episode.pack, ::standing)
            starts.distinctBy { it.flags to it.patience }.forEach(routes::explore)
            assertEquals(setOf(Stop.ENDED), routes.stops)
            starts = routes.carries.toSet()
            val number = episode.pack.header.episode
            routes.report().branches.flatMap { (pc, sides) -> sides.map { Triple(number, pc, it) } }
        }
    }

    /** Questions that set some of four flags, and passages behind conditions, in any order the seed gives. */
    private inner class Draft(
        private val dice: Dice,
        private val base: LoweredEpisode,
        private val plain: Boolean = true,
    ) {
        private val names = listOf("A", "B", "C", "D")
        private val pins = base.pack.pins.take(2)
        private val ops = pins.mapTo(mutableListOf<Op>()) { Op.Grant(it.id) }
        private val questions = mutableListOf<InteractionDef>()
        private val clocks = mutableMapOf<String, JsonObject>()

        fun episode(): LoweredEpisode {
            repeat(4 + dice.roll(4)) { if (dice.roll(2) == 0) ask() else passage() }
            ops += Op.Lock("Done", true)
            questions.replaceAll(::closing)
            val pack = EpisodePack(base.pack.header, ops, questions, pins = pins, direction = clocks)
            return LoweredEpisode(pack, OpSourceMap(List(ops.size) { base.sources.refs.first() }))
        }

        /** Whatever may wait closes somewhere behind it, or never. */
        private fun closing(question: InteractionDef): InteractionDef {
            if (question.resolve !in setOf(Resolution.OPTIONAL, Resolution.PATIENCE) ||
                dice.roll(3) == 0
            ) {
                return question
            }
            val asked = ops.indexOf(Op.Ask(questions.indexOf(question))).inc()
            val until = asked + dice.roll(ops.size - asked)
            return question.run { InteractionDef(present, null, resolve, prompt, null, options, until) }
        }

        private fun ask() {
            val kinds = listOf(Resolution.COMMIT, Resolution.OPTIONAL, Resolution.PATIENCE)
            val resolve = if (dice.roll(3) == 0) Resolution.RETRY else kinds[if (plain) 0 else dice.roll(3)]
            val proof = resolve == Resolution.PATIENCE
            val mistake = resolve == Resolution.RETRY || (proof && dice.roll(2) == 0)
            val options = listOf(option(0, proof, mistake), option(1, proof, false))
            if (!plain && resolve in setOf(Resolution.COMMIT, Resolution.RETRY)) clock()
            ops += Op.Ask(questions.size)
            val present = if (proof) Presentation.PROOF else Presentation.CARD
            questions += InteractionDef(present, null, resolve, "? ${questions.size}", null, options)
        }

        private fun option(
            index: Int,
            proof: Boolean,
            mistake: Boolean,
        ) = OptionDef(
            "$index",
            result = if (mistake) ChoiceResult.WRONG else ChoiceResult.RIGHT,
            pins = if (proof) listOf(pins[index].id) else emptyList(),
            flags = names.filter { dice.roll(4) == 0 }.map(::FlagId),
        )

        /** Every second question has one. When it runs out one of the two answers counts, or none. */
        private fun clock() {
            if (dice.roll(2) == 0) return
            val named = dice.roll(3).takeIf { it < 2 }?.let { "onTimeout" to JsonPrimitive(it) }
            clocks["choice.${ops.size}"] = JsonObject(listOfNotNull("deadline" to JsonPrimitive(5), named).toMap())
        }

        private fun passage() {
            val asked = names.filter { dice.roll(3) == 0 }.ifEmpty { listOf(names[dice.roll(4)]) }
            val expr = FlagExpr(asked.map { FlagExpr.Term(FlagId(it), dice.roll(2) == 0) })
            val from = ops.size
            ops += Op.JumpUnless(expr, from)
            when (dice.roll(4)) {
                0 -> ops += Op.Lock("Done", true)
                1 -> ops += Op.Say(player, Body.Text("Here"))
                else -> ask()
            }
            ops[from] = Op.JumpUnless(expr, ops.size)
        }
    }

    private class Dice(
        private var rng: Rng,
    ) {
        fun roll(sides: Int): Int = rng.nextInt(sides).also { rng = it.second }.first
    }
}
