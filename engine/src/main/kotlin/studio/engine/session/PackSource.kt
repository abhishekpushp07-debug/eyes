package studio.engine.session

import kotlinx.coroutines.CoroutineScope
import studio.engine.world.EpisodeKey
import studio.kernel.AppDispatchers
import studio.kernel.AssetId
import studio.kernel.ContentHash
import studio.kernel.Outcome
import studio.kernel.TitleId
import studio.script.model.CatalogEntry
import studio.script.model.ir.EpisodePack
import studio.script.model.pack.TitlePack
import java.io.InputStream

/** Pack reads dispatch to IO. Open and consume the asset stream on the caller's IO dispatcher. */
public interface PackSource {
    public suspend fun titles(): List<TitleId>

    public suspend fun title(id: TitleId): Outcome<TitlePack>

    public suspend fun episode(key: EpisodeKey): Outcome<EpisodePack>

    /** The episode as an earlier build had it, by its structure hash. Null when this build does not carry it. */
    public suspend fun earlier(
        key: EpisodeKey,
        structure: String,
    ): EpisodePack? = null

    public fun openAsset(
        title: TitleId,
        asset: AssetId,
    ): Outcome<InputStream>
}

/** Catalog entries are embedded in title.pack. Opening the hub never touches an episode. */
public suspend fun PackSource.catalog(): Outcome<List<CatalogEntry>> {
    val rows = mutableListOf<CatalogEntry>()
    for (id in titles()) {
        when (val result = title(id)) {
            is Outcome.Ok -> rows.add(result.value.catalog)
            is Outcome.Err -> return result
        }
    }
    return Outcome.Ok(rows.toList())
}

/** Bind a session to its installed index. The reader must verify the expected digest before decoding. */
public fun PackSource.cached(
    scope: CoroutineScope,
    dispatchers: AppDispatchers,
    digests: Map<EpisodeKey, ContentHash>,
    selected: (EpisodeKey) -> Unit,
    read: suspend (EpisodeKey, ContentHash) -> Outcome<EpisodePack>,
): PackSource {
    val index = digests.toMap()
    val keys = index.entries.associate { it.value to it.key }
    // Never alias two episode numbers if an installed index repeats a digest.
    val verified = if (index.size == keys.size) index else index.filter { (key, hash) -> keys[hash] == key }
    val cache = PackCache(scope, dispatchers) { hash -> read(keys.getValue(hash), hash) }
    return CachedPacks(this, verified, selected, cache)
}

/** Memory pressure can discard the next episode, never the one currently playing. */
public fun PackSource.trimCache() {
    (this as? CachedPacks)?.cache?.trim()
}
