package studio.apps.evidence.pin

import studio.apps.evidence.pin.PaperPin.Card
import studio.apps.evidence.pin.PaperPin.Detail
import studio.apps.evidence.pin.PaperPin.Origin
import studio.apps.evidence.pin.PaperPin.Pin
import studio.apps.evidence.pin.PaperPin.Target

/** One revealed multi-paper pin. The board caches the fan and its source images together. */
internal class StackPin<I : Any>(
    private val board: PaperPin<Art<I>>,
    private val id: String,
    val caption: String,
) {
    class Art<I : Any>(val fan: I, miniatures: Map<String, I>) {
        val miniatures = buildMap { putAll(miniatures) }
    }

    sealed interface Choice
    data class Whole(val pin: String) : Choice
    data class File(val file: String) : Choice

    // A restored visit can reuse the board cache, but must issue fresh detail actions.
    private val papers = board.details(id).map { it.copy() }
    init {
        require(papers.size >= 2)
    }

    val exhibits = buildList { for (paper in papers) add(File(paper.target.file)) }

    fun card(): Card.Pages<Art<I>>? {
        val card = board.card(id) as? Card.Pages ?: return null
        return card.takeIf { it.image.miniatures.keys == exhibits.map { file -> file.file }.toSet() }
    }

    fun details(): List<Pair<Detail, I>>? {
        val images = card()?.image?.miniatures ?: return null
        return buildList { for (paper in papers) add(paper to images.getValue(paper.target.file)) }
    }

    fun open(paper: Detail, navigate: (Target) -> Unit): Boolean =
        papers.any { it === paper } && board.open(id, paper.target, navigate)

    /** The original writer allocates a fresh id and owns the receipt. */
    fun pin(paper: Detail, newId: String, create: (Pin) -> Boolean): Boolean {
        if (papers.none { it === paper } || newId.isBlank() || newId == id) return false
        return create(Pin(newId, listOf(paper.target), Origin.LINE))
    }

    /** Rebuild on each question or visibility change. Expansion never changes whole-pin eligibility. */
    inner class Picker(acceptsPins: Boolean, val acceptsFiles: Boolean) {
        val whole = if (acceptsPins) Whole(id) else null
        var files: List<File> = emptyList()
            private set
        var expanded: Boolean
            get() = files.isNotEmpty()
            set(value) {
                if (value == expanded || !acceptsFiles) return
                files = if (value) buildList { for (file in exhibits) add(file.copy()) } else emptyList()
            }

        fun choose(shown: Choice, attach: (Choice) -> Boolean): Boolean {
            if (shown !== whole && files.none { it === shown }) return false
            return attach(shown)
        }
    }
}
