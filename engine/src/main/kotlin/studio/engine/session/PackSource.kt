package studio.engine.session

import studio.engine.world.EpisodeKey
import studio.kernel.AssetId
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
