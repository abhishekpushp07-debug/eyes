package studio.ui.settings.panel

import studio.panel.AfterAnswer
import studio.panel.AfterQuestion
import studio.panel.Away
import studio.panel.BrokenHow
import studio.panel.LostWhy
import studio.script.model.words.P57AfterWords
import studio.script.model.words.P57PageWords
import studio.script.model.words.P57Words

/** Which words belong to what was written down. */
internal object PanelKeys {
    /** What is said last, when he has left. */
    val gone = listOf(P57PageWords.GONE_WHAT, P57PageWords.GONE_STAYS)

    fun of(why: LostWhy): String =
        when (why) {
            LostWhy.WHO -> P57Words.LOST_WHO
            LostWhy.WHAT_TO_DO -> P57Words.LOST_WHAT
            LostWhy.TOO_MUCH -> P57Words.LOST_MUCH
            LostWhy.NOT_BELIEVED -> P57Words.LOST_BELIEF
        }

    /** The three plain sentences of the letter. */
    val doorLetter = listOf(P57Words.DOOR_UNFINISHED, P57Words.DOOR_MARK, P57Words.DOOR_STAYS)

    fun of(says: CodeSays): String =
        when (says) {
            CodeSays.Paste -> P57Words.CODE_PASTE
            is CodeSays.More -> P57Words.CODE_MORE
            CodeSays.Whole -> P57Words.CODE_WHOLE
            CodeSays.Slip -> P57Words.CODE_SLIP
            CodeSays.NotThere -> P57Words.CODE_NONE
            CodeSays.OtherBuild -> P57Words.CODE_OTHER
        }

    fun of(question: AfterQuestion): String =
        when (question) {
            AfterQuestion.NEXT_TONIGHT -> P57AfterWords.AFTER_NEXT
            AfterQuestion.HARDEST -> P57AfterWords.AFTER_HARDEST
            AfterQuestion.REMEMBER -> P57AfterWords.AFTER_REMEMBER
        }

    fun of(answer: AfterAnswer): String =
        when (answer) {
            AfterAnswer.YES -> P57AfterWords.AFTER_YES
            AfterAnswer.MAYBE -> P57AfterWords.AFTER_MAYBE
            AfterAnswer.NO -> P57AfterWords.AFTER_NO
            AfterAnswer.PEOPLE -> P57AfterWords.AFTER_PEOPLE
            AfterAnswer.TASK -> P57AfterWords.AFTER_TASK
            AfterAnswer.PACE -> P57AfterWords.AFTER_PACE
            AfterAnswer.BELIEF -> P57AfterWords.AFTER_BELIEF
            AfterAnswer.NOTHING -> P57AfterWords.AFTER_NOTHING
            AfterAnswer.WROTE -> P57AfterWords.AFTER_WROTE
        }

    fun of(away: Away): String = if (away == Away.DAY) P57PageWords.ROW_STOP_DAY else P57PageWords.ROW_STOP_LONGER

    fun of(how: BrokenHow): String =
        when (how) {
            BrokenHow.FELL -> P57PageWords.ROW_BROKEN_FELL
            BrokenHow.RESTARTED -> P57PageWords.ROW_BROKEN_RESTARTED
            BrokenHow.BACKUP -> P57PageWords.ROW_BROKEN_BACKUP
        }
}
