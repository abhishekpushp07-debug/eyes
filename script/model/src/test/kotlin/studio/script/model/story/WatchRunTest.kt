package studio.script.model.story

import studio.kernel.AssetId
import studio.script.model.ir.Moment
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
    fun `two pictures of one frame are two steps`() {
        assertEquals(listOf("$FACE kept.gate-view", "$FACE kept.gate-view"), scene.play(kept(FACE, FACE)).told())
    }

    @Test
    fun `a frame inside two windows shows the better one`() {
        val wide = FieldTruth.Window(START, FACE_GONE, Degree.COSTLY)
        val face = FieldTruth.Window(FACE, FACE_GONE, Degree.CLEAN)
        for (windows in listOf(listOf(wide, face), listOf(face, wide))) {
            val watch = scene.copy(truth = FieldTruth.Watch(windows))
            assertEquals(Degree.CLEAN, watch.play(kept(FACE))?.degree)
            assertEquals(Degree.COSTLY, watch.play(kept(VAN))?.degree)
        }
    }

    @Test
    fun `he takes the best picture with him and of equal ones the first`() {
        val best =
            mapOf(
                kept(START, VAN, FACE) to FACE,
                kept(VAN_GONE, START, VAN) to VAN_GONE,
                kept(FACE_GONE + ONE, START) to FACE_GONE + ONE,
            )
        for ((roll, frame) in best) assertEquals(Moment(AssetId("gate-view"), frame), scene.bestPicture(roll))
        assertNull(scene.bestPicture(orderOf()))
    }

    @Test
    fun `the first sight is there from the beginning and none leaves before four seconds`() {
        val sights = listOf(1_500, 300, 330, 1_000).map { FieldBrief.Sight(it, "Rain.") }
        assertEquals(mapOf(300 to 0L, 330 to 13_750L, 1_000 to 41_667L, 1_500 to 62_500L), sights.opensMs(fps = 24))
        val close = List(ROLL) { FieldBrief.Sight(it, "Rain.") }
        assertEquals(listOf(0L, 4_000L, 8_000L), close.opensMs(fps = 24).values.toList())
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
