package studio.script.model.story

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Test
import studio.kernel.AssetId
import studio.kernel.PhoneId
import studio.kernel.StoryClock
import studio.kernel.StoryDate
import studio.kernel.StoryInstant
import studio.script.model.story.PhotoTable.Shelf
import kotlin.test.assertEquals
import kotlin.test.assertNull

@Suppress("MagicNumber")
class PhotoTableTest {
    private val noon = StoryInstant(StoryDate(2031, 5, 9), StoryClock(720))
    private val phone = PhoneId("found")
    private val trips = PhotoTable.Album("trips", "Trips", phone)
    private val gate = Photo(AssetId("gate"), phone, "trips", after = 7)
    private val note = Photo(AssetId("note"), phone, kind = Photo.Kind.SCREENSHOT, deleted = noon)
    private val facts = mapOf(gate.asset to PictureFacts(made = noon, edited = false))
    private val table = PhotoTable(listOf(trips), listOf(gate, note), facts)

    private fun json(table: PhotoTable) = PhotoTable.TABLE.encode(table)

    private fun fault(
        vararg more: Photo,
        albums: List<PhotoTable.Album> = listOf(trips),
    ): String? {
        val table = PhotoTable(albums, listOf(gate, note, *more), facts)
        return table.fault()?.also { assertNull(read(table)) }
    }

    private fun read(table: PhotoTable) = PhotoTable.TABLE.decode(json(table))

    @Test
    fun `galleries survive the wire`() {
        assertNull(table.fault())
        assertEquals(table, read(table))
        assertEquals(30, table.keepDays)
    }

    @Test
    fun `what was thrown away stays thirty days, is there on its last day and then is gone`() {
        fun after(
            days: Long,
            minutes: Long = 0,
        ) = table.shelf(note, noon + days * 1_440 + minutes)
        assertEquals(Shelf.Bin(30), after(0))
        assertEquals(Shelf.Bin(30), after(0, 719))
        assertEquals(Shelf.Bin(29), after(0, 720))
        assertEquals(Shelf.Bin(1), after(29))
        assertEquals(Shelf.Bin(0), after(30))
        assertEquals(Shelf.Gone, after(31))
        assertEquals(Shelf.Album, table.shelf(gate, noon + 90_000))
    }

    @Test
    fun `nothing tells of a deletion that is still to come`() {
        assertEquals(Shelf.Album, table.shelf(note, noon + -1))
        assertEquals(Shelf.Album, table.shelf(note, null))
    }

    @Test
    fun `each phone may keep its own number of days`() {
        val week = PhotoTable(emptyList(), listOf(note), emptyMap(), 7)
        assertEquals(week, read(week))
        assertEquals(Shelf.Bin(0), week.shelf(note, noon + 7 * 1_440))
        assertEquals(Shelf.Gone, week.shelf(note, noon + 8 * 1_440))
        assertEquals("keepDays must be 1 or more, not 0", PhotoTable(emptyList(), emptyList(), emptyMap(), 0).fault())
    }

    @Test
    fun `one bad row closes the gallery instead of leaving a picture out in silence`() {
        val good = json(table)
        assertNull(PhotoTable.TABLE.decode(JsonObject(good + ("extra" to JsonPrimitive(1)))))
        val slips = listOf("\"gate\"" to "\"Bad Id\"", "screenshot" to "drawing", "\"after\":7" to "\"after\":-7")
        for ((from, to) in slips) {
            val bad = good.toString().replace(from, to)
            assertNull(PhotoTable.TABLE.decode(Json.parseToJsonElement(bad) as JsonObject), to)
        }
    }

    @Test
    fun `each fault is named`() {
        val frame = Photo(AssetId("run-1"), phone, burst = "run")
        assertEquals("gate lies twice on phone found", fault(gate.copy(album = null)))
        assertNull(fault(gate.copy(phone = PhoneId("spare"), album = null)))
        assertEquals("run-1 names album old, which is not there", fault(frame.copy(album = "old")))
        assertEquals("burst run has one frame, it needs 2 or more", fault(frame))
        assertNull(fault(frame, frame.copy(asset = AssetId("run-2"))))
        assertEquals("burst run lies in two places", fault(frame, gate.copy(asset = AssetId("run-2"), burst = "run")))
        val spare = PhotoTable.Album("spare", "Spare", PhoneId("spare"))
        val both = listOf(trips, spare)
        assertEquals("album spare holds no photo", fault(albums = both))
        val astray = frame.copy(album = "spare", burst = null)
        assertEquals("run-1 is on phone found, but album spare is on spare", fault(astray, albums = both))
        assertEquals("two albums are called trips", fault(albums = listOf(trips, trips)))
        val nameless = listOf(trips.copy(name = " "))
        assertEquals("album trips needs an id and a name, one line each", fault(albums = nameless))
    }

    @Test
    fun `a picture is made, then sent, then thrown away`() {
        fun fault(facts: PictureFacts) = PhotoTable(emptyList(), listOf(note), mapOf(note.asset to facts)).fault()
        assertNull(fault(PictureFacts(made = noon, sent = noon)))
        val late = "made (9 May 2031 12:01) is later than sent (9 May 2031 12:00)"
        assertEquals("note: $late", fault(PictureFacts(made = noon + 1, sent = noon)))
        val early = "note was deleted (9 May 2031 12:00) before it was made (9 May 2031 12:01)"
        assertEquals(early, fault(PictureFacts(made = noon + 1)))
        assertEquals("note: say at least one fact, and device and place in one line of text", fault(PictureFacts()))
    }
}
