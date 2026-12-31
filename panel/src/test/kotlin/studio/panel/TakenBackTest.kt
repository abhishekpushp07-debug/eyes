package studio.panel

import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import studio.script.model.seal.BuildMark
import java.io.File
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** What he changes or takes back is changed or gone at the next start as well, wherever the app was ended, on a full phone too. */
class TakenBackTest {
    @get:Rule
    val disk: TemporaryFolder = TemporaryFolder()

    private val mark = BuildMark.create(ByteArray(BuildMark.LENGTH) { it.toByte() })
    private val drawer by lazy { File(File(disk.root, "panel"), mark.value) }
    private val page by lazy { File(drawer, "page.jsonl") }
    private val day = PanelDay(SOME_DAY)
    private val here = PanelLine(season = ONE, episode = ONE, line = FEW, edition = ONE)
    private val yes = PanelYes(promise = ONE, counts = ONE, day = day)

    private fun nextStart() =
        PanelDesk(drawer.parentFile, mark, ShownLine(MiniTitle::script)) { PanelNow(day, HOUR_MS) }

    private fun lostOnce() =
        nextStart().apply {
            agree(yes)
            lost(here, LostWhy.WHO)
            say(PanelWords(here, day, "Who is she?", ticked = true))
        }

    private fun written() = nextStart().page.value

    /** No new file fits. What lies there already can still be made smaller, or thrown away. */
    private fun full(vararg files: String) {
        for (name in files) assertTrue(File(drawer, "$name.half").mkdir())
    }

    /** The new tap lies on the disk, and the app ends before the page is written anew without the earlier one. */
    @Test
    fun aSecondTapThatIsCutOffIsStillOneTap() {
        val desk = lostOnce()
        val before = page.readBytes()
        desk.tap(here, LostWhy.TOO_MUCH)
        page.writeBytes(before)
        assertEquals(listOf<PanelRecord>(PanelRecord.Lost(here, day, LostWhy.TOO_MUCH)), written().records)
        assertEquals(ONE, written().records.size, "and it stays so")
    }

    @Test
    fun whatHeErasesOnAFullPhoneDoesNotComeBack() {
        val desk = lostOnce()
        full("page.jsonl")
        desk.erase()
        assertFalse(desk.kept.value)
        assertEquals(emptyList(), written().records)
        assertEquals(yes, written().yes, "he erased what he did and not what he said")
    }

    @Test
    fun whoDoesNotWantToBeCountedOnAFullPhoneIsNotCountedTomorrow() {
        val desk = lostOnce()
        full("page.jsonl", "tapped.json")
        desk.tap(here)
        assertFalse(desk.kept.value)
        desk.agree(yes.copy(counts = null))
        val tomorrow = nextStart()
        assertEquals(yes.copy(counts = null), tomorrow.page.value.yes)
        assertFalse(tomorrow.counts)
    }

    @Test
    fun theWordsHeTakesBackOnAFullPhoneAreGoneTomorrow() {
        val desk = lostOnce()
        val other = PanelWords(here.copy(line = ONE), day, "Too long.", ticked = false)
        desk.say(other)
        full("words.jsonl")
        desk.say(PanelWords(here, day, "", ticked = false))
        assertFalse(desk.kept.value)
        assertEquals(listOf(other), written().words)
        desk.say(other.copy(text = "Too short."))
        assertEquals(listOf(other), written().words, "a new word needs room")
    }

    /** Not even that goes. Then he is asked once more, and nobody counts him against his will. */
    @Test
    fun aPageThatCannotBeMadeSmallerIsThrownAway() {
        val desk = lostOnce()
        full("page.jsonl")
        assertTrue(page.delete() && page.mkdir())
        desk.agree(yes.copy(counts = null))
        assertFalse(page.exists())
        assertNull(written().yes.counts)
    }

    /** The ring says "noted" when the disk has answered, and not when the finger has. */
    @Test
    fun aTapIsNotedOnceItLiesOnTheDisk() {
        val desk = lostOnce()
        val there = here.copy(line = ONE)
        assertNull(desk.noted.value)
        desk.tap(there)
        assertEquals(there, desk.noted.value)
        desk.tap(null)
        assertNull(desk.noted.value)
        full("tapped.json")
        desk.tap(there)
        assertNull(desk.noted.value)
    }

    private companion object {
        const val ONE = 1
        const val FEW = 3
        const val SOME_DAY = 20_000
    }
}
