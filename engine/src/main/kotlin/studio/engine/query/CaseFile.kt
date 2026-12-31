package studio.engine.query

import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.PersistentMap
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentMapOf
import kotlinx.collections.immutable.toPersistentMap
import studio.engine.casefile.told
import studio.engine.director.RevealedWorld
import studio.kernel.AppId
import studio.kernel.AssetId
import studio.kernel.ContactId
import studio.kernel.PinId
import studio.kernel.StoryDate
import studio.kernel.StoryInstant
import studio.kernel.ThreadId

/**
 * The case as this player holds it tonight: only what his own road has shown him, in words he has already read.
 * It is made new from the season and the live session on every reading and is never saved.
 */
@Suppress("LongParameterList")
public data class CaseFile(
    val people: PersistentList<Person> = persistentListOf(),
    val days: PersistentList<Day> = persistentListOf(),
    val exhibits: PersistentList<Exhibit> = persistentListOf(),
    val proved: PersistentList<Fact> = persistentListOf(),
    val open: PersistentList<Question> = persistentListOf(),
    val sealed: PersistentList<Envelope> = persistentListOf(),
    val suspected: PersistentList<Suspicion> = persistentListOf(),
    internal val scenes: PersistentList<Scene> = persistentListOf(),
) {
    /** Somebody he has met or heard of, under the name his phone shows for them now. */
    public data class Person(
        val contact: ContactId,
        val name: String,
        val met: StoryInstant?,
    )

    /**
     * [number] counts from the first day of the story, so "day four" is the same day everywhere. It is null when nobody can
     * say any more when the story began, and on a day before that. Then the [date] has to do. [people] are those whose
     * messages he read or whom he answered on that day, in the order they came.
     */
    public data class Day(
        val number: Int?,
        val date: StoryDate,
        val moments: PersistentList<Moment>,
        val people: PersistentList<ContactId> = persistentListOf(),
    )

    /** One thing that he did or received on a day, newest last. */
    public data class Moment(
        val kind: MomentKind,
        val words: String,
        val at: StoryInstant?,
    )

    public enum class MomentKind { FOUND, PROVED, DECIDED, SEALED, OPENED }

    /**
     * [number] is given once, in the order in which he received them. Papers and hearings may quote it. [thread] and [row] lead
     * back to the message that brought it, and [row] counts in its own [episode], like HistoryItem.item. [app] is where
     * he found it when that was neither a conversation nor a room.
     */
    @Suppress("LongParameterList")
    public data class Exhibit(
        val number: Int,
        val pin: PinId,
        val title: String,
        val words: String,
        val from: String?,
        val episode: Int,
        val at: StoryInstant?,
        val thread: ThreadId? = null,
        val row: Int? = null,
        val app: AppId? = null,
    )

    /** He was asked [asked] and he said [said], both in the words that stood on his screen. */
    public data class Answer(
        val episode: Int,
        val interaction: Int,
        val asked: String,
        val said: String,
        val at: StoryInstant?,
    )

    /** An answer that held. [exhibits] are the numbers it stands on. */
    public data class Fact(
        val answer: Answer,
        val exhibits: PersistentList<Int>,
    )

    /** Something the story still owes him, or a question he left lying. */
    public data class Question(
        val id: String,
        val words: String,
        val since: StoryInstant?,
    )

    /**
     * An answer that was put away unread on [day], if that day has a number. [said] stays null until the story opens it,
     * and then [exhibits] are the numbers of the papers he laid with it.
     */
    public data class Envelope(
        val id: String,
        val day: Int?,
        val at: StoryInstant?,
        val said: String? = null,
        val exhibits: PersistentList<Int> = persistentListOf(),
    )

    /**
     * Whom he suspected when an evening closed, under the [name] that he tapped. It is what he believed and never a fact:
     * nothing here says whether he was right. An evening on which he named nobody has none.
     */
    public data class Suspicion(
        val episode: Int,
        val day: Int?,
        val date: StoryDate,
        val contact: ContactId,
        val name: String,
    )

    /**
     * "You said so on day four", under the message that says who it was, for whoever had named that very one on an evening
     * before. He reads the first of them. Whom he never named has none, and nothing tells him that he was wrong.
     */
    public class Echoes internal constructor(
        private val said: List<Suspicion>,
        private val told: Map<Pair<Int, Int>, ContactId>,
    ) {
        /** Under row [seq] of the finished evening [episode]. */
        public fun before(
            episode: Int,
            seq: Int,
        ): Suspicion? = told[episode to seq]?.let { said(it, episode) }

        /** The rows of this evening, as far as it has come. */
        public fun tonight(view: RevealedWorld): PersistentMap<Int, Suspicion> {
            val pack = view.pack ?: return persistentMapOf()
            return view
                .told(pack)
                .mapNotNull { (row, who) -> said(who, pack.header.episode)?.let { row to it } }
                .toMap()
                .toPersistentMap()
        }

        private fun said(
            who: ContactId,
            until: Int,
        ) = said.firstOrNull { it.contact == who && it.episode < until }
    }

    /**
     * One thing that he saw on a day, to remind him of it. [words] are the question he was asked, what is owed to him, or
     * what [from] wrote to him first, always as it stood there. [answer] is his own, and it is missing while it lies in an
     * envelope. [media] is the photograph or clip that he answered or was sent.
     */
    @Suppress("LongParameterList")
    public data class Scene(
        val day: Int?,
        val date: StoryDate,
        val about: About,
        val words: String,
        val at: StoryInstant? = null,
        val from: String? = null,
        val answer: Answer? = null,
        val media: AssetId? = null,
    )

    public enum class About { DECIDED, SEALED, OPEN, PROVED, MET }
}
