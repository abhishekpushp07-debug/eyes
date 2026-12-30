package studio.script.compiler.sem

import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.kernel.SourceRef
import studio.kernel.StoryClock

private const val ONE = 1
private const val PAIR = 2
private const val FIRST_HINT = 1
private const val SECOND_HINT = 2

/** The one table of the writer's words, with the form a wrong note is answered with. */
public enum class NoteWord(
    public val text: String,
    internal val form: String,
    internal val read: (String, SourceRef) -> StoryNote?,
    internal val limit: String = "",
) {
    PHONE("PHONE", "name, from 09:00 / name, held by another name, from 09:00, the next day", ::readPhone),
    AWAY("AWAY", "09:00 to 09:20", ::readAway),
    AWAY_END("AWAY END", "", { _, ref -> StoryNote.AwayEnd(ref) }),
    SAME("SAME", "M0101", { words, ref -> readId(words)?.let { StoryNote.Same(it, ref) } }),
    SEEN("SEEN", "11:06", ::readSeen),
    HOW("HOW", "film V0101, second 9 to 11 / object O0201 / search \"words\"", ::readHow),
    LOCKED("LOCKED", "G0201, opens in chapter 5", ::readLock),
    REAL_TIME("REAL TIME", "from 09:10 to 09:14", ::readRealTime, ", an hour at most"),
    DRAFT("DRAFT", "D01", { words, ref -> readId(words)?.let { StoryNote.Draft(it, ref) } }),
    FUSE("FUSE", "8", { words, ref -> readSeconds(words)?.let { StoryNote.Fuse(it, ref) } }),
    NO_ANSWER("IF NO ANSWER", "2", ::readNoAnswer),
    MEDIA("MEDIA", "P0101", ::readMedia),
    HINT_1("HINT 1", "a sentence", { words, ref -> StoryNote.Hint(FIRST_HINT, ref).takeIf { words.isNotEmpty() } }),
    HINT_2("HINT 2", "a sentence", { words, ref -> StoryNote.Hint(SECOND_HINT, ref).takeIf { words.isNotEmpty() } }),
    TICKS("TICKS", "what they show", { words, ref -> StoryNote.Ticks(ref).takeIf { words.isNotEmpty() } }),
    THEN("THEN", "what happens", { words, ref -> StoryNote.Then(ref).takeIf { words.isNotEmpty() } }),
    MEANT("MEANT", "why", { words, ref -> StoryNote.Meant(ref).takeIf { words.isNotEmpty() } }),
    ;

    internal fun opens(line: String): Boolean = if (this == AWAY_END) line == text else line.startsWith("$text:")
}

/** [word] is null for a note between people, [note] for a known word whose rest cannot be read. */
public data class NoteReading(
    val word: NoteWord?,
    val words: String,
    val note: StoryNote?,
    val problem: Problem?,
)

/** The one parser of the writer's notes. The compiler and the loose draft check both read with it. */
public object NoteReader {
    private const val SHORT = 4
    private val hint = Regex("""^HINT\b""")

    public fun read(
        text: String,
        ref: SourceRef,
    ): NoteReading {
        val line = text.plain().trim()
        val word =
            NoteWord.entries.firstOrNull { it.opens(line) } ?: return NoteReading(null, line, null, slip(line, ref))
        val words = line.removePrefix(word.text).removePrefix(":").trim()
        val note = word.read(words, ref)
        val form = "'# ${word.text}: ${word.form}'${word.limit}"
        val problem = if (note == null) noteProblem("Write it as $form.", ref) else idleDate(words, note, ref)
        return NoteReading(word, words, note, problem)
    }

    /** Without an hour a date is a remark. Whoever meant one is told that the clock stays where it is. */
    private fun idleDate(
        words: String,
        note: StoryNote,
        ref: SourceRef,
    ): Problem? {
        if (note !is StoryNote.Phone || note.from != null) return null
        val said = words.split(',').drop(ONE).map(String::trim)
        val date = said.firstOrNull { DayPhrase.read(it) != null } ?: return null
        val told = "'$date' has no hour, so it is for people and the clock stays where it is."
        return noteProblem("$told To set a time write 'from 09:00, the next day'.", ref, Severity.WARNING)
    }

    private fun slip(
        line: String,
        ref: SourceRef,
    ): Problem? {
        if (hint.containsMatchIn(line)) {
            return noteProblem("A question has two hints: '# HINT 1: ...' and '# HINT 2: ...'.", ref)
        }
        val word = nearest(line) ?: return null
        val mark = if (word == NoteWord.AWAY_END) word.text else "${word.text}:"
        return noteProblem("This note is read as plain text. Did you mean '# $mark'?", ref, Severity.WARNING)
    }

