package studio.script.compiler.bind

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import studio.kernel.Outcome
import studio.kernel.StoryClock
import studio.kernel.StoryInstant
import studio.script.compiler.bind.ClockLanesBinding as C

internal data class ClockChoice(val lanes: List<C.Lane>, val options: List<List<C.Target>>) {
    val deduction: Boolean get() = options.all { it.isEmpty() }
}

/** Null success delegates a scalar artifact to the existing clock binder. */
internal fun BindingBlock.clockChoice(resolve: (C.Source) -> List<C.Mark>?): Outcome<ClockChoice?> {
    val sources = data["artifact"] as? JsonArray ?: return Outcome.Ok(null)
    fun fail(code: String) = Outcome.Err(listOf(invalid(ref, code)))
    if (sources.size > 4) return fail("BIND_CLOCK_TOO_MANY_LANES")
    val requests = sources.map { request(it) ?: return fail("BIND_CLOCK_SOURCE") }
    val axis = C.bind(requests, emptyList(), this["span"] == "days", resolve)
    if (axis is C.Invalid) return fail(axis.code)
    val lanes = (axis as C.Bound).lanes
    val dots = lanes.flatMap { it.marks }.filter { it.from == it.to }.map { it.from }.distinct().groupBy { it.clock }
    val rows = lanes.flatMap { lane ->
        lane.marks.mapNotNull { mark -> mark.row?.let { C.Row(lane.request.source, it) } }
    }.distinct().groupBy { it.source.id to it.number }

    fun dot(raw: String): StoryInstant? = dots[StoryClock.parse(raw.trim()).getOrNull()]?.singleOrNull()

    val options = children("option").map { option ->
        option.strings("targets").map { raw ->
            val call = raw.trim()
            if (!call.endsWith(')')) return fail("BIND_CLOCK_TARGET")
            val args = call.dropLast(1).substringAfter('(', "").split(',').map { it.trim() }
            when (call.substringBefore('(').trim()) {
                "time" -> {
                    if (args.size !in 1..2) return fail("BIND_CLOCK_TARGET")
                    val from = dot(args.first()) ?: return fail("BIND_TIME_NOT_ON_AXIS")
                    val to = dot(args.last()) ?: return fail("BIND_TIME_NOT_ON_AXIS")
                    if (from > to) return fail("BIND_CLOCK_RANGE")
                    C.Time(from, to)
                }
                "row" -> {
                    if (args.size != 2) return fail("BIND_CLOCK_TARGET")
                    val number = args.last().toIntOrNull() ?: return fail("BIND_ROW_NOT_ON_AXIS")
                    rows[args.first() to number]?.singleOrNull() ?: return fail("BIND_ROW_NOT_ON_AXIS")
                }
                else -> return fail("BIND_CLOCK_TARGET")
            }
        }
    }
    return Outcome.Ok(ClockChoice(lanes, options))
}

private fun JsonElement?.text() = (this as? JsonPrimitive)?.takeIf { it.isString }?.content

private fun request(value: JsonElement): C.Request? {
    val table = value as? JsonObject
    val label = if (table != null && "label" in table) table["label"].text() ?: return null else null
    if (table != null && table.keys.any { it != "source" && it != "label" }) return null
    val raw = (if (table == null) value else table["source"]).text()?.trim() ?: return null
    if (!raw.endsWith(')')) return null
    val arg = raw.dropLast(1).substringAfter('(', "").trim()
    val source = when (val kind = raw.substringBefore('(').trim()) {
        "log", "doc", "pin" -> {
            if (arg.any { it.isWhitespace() || it in "(),\"" }) return null
            C.Source(C.Kind.valueOf(kind.uppercase()), arg)
        }
        "message" -> C.Source(C.Kind.MESSAGE, raw)
        "photo" -> {
            val stamp = when (arg.substringAfterLast(',', "").trim()) {
                "\"sent\"" -> C.Kind.PHOTO_SENT
                "\"taken\"" -> C.Kind.PHOTO_TAKEN
                else -> return null
            }
            val message = arg.substringBeforeLast(',').trim()
            if (!message.startsWith("message(") || !message.endsWith(')')) return null
            C.Source(stamp, message)
        }
        else -> return null
    }
    return C.Request(source, label)
}
