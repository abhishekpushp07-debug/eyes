package studio.script.compiler.bind.story

import kotlinx.serialization.KSerializer
import studio.kernel.PhoneId
import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.script.compiler.bind.invalid
import studio.script.compiler.check.SeasonInput
import studio.script.compiler.lower.Written
import studio.script.model.story.PhonesTable
import studio.script.model.story.PhotoTable
import studio.script.model.story.RowFault
import studio.script.model.story.StoryTable

/**
 * The engine takes a table whole or not at all. The writer gets every fault of it, each at the line of its row, so the
 * compiler reads the bare type and asks the table afterwards.
 */
internal fun Written<*>.problems(
    faults: List<RowFault>,
    code: ProblemCode,
): List<Problem> = faults.map { problem(it.table, it.row, it.text, code) }

/** Below zero, [row] is a value that stands alone at the top of the file. */
internal fun Written<*>.problem(
    table: String,
    row: Int,
    text: String,
    code: ProblemCode,
): Problem = if (row < FIRST) invalid(at(table), text, code) else invalid(at("$table[$row]"), "[[$table]] $text", code)

/** The same table for the compiler, which reads the [bare] type and lands in the same place of the pack. */
internal fun <T : Any> StoryTable<T>.rows(bare: KSerializer<T>): StoryTable<T> = StoryTable(name, bare, picture)

/** As the title gets it: with the conversations of each phone, and plain phones where only the script names them. */
internal val SeasonInput.phones: PhonesTable?
    get() = source.phones?.table(books.of(PhonesTable.TABLE)?.value)

/** A title without a table of phones is one phone, and its rows need not name it. */
internal fun PhonesTable?.fault(phone: PhoneId): String? {
    val known = this?.devices.orEmpty().map { it.id }
    val unnamed = phone == PhotoTable.ONLY_PHONE
    return when {
        phone in known || (known.isEmpty() && unnamed) -> null
        known.isEmpty() -> "phone = \"$phone\" is not needed, this title is one phone"
        unnamed -> "phone is missing, write one of ${known.joinToString()}"
        else -> "phone = \"$phone\" is unknown, write one of ${known.joinToString()}"
    }
}

private const val FIRST = 0
