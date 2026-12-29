package kotlinx.serialization.json

// Standalone numeric fields only. Wire parsing is outside this check.
internal data class JsonPrimitive(val number: Int?)
internal val JsonPrimitive.intOrNull: Int? get() = number
