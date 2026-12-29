package studio.script.model.story

import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import studio.kernel.Outcome
import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.Severity

private const val ONCE = 1

/** A pack may be damaged or newer than this reader. Then its table is refused, never thrown. */
internal fun <T> readTable(
    name: String,
    type: KSerializer<T>,
    table: JsonObject?,
    empty: T,
): Outcome<T> =
    try {
        Outcome.Ok(if (table == null) empty else Json.decodeFromJsonElement(type, table))
    } catch (failure: SerializationException) {
        val text = "The table '$name' cannot be read: ${failure.message}"
        Outcome.Err(listOf(Problem(ProblemCode.BIND_INVALID, Severity.ERROR, text)))
    }

/** Every key that stands on more than one row. */
internal fun <T, K> List<T>.repeated(key: (T) -> K): Set<K> =
    groupingBy(key)
        .eachCount()
        .filterValues { it > ONCE }
        .keys
