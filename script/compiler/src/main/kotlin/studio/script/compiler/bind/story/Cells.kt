package studio.script.compiler.bind.story

import studio.kernel.AssetId
import studio.kernel.Outcome
import studio.kernel.PhoneId
import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.SourceRef
import studio.kernel.StoryClock
import studio.kernel.StoryDate
import studio.kernel.StoryInstant
import studio.script.compiler.bind.BindingBlock
import studio.script.compiler.bind.invalid
import studio.script.compiler.lower.LoweredEpisode
import studio.script.model.story.PhonesTable
import studio.script.model.story.PhotoTable
import studio.script.model.story.RowFault

/** The cells of one row. What cannot be read is said with its key and with a value that could be. */
internal class Cells(
    private val table: String,
    private val code: ProblemCode,
    val block: BindingBlock,
    private val problems: MutableList<Problem>,
) {
    operator fun get(key: String): String? = block[key]

    fun refuse(text: String): Nothing? {
        problems.add(fault(table, text, code, block.ref))
        return null
    }

    fun need(key: String): String? = block[key] ?: refuse("$key is missing")

    fun asset(key: String): AssetId? {
        val raw = need(key) ?: return null
        val id = AssetId.of(raw).getOrNull()
        return id ?: refuse("$key = \"$raw\" is no file id, write small letters, digits and hyphens")
    }

    fun moment(key: String): StoryInstant? {
        val raw = block[key] ?: return null
        val date = StoryDate.parse(raw.substringBeforeLast(' ').removeSuffix(" ·")).getOrNull()
        val clock = StoryClock.parse(raw.substringAfterLast(' ')).getOrNull()
        if (date != null && clock != null) return StoryInstant(date, clock)
        return refuse("$key = \"$raw\" is no moment, write a day and a clock like \"9 May 2031 14:05\"")
    }

    fun whole(key: String): Int? {
        val raw = block[key] ?: return null
        return raw.toIntOrNull() ?: refuse("$key = \"$raw\" is no whole number")
    }

    fun flag(key: String): Boolean? {
        val raw = block[key] ?: return null
        return raw.toBooleanStrictOrNull() ?: refuse("$key = \"$raw\" must be true or false")
    }

    fun <T> word(
        key: String,
        words: Map<String, T>,
    ): T? {
        val raw = block[key] ?: return null
        return words[raw] ?: refuse("$key = \"$raw\" is unknown, write one of ${words.keys.joinToString()}")
    }

    /** A title without a phones table is one phone, and its rows need not name it. */
    fun phone(phones: PhonesTable?): PhoneId? {
        val raw = block["phone"]
        val known = phones?.devices?.associate { it.id.value to it.id }
        return when {
            known != null && raw == null -> refuse("phone is missing, write one of ${known.keys.joinToString()}")
            known != null -> word("phone", known)
            raw == null -> PhotoTable.ONLY_PHONE
            else -> refuse("phone = \"$raw\" is not needed, this title is one phone")
        }
    }
}

internal fun fault(
    table: String,
    text: String,
    code: ProblemCode,
    ref: SourceRef,
): Problem = invalid(ref, "[[$table]] $text", code)

/** Each fault of a table at the line of its row. */
internal fun List<RowFault>.at(
    rows: Map<String, List<BindingBlock>>,
    code: ProblemCode,
): List<Problem> {
    val home =
        rows.values
            .flatten()
            .first()
            .ref
    return map { fault(it.table, it.text, code, rows[it.table]?.getOrNull(it.row)?.ref ?: home) }
}

internal fun <T : Any> List<Problem>.orElse(value: () -> T): Outcome<T> =
    if (isEmpty()) Outcome.Ok(value()) else Outcome.Err(this)

/** The operation that shows a line of the script. Null for a line that no player ever sees arrive. */
internal fun LoweredEpisode.operation(line: SourceRef): Int? =
    sources.refs.lastIndexOf(line).takeIf(sources.refs.indices::contains)
