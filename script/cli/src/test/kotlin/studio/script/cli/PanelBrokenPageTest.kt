package studio.script.cli

import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import studio.panel.BrokenHow
import studio.panel.PanelReply
import java.nio.file.Files
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFalse

private const val FOUR = 4

/** Where the app fell over the writer has nothing to mend, and he should not look for it in his words. */
class PanelBrokenPageTest {
    @get:Rule val temporary = TemporaryFolder()

    @Test
    fun whatBrokeStandsBesideItsLineAndIsNobodysLoss() {
        val evening = PanelEvening(temporary.newFolder().toPath(), temporary.newFolder().toPath())
        repeat(FOUR) { evening.player("30, broken, Which number, FELL") }
        assertFalse("fall over" in evening.write(), "four are too few for a number")
        evening.player("30, broken, Which number, BACKUP", "29, left, Which number")
        val page = evening.write()
        assertContains(page, "<li>4 had the app fall over here</li>")
        assertContains(page, "<li>1 went on from an older copy of the save</li>")
        for (lost in listOf("Most were lost", "never came back")) assertFalse(lost in page, lost)
        assertContains(page, "Nobody was lost at a line that can be counted.")
    }

    /** One line can lose somebody and fall over under somebody else. The page saves only what stands in one of its boxes. */
    @Test
    fun twoAnswersAtOneLineAreBothStillThereToBeSaved() {
        val evening = PanelEvening(temporary.newFolder().toPath(), temporary.newFolder().toPath())
        val lost = PanelReply(evening.record("0, lost, Which number").at, clock = "23:50", text = "It is said now.")
        val both = listOf(lost, lost.copy(text = "It stays up.", broke = BrokenHow.FELL))
        Files.writeString(evening.folder.resolve(PanelReply.FILE), PanelReply.write(both))
        val boxes = Regex("data-reply=\"(.*?)\">(.*?)</textarea>").findAll(evening.write()).map { it.groupValues }
        val saved = boxes.flatMap { (_, reply, text) -> PanelReply.read(plain(reply)).map { it.copy(text = text) } }
        assertEquals(both, saved.toList())
    }

    private fun plain(text: String) = text.replace("&quot;", "\"").replace("&amp;", "&")
}
