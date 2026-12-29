package studio.engine.save

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import studio.kernel.SaveFormat

/** Each migration consumes the preceding shape. No migration receives a file handle. */
internal object Migrator {
    private const val FIRST = 0
    private const val UNSCOPED_PINS = 1

    // Format 3 only adds optional fields. Its number makes an older app say too new instead of damaged.
    private const val ONE_PHONE = 2
    private const val FORMAT = "formatVersion"

    fun read(
        version: Int,
        text: String,
    ): SaveFile {
        require(version in FIRST..SaveFormat.CURRENT)
        if (version == SaveFormat.CURRENT) {
            val result = Json.decodeFromString(SaveFile.serializer(), text)
            require(result.formatVersion == version)
            return result
        }
        val upgraded = upgrade(version, Json.parseToJsonElement(text).jsonObject)
        return Json.decodeFromJsonElement(SaveFile.serializer(), upgraded)
    }

    private fun upgrade(
        version: Int,
        tree: JsonObject,
    ): JsonObject {
        require(tree.getValue(FORMAT).jsonPrimitive.int == version)
        var current = tree
        for (from in version until SaveFormat.CURRENT) {
            val step =
                when (from) {
                    FIRST -> ::renameTitle
                    UNSCOPED_PINS -> ::scopePins
                    ONE_PHONE -> ::JsonObject
                    else -> error("Missing migration for format $from")
                }
            current = JsonObject(step(current) + (FORMAT to JsonPrimitive(from.inc())))
        }
        return current
    }

    private fun renameTitle(tree: JsonObject): JsonObject {
        require("titleId" !in tree)
        return JsonObject(tree - "title" + ("titleId" to tree.getValue("title")))
    }
}
