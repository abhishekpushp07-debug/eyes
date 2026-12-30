package studio.script.compiler.check

import studio.kernel.Problem
import studio.kernel.Severity
import studio.kernel.SourceRef
import studio.kernel.ThreadId
import studio.script.compiler.ast.Item
import studio.script.model.Cast
import studio.script.model.story.StoryLine
import studio.script.model.story.WatchBook

/**
 * Nobody quotes what he could not have read. Four or more words between quotation marks that stand in an earlier line
 * are a quotation, if at least two of them are no everyday words.
 */
internal object WatcherQuoteCheck : SeasonCheck {
    override fun check(input: SeasonInput): List<Problem> {
        // While the file of watchers has faults nobody knows who reads along, and nobody is accused.
        if (WatchBooks.check(input).isNotEmpty()) return emptyList()
        val talk = WatchBooks.readable(input).talk
        val threads = input.tree.resolved.threads.threads.values + input.source.cast.threads
        val chats = threads.associate { it.id to it.written }
        val rows =
            input.books
                .of(WatchBook.TABLE)
                ?.value
                ?.quote
                .orEmpty()
        val bound =
            rows
                .mapNotNull { row ->
                    input.line(row.at)?.let { it to row.of?.let { of -> input.line(of) } }
                }.toMap()
        val quotations = talk.speeches.filter { it.ref !in bound }.flatMap(::quotations)
        val found =
            if (quotations.isEmpty()) {
                emptyList()
            } else {
                val library = Library(input, talk, quotations)
                quotations.mapNotNull { Trace(talk, library, chats, it).problem() }
            }
        return (
            found +
                bound.mapNotNull { (at, of) ->
                    of?.let { repeated(talk, chats, at, it) }
                }
        ).distinctBy { it.ref }
    }

    /** The writer says himself what this line repeats. */
    private fun repeated(
        talk: Talk,
        chats: Map<ThreadId, String>,
        at: SourceRef,
        of: SourceRef,
    ): Problem? {
        val by = talk.said(at).firstOrNull { it.from != null }
        if (by?.at == null || by.from == null) return null
        val place = talk.said(of).firstNotNullOfOrNull { it.thread }?.let(chats::get)
        val reach = Worlds(talk, talk.said(of), by.from, Judged(by.at)).verdict().reach
        return if (reach == Reach.Yes) null else stolen(at, by.from.value, of, place, reach)
    }

    /** Null for a line of another season. */
    private fun SeasonInput.line(at: StoryLine): SourceRef? =
        episodes
            .takeIf { at.season == tree.season.id }
            ?.find { it.pack.header.episode == at.episode }
            ?.sources
            ?.refs
            ?.get(at.pc)

    private fun quotations(speech: Speech): List<Quotation> {
        val at = speech.at
        if (at == null || speech.from == null) return emptyList()
        return speech.words
            .flatMap { text -> marks.findAll(text).map { foldedWords(it.value) } }
            .filter { it.size >= RUN }
            .map { Quotation(speech, at, it) }
    }

    /** A single mark inside a word is an apostrophe. */
    private val marks =
        Regex(
            """"[^"]+"|“[^”]+”|«[^»]+»|(?<![\p{L}\p{N}])‘.+?’(?![\p{L}\p{N}])|(?<![\p{L}\p{N}])'.+?'(?![\p{L}\p{N}])""",
        )
}

/** What [by] says between quotation marks. */
private class Quotation(
    val by: Speech,
    val at: Moment,
    val words: List<String>,
)

/** A line of the season in folded words. A page, a card or a notice has no [speech]: anybody can have seen it. */
private class Text(
    val speech: Speech?,
    val words: List<List<String>>,
) {
    val runs: Set<List<String>> by lazy { words.flatMapTo(mutableSetOf()) { it.windowed(RUN) } }
}

