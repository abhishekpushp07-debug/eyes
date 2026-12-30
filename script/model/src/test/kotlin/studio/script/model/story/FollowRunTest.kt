package studio.script.model.story

import studio.script.model.story.FieldRun.Event
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class FollowRunTest {
    private val ways = mapOf("left" to "To the left", "right" to "To the right")
    private val corners = listOf("shop", "bridge", "well")
    private val brief = FieldBrief.Follow("lane", corners.map { FieldBrief.Corner(it, "He walks on.", ways) })
    private val turns =
        listOf(
            FieldTruth.Turn("left", crowded = true),
            FieldTruth.Turn("right", crowded = false, eyes = "the seller"),
            FieldTruth.Turn("left", crowded = false, eyes = "the porter"),
        )
    private val lane = walk(sight = TWICE, patience = TWICE)

    private fun walk(
        sight: Int,
        patience: Int,
    ) = FieldScene(brief, FieldTruth.Follow(turns, sight, patience))

    private fun steps(vararg taken: String) = Order(corners.zip(taken) { at, what -> Order.Move(at, what) })

    /**
     * Worked out by hand. A row holds the moves at the shop and at the bridge, its four words are the third move:
     * left.near, left.far, right.near, right.far. The man goes left in a crowd, then right and left in empty streets.
     */
    private val table =
        mapOf(
            "left.near left.near" to "clean clean lost lost",
            "left.near left.far" to "clean clean lost lost",
            "left.near right.near" to "costly clean clean clean",
            "left.near right.far" to "clean clean clean clean",
            "left.far left.near" to "lost lost lost lost",
            "left.far left.far" to "lost lost lost lost",
            "left.far right.near" to "costly clean lost lost",
            "left.far right.far" to "clean clean lost lost",
            "right.near left.near" to "lost lost lost lost",
            "right.near left.far" to "lost lost lost lost",
            "right.near right.near" to "costly clean lost lost",
            "right.near right.far" to "clean clean lost lost",
            "right.far left.near" to "lost lost lost lost",
            "right.far left.far" to "lost lost lost lost",
            "right.far right.near" to "costly clean lost lost",
            "right.far right.far" to "clean clean lost lost",
        )
    private val third = listOf("left.near", "left.far", "right.near", "right.far")

    @Test
    fun `all orders of three corners end as the table says`() {
        for ((start, ends) in table) {
            for ((last, end) in third.zip(ends.split(' '))) {
                val run = lane.play(steps(*start.split(' ').toTypedArray(), last))
                assertEquals(Degree.valueOf(end.uppercase()), run?.degree, "$start $last")
            }
        }
        assertEquals(third.size * third.size, table.size)
    }

    /** He has to know what he did wrong: the wrong way, or the right one and too far back. Only a crowd hides. */
    @Test
    fun `lost on the right way is told apart from lost on the wrong one`() {
        fun lost(first: String) = lane.play(steps(first, "right.far", "left.far"))?.steps?.first()
        assertEquals(Event.LOST to true, lost("left.far")?.let { it.event to it.behind })
        for (way in listOf("right.near", "right.far")) assertEquals(Event.LOST to false, lost(way)?.let { it.event to it.behind })
        assertEquals(Event.SEEN to false, lost("left.near")?.let { it.event to it.behind })
    }

    @Test
    fun `whoever noticed is named in turn and after the first he looks back`() {
        val run = lane.play(steps("left.near", "right.near", "left.near"))
        assertEquals(
            listOf("0 seen.shop", "1 noticed.the seller", "1 looked.bridge", "2 noticed.the porter"),
            run.told(),
        )
        val nameless = FieldScene(brief, FieldTruth.Follow(turns.map { it.copy(eyes = null) }, TWICE, TWICE))
        assertEquals(
            listOf("0 lost.shop", "1 seen.bridge", "2 noticed.well", "2 looked.well"),
            nameless.play(steps("left.far", "right.far", "left.near")).told(),
        )
    }

    @Test
    fun `the walk ends at the corner where sight is lost`() {
        val ended = lane.play(steps("right.near", "left.far"))
        assertEquals(Degree.LOST, ended?.degree)
        assertEquals(listOf("0 lost.shop", "1 lost.bridge"), ended.told())
        assertEquals(ended, lane.play(steps("right.near", "left.far", "left.far")))
        assertEquals(listOf("0 lost.shop"), walk(sight = ONCE, patience = ONCE).play(steps("right.far")).told())
    }

    @Test
    fun `a spoilt walk goes on and can still be lost`() {
        val scene = walk(sight = ONCE, patience = ONCE)
        assertEquals(Degree.COSTLY, scene.play(steps("left.near", "right.near", "left.far"))?.degree)
        assertEquals(Degree.LOST, scene.play(steps("left.near", "right.near", "right.far"))?.degree)
        assertNull(scene.play(steps("left.near", "right.near")))
    }

    @Test
    fun `an order that stops too early or names what is not there is no order`() {
        val whole = third.flatMap { one -> third.flatMap { two -> third.map { steps(one, two, it) } } }
        val moves = (corners + "cellar").flatMap { at -> (third + "left" + "up.near").map { Order.Move(at, it) } }
        for (order in everyOrder(moves, corners.size)) {
            val run = lane.play(order)
            // A short order counts when nothing that could follow changes the run any more.
            val ends = whole.filter { it.moves.take(order.moves.size) == order.moves }.map { lane.play(it) }
            assertEquals(ends.distinct().singleOrNull(), run, "$order")
            assertEquals(run, lane.play(order))
        }
        assertNull(lane.play(orderOf()))
        assertNull(lane.play(Order(steps("left.near", "right.far", "left.far").moves + Order.Move("well", "left.far"))))
    }

    @Test
    fun `he looks back once and every corner says once whether he was in sight`() {
        for (order in table.keys.flatMap { start -> third.map { steps(*start.split(' ').toTypedArray(), it) } }) {
            val steps = assertNotNull(lane.play(order)).steps
            val (looks, corner) = steps.partition { it.event == Event.LOOKED }
            assertEquals(corner.indices.toList(), corner.map { it.minute })
            assertEquals(steps.filter { it.event == Event.NOTICED }.take(ONCE).map { it.at }, looks.map { it.at })
        }
    }

    @Test
    fun `a step names a person only where somebody noticed`() {
        fun who(vararg taken: String) = lane.play(steps(*taken))?.steps?.map { it.who }
        assertEquals(listOf(null, "the seller", null, "the porter"), who("left.far", "right.near", "left.near"))
        assertEquals(listOf(null, null, null), who("left.near", "right.far", "left.far"))
        assertEquals(listOf(null, null, null), who("left.near", "left.far", "left.far"))
    }

    private companion object {
        const val ONCE = 1
        const val TWICE = 2
    }
}
