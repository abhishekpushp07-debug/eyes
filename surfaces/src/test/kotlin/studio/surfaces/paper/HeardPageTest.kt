package studio.surfaces.paper

import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.paper.Papers

/** What stands on a picture is read by every eye. Whoever hears the table gets the same words, and none that only the light finds. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class HeardPageTest {
    @Test
    fun bothNotesAreReadOut() =
        HandNotes("note-a", "note-c", "same", "tail", "cross-stroke", "dot").use { notes ->
            val asked = notes.desk().question
            val question = Papers.Question("hand", asked.held.saying(MARCH), listOf(asked.others.single().saying(MAY)))
            PaperPlay.of(question) {
                assertTrue("${spoken()}", says("Note from March. $MARCH"))
                assertTrue("${spoken()}", says("Note from May. $MAY"))
            }
        }

    @Test
    fun thePadSaysItsInkAndKeepsItsNumberForTheLamp() =
        PaperPlay.of(Papers.Question("light", PaperSample.pressed.held.saying(INK))) {
            assertTrue("${spoken()}", says("Pad. $INK"))
            assertTrue("${spoken()}", spoken().none { "3864" in it })
        }

    @Test
    fun thePageBeforeTheLightSaysItsInkAndKeepsWhatLiesInThePaper() =
        PaperPlay.of(Papers.Question("layers", PaperSample.lit.held.saying(INK))) {
            assertTrue("${spoken()}", says("Receipt. $INK"))
            assertTrue("${spoken()}", spoken().none { "Tuesday" in it })
        }

    @Test
    fun aTornPieceAndAFoldedLetterAreReadOutToo() {
        for ((asked, name) in listOf(PaperSample.torn to "Upper half", PaperSample.folded to "Letter")) {
            PaperPlay.of(Papers.Question("fit", asked.held.saying(INK), asked.others)) {
                assertTrue("${spoken()}", says("$name. $INK"))
            }
        }
    }

    private fun Papers.Sheet.saying(words: String) =
        Papers.Sheet(
            file,
            source,
            size,
            traits,
            relief = relief,
            layers = layers,
            torn = torn,
            folds = folds,
            words = words,
        )

    private companion object {
        const val MARCH = "The grey parcel came at eight."
        const val MAY = "Do not ring the depot again."
        const val INK = "Please ask at the counter."
    }
}
