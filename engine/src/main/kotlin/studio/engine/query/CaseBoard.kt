package studio.engine.query

import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toPersistentList
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import studio.engine.casefile.contents
import studio.engine.casefile.sealAtHand
import studio.engine.edit.held
import studio.engine.field.keptPicture
import studio.engine.session.Intent
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.engine.vm.Input
import studio.engine.vm.choiceDirection
import studio.engine.vm.table
import studio.engine.world.Item
import studio.engine.world.World
import studio.script.model.ThreadKind
import studio.script.model.ir.ClaimId
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Nothing
import studio.script.model.ir.OpContext
import studio.script.model.ir.Presentation
import studio.script.model.ir.Target
import studio.script.model.story.CaseTable

/**
 * A case: one sentence to one person, and the papers that hold it.
 * Nothing public here tells how many papers it takes, and nothing that the player has not seen can be laid.
 */
public object Cases {
    /** The kind of tool a case is. */
    public const val KIND: String = "case"

    /** The kind that stands before a seal is opened. The story waits there until his finger opens it. */
    public const val ENVELOPE: String = CaseTable.ENVELOPE

    /** As many papers as fit on the table. It is the same for every case, so it is no hint. */
    public const val MOST: Int = 8

    /** Exhibits come first, by their numbers. The files of the phone are not here: he fetches those himself. */
    public data class Board(
        val listener: String,
        val asked: String,
        val sentences: PersistentList<Sentence>,
        val papers: PersistentList<Paper>,
        val most: Int = MOST,
    )

    /** One of the things he may say. Without any the case has a single sentence, which is the question itself. */
    public data class Sentence(
        val id: ClaimId,
        val words: String,
    )

    public data class Paper(
        val target: Target,
        val name: String,
        val number: Int? = null,
    )

    public data class Table(
        val sentence: ClaimId?,
        val papers: PersistentList<Target>,
    )

    /** The one thing that the listener takes up. */
    public sealed interface Weak {
        /** Something is not held yet. What, and how much, is for the player to find. */
        public data object Missing : Weak

        /** [paper] has nothing to do with it. */
        public data class Foreign(
            val paper: Target,
        ) : Weak
    }

    /** The open case of this frame. [exhibits] of the case file lend their numbers to the papers he holds. */
    public fun board(
        frame: SessionState,
        exhibits: PersistentList<CaseFile.Exhibit> = persistentListOf(),
    ): Board? {
        val question = frame.openCase() ?: return null
        val sentences = frame.view.pack?.sentences(question.index) ?: persistentListOf()
        val papers = frame.papers(exhibits).toPersistentList()
        return Board(frame.listener(question), frame.view.raw.withoutKeyword(question.prompt), sentences, papers)
    }

    /** Keeps a table that he has not handed in yet, after every touch of his. A cleared one is kept too. */
    public fun keep(
        owner: TitleSession,
        playback: Long,
        question: Int,
        table: Table,
    ) {
        val said = table.sentence?.let { Target.Against(it, Nothing) }
        val things = listOfNotNull(said) + table.papers.ifEmpty { listOf(Nothing) }
        owner.intent(Intent.Lay(playback, question, things.toPersistentList()))
    }

    /** The table as he left it, or as the listener last refused it, also after the app was closed. */
    public fun refused(
        owner: TitleSession,
        frame: SessionState,
    ): Table? = OpenCase.of(owner, frame)?.let { it.kept() ?: it.refused() }

    /**
     * Says the sentence with its papers under it. False means that this table cannot be said, and nothing has happened.
     * [refused] is called when the listener is not satisfied, perhaps from the thread of the session. Whoever lays the
     * same table again hears the same, and it costs him nothing.
     */
    public fun lay(
        owner: TitleSession,
        frame: SessionState,
        sentence: ClaimId?,
        papers: List<Target>,
        refused: (Weak) -> Unit,
    ): Boolean = lay(owner, frame, Table(sentence, papers.toPersistentList()), { it() }, refused)

    /**
     * The same for a screen that shows it. [held] gets a sentence that holds and may let the papers close first:
     * the story goes on only when the screen calls send. Whatever it publishes until then, the sentence counts.
     */
    public fun lay(
        owner: TitleSession,
        frame: SessionState,
        table: Table,
        held: (send: () -> Unit) -> Unit,
        refused: (Weak) -> Unit,
    ): Boolean {
        val case = OpenCase.of(owner, frame) ?: return false
        val answer = case.answer(table.sentence, table.papers) ?: return false
        val weak = { case.weakPoint(table.sentence, table.papers) }
        if (case.isKnown(answer)) {
            refused(weak())
            return true
        }
        val holds = case.isHeld(answer)
        val send = { owner.tell(frame, Input.Submit(case.index, answer)) { if (!holds) refused(weak()) } }
        if (holds) held(send) else send()
        return true
    }

