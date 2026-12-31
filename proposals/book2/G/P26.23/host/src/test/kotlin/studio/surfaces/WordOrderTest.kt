package studio.surfaces

import java.util.Collections
import org.junit.Assert.*
import org.junit.Test
import studio.kernel.Fold
import studio.kernel.ThreadId
import studio.script.model.ir.Phrase
import studio.script.model.ir.Target
import studio.ui.phone.pick.WordConfirmation

internal class WordOrderTest {
    private val raw = "𐐀𐐀 क का"
    private val attempt = WordConfirmation.Attempt(1, 2)
    private val item = Target.Message(ThreadId("sample"), Fold.normalize(raw))
    private val source = WordConfirmation.Source(attempt, item, raw)
    private val sent = mutableListOf<Phrase>()
    private val owner = WordConfirmation({ source }) { _, parent, phrase ->
        assertSame(attempt, parent)
        sent.add(phrase)
    }
    private val picker = checkNotNull(owner.open(source, listOf(0..3, 5..5, 7..8)))
    private val slot = WordReading("Start here", "End here", "Use as answer")

    private fun bind() = checkNotNull(slot.bind(picker))

    private fun sendThirdWord(page: WordReading.Page) {
        val start = page.rows[2].actions.single { it.label == "Start here" }
        assertTrue(start.perform())
        assertFalse(start.perform())
        assertTrue(page.rows.isEmpty())
        val selected = bind()
        val preview = selected.selection
        val send = checkNotNull(selected.answer)
        assertTrue(send.perform())
        assertFalse(send.perform())
        val phrase = sent.single()
        assertSame(item, phrase.of)
        assertEquals("raw dispatch", raw.substring(7, 9), phrase.words)
        assertEquals(phrase.words, preview)
        assertEquals(2..2, picker.state.range)
    }

    @Test fun thirdWordRetainsItsVowelSignWhenFoldedKeysAreIdentical() {
        assertEquals(Phrase(item, "क"), Phrase(item, "का"))
        val page = bind()
        assertEquals(listOf("𐐀𐐀", "क", "का"), page.rows.map { it.label })
        sendThirdWord(page)
    }

    @Test fun sharingRowsCannotChangeTheOrderOfALaterRead() {
        val page = bind()
        try {
            Collections.swap(page.rows, 1, 2)
        } catch (_: UnsupportedOperationException) {
            // Immutable rows are also safe to share.
        }
        sendThirdWord(page)
    }

    @Test fun sharingCommandsCannotPutTheSecondWordBehindTheThirdLabel() {
        val page = bind()
        val rows = page.rows
        try {
            val commands = rows[2].actions
            if (commands is MutableList) Collections.copy(commands, rows[1].actions)
        } catch (_: UnsupportedOperationException) {
            // An immutable command list also preserves the word binding.
        }
        assertEquals("का", page.rows[2].label)
        assertEquals(listOf("Start here", "End here"), page.rows[2].actions.map { it.label })
        sendThirdWord(page)
    }
}
