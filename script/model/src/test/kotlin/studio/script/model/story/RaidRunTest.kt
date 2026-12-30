package studio.script.model.story

import studio.kernel.Rng
import studio.testkit.Props
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

internal fun orderOf(vararg moves: Pair<String, String>): Order =
    Order(moves.map { (at, what) -> Order.Move(at, what) })

/** Every list of these moves up to [longest], also the lists that are no order of the scene. */
internal fun everyOrder(
    moves: List<Order.Move>,
    longest: Int,
): List<Order> =
    (FIRST_MOVE..longest)
        .runningFold(listOf(emptyList<Order.Move>())) { shorter, _ ->
            shorter.flatMap { start -> moves.map { start + it } }
        }.flatten()
        .map { Order(it) }

private const val FIRST_MOVE = 1

/** The lines a run is told in: the minute and the name of each step. */
internal fun FieldRun?.told(): List<String> = assertNotNull(this).steps.map { "${it.minute} ${it.name}" }

class RaidRunTest {
    private val brief =
        FieldBrief.Raid(
            "shed",
            mapOf("yard" to "Yard door", "gate" to "Gate", "roof" to "Roof"),
            listOf(
                FieldBrief.Unit("one", "Unit 1", WEAK, mapOf("gate" to SOON, "yard" to IN_TIME)),
                FieldBrief.Unit("two", "Unit 2", STRONG, mapOf("gate" to IN_TIME, "yard" to LATE, "roof" to LATE)),
            ),
        )

    /** At the yard door in the minute [IN_TIME], at the gate a minute later. Only both units together are enough. */
    private val guest = FieldTruth.Runner("the guest", IN_TIME, listOf("yard", "gate"), WEAK + STRONG)
    private val shed = FieldScene(brief, FieldTruth.Raid(listOf(guest)))

    @Test
    fun `two units at one door add their strength and stop him clean`() {
        val run = shed.play(orderOf("gate" to "one", "gate" to "two"))
        assertEquals(Degree.CLEAN, run?.degree)
        assertEquals(
            listOf("0 left.one", "0 left.two", "1 reached.gate", "2 reached.gate", "2 open.yard", "3 held.gate"),
            run.told(),
        )
    }

    @Test
    fun `a unit that is too weak stops him and is hurt`() {
        val run = shed.play(orderOf("gate" to "one"))
        assertEquals(Degree.COSTLY, run?.degree)
        assertEquals(listOf("0 left.one", "1 reached.gate", "2 open.yard", "3 held.gate", "3 hurt.one"), run.told())
    }

    @Test
    fun `the same minute holds the door and a minute later it stands open`() {
        val same = shed.play(orderOf("yard" to "one"))
        assertEquals(listOf("0 left.one", "2 reached.yard", "2 held.yard", "2 hurt.one"), same.told())
        val later = shed.play(orderOf("yard" to "two"))
        assertEquals(Degree.LOST, later?.degree)
        assertEquals(listOf("0 left.two", "2 open.yard", "3 reached.yard", "3 gone.yard", "3 open.gate"), later.told())
    }

    @Test
    fun `nobody sent, nobody in reach and nobody in his way lose him`() {
        val empty = shed.play(Order(emptyList()))
        assertEquals(Degree.LOST, empty?.degree)
        assertEquals(listOf("2 open.yard", "3 open.gate"), empty.told())
        val unreached = shed.play(orderOf("roof" to "one"))
        assertEquals(Degree.LOST, unreached?.degree)
        assertEquals(listOf("0 left.one") + empty.told(), unreached.told())
        val elsewhere = shed.play(orderOf("roof" to "two"))
        assertEquals(listOf("0 left.two", "2 open.yard", "3 reached.roof", "3 open.gate"), elsewhere.told())
    }

    @Test
    fun `every step says who it was and at which door`() {
        val run = shed.play(orderOf("yard" to "two", "gate" to "one"))
        assertEquals(
            listOf(
                "left one gate",
                "left two yard",
                "reached one gate",
                "open the guest yard",
                "reached two yard",
                "gone two yard",
                "held the guest gate",
                "hurt one gate",
            ),
            run?.steps?.map { "${it.event.name.lowercase()} ${it.who} ${it.at}" },
        )
        assertEquals(listOf("one", "two", "one", null, "two", "two", "one", "one"), run?.steps?.map { it.unit })
    }

    @Test
    fun `each unit that comes after him finds the open door for itself`() {
        val early = FieldScene(brief, FieldTruth.Raid(listOf(guest.copy(minute = SOON))))
        val gone = early.play(orderOf("yard" to "one", "yard" to "two"))?.steps?.filter { it.name == "gone.yard" }
        assertEquals(listOf(IN_TIME to "one", LATE to "two"), gone?.map { it.minute to it.who })
    }

    @Test
    fun `whoever comes to a door where he was stopped says nothing of an open one`() {
        val early = FieldTruth.Raid(listOf(guest.copy(doors = listOf("gate"), strength = WEAK, minute = SOON)))
        val run = FieldScene(brief, early).play(orderOf("gate" to "one", "gate" to "two"))
        val told = listOf("0 left.one", "0 left.two", "1 reached.gate", "1 held.gate", "2 reached.gate")
        assertEquals(told, run.told())
    }

