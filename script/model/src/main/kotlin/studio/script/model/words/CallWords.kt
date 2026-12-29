package studio.script.model.words

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import studio.kernel.Lexicon
import studio.script.model.ir.FileContent

/** One call of an operator's list, in the words of the reader. The paper and the line of the night say it alike. */
public object CallWords {
    /** What the list prints where a call has no length or no tower. */
    public const val BLANK: String = "–"

    private const val FORM = "form"
    private const val CALLS = "calls"
    private val ways = mapOf("out" to P67Words.CALL_OUT, "in" to P67Words.CALL_IN, "missed" to P67Words.CALL_MISSED)

    /** Whether a register calls itself a list of calls. */
    public fun lists(register: JsonObject?): Boolean = (register?.get(FORM) as? JsonPrimitive)?.content == CALLS

    /** How the call went. The file has it in a word of ours. */
    public fun way(
        written: String,
        words: Lexicon,
    ): String = ways[written]?.let { words.text(it) } ?: written

    /** What row [number] of a list of calls prints behind its time. Null for every other register. */
    public fun printed(
        register: JsonObject?,
        number: Int,
    ): List<String>? {
        if (!lists(register)) return null
        val row =
            FileContent.Log.Table
                .read(register)
                ?.rows
                ?.getOrNull(number.dec()) ?: return null
        return listOf(row.text) + row.cells.filter { it != BLANK }
    }

    public fun line(
        printed: List<String>,
        words: Lexicon,
    ): String = (listOf(way(printed.first(), words)) + printed.drop(WAY)).joinToString(" · ")

    private const val WAY = 1
}
