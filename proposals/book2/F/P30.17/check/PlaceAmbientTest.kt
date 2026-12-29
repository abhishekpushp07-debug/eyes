package check

import kotlin.test.Test
import kotlin.test.assertEquals
import studio.kernel.PlaceId
import studio.media.FakeRoomAudio
import studio.media.bed.PlaceBeds
import studio.script.model.PlaceDef
import studio.script.model.SpotDef

class PlaceAmbientTest {
    @Test fun everySpotUsesThePlaceAmbientId() {
        val hall = PlaceDef(
            PlaceId("hall"), "Hall", ambient = "room",
            spots = listOf(SpotDef("east", "E"), SpotDef("west", "W")),
        )
        val audio = FakeRoomAudio()
        val base = PlaceBeds.Mix(null, 1f, 0f)
        val beds = PlaceBeds(audio, 480, base)
        repeat(hall.spots.size) { beds.update(base, hall.ambient, false) }
        beds.update(base, null, false)
        assertEquals(listOf("room" to 480, null to 480), audio.changes)
    }
}
