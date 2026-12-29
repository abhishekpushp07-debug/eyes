package studio.ui.phone

import java.awt.Color
import java.awt.image.BufferedImage
import kotlin.test.*
import org.junit.Rule
import org.junit.rules.TemporaryFolder
import studio.script.model.Skill
import studio.ui.phone.guide.*

class TipsPageShotsTest {
    @get:Rule val directory = TemporaryFolder()

    @Test fun threeKnownRows() {
        val book = SkillBook(directory.root, "a")
        val words = mapOf(
            Skill.Choose to TipsPage.Words("Choice", "Tap a button"),
            Skill.Proof to TipsPage.Words("Proof", "Swipe a card"),
            Skill.Search to TipsPage.Words("Search", "Type in the field")
        )
        words.keys.forEach { book.record(it, SkillEvent.DoneUnaided) }
        val page = TipsPage()
        assertTrue(page.open(book, words::getValue))
        assertEquals(words.values.toList(), page.rows.map { it.words })
        val image = BufferedImage(320, 192, BufferedImage.TYPE_INT_RGB)
        val canvas = image.createGraphics()
        try {
            canvas.color = Color.WHITE
            for ((index, row) in page.rows.withIndex()) {
                val metrics = canvas.fontMetrics
                for ((line, text) in listOf(row.words.name, row.words.description).withIndex()) {
                    assertTrue(metrics.stringWidth(text) <= 288 && metrics.height <= 24)
                    val top = 64 * index + 8 + 24 * line
                    canvas.drawString(text, 16, top + metrics.ascent)
                    assertTrue((top until top + 24).any { y -> (16..303).any { image.getRGB(it, y) != Color.BLACK.rgb } })
                }
            }
        } finally {
            canvas.dispose()
        }
    }
}
