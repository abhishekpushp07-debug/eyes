package studio.ui.phone

import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonPrimitive
import studio.script.model.scene.PlaceRef
import studio.testkit.Fixtures

/** The fixture room with the names from its binding, as the compiler joins them. */
internal object StoreRoom {
    private const val HOME = "titles/_fixtures/p68"
    private val named = Regex("""id = "([\w-]+)", label = "([^"]+)"""")
    private val names =
        named.findAll(Fixtures.read("$HOME/seasons/s1/e1.bind.toml")).associate {
            it.destructured.let { (id, name) ->
                id to
                    name
            }
        }

    @OptIn(ExperimentalSerializationApi::class)
    private val reader =
        Json {
            explicitNulls = false
            ignoreUnknownKeys = true
        }

    val place: PlaceRef =
        reader.decodeFromJsonElement(
            PlaceRef.serializer(),
            named(reader.parseToJsonElement(Fixtures.read("$HOME/assets/place/storeroom.json"))),
        )

    private fun named(part: JsonElement): JsonElement =
        when (part) {
            is JsonArray -> JsonArray(part.map(::named))
            is JsonObject -> JsonObject(part.mapValues { (_, value) -> named(value) } + label(part))
            else -> part
        }

    private fun label(part: JsonObject): Map<String, JsonElement> {
        val id = part["id"]?.jsonPrimitive?.content ?: return emptyMap()
        return mapOf("label" to JsonPrimitive(names[id] ?: id))
    }
}
