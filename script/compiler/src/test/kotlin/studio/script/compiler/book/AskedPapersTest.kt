package studio.script.compiler.book

import org.junit.Rule
import org.junit.rules.TemporaryFolder
import studio.script.compiler.book.AskedEvening.DAY
import studio.script.compiler.book.AskedEvening.DESK
import studio.script.compiler.book.AskedEvening.FORK
import studio.script.compiler.book.AskedEvening.LEAVES
import studio.script.compiler.book.AskedEvening.NIGHT
import studio.script.compiler.book.AskedEvening.asked
import studio.script.compiler.book.AskedEvening.span
import studio.script.compiler.book.BookPapersTest.Companion.fact
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals

/** Numbers, old chats, papers and evenings before this one. */
internal class AskedPapersTest {
    @get:Rule
    val temp = TemporaryFolder()

    @Test
    fun whatHeWritesToANumberIsHisOwn() {
        val lines = "21:10 ME: I am going.\n@ +44 001\n21:20 ME: Who is this?\n@ Nell\n21:29 ME: Good night."
        val book = fact("message(nell, 21:29, \"Good night\")")
        assertContains(temp.asked(lines, span("21:10", "21:29", ", ash"), book = book).single(), "fills it")
    }

    /** One number in two chats has two lines, and so have two people behind one number. */
    @Test
    fun everyNumberHasALineInEveryChat() {
        fun lines(
            one: String,
            chat: String,
            other: String,
        ) = "$LEAVES\n@ +44 001\n21:12 $one: Who is there?\n@ $chat\n21:20 $other: So?\n" +
            "@ +44 001\n21:25 $one: Me.\n@ Nell\n$NIGHT"
        val asked = span("21:12", "21:25", "")
        assertEquals(emptyList(), temp.asked(lines("Nell", "+44 001", "Kit"), asked))
        assertContains(temp.asked(lines("Nell", "+44 001", "Nell"), asked).single(), "fills it")
        assertEquals(emptyList(), temp.asked(lines("Kit", "GROUP · Night Desk", "Kit"), asked))
        val (told) = temp.asked(lines("Nell", "+44 001", "Kit"), span("21:12", "21:24", ""))
        assertContains(told, "nothing on the line of a number without a name begins at 21:24.")
    }

    /** An archive is closed until its file opens, and without a file for ever. */
    @Test
    fun anArchiveIsReadWhenItsFileOpens() {
        val old = "@ ARCHIVE · Returns\n26 Feb 2028 Nell: One is missing.\n27 Feb 2028 Nell: It is back.\n@ Nell\n"
        val asked = "span(\"26 Feb 2028, 00:00\", \"27 Feb 2028, 00:00\", nell)"
        assertContains(temp.asked("$old$LEAVES\n$NIGHT", asked).single(), "never reaches him")
        val open = "$old$LEAVES\n$NIGHT\n$CLUE"
        assertEquals(emptyList(), temp.asked(open, asked, files = ARCHIVE))
        val (late) = temp.asked("$old$LEAVES\n$NIGHT", asked, after = CLUE, files = ARCHIVE)
        assertContains(late, "comes after this question")
    }

    @Test
    fun noSilenceReachesOutOfAnotherNight() {
        fun seed(day: String) =
            "{ date = \"$day Feb 2028\", time = \"21:10\", sender = \"nell\", text = \"On the $day.\" }"
        val history = "[[seed]]\nthread = \"nell\"\nmessages = [${seed("22")}, ${seed("25")}]\n"
        val asked = "span(\"22 Feb 2028, 21:10\", \"25 Feb 2028, 21:10\", nell)"
        assertContains(temp.asked("$LEAVES\n$NIGHT", asked, history = history).single(), "from one night into another")
    }

    /** Kit was there in between, whichever way he went, so it is one long night for everybody. */
    @Test
    fun whoeverElseWasThereHoldsALongSilenceTogether() {
        fun seed(day: String) =
            "{ date = \"$day Feb 2028\", time = \"21:10\", sender = \"nell\", text = \"On the $day.\" }"
        val history = "[[seed]]\nthread = \"nell\"\nmessages = [${seed("22")}, ${seed("25")}]\n"
        val asked = "span(\"22 Feb 2028, 21:10\", \"25 Feb 2028, 21:10\", nell)"
        val kit = listOf("P01", "P02").map { fact("pin($it)", "who = \"kit\"\nat = \"24 Feb 2028 · 09:00\"") }
        val old = "+ P02 | Old ticket | Stamped on the 24th."
        val mill = "% IF MILL | the lane\n$CLUE\n% END"
        val hut = "% IF HUT | the path\n$old\n% END"
        val book = DESK + kit.joinToString("")
        val both = "$FORK\n$mill\n$hut\n$LEAVES\n$NIGHT"
        assertEquals(emptyList(), temp.asked(both, asked, history = history, book = book))
        val some = "$FORK\n$mill\n$LEAVES\n$NIGHT"
        val (told) = temp.asked(some, asked, history = history, book = book, after = old)
        assertContains(told, "not everybody can find that: it reaches from one night into another.")
        assertContains(told, "For example: e1 line 4 > The hut")
    }

