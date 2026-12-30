package studio.script.compiler.book

import org.junit.Rule
import org.junit.rules.TemporaryFolder
import studio.kernel.AssetId
import studio.kernel.ContactId
import studio.kernel.PinId
import studio.kernel.PlaceId
import studio.kernel.ProblemCode
import studio.kernel.StoryClock
import studio.kernel.StoryDate
import studio.kernel.StoryInstant
import studio.kernel.ThreadId
import studio.script.model.ir.Body
import studio.script.model.ir.LogRowTarget
import studio.script.model.ir.Op
import studio.script.model.ir.Target
import studio.script.model.story.LaneId
import studio.script.model.story.TimelineTable
import studio.script.model.story.TimelineTable.Clock
import studio.script.model.story.TimelineTable.Fact
import studio.script.model.story.TimelineTable.Lane
import studio.script.model.story.Way
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

internal class TimelineBookTest {
    @get:Rule
    val temp = TemporaryFolder()

    private val title by lazy { SmallTitle(temp.root.toPath(), listOf(FIRST, SECOND), listOf(BIND), FILES) }
    private val library = PlaceId("west-library")
    private val yard = PlaceId("yard")
    private val nell = LaneId("nell")
    private val leaving = Target.Message(ThreadId("nell"), "I am leaving the desk now.")
    private val told = Target.Message(ThreadId("nell"), "The gate clock runs seven minutes fast.")
    private val register = LogRowTarget(AssetId("register"), LAST)

    @Test
    fun aGoodBookGivesTheExactTableOfEachEpisode() {
        val book = title.book(GOOD)
        val cart = Lane(LaneId("cart"), name = "The book cart")
        val facts =
            listOf(
                Fact(leaving, nell, minute("21:00"), place = library),
                Fact(register, nell, minute("0:05", NEXT_DAY), HALF_HOUR, yard, "gate"),
                Fact(Target.Pin(PinId("P01")), LaneId("cart"), minute("21:07"), SOME, yard, "gate"),
                Fact(Target.Line(AssetId("note"), LAST), LaneId("kit"), minute("21:15"), LONG),
            )
        val lanes = listOf(Lane(nell, ContactId("nell")), Lane(LaneId("kit"), ContactId("kit")), cart)
        val clock = Clock("gate", "Gate register", -FAST, told)
        val way = Way(library, yard, ROAD)
        val first = assertNotNull(book.table(title.episode(ONE)))
        assertEquals(TimelineTable(lanes, facts, listOf(clock), listOf(way), QUIET), first)
        val more = Fact(Target.Pin(PinId("P02")), LaneId("kit"), minute("23:30"), place = library)
        val second = assertNotNull(book.table(title.episode(TWO)))
        val clues = facts.filter { it.source is Target.Pin } + more
        val known = clock.copy(told = null)
        assertEquals(TimelineTable(lanes.drop(ONE), clues, listOf(known), listOf(way), QUIET), second)
        val packs = title.season.episodes.map { TimelineTable.TABLE.of(book.bind(it.pack)) }
        assertEquals(listOf<TimelineTable?>(first, second), packs)
        assertEquals(minute("23:58"), book.truth(facts[ONE]).at)
    }

    @Test
    fun aPackKnowsNoClockAndNoPlaceBeforeItsEpisodeDoes() {
        val late =
            """
            [[clock]]
            id = "photo"
            name = "The camera"
            slow = 3
            learned = 'message(nell, 23:40, "The camera was slow")'
            [[road]]
            from = "West Library"
            to = "Harbour"
            minutes = 20
            [[fact]]
            source = "pin(P01)"
            who = "kit"
            at = "28 Feb 2028 · 21:07"
            place = "West Library"
            clock = "photo"
            [[fact]]
            source = "pin(P02)"
            who = "kit"
            at = "28 Feb 2028 · 22:07"
            place = "Harbour"
            """.trimIndent()
        val book = title.book(late)
        val first = assertNotNull(book.table(title.episode(ONE)))
        assertEquals(emptyList(), first.clocks + first.ways)
        assertNull(first.facts.single().clock)
        val second = assertNotNull(book.table(title.episode(TWO)))
        assertEquals(listOf(SLOW), second.clocks.map { it.offset })
        assertEquals("photo", second.facts.first().clock)
        val packs = title.season.episodes.map { book.bind(it.pack) }
        assertEquals(second, TimelineTable.TABLE.of(packs.last()))
        assertEquals("Harbour", packs.last().places[PlaceId("harbour")])
        assertNull(packs.first().places[PlaceId("harbour")])
        val none = title.book("[[lane]]\nid = \"cart\"\nname = \"The book cart\"\n")
        assertEquals(title.season.episodes.map { it.pack }, title.season.episodes.map { none.bind(it.pack) })
    }

