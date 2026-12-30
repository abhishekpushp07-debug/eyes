package studio.surfaces.hearing

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import studio.engine.session.SessionState
import studio.engine.sitting.SittingReader.ChainVerdict
import studio.engine.sitting.SittingReader.Tender
import studio.engine.sitting.SittingView
import studio.engine.sitting.tender
import studio.kernel.ContactId
import studio.kernel.Lexicon
import studio.script.model.ir.Target
import studio.script.model.story.Sitting
import studio.ui.phone.plugin.ArgumentOffers

internal class Around(
    val lexicon: Lexicon,
    val missed: (SessionState) -> Unit,
    val senses: HushSenses,
    val still: Boolean,
)

/** One sitting on this phone, as long as it lasts. */
@Stable
internal class HearingPlace(
    val key: Any,
    val state: HearingState,
) {
    private var brought = emptyList<HisPaper>()
    private var fetched = emptyList<HisPaper>()
    val papers: List<HisPaper> get() = brought + fetched

    /** Which question the places are for. */
    private var asked: Pair<Int, Int>? = null

    /** What the engine knows the things in the places by. */
    private var proofs = arrayOfNulls<Target>(NONE)

    /** A claim may stand open beside other questions. What he laid down for it lies there when it is its turn again. */
    private val rows = mutableMapOf<Pair<Int, Int>, Pair<Chain, Array<Target?>>>()

    /** What stood on the page when he laid his paper down. */
    var before: SittingView? by mutableStateOf(null)
        private set

    /** A claim that takes several voices gets a place for each of them. In the quiet the row stays as it is, like the page. */
    fun asks(move: SittingView.Move?) {
        val question = move?.let { it.ask to it.voices }
        if (before != null || question == asked) return
        asked = question
        val row =
            question?.takeIf { (_, voices) -> voices > ONE }?.let {
                rows.getOrPut(it) { Chain(it.second) to arrayOfNulls(it.second) }
            }
        proofs = row?.second ?: arrayOfNulls(NONE)
        state.chain = row?.first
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
        state.word = if (empty == NONE) around.lexicon.text(FULL) else null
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
        state.chain?.takeOut(place)
        state.word = null
    }

    private fun put(
        paper: HisPaper,
        mark: Int?,
    ) {
        val chain = state.chain ?: return
        proofs[chain.next] = paper.tendered(mark)
        val his = paper.paper
        chain.lay(ChainLink(his.title, mark?.let(his.lines::getOrNull) ?: his.words, his.id, mark))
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
        state.table.has(this.papers.map { it.paper })
    }

    /** While he looks through the phone, one thing he picks there comes to the table and is pulled up. The room may be gone by then. */
    fun fetch(
        links: ArgumentOffers,
        frame: SessionState,
        find: (Target) -> HisPaper?,
    ) {
        links.find(frame) { target -> bring(target, find) }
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

/** Whether the bench has looked at it. Then the room falls quiet first, whatever the paper is worth. */
internal val Tender.weighed: Boolean get() = this is Tender.Sent || this is Tender.Refused || this is Tender.Unmoved

/**
 * The paper goes back among the others, with its mark, and when it was not taken there is a word that says why. [called] is who is
 * known in the room, and [person] tells the name of somebody from the heading of a paper.
 */
internal fun HearingState.answered(
    tender: Tender,
    lexicon: Lexicon,
    called: Map<ContactId, String>,
    person: (String) -> Boolean = { true },
) {
    word =
        when (tender) {
            is Tender.Late -> {
                lexicon.text(WAIT)
            }

            is Tender.Gone -> {
                lexicon.text(GONE)
            }

            is Tender.OutOfTurn -> {
                called[tender.floor].let {
                    if (it ==
                        null
                    ) {
                        lexicon.text(NOT_HIS)
                    } else {
                        lexicon.text(TURN, "name" to it)
                    }
                }
            }

            is Tender.Refused -> {
                tender.verdict.said(lexicon, person)
            }

            else -> {
                null
            }
        }
    val twice = (tender as? Tender.Refused)?.verdict as? ChainVerdict.SameVoice
    if (twice != null) chain?.part(twice.first, twice.second)
    if (tender == Tender.Sent) release()
    table.putBack()
}

/** Somebody is speaking. The paper goes back with its mark, and the bench says why. */
internal fun HearingState.tooSoon(
    lexicon: Lexicon,
    view: SittingView,
) {
    val other = view.seats.firstOrNull { it.who == view.floor && it.side != Sitting.Side.OURS }
    val name = other?.let { view.called[it.who] }
    word = if (name == null) lexicon.text(WAIT) else lexicon.text(TURN, "name" to name)
    table.putBack()
}

/** The reason by name, as far as he can know it. */
private fun ChainVerdict.said(
    lexicon: Lexicon,
    person: (String) -> Boolean,
): String {
    val name = (this as? ChainVerdict.SameVoice)?.voice
    return when {
        this !is ChainVerdict.SameVoice -> lexicon.text(ALONE)
        name == null -> lexicon.text(HAND)
        person(name) -> lexicon.text(VOICE, "name" to name)
        else -> lexicon.text(PAPER, "name" to name)
    }
}

private const val TURN = "hearing.bench.turn"
private const val WAIT = "hearing.bench.wait"
private const val GONE = "hearing.bench.gone"
private const val NOT_HIS = "hearing.room.turn.unnamed"
private const val ALONE = "hearing.bench.alone"
private const val VOICE = "hearing.bench.voice"
private const val PAPER = "hearing.bench.paper"
private const val HAND = "hearing.bench.hand"
private const val FULL = "hearing.bench.full"
