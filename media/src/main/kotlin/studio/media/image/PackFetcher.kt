package studio.media.image

import studio.kernel.AssetId
import studio.kernel.TitleId
import java.io.IOException
import java.io.InputStream

/** The IDs are opaque pack keys. No URL handlers, path joining, decoding or implicit fallback. */
internal data class PackKey(
    val title: TitleId,
    val asset: AssetId,
) {
    val uri: String get() = "$SCHEME$title/$asset"

    companion object {
        private const val START = 0
        private const val SEPARATOR_SIZE = 1
        private const val SCHEME = "pack://"

        // Scheme, two maximum-length kernel slugs, and a single separator.
        private const val URI_LIMIT = 104

        fun parse(uri: String): PackKey? {
            if (uri.length > URI_LIMIT || !uri.startsWith(SCHEME)) return null
            val separator = uri.indexOf('/', SCHEME.length)
            if (separator < START) return null
            val title = TitleId.of(uri.substring(SCHEME.length, separator)).getOrNull() ?: return null
            val asset = AssetId.of(uri.substring(separator + SEPARATOR_SIZE)).getOrNull() ?: return null
            return PackKey(title, asset)
        }
    }
}

internal sealed interface PackRead {
    data object InvalidKey : PackRead

    data object Missing : PackRead

    data object Unreadable : PackRead

    /** On success the decoder owns this stream. */
    class Open(
        val stream: InputStream,
    ) : PackRead
}

internal class PackFetcher(
    private val openAsset: (TitleId, AssetId) -> InputStream?,
) {
    fun open(uri: String): PackRead {
        val key = PackKey.parse(uri) ?: return PackRead.InvalidKey
        return try {
            openAsset(key.title, key.asset)?.let(PackRead::Open) ?: PackRead.Missing
        } catch (_: IOException) {
            PackRead.Unreadable
        } catch (_: SecurityException) {
            PackRead.Unreadable
        } catch (_: IllegalArgumentException) {
            PackRead.Unreadable
        }
    }
}
