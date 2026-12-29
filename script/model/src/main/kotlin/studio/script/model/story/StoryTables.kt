package studio.script.model.story

import kotlinx.serialization.json.JsonObject
import studio.script.model.ir.EpisodePack

private const val PREFIX = "table."

/**
 * Stands where `EpisodePack.tables` of S02 will stand, with the same name and shape, so that nothing else changes.
 * Delete this file when the real one is joined.
 */
internal val EpisodePack.tables: Map<String, JsonObject>
    get() = direction.filterKeys { it.startsWith(PREFIX) }.mapKeys { (key, _) -> key.removePrefix(PREFIX) }

/** The same pack with [added] tables. An empty map gives back the very same pack. */
public fun EpisodePack.withTables(added: Map<String, JsonObject>): EpisodePack =
    if (added.isEmpty()) {
        this
    } else {
        EpisodePack(
            header.copy(contentHash = ""),
            ops,
            interactions,
            pages,
            pins,
            places,
            assets,
            direction + added.mapKeys { (key, _) -> PREFIX + key },
            infoPages,
        ).withHashes()
    }
