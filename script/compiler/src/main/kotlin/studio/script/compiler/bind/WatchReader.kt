package studio.script.compiler.bind

import studio.kernel.ContactId
import studio.kernel.FlagExpr
import studio.kernel.Outcome
import studio.kernel.ProblemCode
import studio.kernel.SourceRef
import studio.kernel.ThreadId
import studio.script.compiler.check.WatchCodes
import studio.script.compiler.read.TomlSource
import studio.script.compiler.resolve.SeasonTree
import studio.script.compiler.resolve.SpeakerResolver
import studio.script.model.Cast
import studio.script.model.ContactKind
import studio.script.model.ThreadDef
import studio.script.model.ThreadKind
import studio.script.model.story.WatchRule
import studio.script.model.story.WatchWay

/** One row as the writer wrote it. [rule] has no ops yet: it stands in every episode between [from] and [until]. */
@Suppress("LongParameterList") // One row of the file, word by word.
internal data class WatchRow(
    val rule: WatchRule,
    val from: SeasonPoint,
    val until: SeasonPoint?,
    /** The line by which the player can find out when the phone itself shows nothing. */
    val told: SeasonPoint?,
    /** What the page of devices shows: name, then place. */
    val label: Map<String, String>,
    val ref: SourceRef,
)

/** Reads `book/watch.toml` in one pass. It knows people, conversations and lines, but no ops. */
internal class WatchReader(
    source: TomlSource,
    private val cast: Cast,
    private val season: SeasonTree,
) {
    private val book = BookRows(source, FILE, setOf(WATCH, DEVICE))
    private val player = cast.contacts.single { it.kind == ContactKind.ME }.id
    private val threads = (season.resolved.threads.threads.values + cast.threads).associateBy { it.id }

    fun read(): Outcome<List<WatchRow>> {
        val rows = book.rows(WATCH, WORDS) { watch() } + book.rows(DEVICE, OWN_WORDS) { device() }
        val ids = mutableSetOf<String>()
        for (row in rows.filterNot { ids.add(it.rule.id) }) {
            book.problems.add(invalid(row.ref, "Two rows are called '${row.rule.id}'", ProblemCode.BIND_DUPLICATE_KEY))
        }
        return if (book.problems.isEmpty()) Outcome.Ok(rows) else Outcome.Err(book.problems.toList())
    }

    private fun BookRow.watch(): WatchRow {
        val reader = person("reader")
        val through = person("through")
        if (reader == through) fault("reader", "Nobody reads along through himself", WATCH_CODE)
        val word = need("way")
        val way =
            WatchWay.entries.find { it.spelling == word }
                ?: fault("way", "Expected " + WatchWay.entries.joinToString(" or ") { it.spelling })
        // The page of devices would have a row without words, and the player could not find what is open.
        if (through == player && way != WatchWay.IN_HAND) need("name")
        val threads = conversations(reader, through)
        val rule = WatchRule(name(), reader, through, threads, way, given = condition(), past = yes("past"))
        return row(rule, place("from"))
    }

    /** The player's own second device reads nothing that he does not. It stands on the page so that a row is no verdict. */
    private fun BookRow.device(): WatchRow {
        need("name")
        val rule = WatchRule(name(), player, player, emptySet(), WatchWay.LINKED, given = condition())
        return row(rule, if ("from" in this) place("from") else SeasonPoint(season.episodes.minOf { it.number }))
    }

    private fun BookRow.row(
        rule: WatchRule,
        from: SeasonPoint,
    ): WatchRow {
        val until = if ("until" in this) place("until") else null
        if (until != null && until <= from) fault("until", "The window shuts before it opens", WATCH_CODE)
        val told = if ("told" in this) place("told") else null
        val label = listOf("name", "place").filter { it in this }.associateWith(::need)
        return WatchRow(rule, from, until, told, label, ref)
    }

    private fun BookRow.name(): String =
        need("id").also { if (!NAME.matches(it)) fault("id", "Use small letters, digits and hyphens") }

    private fun BookRow.place(key: String): SeasonPoint = take(season.point(need(key), ref(key), WATCH_CODE))

    private fun BookRow.person(key: String): ContactId {
        val id = need(key)
        return cast.contacts.find { it.id.value == id }?.id ?: fault(key, "Nobody in the cast is '$id'", WATCH_CODE)
    }

    private fun BookRow.condition(): FlagExpr? {
        if ("given" !in this) return null
        val expr = FlagExpr.parse(need("given")).getOrNull() ?: fault("given", "Write a condition like CUT or -CUT")
        val strange = expr.flags - season.flags.flags.keys
        if (strange.isNotEmpty()) fault("given", "No answer sets ${strange.first()}", WATCH_CODE)
        return expr
    }

    private fun BookRow.conversations(
        reader: ContactId,
        through: ContactId,
    ): Set<ThreadId> =
        list("over").flatMapTo(mutableSetOf()) { word ->
            val some = threads.values.filter { word == EVERY || word == "app:${it.host}" || word == it.id.value }
            if (some.isEmpty()) fault("over", "There is no conversation '$word'", WATCH_CODE)
            val open = some.filter { it.kind != ThreadKind.APP && it.opensTo(reader, through) }
            if (open.isEmpty()) {
                fault("over", "'$word' holds nothing that $reader can only read through $through", WATCH_CODE)
            }
            open.map { it.id }
        }

    /** People come and go in a group, so there the roster of the first day settles nothing. */
    private fun ThreadDef.opensTo(
        reader: ContactId,
        through: ContactId,
    ): Boolean =
        kind !in SpeakerResolver.directThreads || members.isEmpty() || (through in members && reader !in members)

    internal companion object {
        const val FILE = "book/watch.toml"
        private const val WATCH = "watch"
        private const val DEVICE = "device"
        private const val EVERY = "all"
        private val OWN_WORDS = setOf("id", "name", "place", "from", "until", "given")
        private val WORDS = OWN_WORDS + setOf("reader", "through", "way", "over", "past", "told")
        private val NAME = Regex("[a-z0-9]+(?:-[a-z0-9]+)*")
        private val WATCH_CODE = WatchCodes.ROW
        private val WatchWay.spelling get() = name.lowercase().replace('_', '-')
    }
}
