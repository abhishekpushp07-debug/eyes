package studio.script.compiler.bind

import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.intOrNull
import studio.kernel.AssetId
import studio.kernel.Outcome
import studio.script.compiler.bind.ListsBinding as L

private val columnCall = Regex("""(log|doc)\s*\(\s*([^()\s]+)\s*\)""")
private val rowCall = Regex("""row\s*\(\s*([^(),\s]+)\s*,\s*([0-9]+)\s*\)""")

/** Called by the opt-in reader only for a lists form. No prompt or option text is interpreted. */
internal fun <T : Any> BindingBlock.listChoice(resolve: (L.Source) -> Map<Int, T>?): Outcome<L.Bound<T>> {
    fun fail(code: String) = Outcome.Err(listOf(invalid(ref, code)))
    if (this["present"] != "tool" || this["kind"] != "compare" || this["form"] != "lists") {
        return fail("BIND_LISTS_PRESENTATION")
    }
    val expressions = strings("columns")
    if (expressions.size !in 2..4) return fail("BIND_LISTS_COLUMNS")
    val columns = expressions.map { text ->
        val match = columnCall.matchEntire(text.trim()) ?: return fail("BIND_LISTS_SOURCE")
        val (kind, id) = match.destructured
        if (AssetId.of(id).getOrNull() == null) return fail("BIND_LISTS_SOURCE")
        L.Source(if (kind == "log") L.Kind.LOG else L.Kind.DOC, id)
    }
    val byId = columns.associateBy { it.id }
    if (byId.size != columns.size) return fail("BIND_LISTS_COLUMNS")
    val count = data["ties"]
    val ties = if (count == null) 1 else (count as? JsonPrimitive)?.takeUnless { it.isString }?.intOrNull
        ?: return fail("BIND_LISTS_TIES")
    val answers = children("option").map { option ->
        val targets = option.strings("targets")
        if (targets.isEmpty()) return@map null
        val call = targets.singleOrNull()?.trim() ?: return fail("BIND_LISTS_TARGET")
        if (call == "nothing()") return@map L.Nothing
        if (!call.startsWith("set(") || !call.endsWith(')')) return fail("BIND_LISTS_TARGET")
        val body = call.substring(4, call.lastIndex).trim()
        val members = mutableListOf<L.Row>()
        var cursor = 0
        while (true) {
            val match = rowCall.matchAt(body, cursor) ?: return fail("BIND_LISTS_TARGET")
            val (id, number) = match.destructured
            val source = byId[id] ?: return fail("BIND_LISTS_ROW")
            members.add(L.Row(source, number.toIntOrNull() ?: return fail("BIND_LISTS_ROW")))
            if (members.size > columns.size) return fail("BIND_LISTS_SAME_COLUMN")
            cursor = match.range.last + 1
            while (cursor < body.length && body[cursor].isWhitespace()) cursor++
            if (cursor == body.length) break
            if (body[cursor++] != ',') return fail("BIND_LISTS_TARGET")
            while (cursor < body.length && body[cursor].isWhitespace()) cursor++
        }
        L.Rows(members)
    }
    return when (val result = L.bind(columns, answers, ties, resolve)) {
        is L.Invalid -> fail(result.code)
        is L.Bound -> Outcome.Ok(result)
    }
}
