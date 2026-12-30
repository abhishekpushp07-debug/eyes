package studio.script.model.story

import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.SerialInfo
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import studio.kernel.AssetId
import studio.script.model.ir.EpisodePack

/**
 * What an asset id in a story table names: a kind of file (`image`, `clip`, `place`, `bench`, `voice`, `model`), so that a
 * missing one gets its placeholder and stops a release, or [PAPER] for an entry of `files.toml`.
 */
@OptIn(ExperimentalSerializationApi::class)
@SerialInfo
@Target(AnnotationTarget.PROPERTY)
public annotation class Shows(
    val kind: String,
) {
    public companion object {
        public const val PAPER: String = "paper"
    }
}

/** Whether this evening names [file] outside its galleries: in a room, a film, a model or a post, or in the question itself. */
public fun EpisodePack.names(file: AssetId): Boolean =
    (direction.entries + tables.entries).any { (table, rows) ->
        table != PhotoTable.TABLE.name && rows.names(file.value)
    }

private fun JsonElement.names(word: String): Boolean =
    when (this) {
        is JsonPrimitive -> isString && content == word
        is JsonArray -> any { it.names(word) }
        is JsonObject -> any { (key, value) -> key == word || value.names(word) }
    }
