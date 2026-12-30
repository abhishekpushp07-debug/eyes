package studio.surfaces.hearing

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import studio.engine.session.SessionState
import studio.engine.sitting.SittingReader.Tender
import studio.engine.sitting.SittingView
import studio.engine.sitting.tender
import studio.kernel.Lexicon
import studio.script.model.ir.Nothing
import studio.script.model.ir.Target
import studio.ui.phone.plugin.ArgumentOffers

internal class Around(
    val lexicon: Lexicon,
    val missed: (SessionState) -> Unit,
    val senses: HushSenses,
    val still: Boolean,
)

/** What lies there for one question: the row on the bench, and what the engine knows the things in it by. */
private class Laid(
    voices: Int,
    kept: List<Target> = emptyList(),
) {
    val chain = if (voices > ONE) Chain(voices) else null
    val proofs = arrayOfNulls<Target>(voices)

    /** What his table held when he left it, each thing at its place until it lies there again. */
    val left = kept.toMutableList()
}

/** One sitting on this phone, as long as it lasts. */
@Stable
internal class HearingPlace(
    val key: Any,
    val state: HearingState,
) {
    private var brought = emptyList<HisPaper>()
    private var fetched by mutableStateOf(emptyList<HisPaper>())
    val papers: List<HisPaper> get() = brought + fetched

    /** Which question the places are for. */
    private var asked: Pair<Int, Int>? = null

    /** A claim may stand open beside other questions. What he laid down for it lies there when it is its turn again. */
    private val rows = mutableMapOf<Pair<Int, Int>, Laid>()
    private var his = Laid(NONE)
    private val proofs get() = his.proofs
    private val left get() = his.left

    /** What stood on the page when he laid his paper down. */
    var before: SittingView? by mutableStateOf(null)
        private set

    /** A claim that takes several voices gets a place for each of them. In the quiet the row stays as it is, like the page. */
    fun asks(
        move: SittingView.Move?,
        kept: (question: Int) -> List<Target> = { emptyList() },
    ) {
        val question = move?.let { it.ask to it.voices }
        if (before != null || question == asked) return
        asked = question
        his = question?.let { rows.getOrPut(it) { Laid(it.second, kept(it.first)) } } ?: Laid(NONE)
        state.chain = his.chain
    }

    /**
     * The question, and all he has done for it: the places of its row, then what he fetched and the lines he marked, as they lie on his
     * table. Null while nobody asks for a paper.
     */
    fun table(): Pair<Int, List<Target>>? {
        val question = asked?.first ?: return null
        val links = state.chain?.links.orEmpty()
        val row = links.mapIndexed { at, link -> (if (link == null) left.getOrNull(at) else proofs[at]) ?: Nothing }
        val touched = state.table.pile.mapNotNull { on -> papers.firstOrNull { it.paper.id == on.id }?.let(::touched) }
        return question to row + (touched + left.drop(row.size)).filter { it != Nothing }
    }

    /** The line he marked in it, or all of it if he fetched it himself. A paper that only lies there is nothing he did. */
    private fun touched(paper: HisPaper): Target? {
        val mark = state.table.markOn(paper.paper.id)
        return paper.takeIf { mark != null || it in fetched }?.tendered(mark)
    }

    /** What he left comes back to where it lay. A thing that his phone does not show, or not yet, is only waited for. */
    fun comesBack(find: (Target) -> HisPaper?) {
        val row =
            state.chain
                ?.links
                .orEmpty()
                .size
        val over =
            left.indices.sortedBy { it < row }.mapNotNull { at ->
                val thing = left[at]
                hisAgain(thing, find)?.also { paper ->
                    backTo(at, paper, thing)
                    settled(at)
                }
            }
        state.table.has(papers.map { it.paper })
        state.table.layOver(over.map { it.paper.id })
    }

    private fun hisAgain(
        thing: Target,
        find: (Target) -> HisPaper?,
    ): HisPaper? {
        if (thing == Nothing) return null
        val found = papers.firstOrNull { it.has(thing) } ?: find(thing) ?: return null
        return papers.firstOrNull { it.paper.id == found.paper.id } ?: found.also { fetched += it }
    }

    private fun backTo(
        at: Int,
        paper: HisPaper,
        thing: Target,
    ) {
        val line = paper.line(thing).takeIf { it >= NONE }
        val row = state.chain?.links.orEmpty()
        if (at in row.indices) hang(at, paper, line) else line?.let { state.table.markAgain(paper.paper.id, it) }
    }

    /** Nothing more is waited for at this place: something lies there now, or he took it out. */
    private fun settled(place: Int) {
        if (place in left.indices) left[place] = Nothing
    }

    /** What goes before the bench: this paper, or with the last empty place the whole chain. Null when there is nothing to weigh yet. */
    fun gather(
        paper: HisPaper,
        mark: Int?,
        around: Around,
    ): List<Target>? {
        val chain = state.chain ?: return listOf(paper.tendered(mark))
        val empty = chain.links.count { it == null }
        if (empty == ONE) return proofs.map { it ?: paper.tendered(mark) }
        state.word = if (empty == NONE) around.lexicon.text(ROW_FULL) else null
        if (empty > ONE) {
            put(paper, mark)
            around.senses.land()
        }
        state.table.putBack()
        return null
    }

    /** What the bench has weighed and not taken stays in the row, so that he sees what it speaks of. */
    fun weighed(
        paper: HisPaper,
        mark: Int?,
        tender: Tender,
    ) {
        if (tender is Tender.Refused || tender == Tender.Unmoved) put(paper, mark)
        if (tender != Tender.Sent) return
        proofs.indices.forEach(::settled)
        proofs.fill(null)
        state.chain?.clear()
    }

    /** What is [gone] from the phone he fetched it from does not lie on his table any longer, and not in the row. */
    fun forget(gone: (Target) -> Boolean) {
        fetched = fetched.filterNot { gone(it.tendered(mark = null)) }
        for (place in proofs.indices) if (proofs[place]?.let(gone) == true) takeOut(place)
        state.table.has(papers.map { it.paper })
    }

    fun takeOut(place: Int) {
        if (state.hush.paper != null) return
        proofs[place] = null
        settled(place)
        state.chain?.takeOut(place)
        state.word = null
    }

    private fun put(
        paper: HisPaper,
        mark: Int?,
    ) {
        state.chain?.next?.let { hang(it, paper, mark) }
    }

    private fun hang(
        place: Int,
        paper: HisPaper,
        mark: Int?,
    ) {
        proofs[place] = paper.tendered(mark)
        settled(place)
        val his = paper.paper
        state.chain?.lay(place, ChainLink(his.title, mark?.let(his.lines::getOrNull) ?: his.words, his.id, mark))
    }

    suspend fun quiet(
        view: SittingView,
        around: Around,
        back: suspend () -> Unit,
    ) {
        val paper = state.table.reading ?: return
        before = view
        state.table.give()
        try {
            state.hush.fall(paper, around.still, around.senses, back)
        } finally {
            before = null
            state.table.putBack()
        }
    }

    fun has(papers: List<HisPaper>) {
        brought = papers
        fetched = fetched.filter { one -> papers.none { it.paper.id == one.paper.id } }
        state.table.has(this.papers.map { it.paper })
    }

    /**
     * While he looks through the phone, one thing he picks there comes to the table and is pulled up. The room may be gone by then, so
     * whoever [keeps] his table is told at once.
     */
    fun fetch(
        links: ArgumentOffers,
        frame: SessionState,
        find: (Target) -> HisPaper?,
        keeps: () -> Unit,
    ) {
        links.find(frame) { target -> bring(target, find).also { if (it) keeps() } }
    }

    private fun bring(
        target: Target,
        find: (Target) -> HisPaper?,
    ): Boolean {
        val known = papers.firstOrNull { it.has(target) }
        val paper = known ?: find(target) ?: return false
        if (known == null) fetched += paper
        // A paper is in one place: in his hand again, it is no longer in the row.
        state.chain
            ?.whole(paper.paper.id)
            ?.takeIf { it >= NONE }
            ?.let(::takeOut)
        state.table.has(papers.map { it.paper })
        state.table.pull(paper.paper.id)
        val line = paper.line(target)
        if (line >= NONE && state.table.markOn(paper.paper.id) != line) state.table.mark(line)
        return true
    }
}
