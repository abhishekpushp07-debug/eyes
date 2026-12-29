package studio.surfaces.grounds

import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toPersistentList
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import studio.engine.query.Cases
import studio.script.model.ir.ClaimId
import studio.script.model.ir.Target
import studio.surfaces.cross.EvidenceRow

/** Where the conversation at the table stands. */
internal sealed interface Stage {
    data object Open : Stage

    /** The sentence is said. Nothing moves until this very sentence is answered, so each one is its own object. */
    class Said : Stage

    /** The listener takes up one thing. Everything stays where it lies. */
    data class Refused(
        val weak: Cases.Weak,
    ) : Stage

    /** It holds. [send] gives the story its answer once the papers have closed. */
    class Held(
        val send: () -> Unit,
    ) : Stage
}

/** The papers lie in the order in which he laid them, the newest last and on top. */
internal data class Laid(
    val sentence: ClaimId? = null,
    val papers: PersistentList<Target> = persistentListOf(),
    val stage: Stage = Stage.Open,
) {
    val waits: Boolean get() = stage is Stage.Open || stage is Stage.Refused

    val strange: Target? get() = ((stage as? Stage.Refused)?.weak as? Cases.Weak.Foreign)?.paper

    val lacks: Boolean get() = stage == Stage.Refused(Cases.Weak.Missing)
}

/**
 * The table of one question. It belongs to the plugin and not to the screen: the screen goes away while he fetches a paper.
 * The answer may come from the thread of the session.
 */
internal class CaseTableState(
    first: Laid = Laid(),
    private val most: Int = Cases.MOST,
) {
    /** A paper that he went to get. It can land once, and only on the table that he left for it. */
    inner class Errand internal constructor() {
        fun land(paper: Target): Boolean {
            if (errand !== this) return false
            errand = null
            return paper in table.value.papers || lay(paper)
        }
    }

    private val shown = MutableStateFlow(first)
    private var errand: Errand? = null

    val table: StateFlow<Laid> = shown.asStateFlow()

    /** He walked through other apps, so the conversation is no longer behind the table. */
    var wandered: Boolean = false
        private set

    fun canLay(): Boolean = table.value.let { it.waits && it.papers.size < most }

    fun lay(paper: Target): Boolean {
        if (!canLay() || paper in table.value.papers) return false
        shown.update {
            val stage = if (it.strange == null) Stage.Open else it.stage
            it.copy(papers = it.papers.adding(paper), stage = stage)
        }
        return true
    }

    fun take(paper: Target) =
        change {
            val stage = if (it.strange == paper) Stage.Open else it.stage
            it.copy(papers = it.papers.removing(paper), stage = stage)
        }

    fun choose(sentence: ClaimId) {
        change { if (it.sentence == sentence) it else it.copy(sentence = sentence, stage = Stage.Open) }
    }

    private fun change(edit: (Laid) -> Laid) = shown.update { if (it.waits) edit(it) else it }

    fun send(): Errand? {
        if (!canLay()) return null
        wandered = true
        return Errand().also { errand = it }
    }

    /** The question is gone. Whoever is still on his way finds no table. */
    fun leave() {
        errand = null
    }

    /** The second of two quick taps finds the sentence already said. */
    fun say() = change { if (it.papers.isEmpty()) it else it.copy(stage = Stage.Said()) }

    fun answer(
        said: Stage.Said,
        with: Stage,
    ) = shown.update { if (it.stage === said) it.copy(stage = with) else it }

    /** A table that he comes back to waits for him, whatever became of the last sentence. */
    fun reopen() = shown.update { if (it.waits) it else it.copy(stage = Stage.Open) }

    /** Keep what can be shown in this frame. A single sentence needs no choice. */
    fun fit(
        sentences: List<ClaimId>,
        rows: List<EvidenceRow>,
    ) = shown.update { now ->
        val seen = rows.mapTo(mutableSetOf()) { it.target }
        val papers = now.papers.filter { it in seen }
        now.copy(
            sentence = now.sentence?.takeIf { it in sentences } ?: sentences.singleOrNull(),
            papers = if (papers.size == now.papers.size) now.papers else papers.toPersistentList(),
        )
    }

    /** What survives the process: the sentence and the keys of the rows, never the words of a message. */
    fun save(rows: List<EvidenceRow>): ArrayList<String> {
        val keys = rows.associate { it.target to it.key }
        val now = table.value
        return ArrayList(listOf(now.sentence?.value.orEmpty()) + now.papers.mapNotNull(keys::get))
    }

    companion object {
        private const val SENTENCE = 1

        fun restored(
            saved: List<String>,
            rows: List<EvidenceRow>,
        ): Laid {
            val papers = rows.associate { it.key to it.target }
            return Laid(
                saved.firstOrNull()?.takeIf(String::isNotEmpty)?.let(::ClaimId),
                saved.drop(SENTENCE).mapNotNull(papers::get).toPersistentList(),
            )
        }
    }
}