    @Test
    fun `of two who are too few the first in the brief is hurt and not the first at the door`() {
        val truth = FieldTruth.Raid(listOf(guest.copy(strength = WEAK + STRONG + WEAK)))
        for (units in listOf(brief.units, brief.units.reversed())) {
            val run = FieldScene(brief.copy(units = units), truth).play(orderOf("gate" to "one", "gate" to "two"))
            assertEquals(Degree.COSTLY, run?.degree)
            assertEquals("$LATE hurt.${units.first().id}", run.told().last())
            val inHisWay = run?.steps?.single { it.event == FieldRun.Event.HELD }?.unit
            assertEquals(units.first().id, inHisWay, "and it is the one that speaks")
        }
    }

    @Test
    fun `whoever does not matter costs only and the worst runner decides`() {
        val helper = FieldTruth.Runner("a helper", SOON, listOf("roof"), STRONG, matters = false)
        val both = orderOf("gate" to "one", "gate" to "two")

        fun run(
            order: Order,
            vararg runners: FieldTruth.Runner,
        ) = FieldScene(brief, FieldTruth.Raid(runners.toList())).play(order)
        assertEquals(Degree.COSTLY, run(both, helper)?.degree)
        assertEquals(Degree.COSTLY, run(both, helper, guest)?.degree)
        assertEquals(Degree.LOST, run(orderOf(), helper, guest)?.degree)
        assertEquals(FieldRun(Degree.CLEAN, emptyList()), run(orderOf()))
    }

    @Test
    fun `an order with an unknown name or a unit in two places is no order`() {
        val doors = brief.doors.keys + "cellar"
        val units = brief.units.map { it.id } + "nine"
        val moves = doors.flatMap { door -> units.map { Order.Move(door, it) } }
        for (order in everyOrder(moves, brief.doors.size)) {
            val sent = order.moves.map { it.what }
            val known = "nine" !in sent && order.moves.none { it.at == "cellar" } && sent.distinct() == sent
            val run = shed.play(order)
            assertEquals(known, run != null, "$order")
            assertEquals(run, shed.play(order))
            assertEquals(run, shed.play(Order(order.moves.reversed())), "the units go out together")
            assertEquals(run?.steps?.sortedBy { it.minute }, run?.steps)
        }
    }

    @Test
    fun `a plan with the truth of another scene never plays`() {
        assertNull(FieldScene(brief, FieldTruth.Watch(emptyList())).play(orderOf()))
        assertNull(FieldScene(FieldBrief.Follow("lane", emptyList()), shed.truth).play(orderOf()))
    }

    @Test
    fun `every plan of a hundred houses ends as the reference says`() {
        val seen = mutableSetOf<Degree>()
        Props.forAll(runs = HOUSES) { rng ->
            val dice = Dice(rng)
            val house = dice.house()
            val plan = house.brief as FieldBrief.Raid
            val moves = plan.doors.keys.flatMap { door -> plan.units.map { Order.Move(door, it.id) } }
            val plans = everyOrder(moves, plan.units.size).filter { it.moves.distinctBy { it.what } == it.moves }
            for (order in plans) {
                val expected = reference(plan, house.truth as FieldTruth.Raid, order)
                assertEquals(expected, house.play(order)?.degree, "$order in $house")
                seen += expected
            }
        }
        assertEquals(Degree.entries.toSet(), seen)
    }

    /** The same rules told by a clock: every minute the units arrive first, then every runner tries one door. */
    private fun reference(
        plan: FieldBrief.Raid,
        truth: FieldTruth.Raid,
        order: Order,
    ): Degree {
        val held = mutableMapOf<String, Int>()
        val ends = mutableListOf(Degree.CLEAN)
        var running = truth.runners
        for (minute in START..LONGEST) {
            for (move in order.moves) {
                val unit = plan.units.single { it.id == move.what }
                if (unit.walk[move.at] == minute) held[move.at] = unit.strength + (held[move.at] ?: START)
            }
            val (caught, free) = running.partition { held.containsKey(it.doors.getOrNull(minute - it.minute)) }
            ends +=
                caught.map {
                    val enough = held.getValue(it.doors[minute - it.minute]) >= it.strength
                    if (enough) Degree.CLEAN else Degree.COSTLY
                }
            running = free
        }
        return (ends + running.map { if (it.matters) Degree.LOST else Degree.COSTLY }).max()
    }

    private class Dice(
        private var rng: Rng,
    ) {
        private fun below(bound: Int): Int {
            val (value, next) = rng.nextInt(bound)
            rng = next
            return value
        }

        private fun yes(): Boolean = below(STRONG) == START

        fun house(): FieldScene {
            val doors = List(DOORS) { "door $it" }
            val units =
                List(DOORS) { index ->
                    val reach = doors.filter { below(DOORS) > START }
                    FieldBrief.Unit("unit $index", "", below(DOORS), reach.associateWith { below(DOORS + DOORS) })
                }
            val runners =
                List(below(DOORS + SOON)) { index ->
                    val way = List(SOON + below(DOORS)) { doors[below(DOORS)] }
                    FieldTruth.Runner("runner $index", below(DOORS + DOORS), way, below(DOORS + SOON), yes())
                }
            return FieldScene(FieldBrief.Raid("", doors.associateWith { it }, units), FieldTruth.Raid(runners))
        }
    }

    private companion object {
        const val START = 0
        const val SOON = 1
        const val IN_TIME = 2
        const val LATE = 3
        const val WEAK = 1
        const val STRONG = 2
        const val DOORS = 3
        const val HOUSES = 100
        const val LONGEST = 12
    }
}
