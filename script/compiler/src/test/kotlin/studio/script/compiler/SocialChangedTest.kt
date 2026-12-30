package studio.script.compiler

import studio.kernel.AssetId
import studio.kernel.ThreadId
import studio.script.compiler.FairEvenings.ADVICE
import studio.script.compiler.FairEvenings.BUS
import studio.script.compiler.FairEvenings.FORK
import studio.script.compiler.FairEvenings.FOUND
import studio.script.compiler.FairEvenings.GIVEN
import studio.script.compiler.FairEvenings.PIN
import studio.script.compiler.FairEvenings.POSTED
import studio.script.compiler.FairEvenings.STORY
import studio.script.compiler.FairEvenings.morning
import studio.script.compiler.FairEvenings.onlyIf
import studio.script.compiler.FairEvenings.refusals
import studio.script.model.ir.Moment
import studio.script.model.ir.RegionAt
import studio.script.model.ir.Stretch
import studio.script.model.ir.Target
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals

/** A post can get other words, and a reel can come down with every picture in it. Who comes later finds neither. */
@Suppress("MagicNumber")
internal class SocialChangedTest {
    private val asked = morning("22:30").script
    private val words = Target.Message(ThreadId("page"), "On the night bus")

    /** The post, then what happens on the page, then the question. */
    private fun after(
        change: String,
        rows: String,
    ) = Evening("$POSTED\n$PIN\n$change\n$asked", rows)

    @Test
    fun whoTakesAPinAfterTheChangeGetsTheOtherWords() {
        val before = Evening("$POSTED\n$PIN\n$asked\n@ Noticeboard · Ines\n$CHANGE", FOUND + CHANGED)
        assertEquals(emptyList(), refusals(before))
        val says = "the post (e1 line 3) has other words since e1 line 6"
        val gone = "seasons/s1/e1.story:9 \"Show him.\" cannot be answered any more: $says. $ADVICE."
        assertEquals(listOf(gone), refusals(after(CHANGE, FOUND + CHANGED)))
        val evening = Evening("$POSTED\n$PIN\n22:07 Orla: Good night.\n$CHANGE", FOUND + CHANGED)
        val later = refusals(evening, morning("08:00")).single()
        assertContains(later, "cannot be answered on every road: the post (e1 line 3) has other words since e1 line 7")
        assertContains(later, "For example: e1 line 5 > P01 left lying")
        assertEquals(emptyList(), refusals(after(CHANGE, GIVEN + CHANGED)), "He was given it before the change")
    }

    @Test
    fun aChangeOnOneRoadTakesThePinFromThatRoadAlone() {
        val some = "$FORK\n@ Noticeboard · Ines\n${onlyIf("STAY", CHANGE)}"
        val gone = refusals(after(some, FOUND + CHANGED)).single()
        assertContains(gone, "cannot be answered on every road: the post (e1 line 3) has other words since e1 line 12")
        assertContains(gone, "e1 line 7 > Stay")
        val given = "$POSTED\n$FORK\n@ Noticeboard · Ines\n${onlyIf("GO", PIN)}\n$CHANGE\n$asked"
        val left = refusals(Evening(given, GIVEN + CHANGED)).single()
        assertContains(left, "e1 line 6 > Stay", message = "Only who left was given it")
    }

    /** The post is still there to be touched, and no words change what its picture shows. */
    @Test
    fun aChangeOfWordsTakesNothingElse() {
        assertEquals(emptyList(), refusals(BUS, after(CHANGE, STORY + CHANGED)))
        assertEquals(emptyList(), refusals(after(CHANGE, REEL + CLOCK + CHANGED)))
        val down = refusals(BUS, after("$DOWN\n$CHANGE", STORY + TAKEN + CHANGED)).single()
        assertContains(down, "is deleted before it", message = "What came down stays down")
    }

    @Test
    fun wordsAreAnAnswerWhileTheyStandThere() {
        assertEquals(emptyList(), refusals(words, after("22:10 Orla: Good night.", "")))
        val gone = refusals(words, after(CHANGE, CHANGED)).single()
        assertContains(gone, "cannot be answered any more: the post (e1 line 3) has other words since e1 line 6")
        val longer = CHANGE.replace("the last bus", "the night bus. Number 12")
        assertEquals(emptyList(), refusals(words, after(longer, CHANGED)), "They are still among the new ones")
        val first = "22:06 · Ines changed it to"
        val second = "22:08 · Ines changed it to"
        val back = "* $first \"On the last bus.\"\n* $second \"On the night bus.\""
        val rows = listOf(first, second).joinToString("") { CHANGED.replace("Ines changed it to", it) }
        assertEquals(emptyList(), refusals(words, after(back, rows)), "She took the change back")
        val pin = refusals(after(back, FOUND + rows)).single()
        assertContains(pin, "has other words since e1 line 7", message = "What he keeps now is a line of its own")
    }

