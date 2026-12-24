package studio.apps.chat.media

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier
import studio.script.model.ir.AssetRef
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op

/** An album page is indexed among all image references at the operation, including loaded pages. */
@Immutable
internal class PackArtwork private constructor(
    private val image: AssetRef,
    val card: ArtPlaceholder,
) {
    @Composable
    fun draw(modifier: Modifier = Modifier) {
        artPlaceholderView(card, developmentPack = true, modifier = modifier) { image.brief }
    }

    companion object {
        private const val ZERO = 0
        private val stillKinds = setOf("photo", "screenshot", "scan", "video.loop")
        private val aspect = Regex("[1-9][0-9]*:[1-9][0-9]*")

        fun resolve(
            pack: EpisodePack,
            operation: Int,
            page: Int,
            sender: String,
            time: String,
        ): PackArtwork? {
            val image = pack.placeholder(operation, page) ?: return null
            if (!image.placeholder || image.hash != null || image.id.isBlank()) return null
            if (!aspect.matches(image.aspect)) return null
            val width = image.aspect.substringBefore(':').toIntOrNull() ?: return null
            val height = image.aspect.substringAfter(':').toIntOrNull() ?: return null
            return PackArtwork(image, ArtPlaceholder(image.id, width, height, sender, time))
        }

        private fun EpisodePack.placeholder(
            operation: Int,
            page: Int,
        ): AssetRef? {
            if (header.release || page < ZERO) return null
            val message = ops.getOrNull(operation) as? Op.Say ?: return null
            val media = message.body as? Body.Media ?: return null
            if (media.kind !in stillKinds || page >= media.count) return null
            return header.assetRefs
                .asSequence()
                .filter { it.op == operation && it.kind == "image" }
                .elementAtOrNull(page)
        }
    }
}
