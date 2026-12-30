package studio.surfaces.paper

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.kernel.AssetId
import studio.script.model.ir.Target

@Suppress("MagicNumber") // Bars on a page that is written here.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class BarSurfaceTest {
    @Test
    fun aWordSaysByHowManyLettersItIsWrong() =
        PaperPlay.of(PaperSample.covered) {
            assertFalse(says("Use this bar"))
            press("Covered, letters: 6")
            assertFalse(says("Use this bar"))
            pick("Weatherby")
            assertTrue(says("Weatherby is too long by 3"))
            pick("Lee")
            assertTrue(says("Lee is too short by 3"))
            // Nothing keeps the player from being wrong.
            assertTrue(says("Use this bar"))
            pick("Norton")
            assertFalse(says("too long") || says("too short"))
            assertTrue(sent.isEmpty())
        }

    @Test
    fun aHindiWordIsMeasuredAsItIsRead() =
        PaperPlay.of(PaperSample.hindi) {
            press("Covered, letters: 3")
            pick("पिता")
            assertTrue(says("पिता is too short by 1"))
            pick("सत्यवती")
            assertTrue(says("सत्यवती is too long by 1"))
            pick("रुक्मिणी")
            assertTrue(says("रुक्मिणी covers it exactly"))
        }

    @Test
    fun everyLineAndEveryBarSaysWhichCopyItIsOn() =
        PaperPlay.of(PaperSample.copies) {
            for (sheet in PaperSample.copies.copies()) {
                val copy = sheet.source.file.details.name
                val ink = sheet.bars.size
                val said = spoken().filter { copy in it }
                assertTrue("$said", said.any { "Black bars: $ink" in it })
                assertEquals("$said", 1, said.count { "The van came back" in it })
                assertEquals("$said", ink, said.count { "$copy. Covered, letters:" in it })
            }
            press("Copy of May. Covered, letters: 6")
            assertTrue(state(), says("Copy of May. Covered, letters: 6"))
        }

    @Test
    fun twoCopiesLetTheBarItselfBeTheAnswerAndCountTheirInk() =
        PaperPlay.of(PaperSample.copies) {
            assertTrue(says("Black bars: 1") && says("Black bars: 2"))
            press("Covered, letters: 6")
            pick("Use this bar")
            assertEquals(listOf(Target.Hotspot(AssetId("second"), "bar-1")), sent)
        }

    /** It was covered from the start. To leave it out would point at the other one, so it is touched and sent like any bar. */
    @Test
    fun aBarThatBothCopiesHaveCanBeTouchedAndIsAMiss() {
        val ask = PaperAsk("bars", "first", Target.Hotspot(AssetId("second"), "bar-1"), "second")
        PaperRound(listOf(PaperSample.copies), listOf(ask)).use { round ->
            round.read {
                for ((month, letters) in listOf("March" to 4, "May" to 4, "May" to 6)) {
                    press("Copy of $month. Covered, letters: $letters")
                    pick("Use this bar")
                }
            }
            assertEquals(listOf("missed", "missed", "sent"), round.heard)
            assertNull(round.prompt)
        }
    }

    @Test
    fun whatInkCoversIsNowhereToBeRead() =
        PaperPlay.of(PaperSample.copies) {
            // The older copy still has the word that the later one covers.
            val (before, after) = listOf("Copy of March", "Copy of May").map { copy -> spoken().filter { copy in it } }
            assertTrue("$before", before.any { "Norton" in it })
            assertTrue("$after", after.any { "Covered, letters: 6" in it })
            assertTrue("$after", after.none { "Norton" in it || '█' in it || '\u00a0' in it })
        }
}
