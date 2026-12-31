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
        val files = mapOf("seasons/s1/e1.bind.toml" to top + ART + rows.trimIndent())
        return smallTitle(listOf(SCRIPT), files + listOfNotNull(phones?.let { "book/phones.toml" to it }))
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
        val found = compile(rows, phones).errors
        val problem: Problem = assertNotNull(found.singleOrNull(), found.joinToString())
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

    /** The found phone is Kit's. His own picture lay in it, Nell's comes with her message. */
    @Test
    fun `a picture that somebody sends is not there before its message`() {
        fun row(asset: String) = "[[photo]]\nasset = \"$asset\"\nphone = \"found\""
        val text = "[[photo]] roof would lie there before e1.story line 11 brings it, write at = that message"
        assertEquals(1 to text, refused(row("roof")))
        table(row("roof") + "\nat = 'message(found-both, \"And this is\")'")
        val early = row("roof") + "\nat = 'message(mine-nell, \"Look at the wall\")'"
        assertEquals(1 to text, refused(early))
        val old = "[[photo]] barn would lie there before e1.story line 12 brings it, write at = that message"
        assertEquals(1 to old, refused(row("barn")))
        table(row("lane"))
        table(row("wall"))
        val alone = "[[photo]] wall would lie there before e1.story line 5 brings it, write at = that message"
        assertEquals(1 to alone, refused("[[photo]]\nasset = \"wall\"", phones = null))
    }

    /** The writer sorts his rows as he likes. The first message is the one that comes first in the story. */
    @Test
    fun `a picture that is sent twice is there from its first message on and says one thing`() {
        val hello = "= EP 1 | First | 9 May 2031 | One picture comes twice.\n@ Nell\n"
        val script =
            hello + "11:55 Nell: Look at the wall. [photo]\n12:00 Nell: Once more. [photo]\n! 12:10 · Chats · Hello"

        fun errors(
            row: String,
            taken: String = "",
        ): List<String> {
            val sent =
                listOf(
                    "Once more",
                    "Look at",
                ).map { "[[art]]\nat = 'message(mine-nell, \"$it\")'\nassets = [\"wall\"]\n" }
            val rows =
                sent.first() + taken + sent.last() +
                    "[[photo]]\nasset = \"wall\"\nat = 'message(mine-nell, \"Look at\")'\n$row"
            return smallTitle(listOf(script), mapOf("seasons/s1/e1.bind.toml" to rows)).errors.map { it.message }
        }
        assertEquals(emptyList(), errors(""))
        val told = errors("made = \"9 May 2031, 09.00\"\n", "taken = \"10:00\"\n").single()
        assertContains(told, "made says 09:00, but [[art]] for e1.story line 4 says taken = 10:00")
    }

    @Test
    fun `a picture sent in another episode is there after it and not before`() {
        val hello = "@ Nell\n10:00 Nell: Hello.\n! 10:05 · Chats · Nell is calling\n"
        val quiet = "= EP 1 | Quiet | 8 May 2031 | Nothing yet.\n$hello"
        val row = "[[photo]]\nasset = \"wall\"\n"
        val busy = SCRIPT.trimIndent().replace("EP 1", "EP 2")

        fun errors(vararg episodes: Pair<String, String>) =
            smallTitle(
                episodes.map { it.first },
                episodes.withIndex().associate { "seasons/s1/e${it.index + 1}.bind.toml" to it.value.second },
            ).errors.map { it.message }
        val text = "[[photo]] wall would lie there before e2.story line 5 brings it"
        assertEquals(
            listOf("$text, write the row into episode 2 with at = that message"),
            errors(
                quiet to row,
                busy to ART,
            ),
        )
        val later = quiet.replace("EP 1", "EP 2").replace("8 May", "10 May")
        assertEquals(emptyList(), errors(SCRIPT to ART, later to row))
    }

    @Test
    fun `nobody throws away what is still to come`() {
        val row = "phone = \"found\"\nat = 'message(mine-nell, 12.00, \"Just\")'\ndeleted = \"9 May 2031, "
        assertEquals(
            "deleted is 11:59 on 9 May 2031, but line 6 adds it at 12:00 on 9 May 2031",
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
    fun `a picture whose days are over before the evening begins is told`() {
        fun row(
            deleted: String,
            asset: String = "gate",
        ) = "[[photo]]\nasset = \"$asset\"\nphone = \"found\"\ndeleted = \"$deleted\""
        table(row("9 Apr 2031, 00.01"))
        val over = "deleted on 8 Apr 2031, its 30 days are over before this episode begins, so nobody can see it"
        assertEquals(1 to "[[photo]] $over, delete it later or raise keepDays", refused(row("8 Apr 2031, 23.59")))
        assertEquals(emptyList(), compile(row("8 Apr 2031, 23.59"), top = "keepDays = 31\n").errors)
        // The gallery has lost what the conversation still shows, and only this row says so.
        table(row("8 Apr 2031, 23.59", asset = "lane"))
    }

    @Test
    fun `a picture cannot be made after the message that sends it, nor say two things`() {
        fun made(
            asset: String,
            at: String,
        ) = "[[photo]]\nasset = \"$asset\"\nphone = \"found\"\nmade = \"9 May 2031, $at\""
        val (_, late) = refused(made("wall", "12.01"))
        val sent = "later than the message that sends it, e1.story line 6 at 12:00 on 9 May 2031"
        assertEquals("[[photo]] made is 12:01 on 9 May 2031, $sent", late)
        val (_, two) = refused(made("wall", "09.00"))
        assertEquals("[[photo]] made says 09:00, but [[art]] for e1.story line 6 says taken = 10:00, say it once", two)
        val (_, by) = refused("[[photo]]\nasset = \"wall\"\nphone = \"found\"\ndevice = \"Drone\"")
        assertContains(by, "device says Drone, but [[art]] for e1.story line 6 says Rear camera")
        assertEquals(
            "12:06",
            table(made("door", "12.06"))
                .facts[AssetId("door")]
                ?.made
                ?.clock
                ?.format(),
        )
        assertContains(refused(made("door", "12.07")).second, "e1.story line 7 at 12:06")
    }
}

private const val SCRIPT = """
= EP 1 | First | 9 May 2031 | A picture says two things.
* You are at North Gate
@ Nell
11:55 Nell: Look at the wall.
12:00 Nell: Just taken. [photo]
12:06 Nell: And the door. [photo]
# PHONE: Kit
@ Kit and Nell
12:08 Kit: This one is mine. [photo]
12:09 Nell: And this is my roof. [photo]
02 May 2031 Nell: An old one. [photo]
! 12:10 · Chats · Nell is calling
"""

private const val ART = """[[art]]
at = 'message(mine-nell, "Just taken")'
assets = ["wall"]
taken = "10:00"
device = "Rear camera"
[[art]]
at = 'message(mine-nell, "And the door")'
assets = ["door"]
[[art]]
at = 'message(found-both, "This one")'
assets = ["lane"]
[[art]]
at = 'message(found-both, "And this is")'
assets = ["roof"]
[[art]]
at = 'message(found-both, "An old one")'
assets = ["barn"]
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
at = 'message(mine-nell, 11.55, "Look at")'
made = "9 May 2031, 10.00"
place = "North Gate"
device = "Rear camera"
edited = false
deleted = "9 May 2031, 11.58"
[[photo]]
asset = "gate"
phone = "mine"
"""
