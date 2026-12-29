package studio.engine.field

import studio.kernel.AssetId
import studio.script.model.story.Degree
import studio.script.model.story.FieldBrief
import studio.script.model.story.FieldScene
import studio.script.model.story.FieldTruth
import studio.script.model.story.Order
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class WatchRunTest {
    private val scene =
        FieldScene(
            FieldBrief.Watch(AssetId("gate-view"), ROLL, emptyList()),
            FieldTruth.Watch(
                listOf(
                    FieldTruth.Window(VAN, VAN_GONE, Degree.COSTLY),
                    FieldTruth.Window(FACE, FACE_GONE, Degree.CLEAN),
                ),
            ),
        )

    private fun kept(vararg frames: Int) = Order(frames.map { Order.Move("gate-view", it.toString()) })

    @Test
    fun `the first and the last frame of a window are inside and the frames beside it are not`() {
        val ends =
            mapOf(
                VAN - ONE to Degree.LOST,
                VAN to Degree.COSTLY,
                VAN_GONE to Degree.COSTLY,
                VAN_GONE + ONE to Degree.LOST,
                FACE - ONE to Degree.LOST,
                FACE to Degree.CLEAN,
                FACE_GONE to Degree.CLEAN,
                FACE_GONE + ONE to Degree.LOST,
            )
        for ((frame, end) in ends) assertEquals(end, scene.play(kept(frame))?.degree, "frame $frame")
    }

    @Test
    fun `an early picture costs one of the roll and not the scene`() {
        assertEquals(Degree.CLEAN, scene.play(kept(START, VAN, FACE))?.degree)
        assertEquals(Degree.CLEAN, scene.play(kept(FACE, VAN))?.degree)
        assertEquals(Degree.COSTLY, scene.play(kept(START, VAN))?.degree)
        assertEquals(Degree.LOST, scene.play(kept(START, START))?.degree)
    }

    @Test
    fun `an empty roll is lost`() {
        assertEquals(FieldRun(Degree.LOST, emptyList()), scene.play(orderOf()))
    }

    @Test
    fun `a full roll takes no other picture`() {
        assertEquals(Degree.CLEAN, scene.play(kept(START, FACE, FACE))?.degree)
        assertNull(scene.play(kept(START, FACE, FACE, FACE)))
    }

    @Test
    fun `every picture is a step in the order of time`() {
        val run = scene.play(kept(FACE, VAN))
        assertEquals(listOf("$VAN kept.gate-view", "$FACE kept.gate-view"), run.told())
    }

    @Test
    fun `every roll of a small watch plays and what is no picture is refused`() {
        val frames = listOf(START, VAN, FACE).map { "$it" }
        val written = frames + "-1" + "soon" + ""
        val moves = listOf("gate-view", "roof-view").flatMap { at -> written.map { Order.Move(at, it) } }
        for (order in everyOrder(moves, ROLL)) {
            val known = order.moves.all { it.at == "gate-view" && it.what in frames }
            val run = scene.play(order)
            assertEquals(known, run != null, "$order")
            assertEquals(run, scene.play(order))
            assertEquals(run, scene.play(Order(order.moves.reversed())), "the roll knows no order")
        }
    }

    private companion object {
        const val ONE = 1
        const val START = 0
        const val VAN = 10
        const val VAN_GONE = 14
        const val FACE = 20
        const val FACE_GONE = 24
        const val ROLL = 3
    }
}