    private fun nearest(line: String): NoteWord? {
        val head = line.substringBefore(':').filter(Char::isLetterOrDigit)
        // AWAY END starts like AWAY, so the later word of the table is the nearer one.
        return NoteWord.entries.lastOrNull { word ->
            val bare = line.startsWith(word.text) && line.getOrNull(word.text.length)?.isLetter() != true
            bare || ((':' in line || word == NoteWord.AWAY_END) && head.equals(word.letters, ignoreCase = true))
        } ?: NoteWord.entries.firstOrNull { ':' in line && slipped(head, it.letters) }
    }

    /** One slip in a word written with capitals as the notes are. */
    private fun slipped(
        typed: String,
        word: String,
    ): Boolean {
        // A short word is one letter away from many ordinary ones, so its first letter has to be right.
        return typed == typed.uppercase() && (word.length > SHORT || typed.firstOrNull() == word.first()) &&
            oneSlip(typed, word)
    }

    private val NoteWord.letters get() = text.filterNot { it == ' ' }
}

/** One letter missing, extra or wrong, or two swapped. A mark of the script counts as a letter. */
internal fun oneSlip(
    typed: String,
    word: String,
): Boolean {
    val same = typed.commonPrefixWith(word).length
    val left = typed.drop(same)
    val right = word.drop(same)
    return left.drop(ONE) == right || left == right.drop(ONE) || left.drop(ONE) == right.drop(ONE) ||
        (left.take(PAIR).reversed() == right.take(PAIR) && left.drop(PAIR) == right.drop(PAIR))
}

internal fun noteProblem(
    message: String,
    ref: SourceRef,
    severity: Severity = Severity.ERROR,
): Problem = Problem(ProblemCode.BIND_INVALID, severity, message, ref)

private const val ID = "[A-Z]+[0-9]+[A-Za-z]?"
private const val AT = """[0-9]{1,4}(?:\.[0-5][0-9])?"""
private const val SECONDS_PER_MINUTE = 60
private const val MINUTES_PER_DAY = 1440
private const val HOUR = 3600
private const val NONE = 0
private const val ONE_CLAUSE = 1
private const val TWO_CLAUSES = 2
private const val HELD_BY = "held by"
private val spaces = Regex(" +")
private val identifier = Regex(ID)
private val span = Regex("""(?:from )?([0-9:.]+) ?(?:to|[-‑–—]) ?([0-9:.]+)(?:,.*)?""")
private val length = Regex("""([0-9]{1,4}) ?(?:(min|minutes?)|s|sec|seconds?)?(?:,.*)?""")
private val answer = Regex("""([1-9][0-9]?)(?:,.*)?""")

// Words for people may follow a comma, but not something that looks like the rest of the note and cannot be read.
private val timed = Regex("""(?:from |at )?\p{Nd}{1,4}(?: ?(?:h|am|pm|o.clock)\b.*)?|.*\p{Nd}[:.]\p{Nd}.*""")
private const val CHAPTER = """(?i:chapter|episode)"""
private val lock =
    Regex("""($ID)(?:,(?i: opens in )$CHAPTER ([0-9]{1,2})(?:,.*)?|,(?!(?i: *opens?\b)|.*\b$CHAPTER ?[0-9]).*)?""")
private const val SECONDS =
    """(?i:second|(?:(?:from|at|between) )?[0-9]+(?:[.:][0-9]+)? *(?:,|-|–|to\b|and\b|s\b|sec|min|$))"""
