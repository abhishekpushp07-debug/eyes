package studio.surfaces.place

import org.junit.Test
import studio.surfaces.StoreRoomPlace
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals

/** What a phone gives back that has forgotten the page. */
internal class PlaceReturnTest {
    private val place = StoreRoomPlace.place
    private val session = PlaceSession(place)
    private val all = PlaceMeans(model = true, rounds = true)

    /** The level of a stand is that of the stand. From outside and over the plan it is the one that he opened himself. */
    @Test
    fun theFloorThatHeOpenedIsStillOpen() {
        for (showing in listOf(Showing.MODEL, Showing.PLAN)) {
            val loft = session.level(session.show(session.open(all), showing), "loft")
            assertEquals(Whereabouts(showing, "a", "loft", been = false), loft.at)
            assertEquals(loft, session.restore(session.save(loft), all))
            assertEquals(loft.at, session.again(loft.at, all).at)
        }
    }

    @Test
    fun aSaveThatIsTooShortOpensThePlaceAnew() {
        val saved = session.save(session.go(session.open(all), "b"))
        val whole = saved.size
        for (size in saved.indices) {
            assertEquals(
                session.open(all),
                session.restore(saved.take(size), all),
                "$size of $whole",
            )
        }
        assertEquals("b", session.restore(saved, all).at.stand)
    }

    /** An older version may have shown the place in a way that this one no longer has. */
    @Test
    fun aViewThatIsGoneIsTheRoomAtTheSameStand() {
        val room = session.save(session.go(session.open(all), "b"))
        val saved = room.map { if (it == Showing.ROOM.name) "ORBIT" else it }
        assertNotEquals(room, saved)
        assertEquals(Whereabouts(Showing.ROOM, "b", "ground"), session.restore(saved, all).at)
    }
}