    /** A paper opens with a clue, and its rows and its lines come with it. */
    @Test
    fun aPaperIsThereWhenItOpens() {
        val paper =
            "[[log]]\nid = \"gate-log\"\nrows = [{ time = \"21:20\", text = \"In\" }]\n" +
                "[[doc]]\nid = \"note-page\"\ntemplate = \"typewritten\"\npages = [\"Closing list\"]\n"
        val sources =
            listOf(
                fact("row(register, 1)", "who = \"nell\""),
                fact("line(note, 1)", "who = \"nell\"\nat = \"21:20\""),
            )
        for (source in sources) {
            val (fills) =
                temp.asked(
                    "$LEAVES\n$NIGHT\n$CLUE",
                    span("21:10", "21:29"),
                    binding = paper,
                    book = source,
                    files = PAPERS,
                )
            assertContains(fills, "of 21:20 fills it")
            assertEquals(
                emptyList(),
                temp.asked(
                    "$LEAVES\n$NIGHT",
                    span("21:10", "21:29"),
                    binding = paper,
                    after = CLUE,
                    book = source,
                    files = PAPERS,
                ),
            )
        }
    }

    /** Everybody has read what the evening before said to all, and nobody can lay its messages any more. */
    @Test
    fun onlyClocksAndCluesComeOverFromTheEveningBefore() {
        val before = evening("20:50 Nell: The gate clock runs fast.\n21:29 Nell: Good night.")
        val clock = "[[clock]]\nid = \"gate\"\nname = \"Gate register\"\nfast = 7\n"
        val seen = fact("pin(P01)", "who = \"nell\"\nat = \"$DAY · 21:27\"\nclock = \"gate\"")
        val told = clock + "learned = 'message(nell, 20:50, \"The gate\")'\n" + seen
        val lines = "$LEAVES\n21:30 Nell: Good night.\n$CLUE"
        assertEquals(emptyList(), temp.asked(lines, span("21:20", "21:30"), book = told, before = before))
        // The words are the same as yesterday, and only yesterday's are in the book.
        val two = "shortest = 1\n$DESK$plain"
        assertEquals(emptyList(), temp.asked(lines, span("21:27", "21:30"), book = two, before = before))
        val seed = "{ date = \"27 Feb 2028\", time = \"21:10\", sender = \"nell\", text = \"Hello.\" }"
        val history = "[[seed]]\nthread = \"nell\"\nmessages = [$seed]\n"
        val (gone) = temp.asked(lines, span("21:27", "21:29"), book = two, before = before, history = history)
        assertContains(gone, "belongs to episode 1, and only a clue is told again")
    }

    /** A clue is asked for again, for not everybody has it. */
    @Test
    fun aClueThatTellsOfAClockIsNotInEveryHand() {
        val before = evening("$FORK\n% IF MILL | the lane\n+ P02 | Gate picture | The gate clock runs fast.\n% END")
        val clock = "[[clock]]\nid = \"gate\"\nname = \"Gate register\"\nfast = 7\nlearned = \"pin(P02)\"\n"
        val seen = fact("pin(P01)", "who = \"nell\"\nat = \"$DAY · 21:27\"\nclock = \"gate\"")
        val (told) = temp.asked("$LEAVES\n$NIGHT\n$CLUE", span("21:20", "21:29"), book = clock + seen, before = before)
        assertContains(told, "not everybody can find that")
    }

    private fun evening(lines: String) =
        "= EP 1 | The evening before | $DAY | A library closes while nobody counts the returns at all.\n" +
            "* 20:00 · You are at West Library · the lamps go out\n@ Nell\n$lines\n! 23:20 · Catalogue · Nothing is due."

    private companion object {
        const val CLUE = "+ P01 | Tram ticket | Stamped at 21.27."
        const val FOLDER = "[[folder]]\nid = \"papers\"\nname = \"Papers\"\n"
        val plain = fact("pin(P01)", "who = \"nell\"\nat = \"$DAY · 21:27\"")

        fun file(
            id: String,
            kind: String,
            link: String,
        ) = "[[file]]\nid = \"$id\"\nfolder = \"papers\"\nname = \"$id\"\nkind = \"$kind\"\ndate = \"$DAY\"\n$link\n" +
            "visibleFrom = \"P01\"\n"

        val PAPERS =
            FOLDER + file("register", "log", "log = \"gate-log\"") + file("note", "document", "doc = \"note-page\"")
        val ARCHIVE = FOLDER + file("returns", "old-chat", "thread = \"old-desk\"")
    }
}
