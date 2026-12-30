package studio.script.compiler.sem

import studio.kernel.SourceRef
import studio.kernel.StoryClock

/** A line `# WORD: ...` for the platform. It holds ids, numbers and times only; the sentence stays in [Placed.words]. */
public sealed interface StoryNote {
    public val ref: SourceRef

    /** From here the player holds the phone of [who], as [holder] where that is somebody else. Both are names of the cast. */
    public data class Phone(
        val who: String,
        val from: StoryClock?,
        override val ref: SourceRef,
        val day: DayPhrase? = null,
        val holder: String? = null,
    ) : StoryNote

    /** What came between two times while this phone lay away. */
    public data class Away(
        val from: StoryClock,
        val to: StoryClock,
        override val ref: SourceRef,
    ) : StoryNote

    public data class AwayEnd(
        override val ref: SourceRef,
    ) : StoryNote

    /** The message below is met on two phones, word for word. */
    public data class Same(
        val id: String,
        override val ref: SourceRef,
    ) : StoryNote

    /** The message above was read at this time. */
    public data class Seen(
        val at: StoryClock,
        override val ref: SourceRef,
    ) : StoryNote

    public data class How(
        val way: Way,
        override val ref: SourceRef,
    ) : StoryNote

    /** [chapter] is null when the writer has not said where the lock opens. */
    public data class Locked(
        val id: String,
        val chapter: Int?,
        override val ref: SourceRef,
    ) : StoryNote

    /** The story clock runs with the player's. [from] is null when the writer gave a length alone. */
    public data class RealTime(
        val from: StoryClock?,
        val seconds: Int,
        override val ref: SourceRef,
    ) : StoryNote

    public data class Draft(
        val id: String,
        override val ref: SourceRef,
    ) : StoryNote

    public data class Fuse(
        val seconds: Int,
        override val ref: SourceRef,
    ) : StoryNote

    /** Silence counts as this answer of the question below, the first being 1. */
    public data class NoAnswer(
        val answer: Int,
        override val ref: SourceRef,
    ) : StoryNote

    public data class Media(
        val ids: List<String>,
        override val ref: SourceRef,
    ) : StoryNote

    public data class Hint(
        val step: Int,
        override val ref: SourceRef,
    ) : StoryNote

    public data class Ticks(
        override val ref: SourceRef,
    ) : StoryNote

    public data class Then(
        override val ref: SourceRef,
    ) : StoryNote

    /** What the item below says wrong is said wrong on purpose. */
    public data class Meant(
        override val ref: SourceRef,
    ) : StoryNote
}

/** How the player does it, after `HOW:`. */
public sealed interface Way {
    /** [seconds] is null for the whole film. */
    public data class Film(
        val id: String,
        val seconds: IntRange?,
    ) : Way

    public data class Thing(
        val id: String,
    ) : Way

    /** [within] is a paper and [finds] a number of hits, each only if the writer named it. */
    public data class Search(
        val query: String,
        val within: String?,
        val finds: Int?,
    ) : Way

    public data object Call : Way

    public data object PhoneOrFace : Way

    /** Free words: somebody has to read them. */
    public data object Other : Way
}

/** The date a PHONE note means, by the words right after its hour. Any other words there are for people. */
public data class DayPhrase(
    val kind: DayWord,
    val word: String,
) {
    override fun toString(): String = kind.form.replace("%s", word)

    internal companion object {
        /** A capital, a second space, a full stop or a missing "the" leaves the date as clear as it was. */
        fun read(clause: String): DayPhrase? {
            val said =
                clause
                    .lowercase()
                    .replace(spaces, " ")
                    .removeSuffix(".")
                    .replace(bare, "$1the $2 $3")
            return DayWord.entries.firstNotNullOfOrNull { kind ->
                kind.words.matchEntire(said)?.let { DayPhrase(kind, it.groupValues.last()) }
            }
        }

        private val spaces = Regex("\\s+")

        /** "Next door" is no date. */
        private val bare = Regex("^(later )?(same|next) (day|morning|noon|afternoon|evening|night)\\b")
    }
}

public enum class DayWord(
    internal val form: String,
) {
    AGAIN("the same %s again"),
    NEXT("the next %s"),
    LATER("later the same %s"),
    ;

    internal val words: Regex = Regex(form.replace("%s", """(\p{L}+)"""))
}