/** Finds the lines in which a run of words stands, and knows which words are worth a quotation. */
private class Library(
    input: SeasonInput,
    talk: Talk,
    quotations: List<Quotation>,
) {
    private val texts =
        talk.speeches.map { speech -> Text(speech, speech.words.map(::foldedWords)) } +
            input.tree.episodes
                .flatMap {
                    it.ast?.items.orEmpty()
                }.mapNotNull(::printed)
                .map { Text(null, listOf(foldedWords(it))) }
    private val counts = texts.flatMap { text -> text.words.flatten() }.groupingBy { it }.eachCount()
    private val limit = maxOf(RARE, counts.values.sum() / SHARE)
    private val names = input.source.cast.names()
    private val places: Map<List<String>, List<Text>> =
        quotations.flatMapTo(mutableSetOf()) { it.words.windowed(RUN) }.let { wanted ->
            texts
                .flatMap { text ->
                    text.runs.filter { it in wanted }.map { it to text }
                }.groupBy({ it.first }, { it.second })
        }

    fun find(run: List<String>): List<Text> = places[run].orEmpty()

    fun isRare(word: String): Boolean = word !in EverydayWords && word !in names && (counts[word] ?: NEVER) < limit

    private fun printed(item: Item): String? =
        when (item) {
            is Item.Pin -> "${item.title} · ${item.description}"
            is Item.LedgerLine -> item.text
            is Item.Notif -> item.text
            else -> null
        }

    private fun Cast.names(): Set<String> =
        (contacts.flatMap { it.aliases + it.name } + threads.flatMap { listOf(it.title, it.written) })
            .flatMapTo(mutableSetOf(), ::foldedWords)

    private companion object {
        const val NEVER = 0
        const val RARE = 5

        /** In a long season a word that comes once in so many is still rare. */
        const val SHARE = 4_000
    }
}

/** Follows one quotation back to the lines it can have been taken from. */
private class Trace(
    private val talk: Talk,
    private val library: Library,
    /** The conversations as the writer names them. */
    private val chats: Map<ThreadId, String>,
    private val quotation: Quotation,
) {
    private val words = quotation.words

    /** For each earlier line the words of the quotation that stand in it, by their positions. */
    private val found: Map<Text, Set<Int>> =
        buildMap<Text, MutableSet<Int>> {
            words.windowed(RUN).forEachIndexed { start, run ->
                for (text in library.find(run).filter(::isEarlier)) {
                    getOrPut(text) { sortedSetOf() }.addAll(start until start + RUN)
                }
            }
        }

    fun problem(): Problem? =
        found.entries
            .filter { rare(it.value) >= ENOUGH }
            .sortedByDescending { it.value.size }
            .firstNotNullOfOrNull { (text, part) -> problem(text, part) }

    private fun problem(
        text: Text,
        part: Set<Int>,
    ): Problem? {
        // Whoever had nearly all of it from another line can say the rest himself.
        val sources = found.filterValues { rare(part - it) < ENOUGH }.keys
        val lines = sources.mapNotNull { it.speech }
        val person = quotation.by.from
        val line = text.speech
        if (person == null || line == null || lines.size < sources.size) return null
        val verdict = Worlds(talk, lines, person, Judged(quotation.at)).verdict()
        if (verdict.reach == Reach.Yes || !verdict.met) return null
        return stolen(quotation.by.ref, person.value, line.ref, line.thread?.let(chats::get), verdict.reach)
    }

    private fun rare(part: Set<Int>): Int = part.map { words[it] }.toSet().count(library::isRare)

    private fun isEarlier(text: Text): Boolean {
        val at = text.speech?.at ?: return true
        val late = quotation.at.option != null && talk.step(quotation.at.op).question?.waits == true
        return at < quotation.at || (late && at.op in talk.chapter(quotation.at.op).ops && text.speech !== quotation.by)
    }

    private companion object {
        const val ENOUGH = 2
    }
}

private fun stolen(
    at: SourceRef,
    person: String,
    line: SourceRef,
    /** The conversation in which the words stood. Null when they were spoken face to face. */
    chat: String?,
    reach: Reach,
): Problem {
    if (reach == Reach.Unknown) {
        return notChecked(at, "Have the words of ${line.file}:${line.line} always reached '$person' by then?")
    }
    val how =
        when (reach) {
            is Reach.Unless -> reach.flags?.let { "not if $it" } ?: "not in every game"
            else -> "not by then"
        }
    val place = if (chat == null) "said face to face" else "in '$chat'"
    val message =
        "'$person' quotes ${line.file}:${line.line}, $place, but those words have reached '$person' $how. " +
            "Let somebody pass them on, or say in book/watch.toml how they came to him"
    return Problem(WatchCodes.QUOTE, Severity.ERROR, message, at)
}

private const val RUN = 4
