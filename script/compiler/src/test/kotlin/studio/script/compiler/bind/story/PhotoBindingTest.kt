package studio.script.compiler.bind.story

import org.junit.Test
import studio.kernel.PhoneId
import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.script.model.ir.Body
import studio.script.model.ir.Op
import studio.script.model.story.PhonesTable
import studio.script.model.story.Photo
import studio.script.model.story.PhotoTable
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@Suppress("MagicNumber")
class PhotoBindingTest {
    private val title =
        SmallTitle(
            """
            = EP 1 | First | 9 May 2031 | A picture says two things.
            * You are at North Gate
            @ Nell
            11:55 Nell: Look at the wall.
            12:00 Nell: Just taken. [photo]
            12:06 Nell: And the door. [photo]
            @ ARCHIVE · Old
            01 May 2031 Nell: Last year here.
            ! 12:10 · Chats · Nell is calling
            """,
            """
            [[art]]
            at = 'message(nell, "Just taken")'
            assets = ["wall"]
            taken = "10:00"
            [[art]]
            at = 'message(nell, "And the door")'
            assets = ["door"]
            """.trimIndent(),
        )

    private fun bind(
        text: String,
        phones: PhonesTable? = twoPhones,
    ) = rows(text).let {
        val art =
            title.tree.episodes
                .single()
                .bindings.overrides.art.values
        PhotoBinding(title.anchors, phones, art).read(it["album"].orEmpty(), it["photo"].orEmpty())
    }

    private fun table(
        text: String,
        phones: PhonesTable? = twoPhones,
    ): PhotoTable {
        val bound = bind(text, phones)
        val lowered = assertNotNull(bound.getOrNull(), bound.problemsOrEmpty().toString()).lower(title.lowered)
        return assertNotNull(lowered.getOrNull(), lowered.problemsOrEmpty().toString())
    }

    /** The only fault of a text, without the name of its table. */
    private fun refused(text: String): Problem {
        val bound = bind(text)
        val problem = bound.getOrNull()?.lower(title.lowered)?.problemsOrEmpty() ?: bound.problemsOrEmpty()
        assertEquals(ProblemCode.BIND_ALBUM_INVALID, problem.single().code)
        return problem.single()
    }

    /** What the second row is refused for. */
    private fun refusal(row: String): String {
        val problem = refused("[[photo]]\nasset = \"wall\"\nphone = \"mine\"\n[[photo]]\nasset = \"gate\"\n$row")
        assertEquals(4, problem.ref?.line)
        return problem.message.removePrefix("[[photo]] ")
    }

    @Test
    fun `a full row reaches the table and names the operation that shows it`() {
        val table = table(FULL_ROW)
        val photo = table.photos.first()
        val said = assertIs<Op.Say>(title.lowered.pack.ops[assertNotNull(photo.after)])
        assertEquals("Look at the wall.", assertIs<Body.Text>(said.body).text)
        assertEquals(listOf("trips", "found"), listOf(photo.album, photo.phone.value))
        assertEquals(Photo.Kind.SCREENSHOT, photo.kind)
        assertEquals("9 May 2031 11:30", photo.deleted?.let { "${it.date} ${it.clock}" })
        val facts = assertNotNull(table.facts[photo.asset])
        assertEquals("10:00", facts.made?.clock?.format())
        assertEquals(
            listOf("North Gate", "Rear camera", false, null),
            listOf(facts.place, facts.device, facts.edited, facts.sent),
        )
        assertNull(table.photos.last().after)
        assertEquals(setOf(photo.asset), table.facts.keys)
        assertEquals(
            table,
            PhotoTable.TABLE.of(
                title.lowered.pack.withTables(
                    mapOf("photos" to PhotoTable.TABLE.encode(table)),
                ),
            ),
        )
    }

    @Test
    fun `a title that is one phone need not name it and may not`() {
        assertEquals(PhotoTable.ONLY_PHONE, table("[[photo]]\nasset = \"gate\"", null).photos.single().phone)
        val named = bind("[[photo]]\nasset = \"gate\"\nphone = \"found\"", null).problemsOrEmpty().single()
        assertEquals("[[photo]] phone = \"found\" is not needed, this title is one phone", named.message)
        assertTrue(PhoneId.of(PhotoTable.ONLY_PHONE.value).getOrNull() != null)
    }

