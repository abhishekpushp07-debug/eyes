package studio.engine.place

import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import studio.engine.place.Places.Ask
import studio.kernel.AssetId
import studio.kernel.PinId
import studio.script.model.ir.Target
import studio.script.model.scene.PlaceRef
import studio.script.model.scene.RoomThings

internal class TapePinsTest {
    private val room = PlaceSample.cell
    private val points = room.things.tape.map { it.id }
    private val pairs = points.flatMap { a -> points.filter { it > a }.map { a to it } }

    private fun PlaceRef.with(
        name: AssetId = id,
        things: RoomThings = this.things,
    ) = PlaceRef(name, label, floors, stands, things)

    @Test
    fun aKeptReadingComesBackWhicheverEndWasTouchedFirst() {
        for ((a, b) in pairs) {
            val pin = checkNotNull(Places.evidence(room, a, b))
            val part = checkNotNull(Places.answer(room, Ask.TAPE, listOf(a, b)))
            assertEquals(pin, Places.evidence(room, b, a))
            assertEquals(part, Places.answer(room, Ask.TAPE, listOf(b, a)))
            val read = checkNotNull(Places.reading(room, a, b))
            assertEquals(listOf(read, read), listOf(Places.kept(room, pin), Places.kept(room, part)))
        }
        assertEquals(pairs.size, pairs.map { (a, b) -> Places.evidence(room, a, b) }.toSet().size)
    }

    @Test
    fun itIsSmallAndNoStoryPinCanBeCalledLikeIt() {
        for ((a, b) in pairs) {
            val pin = checkNotNull(Places.evidence(room, a, b))
            assertTrue(pin.value, pin.value.encodeToByteArray().size < BYTES)
            assertNull(pin.value, PinId.of(pin.value).getOrNull())
        }
    }

    @Test
    fun aSaveAndALoadGiveTheSameReading() {
        for ((a, b) in pairs) {
            val part = checkNotNull(Places.answer(room, Ask.TAPE, listOf(a, b)))
            val saved = Json.encodeToString(Target.serializer(), part)
            assertEquals(
                Places.reading(room, a, b),
                Places.kept(room, Json.decodeFromString(Target.serializer(), saved)),
            )
        }
    }

    @Test
    fun whatIsNoReadingOfThisPlaceIsNothing() {
        val (a, b) = pairs.first()
        val pin = checkNotNull(Places.evidence(room, a, b))
        val part = checkNotNull(Places.answer(room, Ask.TAPE, listOf(a, b)))
        assertNull(Places.evidence(room, a, a))
        assertNull(Places.evidence(room, a, "nothing"))
        assertNull(Places.evidence(room, "box", "sack"))
        val other = room.with(name = AssetId("other"))
        assertNull(Places.kept(other, pin))
        assertNull(Places.kept(other, part))
        val foreign =
            listOf("P05", "saved:desk:4:1", "tape:cell:$a", "tape:cell:$a:$a", "tape:cell:$b:$a", "map:cell:$a:$b", "")
        for (name in foreign) assertNull(name, Places.kept(room, PinId(name)))
        assertNull(Places.kept(room, Target.Hotspot(room.id, a)))
        assertNull(Places.kept(room, Target.Pin(PlaceSample.key)))
    }

    @Test
    fun aNewVersionOfTheTitleKeepsTheNameAndReadsAgain() {
        val (a, b) = pairs.first()
        val pin = checkNotNull(Places.evidence(room, a, b))
        val turned = room.with(things = RoomThings(room.things.spots, room.things.tape.reversed()))
        assertEquals(pin, Places.evidence(turned, a, b))
        assertEquals(Places.reading(turned, a, b), Places.kept(turned, pin))
        val moved =
            room.things.tape.map { point ->
                if (point.id ==
                    a
                ) {
                    point.copy(at = point.at.copy(up = point.at.up + HIGHER))
                } else {
                    point
                }
            }
        val again = checkNotNull(Places.kept(room.with(things = RoomThings(room.things.spots, moved)), pin))
        assertTrue(again.centimetres > checkNotNull(Places.kept(room, pin)).centimetres)
        val gone = room.with(things = RoomThings(room.things.spots, room.things.tape.filter { it.id != a }))
        assertNull(Places.kept(gone, pin))
    }

    private companion object {
        const val BYTES = 60
        const val HIGHER = 50
    }
}
