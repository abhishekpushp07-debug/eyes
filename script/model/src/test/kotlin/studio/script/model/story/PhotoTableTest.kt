package studio.script.model.story

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Test
import studio.kernel.AssetId
import studio.kernel.PhoneId
import studio.kernel.SeasonId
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
    private val gate =
        Photo(AssetId("gate"), phone, "trips", at = StoryLine(SeasonId("s1"), 1, 7), made = noon, edited = false)
    private val note = Photo(AssetId("note"), phone, kind = Photo.Kind.SCREENSHOT, deleted = noon)
    private val table = PhotoTable(listOf(trips), listOf(gate, note))

    private fun json(table: PhotoTable) = PhotoTable.TABLE.encode(table)

    private fun fault(
        vararg more: Photo,
        albums: List<PhotoTable.Album> = listOf(trips),
    ): String? {
        val table = PhotoTable(albums, listOf(gate, note, *more))
        val found = table.faults().map(RowFault::text).distinct()
        if (found.isNotEmpty()) assertNull(read(table))
        return found.singleOrNull()
    }

    private fun read(table: PhotoTable) = PhotoTable.TABLE.decode(json(table))

    @Test
    fun `galleries survive the wire`() {
        assertEquals(emptyList(), table.faults())
        assertEquals(table, read(table))
        assertEquals(30, table.keepDays)
        assertEquals(7, table.photos.first().after)
        assertEquals(mapOf(gate.asset to PictureFacts(made = noon, edited = false)), table.facts)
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
        val week = PhotoTable(emptyList(), listOf(note), 7)
        assertEquals(week, read(week))
        assertEquals(Shelf.Bin(0), week.shelf(note, noon + 7 * 1_440))
        assertEquals(Shelf.Gone, week.shelf(note, noon + 8 * 1_440))
        val never = PhotoTable(emptyList(), emptyList(), 0)
        assertEquals("keepDays = 0 must be 1 or more", never.faults().single().text)
    }

    @Test
    fun `one bad row closes the gallery instead of leaving a picture out in silence`() {
        val good = json(table)
        assertNull(PhotoTable.TABLE.decode(JsonObject(good + ("extra" to JsonPrimitive(1)))))
        val slips = listOf("\"gate\"" to "\"Bad Id\"", "screenshot" to "drawing", "s1/1:7" to "7")
        for ((from, to) in slips) {
            val bad = good.toString().replace(from, to)
            assertNull(PhotoTable.TABLE.decode(Json.parseToJsonElement(bad) as JsonObject), to)
        }
    }

    @Test
    fun `each fault is named`() {
        val frame = Photo(AssetId("run-1"), phone, burst = "run")
        assertEquals("gate is on phone found already", fault(gate.copy()))
        assertNull(fault(gate.copy(phone = PhoneId("spare"), album = null)))
        assertEquals("album = \"old\" is not there, add an [[album]] with that id", fault(frame.copy(album = "old")))
        assertEquals("burst = \"run\" has one frame, add another or leave the key out", fault(frame))
        assertNull(fault(frame, frame.copy(asset = AssetId("run-2"))))
        val pair = frame.copy(asset = AssetId("run-2"))
        val drawn = "burst holds photos of one camera, and this is a screenshot"
        assertEquals(drawn, fault(frame, pair.copy(kind = Photo.Kind.SCREENSHOT)))
        assertEquals("burst must be one line of text", fault(frame.copy(burst = ""), pair.copy(burst = "")))
        assertEquals(
            "at must point to a line of this episode",
            fault(frame.copy(burst = null, at = StoryLine(SeasonId("s1"), 1, -1))),
        )
        val apart = gate.copy(asset = AssetId("run-2"), burst = "run")
        assertEquals("burst = \"run\" lies in two albums or phones", fault(frame, apart))
        val spare = PhotoTable.Album("spare", "Spare", PhoneId("spare"))
        val both = listOf(trips, spare)
        assertEquals("no photo says album = \"spare\", add one or leave the album out", fault(albums = both))
        val astray = frame.copy(album = "spare", burst = null)
        assertEquals("album \"spare\" is on phone spare, but run-1 is on found", fault(astray, albums = both))
        assertEquals("id = \"trips\" is taken, give each album its own", fault(albums = listOf(trips, trips)))
        val nameless = listOf(trips.copy(name = " "))
        assertEquals("id and name must each be one line of text", fault(albums = nameless))
    }

    @Test
    fun `every bad row is reported at once and by its number`() {
        val lost = gate.copy(asset = AssetId("lost"), album = "old")
        val alone = note.copy(asset = AssetId("alone"), burst = "run")
        val rows = PhotoTable(listOf(trips), listOf(gate, lost, note, alone)).faults()
        assertEquals(listOf("photo" to 1, "photo" to 3), rows.map { it.table to it.row })
    }

    @Test
    fun `a picture is made before it is thrown away, and its file says one thing everywhere`() {
        assertNull(fault(note.copy(asset = AssetId("yard"), made = noon)))
        val early = "deleted = 9 May 2031 12:00 is before made = 9 May 2031 12:01"
        assertEquals(early, fault(note.copy(asset = AssetId("yard"), made = noon + 1)))
        assertEquals("device and place must each be one line of text", fault(note.copy(AssetId("yard"), place = " ")))
        val copy = gate.copy(phone = PhoneId("spare"), album = null)
        val other = "gate says something else in another row, a copy that lost or changed its facts needs its own file"
        assertEquals(other, fault(copy.copy(edited = null)))
        for (says in listOf(copy.copy(made = null, edited = null), copy.copy(made = noon + 1))) {
            val rows = PhotoTable(listOf(trips), listOf(gate, says)).faults()
            assertEquals(listOf(1 to other), rows.map { it.row to it.text }, "The first row speaks for the file")
        }
        assertNull(fault(copy.copy(asset = AssetId("forwarded"), made = null, edited = null)), "Nothing recorded")
    }
}
