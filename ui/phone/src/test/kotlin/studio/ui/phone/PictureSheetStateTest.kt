package studio.ui.phone

import org.junit.Test
import studio.kernel.StoryClock
import studio.kernel.StoryDate
import studio.kernel.StoryInstant
import studio.script.model.Words
import studio.script.model.story.PictureFacts
import studio.script.model.story.PictureFacts.Field
import studio.script.model.words.P58Words
import studio.ui.phone.media.PictureSheetState
import studio.ui.phone.media.SheetAnswers
import studio.ui.phone.media.labelsBeside
import studio.ui.phone.media.pictureSheetState
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@Suppress("MagicNumber") // Story days, minutes and the bits of five lines.
class PictureSheetStateTest {
    private val words = Words.of("en")
    private val full =
        PictureFacts(at(9, 1130), at(10, 1300), device = "Rear camera", place = "Gate 2", edited = false)

    private fun at(
        day: Int,
        minute: Int,
    ) = StoryInstant(StoryDate(2031, 5, day), StoryClock(minute))

    private fun sheet(facts: PictureFacts) = pictureSheetState(facts, words)

    private fun PictureSheetState.value(field: Field) = lines.single { it.field == field }.value

    /** Bit n of the number keeps or drops line n. */
    private fun part(bits: Int) =
        PictureFacts(
            made = full.made.takeIf { bits and 1 != 0 },
            sent = full.sent.takeIf { bits and 2 != 0 },
            device = full.device.takeIf { bits and 4 != 0 },
            place = full.place.takeIf { bits and 8 != 0 },
            edited = full.edited.takeIf { bits and 16 != 0 },
        )

    @Test
    fun `five lines in one order for all thirty two pictures`() {
        for (bits in 0 until 32) {
            val facts = part(bits)
            val lines = sheet(facts).lines
            assertEquals(Field.entries, lines.map { it.field })
            assertEquals(listOf("Made", "Sent", "Device", "Place", "Edited"), lines.map { it.label })
            for (line in lines) assertEquals(facts.records(line.field), line.value != null, "$bits ${line.field}")
        }
    }

    @Test
    fun `a line says what its own record says and nothing about another line`() {
        val alone = sheet(full.copy(sent = null)).value(Field.MADE)
        assertEquals(" 9 May 2031  18:50", alone)
        for (sent in listOf(at(9, 1130), at(9, 1131), at(30, 2))) {
            val lines = sheet(full.copy(sent = sent)).lines
            assertEquals(alone, lines[0].value)
            assertEquals(listOf("Rear camera", "Gate 2", "No"), lines.drop(2).map { it.value })
        }
    }

    @Test
    fun `the digits of made and sent stand in the same columns`() {
        val (made, sent) = sheet(full).lines.map { it.value }
        assertEquals(" 9 May 2031  18:50", made)
        assertEquals("10 May 2031  21:40", sent)
        // On the same day the date is still there. If it came and went, its coming would be a hint.
        assertEquals("10 May 2031  21:40", sheet(full.copy(made = full.sent)).value(Field.MADE))
    }

    @Test
    fun `a line without a record cannot be pressed whatever is asked`() {
        val answers = SheetAnswers(attach = { { true } }, answer = { true })
        for (bits in 0 until 32) {
            val facts = part(bits)
            for (line in sheet(facts).lines) {
                assertEquals(facts.records(line.field), answers.press(line) != null)
            }
        }
        assertTrue(sheet(full).lines.all { SheetAnswers().press(it) == null })
    }

    @Test
    fun `every recorded line answers with its own field`() {
        val sent = mutableListOf<Field>()
        val answers = SheetAnswers(answer = sent::add)
        for (line in sheet(full).lines) assertTrue(assertNotNull(answers.press(line)).invoke())
        assertEquals(Field.entries.toList(), sent.toList())
    }

    @Test
    fun `an open argument comes first and an expired offer does not answer the story`() {
        var story = 0
        var open = true
        var attached = 0
        val offer = {
            if (open) attached++
            open
        }
        val answers = SheetAnswers({ field -> offer.takeIf { field == Field.MADE } }, { ++story > 0 })
        val (made, sent) = sheet(full).lines
        val press = assertNotNull(answers.press(made))
        assertTrue(press())
        open = false
        assertFalse(press())
        assertEquals(1 to 0, attached to story)
        assertTrue(assertNotNull(answers.press(sent)).invoke())
        assertEquals(1, story)
    }

    @Test
    fun `labels stand beside on a small phone and above when the letters grow`() {
        assertTrue(labelsBeside(312f, 14f))
        assertFalse(labelsBeside(312f, 14f * 1.5f))
        assertTrue(labelsBeside(512f, 14f * 1.5f))
    }

    @Test
    fun `silence is said in words`() {
        assertNull(sheet(PictureFacts()).value(Field.PLACE))
        assertEquals("Not recorded", words.text(P58Words.UNKNOWN))
    }
}
