package studio.script.model.story

import kotlinx.serialization.KSerializer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import studio.script.model.ir.EpisodePack
import studio.script.model.pack.TitlePack
import java.util.concurrent.ConcurrentHashMap

/**
 * One phase keeps its data in a pack under one name and reads it through one of these.
 * The compiler reports a damaged table; at run time it reads as absent, so content never stops the player.
 */
public class StoryTable<T : Any>(
    public val name: String,
    private val format: KSerializer<T>,
) {
    public fun of(pack: EpisodePack): T? = pack.decoded.read(this, pack.tables)

    public fun of(title: TitlePack): T? = title.decoded.read(this, title.tables)

    public fun encode(value: T): JsonObject = Json.encodeToJsonElement(format, value).jsonObject

    internal fun decode(raw: JsonObject): T? =
        try {
            Json.decodeFromJsonElement(format, raw)
        } catch (_: RuntimeException) {
            // A type may compute dates or check itself while it is read. None of that may reach a frame.
            null
        } catch (_: StackOverflowError) {
            null
        }
}

/** Every table of a pack is decoded once. Queries may ask in every frame. */
internal class DecodedTables {
    private val values = ConcurrentHashMap<StoryTable<*>, Decoded>()

    // The key and its value are written together below, so the type of the key is the type of the value.
    @Suppress("UNCHECKED_CAST")
    fun <T : Any> read(
        table: StoryTable<T>,
        tables: Map<String, JsonObject>,
    ): T? {
        val raw = tables[table.name]?.takeIf { it.isNotEmpty() } ?: return null
        return values.getOrPut(table) { Decoded(table.decode(raw)) }.value as T?
    }

    private class Decoded(
        val value: Any?,
    )
}
