package studio.script.compiler.bind

import org.tomlj.Toml

/** Where a value stands in a TOML text, from its first character to behind its last. */
internal sealed interface TomlPlace {
    val from: Int
    val until: Int
}

internal class TomlValue(
    override val from: Int,
    override val until: Int,
) : TomlPlace

/** `[a, b]`. The comma behind an item, or null behind the last one. */
internal class TomlItems(
    override val from: Int,
    override val until: Int,
    val items: List<TomlPlace>,
    val commas: List<Int?>,
) : TomlPlace

/**
 * `{ a = 1 }`, or a block from its header on. Its newest cell, or its header while it has none, starts at [begin] and ends at
 * [last], which is null when no line of the file is its own.
 */
internal class TomlCells(
    override val from: Int,
    val inline: Boolean,
    var last: Int? = null,
) : TomlPlace {
    val cells = linkedMapOf<String, TomlPlace>()
    var begin = from
    var close = from

    /** Behind everything that belongs to it, the blocks inside it as well. */
    override val until: Int get() =
        if (inline) {
            close
        } else {
            maxOf(
                last ?: from,
                cells.values.maxOfOrNull { it.until } ?: from,
            )
        }

    fun child(name: String): TomlCells =
        when (val known = cells[name]) {
            is TomlCells -> known
            is TomlRows -> known.rows.last()
            else -> TomlCells(from, false).also { cells[name] = it }
        }
}

/** The blocks under one `[[name]]`. */
internal class TomlRows(
    val rows: MutableList<TomlCells> = mutableListOf(),
) : TomlPlace {
    override val from: Int get() = rows.first().from
    override val until: Int get() = rows.last().until
}

/** The places of all values of [text], which must be TOML without faults. */
internal class TomlPlan(
    private val text: String,
) {
    val root = TomlCells(START, false)

    /** Where each note begins. */
    val notes = mutableListOf<Int>()
    private var at = START

    init {
        var block = root
        while (more()) {
            if (text[at] == '[') block = header() else cell(block)
        }
    }

    /** Steps over blanks and notes. False at the end of the text. */
    private fun more(): Boolean {
        while (at < text.length) {
            if (text[at] == '#') {
                notes.add(at)
                while (at < text.length && text[at] != '\n') at++
            } else if (text[at].isWhitespace()) {
                at++
            } else {
                return true
            }
        }
        return false
    }

    private fun header(): TomlCells {
        val from = at
        val rows = text.startsWith("[[", at)
        val names = names(']')
        at += if (rows) PAIR else ONE
        val parent = names.dropLast(ONE).fold(root, TomlCells::child)
        val name = names.last()
        if (rows) {
            val block = TomlCells(from, false, at)
            (parent.cells.getOrPut(name, ::TomlRows) as TomlRows).rows.add(block)
            return block
        }
        // A block inside this one may have come first, `[a.b]` before `[a]`.
        val earlier = parent.cells[name] as? TomlCells
        val block = TomlCells(from, false, at)
        earlier?.let { block.cells.putAll(it.cells) }
        parent.cells[name] = block
        return block
    }

    private fun cell(block: TomlCells) {
        block.begin = at
        val names = names('=')
        at++
        while (text[at] == ' ' || text[at] == '\t') at++
        val value = value()
        val owner = names.dropLast(ONE).fold(block, TomlCells::child)
        owner.cells[names.last()] = value
        block.last = value.until
    }

    /** The dotted name before [end], which stays unread. */
    private fun names(end: Char): List<String> {
        val from = at
        while (text[at] == '[') at++
        val start = at
        while (text[at] != end) if (text[at] in QUOTES) quoted() else at++
        val raw = text.substring(maxOf(from, start), at).trim()
        return if (raw.any { it !in 'a'..'z' }) Toml.parseDottedKey(raw) else listOf(raw)
    }

    private fun value(): TomlPlace {
        val from = at
        return when (text[at]) {
            '[' -> {
                items(from)
            }

            '{' -> {
                val table = TomlCells(from, true)
                list('}') { cell(table) }
                table.close = at
                table
            }

            else -> {
                TomlValue(from, plain())
            }
        }
    }

    private fun items(from: Int): TomlItems {
        val items = mutableListOf<TomlPlace>()
        val commas = list(']') { items.add(value()) }
        return TomlItems(from, at, items, List(items.size, commas::getOrNull))
    }

    private fun list(
        end: Char,
        read: () -> Unit,
    ): List<Int> {
        val commas = mutableListOf<Int>()
        at++
        while (more() && text[at] != end) {
            if (text[at] == ',') commas.add(at++) else read()
        }
        at++
        return commas
    }

    private fun plain(): Int {
        if (text[at] in QUOTES) {
            quoted()
            return at
        }
        while (at < text.length && text[at] !in STOPS) at++
        var end = at
        while (text[end.dec()].isWhitespace()) end--
        return end
    }

    private fun quoted() {
        val one = text[at].toString()
        val long = one.repeat(LONG)
        val quote = if (text.startsWith(long, at)) long else one
        at += quote.length
        while (!text.startsWith(quote, at)) at += if (one == "\"" && text[at] == '\\') PAIR else ONE
        at += quote.length
        // A long text may end in one or two quotes of its own.
        if (quote == long) while (at < text.length && text.startsWith(one, at)) at++
    }

    private companion object {
        const val START = 0
        const val ONE = 1
        const val PAIR = 2
        const val LONG = 3
        const val QUOTES = "\"'"
        const val STOPS = ",]}#\n"
    }
}
