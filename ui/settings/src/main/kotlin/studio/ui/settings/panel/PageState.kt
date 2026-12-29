package studio.ui.settings.panel

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import studio.panel.PanelFile
import studio.panel.PanelWords
import studio.panel.PanelYes

/** What his page can do. All of it stays on this phone, except the file he saves himself. */
public interface PageActions {
    public fun agree(yes: PanelYes)

    public fun say(words: PanelWords)

    /** Deletes what was written down about his playing. */
    public fun erase()

    /** Opens the phone's own file dialog for this text. */
    public fun save(text: String)

    /**
     * Takes away the records, the words, the key of the door and the saves of the title. True when nothing is left of
     * them on this phone.
     */
    public suspend fun leave(): Boolean
}

/** [STUCK]: something could not be deleted, and he has to know. */
internal enum class Leaving { NO, ASKED, GOING, GONE, STUCK }

@Stable
public class PageState(
    private val actions: PageActions,
) {
    internal var leaving by mutableStateOf(Leaving.NO)
        private set

    /** Taking the promise back is leaving. The question then stands beside the promise, where he asked for it. */
    internal var byPromise by mutableStateOf(false)
        private set

    /** Taking it back holds from this moment on. What is there already stays until he says so. */
    internal fun count(
        page: PanelFile,
        on: Boolean,
    ): Unit = actions.agree(page.yes.copy(counts = WORDING.takeIf { on }))

    internal fun showRoad(
        page: PanelFile,
        on: Boolean,
    ): Unit = actions.agree(page.yes.copy(road = WORDING.takeIf { on }))

    internal fun tick(
        words: PanelWords,
        on: Boolean,
    ): Unit = actions.say(words.copy(ticked = on))

    internal fun erase(): Unit = actions.erase()

    internal fun save(page: PanelFile): Unit = actions.save(page.text())

    internal fun askToLeave(byPromise: Boolean = false) {
        if (leaving != Leaving.NO) return
        this.byPromise = byPromise
        leaving = Leaving.ASKED
    }

    internal fun stay() {
        if (leaving == Leaving.ASKED) leaving = Leaving.NO
    }

    internal suspend fun leave() {
        if (leaving != Leaving.ASKED && leaving != Leaving.STUCK) return
        var end = Leaving.STUCK
        leaving = Leaving.GOING
        try {
            if (actions.leave()) end = Leaving.GONE
        } finally {
            leaving = end
        }
    }
}

/** He took his yes back, and something is still there that he could have deleted. */
internal val PanelFile.offersToErase: Boolean get() = yes.counts == null && records.isNotEmpty()
