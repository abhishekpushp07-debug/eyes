package kotlinx.serialization.json

sealed interface JsonElement
class JsonObject(private val data: Map<String, JsonElement>) : JsonElement, Map<String, JsonElement> by data
class JsonArray(private val data: List<JsonElement>) : JsonElement, List<JsonElement> by data
data class JsonPrimitive(val content: String, val isString: Boolean = true) : JsonElement
val JsonPrimitive.intOrNull get() = content.toIntOrNull()
val JsonPrimitive.longOrNull get() = content.toLongOrNull()
val JsonPrimitive.doubleOrNull get() = content.toDoubleOrNull()
val JsonPrimitive.booleanOrNull get() = content.toBooleanStrictOrNull()
