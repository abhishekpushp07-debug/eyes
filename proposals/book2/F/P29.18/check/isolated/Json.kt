package kotlinx.serialization.json

// Test-only subset of the JSON tree used by the pinned reader.
sealed interface JsonElement
class JsonObject(items: Map<String, JsonElement>) : JsonElement, Map<String, JsonElement> by items
class JsonArray(items: List<JsonElement>) : JsonElement, List<JsonElement> by items
class JsonPrimitive(val content: String, val isString: Boolean) : JsonElement
val JsonPrimitive.floatOrNull get() = content.toFloatOrNull()
val JsonPrimitive.longOrNull get() = content.toLongOrNull()