private val film = Regex("""film ($ID)(?:,(?i: seconds?) ($AT)(?: to ($AT))?(?:,.*)?|,(?! *$SECONDS).*)?""")
private val thing = Regex("""object ($ID)(?:,.*)?""")
private val search = Regex("""search\s+"([^"]*)"(?:,? in ($ID))?(?:,? finds ([0-9]{1,4}|nothing))?""")
private val quoted = Regex("""search\s+"""")

private fun clock(text: String): StoryClock? = StoryClock.parse(text).getOrNull()

/** The first clause of a note is for the machine, what follows its comma mostly for people. */
private fun String.clause(): String = substringBefore(',').trim()

private fun readId(words: String): String? = words.clause().takeIf(identifier::matches)

private fun readPhone(
    words: String,
    ref: SourceRef,
): StoryNote? {
    val clauses = words.split(',').map { it.replace(spaces, " ").trim() }
    val holder =
        clauses
            .getOrNull(ONE_CLAUSE)
            ?.takeIf(::isHeld)
            ?.drop(HELD_BY.length)
            ?.trim()
    val said = clauses.drop(if (holder == null) ONE_CLAUSE else TWO_CLAUSES)
    val hour = said.firstOrNull().orEmpty().lowercase()
    val from = clock(hour.removePrefix("from "))
    // An hour in the wrong place, or one of the three forms without one, would leave the clock where it is without a word.
    val dated = said.mapNotNull(DayPhrase::read).any { it.kind != DayWord.OTHER }
    val astray = dated || said.any { timed.matches(it.lowercase()) }
    if (clauses.first().isEmpty() || holder?.isEmpty() == true || said.any(::isHeld)) return null
    if (from == null && (astray || hour.startsWith("from "))) return null
    val days = days(said.drop(ONE_CLAUSE))
    return StoryNote.Phone(clauses.first(), from, ref, days.firstOrNull(), holder).takeIf { days.size <= ONE }
}

private fun isHeld(clause: String): Boolean = clause.startsWith(HELD_BY, ignoreCase = true)

/** Words for people may stand between the hour and its date. Behind them "the next town" is one of theirs. */
private fun days(clauses: List<String>): List<DayPhrase> =
    clauses
        .withIndex()
        .mapNotNull { (place, words) ->
            DayPhrase.read(words)?.takeIf { place == NONE || it.isClear || it.kind == DayWord.OTHER }
        }.distinct()

private fun clocks(words: String): Pair<StoryClock, StoryClock>? {
    val (from, to) = span.matchEntire(words)?.destructured ?: return null
    return clock(from)?.let { start -> clock(to)?.let { start to it } }
}

private fun readAway(
    words: String,
    ref: SourceRef,
): StoryNote? = clocks(words)?.let { (from, to) -> StoryNote.Away(from, to, ref) }

private fun readSeen(
    words: String,
    ref: SourceRef,
): StoryNote? = clock(words.clause().substringBefore(' '))?.let { StoryNote.Seen(it, ref) }

private fun readLock(
    words: String,
    ref: SourceRef,
): StoryNote? {
    val (id, chapter) = lock.matchEntire(words)?.destructured ?: return null
    return StoryNote.Locked(id, chapter.toIntOrNull(), ref)
}

private fun readSeconds(words: String): Int? {
    val (amount, minutes) = length.matchEntire(words)?.destructured ?: return null
    val seconds = if (minutes.isEmpty()) amount.toInt() else amount.toInt() * SECONDS_PER_MINUTE
    return seconds.takeIf { it > NONE }
}

private fun readRealTime(
    words: String,
    ref: SourceRef,
): StoryNote? {
    val note =
        clocks(words)?.let { (from, to) -> lasting(from, to, ref) }
            ?: readSeconds(words)?.let { StoryNote.RealTime(null, it, ref) }
    // Nobody sits before a phone for longer. Two times the wrong way round would be almost a day.
    return note?.takeIf { it.seconds in ONE..HOUR }
}

private fun lasting(
    from: StoryClock,
    to: StoryClock,
    ref: SourceRef,
): StoryNote.RealTime {
    val minutes = (to.minuteOfDay - from.minuteOfDay).mod(MINUTES_PER_DAY)
    return StoryNote.RealTime(from, minutes * SECONDS_PER_MINUTE, ref)
}

private fun readNoAnswer(
    words: String,
    ref: SourceRef,
): StoryNote? = answer.matchEntire(words)?.let { StoryNote.NoAnswer(it.destructured.component1().toInt(), ref) }

private fun readMedia(
    words: String,
    ref: SourceRef,
): StoryNote? {
    val ids = words.split(',').map(String::trim)
    return StoryNote.Media(ids, ref).takeIf { ids.all(identifier::matches) }
}

private fun readHow(
    words: String,
    ref: SourceRef,
): StoryNote? {
    // A capital at the start of the sentence and quotes that a keyboard has bent change nothing.
    val subject = words.split(' ', ',').first().lowercase()
    val plain = subject + words.drop(subject.length).straight()
    val way =
        when {
            words.isEmpty() -> null
            subject == "film" -> readFilm(plain)
            subject == "object" -> thing.matchEntire(plain)?.let { Way.Thing(it.destructured.component1()) }
            quoted.matchesAt(plain, NONE) -> readSearch(plain)
            plain.startsWith("place a call") -> Way.Call
            plain.startsWith("phone or face") -> Way.PhoneOrFace
            else -> Way.Other
        }
    return way?.let { StoryNote.How(it, ref) }
}

/** Seconds alone, or a film's clock as in 1.24. */
private fun second(text: String): Int? {
    val seconds = text.substringAfter('.').toIntOrNull() ?: return null
    return (text.substringBefore('.', "").toIntOrNull() ?: NONE) * SECONDS_PER_MINUTE + seconds
}

private fun readFilm(words: String): Way? {
    val (id, first, last) = film.matchEntire(words)?.destructured ?: return null
    val start = second(first) ?: return Way.Film(id, null)
    val end = second(last) ?: start
    return Way.Film(id, start..end).takeIf { start <= end }
}

private fun readSearch(words: String): Way? {
    val (query, within, finds) = search.matchEntire(words)?.destructured ?: return null
    val hits = if (finds == "nothing") NONE else finds.toIntOrNull()
    return Way.Search(query, within.ifEmpty { null }, hits)
}
