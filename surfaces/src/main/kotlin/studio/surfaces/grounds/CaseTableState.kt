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

    /**
     * The sentence is said. Nothing moves until this very sentence is answered, so each one is its own object. One of the
     * writer's ways brings its answer along in [then].
     */
    class Said(
        val then: Held? = null,
    ) : Stage

    /** The listener takes up one thing, in the [line] of the writer when there is one. Everything stays where it lies. */
    data class Refused(
        val weak: Cases.Weak,
        val line: String? = null,
    ) : Stage

    /** It holds. [send] gives the story its answer once the papers have closed. */
    class Held(
        val send: () -> Unit,
    ) : Stage
}

/**
 * The papers lie in the order in which he laid them, the newest last and on top. The one that the listener found
 * [strange] lies apart until he takes it away or says something else.
 */
internal data class Laid(
    val sentence: ClaimId? = null,
    val papers: PersistentList<Target> = persistentListOf(),
    val stage: Stage = Stage.Open,
    val strange: Target? = null,
) {
    val waits: Boolean get() = stage is Stage.Open || stage is Stage.Refused

    /** What the listener said last. Whatever he changes on the table, it is his turn to speak again. */
    val refused: Stage.Refused? get() = stage as? Stage.Refused

    val lacks: Boolean get() = refused?.weak == Cases.Weak.Missing
}

/**
 * The table of one question. It belongs to the plugin and not to the screen: the screen goes away while he fetches a paper.
 * The answer may come from the thread of the session. [keep] hears of every table that his own hand has changed.
 */
internal class CaseTableState(
    first: Laid = Laid(),
    private val most: Int = Cases.MOST,
    private val keep: (Laid) -> Unit = {},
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

    /** His own papers that no row shows just now. A file of last week comes a moment after the phone. */
    private var absent: List<Target> = emptyList()

    val table: StateFlow<Laid> = shown.asStateFlow()

    /** He walked through other apps, so the conversation is no longer behind the table. */
    var wandered: Boolean = false
        private set

    fun canLay(): Boolean = table.value.let { it.waits && it.papers.size < most }

    fun lay(paper: Target): Boolean {
        if (!canLay() || paper in table.value.papers) return false
        change { it.copy(papers = it.papers.adding(paper), stage = Stage.Open) }
        return true
    }

    fun take(paper: Target) =
        change {
            val strange = it.strange?.takeIf { apart -> apart != paper }
            it.copy(papers = it.papers.removing(paper), stage = Stage.Open, strange = strange)
        }

    fun choose(sentence: ClaimId) {
        change { if (it.sentence == sentence) it else it.copy(sentence = sentence, stage = Stage.Open, strange = null) }
    }

    private fun change(edit: (Laid) -> Laid) {
        val before = shown.value
        shown.update { if (it.waits) edit(it) else it }
        val now = shown.value
        if (now.sentence == before.sentence && now.papers == before.papers) return
        keep(now.copy(papers = (now.papers + absent).toPersistentList()))
    }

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
    fun say() = change { if (it.papers.isEmpty()) it else it.copy(stage = Stage.Said(), strange = null) }

    /** One of the writer's ways to say it. Its [papers] lie down where he sees them, and the answer takes as long as ever. */
    fun offer(
        papers: PersistentList<Target>?,
        send: () -> Unit,
    ) = change { it.copy(papers = papers ?: it.papers, stage = Stage.Said(Stage.Held(send)), strange = null) }

    fun answer(
        said: Stage.Said,
        with: Stage,
    ) = shown.update {
        val weak = (with as? Stage.Refused)?.weak as? Cases.Weak.Foreign
        if (it.stage === said) it.copy(stage = with, strange = weak?.paper) else it
    }

    /** A table that he comes back to waits for him, whatever became of the last sentence. */
    fun reopen() = shown.update { if (it.waits) it else it.copy(stage = Stage.Open) }

    /** Keep what can be shown in this frame. A single sentence needs no choice. */
    fun fit(
        sentences: List<ClaimId>,
        rows: List<EvidenceRow>,
    ) {
        val seen = rows.mapTo(mutableSetOf()) { it.target }
        // Papers are laid by his hand only, on this thread. The thread of the story moves nothing but the stage.
        val (papers, away) = (shown.value.papers + absent).partition { it in seen }
        absent = away
        shown.update { now ->
            now.copy(
                sentence = now.sentence?.takeIf { it in sentences } ?: sentences.singleOrNull(),
                papers = if (papers == now.papers) now.papers else papers.toPersistentList(),
            )
        }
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
