package studio.panel

import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import studio.script.model.seal.BuildMark
import java.io.File
import kotlin.test.assertEquals

/** An answer of the writer, and the three questions, on the disk. Broken by S15: no other test noticed these. */
class AnswerPutAwayTest {
    @get:Rule
    val disk: TemporaryFolder = TemporaryFolder()

    private val folder by lazy { File(disk.root, "panel") }
    private val mark = mark(ONE)
    private val today = PanelNow(PanelDay(SOME_DAY), HOUR_MS)
    private val answer = PanelReply(at(ONE), until = MANY, clock = "21:14", text = "We changed the hint.")

    private fun mark(seed: Int) = BuildMark.create(ByteArray(BuildMark.LENGTH) { (it * seed).toByte() })

    private fun nextStart(who: BuildMark = mark) = PanelDesk(folder, who, ShownLine(MiniTitle::script)) { today }

    private fun at(line: Int) = PanelLine(season = ONE, episode = ONE, line, edition = ONE)

    private fun lost(who: BuildMark = mark) =
        nextStart(who).apply {
            agree(PanelYes(promise = ONE, counts = ONE, day = today.day))
            lost(at(FEW), LostWhy.WHO)
        }

    /** The phone has no room left for this one file. */
    private val full by lazy { File(File(folder, mark.value), "replies.jsonl") }

    @Test
    fun twoOnOnePhoneEachReadTheirOwnAnswer() {
        val other = mark(FEW)
        lost()
        lost(other)
        nextStart().read(answer)
        assertEquals(emptyList(), nextStart().replies(listOf(answer)))
        assertEquals(listOf(answer), nextStart(other).replies(listOf(answer)), "the other one has not read it")
    }

    @Test
    fun aFullPhoneLetsHimPastTheAnswer() {
        val desk = lost()
        full.mkdirs()
        desk.read(answer)
        assertEquals(listOf(answer), nextStart().replies(listOf(answer)), "it could not be written down")
    }

    /** The page, his words and his tap are written as soon as there is room. */
    @Test
    fun whatHePutAwayOnAFullPhoneIsWrittenDownWhenThereIsRoom() {
        val desk = lost()
        full.mkdirs()
        desk.read(answer)
        full.delete()
        desk.answered(at(MANY), AfterQuestion.HARDEST, null)
        assertEquals(emptyList(), nextStart().replies(listOf(answer)))
    }

    @Test
    fun theFirstEveningOfTheNextSeasonIsAskedAboutToo() {
        val desk = lost()
        for (question in AfterQuestion.entries) desk.answered(at(MANY), question, null)
        assertEquals(emptyList(), nextStart().open(at(MANY)))
        assertEquals(AfterQuestion.entries, nextStart().open(at(MANY).copy(season = FEW)))
    }

    private companion object {
        const val ONE = 1
        const val FEW = 3
        const val MANY = 9
        const val SOME_DAY = 20_000
    }
}
