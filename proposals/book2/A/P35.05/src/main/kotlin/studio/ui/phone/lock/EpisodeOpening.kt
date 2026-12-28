package studio.ui.phone.lock

/** One opening within the current profile, title and season. The host owns the story clock. */
internal class EpisodeOpening(
    episode: Int,
    storyDate: String,
    previous: Finished?,
    lexicon: Lexicon,
    private val first: Notice,
    showLine: Boolean = true,
    showPage: Boolean = true,
) {
    data class Finished(val episode: Int, val lastLine: String?, val committedPage: PageKey?)
    data class PageKey(val episode: Int, val id: String)
    data class Lexicon(val earlier: String, val page: String)
    data class Notice(val id: String, val storyMs: Long)

    enum class Tone { Normal, Muted }

    data class Earlier(val label: String, val line: String, val tone: Tone)
    data class Chip(val label: String, val target: PageKey)

    sealed interface Screen

    data class Lock(
        val storyDate: String,
        val earlier: Earlier?,
        val chip: Chip?,
        val notice: Notice? = null,
    ) : Screen

    class ReadOnlyPage(val target: PageKey) : Screen
    data object Opened : Screen

    private var lock: Lock
    var screen: Screen
        private set

    init {
        require(episode > 0 && storyDate.isNotBlank() && first.id.isNotBlank())
        val last = previous?.takeIf { episode > 1 && it.episode == episode - 1 }
        val earlier = last?.lastLine?.takeIf { showLine && it.isNotBlank() && lexicon.earlier.isNotBlank() }
            ?.let { Earlier(lexicon.earlier, it, Tone.Muted) }
        val chip = last?.committedPage?.takeIf {
            showPage && it.episode == last.episode && it.id.isNotBlank() && lexicon.page.isNotBlank()
        }?.let { Chip(lexicon.page, it) }
        lock = Lock(storyDate, earlier, chip)
        screen = lock
    }

    /** A due notice arrives once, even with the notebook open. Never move its authored timestamp. */
    fun advanceTo(storyMs: Long): Notice? {
        if (lock.notice != null || storyMs < first.storyMs) return null
        lock = lock.copy(notice = first)
        if (screen is Lock) screen = lock
        return first
    }

    fun openPage(shown: Lock): ReadOnlyPage? {
        if (screen !== shown) return null
        val target = shown.chip?.target ?: return null
        return ReadOnlyPage(target).also { screen = it }
    }

    fun back(shown: ReadOnlyPage): Boolean {
        if (screen !== shown) return false
        lock = lock.copy()
        screen = lock
        return true
    }

    fun openNotice(shown: Lock): Notice? {
        if (screen !== shown) return null
        val notice = shown.notice ?: return null
        screen = Opened
        return notice
    }
}
