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
    private val STEP = Regex("""[^.\[\]]+|\[\d+]""")

    /** Refused with words when the row does not exist, or when a note or a line of the writer would have to go. */
    fun put(
        text: String,
        edit: BindingEdit,
    ): Outcome<String> =
        TomlSource.parse(FILE, text).flatMap { source ->
            val steps = STEP.findAll(edit.row).map { it.value }.toList()
            val wanted = source.data.with(steps, edit.cells)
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

    /** What the file has to say afterwards. Null when nothing leads to the row. */
    private fun JsonElement?.with(
        steps: List<String>,
        cells: Map<String, JsonElement>,
    ): JsonElement? {
        val step = steps.firstOrNull()
        val rest = steps.drop(ONE)
        if (step?.startsWith('[') == true) {
            val rows = (this ?: JsonArray(emptyList())) as? JsonArray ?: return null
            val index = step.trim('[', ']').toIntOrNull()?.takeIf { it <= rows.size } ?: return null
            return rows.getOrNull(index).with(rest, cells)?.let {
                JsonArray(rows.take(index) + it + rows.drop(index.inc()))
            }
        }
        val table = (this ?: JsonObject(emptyMap())) as? JsonObject ?: return null
        if (step == null) return JsonObject(table + cells)
        return table[step].with(rest, cells)?.let { JsonObject(table + (step to it)) }
    }

    private const val ONE = 1
}
