package studio.script.model.story

import kotlinx.serialization.KSerializer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject

/** Where the rows of a table go. */
public enum class TableUse {
    /** Into the pack, and into the hash that protects saved games: they decide what happens. */
    RULE,

    /** Into the pack, outside that hash: they change nothing but the picture. */
    PICTURE,

    /** No further than the compiler, which checks them or makes something else of them. */
    WRITER,
}

/**
 * Data a writer adds beside the script. [row] is the only description of it there is: the compiler checks the TOML against
 * this type, and the engine reads the same type back. Checks inside one row belong into its `init`, as `require(..) { words }`.
 *
 * [name] is the `[[name]]` of the rows in an episode's binding file.
 */
public class EpisodeTable<T : Any>(
    public val name: String,
    public val row: KSerializer<T>,
    public val use: TableUse = TableUse.RULE,
) {
    /** In the writer's order. Decodes on every call, so hold the result. A row this build cannot read is left out. */
    public fun rows(tables: Map<String, JsonObject>): List<T> =
        (tables[name]?.get(ROWS) as? JsonArray).orEmpty().mapNotNull { decode(row, it) }

    public fun pack(rows: List<JsonObject>): JsonObject = JsonObject(mapOf(ROWS to JsonArray(rows)))

    private companion object {
        const val ROWS = "rows"
    }
}

/** The same for the whole title: [name] is the file `book/<name>.toml`, and [book] is all of it. */
public class TitleTable<T : Any>(
    public val name: String,
    public val book: KSerializer<T>,
    public val use: TableUse = TableUse.RULE,
) {
    /** Null for a title without this file. Decodes on every call, so hold the result. */
    public fun read(tables: Map<String, JsonObject>): T? = tables[name]?.let { decode(book, it) }
}

private val format = Json { ignoreUnknownKeys = true }

private fun <T> decode(
    type: KSerializer<T>,
    value: JsonElement,
): T? =
    try {
        format.decodeFromJsonElement(type, value)
    } catch (_: IllegalArgumentException) {
        null
    }
