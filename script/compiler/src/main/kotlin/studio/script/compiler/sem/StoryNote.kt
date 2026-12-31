package studio.script.compiler.sem

import studio.kernel.Problem
import studio.kernel.Severity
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

/** Without an hour a date is a remark. Whoever meant one is told that the clock stays where it is. */
internal fun idleDate(
    words: String,
    note: StoryNote,
    ref: SourceRef,
): Problem? {
    if (note !is StoryNote.Phone || note.from != null) return null
    val said = words.split(',').drop(AFTER_NAME).map(String::trim)
    val date = said.firstOrNull { DayPhrase.read(it)?.isSameDay == false } ?: return null
    val told = "'$date' has no hour, so it is for people and the clock stays where it is."
    return noteProblem("$told To set a time write 'from 09:00, the next day'.", ref, Severity.WARNING)
}

/** The date a PHONE note means, by the words behind its hour. Any other words there are for people. */
public data class DayPhrase(
    val kind: DayWord,
    val word: String,
) {
    override fun toString(): String = kind.form.replace("%s", word)

    /** It says that the date stays, and no more. An hour that lies on another one does not go with it. */
    internal val isSameDay: Boolean get() = kind == DayWord.OTHER && same.matches(word.lowercase())

    internal val isNight: Boolean get() = night.containsMatchIn(word.lowercase())

    /** "The next week" is no date for a clock, and nobody knows whether "the next town" is meant for one. */
    internal val isClear: Boolean
        get() =
            isSameDay || time.matches(word) ||
                (kind in listOf(DayWord.AGAIN, DayWord.LATER) && moment.matches(word))

    internal companion object {
        /** A capital, a second space, a full stop, a missing "the" or "tomorrow" leaves the date as clear as it was. */
        fun read(clause: String): DayPhrase? {
            val said =
                clause
                    .lowercase()
                    .replace(spaces, " ")
                    .removeSuffix(".")
                    .replace(following, "the next")
                    .replace(tomorrow) { "the next ${it.groupValues.last().ifEmpty { "day" }}" }
                    .replace(bare, "$1the $2 $3")
            return DayWord.entries.firstNotNullOfOrNull { kind ->
                kind.words.matchEntire(said)?.let { found ->
                    DayPhrase(kind, if (kind == DayWord.OTHER) clause else found.groupValues.last(String::isNotEmpty))
                }
            }
        }

        private val spaces = Regex("\\s+")
        private val time = Regex(TIME)
        private val same = Regex(SAME)
        private val night = Regex("(?:night|raat|रात)$")

        /** They go back or on within a day, and no day has two of them to choose from. */
        private val moment = Regex("hour|minute|moment|time")
        private val following = Regex("^(on )?(the )?following\\b|^on the next\\b")
        private val tomorrow = Regex("^tomorrow\\b(?: ($TIME)\\b)?")

        /** "Next door" is no date. */
        private val bare = Regex("^(later )?(same|next) ($TIME)\\b")
    }
}

private const val BEHIND = """(?:[^\p{L}\p{M}\p{N}'’-].*)?"""
private const val TIME = "day|dawn|sunrise|morning|noon|midday|afternoon|dusk|sunset|evening|night|midnight"

private const val LONG = "week|weekend|fortnight|month|year|(?:mon|tues|wednes|thurs|fri|satur|sun)day"
private const val MONTH =
    "(?:jan(?:uary)?|feb(?:ruary)?|mar(?:ch)?|apr(?:il)?|may|june?|july?|aug(?:ust)?|sept?(?:ember)?|" +
        "oct(?:ober)?|nov(?:ember)?|dec(?:ember)?)"
private const val AFTER_NAME = 1
private const val NTH = "\\d{1,2}(?:st|nd|rd|th)?"

private const val HINDI_MONTH =
    "जनवरी|फ़रवरी|फरवरी|मार्च|अप्रैल|मई|जून|जुलाई|अगस्त|" +
        "सितंबर|सितम्बर|अक्टूबर|अक्तूबर|नवंबर|नवम्बर|दिसंबर|दिसम्बर"

private const val SAME =
    "(?:earlier |on )?(?:the same|that|the very same) (?:$TIME)|today|this (?:$TIME)|" +
        "usi (?:din|raat|shaam|subah)|aaj|उसी (?:दिन|रात|शाम|सुबह)|आज"

/**
 * What names a date and is none of the three forms: a step in days, a day of the calendar, one of the three behind words
 * for people, "at home the next day", or the next day in Hindi. It is a whole clause, so "the day before the wedding" is
 * for people.
 */
private const val DATE =
    ".* (?:the next (?:$TIME)|tomorrow|the same (?:$TIME) again|later the same (?:$TIME))|" +
        "(?:on |in )?(?:the |a |an )?(?:" +
        "(?:next|coming|last|previous) (?:$LONG)|(?:last|previous) (?:$TIME)|yesterday(?: (?:$TIME))?|" +
        "(?:$TIME) (?:before|after)(?: tomorrow| yesterday)?|" +
        "(?:[a-z0-9]+ )?(?:day|night|week|month|year)s? (?:later|earlier|ago|before|after)|" +
        "$NTH (?:of )?$MONTH(?:,? \\d{4})?|$MONTH $NTH(?:,? \\d{4})?)|" +
        "(?:on |this )?(?:mon|tues|wednes|thurs|fri|satur|sun)day(?: (?:$TIME))?|" +
        "\\d{1,4}[./-]\\d{1,2}[./-]\\d{1,4}|\\d{1,2} (?:$HINDI_MONTH)(?:,? \\d{4})?|" +
        "(?:अगले|अगली|agle|agli|doosre|dusre|doosri|dusri|दूसरे|दूसरी) [\\p{L}\\p{M}]+|कल|kal|परसों|parson?|" + SAME

public enum class DayWord(
    internal val form: String,
) {
    AGAIN("the same %s again"),
    NEXT("the next %s"),
    LATER("later the same %s"),

    /** A date that this note cannot set. */
    OTHER("%s"),
    ;

    /** Whatever follows a time of day, "the next day at home" says when it is. */
    internal val words: Regex =
        if (form == "%s") {
            Regex("($DATE)")
        } else {
            Regex(form.replace("%s", "($TIME)") + BEHIND + "|" + form.replace("%s", """([\p{L}\p{M}]+)"""))
        }
}
