package studio.script.compiler.check

import org.junit.Rule
import org.junit.rules.TemporaryFolder
import studio.kernel.Problem
import studio.script.compiler.book.SmallTitle
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Who is heard where. In the second episode Kit is at the old mill at 21:05, so each voice elsewhere is a warning. */
internal class SceneWalkTest {
    @get:Rule
    val temp = TemporaryFolder()

    /** Its minute is that of the line above, and the way from there may have taken an hour. */
    @Test
    fun aSceneWithoutAClockPutsNobodyAnywhere() {
        val scenes = "* 21:05 · You are at West Library · the lamps go out\n* You are at Yard · Kit: \"Mind the step.\""
        assertEquals(NONE, kit(scenes))
        assertEquals(ONE, kit(scenes.replace("* You are at Yard", "* 21:05 · You are at Yard")))
    }

    /** After the branch the minute is that of the library again, and the yard still has none of its own. */
    @Test
    fun aClockThatOnlyOneWayReadsTellsNobodyTheTime() {
        val scenes =
            "${FORK.replace("20:00", "21:05")}\n* You are at Yard · the gate is open\n" +
                "% IF HUT | the path\n* 21:30 · The clock strikes.\n% END\n* Kit: \"Come in.\""
        assertEquals(NONE, kit(scenes))
        assertEquals(ONE, kit(scenes.replace("* You are at Yard", "* 21:05 · You are at Yard")))
    }

    /** On one of the two ways the receiver is still in the hand, so the voice may come out of it. */
    @Test
    fun aCallOnOneWayMakesTheVoiceAfterItUnsure() {
        val scenes = "$FORK\n% IF HUT | the path\n* Calling · Kit · ringing\n% END\n$STRIKES Kit: \"Come in.\""
        assertEquals(NONE, kit(scenes))
        assertEquals(ONE, kit(scenes.replace("Calling · Kit · ringing", "The receiver is cold.")))
    }

    /** Who took the mill hears Kit in the library. Only who took the hut meets Kit there, and nobody does both. */
    @Test
    fun aVoiceThatFollowsOneAnswerIsHeardByNobodyElse() {
        val scenes =
            "* 21:05 · You are at West Library · the lamps go out\n? Where do you look first?\n" +
                "- [ok] The mill => Kit: \"Stay here.\" {MILL}\n- [ok] The hut => You take the path. {HUT}\n" +
                "* 21:05 · You are at Bridge · the water is high\n" +
                "% IF HUT | the path\n* 21:05 · You are at Hut · Kit: \"Come in.\"\n% END"
        assertEquals(NONE, kit(scenes, mill = false))
        assertEquals(ONE, kit(scenes.replace("IF HUT", "IF MILL"), mill = false))
        assertEquals(ONE, kit(scenes.substringBefore("% IF")))
    }

    /** The cast knows Kit by a number too. */
    @Test
    fun everyNameOfAPersonIsTheSameVoice() {
        assertEquals(ONE, kit("* 21:05 · You are at West Library · +44 001: \"The lamps are out.\""))
        assertEquals(NONE, kit("* 21:05 · You are at West Library · +44 002: \"The lamps are out.\""))
    }

    /** The gate register runs seven minutes fast. What counts is when it was, not what the register says. */
    @Test
    fun aWrongClockIsPutRightFirst() {
        val script =
            "* 20:00 · You are at Yard · the gate is open\n* 20:30 · You are at Bridge · the water is high\n" +
                "* 21:05 · You are at West Library · Kit: \"The lamps are out.\"\n@ Nell\n21:20 Nell: Good night.\n+ P01 | Tram ticket | Stamped."
        for ((shown, found) in listOf("21:12" to ONE, "21:05" to NONE)) {
            val book =
                "[[clock]]\nid = \"gate\"\nname = \"Gate register\"\nfast = 7\n" +
                    "learned = 'message(nell, 21:20, \"Good\")'\n" +
                    "[[fact]]\nsource = \"pin(P01)\"\nwho = \"kit\"\nplace = \"Yard\"\n" +
                    "clock = \"gate\"\nat = \"28 Feb 2028 · $shown\"\n"
            assertEquals(found, kit(script, book = book, mill = false), shown)
        }
    }

    /** A letter with its vowel sign is one letter. Cut between the two, the writer would read a word nobody wrote. */
    @Test
    fun aLongLineIsCutBetweenLetters() {
        val scene = "* 21:04 · You are at West Library · the lamps go out\n* 21:05 · Kit: \"${"कि".repeat(LONG)}\""
        val quoted = found(scene, null, true).single { "Kit" in it.message.lines().first() }.message.lines()[ONE]
        assertEquals("Kit: \"" + "कि".repeat(SHOWN) + "…", quoted.substringAfterLast(" · "))
        val short = found(scene.replace("कि".repeat(LONG), "कि".repeat(SHOWN.dec())), null, true)
        assertTrue(short.any { "कि\"" in it.message })
    }

    private fun kit(
        scenes: String,
        book: String? = null,
        mill: Boolean = true,
    ) = found(scenes, book, mill).count { "Kit" in it.message.lines().first() }

    private fun found(
        scenes: String,
        book: String?,
        mill: Boolean,
    ): List<Problem> {
        val evening = "$HEAD\n$scenes\n$TAIL"
        val title = SmallTitle(temp.newFolder().toPath(), if (mill) listOf(evening, MILL) else listOf(evening))
        return TwoPlacesCheck(title.input(), book?.let(title::book)).check()
    }

    private companion object {
        const val NONE = 0
        const val ONE = 1
        const val LONG = 70

        /** Of the 64 letters of a quote, the name and the quotation mark take six. */
        const val SHOWN = 58
        const val HEAD =
            "= EP 1 | A quiet evening | 28 Feb 2028 | A library closes while nobody counts the returns at all."
        const val TAIL = "! 23:20 · Catalogue · Nothing is due."
        const val STRIKES = "* 21:05 · The clock strikes."
        const val FORK =
            "* 20:00 · You are at West Library · the lamps go out\n? Where do you look first?\n" +
                "- [ok] The mill => You take the lane. {MILL}\n- [ok] The hut => You take the path. {HUT}"
        const val MILL = """
            = EP 2 | The same evening | 28 Feb 2028 | Somebody counts the returns again and finds one missing.
            * 21:01 · You are at Old Mill · the wheel stands still
            * 21:05 · Kit: "Nobody is here."
            ! 23:59 · Catalogue · Nothing is due.
        """
    }
}