    /** Nobody names the message. Then the phone changes the last words of the writer on this page. */
    @Test
    fun aChangeWithoutARowIsOneOfTheLastWords() {
        assertContains(
            refusals(after(CHANGE, FOUND)).single(),
            "the post (e1 line 3) has other words since e1 line 6",
        )
        val later = "22:10 Ines: Nobody else here."
        assertEquals(emptyList(), refusals(after("$later\n$CHANGE", FOUND)), "It is the later line that changed")
        assertEquals(emptyList(), refusals(after("22:10 Bruno: Safe home.\n${CHANGE.replace("Ines", "Bruno")}", FOUND)))
        assertEquals(1, refusals(after("22:10 Ines: [photo]\n$CHANGE", FOUND)).size, "A picture has no words to change")
        assertEquals(emptyList(), refusals(after("@ Bruno\n$CHANGE", FOUND)), "Another page")
        assertEquals(
            emptyList(),
            refusals(after(CHANGE.replace("Ines", "Bruno"), FOUND)),
            "Bruno has said nothing here",
        )
        assertEquals(1, refusals(after("$CHANGE\n$later", FOUND)).size, "What she says after it does not count")
        val some = "$FORK\n@ Noticeboard · Ines\n${onlyIf("STAY", later)}\n$CHANGE"
        assertContains(refusals(after(some, FOUND)).single(), "e1 line 7 > Go")
    }

    /** One minute before it comes down the clip can be opened and stopped, one minute later it cannot. */
    @Test
    fun aPlaceInAClipIsAnAnswerWhileTheReelIsUp() {
        val up = Evening("$POSTED\n$asked\n@ Noticeboard · Ines\n22:31 Ines: So?\n$DOWN", REEL + TAKEN)
        val gone = Evening("$POSTED\n22:29 Ines: So?\n$DOWN\n$asked", REEL + TAKEN)
        val door = AssetId("door")
        for (answer in listOf(Moment(door, 288, 4), Stretch(door, 280, 292), RegionAt(door, 288, "clock"))) {
            assertEquals(emptyList(), refusals(answer, up), "$answer")
            val says = "cannot be answered any more: the reel 'door' (e1 line 3) is deleted before it"
            assertContains(refusals(answer, gone).single(), says, message = "$answer")
        }
        assertEquals(emptyList(), refusals(Moment(AssetId("yard"), 288), gone), "A clip that is no reel")
        val film = "[[art]]\nat = 'message(bruno, \"[video, 0.12]\")'\nassets = [\"door\"]\n"
        val sent = Evening("@ Bruno\n22:01 Bruno: [video, 0.12]\n${gone.script}", gone.rows + film)
        assertEquals(emptyList(), refusals(Moment(door, 288, 4), sent), "Bruno sent it too, and the question opens it")
        val some = "$FORK\n@ Bruno\n${onlyIf("STAY", "22:01 Bruno: [video, 0.12]")}\n${gone.script}"
        val once = Evening(some, gone.rows + film)
        assertEquals(emptyList(), refusals(Moment(door, 288, 4), once), "It opens it to whoever never got it as well")
    }

    /** What the clock over the door says can be seen while the reel is up, and only a picture of it says so. */
    @Test
    fun aPictureIsThereWhileItsReelIsUp() {
        val evening = Evening("$POSTED\n$PIN", REEL + CLOCK)
        assertEquals(emptyList(), refusals(evening, morning("08:05")))
        val down = Evening("$POSTED\n$PIN\n$DOWN", REEL + CLOCK + TAKEN)
        assertContains(refusals(down, morning("08:05")).single(), "the reel 'door' (e1 line 3) is deleted before it")
        val again = REEL.replace("id = \"door\"", "id = \"again\"").replace("On the night bus", "Once more")
        val twice = Evening("$POSTED\n22:06 Ines: Once more.\n$PIN\n$DOWN", REEL + again + CLOCK + TAKEN)
        assertEquals(emptyList(), refusals(twice, morning("08:05")), "The other reel shows the same clock")
    }

    private companion object {
        const val CHANGE = "* Ines changed it to \"On the last bus.\""
        const val CHANGED =
            "[[edit]]\nat = 'event(\"Ines changed it to\")'\nof = 'message(page, \"On the night bus\")'\n"
        const val CLOCK = "[[pin]]\nid = \"P01\"\nsource = 'moment(door, 288, 4)'\ngrant = \"manual\"\n"
        const val DOWN = "* This message was deleted"
        const val TAKEN =
            "[[edit]]\nat = 'event(\"This message was deleted\")'\nof = 'message(page, \"On the night bus\")'\n"
        const val REEL =
            "[[reel]]\nid = \"door\"\nat = 'message(page, \"On the night bus\")'\nclip = \"door\"\n" +
                "poster = \"door-still\"\nwords = \"The clock over the door.\"\n"
    }
}
