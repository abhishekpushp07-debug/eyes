package studio.engine.query

import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.persistentListOf
import studio.kernel.AppId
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
     * After the end: where his road turned, and that there were others. The other roads have no names here.
     * What they were is for another evening, not for a list.
     */
    public data class RoadMap(
        /** The writer's name for the ending he reached. */
        val ending: String,
        val turns: PersistentList<Turn>,
    ) {
        /**
         * What he [chose] on that [day] of the story. From here [roads] roads went on, his own among them.
         * [alike] is the share in a hundred of players who chose as he did, only when he agreed to share and enough did.
         */
        public data class Turn(
            val chose: Answer,
            val day: Int,
            val roads: Int,
            val alike: Int? = null,
        )
    }
}
