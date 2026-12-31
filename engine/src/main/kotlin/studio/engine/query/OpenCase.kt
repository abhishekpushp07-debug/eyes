package studio.engine.query

import kotlinx.collections.immutable.toPersistentList
import studio.engine.edit.held
import studio.engine.edit.heldBefore
import studio.engine.edit.worded
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.engine.session.laid
import studio.engine.session.words
import studio.engine.session.wordsOf
import studio.engine.vm.Input
import studio.engine.vm.bubblesOf
import studio.engine.vm.declared
import studio.engine.vm.grounds
import studio.engine.vm.matches
import studio.engine.vm.matchesSource
import studio.engine.vm.matchingOption
import studio.engine.vm.messageRow
import studio.engine.vm.papers
import studio.engine.vm.refused
import studio.engine.vm.selection
import studio.engine.vm.table
import studio.engine.world.Item
import studio.kernel.AssetId
import studio.kernel.ThreadId
import studio.script.model.ir.ClaimId
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Grounds
import studio.script.model.ir.InfoTarget
import studio.script.model.ir.LogRowTarget
import studio.script.model.ir.Nothing
import studio.script.model.ir.OpContext
import studio.script.model.ir.SetOf
import studio.script.model.ir.Target
import studio.script.model.ir.parts
import studio.script.model.ir.withParts

