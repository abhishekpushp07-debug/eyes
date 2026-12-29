package studio.script.cli

import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import kotlin.test.assertContains
import kotlin.test.assertFalse

private const val FOUR = 4

/** Where the app fell over the writer has nothing to mend, and he should not look for it in his words. */
class PanelBrokenPageTest {
    @get:Rule val temporary = TemporaryFolder()

    @Test
    fun whatBrokeStandsBesideItsLineAndIsNobodysLoss() {
        val evening = PanelEvening(temporary.newFolder().toPath(), temporary.newFolder().toPath())
        repeat(FOUR) { evening.player("30, broken, Which number, FELL") }
        val few = evening.write()
        assertFalse("fall over" in few && "4 had" in few, "four are too few for a number")
        evening.player("30, broken, Which number, BACKUP", "29, left, Which number")
        val page = evening.write()
        assertContains(page, "<li>4 had the app fall over here</li>")
        assertContains(page, "<li>1 went on from an older copy of the save</li>")
        for (lost in listOf("Most were lost", "never came back")) assertFalse(lost in page, lost)
    }
}
