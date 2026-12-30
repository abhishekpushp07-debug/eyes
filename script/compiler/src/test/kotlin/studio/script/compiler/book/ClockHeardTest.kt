package studio.script.compiler.book

import org.junit.Rule
import org.junit.rules.TemporaryFolder
import studio.kernel.PinId
import studio.script.compiler.book.BookPapersTest.Companion.fact
import studio.script.model.ir.Target
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals

/** A clock that one road alone tells of is no secret kept from the others: the next episode would tell them. */
internal class ClockHeardTest {
    @get:Rule
    val temp = TemporaryFolder()

    private val title by lazy {
        SmallTitle(temp.root.toPath(), listOf(FIRST, SECOND), listOf(TimelineBookTest.BIND), TimelineBookTest.FILES)
    }

    @Test
    fun aClockGoesOnOnlyWhenEverybodyHasReadOfIt() {
        for (some in listOf(BRANCH_FIRST, BRANCH_LAST, "row(register, 1)", "line(note, 1)")) {
            val (told, line) = title.refused(clock(some) + CLUE)
            assertEquals("learned = '$some'", line)
            assertContains(told, "Not every player has read this, and episode 2 needs the clock")
            assertContains(told, "pin(")
            assertEquals(listOf("gate"), clocks(clock(some) + HERE).first().map { it.id })
        }
        val other = clock(BEFORE).replace("gate", "photo") + CLUE.replace("gate", "photo")
        assertEquals(listOf("photo"), clocks(clock(BRANCH_LAST) + HERE + other).last().map { it.id })
        for (all in listOf(BEFORE, BEHIND)) {
            val known = clocks(clock(all) + CLUE)
            assertEquals(listOf(true, false), known.map { it.single().told is Target.Message })
        }
    }

    /** Only clues travel, and the board asks again whether he has this one. */
    @Test
    fun aClockOnAClueStaysWithTheClue() {
        val known = clocks(clock("pin(P03)") + CLUE)
        assertEquals(listOf(P03, P03), known.map { it.single().told })
    }

    @Test
    fun aLaterEpisodeIsTheFirstToTellOfTheClockAndTheLast() {
        val late = clocks(clock("message(nell, 23:41, \"The gate too\")") + CLUE)
        assertEquals(listOf(NONE, ONE), late.map { it.size })
    }

    private fun clocks(book: String) =
        with(title.book(book)) { listOf(ONE, TWO).map { table(title.episode(it))?.clocks.orEmpty() } }

    private fun clock(learned: String) =
        "[[clock]]\nid = \"gate\"\nname = \"Gate register\"\nfast = 7\nlearned = '$learned'\n"

    private companion object {
        const val NONE = 0
        const val ONE = 1
        const val TWO = 2
        val P03 = Target.Pin(PinId("P03"))
        const val BEFORE = "message(nell, 21:19, \"Listen\")"
        const val BRANCH_FIRST = "message(nell, 21:20, \"The gate clock\")"
        const val BRANCH_LAST = "message(nell, 21:22, \"Seven\")"
        const val BEHIND = "message(nell, 21:30, \"Good night\")"
        val CLUE = fact("pin(P01)", "who = \"kit\"\nat = \"28 Feb 2028 · 21:07\"\nclock = \"gate\"")
        val HERE = fact("row(register, 2)", "who = \"kit\"\nclock = \"gate\"")

        const val FIRST = """
            = EP 1 | A quiet evening | 28 Feb 2028 | A library closes while nobody counts the returns at all.
            * 20:00 · You are at West Library · the lamps go out
            @ Nell
            21:00 Nell: I am leaving the desk now.
            + P01 | Gate picture | The picture shows 21.07.
            ? Ask Nell?
            - [ok] Yes => {ASKED}
            - [ok] No => Fine.
            21:19 Nell: Listen, somebody is there.
            % IF ASKED | One road
            21:20 Nell: The gate clock runs fast.
            + P03 | Gate clock | Seven minutes fast.
            21:22 Nell: Seven minutes, I think.
            % END
            21:30 Nell: Good night.
            ! 23:20 · Catalogue · Nothing is due.
        """
        const val SECOND = """
            = EP 2 | The same evening | 28 Feb 2028 | Somebody counts the returns again and finds one missing.
            @ Nell
            23:40 Nell: The camera was slow by three.
            23:41 Nell: The gate too, by the way.
            ! 23:59 · Catalogue · Nothing is due.
        """
    }
}
