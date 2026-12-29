package studio.script.compiler.bind

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject

private const val TOP = 0
private const val ONE = 1
private const val NOTED = "A note stands inside these words"

private class Cut(
    val from: Int,
    val until: Int,
    val new: String,
)

/** How the rows beside a new one are typed: their indent, and whether a blank line stands above them. */
private class Look(
    private val head: String,
    private val body: String,
    private val airy: Boolean,
) {
    fun block(
        name: String,
        title: String,
        cells: JsonObject,
    ): List<String> {
        val lines = cells.filterValues { it.rows().isEmpty() }.map { (key, value) -> body + value.cell(key) }
        val inner =
            cells.flatMap { (key, value) ->
                val child = name.key(key.bare())
                value.rows().flatMap { Look(head, body, false).block(child, "[[$child]]", it) }
            }
        return listOfNotNull("".takeIf { airy }, head + title) + lines + inner
    }
}

/** The rows a person would type as blocks of their own. Empty when it is anything else. */
private fun JsonElement.rows(): List<JsonObject> =
    (this as? JsonArray).orEmpty().map { it as? JsonObject ?: return emptyList() }

/** Changes [text] just where two readings of it differ. Notes, order, blanks, quotes and line ends stay as the writer has them. */
internal class BindingPen(
    private val text: String,
) {
    private val plan = TomlPlan(text)
    private val cuts = mutableListOf<Cut>()
    private val lines = TomlLines(text)

    /** Why this cannot be written without harm. */
    var fault: String? = null
        private set

    fun write(
        was: JsonObject,
        now: JsonElement,
    ): String {
        change(plan.root, was, now, "")
        var at = TOP
        return buildString {
            for (cut in cuts.sortedBy(Cut::from)) {
                append(text, at, cut.from).append(cut.new)
                at = cut.until
            }
            append(text, at, text.length)
        }
    }

    private fun change(
        place: TomlPlace,
        was: JsonElement?,
        now: JsonElement,
        name: String,
    ) {
        if (was == now) return
        if (!fits(place, now)) return replace(place, now, name)
        when (place) {
            is TomlCells -> cells(place, was as JsonObject, now as JsonObject, name)
            is TomlRows -> rows(place, was as JsonArray, now as JsonArray, name)
            is TomlItems -> items(place, was as JsonArray, now as JsonArray)
            is TomlValue -> Unit
        }
    }

    /** Whether everything that stands at [place] has its counterpart in [now]. */
    private fun fits(
        place: TomlPlace,
        now: JsonElement,
    ): Boolean =
        when (place) {
            is TomlCells -> now is JsonObject && now.keys.containsAll(place.cells.keys)
            is TomlRows -> now.rows().size >= place.rows.size
            is TomlItems -> now is JsonArray
            is TomlValue -> false
        }

    private fun replace(
        place: TomlPlace,
        now: JsonElement,
        name: String,
    ) {
        if (place is TomlRows || (place is TomlCells && !place.inline)) {
            fault = "The pen takes nothing out of '$name'"
        } else {
            cut(place.from, place.until, now.toml(text.substring(place.from, place.until)))
        }
    }

    private fun cells(
        place: TomlCells,
        was: JsonObject,
        now: JsonObject,
        name: String,
    ) {
        for ((key, old) in place.cells) change(old, was[key], now.getValue(key), name.key(key.bare()))
        val new = now.filterKeys { it !in place.cells }
        if (place.inline) return inline(place, new)
        val nested = place === plan.root || place.cells.values.any { it is TomlCells && !it.inline }
        val typed = new.filterValues { it.rows().isEmpty() && (it !is JsonObject || !nested) }
        // A new line of a row comes before the new blocks behind it.
        typed(place, typed, name)
        blocks(place, new - typed.keys, name)
    }

    private fun typed(
        place: TomlCells,
        new: Map<String, JsonElement>,
        name: String,
    ) {
        if (new.isEmpty()) return
        val last = place.last
        if (last == null && place !== plan.root) fault = "'$name' has no line of its own"
        val indent = if (last == null) "" else lines.indent(place.begin)
        val typed = new.map { (key, value) -> indent + value.cell(key) }
        if (last == null) insert(lines.top(), listOf("") + typed) else insert(lines.behind(last), typed)
    }

    private fun blocks(
        place: TomlCells,
        new: Map<String, JsonElement>,
        name: String,
    ) {
        val root = place === plan.root
        val at = if (root && place.cells.isEmpty()) lines.top() else lines.behind(place.until)
        val indent = if (root) "" else lines.indent(place.from)
        val look = Look(indent, indent, root)
        for ((key, value) in new) {
            val title = name.key(key.bare())
            val single = if (value is JsonObject) look.block(title, "[$title]", value) else emptyList()
            insert(at, single + value.rows().flatMap { look.block(title, "[[$title]]", it) })
        }
    }

    private fun inline(
        place: TomlCells,
        new: Map<String, JsonElement>,
    ) {
        if (new.isEmpty()) return
        val first = place.cells.values.firstOrNull()
        val equals = if (first != null && text[first.from.dec()] == '=') "=" else " = "
        val words = new.entries.joinToString { (key, value) -> value.cell(key, equals) }
        val at = place.last ?: place.from.inc()
        cut(at, at, if (first == null) " $words " else ", $words")
    }

    private fun rows(
        place: TomlRows,
        was: JsonArray,
        now: JsonArray,
        name: String,
    ) {
        place.rows.forEachIndexed { index, row -> change(row, was[index], now[index], name) }
        val new = now.rows().drop(place.rows.size)
        if (new.isEmpty()) return
        val like = place.rows.last()
        val look = Look(lines.indent(like.from), lines.indent(like.begin), lines.airy(like.from))
        insert(lines.behind(place.until), new.flatMap { look.block(name, "[[$name]]", it) })
    }

    private fun items(
        place: TomlItems,
        was: JsonArray,
        now: JsonArray,
    ) {
        val head = was.zip(now).takeWhile { (old, new) -> old == new }.size
        val rest = was.drop(head).asReversed().zip(now.drop(head).asReversed())
        val tail = rest.takeWhile { (old, new) -> old == new }.size
        val both = minOf(was.size, now.size) - tail
        // An item that changes its place would leave its note with another one.
        val moved = was.subList(head, was.size - tail).any { it in now.subList(head, now.size - tail) }
        if (moved && plan.notes.any { it in place.from until place.until }) fault = NOTED
        for (index in head until both) change(place.items[index], was[index], now[index], "")
        val next = maxOf(head, both)
        if (now.size > was.size) grow(place, next, now.subList(next, now.size - tail))
        if (now.size < was.size) shrink(place, next, was.size - tail)
    }

    private fun grow(
        place: TomlItems,
        index: Int,
        new: List<JsonElement>,
    ) {
        val before = place.items.getOrNull(index.dec())
        val like = (before ?: place.items.firstOrNull())?.let { text.substring(it.from, it.until) }.orEmpty()
        val words = new.map { it.toml(like) }
        if (before == null) {
            val at = place.items.firstOrNull()?.from ?: return first(place, words)
            return cut(at, at, words.joinToString() + ", ")
        }
        val comma = place.commas[index.dec()]
        val done = comma?.inc() ?: before.until
        if (!lines.alone(before.from, done)) return cut(before.until, before.until, words.joinToString("") { ", $it" })
        if (comma == null) cut(done, done, ",")
        val typed = words.joinToString(",") { lines.feed(done) + lines.indent(before.from) + it }
        cut(lines.end(done), lines.end(done), if (comma == null) typed else "$typed,")
    }

    /** The first items of a list. One that stands open takes them on lines of their own, below the note beside its bracket. */
    private fun first(
        place: TomlItems,
        words: List<String>,
    ) {
        val at = place.from.inc()
        val end = lines.end(at)
        if (end >= place.until) return cut(at, at, words.joinToString())
        val start = lines.feed(at) + lines.indent(at) + "  "
        cut(end, end, words.joinToString("") { "$start$it," })
    }

    private fun shrink(
        place: TomlItems,
        from: Int,
        until: Int,
    ) {
        val first = place.items[from]
        val last = place.items[until.dec()]
        val done = place.commas[until.dec()]?.inc() ?: last.until
        val before = place.items.getOrNull(from.dec())
        when {
            lines.alone(first.from, done) -> cut(lines.start(first.from), text.indexOf('\n', done).inc(), "")
            before != null -> cut(before.until, last.until, "")
            else -> cut(first.from, place.items.getOrNull(until)?.from ?: done, "")
        }
    }

    private fun insert(
        at: Int,
        new: List<String>,
    ) {
        val feed = lines.feed(at)
        val first = new.dropWhile(String::isEmpty).joinToString("") { it + feed } + if (text.isEmpty()) "" else feed
        cut(at, at, if (at == TOP) first else new.joinToString("") { feed + it })
    }

    private fun cut(
        from: Int,
        until: Int,
        new: String,
    ) {
        if (plan.notes.any { it in from until until }) fault = NOTED
        cuts.add(Cut(from, until, new))
    }
}
