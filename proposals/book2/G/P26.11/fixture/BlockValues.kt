package studio.script.compiler.bind

// Only the JSON operations exercised by the reference BindingBlock.
sealed interface JsonElement
class JsonPrimitive(val content: String) : JsonElement
class JsonObject(values: Map<String, JsonElement>) : JsonElement, Map<String, JsonElement> by values
class JsonArray(elements: List<JsonElement>) : JsonElement, List<JsonElement> by elements
