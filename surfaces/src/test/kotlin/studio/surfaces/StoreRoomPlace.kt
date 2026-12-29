package studio.surfaces

import android.graphics.BitmapFactory
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import studio.script.model.scene.PlaceRef
import studio.surfaces.place.scene
import studio.testkit.Fixtures

/** The room of the fixture as it was baked. Its names come from a binding, here every name is its id. */
internal object StoreRoomPlace {
    private const val HOME = "titles/_fixtures/p68/assets/place"
    private val reader =
        Json {
            explicitNulls = false
            ignoreUnknownKeys = true
        }

    val place: PlaceRef =
        reader.decodeFromJsonElement(
            PlaceRef.serializer(),
            named(reader.parseToJsonElement(Fixtures.read("$HOME/storeroom.json"))),
        )
    val scene = place.scene()

    fun image(name: String): ImageBitmap =
        BitmapFactory.decodeStream(Fixtures.bytes("$HOME/$name.webp").inputStream()).asImageBitmap()

    private fun named(part: JsonElement): JsonElement =
        when (part) {
            is JsonArray -> {
                JsonArray(part.map(::named))
            }

            is JsonObject -> {
                val label = part["id"]?.let { mapOf("label" to it) }.orEmpty()
                JsonObject(part.mapValues { (_, value) -> named(value) } + label)
            }

            else -> {
                part
            }
        }
}
