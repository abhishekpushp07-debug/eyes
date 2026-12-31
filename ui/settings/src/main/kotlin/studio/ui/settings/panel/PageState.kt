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
     * Takes away the records, the words, the key of the door and the saves of the title. [done] is told true when nothing
     * is left of them on this phone. The work goes on when this page goes away, and is always told how it ended.
     */
    public fun leave(done: (Boolean) -> Unit)
}

/** [STUCK]: something could not be deleted, and he has to know. */
internal enum class Leaving { NO, ASKED, GOING, GONE, STUCK }

@Stable
public class PageState(
    private val actions: PageActions,
) {
    internal var leaving by mutableStateOf(Leaving.NO)
        private set

    /** While he is leaving, nothing may come between: no way back into a page that is going, and no door over it. */
    public val going: Boolean get() = leaving == Leaving.GOING
    public val gone: Boolean get() = leaving == Leaving.GONE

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

    internal fun leave() {
        if (leaving != Leaving.ASKED && leaving != Leaving.STUCK) return
        leaving = Leaving.GOING
        actions.leave { leaving = if (it) Leaving.GONE else Leaving.STUCK }
    }
}

/** He took his yes back, and something is still there that he could have deleted. */
internal val PanelFile.offersToErase: Boolean get() = yes.counts == null && (records.isNotEmpty() || paper.aside)
