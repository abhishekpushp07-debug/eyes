package studio.apps.chat

import studio.apps.chat.media.LocationCard
import studio.apps.chat.media.LocationTile
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class LocationCardTest {
    @Test
    fun labelAloneSeedsTheAbstractGeometry() {
        val first = assertIs<LocationTile.Abstract>(LocationCard.tile("Station", null))
        assertEquals(first, LocationCard.tile("Station", " "))
        assertNotEquals(first, LocationCard.tile("Harbor", null))
        assertTrue(first.roads.isNotEmpty())
        assertTrue(first.blocks.all { it.left + it.width <= EDGE && it.top + it.height <= EDGE })
    }

    @Test
    fun anImageBindingAlwaysWins() {
        assertEquals(LocationTile.Supplied("tile"), LocationCard.tile("Place", "tile"))
    }

    private companion object {
        const val EDGE = 1f
    }
}