    @Test
    fun `each cell that cannot be read is said with a value that could be`() {
        assertEquals("phone is missing, write one of mine, found", refusal(""))
        assertEquals("phone = \"other\" is unknown, write one of mine, found", refusal("phone = \"other\""))
        val found = "phone = \"found\"\n"
        val moment = "made = \"yesterday\" is no moment, write a day and a clock like \"9 May 2031 14:05\""
        assertEquals(moment, refusal(found + "made = \"yesterday\""))
        val kind = "kind = \"drawing\" is unknown, write one of photo, screenshot, clip"
        assertEquals(kind, refusal(found + "kind = \"drawing\""))
        assertEquals("edited = \"maybe\" must be true or false", refusal(found + "edited = \"maybe\""))
        val asset = refused("[[photo]]\nasset = \"The Gate\"\n$found").message
        assertContains(asset, "asset = \"The Gate\" is no file id, write small letters, digits and hyphens")
        assertContains(refused("[[photo]]\n$found").message, "asset is missing")
    }

    @Test
    fun `an anchor must lead to a line that arrives`() {
        val row = "[[photo]]\nasset = \"gate\"\nphone = \"found\"\nat = "
        assertEquals(
            ProblemCode.BIND_ANCHOR_NOT_FOUND,
            bind("$row'message(nell, \"Never\")'").problemsOrEmpty().single().code,
        )
        val old = refused("$row'message(old, \"Last year\")'")
        assertContains(old.message, "at names a line of an old conversation, choose one that arrives")
    }

    @Test
    fun `an album without rows, a burst of one and a deletion before the shutter are refused at their line`() {
        val empty =
            refused(
                "[[photo]]\nasset = \"gate\"\nphone = \"found\"\n[[album]]\nid = \"old\"\nname = \"Old\"\nphone = \"found\"",
            )
        assertEquals("[[album]] no photo says album = \"old\", add one or leave the album out", empty.message)
        assertEquals(4, empty.ref?.line)
        val found = "phone = \"found\"\n"
        assertEquals(
            "burst = \"run\" has one frame, add another or leave the key out",
            refusal(found + "burst = \"run\""),
        )
        val early = found + "made = \"9 May 2031 10:00\"\ndeleted = \"9 May 2031 09:00\""
        assertEquals("deleted = 9 May 2031 09:00 is before made = 9 May 2031 10:00", refusal(early))
        assertEquals("album = \"old\" is not there, add an [[album]] with that id", refusal(found + "album = \"old\""))
    }

    @Test
    fun `a picture cannot be made after the message that sends it, nor say two times`() {
        val wall = "[[photo]]\nasset = \"wall\"\nphone = \"found\"\n"
        val late = refused(wall + "made = \"9 May 2031 12:01\"").message
        assertEquals("[[photo]] made = 9 May 2031 12:01 is later than the message that sends it, line 5 at 12:00", late)
        val two = refused(wall + "made = \"9 May 2031 09:00\"").message
        assertEquals("[[photo]] made = 9 May 2031 09:00, but [[art]] for line 5 says taken = 10:00, say it once", two)
        val door = "[[photo]]\nasset = \"door\"\nphone = \"found\"\nmade = \"9 May 2031 "
        assertEquals(
            "12:06",
            table("${door}12:06\"")
                .facts.values
                .single()
                .made
                ?.clock
                ?.format(),
        )
        assertContains(refused("${door}12:07\"").message, "line 6 at 12:06")
    }

    @Test
    fun `one file has one set of facts on every phone`() {
        val gate = "[[photo]]\nasset = \"gate\"\nphone = "
        val both = "[[photo]]\nasset = \"wall\"\nphone = \"mine\"\n$gate\"mine\"\nplace = \"Yard\"\n$gate\"found\"\n"
        val lost = refused(both)
        assertContains(lost.message, "a copy that lost or changed its facts needs its own file")
        assertEquals(8, lost.ref?.line)
        assertEquals(3, table(both + "place = \"Yard\"").photos.size)
    }
}

private const val FULL_ROW = """
[[album]]
id = "trips"
name = "Trips"
phone = "found"
[[photo]]
asset = "wall"
phone = "found"
album = "trips"
kind = "screenshot"
at = 'message(nell, 11:55, "Look at")'
made = "9 May 2031 10:00"
place = "North Gate"
device = "Rear camera"
edited = false
deleted = "9 May 2031 · 11:30"
[[photo]]
asset = "gate"
phone = "mine"
"""
