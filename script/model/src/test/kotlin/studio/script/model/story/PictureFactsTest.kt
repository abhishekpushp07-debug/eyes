package studio.script.model.story

import kotlinx.serialization.json.Json
import org.junit.Test
import studio.kernel.StoryClock
import studio.kernel.StoryDate
import studio.kernel.StoryInstant
import studio.script.model.ir.PictureDetails
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

@Suppress("MagicNumber") // Minutes of one invented day.
class PictureFactsTest {
    private val day = StoryDate(2031, 5, 9)

    private fun at(minute: Int) = StoryInstant(day, StoryClock(minute))

    @Test
    fun `a sheet survives the wire and leaves out what the file does not say`() {
        val facts = PictureFacts(made = at(600), place = "Gate 2", edited = false)
        val json = Json.encodeToString(PictureFacts.serializer(), facts)
        assertEquals("""{"made":${at(600).epochMinute},"place":"Gate 2","edited":false}""", json)
        assertEquals(facts, Json.decodeFromString(PictureFacts.serializer(), json))
    }

    @Test
    fun `untouched is a fact and silence is not`() {
        assertTrue(PictureFacts(edited = false).records(PictureFacts.Field.EDITED))
        assertFalse(PictureFacts(made = at(1)).records(PictureFacts.Field.EDITED))
        assertFalse(PictureFacts().valid())
        assertFalse(PictureFacts(device = "two\nlines").valid())
        assertTrue(PictureFacts(device = "Rear camera").valid())
    }

    @Test
    fun `every line has one name on the wire and back`() {
        for (field in PictureFacts.Field.entries) {
            assertEquals(field, PictureFacts.Field.of(field.wire))
            val quoted = Json.encodeToString(PictureFacts.Field.serializer(), field)
            assertEquals("\"${field.wire}\"", quoted)
        }
        assertNull(PictureFacts.Field.of("MADE"))
    }

    private fun old(
        taken: Int?,
        sent: Int?,
        message: Int,
    ) = PictureFacts.of(PictureDetails(taken?.let(::StoryClock), sent?.let(::StoryClock), "Rear camera"), at(message))

    @Test
    fun `older details lie before the message, on the evening before if they must`() {
        assertEquals(PictureFacts(at(600), at(660), "Rear camera"), old(600, 660, 661))
        assertEquals(PictureFacts(at(600), at(600), "Rear camera"), old(600, 600, 600))
        assertEquals(PictureFacts(at(1_438) + -1_440, at(1), "Rear camera"), old(1_438, 1, 1))
        assertEquals(PictureFacts(at(1_438) + -1_440, at(1_439) + -1_440, "Rear camera"), old(1_438, 1_439, 1))
        assertEquals(at(1_430) + -1_440, old(1_430, null, 5).made)
        assertEquals(PictureFacts(at(650) + -1_440, at(640), "Rear camera"), old(650, 640, 661))
        assertNull(old(null, null, 5).made)
    }
}
