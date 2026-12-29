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
}
