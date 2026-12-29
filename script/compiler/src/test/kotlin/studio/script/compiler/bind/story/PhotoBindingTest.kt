package studio.script.compiler.bind.story

import org.junit.Test
import studio.kernel.AssetId
import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.script.compiler.CheckedSeason
import studio.script.model.ir.Body
import studio.script.model.ir.Op
import studio.script.model.story.Photo
import studio.script.model.story.PhotoTable
import studio.script.model.story.PictureFacts
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull

@Suppress("MagicNumber")
class PhotoBindingTest {
    private fun compile(
        rows: String,
        phones: String? = PHONES,
        top: String = "",
    ): CheckedSeason {
        val bind = top + ART + rows.trimIndent()
        if (phones == null) return smallTitle(listOf(SCRIPT), mapOf(BIND to bind))
        // The chapter is told on the found phone, and its conversations carry the name of that phone.
        val script = SCRIPT.replace("* You are at North Gate", "# PHONE: Kit, from 11:50")
        val files = mapOf(BIND to bind.replace("message(nell", "message(found-nell"), "book/phones.toml" to phones)
        return smallTitle(listOf(script), files)
    }

    private fun table(
        rows: String,
        phones: String? = PHONES,
    ): PhotoTable {
        val season = compile(rows, phones)
        assertEquals(emptyList(), season.errors)
        return assertNotNull(PhotoTable.TABLE.of(season.episodes.single().pack))
    }

    /** The only fault of the rows. Its line is counted from the first of them. */
    private fun refused(
        rows: String,
        phones: String? = PHONES,
    ): Pair<Int?, String> {
        val problem: Problem = compile(rows, phones).errors.single()
        assertEquals(ProblemCode.BIND_ALBUM_INVALID, problem.code)
        return problem.ref?.line?.minus(ART.lines().size - 1) to problem.message
    }

    /** What the second of two rows is refused for. */
    private fun refusal(row: String): String {
        val (line, text) = refused("[[photo]]\nasset = \"yard\"\nphone = \"mine\"\n[[photo]]\nasset = \"gate\"\n$row")
        assertEquals(4, line)
        return text.removePrefix("[[photo]] ")
    }

    @Test
    fun `a full row reaches the pack and names the line that shows it`() {
        val season = compile(FULL)
        assertEquals(emptyList(), season.errors)
        val pack = season.episodes.single().pack
        val table = assertNotNull(PhotoTable.TABLE.of(pack))
        val (photo, plain) = table.photos
        val said = assertIs<Op.Say>(pack.ops[assertNotNull(photo.after)])
        assertEquals("Look at the wall.", assertIs<Body.Text>(said.body).text)
        assertEquals(listOf("trips", "found"), listOf(photo.album, photo.phone.value))
        assertEquals(Photo.Kind.SCREENSHOT, photo.kind)
        assertEquals("9 May 2031 11:58", photo.deleted?.let { "${it.date} ${it.clock}" })
        val facts = PictureFacts(photo.made, null, "Rear camera", "North Gate", false)
        assertEquals("10:00", facts.made?.clock?.format())
        assertEquals(mapOf(photo.asset to facts), table.facts)
        assertEquals("mine", plain.phone.value)
        assertNull(plain.after)
        assertEquals("Trips", table.albums.single().name)
    }

    @Test
    fun `a title that is one phone need not name it and may not`() {
        val photo = "[[photo]]\nasset = \"gate\"\n"
        assertEquals(PhotoTable.ONLY_PHONE, table(photo, null).photos.single().phone)
        val (_, named) = refused(photo + "phone = \"found\"", null)
        assertEquals("[[photo]] phone = \"found\" is not needed, this title is one phone", named)
        assertEquals("phone is missing, write one of mine, found", refusal(""))
        assertEquals("phone = \"other\" is unknown, write one of mine, found", refusal("phone = \"other\""))
        val album = "[[album]]\nid = \"old\"\nname = \"Old\"\n" + photo + "phone = \"found\"\nalbum = \"old\""
        assertContains(compile(album).errors.map { it.message }, "[[album]] phone is missing, write one of mine, found")
    }

