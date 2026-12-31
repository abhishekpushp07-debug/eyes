package studio.panel

import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import studio.script.model.seal.BuildMark
import java.io.File
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** A page whose first line cannot be read: it is his, so it is kept. A new one begins, and it takes no yes for given. */
class PanelAsideTest {
    @get:Rule
    val disk: TemporaryFolder = TemporaryFolder()

    private val mark = BuildMark.create(ByteArray(BuildMark.LENGTH) { it.toByte() })
    private val yes = PanelYes(promise = ONE, counts = ONE, day = PanelDay(TODAY))
    private val drawer by lazy { File(disk.root, mark.value) }
    private val page by lazy { File(drawer, "page.jsonl") }

    private fun nextStart() = PanelDesk(disk.root, mark, ShownLine(MiniTitle::script)) { PanelNow(PanelDay(TODAY), 0) }

    private fun at(line: Int) = PanelLine(season = ONE, episode = ONE, line, edition = ONE)

    /** An evening is written, and then the first line of its page is damaged. Gives what lies on the disk. */
    private fun anEveningIsDamaged(line: Int): String {
        val desk = nextStart()
        desk.agree(yes)
        desk.lost(at(line), LostWhy.WHO)
        desk.say(PanelWords(at(line), PanelDay(TODAY), "$line of my words"))
        return page.readText().drop(1).also(page::writeText)
    }

    private fun others() = drawer.listFiles().orEmpty().filter { it.name.startsWith("page") && it != page }

    @Test
    fun theOldPageIsKeptAndNothingInItIsAssumed() {
        val old = anEveningIsDamaged(line = ONE)
        val desk = nextStart()
        assertEquals(listOf(old), others().map { it.readText() })
        assertTrue(desk.page.value.paper.aside)
        assertEquals(PanelYes(), desk.page.value.yes)
        assertEquals(emptyList(), desk.page.value.records)
        assertEquals(
            listOf("1 of my words"),
            desk.page.value.words
                .map { it.text },
        )
        desk.agree(yes)
        assertFalse("lost" in desk.handOver(), "what nobody can read is not handed over")
        assertTrue(
            nextStart()
                .page.value.paper.aside,
            "the next evening knows it, too",
        )
    }

    @Test
    fun aSecondDamagedPageDoesNotCoverTheFirst() {
        val both = setOf(anEveningIsDamaged(line = ONE), anEveningIsDamaged(line = TWO))
        nextStart()
        assertEquals(both, others().map { it.readText() }.toSet())
    }

    @Test
    fun whatHeDeletesIsDeletedInTheOldPageToo() {
        anEveningIsDamaged(line = ONE)
        val desk = nextStart()
        desk.agree(yes.copy(counts = null))
        desk.erase()
        assertEquals(emptyList(), others())
        assertFalse(desk.page.value.paper.aside)
    }

    @Test
    fun aPageThatIsWholeOrEmptyLeavesNothingBeside() {
        nextStart().agree(yes)
        assertFalse(
            nextStart()
                .page.value.paper.aside,
        )
        page.writeText("")
        assertFalse(
            nextStart()
                .page.value.paper.aside,
        )
        assertEquals(emptyList(), others())
    }

    private companion object {
        const val ONE = 1
        const val TWO = 2
        const val TODAY = 20_000
    }
}
