package studio.engine.session

import studio.engine.world.EpisodeKey
import studio.kernel.AssetId
import studio.kernel.Outcome
import studio.kernel.TitleId
import studio.script.model.ir.EpisodePack
import studio.script.model.pack.TitlePack
import java.io.InputStream

public interface PackSource {
    public suspend fun titles(): List<TitleId>

    public suspend fun title(id: TitleId): Outcome<TitlePack>

    public suspend fun episode(key: EpisodeKey): Outcome<EpisodePack>

    public fun openAsset(title: TitleId, asset: AssetId): Outcome<InputStream>
}
