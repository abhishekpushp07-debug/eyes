package studio.ui.phone.lock

/** The writer supplies a fresh visit on every selection, restore or change of revealed history. */
class BetweenEpisodes(
    private val current: () -> Visit?,
    private val send: (Visit, ViewIntent) -> Unit,
) {
    enum class App { Chat, Files, Notebook, Board, Search, Pins }
    data class Row(val app: App, val episode: Int, val text: String)

    class Visit(
        val occurrence: Long,
        val nextEpisode: Int,
        val lastLine: String?,
        val arrival: String?,
        history: List<Row> = emptyList(),
        pins: Map<Long, String> = emptyMap(),
    ) {
        internal val history = history.toList()
        internal val pins = pins.toMap()
    }

    sealed interface ViewIntent {
        data object Unlock : ViewIntent
        data class Open(val app: App) : ViewIntent
        data class Scroll(val delta: Int) : ViewIntent
        data class Search(val query: String) : ViewIntent
        data class Rename(val pin: Long, val label: String) : ViewIntent
    }

    sealed interface Screen {
        data class Lock(val dimmedLastLine: String?, val arrival: String?) : Screen
        data object Home : Screen
        data class Reader(val app: App, val lines: List<String>, val position: Int) : Screen
        val roomTone: Boolean get() = this is Lock
    }

    private var owner: Visit? = null
    private var screen: Screen? = null
    private var labels = emptyMap<Long, String>()
    private var writing = false

    fun observe(): Screen? {
        val visit = current()
        if (owner === visit) return screen
        owner = null
        screen = null
        labels = emptyMap()
        if (visit == null || visit.occurrence <= 0 || visit.nextEpisode < 2 ||
            visit.history.any { it.episode !in 1 until visit.nextEpisode }) return null
        owner = visit
        labels = visit.pins
        return Screen.Lock(visit.lastLine, visit.arrival).also { screen = it }
    }

    /** Only the exact displayed visit can issue a view event. No engine, composer or audio controls. */
    fun act(visit: Visit, action: ViewIntent): Boolean {
        if (writing || visit !== owner || current() !== visit) return false
        val before = screen ?: return false
        val reader = before as? Screen.Reader
        var updated = labels
        val after = when (action) {
            ViewIntent.Unlock -> if (before is Screen.Lock) Screen.Home else return false
            is ViewIntent.Open -> {
                if (before is Screen.Lock) return false
                val lines = when (action.app) {
                    App.Pins -> labels.values.toList()
                    App.Search -> emptyList()
                    else -> visit.history.filter { it.app == action.app }.map { it.text }
                }
                Screen.Reader(action.app, buildList { addAll(lines) }, 0)
            }
            is ViewIntent.Scroll -> {
                if (reader == null || reader.lines.isEmpty()) return false
                val index = (reader.position.toLong() + action.delta).coerceIn(0, reader.lines.lastIndex.toLong())
                reader.copy(position = index.toInt())
            }
            is ViewIntent.Search -> {
                if (reader?.app != App.Search) return false
                val lines = visit.history.map { it.text } + labels.values
                val matches = buildList { lines.filterTo(this) { it.contains(action.query, ignoreCase = true) } }
                reader.copy(lines = matches, position = 0)
            }
            is ViewIntent.Rename -> {
                if (reader?.app != App.Pins || action.pin !in labels || action.label.isBlank()) return false
                updated = labels + (action.pin to action.label)
                reader.copy(lines = buildList { addAll(updated.values) })
            }
        }
        writing = true
        try {
            screen = null // A lost acknowledgement freezes this visit until the writer reconciles it.
            send(visit, action)
            if (visit === owner && current() === visit) {
                labels = updated
                screen = after
            }
            return true
        } finally {
            writing = false
        }
    }
}