    /**
     * The envelope that [frame] is about, with what lies in it: the one that waits for his finger, or the one he has just
     * closed, until a new row stands below it. Null in every other frame, and when that evening can no longer be read.
     */
    public suspend fun envelope(
        owner: TitleSession,
        frame: SessionState,
    ): CaseFile.Envelope? = frame.sealAtHand()?.let { seal -> owner.book(frame)?.contents(seal) }

    /** For a player who cannot lay papers: what he could say with the papers he holds, once he was refused often. */
    public fun labels(
        owner: TitleSession,
        frame: SessionState,
    ): PersistentList<OptionView> {
        val case = OpenCase.of(owner, frame) ?: return persistentListOf()
        return owner.visibleToolRows(frame, case.refusals, NO_TIME)
    }

    /**
     * The papers that carry [label], for a screen that lays them down before the story goes on. Null as long as the label
     * is not offered to him: asked too early, this would be the solution.
     */
    public fun papers(
        owner: TitleSession,
        label: OptionView,
    ): PersistentList<Target>? {
        val frame = owner.state.value
        val case = OpenCase.of(owner, frame) ?: return null
        val laid = owner.toolRowInput(frame, label, case.refusals, NO_TIME)?.target
        return laid?.table()?.items?.toPersistentList()
    }

    /** Lays the papers that carry [label], as if his hands had done it. */
    public fun choose(
        owner: TitleSession,
        frame: SessionState,
        label: OptionView,
    ): Boolean = choose(owner, frame, label) { it() }

    /** The same for a screen that shows it, as [lay] does. */
    public fun choose(
        owner: TitleSession,
        frame: SessionState,
        label: OptionView,
        held: (send: () -> Unit) -> Unit,
    ): Boolean {
        val case = OpenCase.of(owner, frame) ?: return false
        val answer = owner.toolRowInput(frame, label, case.refusals, NO_TIME) ?: return false
        held { owner.tell(frame, answer) }
        return true
    }
}

/** The list opens by refusals, never by waiting. */
private const val NO_TIME = 0L

internal fun SessionState.openCase(): InteractionView? =
    interaction?.takeIf { it.present == Presentation.TOOL && it.tool == Cases.KIND && decisionContext != null }

/** In a group he speaks to the one who spoke last. */
private fun SessionState.listener(question: InteractionView): String {
    val cast = view.raw.cast
    val id = (question.context as? OpContext.InThread)?.id
    val thread = cast.threads.firstOrNull { it.id == id }
    if (thread != null && thread.kind != ThreadKind.GROUP) return sourceLabel(thread.id).orEmpty()
    val last = view.items(question.context).lastOrNull { it is Item.Bubble && it.from != view.raw.player }
    return (last as? Item.Bubble)?.let { cast.shownName(it.from) } ?: thread?.title.orEmpty()
}

/** The word before the question says to the script which tool it opens. It is no part of the question. */
internal fun World.withoutKeyword(prompt: String): String =
    if (prompt.substringBefore(KEYWORD_END) in keywords) prompt.substringAfter(KEYWORD_END) else prompt

private const val KEYWORD_END = " · "

internal fun EpisodePack.sentences(index: Int): PersistentList<Cases.Sentence> =
    (choiceDirection(index)?.get("claim") as? JsonArray)
        .orEmpty()
        .mapNotNull { entry ->
            val claim = entry as? JsonObject ?: return@mapNotNull null
            val id = claim.text("id").takeIf(String::isNotBlank) ?: return@mapNotNull null
            // The binding keeps the head of its source: text("...").
            Cases.Sentence(ClaimId(id), claim.text("from").substringAfter('"').substringBeforeLast('"'))
        }.toPersistentList()

private fun JsonObject.text(key: String): String = (get(key) as? JsonPrimitive)?.content.orEmpty()

internal fun SessionState.papers(exhibits: List<CaseFile.Exhibit> = emptyList()): List<Cases.Paper> =
    exhibitPapers(exhibits) + savedPapers()

private fun SessionState.exhibitPapers(exhibits: List<CaseFile.Exhibit>): List<Cases.Paper> {
    val known = exhibits.associateBy { it.pin }
    val titles =
        view.pack
            ?.pins
            .orEmpty()
            .associate { it.id to it.title }
    return visiblePins()
        .held
        .map { id -> Cases.Paper(Target.Pin(id), known[id]?.title ?: titles[id] ?: id.value, known[id]?.number) }
        .sortedBy { it.number ?: Int.MAX_VALUE }
}

/**
 * The messages that he saved himself, in his own order and in the words he took. A picture he took lies at a message and
 * is none.
 */
private fun SessionState.savedPapers(): List<Cases.Paper> =
    visiblePins()
        .saved
        .filter { keptPicture(it) == null }
        .mapNotNull { pin ->
            val words = held(pin.thread, pin.seq)?.visibleFragment().orEmpty().ifBlank { return@mapNotNull null }
            Cases.Paper(
                Target.Message(pin.thread, words, pin.seq),
                listOfNotNull(sourceLabel(pin.thread), words).joinToString(" · "),
            )
        }.distinct()
