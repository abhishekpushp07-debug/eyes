package studio.engine.query

import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.persistentListOf
import studio.kernel.ContactId
import studio.kernel.PinId
import studio.kernel.StoryDate
import studio.kernel.StoryInstant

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
     * say any more when the story began, and then the [date] has to do.
     */
    public data class Day(
        val number: Int?,
        val date: StoryDate,
        val moments: PersistentList<Moment>,
    )

    /** One thing that he did or received on a day, newest last. */
    public data class Moment(
        val kind: MomentKind,
        val words: String,
        val at: StoryInstant?,
    )

    public enum class MomentKind { FOUND, PROVED, DECIDED, SEALED, OPENED }

    /** [number] is given once, in the order in which he received them. Papers and hearings may quote it. */
    @Suppress("LongParameterList")
    public data class Exhibit(
        val number: Int,
        val pin: PinId,
        val title: String,
        val words: String,
        val from: String?,
        val episode: Int,
        val at: StoryInstant?,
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

    /** An answer that was put away unread on [day], if that day has a number. [said] stays null until the story opens it. */
    public data class Envelope(
        val id: String,
        val day: Int?,
        val at: StoryInstant?,
        val said: String? = null,
    )
}
