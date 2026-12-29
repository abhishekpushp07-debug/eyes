package studio.script.compiler.bind

import kotlinx.serialization.json.JsonElement
import studio.kernel.Outcome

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
    fun put(
        text: String,
        edit: BindingEdit,
    ): Outcome<String> = TODO("P51.19 $text $edit")
}
