package studio.script.compiler.bind

import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import studio.kernel.StoryClock
import studio.script.model.ir.RealtimeSpan

/** A minute of the story's day, or the table that opens a stretch. Every other value is read as before. */
internal fun clockValue(
    key: String,
    raw: JsonElement,
    other: (JsonElement) -> Boolean,
): Boolean =
    when {
        key == RealtimeSpan.FIELD -> raw is JsonObject && raw.isStretch()
        key == "deadline" && raw is JsonPrimitive && raw.isString -> StoryClock.parse(raw.content).getOrNull() != null
        else -> other(raw)
    }

private fun JsonObject.isStretch(): Boolean {
    val span = RealtimeSpan.read(this, FIRST)
    return span != null && RealtimeSpan.CAP in this == (span.capMs != null) && keys.all { it in stretchKeys }
}

private val stretchKeys = setOf(RealtimeSpan.UNTIL, RealtimeSpan.CAP)
private const val FIRST = 0