    @Test
    fun `an album without rows, a burst of one and a deletion before the shutter are refused at their line`() {
        val found = "phone = \"found\"\n"
        val photo = "[[photo]]\nasset = \"gate\"\n$found"
        val empty = refused("$photo[[album]]\nid = \"old\"\nname = \"Old\"\n$found")
        assertEquals(4 to "[[album]] no photo says album = \"old\", add one or leave the album out", empty)
        assertEquals(
            "burst = \"run\" has one frame, add another or leave the key out",
            refusal(found + "burst = \"run\""),
        )
        val early = found + "made = \"9 May 2031, 10.00\"\ndeleted = \"9 May 2031, 09.00\""
        assertEquals("deleted = 9 May 2031 09:00 is before made = 9 May 2031 10:00", refusal(early))
        val days = compile(photo, top = "keepDays = 0\n").errors.single()
        assertEquals(1 to "keepDays = 0 must be 1 or more", days.ref?.line to days.message)
    }

    @Test
    fun `nobody throws away what is still to come`() {
        val row = "phone = \"found\"\nat = 'message(nell, 12.00, \"Just\")'\ndeleted = \"9 May 2031, "
        assertEquals(
            "deleted is 11:59 on 9 May 2031, but line 5 adds it at 12:00 on 9 May 2031",
            refusal(row + "11.59\""),
        )
        assertEquals(
            "12:00",
            table("[[photo]]\nasset = \"gate\"\n${row}12.00\"")
                .photos
                .single()
                .deleted
                ?.clock
                ?.format(),
        )
    }

    @Test
    fun `a picture cannot be made after the message that sends it, nor say two things`() {
        fun made(
            asset: String,
            at: String,
        ) = "[[photo]]\nasset = \"$asset\"\nphone = \"found\"\nmade = \"9 May 2031, $at\""
        val (_, late) = refused(made("wall", "12.01"))
        val sent = "later than the message that sends it, e1.story line 5 at 12:00 on 9 May 2031"
        assertEquals("[[photo]] made is 12:01 on 9 May 2031, $sent", late)
        val (_, two) = refused(made("wall", "09.00"))
        assertEquals("[[photo]] made says 09:00, but [[art]] for e1.story line 5 says taken = 10:00, say it once", two)
        val (_, by) = refused("[[photo]]\nasset = \"wall\"\nphone = \"found\"\ndevice = \"Drone\"")
        assertContains(by, "device says Drone, but [[art]] for e1.story line 5 says Rear camera")
        assertEquals(
            "12:06",
            table(made("door", "12.06"))
                .facts[AssetId("door")]
                ?.made
                ?.clock
                ?.format(),
        )
        assertContains(refused(made("door", "12.07")).second, "e1.story line 6 at 12:06")
    }
}

private const val BIND = "seasons/s1/e1.bind.toml"

private const val SCRIPT = """
= EP 1 | First | 9 May 2031 | A picture says two things.
* You are at North Gate
@ Nell
11:55 Nell: Look at the wall.
12:00 Nell: Just taken. [photo]
12:06 Nell: And the door. [photo]
@ Kit and Nell
12:08 Kit: This one is mine.
! 12:10 · Chats · Nell is calling
"""

private const val ART = """[[art]]
at = 'message(nell, "Just taken")'
assets = ["wall"]
taken = "10:00"
device = "Rear camera"
[[art]]
at = 'message(nell, "And the door")'
assets = ["door"]
"""

private const val FULL = """
[[album]]
id = "trips"
name = "Trips"
phone = "found"
[[photo]]
asset = "wall"
phone = "found"
album = "trips"
kind = "screenshot"
at = 'message(nell, 11.55, "Look at")'
made = "9 May 2031, 10.00"
place = "North Gate"
device = "Rear camera"
edited = false
deleted = "9 May 2031, 11.58"
[[photo]]
asset = "gate"
phone = "mine"
"""