    @Test
    fun everyMistakeIsNamedAtItsLineWithWhatToWriteInstead() {
        for ((wrong, words) in MISTAKES) {
            val (from, to) = wrong
            val book = GOOD.replace(from, to)
            check(book != GOOD) { from }
            val problems = title.read(book).problemsOrEmpty()
            val (said, line) = assertNotNull(problems.singleOrNull(), "$to: $problems").at(book)
            assertEquals(ProblemCode.BIND_TIMELINE_INVALID, problems.single().code)
            assertEquals(TimelineBook.FILE, problems.single().ref?.file)
            assertContains(said, words)
            assertContains(line, to.lines().last())
        }
    }

    /** The player's phone finds a kept message by the words it shows, so the book may not promise any others. */
    @Test
    fun aMessageIsKnownByTheWordsThePhoneShows() {
        val phone = SmallTitle(temp.newFolder().toPath(), listOf(PHONE))
        val shown =
            phone.season.episodes
                .single()
                .pack.ops
                .filterIsInstance<Op.Say>()
                .map { it.body }
        assertEquals("The gate, twice.", (shown.first() as Body.Media).caption)

        fun read(source: String) = phone.read("[[fact]]\nsource = 'message(nell, $source)'\n")
        val good = mapOf("21:00, \"[2\"" to "The gate, twice.", "21:02, \"[forw\"" to "The tram is late.")
        for ((source, words) in good) {
            val table = read(source).getOrNull()?.table(phone.episode(ONE))
            assertEquals(Target.Message(ThreadId("nell"), words), table?.facts?.single()?.source)
        }
        assertContains(read("21:03, \"[photo\"").problemsOrEmpty().single().message, "no words of its own")
        for (source in listOf("21:04, \"I am going\"", "21:05, \"Going\"")) assertNotNull(read(source).getOrNull())
    }

    private fun minute(
        clock: String,
        day: Int = DAY,
    ) = StoryInstant(StoryDate(YEAR, MONTH, day), assertNotNull(StoryClock.parse(clock).getOrNull()))

