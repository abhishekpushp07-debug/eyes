package studio.media.audio

import studio.kernel.AssetId
import studio.kernel.ContentHash
import studio.kernel.Outcome
import studio.kernel.TitleId
import studio.media.image.PackFetcher
import studio.media.image.PackKey
import java.io.InputStream

/** Bind the title edition once. Each range uses AssetPackSource.openAsset with its expected digest. */
internal class ClipAssets(
    private val title: TitleId,
    clips: Map<AssetId, ContentHash>,
    openAsset: (TitleId, AssetId, ContentHash) -> Outcome<InputStream>,
) {
    private val hashes = clips.toMap()

    val fetcher =
        PackFetcher { requested, asset ->
            if (requested != title) return@PackFetcher null
            val hash = hashes[asset] ?: return@PackFetcher null
            openAsset(title, asset, hash).getOrNull()
        }

    fun contains(key: PackKey): Boolean = title == key.title && key.asset in hashes
}
