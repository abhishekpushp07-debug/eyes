package studio.ui.settings.panel

import studio.panel.LostWhy
import studio.script.model.words.P57Words

/** Which words belong to what was written down. */
internal object PanelKeys {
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
}
