package studio.script.compiler.bind

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import studio.kernel.Outcome
import studio.kernel.SourceRef
import studio.script.compiler.read.TomlSource

/**
 * These cells go into that row. A row is named as the problems name it, `choice[2].option[0]`; the number behind the last one
 * makes a new row, and the empty name is the top of the file. Cells and rows that are not named stay as they are.
 */
internal data class BindingEdit(
    val row: String,
    val cells: Map<String, JsonElement>,
)

/** Writes into a binding file as a person would, and leaves every other byte alone. */
internal object BindingWriter {
    private const val FILE = "bind.toml"
    private val NUMBER = Regex("""\[(\d+)]""")
    private val NAME = Regex("""[^.\[\]]+""")

    /** Refused with words when the row does not exist, or when a note or a line of the writer would have to go. */
    fun put(
        text: String,
        edit: BindingEdit,
    ): Outcome<String> =
        TomlSource.parse(FILE, text).flatMap { source ->
            val wanted = source.data.with(if (edit.row.isEmpty()) "" else DOT + edit.row, edit.cells)
            val pen = BindingPen(text)
            val written = if (wanted == null) text else pen.write(source.data, wanted)
            val fault =
                when {
                    wanted == null -> "There is no row '${edit.row}' to write into"
                    pen.fault != null -> pen.fault
                    TomlSource.parse(FILE, written).getOrNull()?.data != wanted -> "This has no place in '${edit.row}'"
                    else -> null
                }
            if (fault == null) return@flatMap Outcome.Ok(written)
            Outcome.Err(listOf(invalid(SourceRef(FILE, source.line(edit.row)), "$fault. Write it by hand")))
        }

    /** What the file has to say afterwards. [way] leads from here to the row, `[2].option[0]`. Null when it leads nowhere. */
    private fun JsonElement?.with(
        way: String,
        cells: Map<String, JsonElement>,
    ): JsonElement? =
        when {
            way.isEmpty() -> table()?.let { JsonObject(it + cells) }
            way.startsWith(DOT) -> named(way.substring(ONE), cells)
            else -> numbered(way, cells)
        }

    private fun JsonElement?.table() = (this ?: JsonObject(emptyMap())) as? JsonObject

    /** A name that stands in the file counts whole, with the dots and brackets in it, unless the way fits another one too. */
    private fun JsonElement?.named(
        way: String,
        cells: Map<String, JsonElement>,
    ): JsonElement? {
        val table = table() ?: return null
        val known = table.keys.filter { way.startsWith(it) && (way.length == it.length || way[it.length] in ".[") }
        val name = (if (known.isEmpty()) NAME.matchAt(way, START)?.value else known.singleOrNull()) ?: return null
        return table[name].with(way.substring(name.length), cells)?.let { JsonObject(table + (name to it)) }
    }

    private fun JsonElement?.numbered(
        way: String,
        cells: Map<String, JsonElement>,
    ): JsonElement? {
        val number = NUMBER.matchAt(way, START) ?: return null
        val rows = (this ?: JsonArray(emptyList())) as? JsonArray ?: return null
        val index = number.groupValues[ONE].toIntOrNull()?.takeIf { it <= rows.size } ?: return null
        val row = rows.getOrNull(index).with(way.substring(number.value.length), cells) ?: return null
        return JsonArray(rows.take(index) + row + rows.drop(index.inc()))
    }

    private const val START = 0
    private const val ONE = 1
    private const val DOT = '.'
}
