package studio.surfaces

import org.junit.Test
import studio.surfaces.hearing.Chain
import studio.surfaces.hearing.ChainLink
import studio.surfaces.hearing.NONE
import studio.surfaces.hearing.ONE
import kotlin.test.assertEquals
import kotlin.test.assertNull

internal class ChainJoinTest {
    /** What the eye sees of it: the ring is whole again, whichever of the two went. */
    @Test
    fun aJoinIsOpenOnlyWhileBothProofsLieThere() {
        for (place in listOf(NONE, ONE)) {
            val row = Chain(ONE + ONE)
            repeat(ONE + ONE) { row.lay(ChainLink(TICKET, "One van")) }
            assertNull(row.parted)
            row.part(NONE, ONE)
            assertEquals(NONE..ONE, row.parted)
            row.takeOut(place)
            assertNull(row.parted)
            assertEquals(place, row.next)
        }
    }
}
