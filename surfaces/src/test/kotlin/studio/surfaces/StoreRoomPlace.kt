package studio.surfaces

import android.graphics.BitmapFactory
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonPrimitive
import studio.script.model.scene.PlaceRef
import studio.surfaces.place.scene
import studio.testkit.Fixtures

/** The room of the fixture as it was baked. */
internal object StoreRoomPlace {
    private const val HOME = "titles/_fixtures/p68/assets/place"
    private val names by lazy {
        Regex("""id = "([^"]+)", label = "([^"]+)"""")
            .findAll(Fixtures.read("titles/_fixtures/p68/seasons/s1/e1.bind.toml"))
            .associate { it.destructured.let { (id, label) -> id to JsonPrimitive(label) } }
    }
    private val reader =
        Json {
            explicitNulls = false
            ignoreUnknownKeys = true
        }

    /** Every part is called by its id. */
    val place: PlaceRef = read(emptyMap())

    /** With the names from its binding, as the player reads them. */
    val named: PlaceRef by lazy { read(names) }
    val scene = place.scene()

    fun image(name: String): ImageBitmap =
        BitmapFactory.decodeStream(Fixtures.bytes("$HOME/$name.webp").inputStream()).asImageBitmap()

    private fun read(names: Map<String, JsonElement>): PlaceRef =
        reader.decodeFromJsonElement(
            PlaceRef.serializer(),
            reader.parseToJsonElement(Fixtures.read("$HOME/storeroom.json")).named(names),
        )

    private fun JsonElement.named(names: Map<String, JsonElement>): JsonElement =
        when (this) {
            is JsonArray -> {
                JsonArray(map { it.named(names) })
            }

            is JsonObject -> {
                val label = this["id"]?.let { mapOf("label" to (names[it.jsonPrimitive.content] ?: it)) }.orEmpty()
                JsonObject(mapValues { (_, value) -> value.named(names) } + label)
            }

            else -> {
                this
            }
        }
}
