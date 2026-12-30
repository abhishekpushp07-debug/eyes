package studio.script.compiler

import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** A pin that is one picture of a clip, and the clip it needs. */
@Suppress("MagicNumber")
internal class PictureRulesTest {
    private fun faults(
        script: String,
        rows: String = REEL,
        clip: String = "door",
        vararg later: Evening,
    ) = FeedTitle(Evening(script, rows + PIN.replace("door", clip)), *later).faults

    @Test
    fun theClipComesBeforeThePin() {
        assertEquals(emptyList(), faults("$POSTED\n$CLOCK"))
        val late = "P01 is a picture of a clip, but the reel 'visit' (e1 line 5) does not come before it."
        assertEquals(
            listOf("e1.bind.toml:7 $late Put the pin below it on every road."),
            faults("@ Bruno\n$CLOCK\n$POSTED"),
        )
    }

    @Test
    fun theClipOfAnEarlierEveningIsEnough() {
        val pin = Evening("@ Bruno\n08:00 Bruno: Look again.\n$CLOCK", PIN)
        assertEquals(emptyList(), FeedTitle(Evening(POSTED, REEL), pin).faults)
    }

    @Test
    fun aClipThatOnlySomeRoadsBringIsNotEnough() {
        val fork = "@ Bruno\n? Wait for her?\n- [ok] Stay => You wait. {STAY}\n- [ok] Go => You leave. {GO}"
        val some = faults("$fork\n% IF STAY | She comes\n$POSTED\n% END\n@ Bruno\n22:10 Bruno: Well?\n$CLOCK").single()
        assertContains(some, "but on some roads the reel 'visit' (e1 line 8) does not come before it")
        assertTrue(some.endsWith("For example: e1 line 3 > Go"), some)
    }

    @Test
    fun theExampleIsTheShortestRoadThatIsStuck() {
        val fork = "@ Bruno\n? Wait for her?\n- [ok] Stay => You wait. {STAY}\n- [ok] Go => You leave. {GO}"
        val more = "@ Bruno\n? Tell her?\n- [ok] Yes => You do. {TOLD}\n- [ok] No => You wait."
        val down = "% IF TOLD | She takes it down\n@ Noticeboard · Ines\n* This message was deleted\n% END"
        val rows = "$REEL[[edit]]\nat = 'event(\"This message was deleted\")'\nof = 'message(page, \"Look who\")'\n"
        val evening = "$fork\n% IF STAY | She comes\n$POSTED\n$more\n% END\n$down\n@ Bruno\n22:10 Bruno: Well?\n$CLOCK"
        val some = faults(evening, rows).single()
        assertTrue(some.endsWith("For example: e1 line 3 > Go"), some)
    }

    @Test
    fun oneShowingOfTheClipIsEnough() {
        val again = REEL.replace("visit", "again").replace("Look who", "Once more")
        assertEquals(emptyList(), faults("$POSTED\n$CLOCK\n@ Noticeboard · Ines\n22:20 Ines: Once more.", REEL + again))
    }

    @Test
    fun aClipThatNobodyShowsIsNamed() {
        val says = "e1.bind.toml:7 P01 is a picture of a clip, but nothing in the story shows the clip"
        assertEquals(listOf("$says 'dor'. Did you mean 'door'?"), faults("$POSTED\n$CLOCK", clip = "dor"))
    }

    @Test
    fun aFilmInAMessageShowsItsClipToo() {
        val film = "[[art]]\nat = 'message(bruno, \"[video, 0.12]\")'\nassets = [\"door\"]\n"
        assertEquals(emptyList(), faults("@ Bruno\n22:05 Bruno: [video, 0.12]\n$CLOCK", film))
    }

    private companion object {
        const val POSTED = "@ Noticeboard · Ines\n22:05 Ines: Look who comes."
        const val CLOCK = "+ P01 | The clock over the door | Ten to seven."
        const val REEL =
            "[[reel]]\nid = \"visit\"\nat = 'message(page, \"Look who\")'\nclip = \"door\"\n" +
                "poster = \"door-still\"\nwords = \"A clock over a door.\"\n"
        const val PIN = "[[pin]]\nid = \"P01\"\nsource = 'moment(door, 288, 4)'\ngrant = \"manual\"\n"
    }
}
