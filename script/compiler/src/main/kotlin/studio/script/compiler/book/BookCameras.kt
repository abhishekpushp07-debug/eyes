package studio.script.compiler.book

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.intOrNull
import studio.script.compiler.read.TitleSource
import studio.script.compiler.read.TomlSource

/**
 * How far the clock of a wall camera is off. Only its binding file says so, and the line takes it from there: written
 * twice, the wall and the line would show two true minutes one day.
 */
internal class BookCameras(
    source: TitleSource,
) {
    /** Seconds ahead, by `wall/camera`. */
    private val fast: Map<String, Set<Int>> by lazy {
        val walls =
            source.bindings.flatMap {
                TomlSource
                    .read(it)
                    .getOrNull()
                    ?.data
                    ?.get("wall")
                    .rows()
            }
        walls
            .flatMap { wall -> wall["cameras"].rows().map { "${wall.word("id")}/${it.word("id")}" to it } }
            .groupBy({ it.first }, { (_, camera) -> (camera["fast"] as? JsonPrimitive)?.intOrNull ?: RIGHT })
            .mapValues { (_, seconds) -> seconds.toSet() }
    }

    /** The minutes that a time of this camera must be given back. */
    fun offset(
        row: BookRow,
        key: String,
    ): Int? {
        val name = row.text(key, "wall/camera") ?: return null
        val found =
            fast[name]
                ?: return row.say(key, "No wall has a camera \"$name\". Write one of ${fast.keys.joinToString()}")
        val seconds =
            found.singleOrNull()
                ?: return row.say(key, "Two walls have a camera \"$name\". Give one of them another id")
        return when {
            seconds == RIGHT -> {
                row.say(
                    key,
                    "The clock of \"$name\" is right. Write fast at the camera, or take this [[clock]] away",
                )
            }

            seconds % A_MINUTE != RIGHT -> {
                row.say(
                    key,
                    "\"$name\" is $seconds seconds off, and a line counts whole minutes",
                )
            }

            else -> {
                -seconds / A_MINUTE
            }
        }
    }

    private fun JsonElement?.rows(): List<JsonObject> = (this as? JsonArray)?.filterIsInstance<JsonObject>().orEmpty()

    private fun JsonObject.word(key: String): String = (get(key) as? JsonPrimitive)?.content.orEmpty()

    private companion object {
        const val RIGHT = 0
        const val A_MINUTE = 60
    }
}