    internal companion object {
        const val ONE = 1
        const val TWO = 2
        const val LAST = 2
        const val YEAR = 2028
        const val MONTH = 2
        const val DAY = 28
        const val NEXT_DAY = 29
        const val HALF_HOUR = 30
        const val SOME = 4
        const val LONG = 180
        const val ROAD = 12
        const val QUIET = 10
        const val FAST = 7
        const val SLOW = 3

        const val FIRST = """
            = EP 1 | A quiet evening | 28 Feb 2028 | A library closes while nobody counts the returns at all.
            * 20:00 · You are at West Library · the lamps go out
            @ Nell
            21:00 Nell: I am leaving the desk now.
            21:20 Nell: The gate clock runs seven minutes fast.
            + P01 | Gate picture | The picture shows 21.07.
            @ ARCHIVE · Returns
            27 Feb 2027 Kit: The cart has a squeak.
            ! 23:20 · Catalogue · Nothing is due.
        """
        const val PHONE = """
            = EP 1 | A quiet evening | 28 Feb 2028 | A library closes while nobody counts the returns at all.
            @ Nell
            21:00 Nell: [2 photos] The gate, twice.
            21:02 Nell: [forwarded] The tram is late.
            21:03 Nell: [photo]
            21:04 Nell: I am going home now.
            21:05 Nell: Going home.
            ! 23:20 · Catalogue · Nothing is due.
        """
        const val SECOND = """
            = EP 2 | The same evening | 28 Feb 2028 | Somebody counts the returns again and finds one missing.
            @ Nell
            23:40 Nell: The camera was slow by three.
            + P02 | Tram ticket | Stamped at 23.30.
            ! 23:59 · Catalogue · Nothing is due.
        """
        const val BIND = """
            [[log]]
            id = "gate-log"
            rows = [{ time = "20:50", text = "In" }, { time = "0:05", text = "Out" }]
            [[doc]]
            id = "note-page"
            template = "typewritten"
            pages = ["Closing list", "The last lamp goes out at 21.15"]
        """
        const val FILES = """
            [[folder]]
            id = "papers"
            name = "Papers"
            [[file]]
            id = "register"
            folder = "papers"
            name = "Register"
            kind = "log"
            date = "28 Feb 2028"
            log = "gate-log"
            visibleFrom = "always"
            [[file]]
            id = "note"
            folder = "papers"
            name = "Note"
            kind = "document"
            date = "28 Feb 2028"
            doc = "note-page"
            visibleFrom = "P01"
        """
        val GOOD =
            """
            shortest = 10
            [[lane]]
            id = "cart"
            name = "The book cart"
            [[clock]]
            id = "gate"
            name = "Gate register"
            fast = 7
            log = "register"
            learned = 'message(nell, 21:20, "The gate clock")'
            [[road]]
            from = "West Library"
            to = "Yard"
            minutes = 12
            [[fact]]
            source = 'message(nell, 21:00, "I am leaving")'
            place = "West Library"
            [[fact]]
            source = "row(register, 2)"
            who = "nell"
            place = "yard"
            until = "00:35"
            [[fact]]
            source = "pin(P01)"
            who = "cart"
            place = "Yard"
            at = "28 Feb 2028 · 21:07"
            clock = "gate"
            lasts = 4
            [[fact]]
            source = "line(note, 2)"
            who = "kit"
            at = "21:15"
            until = "0:15"
            [[fact]]
            source = "pin(P02)"
            who = "kit"
            place = "West Library"
            at = "28 Feb 2028 · 23:30"
            """.trimIndent()
        val MISTAKES =
            listOf(
                "shortest = 10" to "shortest = 0" to "1 or more",
                "minutes = 12" to "minutes = 12\nmiles = 3" to "\"miles\" means nothing here",
                "name = \"The book cart\"" to
                    "name = \"The book cart\"\n[[lane]]\nname = \"Kit\"\nid = \"kit\"" to "taken already",
                "fast = 7" to "fast = 7\nslow = 7" to "Write one: fast = 7, slow = 7",
                "fast = 7" to "camera = \"depot/store\"" to "No wall has a camera \"depot/store\"",
                "fast = 7" to "fast = 0" to "1 to 2880",
                "log = \"register\"" to "log = \"note\"" to "It has register",
                "learned = 'message(nell, 21:20, \"The gate clock\")'" to
                    "learned = 'message(nell, 21:20, \"The gate bell\")'" to "Copy its first words",
                "learned = 'message(nell, 21:20, \"The gate clock\")'" to
                    "learned = 'message(old-desk, \"The cart\")'" to "no minute",
                "from = \"West Library\"\nto = \"Yard\"" to "from = \"yard\"\nto = \"Yard\"" to "one place already",
                "minutes = 12" to "minutes = -1" to "0 to 2880",
                "minutes = 12" to "minutes = 2881" to "0 to 2880",
                "minutes = 12" to
                    "minutes = 12\n[[road]]\nminutes = 3\nto = \"West Library\"\nfrom = \"Yard\"" to
                    "Keep one of the two",
                "minutes = 12" to
                    "minutes = 12\n[[road]]\nminutes = 3\nfrom = \"Yard\"\nto = \"Yrad\"" to
                    "Nobody is ever at Yrad",
                "who = \"nell\"" to "who = \"nel\"" to "Write one of ash, nell, kit, cart",
                "place = \"yard\"" to "place = \"Harbour\"" to "Write one of West Library, Yard",
                "until = \"00:35\"" to "until = \"00:01\"" to "It begins at 00:05",
                "until = \"00:35\"" to "lasts = 3\nat = \"00:05\"" to "It says 00:05 itself",
                "until = \"00:35\"" to "clock = \"gate\"" to "is \"gate\" already",
                "place = \"yard\"\nuntil = \"00:35\"" to "until = \"00:35\"\nlasts = 30" to "not both",
                "row(register, 2)\"" to "row(register, 3)\"" to "rows 1 to 2",
                "source = \"pin(P01)\"" to "source = \"pin(P09)\"" to "No clue of the script is called P09",
                "at = \"28 Feb 2028 · 21:07\"" to "at = \"21:07\"" to "at = \"28 Feb 2028 · 21:07\"",
            )
    }
}