/** The open case with what it stands on. It never leaves the engine, and it holds for one frame only. */
internal class OpenCase private constructor(
    private val owner: TitleSession,
    private val frame: SessionState,
    private val pack: EpisodePack,
    val index: Int,
) {
    private val question = pack.interactions[index]
    private val world = frame.view.raw
    private val attempt = world.pending.attempt(index)
    private val files by lazy { owner.argumentFiles(frame) }
    private val before by lazy { frame.heldBefore() }

    /** How often the listener was not satisfied, with a brush-off or with an answer of the writer's. */
    val refusals: Int get() = attempt.misses + attempt.tried.size

    /** What he says and lays, or null when he may not: a paper he never saw, one that lies twice, a table too full. */
    fun answer(
        sentence: ClaimId?,
        papers: List<Target>,
    ): Target? {
        val claims = pack.sentences(index).map { it.id }
        if (if (sentence == null) claims.isNotEmpty() else sentence !in claims) return null
        if (papers.isEmpty() || papers.size > Cases.MOST || papers.toSet().size < papers.size) return null
        if (!papers.all(::shows)) return null
        val set = SetOf(papers.map(::asKnown).toSet())
        return if (sentence == null) set else Target.Against(sentence, set)
    }

    /** The same rule for an answer that is already put together. */
    fun permits(answer: Target): Boolean {
        val said = answer as? Target.Against
        val papers = (said?.target ?: answer).papers() ?: return false
        return answer(said?.claim, papers.toList()) != null
    }

    fun isHeld(answer: Target): Boolean = option(answer) != null

    /** The listener has refused this very table before. */
    fun isKnown(answer: Target): Boolean {
        if (option(answer) in attempt.tried) return true
        val kept = world.refused(answer)
        return submissions().any { it.target == kept }
    }

    /** The last table as he left it. A message has the words that he laid, or those of now where nothing says them any more. */
    fun refused(): Cases.Table? {
        val last = submissions().lastOrNull()?.target ?: return null
        val said = last as? Target.Against ?: world.grounds(pack, index, last) as? Target.Against
        val papers = last.table()?.items.orEmpty()
        return Cases.Table(said?.claim, papers.mapNotNull(::onTable).distinct().toPersistentList())
    }

    /**
     * What the save keeps of this table. A file of last week may come a moment later, so nothing is judged here. A message that
     * somebody changed while it lay there has the words of now, unless he had kept those that he laid.
     */
    fun kept(): Cases.Table? {
        val things = frame.laid(index).ifEmpty { return null }
        val said = things.first() as? Target.Against
        val papers =
            things.filter { it != said && it != Nothing }.mapNotNull { paper ->
                val (thread, seq) = paper.messageRow() ?: return@mapNotNull paper
                onTable(paper) ?: laid(thread, seq)
            }
        return Cases.Table(said?.claim, papers.distinct().toPersistentList())
    }

    /**
     * Whether [papers] are the ones that lay there, and a message among them says something else than when he laid it, or
     * is gone: the writer did that, not he. Other papers are his own doing.
     */
    fun isReworded(papers: List<Target>): Boolean {
        // What was taken back lies on no screen, so he cannot say it again.
        val laid = kept()?.papers.orEmpty().filter { it !is Target.Message || shows(it) }
        return papers.toSet() == laid.toSet() && frame.wordsOf(index)?.let { it != words(laid) } == true
    }

    private fun submissions(): List<Input.Submit> =
        owner.journal.inputs
            .filterIsInstance<Input.Submit>()
            .filter { it.interaction == index }

    /** The row says the words that he laid. It may be his no longer, and then the message lies there as it reads now. */
    private fun onTable(paper: Target): Target? {
        val (thread, seq) = paper.messageRow() ?: return paper.takeIf(::shows)
        return laid(thread, seq)?.takeIf(::shows) ?: owner.visibleArgumentMessage(frame, thread, seq)
    }

    /** The words of then, when he kept the message. */
    private fun laid(
        thread: ThreadId,
        seq: Int,
    ): Target.Message? = frame.held(thread, seq)?.let { Target.Message(thread, it.visibleFragment(), seq) }

    private fun option(answer: Target): Int? = question.matchingOption(heard(answer))

    /** One thing is said at a time, and in the words of the papers as he laid them. */
    fun weakPoint(
        sentence: ClaimId?,
        papers: List<Target>,
    ): Cases.Weak {
        val heard = papers.map { heard(asKnown(it)) }
        val stranger = question.stranger(sentence, heard) ?: return Cases.Weak.Missing
        return Cases.Weak.Foreign(papers[heard.indexOf(stranger)])
    }

    /** Papers in his hands that meet [grounds], or null when he cannot. */
    fun papersFor(grounds: Grounds): Target? =
        grounds.withParts(::held)
            ?: frame.papers().map { SetOf(setOf(it.target)) }.firstOrNull { grounds.matches(heard(it)) }

    private fun heard(paper: Target): Target = world.selection(paper) ?: paper

    private fun held(wanted: Target): Target? {
        if (wanted !is Target.Message) return wanted.takeIf(::shows)
        val rows = readable(wanted.thread).toMap()
        val row =
            rows.keys
                .toList()
                .bubblesOf(wanted)
                .firstOrNull() ?: return null
        return rows.getValue(row)
    }

    /** Every paper must have been in front of him. The screen may be wrong or old, so it is asked again here. */
    private fun shows(paper: Target): Boolean =
        when (paper) {
            is Target.Pin -> paper.id in frame.visiblePins().held
            is Target.Message -> rowsOf(paper).any()
            is Target.File -> files.any { it.file.id == paper.id }
            is Target.Line -> holdsPassage(paper.file, paper)
            is LogRowTarget -> holdsPassage(paper.file, paper)
            is InfoTarget -> world.infoAt(pack, paper.thread, frame.view.revealed)?.target(paper.row) == paper
            else -> false
        }

    private fun holdsPassage(
        file: AssetId,
        passage: Target,
    ): Boolean = files.any { page -> page.file.id == file && page.passages.any { it.first == passage } }

    /** The rows of a conversation as pieces: what it says now, and what he kept of it in other words. Each names the line that says it. */
    private fun readable(thread: ThreadId): Sequence<Pair<Item.Bubble, Target.Message>> =
        frame.view
            .worded(OpContext.InThread(thread))
            .asSequence()
            .filterIsInstance<Item.Bubble>()
            .mapNotNull { row -> owner.visibleArgumentMessage(frame, thread, row.seq)?.let { row to it } }
            .plus(before[thread].orEmpty().map { it to Target.Message(thread, it.visibleFragment(), it.seq) })
            .filter { it.second.fragment.isNotBlank() }

    private fun rowsOf(paper: Target.Message): Sequence<Item.Bubble> =
        readable(paper.thread)
            .filter { (_, piece) -> piece.fragment == paper.fragment && paper.row in listOf(null, piece.row) }
            .map { it.first }

    /**
     * He may lay the message itself where the case knows it as an exhibit. A proof understands him in the same way,
     * and a listener who asks what the very message has to do with it would be a fool.
     */
    private fun asKnown(paper: Target): Target {
        if (paper !is Target.Message || namesItself(paper)) return paper
        val rows = rowsOf(paper).toList()
        val held = frame.visiblePins().held
        val exhibit =
            world.inventory.pins.entries.firstOrNull { (id, state) ->
                id in held && rows.any { it.matchesSource(paper.thread, state.source) }
            }
        return exhibit?.let { Target.Pin(it.key) } ?: paper
    }

    private fun namesItself(paper: Target.Message): Boolean =
        question.options.any { option -> option.targets.any { it.names(paper) } }

    private fun Target.names(paper: Target.Message): Boolean = matches(paper) || parts().any { it.names(paper) }

    companion object {
        fun of(
            owner: TitleSession,
            frame: SessionState,
        ): OpenCase? {
            if (owner.state.value !== frame) return null
            val question = frame.openCase() ?: return null
            return frame.view.pack?.let { OpenCase(owner, frame, it, question.index) }
        }
    }
}
