package studio.surfaces.paper

import androidx.compose.runtime.BroadcastFrameClock
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import org.junit.Test
import studio.script.model.story.PaperFolds
import studio.script.model.story.PaperPoint
import studio.script.model.story.PaperSize
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@Suppress("MagicNumber") // Real paper sizes in millimetres.
internal class FoldPoseTest {
    private val long = PaperSize(220, 110)
    private val small = PaperSize(162, 114)
    private val thirds = FoldedSheet(PaperSize(), PaperFolds(listOf(1.0 / 3, 2.0 / 3)))
    private val crossed = FoldedSheet(PaperSize(), PaperFolds(listOf(0.5), listOf(0.5)))

    @Test
    fun anyOrderEndsInTheSamePacket() {
        for (sheet in listOf(thirds, crossed)) {
            val packets =
                listOf(sheet.creases, sheet.creases.reversed()).map { order ->
                    order.fold(FoldPose()) { pose, crease -> pose.tap(crease) }
                }
            assertEquals(packets.first(), packets.last())
            assertEquals(FoldPose(), sheet.creases.fold(packets.first()) { pose, crease -> pose.tap(crease) })
        }
        assertEquals(PaperSize(210, 99), thirds.packet(FoldPose(thirds.creases.toSet())))
        assertEquals(PaperSize(105, 149), crossed.packet(FoldPose(crossed.creases.toSet())))
    }

    @Test
    fun whatGoesInIsWhatTheEnvelopeHolds() {
        val poses = listOf(FoldPose()) + thirds.creases.map { FoldPose().tap(it) } + FoldPose(thirds.creases.toSet())
        for (pose in poses) {
            for (envelope in listOf(long, small, PaperSize(229, 162))) {
                assertEquals(envelope.holds(thirds.packet(pose)), thirds.slot(pose, envelope).goesIn)
            }
        }
        assertEquals(PacketSlot(false, 0, 0), thirds.slot(poses.last(), long))
        assertEquals(PacketSlot(false, 50, 0), thirds.slot(poses.last(), PaperSize(162, 114)))
        assertEquals(PacketSlot(true, 0, 0), crossed.slot(FoldPose(crossed.creases.toSet()), small))
        assertEquals(PacketSlot(false, 2, 1), thirds.slot(poses.last(), PaperSize(210, 100)))
    }

    /** The picture says the same millimetres as the words: a packet that is too tall stands out at the top. */
    @Test
    fun aPushedPacketStandsOutByWhatIsTooMany() {
        val packet = FoldPose(thirds.creases.toSet())
        val pushed =
            listOf(long, PaperSize(220, 90), small).map { envelope ->
                FoldTable(thirds, FoldOpening("one", packet, pushed = true), envelope).pushed - FoldTable.AIR
            }
        assertEquals(listOf(99f, 88f, 0f), pushed)
    }

    /** Half way through its time the panel stands up. */
    @Test
    fun aPanelTakesItsTimeToTurnOver() {
        val clock = BroadcastFrameClock()
        val table = FoldTable(thirds)
        val crease = thirds.creases.first()
        val hands = CoroutineScope(Dispatchers.Unconfined + clock)
        hands.launch { table.fold(crease, 220) }
        val seen =
            listOf(0L, 110L, 220L).map { time ->
                clock.sendFrame(time * 1_000_000)
                table.turn(crease)
            }
        hands.cancel()
        assertEquals(listOf(0f, 1f), listOf(seen.first(), seen.last()))
        assertTrue(seen[1] in 0.2f..0.9f, "$seen")
    }

    @Test
    fun theMiddleStaysOnTheTableAndTheRestTurnsOverIt() {
        val uneven = FoldedSheet(PaperSize(), PaperFolds(listOf(0.4, 0.55)))
        val low = FoldedSheet(PaperSize(), PaperFolds(listOf(0.6, 0.8)))
        for (sheet in listOf(thirds, crossed, uneven, low)) {
            for (some in listOf(sheet.creases.take(1), sheet.creases.drop(1), sheet.creases)) {
                val pose = FoldPose(some.toSet())
                val place = sheet.place(pose)
                val packet = sheet.packet(pose)
                assertEquals(packet.width.toDouble(), place.width * sheet.size.width, 1.0)
                assertEquals(packet.height.toDouble(), place.height * sheet.size.height, 1.0)
                assertTrue(place.y <= 0.5 && place.y + place.height >= 0.5)
            }
        }
        assertEquals(0.1, uneven.place(FoldPose(uneven.creases.toSet())).y, 1e-9)
    }

    @Test
    fun aFingerMeansTheNearestCreaseAndTheOuterOneOfTwo() {
        val quarters = FoldedSheet(PaperSize(), PaperFolds(listOf(0.25, 0.5, 0.75)))
        val (first, second, third) = quarters.creases
        val open = FoldPose()
        assertEquals(
            listOf(first, second, third),
            listOf(0.1, 0.55, 0.9).map { quarters.nearest(open, PaperPoint(0.5, it)) },
        )
        // Folded once in the middle, the first crease lies on the third. The first hangs further out.
        val half = open.tap(second)
        assertEquals(first, quarters.nearest(half, PaperPoint(0.5, 0.75)))
        // Folded at the second, the third crease lies on the first. Here the third hangs further out.
        val late = FoldedSheet(PaperSize(), PaperFolds(listOf(0.3, 0.6, 0.9)))
        assertEquals(late.creases[2], late.nearest(open.tap(late.creases[1]), PaperPoint(0.5, 0.3)))
        val (across, down) = crossed.creases
        assertEquals(
            listOf(across, down),
            listOf(PaperPoint(0.1, 0.5), PaperPoint(0.5, 0.1)).map { crossed.nearest(open, it) },
        )
    }
}
