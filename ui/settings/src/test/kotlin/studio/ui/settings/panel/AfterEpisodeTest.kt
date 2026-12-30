package studio.ui.settings.panel

import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import studio.panel.AfterAnswer
import studio.panel.AfterQuestion
import studio.panel.BrokenHow
import studio.panel.LostWhy
import studio.panel.PanelDay
import studio.panel.PanelDesk
import studio.panel.PanelFile
import studio.panel.PanelLine
import studio.panel.PanelNow
import studio.panel.PanelRecord
import studio.panel.PanelReply
import studio.panel.PanelWords
import studio.panel.PanelYes
import studio.panel.ReplyAbout
import studio.script.model.seal.BuildMark
import studio.script.model.words.P57AfterWords
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull

@Suppress("MagicNumber") // Fixed places in a story that does not exist.
internal class AfterEpisodeTest {
    @get:Rule
    val disk: TemporaryFolder = TemporaryFolder()

    private val mark = BuildMark.create(ByteArray(BuildMark.LENGTH) { it.toByte() })
    private val today = PanelDay(20_000)
    private val end = PanelLine(season = 1, episode = 2, line = 90, edition = 1)

    /** Every call reads the disk again, as the next start of the app does. */
    private fun desk() = PanelDesk(disk.root, mark, { null }) { PanelNow(today, 0) }.also { it.agree(PanelYes(1, 1)) }

    private fun PanelDesk.ask() =
        AfterState(open(end), { question, answer -> answered(end, question, answer) }) { text, ticked ->
            say(PanelWords(end, today, text, ticked))
        }

    @Test
    fun neverWhileTheEndingIsInSight() {
        val first = PanelRecord.Finished(end.copy(episode = 1), today)
        val page =
            PanelFile(mark, records = listOf(first, PanelRecord.Finished(end, today), PanelRecord.Lost(end, today)))
        assertNull(episodeToAskAbout(page, endingInSight = true))
        assertEquals(end, episodeToAskAbout(page, endingInSight = false))
        assertNull(episodeToAskAbout(PanelFile(mark), endingInSight = false))
    }

    @Test
    fun threeQuestionsOneTapEachAndNeverTwice() {
        val desk = desk()
        val state = desk.ask()
        assertEquals(AfterQuestion.NEXT_TONIGHT, state.question)
        state.choose(AfterAnswer.YES)
        state.choose(AfterAnswer.YES)
        assertEquals(AfterQuestion.HARDEST, state.question, "a double tap answers one question")
        assertEquals(listOf(true, false, false), state.done)
        assertEquals(listOf(AfterQuestion.HARDEST, AfterQuestion.REMEMBER), desk().open(end))
        state.choose(AfterAnswer.PACE)
        state.finish()
        assertNull(state.question)
        val said =
            desk.page.value.records
                .map { (it as PanelRecord.Answer).answer }
        assertEquals(listOf(AfterAnswer.YES, AfterAnswer.PACE, null), said)
        assertEquals(emptyList(), desk().open(end))
    }

    @Test
    fun oneTapPassesAllByAndIsRemembered() {
        desk().ask().skip()
        assertEquals(emptyList(), desk().open(end))
        assertNull(desk().ask().question)
    }

    @Test
    fun hisWordsStayHereUntilHeTicksThem() {
        val hidden = "The letter under the stairs"
        val state = desk().ask()
        state.choose(AfterAnswer.NO)
        state.choose(AfterAnswer.NOTHING)
        assertFalse(state.ticked)
        state.words.setTextAndPlaceCursorAtEnd(" $hidden\n")
        state.finish()
        val page = desk().page.value
        assertEquals(PanelWords(end, today, hidden, ticked = false), page.words.single())
        assertFalse(hidden in page.text())
        assertEquals(P57AfterWords.WORDS_STAY, wordsFate(ticked = false))
    }

    @Test
    fun aReplyIsShownOnceAndOnlyToWhoSaidIt() {
        val mine =
            PanelReply(
                end.copy(line = 40),
                until = 44,
                clock = "21:14",
                text = "The hint now says what the pin is for.",
            )
        val foreign = mine.copy(at = end.copy(line = 60), until = 70)
        val desk = desk()
        assertEquals(emptyList(), desk.replies(listOf(mine, foreign)))
        desk.lost(end.copy(line = 42), LostWhy.WHAT_TO_DO)
        val state = ReplyState(desk.replies(listOf(mine, foreign)), desk::read)
        assertEquals(mine, state.reply)
        assertEquals(listOf(mine), desk().replies(listOf(mine, foreign)), "he was called away before he had read it")
        state.putAway(mine)
        assertNull(state.reply)
        assertEquals(emptyList(), desk().replies(listOf(mine, foreign)))
    }

    @Test
    fun nothingSaysThatItWasChangedWhereItStaysAsItIs() {
        val reply = PanelReply(end, clock = "21:14", text = "He is meant to be a stranger here.")
        assertEquals(P57AfterWords.REPLY_CHANGED, replyLead(reply))
        for (about in ReplyAbout.entries - ReplyAbout.CHANGED) assertNull(replyLead(reply.copy(about = about)))
        assertNull(replyLead(reply.copy(broke = BrokenHow.FELL)), "it was never the story that was unclear")
        assertNull(replyLead(reply.copy(wrote = PanelDay(end.line))), "he never said that it was")
    }
}
