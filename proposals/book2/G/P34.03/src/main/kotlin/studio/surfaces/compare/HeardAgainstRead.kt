package studio.surfaces.compare

/** One revealed reader and voice note. Neither list supplies positions or targets to the other. */
internal class HeardAgainstRead<T : Any>(
    lines: List<Line<T>>,
    sentences: List<String>,
    marksMs: List<Long>? = null,
    val audio: Boolean = true,
    narrow: Boolean = false,
) {
    data class Line<T : Any>(val words: String, val target: T)
    enum class Panel { DOCUMENT, TRANSCRIPT }

    val lines = buildList { addAll(lines) }
    val sentences = buildList { addAll(sentences) }
    private val marks = marksMs?.toLongArray()

    init {
        require(lines.isNotEmpty() && lines.distinctBy { it.target }.size == lines.size)
        require(sentences.isNotEmpty())
        if (marks != null) {
            require(marks.size == sentences.size && marks.first() >= 0)
            require((1 until marks.size).all { marks[it] > marks[it - 1] })
        }
    }

    var narrow = narrow
    private var active = Panel.DOCUMENT
    val showDocument get() = !narrow || active == Panel.DOCUMENT
    val showTranscript get() = !narrow || active == Panel.TRANSCRIPT
    var documentOffset = 0
        private set
    var transcriptOffset = 0
        private set

    fun tab(panel: Panel): Boolean {
        if (!narrow) return false
        active = panel
        return true
    }

    /** Absolute, nonnegative offsets reported independently by the two scrolling regions. */
    fun scroll(panel: Panel, offset: Int): Boolean {
        if (offset < 0 || (narrow && panel != active)) return false
        when (panel) {
            Panel.DOCUMENT -> documentOffset = offset
            Panel.TRANSCRIPT -> transcriptOffset = offset
        }
        return true
    }

    val playVisible get() = audio
    var playing = false
        private set
    private var sentence = -1

    fun playPause(request: (Boolean) -> Boolean) = audio && request(!playing)

    /** Only player samples change the highlight. A seek before the first mark clears it. */
    fun playback(playing: Boolean, positionMs: Long): Boolean {
        if (!audio || positionMs < 0) return false
        this.playing = playing
        if (playing && marks != null) {
            val found = marks.binarySearch(positionMs)
            sentence = if (found >= 0) found else -found - 2
        }
        return true
    }

    fun highlighted(index: Int) =
        playing && index in sentences.indices && (marks == null || sentence == index)

    var answer: Line<T>? = null
        private set
    private var locked = false
    val canChoose get() = showDocument && !locked

    fun choose(index: Int): Boolean {
        if (!canChoose) return false
        answer = lines.getOrNull(index)?.copy() ?: return false
        return true
    }

    /** Call after confirmation. Only a definite refusal reopens the same attempt. */
    fun submit(shown: Line<T>, send: (T) -> Boolean): Boolean {
        if (!canChoose || shown !== answer) return false
        locked = true
        val accepted = send(shown.target)
        locked = accepted
        return accepted
    }
}
